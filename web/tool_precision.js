(function (global) {
  'use strict';

  const MIN_CROP_SPAN = 0.10;

  function clamp(v, lo, hi) {
    return Math.max(lo, Math.min(hi, v));
  }

  /**
   * Computes exact pdf-lib drawText anchor (x, y) so rotated watermark text is
   * mathematically centered at (pageWidth / 2, pageHeight / 2) at angleDeg (CCW).
   * Auto-scales font size downward so long phrases stay inside the page diagonal.
   */
  function computeCenteredWatermark({
    pageWidth,
    pageHeight,
    text,
    angleDeg = 35,
    measureTextWidth,
    measureTextHeight
  }) {
    const w = Math.max(1, Number(pageWidth) || 595.28);
    const h = Math.max(1, Number(pageHeight) || 841.89);
    const safeText = String(text || 'CONFIDENTIAL');
    const diagonal = Math.hypot(w, h);
    let size = clamp(w * 0.085, 22, 68);

    const widthOf = typeof measureTextWidth === 'function'
      ? (sz) => measureTextWidth(safeText, sz)
      : (sz) => safeText.length * sz * 0.58;

    const heightOf = typeof measureTextHeight === 'function'
      ? (sz) => measureTextHeight(sz)
      : (sz) => sz * 0.72;

    let textWidth = widthOf(size);
    const maxAllowed = diagonal * 0.76;
    if (textWidth > maxAllowed && textWidth > 0) {
      size = Math.max(12, size * (maxAllowed / textWidth));
      textWidth = widthOf(size);
    }
    const textHeight = heightOf(size);

    const rad = (angleDeg * Math.PI) / 180;
    const cos = Math.cos(rad);
    const sin = Math.sin(rad);

    // Local vector from baseline origin (0,0) to visual midpoint of glyph box
    const cx = textWidth / 2;
    const cy = textHeight / 2;

    // Rotate local midpoint CCW around (0,0)
    const rotCx = cx * cos - cy * sin;
    const rotCy = cx * sin + cy * cos;

    const centerX = w / 2;
    const centerY = h / 2;
    return {
      x: centerX - rotCx,
      y: centerY - rotCy,
      size,
      angleDeg,
      textWidth,
      textHeight,
      centerX,
      centerY
    };
  }

  function createFullCropRect() {
    return { left: 0, top: 0, right: 1, bottom: 1 };
  }

  function clampCropRect(rect, minSpan = MIN_CROP_SPAN) {
    const r = rect || createFullCropRect();
    let left = clamp(Number(r.left) || 0, 0, 1 - minSpan);
    let top = clamp(Number(r.top) || 0, 0, 1 - minSpan);
    let right = clamp(r.right === undefined ? 1 : Number(r.right), left + minSpan, 1);
    let bottom = clamp(r.bottom === undefined ? 1 : Number(r.bottom), top + minSpan, 1);
    if (right - left < minSpan) right = Math.min(1, left + minSpan);
    if (bottom - top < minSpan) bottom = Math.min(1, top + minSpan);
    return {
      left: Math.round(left * 10000) / 10000,
      top: Math.round(top * 10000) / 10000,
      right: Math.round(right * 10000) / 10000,
      bottom: Math.round(bottom * 10000) / 10000
    };
  }

  function isCustomCrop(rect) {
    if (!rect) return false;
    return rect.left > 0.002 || rect.top > 0.002 || rect.right < 0.998 || rect.bottom < 0.998;
  }

  function cloneCropToAllPages(rect, pageCount) {
    const clamped = clampCropRect(rect);
    const out = {};
    const total = Math.max(0, Number(pageCount) || 0);
    for (let i = 0; i < total; i++) {
      out[i] = { ...clamped };
    }
    return out;
  }

  function parseTargetPages(spec, pageCount) {
    const total = Math.max(0, Number(pageCount) || 0);
    if (total <= 0) return [];
    const raw = String(spec || '').trim();
    if (!raw) return [];
    const set = new Set();
    raw.split(/[,;]+/).forEach((tok) => {
      const part = tok.trim();
      if (!part) return;
      if (part.includes('-')) {
        const bounds = part.split('-').map((x) => parseInt(x.trim(), 10));
        if (bounds.length === 2 && Number.isFinite(bounds[0]) && Number.isFinite(bounds[1])) {
          const a = clamp(bounds[0], 1, total);
          const b = clamp(bounds[1], 1, total);
          const lo = Math.min(a, b);
          const hi = Math.max(a, b);
          for (let p = lo; p <= hi; p++) set.add(p - 1);
        }
      } else {
        const n = parseInt(part, 10);
        if (Number.isFinite(n) && n >= 1 && n <= total) set.add(n - 1);
      }
    });
    return Array.from(set).sort((a, b) => a - b);
  }

  function resolveSignaturePages(scope, specificSpec, selectedSet, pageCount) {
    const total = Math.max(1, Number(pageCount) || 1);
    if (scope === 'all') {
      return Array.from({ length: total }, (_, i) => i);
    }
    if (scope === 'specific') {
      const combined = new Set();
      parseTargetPages(specificSpec, total).forEach((i) => combined.add(i));
      if (selectedSet && typeof selectedSet.forEach === 'function') {
        selectedSet.forEach((i) => {
          if (i >= 0 && i < total) combined.add(i);
        });
      }
      const list = Array.from(combined).sort((a, b) => a - b);
      return list.length ? list : [0];
    }
    return [0];
  }

  function normalizeAngle(deg) {
    return (((Number(deg) || 0) % 360) + 360) % 360;
  }

  function rotateAllPagesMap(rotMap, pageCount, deltaDeg) {
    const next = {};
    const total = Math.max(0, Number(pageCount) || 0);
    for (let i = 0; i < total; i++) {
      const cur = (rotMap && rotMap[i]) || 0;
      next[i] = normalizeAngle(cur + deltaDeg);
    }
    return next;
  }

  function rotateSinglePageMap(rotMap, pageIdx, deltaDeg) {
    const next = { ...(rotMap || {}) };
    next[pageIdx] = normalizeAngle((next[pageIdx] || 0) + deltaDeg);
    return next;
  }

  const api = {
    MIN_CROP_SPAN,
    computeCenteredWatermark,
    createFullCropRect,
    clampCropRect,
    isCustomCrop,
    cloneCropToAllPages,
    parseTargetPages,
    resolveSignaturePages,
    normalizeAngle,
    rotateAllPagesMap,
    rotateSinglePageMap
  };

  if (typeof module !== 'undefined' && module.exports) {
    module.exports = api;
  }
  global.SmartBizToolPrecision = api;
})(typeof window !== 'undefined' ? window : globalThis);

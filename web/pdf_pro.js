(function (global) {
  'use strict';

  /**
   * Pure PDF text-line grouper.
   * Clusters adjacent pdf.js text spans sharing the same baseline while keeping
   * multi-column cells separated whenever horizontal gap exceeds ~2.2x font height.
   *
   * @param {Array<{str:string, leftPx:number, topPx:number, widthPx:number, heightPx:number, baselinePx:number, ptSize:number, bold:boolean, italic:boolean, fontName?:string}>} spans
   * @param {number} viewportWidth
   * @param {number} viewportHeight
   */
  function groupSpansIntoLines(spans, viewportWidth, viewportHeight) {
    const wTotal = Math.max(1, Number(viewportWidth) || 1);
    const hTotal = Math.max(1, Number(viewportHeight) || 1);
    const valid = (spans || [])
      .filter((s) => s && typeof s.str === 'string' && s.str.trim().length > 0)
      .map((s) => ({
        str: s.str,
        leftPx: Number(s.leftPx) || 0,
        topPx: Number(s.topPx) || 0,
        rightPx: (Number(s.leftPx) || 0) + Math.max(4, Number(s.widthPx) || 4),
        bottomPx: (Number(s.topPx) || 0) + Math.max(8, Number(s.heightPx) || 12),
        heightPx: Math.max(8, Number(s.heightPx) || 12),
        baselinePx: Number(s.baselinePx) || (Number(s.topPx) || 0) + (Number(s.heightPx) || 12) * 0.8,
        ptSize: Math.max(7, Math.min(48, Number(s.ptSize) || 12)),
        bold: Boolean(s.bold),
        italic: Boolean(s.italic),
        fontName: s.fontName || ''
      }))
      .sort((a, b) => a.baselinePx - b.baselinePx || a.leftPx - b.leftPx);

    // First bucket spans by vertical baseline proximity
    const rows = [];
    for (const sp of valid) {
      let bestRow = null;
      let bestDist = Infinity;
      for (const row of rows) {
        const tol = Math.max(row.avgH, sp.heightPx) * 0.45;
        const dist = Math.abs(row.avgBaseline - sp.baselinePx);
        if (dist <= tol && dist < bestDist) {
          bestDist = dist;
          bestRow = row;
        }
      }
      if (bestRow) {
        bestRow.items.push(sp);
        const n = bestRow.items.length;
        bestRow.avgBaseline = (bestRow.avgBaseline * (n - 1) + sp.baselinePx) / n;
        bestRow.avgH = Math.max(bestRow.avgH, sp.heightPx);
      } else {
        rows.push({ avgBaseline: sp.baselinePx, avgH: sp.heightPx, items: [sp] });
      }
    }

    // Split each baseline row into column-aware line groups
    const lines = [];
    for (const row of rows) {
      row.items.sort((a, b) => a.leftPx - b.leftPx);
      let current = null;
      for (const sp of row.items) {
        if (!current) {
          current = {
            parts: [sp],
            leftPx: sp.leftPx,
            topPx: sp.topPx,
            rightPx: sp.rightPx,
            bottomPx: sp.bottomPx,
            heightPx: sp.heightPx,
            ptSize: sp.ptSize,
            boldCount: sp.bold ? 1 : 0,
            italicCount: sp.italic ? 1 : 0,
            fontName: sp.fontName
          };
          continue;
        }
        const refH = Math.max(current.heightPx, sp.heightPx);
        const gap = sp.leftPx - current.rightPx;
        const sizeRatio = Math.max(current.ptSize, sp.ptSize) / Math.max(1, Math.min(current.ptSize, sp.ptSize));
        const shouldBreak = gap > refH * 2.2 || sizeRatio > 1.45;
        if (shouldBreak) {
          lines.push(finalizeLine(current, wTotal, hTotal));
          current = {
            parts: [sp],
            leftPx: sp.leftPx,
            topPx: sp.topPx,
            rightPx: sp.rightPx,
            bottomPx: sp.bottomPx,
            heightPx: sp.heightPx,
            ptSize: sp.ptSize,
            boldCount: sp.bold ? 1 : 0,
            italicCount: sp.italic ? 1 : 0,
            fontName: sp.fontName
          };
        } else {
          current.parts.push(sp);
          current.rightPx = Math.max(current.rightPx, sp.rightPx);
          current.topPx = Math.min(current.topPx, sp.topPx);
          current.bottomPx = Math.max(current.bottomPx, sp.bottomPx);
          current.heightPx = Math.max(current.heightPx, sp.heightPx);
          current.boldCount += sp.bold ? 1 : 0;
          current.italicCount += sp.italic ? 1 : 0;
        }
      }
      if (current) lines.push(finalizeLine(current, wTotal, hTotal));
    }

    lines.sort((a, b) => a.y - b.y || a.x - b.x);
    return lines;
  }

  function finalizeLine(group, wTotal, hTotal) {
    let text = '';
    for (let i = 0; i < group.parts.length; i++) {
      const part = group.parts[i];
      if (i > 0) {
        const prev = group.parts[i - 1];
        const gap = part.leftPx - prev.rightPx;
        const needsSpace = gap > Math.max(1.5, prev.heightPx * 0.16) && !text.endsWith(' ') && !part.str.startsWith(' ');
        if (needsSpace) text += ' ';
      }
      text += part.str;
    }
    text = text.replace(/\s{2,}/g, ' ').trim();
    const x = Math.max(0, Math.min(0.96, group.leftPx / wTotal));
    const y = Math.max(0, Math.min(0.96, group.topPx / hTotal));
    const w = Math.max(0.02, Math.min(1 - x, (group.rightPx - group.leftPx + 4) / wTotal));
    const h = Math.max(0.014, Math.min(1 - y, (group.bottomPx - group.topPx + 2) / hTotal));
    return {
      text,
      x,
      y,
      w,
      h,
      size: Math.round(group.ptSize * 10) / 10,
      bold: group.boldCount >= Math.ceil(group.parts.length / 2),
      italic: group.italicCount >= Math.ceil(group.parts.length / 2),
      fontName: group.fontName
    };
  }

  /**
   * Samples surrounding pixels around a bounding box and computes the median background RGB hex,
   * rejecting dark text/ink pixels whenever lighter background pixels are available.
   */
  function sampleMedianBackgroundHex(rgbaData, width, height, xNorm, yNorm, wNorm, hNorm) {
    if (!rgbaData || !width || !height) return '#FFFFFF';
    const x0 = Math.max(0, Math.floor(xNorm * width));
    const y0 = Math.max(0, Math.floor(yNorm * height));
    const x1 = Math.min(width - 1, Math.ceil((xNorm + wNorm) * width));
    const y1 = Math.min(height - 1, Math.ceil((yNorm + hNorm) * height));

    const pad = Math.max(2, Math.round(Math.min(width, height) * 0.004));
    const samples = [];

    const pushPixel = (px, py) => {
      if (px < 0 || py < 0 || px >= width || py >= height) return;
      const idx = (py * width + px) * 4;
      const r = rgbaData[idx];
      const g = rgbaData[idx + 1];
      const b = rgbaData[idx + 2];
      const a = rgbaData[idx + 3];
      if (a < 200) return;
      const lum = (0.299 * r + 0.587 * g + 0.114 * b) / 255;
      samples.push({ r, g, b, lum });
    };

    const stepX = Math.max(1, Math.floor((x1 - x0) / 24));
    const topY = Math.max(0, y0 - pad);
    const botY = Math.min(height - 1, y1 + pad);
    for (let x = Math.max(0, x0 - pad); x <= Math.min(width - 1, x1 + pad); x += stepX) {
      pushPixel(x, topY);
      pushPixel(x, botY);
    }
    const midY = Math.floor((y0 + y1) / 2);
    pushPixel(Math.max(0, x0 - pad), midY);
    pushPixel(Math.min(width - 1, x1 + pad), midY);

    if (!samples.length) return '#FFFFFF';

    // Prefer lighter background pixels over dark borders/glyphs
    const bright = samples.filter((s) => s.lum >= 0.52);
    const pool = bright.length >= 3 ? bright : samples;

    const rs = pool.map((s) => s.r).sort((a, b) => a - b);
    const gs = pool.map((s) => s.g).sort((a, b) => a - b);
    const bs = pool.map((s) => s.b).sort((a, b) => a - b);
    const mid = Math.floor(pool.length / 2);
    const toHex = (n) => Math.max(0, Math.min(255, Math.round(n))).toString(16).padStart(2, '0').toUpperCase();
    return `#${toHex(rs[mid])}${toHex(gs[mid])}${toHex(bs[mid])}`;
  }

  function findMatchesAcrossPages(pageLinesList, query, caseSensitive) {
    if (!query) return [];
    const esc = String(query).replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
    const regex = new RegExp(esc, caseSensitive ? 'g' : 'gi');
    const matches = [];
    for (const entry of (pageLinesList || [])) {
      const lines = entry.lines || [];
      for (let li = 0; li < lines.length; li++) {
        const line = lines[li];
        const text = String(line.text || '');
        regex.lastIndex = 0;
        let m;
        while ((m = regex.exec(text)) !== null) {
          matches.push({
            pageUid: entry.pageUid,
            pageIdx: entry.pageIdx,
            origPage: entry.origPage,
            lineIdx: li,
            line,
            matchStart: m.index,
            matchEnd: m.index + m[0].length,
            matchText: m[0]
          });
          if (m[0].length === 0) break;
        }
      }
    }
    return matches;
  }

  function replaceLineText(lineText, query, replacement, caseSensitive) {
    if (!query) return lineText;
    const esc = String(query).replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
    const regex = new RegExp(esc, caseSensitive ? 'g' : 'gi');
    return String(lineText || '').replace(regex, String(replacement ?? ''));
  }

  // Pure logical page state helpers (immutable, invariant-safe)
  function createInitialPages(numPages) {
    const count = Math.max(1, Number(numPages) || 1);
    const pages = [];
    for (let i = 1; i <= count; i++) {
      pages.push({ pageUid: `pg_${i}_${Date.now().toString(36)}`, origPage: i, rotation: 0, width: 595, height: 842 });
    }
    return pages;
  }

  function insertBlankPage(pages, afterIdx, newUid) {
    const arr = Array.isArray(pages) ? [...pages] : [];
    const idx = Math.max(-1, Math.min(arr.length - 1, afterIdx));
    arr.splice(idx + 1, 0, {
      pageUid: newUid || `pg_blank_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 6)}`,
      origPage: null,
      rotation: 0,
      width: 595,
      height: 842
    });
    return arr;
  }

  function rotateLogicalPage(pages, idx, deltaDeg) {
    const arr = Array.isArray(pages) ? pages.map((p) => ({ ...p })) : [];
    if (idx < 0 || idx >= arr.length) return arr;
    const next = (((arr[idx].rotation || 0) + (deltaDeg || 90)) % 360 + 360) % 360;
    arr[idx].rotation = next;
    return arr;
  }

  function moveLogicalPage(pages, fromIdx, toIdx) {
    const arr = Array.isArray(pages) ? [...pages] : [];
    if (fromIdx < 0 || fromIdx >= arr.length || toIdx < 0 || toIdx >= arr.length || fromIdx === toIdx) return arr;
    const [item] = arr.splice(fromIdx, 1);
    arr.splice(toIdx, 0, item);
    return arr;
  }

  function deleteLogicalPage(pages, idx) {
    const arr = Array.isArray(pages) ? [...pages] : [];
    if (arr.length <= 1 || idx < 0 || idx >= arr.length) return arr;
    arr.splice(idx, 1);
    return arr;
  }

  function deduplicateFieldName(rawName, usedSet) {
    const clean = String(rawName || 'field').replace(/[^a-zA-Z0-9_]/g, '_') || 'field';
    if (!usedSet.has(clean)) {
      usedSet.add(clean);
      return clean;
    }
    let i = 2;
    while (usedSet.has(`${clean}_${i}`)) i++;
    const next = `${clean}_${i}`;
    usedSet.add(next);
    return next;
  }

  function hexToRgbTuple(hex) {
    const clean = String(hex || '#111827').replace('#', '');
    if (clean.length !== 6) return [0.07, 0.09, 0.15];
    return [
      parseInt(clean.slice(0, 2), 16) / 255,
      parseInt(clean.slice(2, 4), 16) / 255,
      parseInt(clean.slice(4, 6), 16) / 255
    ];
  }

  const api = {
    groupSpansIntoLines,
    sampleMedianBackgroundHex,
    findMatchesAcrossPages,
    replaceLineText,
    createInitialPages,
    insertBlankPage,
    rotateLogicalPage,
    moveLogicalPage,
    deleteLogicalPage,
    deduplicateFieldName,
    hexToRgbTuple
  };

  if (typeof module !== 'undefined' && module.exports) {
    module.exports = api;
  }
  global.SmartBizPdfPro = api;
})(typeof window !== 'undefined' ? window : globalThis);

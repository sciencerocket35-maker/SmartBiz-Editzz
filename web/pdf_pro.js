(function (global) {
  'use strict';

  function resolveFontFamilyKey(fontCssOrName) {
    const css = String(fontCssOrName || '').toLowerCase();
    if (!css) return 'Helvetica';
    if (css.includes('mono') || css.includes('courier') || css.includes('consolas') || css.includes('menlo')) {
      return 'Courier';
    }
    // Check sans-serif BEFORE serif so "Inter, sans-serif" never matches "serif"
    if (
      css.includes('sans-serif') ||
      css.includes('sans') ||
      css.includes('helvetica') ||
      css.includes('arial') ||
      css.includes('inter') ||
      css.includes('roboto') ||
      css.includes('calibri') ||
      css.includes('verdana') ||
      css.includes('tahoma') ||
      css.includes('segoe') ||
      css.includes('noto')
    ) {
      return 'Helvetica';
    }
    if (
      css.includes('merriweather') ||
      css.includes('playfair') ||
      css.includes('georgia') ||
      css.includes('times') ||
      css.includes('garamond') ||
      css.includes('cambria') ||
      css.includes('palatino') ||
      css.includes('serif')
    ) {
      return 'TimesRoman';
    }
    return 'Helvetica';
  }

  function detectCssFontFamily(pdfFontName, styleFontFamily) {
    const combined = `${pdfFontName || ''} ${styleFontFamily || ''}`.trim();
    const key = resolveFontFamilyKey(combined);
    if (key === 'Courier') return 'Courier New, monospace';
    if (key === 'TimesRoman') return 'Georgia, Times New Roman, serif';
    return 'Helvetica, Arial, sans-serif';
  }

  function _pixelLum(rgbaData, w, h, x, y) {
    if (x < 0 || y < 0 || x >= w || y >= h) return 1.0;
    const idx = (y * w + x) * 4;
    const a = rgbaData[idx + 3];
    if (a < 180) return 1.0;
    const r = rgbaData[idx];
    const g = rgbaData[idx + 1];
    const b = rgbaData[idx + 2];
    return (0.299 * r + 0.587 * g + 0.114 * b) / 255;
  }

  function _isRuleInk(rgbaData, w, h, x, y) {
    if (x < 0 || y < 0 || x >= w || y >= h) return false;
    const lum = _pixelLum(rgbaData, w, h, x, y);
    if (lum <= 0.72) return true;
    // Detect thin anti-aliased gray rules that are clearly darker than their immediate horizontal neighbors
    const leftLum = _pixelLum(rgbaData, w, h, Math.max(0, x - 3), y);
    const rightLum = _pixelLum(rgbaData, w, h, Math.min(w - 1, x + 3), y);
    return lum <= 0.84 && (Math.min(leftLum, rightLum) - lum) >= 0.13;
  }

  function _isVerticalRuleAt(rgbaData, w, h, x, yTopPx, yBotPx) {
    if (x < 1 || x >= w - 1) return false;
    const rowH = Math.max(8, yBotPx - yTopPx);
    const rTop = Math.max(0, Math.floor(yTopPx));
    const rBot = Math.min(h - 1, Math.ceil(yBotPx));
    if (rBot <= rTop) return false;

    const extLen = Math.max(5, Math.floor(rowH * 0.6));
    const aTop = Math.max(0, rTop - extLen);
    const aBot = Math.max(0, rTop - 1);
    const bTop = Math.min(h - 1, rBot + 1);
    const bBot = Math.min(h - 1, rBot + extLen);

    let inHits = 0, inTotal = 0;
    let thinOk = 0;
    const leftOff = Math.max(0, x - 6);
    const rightOff = Math.min(w - 1, x + 6);
    for (let y = rTop; y <= rBot; y++) {
      inTotal++;
      if (_isRuleInk(rgbaData, w, h, x, y)) inHits++;
      // Check row-by-row thinness inside the line band so horizontal header borders above/below never cause false rejection
      if (!_isRuleInk(rgbaData, w, h, leftOff, y) && !_isRuleInk(rgbaData, w, h, rightOff, y)) {
        thinOk++;
      }
    }
    if (inTotal === 0 || inHits / inTotal < 0.72) return false;
    if (thinOk / inTotal < 0.58) return false;

    let upHits = 0, upTotal = 0;
    for (let y = aTop; y <= aBot; y++) {
      upTotal++;
      if (_isRuleInk(rgbaData, w, h, x, y)) upHits++;
    }
    let dnHits = 0, dnTotal = 0;
    for (let y = bTop; y <= bBot; y++) {
      dnTotal++;
      if (_isRuleInk(rgbaData, w, h, x, y)) dnHits++;
    }

    const upSolid = upTotal >= 3 && upHits / upTotal >= 0.65;
    const dnSolid = dnTotal >= 3 && dnHits / dnTotal >= 0.65;
    if (!upSolid && !dnSolid) return false;

    // Also verify the vertical extension itself is thin on average (rejects solid dark banners/logos!)
    let extThinOk = 0, extTotal = 0;
    const checkBand = (startY, endY) => {
      for (let y = startY; y <= endY; y++) {
        extTotal++;
        if (!_isRuleInk(rgbaData, w, h, leftOff, y) && !_isRuleInk(rgbaData, w, h, rightOff, y)) {
          extThinOk++;
        }
      }
    };
    if (upSolid) checkBand(aTop, aBot);
    if (dnSolid) checkBand(bTop, bBot);
    if (extTotal >= 3 && extThinOk / extTotal < 0.45) return false;

    return true;
  }

  /**
   * Finds the first vector vertical rule x between xStartPx and xEndPx overlapping [yTopPx, yBotPx].
   * Returns -1 if no vector rule matches.
   */
  function findVectorDividerX(vectorRules, xStartPx, xEndPx, yTopPx, yBotPx) {
    if (!Array.isArray(vectorRules) || vectorRules.length === 0) return -1;
    const rowMid = (yTopPx + yBotPx) * 0.5;
    const minOverlap = Math.max(4, (yBotPx - yTopPx) * 0.45);
    let bestX = -1;
    for (let i = 0; i < vectorRules.length; i++) {
      const r = vectorRules[i];
      if (!r || !Number.isFinite(r.x) || !Number.isFinite(r.y1) || !Number.isFinite(r.y2)) continue;
      if (r.x < xStartPx || r.x > xEndPx) continue;
      const overlap = Math.min(r.y2, yBotPx + 2) - Math.max(r.y1, yTopPx - 2);
      if (overlap >= minOverlap || (r.y1 <= rowMid && r.y2 >= rowMid)) {
        if (bestX < 0 || r.x < bestX) bestX = r.x;
      }
    }
    return bestX;
  }

  /**
   * Finds the first continuous vertical divider line x between xStartPx and xEndPx.
   * Returns -1 if no divider is present.
   */
  function findVerticalDividerX(rgbaData, width, height, xStartPx, xEndPx, yTopPx, yBotPx) {
    const w = Math.floor(Number(width) || 0);
    const h = Math.floor(Number(height) || 0);
    if (!rgbaData || w <= 2 || h <= 2 || rgbaData.length < w * h * 4) return -1;
    const sx = Math.max(1, Math.floor(xStartPx));
    const ex = Math.min(w - 2, Math.ceil(xEndPx));
    if (ex < sx) return -1;
    for (let x = sx; x <= ex; x++) {
      if (_isVerticalRuleAt(rgbaData, w, h, x, yTopPx, yBotPx)) return x;
    }
    return -1;
  }

  /**
   * Scans outward from a line bbox to locate its enclosing vertical table cell borders.
   * Prefers exact PDF vector rules when provided, falling back to pixel detection for scanned PDFs.
   * Returns normalized { cellLeft, cellRight } (null when no vertical line exists on that side).
   */
  function findCellHorizontalBounds(rgbaData, width, height, xNorm, yNorm, wNorm, hNorm, vectorRules) {
    const w = Math.floor(Number(width) || 0);
    const h = Math.floor(Number(height) || 0);
    let cellLeft = null;
    let cellRight = null;

    // 1. Exact vector vertical rules first (immune to watermarks & horizontal header borders!)
    if (Array.isArray(vectorRules) && vectorRules.length > 0 && w > 2 && h > 2) {
      const x0 = xNorm * w;
      const x1 = (xNorm + wNorm) * w;
      const y0 = yNorm * h;
      const y1 = (yNorm + hNorm) * h;
      const minOverlap = Math.max(4, (y1 - y0) * 0.45);
      const rowMid = (y0 + y1) * 0.5;
      for (let i = 0; i < vectorRules.length; i++) {
        const r = vectorRules[i];
        if (!r || !Number.isFinite(r.x)) continue;
        const overlap = Math.min(r.y2, y1 + 2) - Math.max(r.y1, y0 - 2);
        if (overlap < minOverlap && !(r.y1 <= rowMid && r.y2 >= rowMid)) continue;
        if (r.x <= x0 + 3 && r.x >= x0 - w * 0.35) {
          const cand = Math.max(0, (r.x + 1.2) / w);
          if (cellLeft === null || cand > cellLeft) cellLeft = cand;
        }
        if (r.x >= x1 - 3 && r.x <= x1 + w * 0.50) {
          const cand = Math.min(1, (r.x - 1.2) / w);
          if (cellRight === null || cand < cellRight) cellRight = cand;
        }
      }
      if (cellLeft !== null && cellRight !== null && cellRight < cellLeft) {
        cellRight = null;
      }
    }

    // 2. Pixel fallback for scanned/raster PDFs or any missing side
    if (rgbaData && w > 2 && h > 2 && rgbaData.length >= w * h * 4) {
      const x0 = Math.max(1, Math.floor(xNorm * w));
      const x1 = Math.min(w - 2, Math.ceil((xNorm + wNorm) * w));
      const y0 = Math.max(0, Math.floor(yNorm * h));
      const y1 = Math.min(h - 1, Math.ceil((yNorm + hNorm) * h));

      if (cellLeft === null) {
        const leftLimit = Math.max(1, x0 - Math.floor(w * 0.30));
        for (let x = x0 - 1; x >= leftLimit; x--) {
          if (_isVerticalRuleAt(rgbaData, w, h, x, y0, y1)) {
            cellLeft = (x + 1.2) / w;
            break;
          }
        }
      }

      if (cellRight === null) {
        const rightLimit = Math.min(w - 2, x1 + Math.floor(w * 0.45));
        for (let x = x1 + 1; x <= rightLimit; x++) {
          if (_isVerticalRuleAt(rgbaData, w, h, x, y0, y1)) {
            cellRight = Math.max(cellLeft !== null ? cellLeft : 0, (x - 1.2) / w);
            break;
          }
        }
      }
    }
    return { cellLeft, cellRight };
  }

  function clampCoverBounds(xPx, desiredWidthPx, cellLeftNorm, cellRightNorm, pageWidthPx) {
    const pw = Math.max(1, Number(pageWidthPx) || 1);
    let left = Math.max(0, Number(xPx) || 0);
    let right = Math.min(pw, left + Math.max(0, Number(desiredWidthPx) || 0));
    if (typeof cellLeftNorm === 'number' && Number.isFinite(cellLeftNorm) && cellLeftNorm > 0) {
      const minLeft = cellLeftNorm * pw + 0.8;
      if (left < minLeft) left = Math.min(minLeft, right);
    }
    if (typeof cellRightNorm === 'number' && Number.isFinite(cellRightNorm) && cellRightNorm > 0) {
      const maxRight = cellRightNorm * pw - 1.0;
      if (maxRight > left) {
        right = Math.min(right, maxRight);
      }
    }
    return { x: left, width: Math.max(0, right - left) };
  }

  /**
   * Strips leading/trailing whitespace proportionally from a span's bounding box and
   * splits embedded runs of 2+ consecutive spaces or tabs into separate spans so
   * multi-column text inside a single PDF text run becomes independent boxes.
   */
  function _splitSpanByWideSpaces(raw) {
    const str = String(raw && raw.str || '');
    if (!str.trim()) return [];
    const totalLen = Math.max(1, str.length);
    const left0 = Number(raw.leftPx) || 0;
    const width0 = Math.max(4, Number(raw.widthPx) || 4);
    const topPx = Number(raw.topPx) || 0;
    const heightPx = Math.max(8, Number(raw.heightPx) || 12);
    const baselinePx = Number(raw.baselinePx) || (topPx + heightPx * 0.8);
    const ptSize = Math.max(7, Math.min(48, Number(raw.ptSize) || 12));
    const bold = Boolean(raw.bold);
    const italic = Boolean(raw.italic);
    const fontName = raw.fontName || '';
    const fontFamily = raw.fontFamily || '';

    // Split on 2+ spaces or any tab character
    const parts = [];
    const re = /[ \u00A0]{2,}|\t+/g;
    let cursor = 0;
    let m;
    while ((m = re.exec(str)) !== null) {
      if (m.index > cursor) {
        parts.push({ start: cursor, end: m.index, text: str.slice(cursor, m.index) });
      }
      cursor = m.index + m[0].length;
    }
    if (cursor < str.length) {
      parts.push({ start: cursor, end: str.length, text: str.slice(cursor) });
    }

    const out = [];
    for (const seg of parts) {
      const leadWs = (seg.text.match(/^\s*/) || [''])[0].length;
      const trailWs = (seg.text.match(/\s*$/) || [''])[0].length;
      const trimmed = seg.text.trim();
      if (!trimmed) continue;
      const tStart = seg.start + leadWs;
      const tEnd = seg.end - trailWs;
      const fracStart = tStart / totalLen;
      const fracEnd = Math.max(fracStart + 0.001, tEnd / totalLen);
      const spLeft = left0 + width0 * fracStart;
      const spWidth = Math.max(4, width0 * (fracEnd - fracStart));
      out.push({
        str: trimmed,
        rawStr: seg.text,
        leftPx: spLeft,
        topPx,
        rightPx: spLeft + spWidth,
        bottomPx: topPx + heightPx,
        heightPx,
        baselinePx,
        ptSize,
        bold,
        italic,
        fontName,
        fontFamily
      });
    }
    return out;
  }

  /**
   * Pure PDF text-line grouper.
   * Clusters adjacent pdf.js text spans sharing the same baseline while keeping
   * multi-column cells and label/value pairs separated whenever:
   *  - a vertical divider line appears between spans (vector or pixel),
   *  - an embedded run of 2+ spaces or a tab splits a single span,
   *  - horizontal gap exceeds ~1.0x font height (or ~0.52x right after ':'),
   *  - font weight switches between bold and regular (e.g. "Serial No.:" vs "92528902745"), or
   *  - font size jumps > 1.45x.
   *
   * @param {Array<{str:string, leftPx:number, topPx:number, widthPx:number, heightPx:number, baselinePx:number, ptSize:number, bold:boolean, italic:boolean, fontName?:string, fontFamily?:string}>} spans
   * @param {number} viewportWidth
   * @param {number} viewportHeight
   * @param {{rgbaData?:Uint8ClampedArray, width?:number, height?:number, vectorRules?:Array}=} pixelOpts
   */
  function groupSpansIntoLines(spans, viewportWidth, viewportHeight, pixelOpts) {
    const wTotal = Math.max(1, Number(viewportWidth) || 1);
    const hTotal = Math.max(1, Number(viewportHeight) || 1);
    const rgba = pixelOpts && pixelOpts.rgbaData ? pixelOpts.rgbaData : null;
    const pixW = pixelOpts ? Math.floor(Number(pixelOpts.width) || wTotal) : 0;
    const pixH = pixelOpts ? Math.floor(Number(pixelOpts.height) || hTotal) : 0;
    const vectorRules = pixelOpts && Array.isArray(pixelOpts.vectorRules) ? pixelOpts.vectorRules : null;

    const valid = [];
    const srcSpans = spans || [];
    for (let i = 0; i < srcSpans.length; i++) {
      const s = srcSpans[i];
      if (!s || typeof s.str !== 'string' || s.str.trim().length === 0) continue;
      const expanded = _splitSpanByWideSpaces(s);
      for (let j = 0; j < expanded.length; j++) {
        valid.push(expanded[j]);
      }
    }
    valid.sort((a, b) => a.baselinePx - b.baselinePx || a.leftPx - b.leftPx);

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

    // Split each baseline row into column-aware line groups (respecting dividers, gaps, colon & weight!)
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
            fontName: sp.fontName,
            fontFamily: sp.fontFamily,
            leftDividerNorm: null,
            rightDividerNorm: null
          };
          continue;
        }
        const prevPart = current.parts[current.parts.length - 1];
        const refH = Math.max(current.heightPx, sp.heightPx);
        const gap = sp.leftPx - current.rightPx;
        const sizeRatio = Math.max(current.ptSize, sp.ptSize) / Math.max(1, Math.min(current.ptSize, sp.ptSize));
        let divXNorm = -1;
        const rowYTop = Math.min(current.topPx, sp.topPx);
        const rowYBot = Math.max(current.bottomPx, sp.bottomPx);
        const prevAnchor = current.leftPx + Math.min(6, (current.rightPx - current.leftPx) * 0.45);
        const nextAnchor = sp.leftPx + Math.min(6, (sp.rightPx - sp.leftPx) * 0.55);

        // 1. Check exact PDF vector vertical lines first (handles trailing spaces & watermarks 100% accurately!)
        if (vectorRules && vectorRules.length > 0 && nextAnchor > prevAnchor + 2) {
          const vDivX = findVectorDividerX(vectorRules, prevAnchor, nextAnchor, rowYTop, rowYBot);
          if (vDivX >= 0) {
            divXNorm = vDivX / wTotal;
          }
        }
        // 2. Pixel fallback (for scanned/raster PDFs)
        if (divXNorm < 0 && rgba && pixW > 2 && pixH > 2 && sp.leftPx > current.leftPx + 3) {
          const scanPad = Math.min(4, Math.max(1, refH * 0.2));
          const scanStart = Math.max(1, current.rightPx - scanPad);
          const scanEnd = Math.min(pixW - 2, sp.leftPx + scanPad);
          if (scanEnd >= scanStart) {
            const scaleX = pixW / wTotal;
            const scaleY = pixH / hTotal;
            const pDivX = findVerticalDividerX(
              rgba, pixW, pixH,
              scanStart * scaleX,
              scanEnd * scaleX,
              rowYTop * scaleY,
              rowYBot * scaleY
            );
            if (pDivX >= 0) {
              divXNorm = pDivX / pixW;
            }
          }
        }

        const prevTrimmed = prevPart.str.trim();
        const prevRaw = prevPart.rawStr || prevPart.str;
        const nextRaw = sp.rawStr || sp.str;
        const hasSpaceBoundary = gap > refH * 0.08 || /\s$/.test(prevRaw) || /^\s/.test(nextRaw);
        const colonSplit = prevTrimmed.endsWith(':') && gap > refH * 0.52;
        const weightSplit = prevPart.bold !== sp.bold && hasSpaceBoundary;
        const gapSplit = gap > refH * 1.0;

        const shouldBreak = divXNorm >= 0 || gapSplit || colonSplit || weightSplit || sizeRatio > 1.45;
        if (shouldBreak) {
          if (divXNorm >= 0) {
            current.rightDividerNorm = Math.max(0, divXNorm - 1.2 / wTotal);
          }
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
            fontName: sp.fontName,
            fontFamily: sp.fontFamily,
            leftDividerNorm: divXNorm >= 0 ? Math.min(1, divXNorm + 1.2 / wTotal) : null,
            rightDividerNorm: null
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
    let w = Math.max(0.015, Math.min(1 - x, (group.rightPx - group.leftPx + 1) / wTotal));
    if (group.rightDividerNorm !== null && group.rightDividerNorm > x) {
      w = Math.max(0.012, Math.min(w, group.rightDividerNorm - x));
    }
    const h = Math.max(0.014, Math.min(1 - y, (group.bottomPx - group.topPx) / hTotal));
    return {
      text,
      x,
      y,
      w,
      h,
      size: Math.round(group.ptSize * 10) / 10,
      bold: group.boldCount >= Math.ceil(group.parts.length / 2),
      italic: group.italicCount >= Math.ceil(group.parts.length / 2),
      fontName: group.fontName,
      fontFamily: detectCssFontFamily(group.fontName, group.fontFamily),
      cellLeft: group.leftDividerNorm,
      cellRight: group.rightDividerNorm
    };
  }

  function normalizeHexColor(val, fallback = '#FFFFFF') {
    const raw = String(val ?? '').trim();
    if (/^#[0-9a-fA-F]{6}$/.test(raw)) return raw.toUpperCase();
    if (/^[0-9a-fA-F]{6}$/.test(raw)) return '#' + raw.toUpperCase();
    if (/^#[0-9a-fA-F]{3}$/.test(raw)) {
      return ('#' + raw[1] + raw[1] + raw[2] + raw[2] + raw[3] + raw[3]).toUpperCase();
    }
    const rgbMatch = raw.match(/^rgba?\(\s*(\d{1,3})\s*,\s*(\d{1,3})\s*,\s*(\d{1,3})(?:\s*,\s*([\d.]+))?\s*\)$/i);
    if (rgbMatch) {
      const r = Math.max(0, Math.min(255, Number(rgbMatch[1])));
      const g = Math.max(0, Math.min(255, Number(rgbMatch[2])));
      const b = Math.max(0, Math.min(255, Number(rgbMatch[3])));
      const toHex = (n) => n.toString(16).padStart(2, '0').toUpperCase();
      return `#${toHex(r)}${toHex(g)}${toHex(b)}`;
    }
    return fallback;
  }

  function _toHexByte(n) {
    const v = Number.isFinite(n) ? Math.max(0, Math.min(255, Math.round(n))) : 255;
    return v.toString(16).padStart(2, '0').toUpperCase();
  }

  /**
   * Samples surrounding pixels around a bounding box and computes the median background RGB hex.
   * Always floors dimensions to integers, rejects NaN bytes, treats transparent pixels as white paper,
   * and protects against dark table borders or glyph ink turning background patches black.
   */
  function sampleMedianBackgroundHex(rgbaData, width, height, xNorm, yNorm, wNorm, hNorm) {
    const w = Math.floor(Number(width) || 0);
    const h = Math.floor(Number(height) || 0);
    if (!rgbaData || w <= 0 || h <= 0 || rgbaData.length < w * h * 4) return '#FFFFFF';

    const x0 = Math.max(0, Math.min(w - 1, Math.floor(xNorm * w)));
    const y0 = Math.max(0, Math.min(h - 1, Math.floor(yNorm * h)));
    const x1 = Math.max(x0, Math.min(w - 1, Math.ceil((xNorm + wNorm) * w)));
    const y1 = Math.max(y0, Math.min(h - 1, Math.ceil((yNorm + hNorm) * h)));

    const pad = Math.max(2, Math.round(Math.min(w, h) * 0.004));
    const samples = [];

    const pushPixel = (px, py) => {
      const ix = Math.floor(px);
      const iy = Math.floor(py);
      if (ix < 0 || iy < 0 || ix >= w || iy >= h) return;
      const idx = (iy * w + ix) * 4;
      const r = rgbaData[idx];
      const g = rgbaData[idx + 1];
      const b = rgbaData[idx + 2];
      const a = rgbaData[idx + 3];
      if (!Number.isFinite(r) || !Number.isFinite(g) || !Number.isFinite(b) || !Number.isFinite(a)) return;
      // Treat transparent pixels as white paper so transparent canvases never yield dark bars
      if (a < 180) {
        samples.push({ r: 255, g: 255, b: 255, lum: 1 });
        return;
      }
      const lum = (0.299 * r + 0.587 * g + 0.114 * b) / 255;
      samples.push({ r, g, b, lum });
    };

    const stepX = Math.max(1, Math.floor((x1 - x0) / 24));
    const topY = Math.max(0, y0 - pad);
    const botY = Math.min(h - 1, y1 + pad);
    for (let x = Math.max(0, x0 - pad); x <= Math.min(w - 1, x1 + pad); x += stepX) {
      pushPixel(x, topY);
      pushPixel(x, botY);
    }
    const midY = Math.floor((y0 + y1) / 2);
    pushPixel(Math.max(0, x0 - pad), midY);
    pushPixel(Math.max(0, x0 - pad - 1), midY);
    pushPixel(Math.min(w - 1, x1 + pad), midY);
    pushPixel(Math.min(w - 1, x1 + pad + 1), midY);

    if (!samples.length) return '#FFFFFF';

    // Prefer lighter background pixels over dark borders/glyphs
    const bright = samples.filter((s) => s.lum >= 0.45);
    let pool = bright;
    if (bright.length < 3) {
      // Only accept a genuinely dark background if almost every halo pixel is dark (e.g. dark banner)
      const darkRatio = samples.filter((s) => s.lum < 0.35).length / samples.length;
      if (darkRatio < 0.85) return '#FFFFFF';
      pool = samples;
    }

    // Watermark protection: if a diagonal gray watermark crosses white paper,
    // halo pixels mix white (>= 0.94 lum) with gray instead of being uniformly shaded.
    const lums = pool.map((s) => s.lum).sort((a, b) => a - b);
    const whiteCount = lums.filter((l) => l >= 0.94).length;
    const p10 = lums[Math.floor(lums.length * 0.10)];
    const p90 = lums[Math.min(lums.length - 1, Math.floor(lums.length * 0.90))];
    if (whiteCount / lums.length >= 0.15 || (p90 - p10) > 0.10) {
      return '#FFFFFF';
    }

    const rs = pool.map((s) => s.r).sort((a, b) => a - b);
    const gs = pool.map((s) => s.g).sort((a, b) => a - b);
    const bs = pool.map((s) => s.b).sort((a, b) => a - b);
    const mid = Math.floor(pool.length / 2);
    return `#${_toHexByte(rs[mid])}${_toHexByte(gs[mid])}${_toHexByte(bs[mid])}`;
  }

  /**
   * Samples the dominant glyph ink color inside a detected line box relative to bgHex.
   * Preserves colored headings (e.g. purple/blue/orange titles) while keeping body text dark.
   */
  function sampleTextInkHex(rgbaData, width, height, xNorm, yNorm, wNorm, hNorm, bgHex = '#FFFFFF') {
    const w = Math.floor(Number(width) || 0);
    const h = Math.floor(Number(height) || 0);
    if (!rgbaData || w <= 0 || h <= 0 || rgbaData.length < w * h * 4) return '#111827';

    const bgNorm = normalizeHexColor(bgHex, '#FFFFFF');
    const bgR = parseInt(bgNorm.slice(1, 3), 16);
    const bgG = parseInt(bgNorm.slice(3, 5), 16);
    const bgB = parseInt(bgNorm.slice(5, 7), 16);

    const x0 = Math.max(0, Math.min(w - 1, Math.floor((xNorm + wNorm * 0.04) * w)));
    const x1 = Math.max(x0, Math.min(w - 1, Math.ceil((xNorm + wNorm * 0.96) * w)));
    const y0 = Math.max(0, Math.min(h - 1, Math.floor((yNorm + hNorm * 0.14) * h)));
    const y1 = Math.max(y0, Math.min(h - 1, Math.ceil((yNorm + hNorm * 0.86) * h)));

    const stepX = Math.max(1, Math.floor((x1 - x0) / 48));
    const stepY = Math.max(1, Math.floor((y1 - y0) / 14));
    const inkCandidates = [];

    for (let y = y0; y <= y1; y += stepY) {
      for (let x = x0; x <= x1; x += stepX) {
        const idx = (y * w + x) * 4;
        const r = rgbaData[idx];
        const g = rgbaData[idx + 1];
        const b = rgbaData[idx + 2];
        const a = rgbaData[idx + 3];
        if (!Number.isFinite(r) || !Number.isFinite(g) || !Number.isFinite(b) || !Number.isFinite(a) || a < 200) continue;
        const dist = Math.hypot(r - bgR, g - bgG, b - bgB);
        if (dist >= 65) inkCandidates.push({ r, g, b, dist });
      }
    }

    if (inkCandidates.length < 4) return '#111827';
    // Focus on strongest glyph core pixels (top 40% contrast) to avoid anti-aliased fringe
    inkCandidates.sort((a, b) => b.dist - a.dist);
    const core = inkCandidates.slice(0, Math.max(4, Math.ceil(inkCandidates.length * 0.4)));
    const rs = core.map((s) => s.r).sort((a, b) => a - b);
    const gs = core.map((s) => s.g).sort((a, b) => a - b);
    const bs = core.map((s) => s.b).sort((a, b) => a - b);
    const mid = Math.floor(core.length / 2);
    return `#${_toHexByte(rs[mid])}${_toHexByte(gs[mid])}${_toHexByte(bs[mid])}`;
  }

  function isReplaceAnnotationModified(ann) {
    if (!ann || ann.kind !== 'replace') return true;
    const origText = ann.origText !== undefined ? String(ann.origText) : null;
    if (origText === null) return true; // Legacy annotation without snapshot: keep
    if (String(ann.text ?? '').replace(/×$/, '').trim() !== origText.trim()) return true;
    if (ann.origSize !== undefined && Math.abs((Number(ann.size) || 12) - Number(ann.origSize)) > 0.25) return true;
    if (ann.origBold !== undefined && Boolean(ann.bold) !== Boolean(ann.origBold)) return true;
    if (ann.origItalic !== undefined && Boolean(ann.italic) !== Boolean(ann.origItalic)) return true;
    if (ann.origUnderline !== undefined && Boolean(ann.underline) !== Boolean(ann.origUnderline)) return true;
    if (ann.origColor !== undefined) {
      const c1 = normalizeHexColor(ann.color, '#111827');
      const c2 = normalizeHexColor(ann.origColor, '#111827');
      if (c1 !== c2) return true;
    }
    if (ann.origFont !== undefined && String(ann.font || '') !== String(ann.origFont || '')) return true;
    return false;
  }

  function sanitizeAnnotationColors(ann) {
    if (!ann || typeof ann !== 'object') return ann;
    if (ann.kind === 'replace') {
      ann.bgColor = normalizeHexColor(ann.bgColor, '#FFFFFF');
      ann.color = normalizeHexColor(ann.color, '#111827');
    } else if (ann.kind === 'text') {
      ann.color = normalizeHexColor(ann.color, '#111827');
    }
    return ann;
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

  function hexToRgbTuple(hex, fallbackRgb = [0.07, 0.09, 0.15]) {
    const clean = normalizeHexColor(hex, '').replace('#', '');
    if (clean.length !== 6) return Array.isArray(fallbackRgb) ? fallbackRgb : [0.07, 0.09, 0.15];
    const r = parseInt(clean.slice(0, 2), 16) / 255;
    const g = parseInt(clean.slice(2, 4), 16) / 255;
    const b = parseInt(clean.slice(4, 6), 16) / 255;
    if (!Number.isFinite(r) || !Number.isFinite(g) || !Number.isFinite(b)) {
      return Array.isArray(fallbackRgb) ? fallbackRgb : [0.07, 0.09, 0.15];
    }
    return [r, g, b];
  }

  const BOLD_NAME_RE = /(?:bold|black|heavy|semibold|semi[-_ ]?bold|demibold|demi|extrabold|extra[-_ ]?bold|ultrabold|xbold|boldmt|bolditalic|boldoblique|(?:^|[-_, +])bd(?:$|[-_, +0-9])|(?:^|[-_, ])w[6-9](?:$|[-_, ])|(?:^|[-_, ])[6-9]00(?:$|[-_, ]))/i;
  const REGULAR_NAME_RE = /(?:regular|normal|book|light|thin|roman|hairline|extralight|ultralight)/i;
  const ITALIC_NAME_RE = /(?:italic|oblique|slanted|(?:^|[-_, +])it(?:$|[-_, +0-9]))/i;

  function detectBoldFromFontMeta(fontKey, realFontName, fontFamily, fontWeight, fontFlags) {
    if (fontFlags && (fontFlags.bold === true || fontFlags.forceBold === true || fontFlags.black === true)) {
      return true;
    }
    const wStr = String(fontWeight || '').trim().toLowerCase();
    if (wStr === 'bold' || wStr === 'bolder') return true;
    const wNum = Number(fontWeight);
    if (Number.isFinite(wNum) && wNum >= 600) return true;
    const candidates = [realFontName, fontFamily, fontKey];
    for (let i = 0; i < candidates.length; i++) {
      const c = String(candidates[i] || '').trim();
      if (c && BOLD_NAME_RE.test(c)) return true;
    }
    return false;
  }

  function hasExplicitFontWeight(fontKey, realFontName, fontFamily, fontWeight, fontFlags) {
    if (detectBoldFromFontMeta(fontKey, realFontName, fontFamily, fontWeight, fontFlags)) return true;
    const wStr = String(fontWeight || '').trim().toLowerCase();
    if (wStr === 'normal' || wStr === 'regular' || wStr === 'lighter') return true;
    const wNum = Number(fontWeight);
    if (Number.isFinite(wNum) && wNum > 0) return true;
    const candidates = [realFontName, fontFamily, fontKey];
    for (let i = 0; i < candidates.length; i++) {
      const c = String(candidates[i] || '').trim();
      if (c && REGULAR_NAME_RE.test(c)) return true;
    }
    return false;
  }

  function detectItalicFromFontMeta(fontKey, realFontName, fontFamily, fontFlags) {
    if (fontFlags && fontFlags.italic === true) return true;
    const candidates = [realFontName, fontFamily, fontKey];
    for (let i = 0; i < candidates.length; i++) {
      const c = String(candidates[i] || '').trim();
      if (c && ITALIC_NAME_RE.test(c)) return true;
    }
    return false;
  }

  function detectBoldFromPixels(rgbaData, width, height, xNorm, yNorm, wNorm, hNorm) {
    const w = Math.floor(Number(width) || 0);
    const h = Math.floor(Number(height) || 0);
    if (!rgbaData || w <= 4 || h <= 4 || rgbaData.length < w * h * 4) return false;
    const x0 = Math.max(1, Math.floor(xNorm * w));
    const x1 = Math.min(w - 2, Math.ceil((xNorm + wNorm) * w));
    const y0 = Math.max(1, Math.floor(yNorm * h));
    const y1 = Math.min(h - 2, Math.ceil((yNorm + hNorm) * h));
    if (x1 - x0 < 6 || y1 - y0 < 6) return false;
    let ink = 0;
    let thick = 0;
    let total = 0;
    for (let y = y0; y <= y1; y++) {
      for (let x = x0; x <= x1; x++) {
        total++;
        const lum = _pixelLum(rgbaData, w, h, x, y);
        if (lum < 0.42) {
          ink++;
          const leftLum = _pixelLum(rgbaData, w, h, x - 1, y);
          const rightLum = _pixelLum(rgbaData, w, h, x + 1, y);
          if (leftLum < 0.45 && rightLum < 0.45) thick++;
        }
      }
    }
    if (ink < 18 || total === 0) return false;
    return (ink / total) >= 0.24 && (thick / ink) >= 0.44;
  }

  const api = {
    resolveFontFamilyKey,
    detectCssFontFamily,
    detectBoldFromFontMeta,
    hasExplicitFontWeight,
    detectItalicFromFontMeta,
    detectBoldFromPixels,
    findVectorDividerX,
    findVerticalDividerX,
    findCellHorizontalBounds,
    clampCoverBounds,
    groupSpansIntoLines,
    normalizeHexColor,
    sampleMedianBackgroundHex,
    sampleTextInkHex,
    isReplaceAnnotationModified,
    sanitizeAnnotationColors,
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

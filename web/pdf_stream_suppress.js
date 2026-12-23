(function (global) {
  'use strict';

  // ---- Pure 2D affine matrix helpers (PDF row-vector convention: [x y 1] * M) ----
  function mulMat(m1, m2) {
    return [
      m1[0] * m2[0] + m1[1] * m2[2],
      m1[0] * m2[1] + m1[1] * m2[3],
      m1[2] * m2[0] + m1[3] * m2[2],
      m1[2] * m2[1] + m1[3] * m2[3],
      m1[4] * m2[0] + m1[5] * m2[2] + m2[4],
      m1[4] * m2[1] + m1[5] * m2[3] + m2[5]
    ];
  }

  function applyMat(m, x, y) {
    return [x * m[0] + y * m[2] + m[4], x * m[1] + y * m[3] + m[5]];
  }

  function pdfPointToVisualNorm(px, py, box, rotDeg) {
    const x0 = Number(box.x) || 0;
    const y0 = Number(box.y) || 0;
    const w = Math.max(1, Number(box.width) || 595);
    const h = Math.max(1, Number(box.height) || 842);
    const ux = px - x0;
    const uy = py - y0;
    const rot = (((Number(rotDeg) || 0) % 360) + 360) % 360;
    let vx, vyTop, dispW, dispH;
    if (rot === 90) {
      vx = uy;
      vyTop = ux;
      dispW = h;
      dispH = w;
    } else if (rot === 180) {
      vx = w - ux;
      vyTop = uy;
      dispW = w;
      dispH = h;
    } else if (rot === 270) {
      vx = h - uy;
      vyTop = w - ux;
      dispW = h;
      dispH = w;
    } else {
      vx = ux;
      vyTop = h - uy;
      dispW = w;
      dispH = h;
    }
    return { x: vx / dispW, y: vyTop / dispH, dispW, dispH };
  }

  // ---- Vector Vertical Rule Extraction from pdf.js OperatorList ----
  /**
   * Extracts vertical table divider line segments directly from a pdf.js page OperatorList.
   * Immune to watermarks, horizontal header borders, and anti-aliasing!
   * Returns Array<{x:number, y1:number, y2:number}> in viewport pixel coordinates.
   */
  function extractVerticalRulesFromOperatorList(opList, opsMap, viewportTransform, minLenPx) {
    const rules = [];
    if (!opList || !Array.isArray(opList.fnArray) || !opsMap || !viewportTransform) return rules;
    const minLen = Math.max(8, Number(minLenPx) || 12);
    const fnArr = opList.fnArray;
    const argsArr = opList.argsArray || [];

    const OPS_SAVE = opsMap.save;
    const OPS_RESTORE = opsMap.restore;
    const OPS_TRANSFORM = opsMap.transform;
    const OPS_CONSTRUCT_PATH = opsMap.constructPath;
    const OPS_MOVE_TO = opsMap.moveTo;
    const OPS_LINE_TO = opsMap.lineTo;
    const OPS_RECT = opsMap.rectangle;
    const OPS_STROKE = opsMap.stroke;
    const OPS_CLOSE_STROKE = opsMap.closeStroke;
    const OPS_FILL = opsMap.fill;
    const OPS_EO_FILL = opsMap.eoFill;
    const OPS_FILL_STROKE = opsMap.fillStroke;
    const OPS_EO_FILL_STROKE = opsMap.eoFillStroke;
    const OPS_CLOSE_FILL_STROKE = opsMap.closeFillStroke;
    const OPS_CLOSE_EO_FILL_STROKE = opsMap.closeEOFillStroke;
    const OPS_END_PATH = opsMap.endPath;

    let ctm = viewportTransform.slice(0, 6);
    const stack = [];
    let pendingVerts = [];
    let pendingRectVerts = [];
    let curX = 0, curY = 0;
    let startX = 0, startY = 0;

    const pushSeg = (target, x1, y1, x2, y2) => {
      const p1 = applyMat(ctm, x1, y1);
      const p2 = applyMat(ctm, x2, y2);
      const dx = Math.abs(p2[0] - p1[0]);
      const dy = Math.abs(p2[1] - p1[1]);
      if (dx <= 2.2 && dy >= minLen) {
        target.push({
          x: (p1[0] + p2[0]) * 0.5,
          y1: Math.min(p1[1], p2[1]),
          y2: Math.max(p1[1], p2[1])
        });
      }
    };

    const pushRect = (x, y, w, h) => {
      const p1 = applyMat(ctm, x, y);
      const p2 = applyMat(ctm, x + w, y + h);
      const rw = Math.abs(p2[0] - p1[0]);
      const rh = Math.abs(p2[1] - p1[1]);
      // Thin filled vertical bar rule (many generators like ReportLab/Excel/Chrome draw borders as thin rects!)
      if (rw <= 4.0 && rh >= minLen) {
        pendingRectVerts.push({
          x: (p1[0] + p2[0]) * 0.5,
          y1: Math.min(p1[1], p2[1]),
          y2: Math.max(p1[1], p2[1])
        });
      } else if (rw > 4.0 && rh >= minLen) {
        // Regular stroked table cell rectangle -> record its left & right vertical edges
        pushSeg(pendingVerts, x, y, x, y + h);
        pushSeg(pendingVerts, x + w, y, x + w, y + h);
      }
    };

    const flushStroke = () => {
      for (const s of pendingVerts) rules.push(s);
      for (const s of pendingRectVerts) rules.push(s);
      pendingVerts = [];
      pendingRectVerts = [];
    };

    const flushFill = () => {
      // Filled thin rectangles act as vertical borders; filled big rectangles are just backgrounds
      for (const s of pendingRectVerts) rules.push(s);
      pendingVerts = [];
      pendingRectVerts = [];
    };

    for (let i = 0; i < fnArr.length; i++) {
      const fn = fnArr[i];
      const args = argsArr[i];
      if (fn === OPS_SAVE) {
        stack.push(ctm.slice());
      } else if (fn === OPS_RESTORE) {
        if (stack.length) ctm = stack.pop();
      } else if (fn === OPS_TRANSFORM && args && args.length >= 6) {
        ctm = mulMat(args, ctm);
      } else if (fn === OPS_CONSTRUCT_PATH && args && args.length >= 2) {
        const subOps = args[0] || [];
        const coords = args[1] || [];
        let ci = 0;
        for (let k = 0; k < subOps.length; k++) {
          const sop = subOps[k];
          if (sop === OPS_MOVE_TO) {
            curX = coords[ci++];
            curY = coords[ci++];
            startX = curX;
            startY = curY;
          } else if (sop === OPS_LINE_TO) {
            const nx = coords[ci++];
            const ny = coords[ci++];
            pushSeg(pendingVerts, curX, curY, nx, ny);
            curX = nx;
            curY = ny;
          } else if (sop === opsMap.curveTo) {
            ci += 4;
            curX = coords[ci++];
            curY = coords[ci++];
          } else if (sop === opsMap.curveTo2 || sop === opsMap.curveTo3) {
            ci += 2;
            curX = coords[ci++];
            curY = coords[ci++];
          } else if (sop === opsMap.closePath) {
            pushSeg(pendingVerts, curX, curY, startX, startY);
            curX = startX;
            curY = startY;
          } else if (sop === OPS_RECT) {
            const rx = coords[ci++];
            const ry = coords[ci++];
            const rw = coords[ci++];
            const rh = coords[ci++];
            pushRect(rx, ry, rw, rh);
          }
        }
      } else if (fn === OPS_STROKE || fn === OPS_CLOSE_STROKE) {
        flushStroke();
      } else if (fn === OPS_FILL_STROKE || fn === OPS_EO_FILL_STROKE || fn === OPS_CLOSE_FILL_STROKE || fn === OPS_CLOSE_EO_FILL_STROKE) {
        flushStroke();
      } else if (fn === OPS_FILL || fn === OPS_EO_FILL) {
        flushFill();
      } else if (fn === OPS_END_PATH) {
        pendingVerts = [];
        pendingRectVerts = [];
      }
    }

    // Deduplicate nearly identical overlapping segments
    if (rules.length <= 1) return rules;
    rules.sort((a, b) => a.x - b.x || a.y1 - b.y1);
    const merged = [];
    for (const r of rules) {
      const prev = merged[merged.length - 1];
      if (prev && Math.abs(prev.x - r.x) <= 1.6 && r.y1 <= prev.y2 + 2) {
        prev.x = (prev.x + r.x) * 0.5;
        prev.y2 = Math.max(prev.y2, r.y2);
      } else {
        merged.push({ x: r.x, y1: r.y1, y2: r.y2 });
      }
    }
    return merged;
  }

  // ---- Pure PDF Content Stream Tokenizer ----
  function _isWs(ch) {
    return ch === 0x20 || ch === 0x09 || ch === 0x0A || ch === 0x0D || ch === 0x0C || ch === 0x00;
  }
  function _isDelim(ch) {
    // ()<>[]{}/%
    return ch === 0x28 || ch === 0x29 || ch === 0x3C || ch === 0x3E ||
      ch === 0x5B || ch === 0x5D || ch === 0x7B || ch === 0x7D ||
      ch === 0x2F || ch === 0x25;
  }

  function tokenizeContentStream(src) {
    const tokens = [];
    const n = src.length;
    let i = 0;

    while (i < n) {
      const start = i;
      const c = src.charCodeAt(i);
      if (_isWs(c)) {
        i++;
        continue;
      }
      // Comment
      if (c === 0x25 /* % */) {
        while (i < n && src.charCodeAt(i) !== 0x0A && src.charCodeAt(i) !== 0x0D) i++;
        continue;
      }
      // Literal string (...)
      if (c === 0x28 /* ( */) {
        let depth = 1;
        i++;
        while (i < n && depth > 0) {
          const ch = src.charCodeAt(i);
          if (ch === 0x5C /* \ */) {
            i += 2;
            continue;
          }
          if (ch === 0x28) depth++;
          else if (ch === 0x29) depth--;
          i++;
        }
        tokens.push({ type: 'str', raw: src.slice(start, i) });
        continue;
      }
      // Dict << ... >> or hex string < ... >
      if (c === 0x3C /* < */) {
        if (i + 1 < n && src.charCodeAt(i + 1) === 0x3C) {
          let depth = 1;
          i += 2;
          while (i < n && depth > 0) {
            const ch = src.charCodeAt(i);
            if (ch === 0x3C && i + 1 < n && src.charCodeAt(i + 1) === 0x3C) {
              depth++;
              i += 2;
            } else if (ch === 0x3E && i + 1 < n && src.charCodeAt(i + 1) === 0x3E) {
              depth--;
              i += 2;
            } else if (ch === 0x28) {
              let sd = 1;
              i++;
              while (i < n && sd > 0) {
                if (src.charCodeAt(i) === 0x5C) { i += 2; continue; }
                if (src.charCodeAt(i) === 0x28) sd++;
                else if (src.charCodeAt(i) === 0x29) sd--;
                i++;
              }
            } else {
              i++;
            }
          }
          tokens.push({ type: 'dict', raw: src.slice(start, i) });
        } else {
          i++;
          while (i < n && src.charCodeAt(i) !== 0x3E) i++;
          if (i < n) i++;
          tokens.push({ type: 'hex', raw: src.slice(start, i) });
        }
        continue;
      }
      // Array [ ... ]
      if (c === 0x5B /* [ */) {
        const items = [];
        i++;
        let depth = 1;
        while (i < n && depth > 0) {
          const ch = src.charCodeAt(i);
          if (_isWs(ch)) { i++; continue; }
          if (ch === 0x5D /* ] */) { depth--; i++; break; }
          if (ch === 0x25 /* % */) {
            while (i < n && src.charCodeAt(i) !== 0x0A && src.charCodeAt(i) !== 0x0D) i++;
            continue;
          }
          const isStart = i;
          if (ch === 0x28 /* ( */) {
            let sd = 1;
            i++;
            while (i < n && sd > 0) {
              if (src.charCodeAt(i) === 0x5C) { i += 2; continue; }
              if (src.charCodeAt(i) === 0x28) sd++;
              else if (src.charCodeAt(i) === 0x29) sd--;
              i++;
            }
            items.push({ type: 'str', raw: src.slice(isStart, i) });
          } else if (ch === 0x3C /* < */) {
            i++;
            while (i < n && src.charCodeAt(i) !== 0x3E) i++;
            if (i < n) i++;
            items.push({ type: 'hex', raw: src.slice(isStart, i) });
          } else {
            while (i < n && !_isWs(src.charCodeAt(i)) && !_isDelim(src.charCodeAt(i))) i++;
            const raw = src.slice(isStart, i);
            if (!raw) { i++; continue; }
            const num = Number(raw);
            items.push(Number.isFinite(num) && /^[-+]?(?:\d+\.?\d*|\.\d+)$/.test(raw)
              ? { type: 'num', raw, val: num }
              : { type: 'other', raw });
          }
        }
        tokens.push({ type: 'arr', raw: src.slice(start, i), items });
        continue;
      }
      // Name /Foo
      if (c === 0x2F /* / */) {
        i++;
        while (i < n && !_isWs(src.charCodeAt(i)) && !_isDelim(src.charCodeAt(i))) i++;
        tokens.push({ type: 'name', raw: src.slice(start, i) });
        continue;
      }
      // Other delimiter stray byte
      if (_isDelim(c)) {
        i++;
        tokens.push({ type: 'delim', raw: src.slice(start, i) });
        continue;
      }
      // Number or operator/word
      while (i < n && !_isWs(src.charCodeAt(i)) && !_isDelim(src.charCodeAt(i))) i++;
      const raw = src.slice(start, i);
      if (/^[-+]?(?:\d+\.?\d*|\.\d+)$/.test(raw)) {
        tokens.push({ type: 'num', raw, val: Number(raw) });
      } else {
        tokens.push({ type: 'op', raw });
      }
    }
    return tokens;
  }

  function estimateTokenGlyphCount(tok) {
    if (!tok) return 0;
    if (tok.type === 'str') {
      const inner = tok.raw.slice(1, -1);
      let count = 0;
      for (let i = 0; i < inner.length; i++) {
        if (inner.charCodeAt(i) === 0x5C /* \ */) {
          // Octal escape \ddd or single char escape
          const next = inner.charCodeAt(i + 1);
          if (next >= 0x30 && next <= 0x37) {
            i++;
            if (i + 1 < inner.length && inner.charCodeAt(i + 1) >= 0x30 && inner.charCodeAt(i + 1) <= 0x37) i++;
            if (i + 1 < inner.length && inner.charCodeAt(i + 1) >= 0x30 && inner.charCodeAt(i + 1) <= 0x37) i++;
          } else {
            i++;
          }
        }
        count++;
      }
      return count;
    }
    if (tok.type === 'hex') {
      const hex = tok.raw.slice(1, -1).replace(/\s+/g, '');
      if (hex.length >= 4 && hex.length % 4 === 0) {
        // Heuristic: Identity-H 2-byte CID fonts vs 1-byte WinAnsi hex
        // Most CID glyphs in invoices have leading 00xx pairs
        let zeroHigh = 0;
        const pairs = hex.length / 4;
        for (let p = 0; p < pairs; p++) {
          if (hex.slice(p * 4, p * 4 + 2) === '00') zeroHigh++;
        }
        return zeroHigh >= pairs * 0.5 ? pairs : hex.length / 2;
      }
      return Math.max(1, Math.floor(hex.length / 2));
    }
    return 0;
  }

  function _matchesTargetRegion(nx, ny, segWidthNorm, target) {
    if (!target) return false;
    const ty = Number(target.y) || 0;
    const th = Math.max(0.012, Number(target.h) || 0.02);
    const padY = Math.max(0.004, th * 0.35);
    // Baseline usually lies near bottom of bbox (0.72..0.95 of h)
    if (ny < ty - padY * 0.5 || ny > ty + th + padY) return false;

    const tx = Number(target.x) || 0;
    const tw = Math.max(0.012, Number(target.w) || 0.05);
    const minAllowedX = (typeof target.cellLeft === 'number' && Number.isFinite(target.cellLeft) && target.cellLeft > 0)
      ? Math.max(target.cellLeft - 0.003, tx - 0.012)
      : tx - 0.010;
    const maxAllowedX = (typeof target.cellRight === 'number' && Number.isFinite(target.cellRight) && target.cellRight > tx)
      ? Math.min(target.cellRight + 0.002, tx + tw + 0.010)
      : tx + tw + 0.010;

    // Anchor must start inside the target line's horizontal bounds so adjacent columns are NEVER touched
    if (nx < minAllowedX || nx > maxAllowedX) return false;
    return true;
  }

  function _splitTjArrayByGap(items) {
    // Splits a TJ array into column segments whenever a large negative kerning jump (<= -180) appears
    const segs = [];
    let cur = [];
    for (const it of items) {
      if (it.type === 'num' && it.val <= -180 && cur.length > 0 && cur.some((x) => x.type === 'str' || x.type === 'hex')) {
        segs.push(cur);
        cur = [it];
      } else {
        cur.push(it);
      }
    }
    if (cur.length > 0) segs.push(cur);
    return segs;
  }

  function _renderOperand(tok) {
    if (tok.type === 'arr') {
      return '[' + tok.items.map((x) => x.raw).join(' ') + ']';
    }
    return tok.raw;
  }

  /**
   * Rewrites a PDF content stream string so text drawing operators matching any target
   * edit region are wrapped in `3 Tr ... <prevTr> Tr` (invisible text render mode).
   * Watermarks, vertical borders, shaded backgrounds, and adjacent columns stay 100% intact!
   *
   * @param {string} contentStr Latin-1 decoded PDF content stream
   * @param {Array<{id:string, x:number, y:number, w:number, h:number, cellLeft?:number|null, cellRight?:number|null}>} targets
   * @param {{x:number, y:number, width:number, height:number}} pageBox
   * @param {number} pageRotDeg
   * @returns {{ output: string, matchedIds: string[], changed: boolean }}
   */
  function applyTextSuppressionToStream(contentStr, targets, pageBox, pageRotDeg) {
    if (!contentStr || !Array.isArray(targets) || targets.length === 0) {
      return { output: contentStr || '', matchedIds: [], changed: false };
    }
    const tokens = tokenizeContentStream(contentStr);
    const matchedSet = new Set();
    const out = [];
    let operands = [];

    let ctm = [1, 0, 0, 1, 0, 0];
    let textMode = 0; // Tr
    let fontSize = 12;
    let hScale = 1.0; // Tz / 100
    let charSpace = 0; // Tc
    let leading = 0; // TL
    let tm = [1, 0, 0, 1, 0, 0];
    let tlm = [1, 0, 0, 1, 0, 0];
    const gsStack = [];
    let changed = false;

    const flushOperands = () => {
      for (const opd of operands) out.push(_renderOperand(opd));
      operands = [];
    };

    const advanceTextX = (glyphs, tjAdj) => {
      const avgW = 0.50;
      const dx = (glyphs * (fontSize * avgW + charSpace) + (-tjAdj / 1000) * fontSize) * hScale;
      tm = mulMat([1, 0, 0, 1, dx, 0], tm);
      return dx;
    };

    const curVisualPos = () => {
      const trm = mulMat(tm, ctm);
      const vis = pdfPointToVisualNorm(trm[4], trm[5], pageBox, pageRotDeg);
      return { nx: vis.x, ny: vis.y, dispW: vis.dispW, dispH: vis.dispH, trm };
    };

    const checkTargets = (nx, ny, segWNorm) => {
      const hits = [];
      for (const t of targets) {
        if (_matchesTargetRegion(nx, ny, segWNorm, t)) hits.push(t.id);
      }
      return hits;
    };

    const emitSuppressed = (rawEmit) => {
      if (textMode !== 3) {
        out.push('3 Tr');
        out.push(rawEmit);
        out.push(`${textMode} Tr`);
      } else {
        out.push(rawEmit);
      }
      changed = true;
    };

    for (let i = 0; i < tokens.length; i++) {
      const tok = tokens[i];
      if (tok.type !== 'op') {
        operands.push(tok);
        continue;
      }
      const op = tok.raw;

      // Graphics state
      if (op === 'q') {
        gsStack.push({ ctm: ctm.slice(), textMode, fontSize, hScale, charSpace, leading });
        flushOperands();
        out.push(op);
      } else if (op === 'Q') {
        if (gsStack.length) {
          const st = gsStack.pop();
          ctm = st.ctm;
          textMode = st.textMode;
          fontSize = st.fontSize;
          hScale = st.hScale;
          charSpace = st.charSpace;
          leading = st.leading;
        }
        flushOperands();
        out.push(op);
      } else if (op === 'cm' && operands.length >= 6) {
        const vals = operands.slice(-6).map((x) => x.val);
        if (vals.every(Number.isFinite)) ctm = mulMat(vals, ctm);
        flushOperands();
        out.push(op);
      } else if (op === 'BT') {
        tm = [1, 0, 0, 1, 0, 0];
        tlm = [1, 0, 0, 1, 0, 0];
        flushOperands();
        out.push(op);
      } else if (op === 'ET') {
        flushOperands();
        out.push(op);
      } else if (op === 'Tf' && operands.length >= 2) {
        const sz = operands[operands.length - 1].val;
        if (Number.isFinite(sz) && sz > 0) fontSize = sz;
        flushOperands();
        out.push(op);
      } else if (op === 'Tr' && operands.length >= 1) {
        const m = operands[operands.length - 1].val;
        if (Number.isFinite(m)) textMode = Math.round(m);
        flushOperands();
        out.push(op);
      } else if (op === 'Tz' && operands.length >= 1) {
        const z = operands[operands.length - 1].val;
        if (Number.isFinite(z) && z > 0) hScale = z / 100;
        flushOperands();
        out.push(op);
      } else if (op === 'Tc' && operands.length >= 1) {
        const cs = operands[operands.length - 1].val;
        if (Number.isFinite(cs)) charSpace = cs;
        flushOperands();
        out.push(op);
      } else if (op === 'TL' && operands.length >= 1) {
        const l = operands[operands.length - 1].val;
        if (Number.isFinite(l)) leading = l;
        flushOperands();
        out.push(op);
      } else if (op === 'Tm' && operands.length >= 6) {
        const vals = operands.slice(-6).map((x) => x.val);
        if (vals.every(Number.isFinite)) {
          tm = vals.slice();
          tlm = vals.slice();
        }
        flushOperands();
        out.push(op);
      } else if (op === 'Td' && operands.length >= 2) {
        const tx = operands[operands.length - 2].val;
        const ty = operands[operands.length - 1].val;
        if (Number.isFinite(tx) && Number.isFinite(ty)) {
          tlm = mulMat([1, 0, 0, 1, tx, ty], tlm);
          tm = tlm.slice();
        }
        flushOperands();
        out.push(op);
      } else if (op === 'TD' && operands.length >= 2) {
        const tx = operands[operands.length - 2].val;
        const ty = operands[operands.length - 1].val;
        if (Number.isFinite(tx) && Number.isFinite(ty)) {
          leading = -ty;
          tlm = mulMat([1, 0, 0, 1, tx, ty], tlm);
          tm = tlm.slice();
        }
        flushOperands();
        out.push(op);
      } else if (op === 'T*') {
        tlm = mulMat([1, 0, 0, 1, 0, -leading], tlm);
        tm = tlm.slice();
        flushOperands();
        out.push(op);
      } else if (op === 'Tj' && operands.length >= 1) {
        const strTok = operands[operands.length - 1];
        const prefixOps = operands.slice(0, -1);
        for (const p of prefixOps) out.push(_renderOperand(p));
        operands = [];

        const glyphs = estimateTokenGlyphCount(strTok);
        const pos = curVisualPos();
        const segW = (glyphs * fontSize * 0.50 * hScale) / pos.dispW;
        const hits = checkTargets(pos.nx, pos.ny, segW);
        advanceTextX(glyphs, 0);

        if (hits.length > 0) {
          hits.forEach((id) => matchedSet.add(id));
          emitSuppressed(`${strTok.raw} Tj`);
        } else {
          out.push(strTok.raw, 'Tj');
        }
      } else if (op === "'" && operands.length >= 1) {
        const strTok = operands[operands.length - 1];
        operands = [];
        tlm = mulMat([1, 0, 0, 1, 0, -leading], tlm);
        tm = tlm.slice();
        const glyphs = estimateTokenGlyphCount(strTok);
        const pos = curVisualPos();
        const segW = (glyphs * fontSize * 0.50 * hScale) / pos.dispW;
        const hits = checkTargets(pos.nx, pos.ny, segW);
        advanceTextX(glyphs, 0);
        if (hits.length > 0) {
          hits.forEach((id) => matchedSet.add(id));
          emitSuppressed(`${strTok.raw} '`);
        } else {
          out.push(strTok.raw, "'");
        }
      } else if (op === '"' && operands.length >= 3) {
        const aw = operands[operands.length - 3];
        const ac = operands[operands.length - 2];
        const strTok = operands[operands.length - 1];
        operands = [];
        if (Number.isFinite(ac.val)) charSpace = ac.val;
        tlm = mulMat([1, 0, 0, 1, 0, -leading], tlm);
        tm = tlm.slice();
        const glyphs = estimateTokenGlyphCount(strTok);
        const pos = curVisualPos();
        const segW = (glyphs * fontSize * 0.50 * hScale) / pos.dispW;
        const hits = checkTargets(pos.nx, pos.ny, segW);
        advanceTextX(glyphs, 0);
        if (hits.length > 0) {
          hits.forEach((id) => matchedSet.add(id));
          emitSuppressed(`${aw.raw} ${ac.raw} ${strTok.raw} "`);
        } else {
          out.push(aw.raw, ac.raw, strTok.raw, '"');
        }
      } else if (op === 'TJ' && operands.length >= 1 && operands[operands.length - 1].type === 'arr') {
        const arrTok = operands[operands.length - 1];
        const prefixOps = operands.slice(0, -1);
        for (const p of prefixOps) out.push(_renderOperand(p));
        operands = [];

        const segments = _splitTjArrayByGap(arrTok.items);
        if (segments.length <= 1) {
          const pos = curVisualPos();
          let glyphs = 0;
          let adj = 0;
          for (const it of arrTok.items) {
            if (it.type === 'str' || it.type === 'hex') glyphs += estimateTokenGlyphCount(it);
            else if (it.type === 'num') adj += it.val;
          }
          const segW = (glyphs * fontSize * 0.50 * hScale) / pos.dispW;
          const hits = checkTargets(pos.nx, pos.ny, segW);
          advanceTextX(glyphs, adj);
          if (hits.length > 0) {
            hits.forEach((id) => matchedSet.add(id));
            emitSuppressed(`${_renderOperand(arrTok)} TJ`);
          } else {
            out.push(_renderOperand(arrTok), 'TJ');
          }
        } else {
          // Multi-column TJ: evaluate and suppress ONLY the matching column segment(s)!
          let anyHitInArr = false;
          const segResults = [];
          for (const seg of segments) {
            let leadAdj = 0;
            let sIdx = 0;
            if (seg[0] && seg[0].type === 'num') {
              leadAdj = seg[0].val;
              advanceTextX(0, leadAdj);
              sIdx = 1;
            }
            const pos = curVisualPos();
            let glyphs = 0;
            let restAdj = 0;
            for (let k = sIdx; k < seg.length; k++) {
              const it = seg[k];
              if (it.type === 'str' || it.type === 'hex') glyphs += estimateTokenGlyphCount(it);
              else if (it.type === 'num') restAdj += it.val;
            }
            const segW = (glyphs * fontSize * 0.50 * hScale) / pos.dispW;
            const hits = checkTargets(pos.nx, pos.ny, segW);
            advanceTextX(glyphs, restAdj);
            if (hits.length > 0) {
              anyHitInArr = true;
              hits.forEach((id) => matchedSet.add(id));
            }
            segResults.push({ seg, hit: hits.length > 0 });
          }
          if (!anyHitInArr) {
            out.push(_renderOperand(arrTok), 'TJ');
          } else {
            for (const sr of segResults) {
              const rawSeg = '[' + sr.seg.map((x) => x.raw).join(' ') + '] TJ';
              if (sr.hit) {
                emitSuppressed(rawSeg);
              } else {
                out.push(rawSeg);
              }
            }
          }
        }
      } else {
        flushOperands();
        out.push(op);
      }
    }
    flushOperands();

    return {
      output: changed ? out.join(' ') : contentStr,
      matchedIds: Array.from(matchedSet),
      changed
    };
  }

  function bytesToLatin1(bytes) {
    let out = '';
    const chunk = 0x8000;
    for (let i = 0; i < bytes.length; i += chunk) {
      out += String.fromCharCode.apply(null, bytes.subarray(i, i + chunk));
    }
    return out;
  }

  function latin1ToBytes(str) {
    const bytes = new Uint8Array(str.length);
    for (let i = 0; i < str.length; i++) {
      bytes[i] = str.charCodeAt(i) & 0xFF;
    }
    return bytes;
  }

  /**
   * Suppresses matching replace-annotation text lines directly inside a pdf-lib PDFLib page's
   * content stream(s). Returns Set of annotation IDs whose original text was cleanly suppressed.
   */
  function suppressPageTextInPdfLib(outDoc, outPage, targets) {
    const suppressedIds = new Set();
    const PDFLib = global.PDFLib;
    if (!PDFLib || !outDoc || !outPage || !Array.isArray(targets) || targets.length === 0) {
      return suppressedIds;
    }
    if (typeof PDFLib.decodePDFRawStream !== 'function' || !PDFLib.PDFName) {
      return suppressedIds;
    }
    try {
      const { PDFName, PDFArray, PDFRef, PDFRawStream, PDFStream, decodePDFRawStream } = PDFLib;
      const context = outDoc.context;
      const node = outPage.node;
      const mediaBox = outPage.getMediaBox();
      const cropBox = typeof outPage.getCropBox === 'function' ? outPage.getCropBox() : mediaBox;
      const box = cropBox || mediaBox || { x: 0, y: 0, width: 595, height: 842 };
      const rot = (outPage.getRotation && outPage.getRotation().angle) || 0;

      const contentsRef = node.get(PDFName.of('Contents'));
      if (!contentsRef) return suppressedIds;

      const streamRefs = [];
      const resolved = context.lookup(contentsRef);
      if (resolved instanceof PDFArray) {
        for (let i = 0; i < resolved.size(); i++) {
          const item = resolved.get(i);
          if (item instanceof PDFRef || item instanceof PDFRawStream || item instanceof PDFStream) {
            streamRefs.push(item);
          }
        }
      } else if (resolved instanceof PDFRawStream || resolved instanceof PDFStream) {
        streamRefs.push(contentsRef);
      }
      if (!streamRefs.length) return suppressedIds;

      // Concatenate stream text so q/Q/cm/BT/ET state carries cleanly across multi-part /Contents arrays
      const chunks = [];
      for (const ref of streamRefs) {
        const st = context.lookup(ref);
        if (!st || typeof st.getContents !== 'function') return suppressedIds;
        let decoded;
        try {
          decoded = decodePDFRawStream(st).decode();
        } catch {
          return suppressedIds;
        }
        chunks.push(bytesToLatin1(decoded));
      }
      const combined = chunks.join('\n');
      const result = applyTextSuppressionToStream(combined, targets, box, rot);
      if (result.changed && result.matchedIds.length > 0) {
        const newBytes = latin1ToBytes(result.output);
        const newStream = context.flateStream(newBytes);
        const newRef = context.register(newStream);
        node.set(PDFName.of('Contents'), newRef);
        result.matchedIds.forEach((id) => suppressedIds.add(id));
      }
    } catch {
      // Safe fallback: caller draws watermark-safe background rectangle
    }
    return suppressedIds;
  }

  const api = {
    pdfPointToVisualNorm,
    extractVerticalRulesFromOperatorList,
    tokenizeContentStream,
    applyTextSuppressionToStream,
    suppressPageTextInPdfLib
  };

  if (typeof module !== 'undefined' && module.exports) {
    module.exports = api;
  }
  global.SmartBizPdfStreamSuppress = api;
})(typeof window !== 'undefined' ? window : globalThis);

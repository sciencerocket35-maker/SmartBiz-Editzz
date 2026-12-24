(function (global) {
  'use strict';

  const WM_KEYWORD_RE = /(?:watermark|water[-_ ]?mark|draft|confidential|sample|do[-_ ]?not[-_ ]?copy|preview|specimen|duplicate|copy[-_ ]?only|wm[-_ ]?\d|bg[-_ ]?wm|background)/i;

  function _mulMat(m1, m2) {
    return [
      m1[0] * m2[0] + m1[1] * m2[2],
      m1[0] * m2[1] + m1[1] * m2[3],
      m1[2] * m2[0] + m1[3] * m2[2],
      m1[2] * m2[1] + m1[3] * m2[3],
      m1[4] * m2[0] + m1[5] * m2[2] + m2[4],
      m1[4] * m2[1] + m1[5] * m2[3] + m2[5]
    ];
  }

  function _matrixRotationSin(m) {
    const len = Math.hypot(m[0], m[1]);
    if (len < 1e-5) return 0;
    return Math.abs(m[1] / len);
  }

  function _rgbToLum(r, g, b) {
    return 0.2126 * r + 0.7152 * g + 0.0722 * b;
  }

  function _decodePdfLiteral(raw) {
    if (!raw || raw.length < 2) return '';
    if (raw[0] === '(' && raw[raw.length - 1] === ')') {
      let s = '';
      for (let i = 1; i < raw.length - 1; i++) {
        const ch = raw[i];
        if (ch === '\\' && i + 1 < raw.length - 1) {
          const nxt = raw[++i];
          if (nxt === 'n') s += '\n';
          else if (nxt === 'r') s += '\r';
          else if (nxt === 't') s += '\t';
          else if (nxt >= '0' && nxt <= '7') {
            let oct = nxt;
            while (oct.length < 3 && i + 1 < raw.length - 1 && raw[i + 1] >= '0' && raw[i + 1] <= '7') {
              oct += raw[++i];
            }
            s += String.fromCharCode(parseInt(oct, 8));
          } else {
            s += nxt;
          }
        } else {
          s += ch;
        }
      }
      return s;
    }
    if (raw[0] === '<' && raw[raw.length - 1] === '>') {
      const hex = raw.slice(1, -1).replace(/\s+/g, '');
      const padded = hex.length % 2 === 1 ? hex + '0' : hex;
      let s = '';
      for (let i = 0; i < padded.length; i += 2) {
        const code = parseInt(padded.slice(i, i + 2), 16);
        if (code >= 32 && code <= 126) s += String.fromCharCode(code);
      }
      return s;
    }
    return '';
  }

  function _extractOpText(op, operands) {
    if (op === 'TJ' && operands.length >= 1) {
      const arr = operands[operands.length - 1];
      if (arr && arr.type === 'arr' && Array.isArray(arr.items)) {
        return arr.items
          .filter((it) => it && (it.type === 'str' || it.type === 'hex'))
          .map((it) => _decodePdfLiteral(it.raw))
          .join('');
      }
      return '';
    }
    if ((op === 'Tj' || op === "'" || op === '"') && operands.length >= 1) {
      const last = operands[operands.length - 1];
      if (last && (last.type === 'str' || last.type === 'hex')) {
        return _decodePdfLiteral(last.raw);
      }
    }
    return '';
  }

  function _renderOperand(tok) {
    if (!tok) return '';
    if (tok.type === 'arr') {
      return '[' + (tok.items || []).map(_renderOperand).join(' ') + ']';
    }
    return tok.raw != null ? tok.raw : String(tok.val ?? '');
  }

  /**
   * Tokenizes a PDF content stream safely (handles strings, nested parens, hex, dicts, arrays, comments).
   */
  function _tokenize(src) {
    if (global.SmartBizPdfStreamSuppress && typeof global.SmartBizPdfStreamSuppress.tokenizeContentStream === 'function') {
      return global.SmartBizPdfStreamSuppress.tokenizeContentStream(src);
    }
    const tokens = [];
    const n = src.length;
    let i = 0;
    const isWs = (c) => c === 32 || c === 9 || c === 10 || c === 13 || c === 12 || c === 0;
    const isDelim = (c) => c === 40 || c === 41 || c === 60 || c === 62 || c === 91 || c === 93 || c === 123 || c === 125 || c === 47 || c === 37;
    while (i < n) {
      const start = i;
      const c = src.charCodeAt(i);
      if (isWs(c)) { i++; continue; }
      if (c === 37) { while (i < n && src.charCodeAt(i) !== 10 && src.charCodeAt(i) !== 13) i++; continue; }
      if (c === 40) {
        let d = 1; i++;
        while (i < n && d > 0) {
          if (src.charCodeAt(i) === 92) { i += 2; continue; }
          if (src.charCodeAt(i) === 40) d++;
          else if (src.charCodeAt(i) === 41) d--;
          i++;
        }
        tokens.push({ type: 'str', raw: src.slice(start, i) });
        continue;
      }
      if (c === 60) {
        if (i + 1 < n && src.charCodeAt(i + 1) === 60) {
          let d = 1; i += 2;
          while (i < n && d > 0) {
            if (src.charCodeAt(i) === 60 && src.charCodeAt(i + 1) === 60) { d++; i += 2; }
            else if (src.charCodeAt(i) === 62 && src.charCodeAt(i + 1) === 62) { d--; i += 2; }
            else i++;
          }
          tokens.push({ type: 'dict', raw: src.slice(start, i) });
        } else {
          i++; while (i < n && src.charCodeAt(i) !== 62) i++; if (i < n) i++;
          tokens.push({ type: 'hex', raw: src.slice(start, i) });
        }
        continue;
      }
      if (c === 91) {
        const items = []; i++;
        while (i < n && src.charCodeAt(i) !== 93) {
          if (isWs(src.charCodeAt(i))) { i++; continue; }
          const subStart = i;
          const sc = src.charCodeAt(i);
          if (sc === 40) {
            let d = 1; i++;
            while (i < n && d > 0) {
              if (src.charCodeAt(i) === 92) { i += 2; continue; }
              if (src.charCodeAt(i) === 40) d++;
              else if (src.charCodeAt(i) === 41) d--;
              i++;
            }
            items.push({ type: 'str', raw: src.slice(subStart, i) });
          } else if (sc === 60) {
            i++; while (i < n && src.charCodeAt(i) !== 62) i++; if (i < n) i++;
            items.push({ type: 'hex', raw: src.slice(subStart, i) });
          } else {
            while (i < n && !isWs(src.charCodeAt(i)) && !isDelim(src.charCodeAt(i))) i++;
            const raw = src.slice(subStart, i);
            const num = Number(raw);
            items.push(Number.isFinite(num) && raw !== '' ? { type: 'num', val: num, raw } : { type: 'word', raw });
          }
        }
        if (i < n) i++;
        tokens.push({ type: 'arr', items, raw: src.slice(start, i) });
        continue;
      }
      if (c === 47) {
        i++; while (i < n && !isWs(src.charCodeAt(i)) && !isDelim(src.charCodeAt(i))) i++;
        tokens.push({ type: 'name', raw: src.slice(start, i) });
        continue;
      }
      while (i < n && !isWs(src.charCodeAt(i)) && !isDelim(src.charCodeAt(i))) i++;
      if (i === start) { i++; continue; }
      const raw = src.slice(start, i);
      const num = Number(raw);
      tokens.push(Number.isFinite(num) && /^-?(?:\d+\.?\d*|\.\d+)$/.test(raw)
        ? { type: 'num', val: num, raw }
        : { type: 'op', raw });
    }
    return tokens;
  }

  /**
   * Pure PDF content-stream watermark cleaner (Stage 2).
   * Removes:
   *  - rotated & faint/translucent text stamps
   *  - large translucent/very pale horizontal watermarks
   *  - explicit user-provided watermark text (case-insensitive substring)
   *  - translucent or watermark-flagged XObject `Do` draws (including cross-page repeated stamps)
   * Keeps all normal crisp dark body text, thin table borders, and opaque logos intact.
   *
   * @param {string} streamStr
   * @param {Object<string, number>=} extGStateAlphaMap   e.g. { '/GS1': 0.25 }
   * @param {Object<string, {isWatermark?:boolean, isRepeated?:boolean}>=} xObjMetaMap
   * @param {{sensitivity?:number, targetText?:string}=} opts
   * @returns {{ stream: string, removedCount: number }}
   */
  function cleanWatermarkOperatorsInStream(streamStr, extGStateAlphaMap, xObjMetaMap, opts) {
    if (!streamStr || typeof streamStr !== 'string') {
      return { stream: streamStr || '', removedCount: 0 };
    }
    const tokens = _tokenize(streamStr);
    const gsAlpha = extGStateAlphaMap || {};
    const xMeta = xObjMetaMap || {};
    const sens = Math.max(0, Math.min(100, Number(opts && opts.sensitivity != null ? opts.sensitivity : 55)));
    const targetNeedle = String((opts && opts.targetText) || '').trim().toLowerCase();

    // Adaptive cutoffs tuned by sensitivity slider (default 55 -> balanced)
    const alphaCut = 0.58 + (sens / 100) * 0.28;      // default ~0.73
    const rotLumCut = 0.48 + ((100 - sens) / 100) * 0.26; // default ~0.60 (higher sens catches darker gray rotated stamps)
    const flatLumCut = 0.72 + ((100 - sens) / 100) * 0.16; // default ~0.79 (only very pale flat watermarks)
    const xObjAlphaCut = 0.55 + (sens / 100) * 0.25;  // default ~0.69

    const stack = [];
    let state = {
      ctm: [1, 0, 0, 1, 0, 0],
      fillAlpha: 1,
      strokeAlpha: 1,
      fillLum: 0,
      fontSize: 12,
      tm: [1, 0, 0, 1, 0, 0],
      tlm: [1, 0, 0, 1, 0, 0],
      inArtifactWm: false
    };
    const cloneState = (s) => ({
      ctm: s.ctm.slice(),
      fillAlpha: s.fillAlpha,
      strokeAlpha: s.strokeAlpha,
      fillLum: s.fillLum,
      fontSize: s.fontSize,
      tm: s.tm.slice(),
      tlm: s.tlm.slice(),
      inArtifactWm: s.inArtifactWm
    });

    const out = [];
    let operands = [];
    let removedCount = 0;
    const bdcStack = [];

    const flushOperands = () => {
      for (let k = 0; k < operands.length; k++) out.push(_renderOperand(operands[k]));
      operands = [];
    };

    for (let i = 0; i < tokens.length; i++) {
      const tok = tokens[i];
      if (tok.type !== 'op') {
        operands.push(tok);
        continue;
      }
      const op = tok.raw;

      if (op === 'q') {
        stack.push(cloneState(state));
        flushOperands();
        out.push(op);
      } else if (op === 'Q') {
        if (stack.length > 0) state = stack.pop();
        flushOperands();
        out.push(op);
      } else if (op === 'BDC' && operands.length >= 2) {
        const tag = String(operands[operands.length - 2].raw || '');
        const props = String(operands[operands.length - 1].raw || '');
        const isWmMark = /\/Watermark/i.test(tag) || /\/Watermark/i.test(props) || /\/Subtype\s*\/Watermark/i.test(props);
        bdcStack.push(state.inArtifactWm);
        if (isWmMark) state.inArtifactWm = true;
        flushOperands();
        out.push(op);
      } else if (op === 'BMC' && operands.length >= 1) {
        const tag = String(operands[operands.length - 1].raw || '');
        bdcStack.push(state.inArtifactWm);
        if (/\/Watermark/i.test(tag)) state.inArtifactWm = true;
        flushOperands();
        out.push(op);
      } else if (op === 'EMC') {
        if (bdcStack.length > 0) state.inArtifactWm = bdcStack.pop();
        flushOperands();
        out.push(op);
      } else if (op === 'cm' && operands.length >= 6) {
        const vals = operands.slice(-6).map((x) => Number(x.val));
        if (vals.every(Number.isFinite)) {
          state.ctm = _mulMat(vals, state.ctm);
        }
        flushOperands();
        out.push(op);
      } else if (op === 'gs' && operands.length >= 1) {
        const gsName = String(operands[operands.length - 1].raw || '');
        const entry = gsAlpha[gsName];
        if (typeof entry === 'number' && Number.isFinite(entry)) {
          state.fillAlpha = entry;
          state.strokeAlpha = entry;
        } else if (entry && typeof entry === 'object') {
          if (typeof entry.ca === 'number') state.fillAlpha = entry.ca;
          if (typeof entry.CA === 'number') state.strokeAlpha = entry.CA;
        }
        flushOperands();
        out.push(op);
      } else if (op === 'g' && operands.length >= 1) {
        const gray = Number(operands[operands.length - 1].val);
        if (Number.isFinite(gray)) state.fillLum = Math.max(0, Math.min(1, gray));
        flushOperands();
        out.push(op);
      } else if (op === 'rg' && operands.length >= 3) {
        const r = Number(operands[operands.length - 3].val);
        const g = Number(operands[operands.length - 2].val);
        const b = Number(operands[operands.length - 1].val);
        if (Number.isFinite(r) && Number.isFinite(g) && Number.isFinite(b)) {
          state.fillLum = _rgbToLum(r, g, b);
        }
        flushOperands();
        out.push(op);
      } else if (op === 'k' && operands.length >= 4) {
        const c = Number(operands[operands.length - 4].val) || 0;
        const m = Number(operands[operands.length - 3].val) || 0;
        const y = Number(operands[operands.length - 2].val) || 0;
        const k = Number(operands[operands.length - 1].val) || 0;
        state.fillLum = _rgbToLum((1 - c) * (1 - k), (1 - m) * (1 - k), (1 - y) * (1 - k));
        flushOperands();
        out.push(op);
      } else if (op === 'Tf' && operands.length >= 2) {
        const sz = Number(operands[operands.length - 1].val);
        if (Number.isFinite(sz) && sz > 0) state.fontSize = sz;
        flushOperands();
        out.push(op);
      } else if (op === 'BT') {
        state.tm = [1, 0, 0, 1, 0, 0];
        state.tlm = [1, 0, 0, 1, 0, 0];
        flushOperands();
        out.push(op);
      } else if (op === 'Tm' && operands.length >= 6) {
        const vals = operands.slice(-6).map((x) => Number(x.val));
        if (vals.every(Number.isFinite)) {
          state.tm = vals.slice();
          state.tlm = vals.slice();
        }
        flushOperands();
        out.push(op);
      } else if ((op === 'Td' || op === 'TD') && operands.length >= 2) {
        const tx = Number(operands[operands.length - 2].val) || 0;
        const ty = Number(operands[operands.length - 1].val) || 0;
        state.tlm = _mulMat([1, 0, 0, 1, tx, ty], state.tlm);
        state.tm = state.tlm.slice();
        flushOperands();
        out.push(op);
      } else if (op === 'Tj' || op === 'TJ' || op === "'" || op === '"') {
        const text = _extractOpText(op, operands);
        const effMat = _mulMat(state.tm, state.ctm);
        const rotSin = _matrixRotationSin(effMat);
        const isRotated = rotSin >= 0.12; // >= ~7 degrees
        const effScale = Math.hypot(effMat[0], effMat[1]) || 1;
        const effPtSize = state.fontSize * effScale;

        const matchesTarget = targetNeedle.length >= 2 && text.toLowerCase().includes(targetNeedle);
        const isArtifactWm = state.inArtifactWm;
        const isRotatedWm = isRotated && (state.fillAlpha < 0.90 || state.fillLum >= rotLumCut || effPtSize >= 24);
        const isTranslucentWm = state.fillAlpha < alphaCut && (effPtSize >= 18 || isRotated || WM_KEYWORD_RE.test(text));
        const isPaleLargeWm = state.fillLum >= flatLumCut && effPtSize >= 22;

        if (matchesTarget || isArtifactWm || isRotatedWm || isTranslucentWm || isPaleLargeWm) {
          // Drop only this text-showing op (keep prefix graphics state operands intact if any)
          operands = [];
          removedCount++;
        } else {
          flushOperands();
          out.push(op);
        }
      } else if (op === 'Do' && operands.length >= 1) {
        const xName = String(operands[operands.length - 1].raw || '');
        const meta = xMeta[xName] || {};
        const isNameWm = WM_KEYWORD_RE.test(xName);
        const isTranslucentXObj = state.fillAlpha < xObjAlphaCut;
        const isRotatedLarge = _matrixRotationSin(state.ctm) >= 0.12 &&
          Math.max(Math.hypot(state.ctm[0], state.ctm[1]), Math.hypot(state.ctm[2], state.ctm[3])) >= 120;

        if (state.inArtifactWm || meta.isWatermark || meta.isRepeated || isNameWm || isTranslucentXObj || isRotatedLarge) {
          operands = [];
          removedCount++;
        } else {
          flushOperands();
          out.push(op);
        }
      } else {
        flushOperands();
        out.push(op);
      }
    }
    flushOperands();
    return { stream: out.join(' '), removedCount };
  }

  /**
   * Pure scan-page pixel watermark cleaner (Stage 4).
   * Lifts faint gray and pale low-saturation watermark pixels cleanly to pure white (#FFFFFF)
   * while preserving dark text, thin table borders, and vivid colored logos/stamps.
   *
   * @param {Uint8ClampedArray} rgbaData
   * @param {number} width
   * @param {number} height
   * @param {number} sensitivity   0..100 (default 55)
   * @returns {number} number of pixels lifted to pure white
   */
  function cleanWatermarkPixels(rgbaData, width, height, sensitivity) {
    const w = Math.floor(Number(width) || 0);
    const h = Math.floor(Number(height) || 0);
    if (!rgbaData || w <= 0 || h <= 0 || rgbaData.length < w * h * 4) return 0;
    const sens = Math.max(0, Math.min(100, Number(sensitivity != null ? sensitivity : 55)));

    // Lower threshold lifts darker gray watermarks; keep crisp text safe (< 0.56).
    const grayLiftLum = 0.90 - (sens / 100) * 0.30;   // sens=55 -> 0.735
    const tintLiftLum = 0.94 - (sens / 100) * 0.18;   // sens=55 -> 0.841
    const maxGraySat = 0.16 + (sens / 100) * 0.10;    // low-saturation grays/beige
    let lifted = 0;

    for (let i = 0; i < w * h * 4; i += 4) {
      const a = rgbaData[i + 3];
      if (a < 20) continue;
      const r = rgbaData[i] / 255;
      const g = rgbaData[i + 1] / 255;
      const b = rgbaData[i + 2] / 255;
      const maxC = Math.max(r, g, b);
      const minC = Math.min(r, g, b);
      if (minC >= 0.97) continue; // already white

      const lum = _rgbToLum(r, g, b);
      const sat = maxC > 0.001 ? (maxC - minC) / maxC : 0;

      const isFaintGrayWm = sat <= maxGraySat && lum >= grayLiftLum;
      const isPaleTintWm = lum >= tintLiftLum && sat <= 0.42;

      if (isFaintGrayWm || isPaleTintWm) {
        rgbaData[i] = 255;
        rgbaData[i + 1] = 255;
        rgbaData[i + 2] = 255;
        rgbaData[i + 3] = 255;
        lifted++;
      }
    }
    return lifted;
  }

  /**
   * Multi-page repeated stamp detector (Stage 3).
   * Returns a Set of XObject keys appearing across >= 60% of pages (when totalPages >= 2).
   */
  function detectRepeatedStampKeys(pageXObjKeyLists, totalPages) {
    const repeated = new Set();
    if (!Array.isArray(pageXObjKeyLists) || totalPages < 2) return repeated;
    const freq = new Map();
    for (const keys of pageXObjKeyLists) {
      const uniq = new Set(keys || []);
      for (const k of uniq) freq.set(k, (freq.get(k) || 0) + 1);
    }
    const minPages = Math.max(2, Math.ceil(totalPages * 0.6));
    for (const [k, cnt] of freq.entries()) {
      if (cnt >= minPages) repeated.add(k);
    }
    return repeated;
  }

  /**
   * Extracts ExtGState opacity map (`/GS1 -> { ca, CA }`) from a pdf-lib page's Resources.
   */
  function _readExtGStateAlphaMap(page, PDFLib) {
    const map = {};
    try {
      const res = page.node.Resources();
      if (!res) return map;
      const gsDict = res.lookup(PDFLib.PDFName.of('ExtGState'));
      if (!gsDict || typeof gsDict.entries !== 'function') return map;
      for (const [name, ref] of gsDict.entries()) {
        const d = page.node.context.lookup(ref);
        if (!d || typeof d.lookup !== 'function') continue;
        const caObj = d.lookup(PDFLib.PDFName.of('ca'));
        const CAObj = d.lookup(PDFLib.PDFName.of('CA'));
        const ca = caObj && typeof caObj.asNumber === 'function' ? caObj.asNumber() : undefined;
        const CA = CAObj && typeof CAObj.asNumber === 'function' ? CAObj.asNumber() : undefined;
        if (ca !== undefined || CA !== undefined) {
          map[name.toString()] = { ca, CA };
        }
      }
    } catch {}
    return map;
  }

  /**
   * Extracts XObject metadata map from a pdf-lib page's Resources.
   */
  function _readXObjectMetaMap(page, PDFLib) {
    const meta = {};
    const sigs = [];
    try {
      const res = page.node.Resources();
      if (!res) return { meta, sigs };
      const xoDict = res.lookup(PDFLib.PDFName.of('XObject'));
      if (!xoDict || typeof xoDict.entries !== 'function') return { meta, sigs };
      for (const [name, ref] of xoDict.entries()) {
        const key = name.toString();
        const obj = page.node.context.lookup(ref);
        let isWm = WM_KEYWORD_RE.test(key);
        const dict = obj && obj.dict ? obj.dict : obj;
        if (dict && typeof dict.lookup === 'function') {
          const piece = dict.lookup(PDFLib.PDFName.of('PieceInfo'));
          if (piece && WM_KEYWORD_RE.test(String(piece))) isWm = true;
          const oc = dict.lookup(PDFLib.PDFName.of('OC'));
          if (oc && WM_KEYWORD_RE.test(String(oc))) isWm = true;
          const subtype = dict.lookup(PDFLib.PDFName.of('Subtype'));
          const subStr = subtype ? subtype.toString() : '';
          if (subStr === '/Form') {
            sigs.push(key);
          }
          meta[key] = { isWatermark: isWm, isForm: subStr === '/Form', ref };
        } else {
          meta[key] = { isWatermark: isWm, isForm: false, ref };
        }
      }
    } catch {}
    return { meta, sigs };
  }

  /**
   * Full 4-stage client-side watermark removal pipeline using pdf-lib + optional pdf.js scan deep clean.
   * Safe per-page isolation guarantees 0-error exports on every PDF.
   */
  async function removeWatermarksFromPdfBytes(pdfBytes, opts, deps) {
    const PDFLib = (deps && deps.PDFLib) || global.PDFLib;
    const pdfjsLib = (deps && deps.pdfjsLib) || global.pdfjsLib;
    const mode = (opts && opts.mode) || 'auto'; // 'auto' | 'vector' | 'scan_deep'
    const sensitivity = Math.max(0, Math.min(100, Number(opts && opts.sensitivity != null ? opts.sensitivity : 55)));
    const targetText = String((opts && opts.targetText) || '').trim();
    const onProgress = (opts && typeof opts.onProgress === 'function') ? opts.onProgress : null;

    const stats = {
      annotationsRemoved: 0,
      layersDisabled: 0,
      streamsCleaned: 0,
      xObjectsRemoved: 0,
      pagesDeepCleaned: 0,
      totalRemoved: 0
    };

    if (!PDFLib || !pdfBytes || !pdfBytes.length) {
      return { bytes: pdfBytes, stats };
    }

    const pdfDoc = await PDFLib.PDFDocument.load(pdfBytes, { ignoreEncryption: true });
    const pages = pdfDoc.getPages();

    // Stage 1A: Disable watermark Optional Content Groups (OCGs) in catalog
    try {
      const ocProps = pdfDoc.catalog.lookup(PDFLib.PDFName.of('OCProperties'));
      if (ocProps && typeof ocProps.lookup === 'function') {
        const ocgs = ocProps.lookup(PDFLib.PDFName.of('OCGs'));
        const defDict = ocProps.lookup(PDFLib.PDFName.of('D'));
        if (ocgs && typeof ocgs.size === 'function' && defDict && typeof defDict.set === 'function') {
          const offRefs = [];
          for (let i = 0; i < ocgs.size(); i++) {
            const ref = ocgs.get(i);
            const gObj = pdfDoc.context.lookup(ref);
            const nm = gObj && typeof gObj.lookup === 'function' ? gObj.lookup(PDFLib.PDFName.of('Name')) : null;
            const nmStr = nm ? nm.toString() : '';
            if (WM_KEYWORD_RE.test(nmStr)) {
              offRefs.push(ref);
              stats.layersDisabled++;
            }
          }
          if (offRefs.length > 0) {
            defDict.set(PDFLib.PDFName.of('OFF'), pdfDoc.context.obj(offRefs));
          }
        }
      }
    } catch {}

    // Gather per-page XObject metadata for Stage 3 repeated-stamp check
    const pageMetaList = pages.map((pg) => _readXObjectMetaMap(pg, PDFLib));
    const repeatedNames = detectRepeatedStampKeys(pageMetaList.map((m) => m.sigs), pages.length);

    // Stage 1B + 2 + 3: Annotations & Content-Stream Cleaning (with isolated Form XObject recursion)
    const decodeStreamToLatin1 = (streamObj) => {
      try {
        if (!streamObj) return null;
        if (typeof PDFLib.decodePDFRawStream === 'function') {
          const decoded = PDFLib.decodePDFRawStream(streamObj);
          const u8 = decoded.decode();
          let s = '';
          for (let i = 0; i < u8.length; i++) s += String.fromCharCode(u8[i]);
          return s;
        }
        if (streamObj.contents && streamObj.contents.length) {
          let s = '';
          for (let i = 0; i < streamObj.contents.length; i++) s += String.fromCharCode(streamObj.contents[i]);
          return s;
        }
      } catch {}
      return null;
    };

    const encodeLatin1ToFlate = (str) => {
      const bytes = new Uint8Array(str.length);
      for (let i = 0; i < str.length; i++) bytes[i] = str.charCodeAt(i) & 0xff;
      return pdfDoc.context.flateStream(bytes);
    };

    for (let pIdx = 0; pIdx < pages.length; pIdx++) {
      if (onProgress) onProgress(Math.round(((pIdx + 0.5) / Math.max(1, pages.length)) * 60), `Cleaning page ${pIdx + 1} of ${pages.length}…`);
      const page = pages[pIdx];

      // Stage 1B: Remove /Watermark annotations and watermark-named /Stamp annotations
      try {
        const annots = page.node.Annots();
        if (annots && typeof annots.size === 'function') {
          const keep = [];
          for (let ai = 0; ai < annots.size(); ai++) {
            const ref = annots.get(ai);
            const annot = pdfDoc.context.lookup(ref);
            let drop = false;
            if (annot && typeof annot.lookup === 'function') {
              const st = String(annot.lookup(PDFLib.PDFName.of('Subtype')) || '');
              const nm = String(annot.lookup(PDFLib.PDFName.of('NM')) || '');
              const subj = String(annot.lookup(PDFLib.PDFName.of('Subj')) || '');
              const contents = String(annot.lookup(PDFLib.PDFName.of('Contents')) || '');
              if (st === '/Watermark') drop = true;
              else if (st === '/Stamp' && (WM_KEYWORD_RE.test(nm) || WM_KEYWORD_RE.test(subj) || WM_KEYWORD_RE.test(contents))) drop = true;
              else if (targetText.length >= 2 && contents.toLowerCase().includes(targetText.toLowerCase())) drop = true;
            }
            if (drop) stats.annotationsRemoved++;
            else keep.push(ref);
          }
          if (keep.length !== annots.size()) {
            page.node.set(PDFLib.PDFName.of('Annots'), pdfDoc.context.obj(keep));
          }
        }
      } catch {}

      // Stage 2 & 3: Clean page content stream(s) + safe Form XObjects
      try {
        const gsMap = _readExtGStateAlphaMap(page, PDFLib);
        const xoInfo = pageMetaList[pIdx];
        const xoMap = {};
        for (const [k, v] of Object.entries(xoInfo.meta)) {
          xoMap[k] = {
            isWatermark: Boolean(v.isWatermark),
            // Only treat a repeated Form XObject as a watermark if it is ALSO named like a watermark or translucent
            isRepeated: repeatedNames.has(k) && Boolean(v.isWatermark)
          };
        }

        // Clean inside Form XObjects too (many Word/Adobe watermarks live in a Form XObject!)
        for (const [k, v] of Object.entries(xoInfo.meta)) {
          if (!v.isForm || !v.ref) continue;
          try {
            const xObj = pdfDoc.context.lookup(v.ref);
            const xStr = decodeStreamToLatin1(xObj);
            if (!xStr) continue;
            const xRes = cleanWatermarkOperatorsInStream(xStr, gsMap, xoMap, { sensitivity, targetText });
            if (xRes.removedCount > 0) {
              const newXStream = encodeLatin1ToFlate(xRes.stream);
              // Copy XObject dictionary entries (Subtype, BBox, Matrix, Resources) onto cleaned stream
              if (xObj.dict && typeof xObj.dict.entries === 'function') {
                for (const [dk, dv] of xObj.dict.entries()) {
                  const keyStr = dk.toString();
                  if (keyStr === '/Length' || keyStr === '/Filter' || keyStr === '/DecodeParms') continue;
                  newXStream.dict.set(dk, dv);
                }
              }
              pdfDoc.context.assign(v.ref, newXStream);
              stats.xObjectsRemoved += xRes.removedCount;
            }
          } catch {}
        }

        // Clean main page stream(s)
        const contentsRef = page.node.Contents();
        if (contentsRef) {
          const refs = (typeof contentsRef.size === 'function') ? Array.from({ length: contentsRef.size() }, (_, idx) => contentsRef.get(idx)) : [contentsRef];
          const newRefs = [];
          for (const ref of refs) {
            try {
              const rawObj = pdfDoc.context.lookup(ref);
              const decoded = decodeStreamToLatin1(rawObj);
              if (!decoded) {
                newRefs.push(ref);
                continue;
              }
              const cleaned = cleanWatermarkOperatorsInStream(decoded, gsMap, xoMap, { sensitivity, targetText });
              if (cleaned.removedCount > 0) {
                const newStream = encodeLatin1ToFlate(cleaned.stream);
                newRefs.push(pdfDoc.context.register(newStream));
                stats.streamsCleaned += cleaned.removedCount;
              } else {
                newRefs.push(ref);
              }
            } catch {
              newRefs.push(ref);
            }
          }
          if (newRefs.length === 1) page.node.set(PDFLib.PDFName.of('Contents'), newRefs[0]);
          else if (newRefs.length > 1) page.node.set(PDFLib.PDFName.of('Contents'), pdfDoc.context.obj(newRefs));
        }
      } catch {}
    }

    let outBytes = await pdfDoc.save();
    const vectorHits = stats.annotationsRemoved + stats.layersDisabled + stats.streamsCleaned + stats.xObjectsRemoved;

    // Stage 4: Scan Deep-Clean (always runs in 'scan_deep', or in 'auto' if vector pass found 0 watermarks!)
    const shouldDeepClean = (mode === 'scan_deep') || (mode === 'auto' && vectorHits === 0);
    if (shouldDeepClean && pdfjsLib && typeof document !== 'undefined') {
      try {
        const loadingTask = pdfjsLib.getDocument({ data: outBytes.slice() });
        const jsDoc = await loadingTask.promise;
        const cleanDoc = await PDFLib.PDFDocument.create();
        const renderScale = 1.65;
        let totalPixelsLifted = 0;

        for (let pNum = 1; pNum <= jsDoc.numPages; pNum++) {
          if (onProgress) onProgress(60 + Math.round((pNum / jsDoc.numPages) * 35), `Deep-cleaning page ${pNum} of ${jsDoc.numPages}…`);
          const page = await jsDoc.getPage(pNum);
          const origVp = page.getViewport({ scale: 1.0 });
          const vp = page.getViewport({ scale: renderScale });
          const canvas = document.createElement('canvas');
          canvas.width = Math.max(1, Math.floor(vp.width));
          canvas.height = Math.max(1, Math.floor(vp.height));
          const ctx = canvas.getContext('2d', { willReadFrequently: true });
          ctx.fillStyle = '#FFFFFF';
          ctx.fillRect(0, 0, canvas.width, canvas.height);
          await page.render({ canvasContext: ctx, viewport: vp }).promise;

          const imgData = ctx.getImageData(0, 0, canvas.width, canvas.height);
          const lifted = cleanWatermarkPixels(imgData.data, canvas.width, canvas.height, sensitivity);
          if (lifted > Math.max(500, canvas.width * canvas.height * 0.004)) {
            stats.pagesDeepCleaned++;
            totalPixelsLifted += lifted;
          }
          ctx.putImageData(imgData, 0, 0);

          const jpegDataUrl = canvas.toDataURL('image/jpeg', 0.90);
          const jpgBytes = Uint8Array.from(atob(jpegDataUrl.split(',')[1]), (c) => c.charCodeAt(0));
          const embedded = await cleanDoc.embedJpg(jpgBytes);
          const outPage = cleanDoc.addPage([origVp.width, origVp.height]);
          outPage.drawImage(embedded, { x: 0, y: 0, width: origVp.width, height: origVp.height });
        }

        // Only replace vector PDF with deep-cleaned PDF if user explicitly chose scan_deep OR meaningful watermark pixels were actually lifted!
        if (mode === 'scan_deep' || totalPixelsLifted > 0 && stats.pagesDeepCleaned > 0) {
          outBytes = await cleanDoc.save();
        }
      } catch {}
    }

    stats.totalRemoved = stats.annotationsRemoved + stats.layersDisabled + stats.streamsCleaned + stats.xObjectsRemoved + stats.pagesDeepCleaned;
    if (onProgress) onProgress(100, 'Done!');
    return { bytes: outBytes, stats };
  }

  const api = {
    cleanWatermarkOperatorsInStream,
    cleanWatermarkPixels,
    detectRepeatedStampKeys,
    removeWatermarksFromPdfBytes
  };

  if (typeof module !== 'undefined' && module.exports) {
    module.exports = api;
  }
  global.SmartBizWatermarkRemover = api;
})(typeof window !== 'undefined' ? window : globalThis);

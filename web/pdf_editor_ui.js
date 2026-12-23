(function (global) {
  'use strict';

  const SVG_NS = 'http://www.w3.org/2000/svg';

  function createSvgEl(tag, attrs) {
    const el = document.createElementNS(SVG_NS, tag);
    Object.keys(attrs || {}).forEach((k) => el.setAttribute(k, String(attrs[k])));
    return el;
  }

  function renderDrawLayer(svg, shapes, pageUid, onDeleteShape) {
    if (!svg) return;
    svg.innerHTML = '';
    svg.setAttribute('viewBox', '0 0 1000 1000');
    svg.setAttribute('preserveAspectRatio', 'none');
    const pageShapes = (shapes || []).filter((s) => s.pageUid === pageUid);
    pageShapes.forEach((s) => {
      let node = null;
      const stroke = s.color || '#047857';
      const sw = Math.max(1.5, (Number(s.width) || 3) * 1.4);
      if (s.kind === 'draw_pencil' && Array.isArray(s.points) && s.points.length > 1) {
        const d = s.points.map((pt, idx) => `${idx === 0 ? 'M' : 'L'} ${(pt.x * 1000).toFixed(1)} ${(pt.y * 1000).toFixed(1)}`).join(' ');
        node = createSvgEl('path', {
          d,
          fill: 'none',
          stroke,
          'stroke-width': sw,
          'stroke-linecap': 'round',
          'stroke-linejoin': 'round'
        });
      } else if (s.kind === 'shape_rect') {
        const x = Math.min(s.x1, s.x2) * 1000;
        const y = Math.min(s.y1, s.y2) * 1000;
        const w = Math.abs(s.x2 - s.x1) * 1000;
        const h = Math.abs(s.y2 - s.y1) * 1000;
        node = createSvgEl('rect', { x, y, width: w, height: h, fill: 'none', stroke, 'stroke-width': sw });
      } else if (s.kind === 'shape_ellipse') {
        const cx = ((s.x1 + s.x2) / 2) * 1000;
        const cy = ((s.y1 + s.y2) / 2) * 1000;
        const rx = (Math.abs(s.x2 - s.x1) / 2) * 1000;
        const ry = (Math.abs(s.y2 - s.y1) / 2) * 1000;
        node = createSvgEl('ellipse', { cx, cy, rx, ry, fill: 'none', stroke, 'stroke-width': sw });
      } else if (s.kind === 'shape_line') {
        node = createSvgEl('line', {
          x1: s.x1 * 1000, y1: s.y1 * 1000, x2: s.x2 * 1000, y2: s.y2 * 1000,
          stroke, 'stroke-width': sw, 'stroke-linecap': 'round'
        });
      }
      if (node) {
        node.style.pointerEvents = 'stroke';
        node.style.cursor = 'pointer';
        node.setAttribute('title', 'Click to delete drawing');
        node.addEventListener('click', (ev) => {
          ev.stopPropagation();
          if (typeof onDeleteShape === 'function' && window.confirm('Remove this drawing/shape?')) {
            onDeleteShape(s.id);
          }
        });
        svg.appendChild(node);
      }
    });
  }

  function attachImageWidget(layer, ann, isSelected, callbacks) {
    const el = document.createElement('div');
    el.className = 'pdf-image-box' + (isSelected ? ' is-selected' : '');
    el.style.left = (ann.x * 100) + '%';
    el.style.top = (ann.y * 100) + '%';
    el.style.width = ((ann.w || 0.24) * 100) + '%';
    el.style.height = ((ann.h || 0.16) * 100) + '%';
    el.style.transform = `rotate(${ann.rotation || 0}deg)`;

    const img = document.createElement('img');
    img.src = ann.src;
    img.alt = 'Inserted image';
    el.appendChild(img);

    const del = document.createElement('button');
    del.type = 'button';
    del.className = 'mark-del';
    del.title = 'Delete image';
    del.textContent = '×';
    del.addEventListener('click', (ev) => { ev.stopPropagation(); callbacks.onDelete(ann.id); });
    el.appendChild(del);

    const rot = document.createElement('button');
    rot.type = 'button';
    rot.className = 'img-rotate-btn';
    rot.title = 'Rotate 90°';
    rot.textContent = '↻';
    rot.addEventListener('click', (ev) => {
      ev.stopPropagation();
      ann.rotation = ((ann.rotation || 0) + 90) % 360;
      el.style.transform = `rotate(${ann.rotation}deg)`;
      callbacks.onChange();
    });
    el.appendChild(rot);

    const handle = document.createElement('div');
    handle.className = 'img-resize-handle';
    handle.title = 'Drag to resize';
    handle.addEventListener('pointerdown', (ev) => {
      ev.stopPropagation();
      const rect = layer.getBoundingClientRect();
      const sx = ev.clientX;
      const sy = ev.clientY;
      const ow = ann.w || 0.24;
      const oh = ann.h || 0.16;
      const move = (me) => {
        ann.w = Math.max(0.05, Math.min(0.95, ow + (me.clientX - sx) / rect.width));
        ann.h = Math.max(0.04, Math.min(0.95, oh + (me.clientY - sy) / rect.height));
        el.style.width = (ann.w * 100) + '%';
        el.style.height = (ann.h * 100) + '%';
      };
      const up = () => {
        window.removeEventListener('pointermove', move);
        window.removeEventListener('pointerup', up);
        callbacks.onChange();
      };
      window.addEventListener('pointermove', move);
      window.addEventListener('pointerup', up);
    });
    el.appendChild(handle);

    el.addEventListener('pointerdown', (ev) => {
      if (ev.target === del || ev.target === rot || ev.target === handle) return;
      ev.stopPropagation();
      callbacks.onSelect(ann.id);
      const rect = layer.getBoundingClientRect();
      const sx = ev.clientX;
      const sy = ev.clientY;
      const ox = ann.x;
      const oy = ann.y;
      const move = (me) => {
        ann.x = Math.max(0, Math.min(0.94, ox + (me.clientX - sx) / rect.width));
        ann.y = Math.max(0, Math.min(0.94, oy + (me.clientY - sy) / rect.height));
        el.style.left = (ann.x * 100) + '%';
        el.style.top = (ann.y * 100) + '%';
      };
      const up = () => {
        window.removeEventListener('pointermove', move);
        window.removeEventListener('pointerup', up);
        callbacks.onChange();
      };
      window.addEventListener('pointermove', move);
      window.addEventListener('pointerup', up);
    });

    layer.appendChild(el);
  }

  function attachFormWidget(layer, ann, isSelected, callbacks) {
    const el = document.createElement('div');
    el.className = 'pdf-form-widget' + (isSelected ? ' is-selected' : '');
    el.style.left = (ann.x * 100) + '%';
    el.style.top = (ann.y * 100) + '%';
    el.style.width = ((ann.w || (ann.kind === 'form_text' ? 0.28 : 0.14)) * 100) + '%';
    el.style.height = ((ann.h || (ann.kind === 'form_text' ? 0.042 : 0.032)) * 100) + '%';

    if (ann.kind === 'form_text') {
      const inp = document.createElement('input');
      inp.type = 'text';
      inp.placeholder = ann.fieldName || 'Text field';
      inp.value = ann.value || '';
      inp.addEventListener('input', () => { ann.value = inp.value; callbacks.onChange(); });
      inp.addEventListener('pointerdown', (ev) => ev.stopPropagation());
      el.appendChild(inp);
    } else if (ann.kind === 'form_checkbox') {
      const cb = document.createElement('input');
      cb.type = 'checkbox';
      cb.checked = Boolean(ann.checked);
      cb.addEventListener('change', () => { ann.checked = cb.checked; callbacks.onChange(); });
      cb.addEventListener('pointerdown', (ev) => ev.stopPropagation());
      const lbl = document.createElement('label');
      lbl.textContent = ann.label || 'Option';
      el.appendChild(cb);
      el.appendChild(lbl);
    } else {
      const rd = document.createElement('input');
      rd.type = 'radio';
      rd.name = ann.groupName || 'radio_group_1';
      rd.checked = Boolean(ann.checked);
      rd.addEventListener('change', () => { ann.checked = rd.checked; callbacks.onChange(); });
      rd.addEventListener('pointerdown', (ev) => ev.stopPropagation());
      const lbl = document.createElement('label');
      lbl.textContent = ann.label || 'Choice';
      el.appendChild(rd);
      el.appendChild(lbl);
    }

    const del = document.createElement('button');
    del.type = 'button';
    del.className = 'mark-del';
    del.title = 'Delete form field';
    del.textContent = '×';
    del.addEventListener('click', (ev) => { ev.stopPropagation(); callbacks.onDelete(ann.id); });
    el.appendChild(del);

    el.addEventListener('dblclick', (ev) => {
      ev.stopPropagation();
      const nextName = window.prompt('Field name (used inside exported PDF AcroForm):', ann.fieldName || 'field');
      if (nextName && nextName.trim()) {
        ann.fieldName = nextName.trim();
        if (ann.kind !== 'form_text') ann.label = nextName.trim();
        callbacks.onRerender();
      }
    });

    el.addEventListener('pointerdown', (ev) => {
      if (ev.target === del || ev.target.tagName === 'INPUT') return;
      ev.stopPropagation();
      callbacks.onSelect(ann.id);
      const rect = layer.getBoundingClientRect();
      const sx = ev.clientX;
      const sy = ev.clientY;
      const ox = ann.x;
      const oy = ann.y;
      const move = (me) => {
        ann.x = Math.max(0, Math.min(0.94, ox + (me.clientX - sx) / rect.width));
        ann.y = Math.max(0, Math.min(0.94, oy + (me.clientY - sy) / rect.height));
        el.style.left = (ann.x * 100) + '%';
        el.style.top = (ann.y * 100) + '%';
      };
      const up = () => {
        window.removeEventListener('pointermove', move);
        window.removeEventListener('pointerup', up);
        callbacks.onChange();
      };
      window.addEventListener('pointermove', move);
      window.addEventListener('pointerup', up);
    });

    layer.appendChild(el);
  }

  function renderPageSidebar(container, pages, activeIdx, thumbCache, actions) {
    if (!container) return;
    container.innerHTML = '';
    pages.forEach((pg, idx) => {
      const card = document.createElement('div');
      card.className = 'page-thumb-card' + (idx === activeIdx ? ' active' : '');
      card.addEventListener('click', () => actions.onSelect(idx));

      const preview = document.createElement('div');
      preview.className = 'page-thumb-preview';
      if (pg.origPage && thumbCache[pg.origPage]) {
        const img = document.createElement('img');
        img.src = thumbCache[pg.origPage];
        img.alt = `Page ${idx + 1}`;
        img.style.transform = `rotate(${pg.rotation || 0}deg)`;
        preview.appendChild(img);
      } else {
        const span = document.createElement('span');
        span.className = 'page-thumb-blank';
        span.textContent = pg.origPage ? `Page ${pg.origPage}` : 'Blank Page';
        preview.appendChild(span);
      }
      card.appendChild(preview);

      const meta = document.createElement('div');
      meta.className = 'page-thumb-meta';
      meta.innerHTML = `<span>#${idx + 1}${pg.origPage ? '' : ' (Blank)'}</span><span>${pg.rotation ? pg.rotation + '°' : ''}</span>`;
      card.appendChild(meta);

      const bar = document.createElement('div');
      bar.className = 'page-thumb-actions';
      const mk = (txt, title, disabled, cls, fn) => {
        const b = document.createElement('button');
        b.type = 'button';
        b.textContent = txt;
        b.title = title;
        b.disabled = Boolean(disabled);
        if (cls) b.className = cls;
        b.addEventListener('click', (ev) => { ev.stopPropagation(); fn(); });
        return b;
      };
      bar.appendChild(mk('↻', 'Rotate 90°', false, '', () => actions.onRotate(idx)));
      bar.appendChild(mk('↑', 'Move up', idx === 0, '', () => actions.onMove(idx, idx - 1)));
      bar.appendChild(mk('↓', 'Move down', idx === pages.length - 1, '', () => actions.onMove(idx, idx + 1)));
      bar.appendChild(mk('×', 'Delete page', pages.length <= 1, 'del', () => actions.onDelete(idx)));
      card.appendChild(bar);

      container.appendChild(card);
    });
  }

  async function exportSejdaPdfBytes(srcDataUrl, pages, annotations, shapes) {
    const { PDFDocument, StandardFonts, rgb, degrees } = global.PDFLib;
    const pro = global.SmartBizPdfPro;

    const b64 = String(srcDataUrl).split(',')[1] || '';
    const bin = atob(b64);
    const bytes = new Uint8Array(bin.length);
    for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);

    const srcDoc = await PDFDocument.load(bytes, { ignoreEncryption: true });
    const outDoc = await PDFDocument.create();
    const form = outDoc.getForm();
    const usedFieldNames = new Set();
    const radioGroups = {};
    const fontCache = {};

    const pickFont = async (fontCss, bold, italic) => {
      const key = pro && typeof pro.resolveFontFamilyKey === 'function'
        ? pro.resolveFontFamilyKey(fontCss)
        : 'Helvetica';
      const suffix = key === 'Courier'
        ? (bold && italic ? 'BoldOblique' : bold ? 'Bold' : italic ? 'Oblique' : '')
        : key === 'Helvetica'
          ? (bold && italic ? 'BoldOblique' : bold ? 'Bold' : italic ? 'Oblique' : '')
          : (bold && italic ? 'BoldItalic' : bold ? 'Bold' : italic ? 'Italic' : '');
      const name = key + suffix;
      if (!fontCache[name]) fontCache[name] = await outDoc.embedFont(StandardFonts[name] || StandardFonts.Helvetica);
      return fontCache[name];
    };

    const effectivePages = Array.isArray(pages) && pages.length ? pages : [{ pageUid: 'pg_1', origPage: 1, rotation: 0 }];

    for (let i = 0; i < effectivePages.length; i++) {
      const lp = effectivePages[i];
      let outPage;
      if (lp.origPage && lp.origPage >= 1 && lp.origPage <= srcDoc.getPageCount()) {
        const [copied] = await outDoc.copyPages(srcDoc, [lp.origPage - 1]);
        outPage = outDoc.addPage(copied);
      } else {
        outPage = outDoc.addPage([lp.width || 595, lp.height || 842]);
      }
      if (lp.rotation) {
        const curRot = outPage.getRotation().angle || 0;
        outPage.setRotation(degrees((curRot + lp.rotation) % 360));
      }

      const { width, height } = outPage.getSize();
      const pageAnns = (annotations || []).filter((a) => (a.pageUid ? a.pageUid === lp.pageUid : (a.page || 1) === (lp.origPage || i + 1)));
      const pageShapes = (shapes || []).filter((s) => s.pageUid === lp.pageUid);

      // 0. True Sejda-grade text suppression: hide ONLY the edited line's original text glyphs
      // using PDF text render mode `3 Tr` so watermarks, shaded rows & vertical table borders stay 100% intact!
      const suppressor = global.SmartBizPdfStreamSuppress;
      const replaceTargets = pageAnns.filter((a) => a.kind === 'replace' && pro.isReplaceAnnotationModified(a));
      const suppressedIds = (suppressor && typeof suppressor.suppressPageTextInPdfLib === 'function' && replaceTargets.length > 0 && lp.origPage)
        ? suppressor.suppressPageTextInPdfLib(outDoc, outPage, replaceTargets)
        : new Set();

      // 1. Whiteouts, highlights, text replacements, text boxes, images, AcroForm widgets
      for (const ann of pageAnns) {
        const x = ann.x * width;
        if (ann.kind === 'whiteout' || ann.kind === 'highlight') {
          const w = (ann.w || 0.28) * width;
          const h = (ann.h || 0.04) * height;
          const y = Math.max(0, height - ann.y * height - h);
          if (ann.kind === 'whiteout') {
            outPage.drawRectangle({ x, y, width: w, height: h, color: rgb(1, 1, 1) });
          } else {
            outPage.drawRectangle({ x, y, width: w, height: h, color: rgb(0.996, 0.94, 0.54), opacity: 0.48 });
          }
        } else if (ann.kind === 'image' && ann.src) {
          try {
            const imgB64 = String(ann.src).split(',')[1] || '';
            const imgBin = atob(imgB64);
            const imgBytes = new Uint8Array(imgBin.length);
            for (let k = 0; k < imgBin.length; k++) imgBytes[k] = imgBin.charCodeAt(k);
            const embedded = String(ann.src).includes('image/png')
              ? await outDoc.embedPng(imgBytes)
              : await outDoc.embedJpg(imgBytes);
            const w = (ann.w || 0.24) * width;
            const h = (ann.h || 0.16) * height;
            const y = Math.max(0, height - ann.y * height - h);
            outPage.drawImage(embedded, {
              x, y, width: w, height: h,
              rotate: degrees(-(ann.rotation || 0))
            });
          } catch {}
        } else if (ann.kind === 'form_text') {
          const w = (ann.w || 0.28) * width;
          const h = (ann.h || 0.042) * height;
          const y = Math.max(0, height - ann.y * height - h);
          const fname = pro.deduplicateFieldName(ann.fieldName || 'text_field', usedFieldNames);
          const tf = form.createTextField(fname);
          if (ann.value) tf.setText(String(ann.value));
          tf.addToPage(outPage, { x, y, width: w, height: h, borderWidth: 1, borderColor: rgb(0.15, 0.39, 0.92), backgroundColor: rgb(0.94, 0.96, 1) });
        } else if (ann.kind === 'form_checkbox') {
          const sz = Math.max(12, (ann.h || 0.028) * height);
          const y = Math.max(0, height - ann.y * height - sz);
          const fname = pro.deduplicateFieldName(ann.fieldName || 'checkbox', usedFieldNames);
          const cb = form.createCheckBox(fname);
          cb.addToPage(outPage, { x, y, width: sz, height: sz, borderWidth: 1 });
          if (ann.checked) cb.check();
          if (ann.label) {
            const lf = await pickFont('Inter', false, false);
            outPage.drawText(String(ann.label), { x: x + sz + 5, y: y + 2, size: 10, font: lf, color: rgb(0.07, 0.09, 0.15) });
          }
        } else if (ann.kind === 'form_radio') {
          const sz = Math.max(12, (ann.h || 0.028) * height);
          const y = Math.max(0, height - ann.y * height - sz);
          const gname = String(ann.groupName || 'radio_group_1').replace(/[^a-zA-Z0-9_]/g, '_') || 'radio_group_1';
          if (!radioGroups[gname]) radioGroups[gname] = form.createRadioGroup(gname);
          const optName = pro.deduplicateFieldName(ann.label || ann.fieldName || 'opt', usedFieldNames);
          radioGroups[gname].addOptionToPage(optName, outPage, { x, y, width: sz, height: sz, borderWidth: 1 });
          if (ann.checked) radioGroups[gname].select(optName);
          if (ann.label) {
            const lf = await pickFont('Inter', false, false);
            outPage.drawText(String(ann.label), { x: x + sz + 5, y: y + 2, size: 10, font: lf, color: rgb(0.07, 0.09, 0.15) });
          }
        } else {
          if (ann.kind === 'replace' && !pro.isReplaceAnnotationModified(ann)) {
            continue;
          }
          pro.sanitizeAnnotationColors(ann);
          const rawText = String(ann.text || '').replace(/×$/, '');
          const cleanText = rawText.replace(/[\r\n]+/g, ' ').replace(/[^\x20-\x7E]/g, ' ').trim();
          const sz = Math.max(7, Number(ann.size) || 12);
          const f = await pickFont(ann.font, Boolean(ann.bold), Boolean(ann.italic));
          const origBoxH = Math.max(sz * 1.12, (ann.h || 0) * height);
          const boxTop = ann.y * height;
          const boxBottom = Math.max(0, height - boxTop - origBoxH);
          const textW = cleanText ? f.widthOfTextAtSize(cleanText, sz) : 0;
          // Draw opaque cover rectangle ONLY when original PDF text could not be suppressed via 3 Tr
          if (ann.kind === 'replace' && !suppressedIds.has(ann.id)) {
            const [br, bg, bb] = pro.hexToRgbTuple(ann.bgColor || '#FFFFFF', [1, 1, 1]);
            const desiredW = Math.max((ann.w || 0.04) * width, textW + 1);
            const clamped = typeof pro.clampCoverBounds === 'function'
              ? pro.clampCoverBounds(Math.max(0, x - 0.5), desiredW + 1, ann.cellLeft, ann.cellRight, width)
              : { x: Math.max(0, x - 0.5), width: desiredW + 1 };
            outPage.drawRectangle({
              x: clamped.x,
              y: boxBottom,
              width: clamped.width,
              height: origBoxH,
              color: rgb(br, bg, bb)
            });
          }
          if (cleanText) {
            const [r, g, b] = pro.hexToRgbTuple(ann.color || '#111827', [0.07, 0.09, 0.15]);
            const textY = boxBottom + Math.max(0.8, (origBoxH - sz * 0.72) * 0.45);
            outPage.drawText(cleanText, { x, y: textY, size: sz, font: f, color: rgb(r, g, b) });
            if (ann.underline) {
              outPage.drawLine({ start: { x, y: textY - 1.5 }, end: { x: x + textW, y: textY - 1.5 }, thickness: Math.max(0.6, sz * 0.06), color: rgb(r, g, b) });
            }
          }
        }
      }

      // 2. Vector pencil strokes & shapes
      for (const s of pageShapes) {
        const [r, g, b] = pro.hexToRgbTuple(s.color || '#047857');
        const col = rgb(r, g, b);
        const thickness = Math.max(1, Number(s.width) || 2.5);
        if (s.kind === 'draw_pencil' && Array.isArray(s.points) && s.points.length > 1) {
          for (let pIdx = 1; pIdx < s.points.length; pIdx++) {
            const a = s.points[pIdx - 1];
            const c = s.points[pIdx];
            outPage.drawLine({
              start: { x: a.x * width, y: height - a.y * height },
              end: { x: c.x * width, y: height - c.y * height },
              thickness, color: col
            });
          }
        } else if (s.kind === 'shape_rect') {
          const rx = Math.min(s.x1, s.x2) * width;
          const rw = Math.abs(s.x2 - s.x1) * width;
          const rh = Math.abs(s.y2 - s.y1) * height;
          const ry = height - Math.max(s.y1, s.y2) * height;
          outPage.drawRectangle({ x: rx, y: ry, width: rw, height: rh, borderColor: col, borderWidth: thickness });
        } else if (s.kind === 'shape_ellipse') {
          const cx = ((s.x1 + s.x2) / 2) * width;
          const cy = height - ((s.y1 + s.y2) / 2) * height;
          const rx = (Math.abs(s.x2 - s.x1) / 2) * width;
          const ry = (Math.abs(s.y2 - s.y1) / 2) * height;
          outPage.drawEllipse({ x: cx, y: cy, xScale: rx, yScale: ry, borderColor: col, borderWidth: thickness });
        } else if (s.kind === 'shape_line') {
          outPage.drawLine({
            start: { x: s.x1 * width, y: height - s.y1 * height },
            end: { x: s.x2 * width, y: height - s.y2 * height },
            thickness, color: col
          });
        }
      }
    }

    return outDoc.save();
  }

  global.SmartBizPdfEditorUI = {
    renderDrawLayer,
    attachImageWidget,
    attachFormWidget,
    renderPageSidebar,
    exportSejdaPdfBytes
  };
})(typeof window !== 'undefined' ? window : globalThis);

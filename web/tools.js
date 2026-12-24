(() => {
  'use strict';

  const RECENT_KEY = 'smartbiz_recent_tools_v1';
  const FAV_KEY = 'smartbiz_fav_tools_v1';
  const PDF_LIB_URL = 'https://cdn.jsdelivr.net/npm/pdf-lib@1.17.1/dist/pdf-lib.min.js';
  const PDF_JS_URL = 'https://cdnjs.cloudflare.com/ajax/libs/pdf.js/3.11.174/pdf.min.js';
  const PDF_WORKER_URL = 'https://cdnjs.cloudflare.com/ajax/libs/pdf.js/3.11.174/pdf.worker.min.js';
  const JSZIP_URL = 'https://cdn.jsdelivr.net/npm/jszip@3.10.1/dist/jszip.min.js';

  const CATS = {
    merge: { title: 'MERGE', bg: '#ECFDF5', fg: '#047857' },
    split: { title: 'SPLIT', bg: '#F0FDF4', fg: '#15803D' },
    edit_sign: { title: 'EDIT & SIGN', bg: '#EFF6FF', fg: '#1D4ED8' },
    compress: { title: 'COMPRESS', bg: '#ECFEFF', fg: '#0E7490' },
    security: { title: 'SECURITY', bg: '#F0FDFA', fg: '#0F766E' },
    convert_from: { title: 'CONVERT FROM PDF', bg: '#FFF7ED', fg: '#C2410C' },
    convert_to: { title: 'CONVERT TO PDF', bg: '#F5F3FF', fg: '#6D28D9' },
    other: { title: 'OTHER', bg: '#FFF1F2', fg: '#BE123C' }
  };

  const TOOLS = [
    { id: 'merge', title: 'Merge PDF', cat: 'merge', icon: '⊞', mode: 'multi_pdf', desc: 'Combine multiple PDFs into one clean document', steps: ['Upload or drag 2+ PDF files from your device.', 'Reorder files with the Up/Down buttons if needed.', 'Click Process & Download to get one merged PDF.'] },
    { id: 'alternate_mix', title: 'Alternate & Mix', cat: 'merge', icon: '⇄', mode: 'multi_pdf', desc: 'Interleave pages from two PDFs (A1, B1, A2, B2…)', steps: ['Upload two PDFs (e.g., front and back scans).', 'Pages alternate automatically in A1, B1, A2, B2 order.', 'Download the combined PDF instantly.'] },
    { id: 'organize', title: 'Organize Pages', cat: 'merge', icon: '▦', mode: 'single_pdf', desc: 'Reorder PDF pages and remove unwanted ones', steps: ['Upload a PDF to view all page badges.', 'Shift pages left/right or remove extras.', 'Download your freshly ordered PDF.'] },

    { id: 'extract_pages', title: 'Extract Pages', cat: 'split', icon: '✂', mode: 'single_pdf', desc: 'Save specific pages or ranges into a new PDF', steps: ['Upload your PDF file.', 'Enter page numbers or ranges such as 1, 3-5, 8.', 'Download a PDF with only those selected pages.'] },
    { id: 'split_by_pages', title: 'Split by Pages', cat: 'split', icon: '⑂', mode: 'single_pdf', desc: 'Break a PDF into separate smaller PDF files', steps: ['Upload a multi-page PDF document.', 'Choose how many pages go in each split PDF.', 'Download a ZIP pack (or individual PDFs offline).'] },
    { id: 'split_in_half', title: 'Split in Half', cat: 'split', icon: '◫', mode: 'single_pdf', desc: 'Cut wide two-page spreads vertically down the middle', steps: ['Upload a landscape double-page spread PDF.', 'Each page is sliced cleanly into Left and Right pages.', 'Download the single-page reading-order PDF.'] },

    { id: 'edit_pdf', title: 'Edit PDF & Text', cat: 'edit_sign', icon: '✎', mode: 'editor', desc: 'Edit text, fonts, colors, whiteout & highlights', steps: ['Open the Pro Studio editor directly.', 'Use the formatting ribbon or PDF Canvas tools.', 'Press Ctrl+S to save or click Download PDF when finished.'] },
    { id: 'fill_sign', title: 'Fill & Sign', cat: 'edit_sign', icon: '✍', mode: 'single_pdf', desc: 'Draw or type a signature and stamp it on any page', steps: ['Upload the PDF you want to sign.', 'Create a drawn or typed signature in the popup pad.', 'Adjust page, position & size, then download your signed PDF.'] },
    { id: 'delete_pages', title: 'Delete Pages', cat: 'edit_sign', icon: '⌫', mode: 'single_pdf', desc: 'Remove blank or unwanted pages from a PDF', steps: ['Upload your PDF document.', 'Click any page badge to mark it for removal.', 'Download the cleaned PDF.'] },

    { id: 'compress', title: 'Compress PDF', cat: 'compress', icon: '⇥', mode: 'single_pdf', desc: 'Shrink PDF file size with live estimate & before/after bar', steps: ['Upload a large PDF file.', 'Pick Light, Balanced, or Maximum and check the live estimate.', 'Inspect the % saved bar, rename if needed, and download.'] },

    { id: 'watermark', title: 'Watermark', cat: 'security', icon: '◈', mode: 'single_pdf', desc: 'Stamp angled text watermarks across every page', steps: ['Upload your PDF file.', 'Enter watermark text and adjust opacity.', 'Download the watermarked PDF.'] },
    { id: 'remove_watermark', title: 'Remove Watermark', cat: 'security', icon: '✧', mode: 'single_pdf', desc: 'Clean text, stamps, transparent layers & light scan watermarks', steps: ['Upload any watermarked PDF file.', 'Review the live Before / After preview and choose cleaning mode.', 'Download the clean PDF without losing crisp text or borders.'] },
    { id: 'redact', title: 'Redact', cat: 'security', icon: '■', mode: 'single_pdf', desc: 'Permanently black out private areas on PDF pages', steps: ['Upload a PDF with sensitive information.', 'Pick the page and position the black redaction block.', 'Download a permanently flattened PDF with underlying text wiped.'] },
    { id: 'flatten', title: 'Flatten', cat: 'security', icon: '▤', mode: 'single_pdf', desc: 'Bake annotations & forms into static print sheets', steps: ['Upload any editable or annotated PDF.', 'Every page is cleanly rasterized into static PDF sheets.', 'Download the locked print-ready PDF.'] },

    { id: 'pdf_to_jpg', title: 'PDF to JPG', cat: 'convert_from', icon: '▧', mode: 'single_pdf', desc: 'Save every PDF page as a crisp JPG image with size estimate', steps: ['Upload the PDF document.', 'Adjust JPG quality and review the estimated output size.', 'Download a JPG (1 page) or ZIP pack of all page images.'] },
    { id: 'pdf_to_text', title: 'PDF to Text', cat: 'convert_from', icon: '≡', mode: 'single_pdf', desc: 'Extract readable text using pdf.js text layer', steps: ['Upload a text-based PDF document.', 'Review the extracted text preview and click Copy Text.', 'Or download as a lightweight .txt file.'] },

    { id: 'jpg_to_pdf', title: 'JPG to PDF', cat: 'convert_to', icon: '▣', mode: 'multi_img', desc: 'Convert JPG, PNG & WebP photos into a neat PDF', steps: ['Upload one or more JPG/PNG/WebP images.', 'Select A4, Letter, or Legal page size.', 'Download a single multi-page PDF.'] },
    { id: 'html_to_pdf', title: 'HTML to PDF', cat: 'convert_to', icon: '</>', mode: 'html', desc: 'Turn HTML or formatted notes into a crisp PDF', steps: ['Paste your HTML or plain text.', 'Choose A4, Letter, or Legal page size.', 'Download a paginated PDF instantly.'] },

    { id: 'rotate', title: 'Rotate Pages', cat: 'other', icon: '↻', mode: 'single_pdf', desc: 'Rotate sideways PDF pages 90°, 180°, or 270°', steps: ['Upload a sideways PDF.', 'Pick 90° Right, 180°, or 270° Left.', 'Download the properly oriented PDF.'] },
    { id: 'flip', title: 'Flip Pages', cat: 'other', icon: '⇹', mode: 'single_pdf', desc: 'Mirror PDF pages horizontally or vertically', steps: ['Upload a PDF file.', 'Choose horizontal and/or vertical mirror.', 'Download the flipped PDF.'] },
    { id: 'grayscale', title: 'Grayscale', cat: 'other', icon: '◐', mode: 'single_pdf', desc: 'Convert color PDFs to ink-saving black & white', steps: ['Upload any color PDF.', 'Every page is converted to crisp grayscale.', 'Download your B&W print-ready PDF.'] },
    { id: 'crop_margins', title: 'Crop & Margins', cat: 'other', icon: '⊞', mode: 'single_pdf', desc: 'Trim extra whitespace around every PDF page', steps: ['Upload a PDF with wide borders.', 'Adjust the margin trim slider.', 'Download the neatly cropped PDF.'] },
    { id: 'resize', title: 'Resize Page', cat: 'other', icon: '⤢', mode: 'single_pdf', desc: 'Standardize pages to A4, Letter, or Legal', steps: ['Upload a PDF with odd page sizes.', 'Select A4, Letter, or Legal.', 'Download a print-standardized PDF.'] },
    { id: 'n_up', title: 'N-up Layout', cat: 'other', icon: '⊟', mode: 'single_pdf', desc: 'Fit 2 or 4 pages on one sheet for handouts', steps: ['Upload a multi-page PDF or slide deck.', 'Choose 2-up or 4-up per sheet.', 'Download your paper-saving handout PDF.'] },
    { id: 'header_footer', title: 'Header & Footer', cat: 'other', icon: '☰', mode: 'single_pdf', desc: 'Stamp custom headers and footers on every page', steps: ['Upload your PDF file.', 'Type your top header and/or bottom footer text.', 'Download the branded PDF.'] },
    { id: 'page_numbers', title: 'Page Numbers', cat: 'other', icon: '#', mode: 'single_pdf', desc: 'Add crisp “Page 1 of N” labels automatically', steps: ['Upload any PDF document.', 'Choose Top/Bottom and Left/Center/Right alignment.', 'Download the numbered PDF.'] },
    { id: 'bates_numbering', title: 'Bates Numbering', cat: 'other', icon: '№', mode: 'single_pdf', desc: 'Stamp legal or invoice IDs (e.g. INV-0001…)', steps: ['Upload a contract or invoice bundle.', 'Enter a prefix (like INV-) and start number.', 'Download the sequentially stamped PDF.'] },
    { id: 'rename_metadata', title: 'Rename & Metadata', cat: 'other', icon: 'T', mode: 'single_pdf', desc: 'Set clean file name, title, and author metadata', steps: ['Upload a PDF file.', 'Set output file name, Title, and Author.', 'Download the updated PDF.'] },
    { id: 'remove_annotations', title: 'Remove Annotations', cat: 'other', icon: '⌫', mode: 'single_pdf', desc: 'Strip interactive overlays back to plain sheets', steps: ['Upload an annotated PDF.', 'Pages are rasterized cleanly without markup layers.', 'Download your clean PDF copy.'] }
  ];

  // Pure Precision Helpers (shared with automated Node tests)
  function formatBytes(bytes) {
    const safe = Math.max(0, Number(bytes) || 0);
    if (safe < 1024) return `${Math.round(safe)} B`;
    const units = ['KB', 'MB', 'GB', 'TB', 'PB'];
    const exp = Math.min(units.length, Math.max(1, Math.floor(Math.log(safe) / Math.log(1024))));
    const val = safe / Math.pow(1024, exp);
    return `${val.toFixed(1)} ${units[exp - 1]}`;
  }

  function compareSizes(inputBytes, outputBytes) {
    const safeIn = Math.max(0, Number(inputBytes) || 0);
    const safeOut = Math.max(0, Number(outputBytes) || 0);
    const delta = safeOut - safeIn;
    const beforeLabel = formatBytes(safeIn);
    const afterLabel = formatBytes(safeOut);

    if (safeIn === 0) {
      return {
        inputBytes: safeIn,
        outputBytes: safeOut,
        deltaBytes: delta,
        percentChange: 0,
        isSmaller: false,
        isSame: false,
        beforeLabel,
        afterLabel,
        badgeLabel: `Output ${afterLabel}`,
        barRatio: 1
      };
    }

    const pct = Math.round(((safeOut - safeIn) / safeIn) * 100);
    const isSmallerRaw = safeOut < safeIn;
    const isSame = safeOut === safeIn || (Math.abs(pct) === 0 && Math.abs(delta) < 512);
    const badgeLabel = isSame
      ? 'Same size'
      : isSmallerRaw
        ? `${Math.abs(pct)}% smaller (-${formatBytes(Math.abs(delta))})`
        : `+${Math.abs(pct)}% larger (+${formatBytes(Math.abs(delta))})`;
    const ratio = Math.min(1, Math.max(0.05, safeOut / safeIn));
    return {
      inputBytes: safeIn,
      outputBytes: safeOut,
      deltaBytes: delta,
      percentChange: pct,
      isSmaller: isSmallerRaw && !isSame,
      isSame,
      beforeLabel,
      afterLabel,
      badgeLabel,
      barRatio: isSame ? 1 : (isSmallerRaw ? ratio : 1)
    };
  }

  function estimateCompressedSize(inputBytes, level) {
    const safeIn = Math.max(0, Number(inputBytes) || 0);
    const [minF, maxF] = level === 'light'
      ? [0.65, 0.90]
      : level === 'max'
        ? [0.22, 0.45]
        : [0.40, 0.68];
    const minB = Math.max(Math.min(1024, safeIn), Math.floor(safeIn * minF));
    const maxB = Math.max(minB, Math.floor(safeIn * maxF));
    return { minBytes: minB, maxBytes: maxB, label: `Est. ${formatBytes(minB)} – ${formatBytes(maxB)}` };
  }

  function estimateJpgOutputSize(inputBytes, quality) {
    const safeIn = Math.max(0, Number(inputBytes) || 0);
    const q = Math.min(95, Math.max(40, Number(quality) || 86)) / 100;
    const minB = Math.max(Math.min(1024, safeIn), Math.floor(safeIn * (q * 0.6)));
    const maxB = Math.max(minB, Math.floor(safeIn * (q * 1.15)));
    return { minBytes: minB, maxBytes: maxB, label: `Est. ${formatBytes(minB)} – ${formatBytes(maxB)}` };
  }

  function sanitizeFileName(raw, fallback = 'SmartBiz_Output') {
    const cleaned = String(raw || '')
      .trim()
      .replace(/\.(pdf|zip|jpg|jpeg|png|webp|txt|html|htm|md)$/i, '')
      .replace(/[^a-zA-Z0-9._\- ()]/g, '_')
      .replace(/\s+/g, ' ')
      .trim()
      .replace(/^\.+|\.+$/g, '');
    return (cleaned || fallback).slice(0, 72);
  }

  function safeWinAnsi(input) {
    return String(input || '')
      .replace(/[\r\n]+/g, ' ')
      .replace(/[^\x20-\x7E]/g, ' ')
      .replace(/\s+/g, ' ')
      .trim();
  }

  function normalizeRotation(current, delta) {
    const a = (Number(current) || 0) + (Number(delta) || 0);
    return ((a % 360) + 360) % 360;
  }

  function parseRanges(spec, total) {
    const max = Math.max(0, parseInt(total, 10) || 0);
    if (max <= 0) return [];
    if (!spec || !String(spec).trim()) return Array.from({ length: max }, (_, i) => i);
    const out = [];
    String(spec).split(/[,;]/).map((t) => t.trim()).filter(Boolean).forEach((tok) => {
      if (tok.includes('-')) {
        const parts = tok.split('-').map((n) => parseInt(n.trim(), 10));
        if (parts.length === 2 && Number.isFinite(parts[0]) && Number.isFinite(parts[1])) {
          const s = Math.max(1, Math.min(max, parts[0]));
          const e = Math.max(1, Math.min(max, parts[1]));
          if (s <= e) for (let i = s; i <= e; i++) out.push(i - 1);
          else for (let i = s; i >= e; i--) out.push(i - 1);
        }
      } else {
        const n = parseInt(tok, 10);
        if (Number.isFinite(n) && n >= 1 && n <= max) out.push(n - 1);
      }
    });
    return out.length ? out : Array.from({ length: max }, (_, i) => i);
  }

  function dataUrlToBytes(dataUrl) {
    const b64 = String(dataUrl || '').split(',')[1] || '';
    const bin = typeof atob === 'function'
      ? atob(b64)
      : Buffer.from(b64, 'base64').toString('binary');
    const bytes = new Uint8Array(bin.length);
    for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
    return bytes;
  }

  // Export helpers cleanly for Node automated tests without affecting browser behavior
  if (typeof window !== 'undefined') {
    window.__SmartBizToolsTest = {
      TOOLS,
      CATS,
      formatBytes,
      compareSizes,
      estimateCompressedSize,
      estimateJpgOutputSize,
      sanitizeFileName,
      safeWinAnsi,
      normalizeRotation,
      parseRanges,
      dataUrlToBytes
    };
  }

  // Exit early in non-DOM test environments
  if (typeof document === 'undefined' || !document.getElementById('btn-all-tools')) return;

  const byId = (id) => TOOLS.find((t) => t.id === id) || TOOLS[0];
  const byCat = (cat) => TOOLS.filter((t) => t.cat === cat);
  const bridge = () => window.SmartBizBridge || { showView: () => {}, openDashboard: () => {}, toast: (m) => alert(m), escapeHtml: (s) => String(s || '') };
  const esc = (s) => bridge().escapeHtml(s);
  const $ = (id) => document.getElementById(id);

  function loadRecents() {
    try { return JSON.parse(localStorage.getItem(RECENT_KEY) || '[]').filter((id) => TOOLS.some((t) => t.id === id)); }
    catch { return []; }
  }
  function pushRecent(id) {
    const next = [id, ...loadRecents().filter((x) => x !== id)].slice(0, 5);
    try { localStorage.setItem(RECENT_KEY, JSON.stringify(next)); } catch {}
  }

  function loadFavTools() {
    try { return new Set(JSON.parse(localStorage.getItem(FAV_KEY) || '[]').filter((id) => TOOLS.some((t) => t.id === id))); }
    catch { return new Set(); }
  }
  let favTools = loadFavTools();
  function saveFavTools() {
    try { localStorage.setItem(FAV_KEY, JSON.stringify(Array.from(favTools))); } catch {}
  }
  function toggleFavTool(id) {
    if (favTools.has(id)) favTools.delete(id);
    else favTools.add(id);
    saveFavTools();
    syncRunnerFavBtn();
  }
  function syncRunnerFavBtn() {
    const btn = $('runner-fav-btn');
    if (!btn || !activeTool) return;
    const isFav = favTools.has(activeTool.id);
    btn.textContent = isFav ? '★' : '☆';
    btn.classList.toggle('active', isFav);
    btn.setAttribute('aria-label', isFav ? 'Remove from favorites' : 'Pin to favorites');
  }

  const loadedScripts = {};
  function loadScript(src) {
    if (loadedScripts[src]) return loadedScripts[src];
    loadedScripts[src] = new Promise((resolve, reject) => {
      const s = document.createElement('script');
      s.src = src;
      s.async = true;
      s.onload = () => resolve();
      s.onerror = () => reject(new Error(`Failed to load ${src}`));
      document.head.appendChild(s);
    });
    return loadedScripts[src];
  }
  async function ensurePdfLib() {
    if (!window.PDFLib) await loadScript(PDF_LIB_URL);
    return window.PDFLib;
  }
  async function ensurePdfJs() {
    if (!window.pdfjsLib) {
      await loadScript(PDF_JS_URL);
      window.pdfjsLib.GlobalWorkerOptions.workerSrc = PDF_WORKER_URL;
    }
    return window.pdfjsLib;
  }
  async function ensureJSZip() {
    if (!window.JSZip) await loadScript(JSZIP_URL);
    return window.JSZip;
  }

  function downloadBlob(name, blob) {
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = name;
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1200);
  }

  function pageSizePts(key) {
    if (key === 'letter') return [612, 792];
    if (key === 'legal') return [612, 1008];
    return [595.28, 841.89];
  }

  async function fileToJpegBytes(file) {
    return new Promise((resolve, reject) => {
      const url = URL.createObjectURL(file);
      const img = new Image();
      img.onload = () => {
        try {
          const cv = document.createElement('canvas');
          cv.width = img.naturalWidth || img.width;
          cv.height = img.naturalHeight || img.height;
          const ctx = cv.getContext('2d');
          ctx.fillStyle = '#FFFFFF';
          ctx.fillRect(0, 0, cv.width, cv.height);
          ctx.drawImage(img, 0, 0);
          URL.revokeObjectURL(url);
          resolve(dataUrlToBytes(cv.toDataURL('image/jpeg', 0.9)));
        } catch (err) {
          URL.revokeObjectURL(url);
          reject(err);
        }
      };
      img.onerror = () => {
        URL.revokeObjectURL(url);
        reject(new Error(`Could not decode image ${file.name}`));
      };
      img.src = url;
    });
  }

  function toolRowHtml(t) {
    const c = CATS[t.cat];
    const isFav = favTools.has(t.id);
    return `<div class="mega-tool-row">
      <button class="mega-tool-btn" data-launch-tool="${esc(t.id)}" type="button">
        <span class="tool-circle" style="background:${c.bg};color:${c.fg}">${esc(t.icon)}</span>
        <span>${esc(t.title)}</span>
      </button>
      <button class="mega-fav-btn ${isFav ? 'active' : ''}" data-fav-tool="${esc(t.id)}" type="button" title="${isFav ? 'Unstar' : 'Star favorite'}" aria-label="Toggle favorite ${esc(t.title)}">${isFav ? '★' : '☆'}</button>
    </div>`;
  }

  function renderMegaMenu(query = '') {
    const q = query.trim().toLowerCase();
    const wrap = $('mega-columns');
    if (!wrap) return;
    $('mega-tool-count').textContent = String(TOOLS.length);

    if (q) {
      const hits = TOOLS.filter((t) => t.title.toLowerCase().includes(q) || t.desc.toLowerCase().includes(q) || CATS[t.cat].title.toLowerCase().includes(q));
      wrap.style.gridTemplateColumns = 'repeat(auto-fill, minmax(220px, 1fr))';
      wrap.innerHTML = hits.length
        ? hits.map(toolRowHtml).join('')
        : `<p class="muted-note">No tools matched "${esc(query)}".</p>`;
    } else {
      wrap.style.gridTemplateColumns = '';
      const favList = Array.from(favTools).map(byId);
      const recents = loadRecents().map(byId);
      const recentList = recents.length ? recents : ['compress', 'edit_pdf', 'extract_pages', 'merge', 'crop_margins'].map(byId);
      const favBlock = favList.length
        ? `<div><h3 class="mega-cat-title">FAVORITES ★</h3>${favList.map(toolRowHtml).join('')}</div>`
        : '';
      const catBlock = (key) => `<div><h3 class="mega-cat-title">${esc(CATS[key].title)}</h3>${byCat(key).map(toolRowHtml).join('')}</div>`;
      wrap.innerHTML = `
        <div class="mega-col">${favBlock}<div><h3 class="mega-cat-title">RECENT ↺</h3>${recentList.map(toolRowHtml).join('')}</div></div>
        <div class="mega-col">${catBlock('merge')}${catBlock('split')}</div>
        <div class="mega-col">${catBlock('edit_sign')}${catBlock('compress')}${catBlock('security')}</div>
        <div class="mega-col">${catBlock('convert_from')}${catBlock('convert_to')}</div>
        <div class="mega-col">${catBlock('other')}</div>`;
    }

    wrap.querySelectorAll('[data-launch-tool]').forEach((btn) => {
      btn.addEventListener('click', () => {
        closeMegaMenu();
        openTool(btn.dataset.launchTool);
      });
    });
    wrap.querySelectorAll('[data-fav-tool]').forEach((btn) => {
      btn.addEventListener('click', (e) => {
        e.stopPropagation();
        toggleFavTool(btn.dataset.favTool);
        renderMegaMenu($('mega-search').value);
      });
    });
  }

  function openMegaMenu() {
    $('mega-search').value = '';
    renderMegaMenu('');
    $('all-tools-overlay').classList.remove('hidden');
    setTimeout(() => $('mega-search').focus(), 20);
  }
  function closeMegaMenu() {
    $('all-tools-overlay').classList.add('hidden');
  }

  // Guide Page
  function renderGuide(query = '') {
    const q = query.trim().toLowerCase();
    const wrap = $('guide-sections');
    const filtered = q
      ? TOOLS.filter((t) => t.title.toLowerCase().includes(q) || t.desc.toLowerCase().includes(q) || t.steps.some((s) => s.toLowerCase().includes(q)))
      : TOOLS;
    const html = Object.keys(CATS).map((catKey) => {
      const list = filtered.filter((t) => t.cat === catKey);
      if (!list.length) return '';
      const c = CATS[catKey];
      return `<div>
        <h3 class="guide-group-title">${esc(c.title)}</h3>
        <div class="guide-grid">
          ${list.map((t) => {
            const isFav = favTools.has(t.id);
            return `
            <article class="guide-card">
              <div class="guide-card-head">
                <span class="tool-circle lg" style="background:${c.bg};color:${c.fg}">${esc(t.icon)}</span>
                <div style="flex:1;min-width:0"><strong>${esc(t.title)}</strong><span>${esc(t.desc)}</span></div>
                <button class="mega-fav-btn ${isFav ? 'active' : ''}" data-guide-fav="${esc(t.id)}" type="button" aria-label="Star ${esc(t.title)}">${isFav ? '★' : '☆'}</button>
              </div>
              <ol class="guide-steps">${t.steps.map((s) => `<li>${esc(s)}</li>`).join('')}</ol>
              <button class="btn btn-outline btn-sm guide-try-btn" data-guide-try="${esc(t.id)}" type="button">Try Tool &rarr;</button>
            </article>`;
          }).join('')}
        </div>
      </div>`;
    }).join('');
    wrap.innerHTML = html || `<p class="muted-note">No guide cards matched "${esc(query)}".</p>`;
    wrap.querySelectorAll('[data-guide-try]').forEach((b) => b.addEventListener('click', () => openTool(b.dataset.guideTry)));
    wrap.querySelectorAll('[data-guide-fav]').forEach((b) => b.addEventListener('click', () => {
      toggleFavTool(b.dataset.guideFav);
      renderGuide($('guide-search').value);
    }));
  }

  function openGuide() {
    $('guide-search').value = '';
    renderGuide('');
    bridge().showView('view-guide');
  }

  // Tool Runner State
  let activeTool = TOOLS[0];
  let uploadedFiles = [];
  let pageCount = 0;
  let pageOrder = [];
  let deletedPages = new Set();
  let signatureDataUrl = null;
  let lastResultBlob = null;
  let lastResultName = 'SmartBiz_Output.pdf';
  let lastResultExt = 'pdf';
  let lastPreviewText = '';
  let selectedCompressPreset = 'balanced';
  let compressPreviewCache = {};
  let compressBusySet = new Set();
  let compressJobToken = 0;

  // Precision studio state (Watermark, Crop, Fill & Sign, Rotate)
  const TP = () => window.SmartBizToolPrecision;
  let toolThumbUrls = [];
  let toolThumbToken = 0;
  let wmText = 'CONFIDENTIAL';
  let wmOpacity = 0.30;
  let cropRectsByPage = {};
  let activeCropPage = 0;
  let sigScope = 'first';
  let sigPageSpec = '1';
  let sigSelectedPages = new Set([0]);
  let sigW = 28;
  let sigX = 55;
  let sigY = 72;
  let perPageRotations = {};

  function getCropRect(idx) {
    const cur = cropRectsByPage[idx];
    return cur ? { ...cur } : TP().createFullCropRect();
  }

  function resetPrecisionState() {
    toolThumbUrls = [];
    toolThumbToken++;
    wmText = 'CONFIDENTIAL';
    wmOpacity = 0.30;
    cropRectsByPage = {};
    activeCropPage = 0;
    sigScope = 'first';
    sigPageSpec = '1';
    sigSelectedPages = new Set([0]);
    sigW = 28;
    sigX = 55;
    sigY = 72;
    perPageRotations = {};
  }

  async function renderToolThumbnails(file, maxCount = 30, maxW = 540) {
    const token = ++toolThumbToken;
    toolThumbUrls = [];
    try {
      const pdfjs = await ensurePdfJs();
      const raw = new Uint8Array(await file.arrayBuffer());
      const doc = await pdfjs.getDocument({ data: raw }).promise;
      const limit = Math.min(doc.numPages, maxCount);
      for (let p = 1; p <= limit; p++) {
        if (token !== toolThumbToken) return;
        const page = await doc.getPage(p);
        const vp0 = page.getViewport({ scale: 1 });
        const scale = Math.min(1.8, maxW / vp0.width);
        const vp = page.getViewport({ scale });
        const cv = document.createElement('canvas');
        cv.width = Math.max(1, Math.round(vp.width));
        cv.height = Math.max(1, Math.round(vp.height));
        const ctx = cv.getContext('2d');
        ctx.fillStyle = '#FFFFFF';
        ctx.fillRect(0, 0, cv.width, cv.height);
        await page.render({ canvasContext: ctx, viewport: vp }).promise;
        toolThumbUrls[p - 1] = cv.toDataURL('image/jpeg', 0.78);
        if (p === 1 || p === limit || p % 4 === 0) {
          if (token === toolThumbToken) renderOptions();
        }
      }
    } catch {
      // Keep UI usable even if thumbnail rendering fails
    }
  }

  function updateWmPreviewLive() {
    const el = $('wm-live-text');
    const frame = $('wm-live-frame');
    if (!el || !frame) return;
    const text = (wmText || '').trim() || 'CONFIDENTIAL';
    const w = frame.clientWidth || 260;
    const h = frame.clientHeight || 360;
    const diag = Math.hypot(w, h);
    let px = Math.max(14, Math.min(38, w * 0.092));
    const estWidth = text.length * px * 0.60;
    if (estWidth > diag * 0.76 && estWidth > 0) {
      px = Math.max(10, px * ((diag * 0.76) / estWidth));
    }
    el.textContent = text;
    el.style.opacity = String(wmOpacity);
    el.style.fontSize = `${px}px`;
  }

  function updateSigLiveOverlay() {
    const overlay = $('sig-live-overlay');
    if (!overlay || !signatureDataUrl) return;
    overlay.style.width = `${sigW}%`;
    overlay.style.left = `${Math.max(0, Math.min(sigX, 100 - sigW))}%`;
    overlay.style.top = `${Math.max(0, Math.min(sigY, 92))}%`;
  }

  function getActiveSigPreviewPage() {
    const pages = TP().resolveSignaturePages(sigScope, sigPageSpec, sigSelectedPages, pageCount || 1);
    return pages[0] || 0;
  }

  function compressPresetParams(level) {
    if (level === 'max') return { maxW: 880, quality: 0.42 };
    if (level === 'light') return { maxW: 1400, quality: 0.88 };
    return { maxW: 1120, quality: 0.65 };
  }

  function setRunnerStep(step) {
    const order = { upload: 1, edit: 2, download: 3 };
    const idx = order[step] || 1;
    document.querySelectorAll('#runner-flow-strip [data-rstep]').forEach((el) => {
      const n = order[el.dataset.rstep];
      el.classList.toggle('active', n === idx);
      el.classList.toggle('done', n < idx);
      el.querySelector('.flow-num').textContent = n < idx ? '✓' : String(n);
    });
  }

  function openTool(toolId) {
    const spec = byId(toolId);
    pushRecent(spec.id);
    if (spec.id === 'edit_pdf') {
      bridge().openBlankEditor();
      return;
    }
    activeTool = spec;
    uploadedFiles = [];
    pageCount = 0;
    pageOrder = [];
    deletedPages = new Set();
    signatureDataUrl = null;
    lastResultBlob = null;
    lastPreviewText = '';
    selectedCompressPreset = 'balanced';
    compressPreviewCache = {};
    compressBusySet = new Set();
    compressJobToken++;
    resetPrecisionState();

    const c = CATS[spec.cat];
    $('runner-icon-circle').style.background = c.bg;
    $('runner-icon-circle').style.color = c.fg;
    $('runner-icon-circle').textContent = spec.icon;
    $('runner-title').textContent = spec.title;
    $('runner-category').textContent = c.title;
    $('runner-desc').textContent = spec.desc;
    $('runner-output-name').value = `SmartBiz_${spec.id}`;
    $('runner-file-list').innerHTML = '';
    $('runner-error').classList.add('hidden');
    $('runner-result-card').classList.add('hidden');
    $('result-text-preview').classList.add('hidden');
    if ($('result-copy-text')) $('result-copy-text').classList.add('hidden');
    syncRunnerFavBtn();

    const isHtml = spec.mode === 'html';
    $('runner-file-controls').classList.toggle('hidden', isHtml);
    $('runner-html-wrap').classList.toggle('hidden', !isHtml);

    const fileInput = $('runner-file-input');
    fileInput.value = '';
    if (spec.mode === 'multi_pdf') {
      fileInput.accept = '.pdf,application/pdf';
      fileInput.multiple = true;
      $('runner-upload-label').textContent = 'Upload or Drop 2+ PDF Files';
    } else if (spec.mode === 'multi_img') {
      fileInput.accept = 'image/jpeg,image/png,image/webp';
      fileInput.multiple = true;
      $('runner-upload-label').textContent = 'Upload or Drop JPG / PNG / WebP';
    } else {
      fileInput.accept = '.pdf,application/pdf';
      fileInput.multiple = false;
      $('runner-upload-label').textContent = 'Upload or Drop PDF File';
    }

    $('runner-options-card').classList.toggle('hidden', !isHtml);
    $('runner-process-btn').classList.toggle('hidden', !isHtml);
    setRunnerStep(isHtml ? 'edit' : 'upload');
    if (isHtml) renderOptions();
    bridge().showView('view-tool-runner');
  }

  function totalInputBytes() {
    return uploadedFiles.reduce((a, f) => a + (f.size || 0), 0);
  }

  function renderFileList() {
    const wrap = $('runner-file-list');
    wrap.innerHTML = uploadedFiles.map((f, idx) => `
      <div class="runner-file-row">
        <strong>${esc(f.name)}</strong>
        <span class="tabular">${formatBytes(f.size)}${f.pages ? ` • ${f.pages}p` : ''}</span>
        ${activeTool.mode === 'multi_pdf' ? `
          <button class="icon-btn sm" data-fup="${idx}" type="button" ${idx === 0 ? 'disabled' : ''}>↑</button>
          <button class="icon-btn sm" data-fdown="${idx}" type="button" ${idx === uploadedFiles.length - 1 ? 'disabled' : ''}>↓</button>` : ''}
        <button class="icon-btn sm" data-fdel="${idx}" type="button" style="color:var(--danger)">×</button>
      </div>`).join('');
    wrap.querySelectorAll('[data-fup]').forEach((b) => b.addEventListener('click', () => {
      const i = Number(b.dataset.fup);
      [uploadedFiles[i - 1], uploadedFiles[i]] = [uploadedFiles[i], uploadedFiles[i - 1]];
      renderFileList();
    }));
    wrap.querySelectorAll('[data-fdown]').forEach((b) => b.addEventListener('click', () => {
      const i = Number(b.dataset.fdown);
      [uploadedFiles[i], uploadedFiles[i + 1]] = [uploadedFiles[i + 1], uploadedFiles[i]];
      renderFileList();
    }));
    wrap.querySelectorAll('[data-fdel]').forEach((b) => b.addEventListener('click', () => {
      uploadedFiles.splice(Number(b.dataset.fdel), 1);
      renderFileList();
      syncRunnerVisibility();
    }));
  }

  function syncRunnerVisibility() {
    const ready = activeTool.mode === 'html' || (activeTool.mode === 'multi_pdf' ? uploadedFiles.length >= 2 : uploadedFiles.length >= 1);
    $('runner-options-card').classList.toggle('hidden', !ready);
    $('runner-process-btn').classList.toggle('hidden', !ready);
    if (ready) {
      setRunnerStep('edit');
      renderOptions();
    } else {
      setRunnerStep('upload');
    }
  }

  function renderCompressPresetCards() {
    const wrap = $('compress-preset-list');
    if (!wrap) return;
    const inBytes = totalInputBytes();
    const presets = [
      { key: 'light', label: 'Light (High Q)' },
      { key: 'balanced', label: 'Balanced (Recommended)' },
      { key: 'max', label: 'Maximum (Smallest)' }
    ];
    wrap.innerHTML = presets.map((p) => {
      const active = selectedCompressPreset === p.key;
      const entry = compressPreviewCache[p.key];
      const busy = compressBusySet.has(p.key);
      let statusHtml = '<span class="muted-note">Queued</span>';
      if (entry) {
        const cmp = compareSizes(inBytes, entry.blob.size);
        const cls = cmp.isSmaller ? 'smaller' : (cmp.isSame ? '' : 'larger');
        statusHtml = `<span class="compress-size-chip tabular ${cls}">${formatBytes(entry.blob.size)} · ${esc(cmp.badgeLabel)}</span>`;
      } else if (busy) {
        statusHtml = '<span class="compress-measuring">Measuring…</span>';
      }
      return `<button type="button" class="compress-preset-card ${active ? 'active' : ''}" data-comp-preset="${p.key}">
        <strong>${esc(p.label)}</strong>
        ${statusHtml}
      </button>`;
    }).join('');
    wrap.querySelectorAll('[data-comp-preset]').forEach((b) => {
      b.addEventListener('click', () => {
        selectedCompressPreset = b.dataset.compPreset;
        renderCompressPresetCards();
        updateEstimateBanner();
      });
    });
  }

  async function measureAllCompressionPresets() {
    if (activeTool.id !== 'compress' || !uploadedFiles.length) return;
    const token = ++compressJobToken;
    compressPreviewCache = {};
    compressBusySet = new Set();
    const raw = new Uint8Array(await uploadedFiles[0].arrayBuffer());
    const order = [selectedCompressPreset, 'light', 'balanced', 'max'].filter((v, i, a) => a.indexOf(v) === i);
    for (const lvl of order) {
      if (token !== compressJobToken) return;
      compressBusySet.add(lvl);
      renderCompressPresetCards();
      updateEstimateBanner();
      try {
        const p = compressPresetParams(lvl);
        const imgs = await renderPdfPages(raw, { maxW: p.maxW, quality: p.quality });
        if (token !== compressJobToken) return;
        const outBytes = await buildPdfFromJpegs(imgs);
        if (token !== compressJobToken) return;
        compressPreviewCache[lvl] = { blob: new Blob([outBytes], { type: 'application/pdf' }), pages: imgs.length };
      } catch {
        // Leave uncached so fallback runs on Download
      } finally {
        compressBusySet.delete(lvl);
        if (token === compressJobToken) {
          renderCompressPresetCards();
          updateEstimateBanner();
        }
      }
    }
  }

  function updateEstimateBanner() {
    const el = $('est-size-banner');
    if (!el) return;
    const inBytes = totalInputBytes();
    if (!inBytes) { el.classList.add('hidden'); return; }
    if (activeTool.id === 'compress') {
      const cached = compressPreviewCache[selectedCompressPreset];
      if (cached) {
        const cmp = compareSizes(inBytes, cached.blob.size);
        const isLarger = !cmp.isSmaller && !cmp.isSame;
        el.textContent = isLarger
          ? `Original: ${formatBytes(inBytes)}  →  Already compact (${formatBytes(cached.blob.size)}, ${cmp.badgeLabel})`
          : `Exact: ${formatBytes(inBytes)}  →  ${formatBytes(cached.blob.size)}  (${cmp.badgeLabel})`;
        el.classList.toggle('is-warn', isLarger);
      } else if (compressBusySet.has(selectedCompressPreset)) {
        el.textContent = `Original: ${formatBytes(inBytes)}  →  Computing exact compressed size…`;
        el.classList.remove('is-warn');
      } else {
        el.textContent = `Original: ${formatBytes(inBytes)}  →  Queued for exact size check…`;
        el.classList.remove('is-warn');
      }
      el.classList.remove('hidden');
      return;
    }
    if (activeTool.id === 'pdf_to_jpg' && $('opt-jpg-q')) {
      const est = estimateJpgOutputSize(inBytes, Number($('opt-jpg-q').value));
      el.textContent = `Current: ${formatBytes(inBytes)}  →  ${est.label}`;
      el.classList.remove('is-warn');
      el.classList.remove('hidden');
    }
  }

  function renderOptions() {
    const body = $('runner-options-body');
    const id = activeTool.id;
    let html = '';

    if (id === 'extract_pages') {
      html = `<label class="field"><span>Page ranges (e.g. 1, 3-5)</span><input id="opt-ranges" type="text" placeholder="Leave blank for all ${pageCount} pages" /></label>`;
    } else if (id === 'split_by_pages') {
      html = `<label class="field"><span>Pages per output PDF</span><input id="opt-chunk" type="number" min="1" max="${Math.max(2, pageCount)}" value="2" /></label>`;
    } else if (id === 'compress') {
      html = `<span class="field-label-inline">Compression strength (exact measured size)</span>
      <div id="compress-preset-list" class="compress-preset-list"></div>
      <div id="est-size-banner" class="est-size-banner tabular"></div>`;
    } else if (id === 'rotate') {
      const total = Math.max(0, pageCount);
      html = `<p class="muted-note">Rotate all pages together or rotate each page independently with zero reordering.</p>
      <div class="rot-batch-row">
        <button type="button" class="crop-pill-btn" data-rot-all="-90">↺ All 90° Left</button>
        <button type="button" class="crop-pill-btn" data-rot-all="90">↻ All 90° Right</button>
        <button type="button" class="crop-pill-btn" data-rot-all="180">⟳ All 180°</button>
        <button type="button" class="crop-pill-btn" id="btn-rot-reset-all">Reset All</button>
      </div>
      <div class="rot-grid">
        ${Array.from({ length: total }, (_, idx) => {
          const deg = TP().normalizeAngle(perPageRotations[idx] || 0);
          const thumb = toolThumbUrls[idx] || '';
          return `<div class="rot-card ${deg !== 0 ? 'rotated' : ''}">
            <div class="rot-thumb-wrap">
              ${thumb ? `<img src="${thumb}" alt="Page ${idx + 1}" style="transform: rotate(${deg}deg)" />` : `<span class="muted-note">Loading P${idx + 1}…</span>`}
            </div>
            <div class="rot-card-meta">
              <span>Page ${idx + 1}</span>
              <span class="rot-angle-badge tabular ${deg !== 0 ? 'nonzero' : ''}">${deg}°</span>
            </div>
            <div class="rot-card-btns">
              <button type="button" class="crop-pill-btn" data-rot-p="${idx}" data-rot-d="-90" aria-label="Rotate page ${idx + 1} left">↺ 90°</button>
              <button type="button" class="crop-pill-btn" data-rot-p="${idx}" data-rot-d="90" aria-label="Rotate page ${idx + 1} right">↻ 90°</button>
            </div>
          </div>`;
        }).join('')}
      </div>`;
    } else if (id === 'flip') {
      html = `<div class="opt-row"><label><input id="opt-fliph" type="checkbox" checked /> Mirror Horizontally</label><label><input id="opt-flipv" type="checkbox" /> Mirror Vertically</label></div>`;
    } else if (id === 'crop_margins') {
      const total = Math.max(1, pageCount);
      if (activeCropPage >= total) activeCropPage = total - 1;
      const rect = getCropRect(activeCropPage);
      const lPct = rect.left * 100, tPct = rect.top * 100;
      const wPct = (rect.right - rect.left) * 100, hPct = (rect.bottom - rect.top) * 100;
      const thumb = toolThumbUrls[activeCropPage] || '';
      const customCount = Array.from({ length: total }, (_, i) => TP().isCustomCrop(cropRectsByPage[i])).filter(Boolean).length;
      html = `<p class="muted-note">Drag the 4 green corners to crop Page ${activeCropPage + 1} like a mobile scanner. Custom cropped: ${customCount}/${total} page(s).</p>
      <div class="crop-stage-wrap">
        <div class="crop-page-nav">
          <button type="button" class="crop-pill-btn" id="btn-crop-prev" ${activeCropPage <= 0 ? 'disabled' : ''}>← Prev</button>
          <div class="crop-page-pills">
            ${Array.from({ length: total }, (_, i) => {
              const has = TP().isCustomCrop(cropRectsByPage[i]);
              return `<button type="button" class="crop-pill-btn ${i === activeCropPage ? 'active' : ''}" data-crop-page="${i}">P${i + 1}${has ? '<span class="crop-dot" title="Custom cropped"></span>' : ''}</button>`;
            }).join('')}
          </div>
          <button type="button" class="crop-pill-btn" id="btn-crop-next" ${activeCropPage >= total - 1 ? 'disabled' : ''}>Next →</button>
        </div>
        ${thumb ? `<div class="crop-viewport" id="crop-viewport">
          <img src="${thumb}" alt="Page ${activeCropPage + 1} crop preview" draggable="false" />
          <div class="crop-shade-clip">
            <div class="crop-shade-hole" id="crop-shade-hole" style="left:${lPct}%;top:${tPct}%;width:${wPct}%;height:${hPct}%"></div>
          </div>
          <div class="crop-box" id="crop-box" style="left:${lPct}%;top:${tPct}%;width:${wPct}%;height:${hPct}%">
            <div class="crop-grid-lines"></div>
            <div class="crop-handle nw" data-crop-h="nw" role="slider" aria-label="Top left crop corner"></div>
            <div class="crop-handle ne" data-crop-h="ne" role="slider" aria-label="Top right crop corner"></div>
            <div class="crop-handle sw" data-crop-h="sw" role="slider" aria-label="Bottom left crop corner"></div>
            <div class="crop-handle se" data-crop-h="se" role="slider" aria-label="Bottom right crop corner"></div>
          </div>
        </div>` : `<p class="muted-note" style="padding:28px 0">Rendering page preview…</p>`}
        <div class="crop-actions-row">
          <button type="button" class="btn btn-emerald btn-sm" id="btn-crop-all">Crop All ${total} Pages with Same Box</button>
          <button type="button" class="crop-pill-btn" id="btn-crop-reset-page">Reset Page</button>
          <button type="button" class="crop-pill-btn" id="btn-crop-reset-all">Reset All</button>
        </div>
        <span id="crop-dims-readout" class="muted-note tabular">Crop area: ${Math.round(wPct)}% × ${Math.round(hPct)}%</span>
      </div>`;
    } else if (['resize', 'jpg_to_pdf', 'html_to_pdf'].includes(id)) {
      html = `<label class="field"><span>Target Page Size</span><select id="opt-psize" class="ribbon-select"><option value="a4">A4</option><option value="letter">Letter</option><option value="legal">Legal</option></select></label>`;
    } else if (id === 'n_up') {
      html = `<label class="field"><span>Pages per sheet</span><select id="opt-nup" class="ribbon-select"><option value="2">2-up (Landscape)</option><option value="4">4-up (Portrait)</option></select></label>`;
    } else if (id === 'watermark') {
      const thumb = toolThumbUrls[0] || '';
      html = `<label class="field"><span>Watermark Text</span><input id="opt-wm" type="text" value="${esc(wmText)}" placeholder="CONFIDENTIAL" /></label>
      <label class="field"><span>Opacity: <b id="opt-wm-op-val">${Math.round(wmOpacity * 100)}%</b></span><input id="opt-wm-op" type="range" min="0.1" max="0.8" step="0.05" value="${wmOpacity}" /></label>
      <div class="wm-preview-stage">
        <span class="muted-note">Live Centered Preview (35° exact diagonal center)</span>
        <div class="wm-preview-frame" id="wm-live-frame">
          ${thumb ? `<img src="${thumb}" alt="Watermark page preview" />` : `<div style="width:240px;height:320px;background:#fff"></div>`}
          <div id="wm-live-text" class="wm-overlay-text">${esc(wmText || 'CONFIDENTIAL')}</div>
        </div>
      </div>`;
    } else if (id === 'remove_watermark') {
      html = `<div class="wm-clean-controls">
        <label class="field"><span>Cleaning Mode</span>
          <select id="opt-rwm-mode" class="ribbon-select">
            <option value="auto" selected>Auto Smart Clean (Recommended)</option>
            <option value="vector">Vector Layers Only (Keep Searchable)</option>
            <option value="scan_deep">Deep Clean for Scans</option>
          </select>
        </label>
        <label class="field"><span>Strength: <b id="opt-rwm-sens-val">55%</b></span>
          <input id="opt-rwm-sens" type="range" min="15" max="95" step="5" value="55" />
        </label>
        <label class="field"><span>Specific watermark text (optional)</span>
          <input id="opt-rwm-text" type="text" placeholder="e.g. CONFIDENTIAL" />
        </label>
      </div>
      <div id="opt-rwm-status" class="wm-clean-status hidden"></div>
      <div class="wm-clean-compare">
        <div class="wm-compare-pane">
          <span class="wm-compare-label">Before</span>
          <canvas id="rwm-before-canvas"></canvas>
        </div>
        <div class="wm-compare-pane">
          <span class="wm-compare-label after">After</span>
          <canvas id="rwm-after-canvas"></canvas>
        </div>
      </div>`;
    } else if (id === 'redact') {
      html = `<p class="muted-note">Target page is permanently flattened into a static image so underlying text cannot be copied.</p>
      <label class="field"><span>Page (1 to ${pageCount})</span><input id="opt-red-p" type="number" min="1" max="${Math.max(1, pageCount)}" value="1" /></label>
      <div class="opt-row">
        <label class="field" style="flex:1"><span>Left %</span><input id="opt-red-x" type="range" min="0" max="80" value="10" /></label>
        <label class="field" style="flex:1"><span>Top %</span><input id="opt-red-y" type="range" min="0" max="90" value="22" /></label>
      </div>
      <div class="opt-row">
        <label class="field" style="flex:1"><span>Width %</span><input id="opt-red-w" type="range" min="10" max="95" value="55" /></label>
        <label class="field" style="flex:1"><span>Height %</span><input id="opt-red-h" type="range" min="3" max="35" value="8" /></label>
      </div>`;
    } else if (id === 'header_footer') {
      html = `<label class="field"><span>Header text (top)</span><input id="opt-hdr" type="text" placeholder="Company Name" /></label><label class="field"><span>Footer text (bottom)</span><input id="opt-ftr" type="text" placeholder="Confidential" /></label>`;
    } else if (id === 'page_numbers') {
      html = `<div class="opt-row"><select id="opt-pn-pos" class="ribbon-select"><option value="bottom">Bottom</option><option value="top">Top</option></select><select id="opt-pn-align" class="ribbon-select"><option value="center">Center</option><option value="left">Left</option><option value="right">Right</option></select></div>`;
    } else if (id === 'bates_numbering') {
      html = `<div class="opt-row"><label class="field" style="flex:1"><span>Prefix</span><input id="opt-bates-p" type="text" value="INV-" /></label><label class="field" style="flex:1"><span>Start Number</span><input id="opt-bates-s" type="number" min="1" value="1" /></label></div>`;
    } else if (id === 'rename_metadata') {
      html = `<label class="field"><span>PDF Title</span><input id="opt-meta-t" type="text" placeholder="Optional document title" /></label><label class="field"><span>Author</span><input id="opt-meta-a" type="text" placeholder="Optional author name" /></label>`;
    } else if (id === 'pdf_to_jpg') {
      html = `<label class="field"><span>JPG Quality: <b id="opt-jpg-q-val">86%</b></span><input id="opt-jpg-q" type="range" min="40" max="95" value="86" /></label>
      <div id="est-size-banner" class="est-size-banner tabular"></div>`;
    } else if (id === 'fill_sign') {
      const total = Math.max(1, pageCount);
      const targets = TP().resolveSignaturePages(sigScope, sigPageSpec, sigSelectedPages, total);
      const previewIdx = getActiveSigPreviewPage();
      const thumb = toolThumbUrls[previewIdx] || '';
      const targetSummary = sigScope === 'all'
        ? `All ${total} pages`
        : sigScope === 'first'
          ? '1st Page Only'
          : `Pages: ${targets.map((i) => i + 1).join(', ')}`;
      html = `<button id="btn-open-sig" class="btn btn-all-tools btn-block" type="button">✍ ${signatureDataUrl ? 'Replace Signature' : 'Create Signature (Draw or Type)'}</button>
      <div class="stack-sm">
        <span class="field-label-inline">Where should this signature appear?</span>
        <div class="sig-scope-row">
          <button type="button" class="scope-chip ${sigScope === 'first' ? 'active' : ''}" data-sig-scope="first">1st Page Only</button>
          <button type="button" class="scope-chip ${sigScope === 'specific' ? 'active' : ''}" data-sig-scope="specific">Specific Pages</button>
          <button type="button" class="scope-chip ${sigScope === 'all' ? 'active' : ''}" data-sig-scope="all">All Pages (${total})</button>
        </div>
        ${sigScope === 'specific' ? `
          <label class="field"><span>Page numbers or range (e.g. 1, 3-5)</span><input id="opt-sig-spec" type="text" value="${esc(sigPageSpec)}" placeholder="1, 3-5" /></label>
          <div class="sig-page-pills">
            ${Array.from({ length: total }, (_, i) => `<button type="button" class="sig-page-chip ${targets.includes(i) ? 'active' : ''}" data-sig-chip="${i}">P${i + 1}</button>`).join('')}
          </div>` : ''}
        <span class="muted-note">Signature will be stamped on: <strong>${esc(targetSummary)}</strong></span>
      </div>
      ${signatureDataUrl ? `<div class="sig-live-stage">
        <span class="muted-note">Live placement preview (Page ${previewIdx + 1})</span>
        <div class="sig-live-frame">
          ${thumb ? `<img class="page-bg" src="${thumb}" alt="Page ${previewIdx + 1} preview" />` : `<div style="width:240px;height:320px;background:#fff"></div>`}
          <img id="sig-live-overlay" class="sig-live-overlay" src="${signatureDataUrl}" alt="Signature placement" />
        </div>
      </div>` : ''}
      <div class="opt-row">
        <label class="field" style="flex:1"><span>Width: <b id="opt-sig-w-val">${sigW}%</b></span><input id="opt-sig-w" type="range" min="14" max="50" value="${sigW}" /></label>
        <label class="field" style="flex:1"><span>Left: <b id="opt-sig-x-val">${sigX}%</b></span><input id="opt-sig-x" type="range" min="2" max="78" value="${sigX}" /></label>
      </div>
      <label class="field"><span>Top: <b id="opt-sig-y-val">${sigY}%</b></span><input id="opt-sig-y" type="range" min="5" max="88" value="${sigY}" /></label>`;
    } else if (id === 'organize') {
      html = `<p class="muted-note">Reorder or remove pages before downloading:</p><div class="page-grid" id="opt-org-grid"></div>`;
    } else if (id === 'delete_pages') {
      html = `<p class="muted-note">Click pages to mark them for deletion (${deletedPages.size} selected):</p><div class="page-grid" id="opt-del-grid"></div>`;
    } else {
      html = `<p class="muted-note">${esc(activeTool.desc)}. Ready to process privately in your browser.</p>`;
    }

    body.innerHTML = html;

    if ($('compress-preset-list')) renderCompressPresetCards();
    if ($('opt-jpg-q')) $('opt-jpg-q').addEventListener('input', (e) => {
      $('opt-jpg-q-val').textContent = `${e.target.value}%`;
      updateEstimateBanner();
    });
    updateEstimateBanner();

    // Watermark live bindings
    if ($('opt-wm')) {
      updateWmPreviewLive();
      $('opt-wm').addEventListener('input', (e) => { wmText = e.target.value; updateWmPreviewLive(); });
    }
    if ($('opt-wm-op')) {
      $('opt-wm-op').addEventListener('input', (e) => {
        wmOpacity = parseFloat(e.target.value) || 0.3;
        if ($('opt-wm-op-val')) $('opt-wm-op-val').textContent = `${Math.round(wmOpacity * 100)}%`;
        updateWmPreviewLive();
      });
    }

    // Remove Watermark live Before/After bindings
    if ($('opt-rwm-mode')) {
      let rwmTimer = null;
      const runRwmPreview = async () => {
        if (!uploadedFiles.length || !window.SmartBizWatermarkRemover) return;
        const bCan = $('rwm-before-canvas');
        const aCan = $('rwm-after-canvas');
        const st = $('opt-rwm-status');
        if (!bCan || !aCan) return;
        const mode = $('opt-rwm-mode').value || 'auto';
        const sensitivity = Number($('opt-rwm-sens')?.value ?? 55);
        const targetText = $('opt-rwm-text')?.value || '';
        try {
          if (st) { st.textContent = 'Analyzing page 1 preview…'; st.classList.remove('hidden'); }
          const origBytes = new Uint8Array(await uploadedFiles[0].arrayBuffer());
          const pdfjsLib = await ensurePdfJs();
          const origDoc = await pdfjsLib.getDocument({ data: origBytes.slice() }).promise;
          const origPage = await origDoc.getPage(1);
          const vp = origPage.getViewport({ scale: 0.9 });
          bCan.width = Math.max(1, Math.floor(vp.width));
          bCan.height = Math.max(1, Math.floor(vp.height));
          const bCtx = bCan.getContext('2d', { willReadFrequently: true });
          bCtx.fillStyle = '#FFFFFF';
          bCtx.fillRect(0, 0, bCan.width, bCan.height);
          await origPage.render({ canvasContext: bCtx, viewport: vp }).promise;

          const PDFLib = await ensurePdfLib();
          const res = await window.SmartBizWatermarkRemover.removeWatermarksFromPdfBytes(
            origBytes,
            { mode, sensitivity, targetText },
            { PDFLib, pdfjsLib }
          );
          const cleanDoc = await pdfjsLib.getDocument({ data: res.bytes.slice() }).promise;
          const cleanPage = await cleanDoc.getPage(1);
          const cvp = cleanPage.getViewport({ scale: 0.9 });
          aCan.width = Math.max(1, Math.floor(cvp.width));
          aCan.height = Math.max(1, Math.floor(cvp.height));
          const aCtx = aCan.getContext('2d');
          aCtx.fillStyle = '#FFFFFF';
          aCtx.fillRect(0, 0, aCan.width, aCan.height);
          await cleanPage.render({ canvasContext: aCtx, viewport: cvp }).promise;

          if (st) {
            const s = res.stats;
            st.textContent = s.totalRemoved > 0
              ? `Preview ready — cleaned ${s.totalRemoved} watermark item${s.totalRemoved === 1 ? '' : 's'} (text & borders kept crisp).`
              : 'Preview ready — no obvious watermarks detected. Try Deep Clean for Scans or higher Strength.';
            st.classList.remove('hidden');
          }
        } catch (err) {
          if (st) { st.textContent = `Preview note: ${err?.message || 'Ready to clean.'}`; st.classList.remove('hidden'); }
        }
      };
      const scheduleRwmPreview = () => {
        clearTimeout(rwmTimer);
        rwmTimer = setTimeout(runRwmPreview, 240);
      };
      $('opt-rwm-mode').addEventListener('change', scheduleRwmPreview);
      $('opt-rwm-sens')?.addEventListener('input', (e) => {
        if ($('opt-rwm-sens-val')) $('opt-rwm-sens-val').textContent = `${e.target.value}%`;
        scheduleRwmPreview();
      });
      $('opt-rwm-text')?.addEventListener('input', scheduleRwmPreview);
      scheduleRwmPreview();
    }

    // Visual Rotate bindings
    body.querySelectorAll('[data-rot-all]').forEach((b) => b.addEventListener('click', () => {
      perPageRotations = TP().rotateAllPagesMap(perPageRotations, pageCount, Number(b.dataset.rotAll));
      renderOptions();
    }));
    if ($('btn-rot-reset-all')) $('btn-rot-reset-all').addEventListener('click', () => {
      perPageRotations = {};
      renderOptions();
    });
    body.querySelectorAll('[data-rot-p]').forEach((b) => b.addEventListener('click', () => {
      perPageRotations = TP().rotateSinglePageMap(perPageRotations, Number(b.dataset.rotP), Number(b.dataset.rotD));
      renderOptions();
    }));

    // Visual Crop & Margins bindings (draggable 4 corners + box move + Crop All)
    body.querySelectorAll('[data-crop-page]').forEach((b) => b.addEventListener('click', () => {
      activeCropPage = Number(b.dataset.cropPage);
      renderOptions();
    }));
    if ($('btn-crop-prev')) $('btn-crop-prev').addEventListener('click', () => { if (activeCropPage > 0) { activeCropPage--; renderOptions(); } });
    if ($('btn-crop-next')) $('btn-crop-next').addEventListener('click', () => { if (activeCropPage < pageCount - 1) { activeCropPage++; renderOptions(); } });
    if ($('btn-crop-all')) $('btn-crop-all').addEventListener('click', () => {
      const cur = getCropRect(activeCropPage);
      cropRectsByPage = TP().cloneCropToAllPages(cur, pageCount);
      bridge().toast(`Applied Page ${activeCropPage + 1} crop box to all ${pageCount} pages`);
      renderOptions();
    });
    if ($('btn-crop-reset-page')) $('btn-crop-reset-page').addEventListener('click', () => {
      delete cropRectsByPage[activeCropPage];
      renderOptions();
    });
    if ($('btn-crop-reset-all')) $('btn-crop-reset-all').addEventListener('click', () => {
      cropRectsByPage = {};
      renderOptions();
    });

    const cropVp = $('crop-viewport');
    const cropBox = $('crop-box');
    const shadeHole = $('crop-shade-hole');
    if (cropVp && cropBox) {
      let dragState = null;
      const paintCropDom = (r) => {
        const l = r.left * 100, t = r.top * 100;
        const w = (r.right - r.left) * 100, h = (r.bottom - r.top) * 100;
        cropBox.style.left = `${l}%`; cropBox.style.top = `${t}%`;
        cropBox.style.width = `${w}%`; cropBox.style.height = `${h}%`;
        if (shadeHole) {
          shadeHole.style.left = `${l}%`; shadeHole.style.top = `${t}%`;
          shadeHole.style.width = `${w}%`; shadeHole.style.height = `${h}%`;
        }
        if ($('crop-dims-readout')) $('crop-dims-readout').textContent = `Crop area: ${Math.round(w)}% × ${Math.round(h)}%`;
      };
      const startDrag = (mode, e) => {
        e.preventDefault();
        e.stopPropagation();
        const vr = cropVp.getBoundingClientRect();
        dragState = { mode, startX: e.clientX, startY: e.clientY, startRect: getCropRect(activeCropPage), vr };
        e.currentTarget.setPointerCapture?.(e.pointerId);
      };
      cropBox.querySelectorAll('[data-crop-h]').forEach((h) => {
        h.addEventListener('pointerdown', (e) => startDrag(h.dataset.cropH, e));
      });
      cropBox.addEventListener('pointerdown', (e) => {
        if (e.target.dataset && e.target.dataset.cropH) return;
        startDrag('move', e);
      });
      cropVp.addEventListener('pointermove', (e) => {
        if (!dragState) return;
        const dx = (e.clientX - dragState.startX) / Math.max(1, dragState.vr.width);
        const dy = (e.clientY - dragState.startY) / Math.max(1, dragState.vr.height);
        const s = dragState.startRect;
        let next = { ...s };
        if (dragState.mode === 'move') {
          const spanX = s.right - s.left, spanY = s.bottom - s.top;
          const nl = Math.max(0, Math.min(1 - spanX, s.left + dx));
          const nt = Math.max(0, Math.min(1 - spanY, s.top + dy));
          next = { left: nl, top: nt, right: nl + spanX, bottom: nt + spanY };
        } else {
          if (dragState.mode.includes('w')) next.left = s.left + dx;
          if (dragState.mode.includes('e')) next.right = s.right + dx;
          if (dragState.mode.includes('n')) next.top = s.top + dy;
          if (dragState.mode.includes('s')) next.bottom = s.bottom + dy;
        }
        next = TP().clampCropRect(next);
        cropRectsByPage[activeCropPage] = next;
        paintCropDom(next);
      });
      const endDrag = () => {
        if (!dragState) return;
        dragState = null;
        renderOptions();
      };
      cropVp.addEventListener('pointerup', endDrag);
      cropVp.addEventListener('pointercancel', endDrag);
    }

    // Fill & Sign bindings
    if ($('btn-open-sig')) $('btn-open-sig').addEventListener('click', openSignatureModal);
    body.querySelectorAll('[data-sig-scope]').forEach((b) => b.addEventListener('click', () => {
      sigScope = b.dataset.sigScope;
      renderOptions();
    }));
    if ($('opt-sig-spec')) $('opt-sig-spec').addEventListener('input', (e) => {
      sigPageSpec = e.target.value;
      const parsed = TP().parseTargetPages(sigPageSpec, pageCount);
      sigSelectedPages = new Set(parsed);
      body.querySelectorAll('[data-sig-chip]').forEach((ch) => {
        ch.classList.toggle('active', sigSelectedPages.has(Number(ch.dataset.sigChip)));
      });
    });
    body.querySelectorAll('[data-sig-chip]').forEach((b) => b.addEventListener('click', () => {
      const idx = Number(b.dataset.sigChip);
      const cur = new Set(TP().resolveSignaturePages('specific', sigPageSpec, sigSelectedPages, pageCount));
      if (cur.has(idx) && cur.size > 1) cur.delete(idx);
      else cur.add(idx);
      sigSelectedPages = cur;
      sigPageSpec = Array.from(cur).sort((a, b2) => a - b2).map((p) => p + 1).join(', ');
      renderOptions();
    }));
    updateSigLiveOverlay();
    if ($('opt-sig-w')) $('opt-sig-w').addEventListener('input', (e) => {
      sigW = Number(e.target.value);
      if ($('opt-sig-w-val')) $('opt-sig-w-val').textContent = `${sigW}%`;
      updateSigLiveOverlay();
    });
    if ($('opt-sig-x')) $('opt-sig-x').addEventListener('input', (e) => {
      sigX = Number(e.target.value);
      if ($('opt-sig-x-val')) $('opt-sig-x-val').textContent = `${sigX}%`;
      updateSigLiveOverlay();
    });
    if ($('opt-sig-y')) $('opt-sig-y').addEventListener('input', (e) => {
      sigY = Number(e.target.value);
      if ($('opt-sig-y-val')) $('opt-sig-y-val').textContent = `${sigY}%`;
      updateSigLiveOverlay();
    });

    if ($('opt-org-grid')) {
      const g = $('opt-org-grid');
      g.innerHTML = pageOrder.map((p, idx) => `<div class="page-pill">P${p + 1}<button class="icon-btn sm" data-ol="${idx}" type="button" ${idx === 0 ? 'disabled' : ''}>←</button><button class="icon-btn sm" data-or="${idx}" type="button" ${idx === pageOrder.length - 1 ? 'disabled' : ''}>→</button><button class="icon-btn sm" data-ox="${idx}" type="button" style="color:var(--danger)">×</button></div>`).join('');
      g.querySelectorAll('[data-ol]').forEach((b) => b.addEventListener('click', () => { const i = Number(b.dataset.ol); [pageOrder[i - 1], pageOrder[i]] = [pageOrder[i], pageOrder[i - 1]]; renderOptions(); }));
      g.querySelectorAll('[data-or]').forEach((b) => b.addEventListener('click', () => { const i = Number(b.dataset.or); [pageOrder[i], pageOrder[i + 1]] = [pageOrder[i + 1], pageOrder[i]]; renderOptions(); }));
      g.querySelectorAll('[data-ox]').forEach((b) => b.addEventListener('click', () => { if (pageOrder.length > 1) { pageOrder.splice(Number(b.dataset.ox), 1); renderOptions(); } }));
    }
    if ($('opt-del-grid')) {
      const g = $('opt-del-grid');
      g.innerHTML = Array.from({ length: pageCount }, (_, i) => `<button class="page-pill ${deletedPages.has(i) ? 'deleted' : ''}" data-dp="${i}" type="button">Page ${i + 1}</button>`).join('');
      g.querySelectorAll('[data-dp]').forEach((b) => b.addEventListener('click', () => {
        const p = Number(b.dataset.dp);
        if (deletedPages.has(p)) deletedPages.delete(p); else deletedPages.add(p);
        renderOptions();
      }));
    }
  }

  // Signature Pad Logic with empty-canvas guard
  let sigTab = 'draw';
  let sigInk = '#111827';
  let sigDrawing = false;
  let sigHasInk = false;
  const sigCanvas = $('sig-canvas');
  const sigCtx = sigCanvas ? sigCanvas.getContext('2d') : null;

  function openSignatureModal() {
    $('modal-signature').classList.remove('hidden');
  }
  function closeSignatureModal() {
    $('modal-signature').classList.add('hidden');
  }
  if (sigCanvas && sigCtx) {
    const pos = (e) => {
      const r = sigCanvas.getBoundingClientRect();
      return { x: (e.clientX - r.left) * (sigCanvas.width / r.width), y: (e.clientY - r.top) * (sigCanvas.height / r.height) };
    };
    sigCanvas.addEventListener('pointerdown', (e) => {
      sigDrawing = true;
      sigHasInk = true;
      const p = pos(e);
      sigCtx.beginPath();
      sigCtx.moveTo(p.x, p.y);
      sigCtx.strokeStyle = sigInk;
      sigCtx.lineWidth = 4;
      sigCtx.lineCap = 'round';
      sigCtx.lineJoin = 'round';
    });
    sigCanvas.addEventListener('pointermove', (e) => {
      if (!sigDrawing) return;
      sigHasInk = true;
      const p = pos(e);
      sigCtx.lineTo(p.x, p.y);
      sigCtx.stroke();
    });
    window.addEventListener('pointerup', () => { sigDrawing = false; });
    $('sig-clear').addEventListener('click', () => {
      sigCtx.clearRect(0, 0, sigCanvas.width, sigCanvas.height);
      sigHasInk = false;
    });
  }
  document.querySelectorAll('[data-sig-tab]').forEach((b) => b.addEventListener('click', () => {
    sigTab = b.dataset.sigTab;
    document.querySelectorAll('[data-sig-tab]').forEach((x) => x.classList.toggle('active', x === b));
    $('sig-draw-pane').classList.toggle('hidden', sigTab !== 'draw');
    $('sig-type-pane').classList.toggle('hidden', sigTab !== 'type');
  }));
  document.querySelectorAll('[data-ink]').forEach((b) => b.addEventListener('click', () => {
    sigInk = b.dataset.ink;
    document.querySelectorAll('[data-ink]').forEach((x) => x.classList.toggle('active', x === b));
    $('sig-type-preview').style.color = sigInk;
  }));
  $('sig-type-input').addEventListener('input', (e) => { $('sig-type-preview').textContent = e.target.value || 'Your Signature'; });
  $('sig-close').addEventListener('click', closeSignatureModal);
  $('sig-cancel').addEventListener('click', closeSignatureModal);
  $('sig-save').addEventListener('click', () => {
    if (sigTab === 'draw') {
      if (!sigHasInk) {
        bridge().toast('Please draw your signature first.');
        return;
      }
      signatureDataUrl = sigCanvas.toDataURL('image/png');
    } else {
      const txt = ($('sig-type-input').value || '').trim();
      if (!txt) { bridge().toast('Please type your name first.'); return; }
      const c = document.createElement('canvas');
      c.width = 560; c.height = 170;
      const ctx = c.getContext('2d');
      ctx.fillStyle = sigInk;
      ctx.font = 'italic 64px "Dancing Script", Georgia, serif';
      ctx.textAlign = 'center';
      ctx.textBaseline = 'middle';
      ctx.fillText(txt, 280, 90);
      signatureDataUrl = c.toDataURL('image/png');
    }
    closeSignatureModal();
    renderOptions();
  });

  // Render PDF pages to JPEG via pdf.js for raster tools
  async function renderPdfPages(fileBytes, { maxW = 1280, quality = 0.85, grayscale = false, cropPct = 0, cropRects = null, flipH = false, flipV = false, splitHalf = false, redactBox = null } = {}) {
    const pdfjs = await ensurePdfJs();
    const doc = await pdfjs.getDocument({ data: fileBytes.slice(0) }).promise;
    const out = [];
    for (let p = 1; p <= doc.numPages; p++) {
      const page = await doc.getPage(p);
      const vp0 = page.getViewport({ scale: 1 });
      const scale = Math.min(2.2, maxW / vp0.width);
      const vp = page.getViewport({ scale });
      const cv = document.createElement('canvas');
      cv.width = Math.max(1, Math.round(vp.width));
      cv.height = Math.max(1, Math.round(vp.height));
      const ctx = cv.getContext('2d');
      ctx.fillStyle = '#FFFFFF';
      ctx.fillRect(0, 0, cv.width, cv.height);
      await page.render({ canvasContext: ctx, viewport: vp }).promise;

      // Burn permanent black redaction directly onto rasterized page pixels
      if (redactBox && redactBox.pageIndex === p - 1) {
        const rx = Math.round(redactBox.xFrac * cv.width);
        const ry = Math.round(redactBox.yFrac * cv.height);
        const rw = Math.round(redactBox.wFrac * cv.width);
        const rh = Math.round(redactBox.hFrac * cv.height);
        ctx.fillStyle = '#000000';
        ctx.fillRect(rx, ry, rw, rh);
      }

      const emitCanvas = (src, pageIdx) => {
        const w = src.width, h = src.height;
        const rect = cropRects && cropRects[pageIdx] ? TP().clampCropRect(cropRects[pageIdx]) : null;
        let dx = 0, dy = 0, cw = w, ch = h;
        if (rect && TP().isCustomCrop(rect)) {
          dx = Math.round(w * rect.left);
          dy = Math.round(h * rect.top);
          cw = Math.max(40, Math.round(w * (rect.right - rect.left)));
          ch = Math.max(40, Math.round(h * (rect.bottom - rect.top)));
          if (dx + cw > w) cw = Math.max(40, w - dx);
          if (dy + ch > h) ch = Math.max(40, h - dy);
        } else if (cropPct > 0) {
          dx = Math.round(w * (cropPct / 100));
          dy = Math.round(h * (cropPct / 100));
          cw = Math.max(40, w - dx * 2);
          ch = Math.max(40, h - dy * 2);
        }
        const dest = document.createElement('canvas');
        dest.width = cw; dest.height = ch;
        const dc = dest.getContext('2d');
        dc.fillStyle = '#FFFFFF'; dc.fillRect(0, 0, cw, ch);
        if (grayscale) dc.filter = 'grayscale(100%)';
        dc.save();
        dc.translate(flipH ? cw : 0, flipV ? ch : 0);
        dc.scale(flipH ? -1 : 1, flipV ? -1 : 1);
        dc.drawImage(src, dx, dy, cw, ch, 0, 0, cw, ch);
        dc.restore();
        out.push({ dataUrl: dest.toDataURL('image/jpeg', quality), width: cw, height: ch });
      };

      if (splitHalf) {
        const hw = Math.floor(cv.width / 2);
        const left = document.createElement('canvas'); left.width = hw; left.height = cv.height;
        left.getContext('2d').drawImage(cv, 0, 0, hw, cv.height, 0, 0, hw, cv.height);
        const right = document.createElement('canvas'); right.width = cv.width - hw; right.height = cv.height;
        right.getContext('2d').drawImage(cv, hw, 0, cv.width - hw, cv.height, 0, 0, cv.width - hw, cv.height);
        emitCanvas(left, p - 1);
        emitCanvas(right, p - 1);
      } else {
        emitCanvas(cv, p - 1);
      }
    }
    return out;
  }

  async function buildPdfFromJpegs(images, fixedSize = null) {
    const { PDFDocument } = await ensurePdfLib();
    const outDoc = await PDFDocument.create();
    for (const img of images) {
      const emb = await outDoc.embedJpg(dataUrlToBytes(img.dataUrl));
      if (fixedSize) {
        const [tw, th] = fixedSize;
        const page = outDoc.addPage([tw, th]);
        const s = Math.min(tw / img.width, th / img.height);
        const dw = img.width * s, dh = img.height * s;
        page.drawImage(emb, { x: (tw - dw) / 2, y: (th - dh) / 2, width: dw, height: dh });
      } else {
        const tw = 595.28;
        const th = tw * (img.height / img.width);
        const page = outDoc.addPage([tw, th]);
        page.drawImage(emb, { x: 0, y: 0, width: tw, height: th });
      }
    }
    return new Uint8Array(await outDoc.save());
  }

  function showResultComparison(inBytes, outBytes, outPages, outName) {
    const comp = compareSizes(inBytes, outBytes);
    $('result-title').textContent = `Downloaded ${outName}`;
    $('result-meta').textContent = `${inBytes ? `${comp.beforeLabel} → ` : ''}${comp.afterLabel} • ${outPages} page(s)`;
    const badge = $('result-savings-badge');
    if (badge) {
      badge.textContent = comp.badgeLabel;
      badge.className = 'savings-badge tabular';
      if (comp.isSmaller) badge.classList.add('smaller');
      else if (inBytes > 0 && !comp.isSame) badge.classList.add('larger');
    }
    if ($('comp-before-label')) $('comp-before-label').textContent = `Before: ${comp.beforeLabel}`;
    if ($('comp-after-label')) $('comp-after-label').textContent = `After: ${comp.afterLabel}`;
    const bar = $('comp-bar-fill');
    if (bar) {
      bar.style.width = `${Math.round(comp.barRatio * 100)}%`;
      bar.className = 'comp-bar-fill';
      if (inBytes > 0 && !comp.isSmaller && !comp.isSame) bar.classList.add('larger');
    }
    if ($('result-rename-input')) {
      $('result-rename-input').value = sanitizeFileName(outName, `SmartBiz_${activeTool.id}`);
    }
  }

  // Main Process Handler
  async function processActiveTool() {
    $('runner-error').classList.add('hidden');
    $('runner-result-card').classList.add('hidden');
    $('result-text-preview').classList.add('hidden');
    if ($('result-copy-text')) $('result-copy-text').classList.add('hidden');
    const btn = $('runner-process-btn');
    btn.disabled = true;
    btn.textContent = 'Processing offline…';

    try {
      const id = activeTool.id;
      const base = sanitizeFileName($('runner-output-name').value, `SmartBiz_${id}`);
      const inputBytes = totalInputBytes();
      let blob = null;
      let outExt = 'pdf';
      let outName = `${base}.pdf`;
      let outPages = pageCount;
      let previewText = null;
      let downloadedDirectly = false;

      if (id === 'merge' || id === 'alternate_mix') {
        const { PDFDocument } = await ensurePdfLib();
        const outDoc = await PDFDocument.create();
        const srcDocs = [];
        for (const f of uploadedFiles) {
          srcDocs.push(await PDFDocument.load(await f.arrayBuffer(), { ignoreEncryption: true }));
        }
        if (id === 'alternate_mix' && srcDocs.length >= 2) {
          const maxP = Math.max(...srcDocs.map((d) => d.getPageCount()));
          for (let p = 0; p < maxP; p++) {
            for (const d of srcDocs) {
              if (p < d.getPageCount()) {
                const [cp] = await outDoc.copyPages(d, [p]);
                outDoc.addPage(cp);
              }
            }
          }
        } else {
          for (const d of srcDocs) {
            const cps = await outDoc.copyPages(d, d.getPageIndices());
            cps.forEach((p) => outDoc.addPage(p));
          }
        }
        const saved = await outDoc.save();
        outPages = outDoc.getPageCount();
        blob = new Blob([saved], { type: 'application/pdf' });
      } else if (id === 'organize' || id === 'delete_pages' || id === 'extract_pages') {
        const { PDFDocument } = await ensurePdfLib();
        const src = await PDFDocument.load(await uploadedFiles[0].arrayBuffer(), { ignoreEncryption: true });
        let indices = [];
        if (id === 'organize') indices = pageOrder.slice();
        else if (id === 'delete_pages') indices = src.getPageIndices().filter((i) => !deletedPages.has(i));
        else indices = parseRanges($('opt-ranges').value, src.getPageCount());
        if (!indices.length) throw new Error('Keep at least one page in the PDF.');
        const outDoc = await PDFDocument.create();
        const cps = await outDoc.copyPages(src, indices);
        cps.forEach((p) => outDoc.addPage(p));
        outPages = outDoc.getPageCount();
        blob = new Blob([await outDoc.save()], { type: 'application/pdf' });
      } else if (id === 'split_by_pages') {
        const { PDFDocument } = await ensurePdfLib();
        const src = await PDFDocument.load(await uploadedFiles[0].arrayBuffer(), { ignoreEncryption: true });
        const chunk = Math.max(1, parseInt($('opt-chunk').value, 10) || 2);
        const parts = [];
        let part = 1;
        for (let i = 0; i < src.getPageCount(); i += chunk) {
          const outDoc = await PDFDocument.create();
          const idxs = [];
          for (let j = i; j < Math.min(i + chunk, src.getPageCount()); j++) idxs.push(j);
          (await outDoc.copyPages(src, idxs)).forEach((p) => outDoc.addPage(p));
          parts.push({ name: `${base}_part_${part++}.pdf`, bytes: await outDoc.save() });
        }
        try {
          const JSZip = await ensureJSZip();
          const zip = new JSZip();
          parts.forEach((pt) => zip.file(pt.name, pt.bytes));
          outExt = 'zip';
          outName = `${base}_split.zip`;
          blob = await zip.generateAsync({ type: 'blob' });
        } catch {
          // Offline sequential download fallback when CDN JSZip is unavailable
          parts.forEach((pt) => downloadBlob(pt.name, new Blob([pt.bytes], { type: 'application/pdf' })));
          downloadedDirectly = true;
          outExt = 'pdf';
          outName = parts[0].name;
          blob = new Blob([parts[0].bytes], { type: 'application/pdf' });
          bridge().toast(`JSZip unavailable offline — downloaded ${parts.length} PDF files directly.`);
        }
      } else if (id === 'rotate') {
        const { PDFDocument, degrees } = await ensurePdfLib();
        const doc = await PDFDocument.load(await uploadedFiles[0].arrayBuffer(), { ignoreEncryption: true });
        doc.getPages().forEach((p, idx) => {
          const delta = TP().normalizeAngle(perPageRotations[idx] || 0);
          if (delta !== 0) p.setRotation(degrees(normalizeRotation(p.getRotation().angle, delta)));
        });
        blob = new Blob([await doc.save()], { type: 'application/pdf' });
      } else if (id === 'watermark') {
        const { PDFDocument, StandardFonts, rgb, degrees } = await ensurePdfLib();
        const doc = await PDFDocument.load(await uploadedFiles[0].arrayBuffer(), { ignoreEncryption: true });
        const font = await doc.embedFont(StandardFonts.HelveticaBold);
        const txt = safeWinAnsi(wmText) || 'CONFIDENTIAL';
        const op = Number(wmOpacity) || 0.3;
        doc.getPages().forEach((p) => {
          const { width, height } = p.getSize();
          const wm = TP().computeCenteredWatermark({
            pageWidth: width,
            pageHeight: height,
            text: txt,
            angleDeg: 35,
            measureTextWidth: (t, s) => font.widthOfTextAtSize(t, s),
            measureTextHeight: (s) => font.heightAtSize(s, { descender: false })
          });
          p.drawText(txt, {
            x: wm.x,
            y: wm.y,
            size: wm.size,
            font,
            color: rgb(0.38, 0.45, 0.54),
            opacity: op,
            rotate: degrees(wm.angleDeg)
          });
        });
        blob = new Blob([await doc.save()], { type: 'application/pdf' });
      } else if (id === 'remove_watermark') {
        const PDFLib = await ensurePdfLib();
        const pdfjsLib = await ensurePdfJs();
        const origBytes = new Uint8Array(await uploadedFiles[0].arrayBuffer());
        const mode = $('opt-rwm-mode')?.value || 'auto';
        const sensitivity = Number($('opt-rwm-sens')?.value ?? 55);
        const targetText = $('opt-rwm-text')?.value || '';
        const res = await window.SmartBizWatermarkRemover.removeWatermarksFromPdfBytes(
          origBytes,
          { mode, sensitivity, targetText },
          { PDFLib, pdfjsLib }
        );
        blob = new Blob([res.bytes], { type: 'application/pdf' });
        const st = $('opt-rwm-status');
        if (st) {
          st.textContent = res.stats.totalRemoved > 0
            ? `Done — cleaned ${res.stats.totalRemoved} watermark item${res.stats.totalRemoved === 1 ? '' : 's'} with 0 errors.`
            : 'No watermarks detected — original file preserved cleanly.';
          st.classList.remove('hidden');
        }
      } else if (id === 'header_footer' || id === 'page_numbers' || id === 'bates_numbering') {
        const { PDFDocument, StandardFonts, rgb } = await ensurePdfLib();
        const doc = await PDFDocument.load(await uploadedFiles[0].arrayBuffer(), { ignoreEncryption: true });
        const font = await doc.embedFont(StandardFonts.Helvetica);
        const pages = doc.getPages();
        pages.forEach((p, idx) => {
          const { width, height } = p.getSize();
          if (id === 'header_footer') {
            const h = safeWinAnsi($('opt-hdr').value), f = safeWinAnsi($('opt-ftr').value);
            if (h) p.drawText(h, { x: 28, y: height - 24, size: 10, font, color: rgb(0.22, 0.25, 0.32) });
            if (f) p.drawText(f, { x: 28, y: 18, size: 10, font, color: rgb(0.22, 0.25, 0.32) });
          } else if (id === 'page_numbers') {
            const label = `Page ${idx + 1} of ${pages.length}`;
            const tw = font.widthOfTextAtSize(label, 10);
            const al = $('opt-pn-align').value;
            const x = al === 'left' ? 28 : al === 'right' ? width - tw - 28 : (width - tw) / 2;
            const y = $('opt-pn-pos').value === 'top' ? height - 24 : 18;
            p.drawText(label, { x, y, size: 10, font, color: rgb(0.22, 0.25, 0.32) });
          } else {
            const pre = safeWinAnsi($('opt-bates-p').value) || 'DOC-';
            const start = Math.max(1, parseInt($('opt-bates-s').value, 10) || 1);
            const stamp = `${pre}${String(start + idx).padStart(4, '0')}`;
            const tw = font.widthOfTextAtSize(stamp, 10);
            p.drawText(stamp, { x: width - tw - 28, y: 18, size: 10, font, color: rgb(0.02, 0.47, 0.34) });
          }
        });
        blob = new Blob([await doc.save()], { type: 'application/pdf' });
      } else if (id === 'redact') {
        // True permanent redaction: rasterize target page via pdf.js with black box baked into pixels
        const raw = new Uint8Array(await uploadedFiles[0].arrayBuffer());
        const targetIdx = Math.max(0, Math.min(pageCount - 1, (parseInt($('opt-red-p').value, 10) || 1) - 1));
        const redactBox = {
          pageIndex: targetIdx,
          xFrac: Number($('opt-red-x').value) / 100,
          yFrac: Number($('opt-red-y').value) / 100,
          wFrac: Number($('opt-red-w').value) / 100,
          hFrac: Number($('opt-red-h').value) / 100
        };
        const imgs = await renderPdfPages(raw, { maxW: 1400, quality: 0.9, redactBox });
        outPages = imgs.length;
        blob = new Blob([await buildPdfFromJpegs(imgs)], { type: 'application/pdf' });
      } else if (id === 'fill_sign') {
        if (!signatureDataUrl) throw new Error('Create a signature first using the Draw or Type button.');
        const { PDFDocument } = await ensurePdfLib();
        const doc = await PDFDocument.load(await uploadedFiles[0].arrayBuffer(), { ignoreEncryption: true });
        const png = await doc.embedPng(dataUrlToBytes(signatureDataUrl));
        const targetPages = TP().resolveSignaturePages(sigScope, sigPageSpec, sigSelectedPages, doc.getPageCount());
        targetPages.forEach((pi) => {
          const p = doc.getPages()[pi];
          if (!p) return;
          const { width, height } = p.getSize();
          const w = (Number(sigW) / 100) * width;
          const h = w * (png.height / png.width);
          const x = (Number(sigX) / 100) * width;
          const top = (Number(sigY) / 100) * height;
          p.drawImage(png, { x: Math.max(0, Math.min(x, width - w)), y: Math.max(0, height - top - h), width: w, height: h });
        });
        blob = new Blob([await doc.save()], { type: 'application/pdf' });
      } else if (id === 'rename_metadata') {
        const { PDFDocument } = await ensurePdfLib();
        const doc = await PDFDocument.load(await uploadedFiles[0].arrayBuffer(), { ignoreEncryption: true });
        const t = safeWinAnsi($('opt-meta-t').value), a = safeWinAnsi($('opt-meta-a').value);
        if (t) doc.setTitle(t);
        if (a) doc.setAuthor(a);
        blob = new Blob([await doc.save()], { type: 'application/pdf' });
      } else if (id === 'resize') {
        const { PDFDocument } = await ensurePdfLib();
        const src = await PDFDocument.load(await uploadedFiles[0].arrayBuffer(), { ignoreEncryption: true });
        const outDoc = await PDFDocument.create();
        const [tw, th] = pageSizePts($('opt-psize').value);
        for (const p of src.getPages()) {
          const emb = await outDoc.embedPage(p);
          const s = Math.min(tw / p.getWidth(), th / p.getHeight());
          const dw = p.getWidth() * s, dh = p.getHeight() * s;
          outDoc.addPage([tw, th]).drawPage(emb, { x: (tw - dw) / 2, y: (th - dh) / 2, width: dw, height: dh });
        }
        blob = new Blob([await outDoc.save()], { type: 'application/pdf' });
      } else if (id === 'n_up') {
        const { PDFDocument } = await ensurePdfLib();
        const src = await PDFDocument.load(await uploadedFiles[0].arrayBuffer(), { ignoreEncryption: true });
        const per = parseInt($('opt-nup').value, 10) || 2;
        const cols = 2, rows = per >= 4 ? 2 : 1;
        const sw = per >= 4 ? 595.28 : 841.89, sh = per >= 4 ? 841.89 : 595.28;
        const pad = 16, cw = (sw - pad * (cols + 1)) / cols, ch = (sh - pad * (rows + 1)) / rows;
        const outDoc = await PDFDocument.create();
        const pages = src.getPages();
        for (let i = 0; i < pages.length; i += cols * rows) {
          const sheet = outDoc.addPage([sw, sh]);
          for (let s = 0; s < cols * rows && i + s < pages.length; s++) {
            const p = pages[i + s];
            const emb = await outDoc.embedPage(p);
            const sc = Math.min(cw / p.getWidth(), ch / p.getHeight());
            const dw = p.getWidth() * sc, dh = p.getHeight() * sc;
            const col = s % cols, row = Math.floor(s / cols);
            sheet.drawPage(emb, { x: pad + col * (cw + pad) + (cw - dw) / 2, y: sh - pad - (row + 1) * ch - row * pad + (ch - dh) / 2, width: dw, height: dh });
          }
        }
        outPages = outDoc.getPageCount();
        blob = new Blob([await outDoc.save()], { type: 'application/pdf' });
      } else if (['compress', 'grayscale', 'flatten', 'remove_annotations', 'flip', 'crop_margins', 'split_in_half'].includes(id)) {
        if (id === 'compress' && compressPreviewCache[selectedCompressPreset]) {
          const cached = compressPreviewCache[selectedCompressPreset];
          outPages = cached.pages;
          blob = cached.blob;
        } else {
          const raw = new Uint8Array(await uploadedFiles[0].arrayBuffer());
          const comp = id === 'compress' ? selectedCompressPreset : 'light';
          const p = compressPresetParams(comp);
          const opts = {
            maxW: p.maxW,
            quality: p.quality,
            grayscale: id === 'grayscale',
            cropPct: 0,
            cropRects: id === 'crop_margins' ? cropRectsByPage : null,
            flipH: id === 'flip' ? $('opt-fliph').checked : false,
            flipV: id === 'flip' ? $('opt-flipv').checked : false,
            splitHalf: id === 'split_in_half'
          };
          const imgs = await renderPdfPages(raw, opts);
          outPages = imgs.length;
          blob = new Blob([await buildPdfFromJpegs(imgs)], { type: 'application/pdf' });
        }
      } else if (id === 'pdf_to_jpg') {
        const raw = new Uint8Array(await uploadedFiles[0].arrayBuffer());
        const q = (Number($('opt-jpg-q').value) || 86) / 100;
        const imgs = await renderPdfPages(raw, { maxW: 1400, quality: q });
        outPages = imgs.length;
        if (imgs.length === 1) {
          outExt = 'jpg';
          outName = `${base}_page1.jpg`;
          blob = new Blob([dataUrlToBytes(imgs[0].dataUrl)], { type: 'image/jpeg' });
        } else {
          try {
            const JSZip = await ensureJSZip();
            const zip = new JSZip();
            for (let i = 0; i < imgs.length; i++) {
              zip.file(`${base}_page_${i + 1}.jpg`, imgs[i].dataUrl.split(',')[1], { base64: true });
            }
            outExt = 'zip';
            outName = `${base}_images.zip`;
            blob = await zip.generateAsync({ type: 'blob' });
          } catch {
            imgs.forEach((im, idx) => downloadBlob(`${base}_page_${idx + 1}.jpg`, new Blob([dataUrlToBytes(im.dataUrl)], { type: 'image/jpeg' })));
            downloadedDirectly = true;
            outExt = 'jpg';
            outName = `${base}_page_1.jpg`;
            blob = new Blob([dataUrlToBytes(imgs[0].dataUrl)], { type: 'image/jpeg' });
            bridge().toast(`JSZip unavailable offline — downloaded ${imgs.length} JPG images directly.`);
          }
        }
      } else if (id === 'pdf_to_text') {
        const pdfjs = await ensurePdfJs();
        const doc = await pdfjs.getDocument({ data: new Uint8Array(await uploadedFiles[0].arrayBuffer()) }).promise;
        const chunks = [];
        for (let p = 1; p <= doc.numPages; p++) {
          const page = await doc.getPage(p);
          const tc = await page.getTextContent();
          chunks.push(`--- Page ${p} ---\n${tc.items.map((it) => it.str).join(' ')}`);
        }
        previewText = chunks.join('\n\n') || 'No selectable text found (may be scanned images).';
        lastPreviewText = previewText;
        outPages = doc.numPages;
        outExt = 'txt';
        outName = `${base}.txt`;
        blob = new Blob([previewText], { type: 'text/plain;charset=utf-8' });
      } else if (id === 'jpg_to_pdf') {
        const { PDFDocument } = await ensurePdfLib();
        const outDoc = await PDFDocument.create();
        const [tw, th] = pageSizePts($('opt-psize').value);
        for (const f of uploadedFiles) {
          let img;
          if (f.type.includes('png')) {
            img = await outDoc.embedPng(await f.arrayBuffer());
          } else if (f.type.includes('jpeg') || f.type.includes('jpg')) {
            img = await outDoc.embedJpg(await f.arrayBuffer());
          } else {
            img = await outDoc.embedJpg(await fileToJpegBytes(f));
          }
          const s = Math.min(tw / img.width, th / img.height);
          const dw = img.width * s, dh = img.height * s;
          outDoc.addPage([tw, th]).drawImage(img, { x: (tw - dw) / 2, y: (th - dh) / 2, width: dw, height: dh });
        }
        outPages = outDoc.getPageCount();
        blob = new Blob([await outDoc.save()], { type: 'application/pdf' });
      } else if (id === 'html_to_pdf') {
        const { PDFDocument, StandardFonts, rgb } = await ensurePdfLib();
        const tmp = document.createElement('div');
        tmp.innerHTML = $('runner-html-input').value.replace(/<br\s*\/?>/gi, '\n').replace(/<\/(p|div|h[1-6]|li)>/gi, '\n\n');
        const text = (tmp.textContent || 'Empty document').trim();
        const outDoc = await PDFDocument.create();
        const font = await outDoc.embedFont(StandardFonts.Helvetica);
        const [tw, th] = pageSizePts($('opt-psize').value);
        const pad = 44, maxW = tw - pad * 2, lineH = 16;
        const lines = [];
        text.split(/\n/).forEach((para) => {
          const cleanPara = safeWinAnsi(para);
          let cur = '';
          cleanPara.split(/\s+/).filter(Boolean).forEach((word) => {
            const test = cur ? `${cur} ${word}` : word;
            if (font.widthOfTextAtSize(test, 11.5) > maxW && cur) { lines.push(cur); cur = word; }
            else cur = test;
          });
          lines.push(cur);
        });
        let page = outDoc.addPage([tw, th]), y = th - pad;
        lines.forEach((ln) => {
          if (y < pad) { page = outDoc.addPage([tw, th]); y = th - pad; }
          if (ln) page.drawText(ln, { x: pad, y, size: 11.5, font, color: rgb(0.07, 0.09, 0.15) });
          y -= lineH;
        });
        outPages = outDoc.getPageCount();
        blob = new Blob([await outDoc.save()], { type: 'application/pdf' });
      }

      if (!blob) throw new Error('Could not generate output file.');
      lastResultBlob = blob;
      lastResultExt = outExt;
      lastResultName = outName;
      if (!downloadedDirectly) downloadBlob(outName, blob);

      showResultComparison(inputBytes, blob.size, outPages, outName);

      if (previewText) {
        $('result-text-preview').textContent = previewText.slice(0, 2000);
        $('result-text-preview').classList.remove('hidden');
        if ($('result-copy-text')) $('result-copy-text').classList.remove('hidden');
      }
      $('runner-result-card').classList.remove('hidden');
      setRunnerStep('download');
      bridge().toast(`Saved ${outName}`);
    } catch (err) {
      $('runner-error').textContent = err?.message || 'Processing failed. Check your input file.';
      $('runner-error').classList.remove('hidden');
    } finally {
      btn.disabled = false;
      btn.textContent = '⬇ Process & Download';
    }
  }

  async function ingestRunnerFiles(filesList) {
    const files = Array.from(filesList || []);
    if (!files.length) return;
    $('runner-error').classList.add('hidden');
    try {
      if (activeTool.mode === 'single_pdf') {
        const f = files[0];
        const { PDFDocument } = await ensurePdfLib();
        const doc = await PDFDocument.load(await f.arrayBuffer(), { ignoreEncryption: true });
        f.pages = doc.getPageCount();
        uploadedFiles = [f];
        pageCount = f.pages;
        pageOrder = Array.from({ length: pageCount }, (_, i) => i);
        deletedPages = new Set();
        $('runner-output-name').value = `${sanitizeFileName(f.name, 'SmartBiz')}_${activeTool.id}`;
      } else if (activeTool.mode === 'multi_pdf') {
        const { PDFDocument } = await ensurePdfLib();
        for (const f of files) {
          const doc = await PDFDocument.load(await f.arrayBuffer(), { ignoreEncryption: true });
          f.pages = doc.getPageCount();
          uploadedFiles.push(f);
        }
      } else {
        uploadedFiles.push(...files);
      }
      renderFileList();
      syncRunnerVisibility();
      if (activeTool.id === 'compress') measureAllCompressionPresets();
      if (uploadedFiles.length && ['rotate', 'crop_margins', 'fill_sign', 'watermark'].includes(activeTool.id)) {
        const thumbMaxW = activeTool.id === 'rotate' ? 280 : 680;
        const thumbLimit = activeTool.id === 'watermark' ? 1 : 30;
        renderToolThumbnails(uploadedFiles[0], thumbLimit, thumbMaxW);
      }
    } catch (err) {
      $('runner-error').textContent = `Could not read file: ${err?.message || 'Invalid PDF'}`;
      $('runner-error').classList.remove('hidden');
    }
  }

  // Wire UI Events
  $('btn-all-tools').addEventListener('click', openMegaMenu);
  $('runner-all-tools').addEventListener('click', openMegaMenu);
  $('guide-all-tools').addEventListener('click', openMegaMenu);
  $('mega-close').addEventListener('click', closeMegaMenu);
  $('all-tools-overlay').addEventListener('click', (e) => { if (e.target === $('all-tools-overlay')) closeMegaMenu(); });
  $('mega-search').addEventListener('input', (e) => renderMegaMenu(e.target.value));
  $('mega-open-guide').addEventListener('click', () => { closeMegaMenu(); openGuide(); });

  $('btn-open-guide').addEventListener('click', openGuide);
  $('runner-open-guide').addEventListener('click', openGuide);
  $('guide-back').addEventListener('click', () => bridge().openDashboard());
  $('guide-search').addEventListener('input', (e) => renderGuide(e.target.value));

  document.querySelectorAll('[data-open-tool]').forEach((b) => b.addEventListener('click', () => openTool(b.dataset.openTool)));

  $('runner-back').addEventListener('click', () => bridge().openDashboard());
  if ($('runner-fav-btn')) {
    $('runner-fav-btn').addEventListener('click', () => {
      toggleFavTool(activeTool.id);
      bridge().toast(favTools.has(activeTool.id) ? `Pinned ${activeTool.title} to favorites` : `Removed ${activeTool.title} from favorites`);
    });
  }
  $('runner-upload-btn').addEventListener('click', () => $('runner-file-input').click());
  $('runner-file-input').addEventListener('change', (e) => {
    const files = Array.from(e.target.files || []);
    e.target.value = '';
    ingestRunnerFiles(files);
  });

  // Drag & Drop onto Tool Runner upload zone
  const runnerDrop = $('runner-upload-box');
  if (runnerDrop) {
    ['dragenter', 'dragover'].forEach((evt) => {
      runnerDrop.addEventListener(evt, (e) => {
        if (activeTool.mode === 'html') return;
        e.preventDefault();
        runnerDrop.classList.add('drag-over');
      });
    });
    ['dragleave', 'drop'].forEach((evt) => {
      runnerDrop.addEventListener(evt, (e) => {
        e.preventDefault();
        runnerDrop.classList.remove('drag-over');
      });
    });
    runnerDrop.addEventListener('drop', (e) => {
      if (activeTool.mode === 'html') return;
      if (e.dataTransfer?.files?.length) ingestRunnerFiles(e.dataTransfer.files);
    });
  }

  $('runner-process-btn').addEventListener('click', processActiveTool);
  $('result-download-again').addEventListener('click', () => {
    if (lastResultBlob) downloadBlob(lastResultName, lastResultBlob);
  });
  if ($('result-rename-apply')) {
    $('result-rename-apply').addEventListener('click', () => {
      if (!lastResultBlob) return;
      const cleanBase = sanitizeFileName($('result-rename-input').value, `SmartBiz_${activeTool.id}`);
      lastResultName = `${cleanBase}.${lastResultExt}`;
      $('result-title').textContent = `Renamed & Downloaded ${lastResultName}`;
      downloadBlob(lastResultName, lastResultBlob);
      bridge().toast(`Renamed to ${lastResultName}`);
    });
  }
  if ($('result-copy-text')) {
    $('result-copy-text').addEventListener('click', async () => {
      if (!lastPreviewText) return;
      try {
        await navigator.clipboard.writeText(lastPreviewText);
        bridge().toast('Extracted text copied to clipboard');
      } catch {
        const ta = document.createElement('textarea');
        ta.value = lastPreviewText;
        document.body.appendChild(ta);
        ta.select();
        document.execCommand('copy');
        ta.remove();
        bridge().toast('Extracted text copied');
      }
    });
  }
  $('result-reset').addEventListener('click', () => openTool(activeTool.id));

  // Global keyboard shortcuts: Ctrl+K / Cmd+K for All Tools, Esc to close modals
  document.addEventListener('keydown', (e) => {
    if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
      e.preventDefault();
      if ($('all-tools-overlay').classList.contains('hidden')) openMegaMenu();
      else closeMegaMenu();
    } else if (e.key === 'Escape') {
      if (!$('all-tools-overlay').classList.contains('hidden')) closeMegaMenu();
      if (!$('modal-signature').classList.contains('hidden')) closeSignatureModal();
    }
  });
})();

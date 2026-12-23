(() => {
  'use strict';

  const STORAGE_KEY = 'smartbiz_editz_web_v1';
  const GUEST_ID = 'guest-local-user';

  const TEMPLATES = [
    {
      id: 'blank',
      title: 'Blank Pro Document',
      subtitle: 'Crisp white A4 sheet ready to type & style',
      fileName: 'Untitled Document.pdf',
      font: 'Inter, sans-serif',
      size: 15,
      pageSize: 'a4',
      header: '',
      footer: '',
      html: ''
    },
    {
      id: 'invoice',
      title: 'Business Invoice',
      subtitle: 'Styled billing layout with clean totals',
      fileName: 'Invoice_2026_001.pdf',
      font: 'Inter, sans-serif',
      size: 14,
      pageSize: 'a4',
      header: 'SmartBiz Studio LLC • Official Invoice',
      footer: 'Thank you for your business.',
      html: `<h1 style="color:#0B63CE;font-family:'Plus Jakarta Sans',sans-serif;margin:0 0 4px;">INVOICE</h1>
<p style="color:#0F172A;font-weight:700;margin:0 0 18px;">SmartBiz Studio LLC &bull; billing@smartbiz.studio</p>
<p><b>BILL TO:</b> Acme Global Partners<br><b>Invoice No:</b> INV-2026-001<br><b>Date:</b> December 22, 2026</p>
<p>1. Executive Document Design &amp; PDF Pack &mdash; <b>$850.00</b><br>2. Brand Typography Setup &mdash; <b>$400.00</b><br>3. Express Cloud Delivery &mdash; <b>$120.00</b></p>
<p style="font-size:18px;color:#0F766E;"><b>TOTAL DUE: $1,370.00</b></p>`
    },
    {
      id: 'memo',
      title: 'Executive Letterhead',
      subtitle: 'Editorial serif tone for client memos',
      fileName: 'Executive_Memo.pdf',
      font: 'Merriweather, Georgia, serif',
      size: 14,
      pageSize: 'a4',
      header: 'EXECUTIVE MEMORANDUM',
      footer: 'Confidential',
      html: `<h2 style="font-family:'Playfair Display',Georgia,serif;color:#0F172A;margin-top:0;">Quarterly Project Update</h2>
<p style="color:#475569;font-style:italic;">December 22, 2026</p>
<p>Dear Team,</p>
<p>Our SmartBiz editz document studio is now live across both mobile and desktop browsers with a crisp white interface, Guest Mode, full font &amp; color styling, and one-tap downloads.</p>
<ul><li>Change fonts, sizes, colors, highlights, and alignment smoothly</li><li>Save documents locally in Guest Mode or upgrade to an account</li><li>Download crisp PDF, HTML, or TXT files in one click</li></ul>
<p>Warm regards,<br><b>Operations Director</b></p>`
    },
    {
      id: 'brief',
      title: 'Creative Brief',
      subtitle: 'Modern accent styling & highlight header',
      fileName: 'Project_Brief.pdf',
      font: "'Plus Jakarta Sans', sans-serif",
      size: 15,
      pageSize: 'letter',
      header: '',
      footer: 'Version 1.0',
      html: `<h1 style="color:#0F766E;margin:0 0 8px;">Product Launch Brief</h1>
<p><span style="background-color:#CCFBF1;padding:2px 6px;border-radius:4px;">Client: Horizon Labs &nbsp;|&nbsp; Status: Ready for Review</span></p>
<p><b>Objective:</b> Deliver a fast, pure-white document &amp; PDF editor that works smoothly on PC, laptop, and mobile devices.</p>
<ol><li>Rich text formatting ribbon</li><li>Interactive PDF text, whiteout &amp; highlight overlays</li><li>Instant PDF, HTML &amp; TXT export</li></ol>`
    }
  ];

  const LOGO_SVG = (sz) => `
    <svg viewBox="0 0 120 120" width="${sz}" height="${sz}" aria-hidden="true">
      <defs>
        <linearGradient id="gBlue${sz}" x1="0" y1="0" x2="1" y2="1">
          <stop offset="0%" stop-color="#0B63CE"/>
          <stop offset="100%" stop-color="#084B9E"/>
        </linearGradient>
      </defs>
      <rect width="120" height="120" rx="30" fill="url(#gBlue${sz})"/>
      <path d="M31 21h36l17 17v58a4 4 0 0 1-4 4H31a4 4 0 0 1-4-4V25a4 4 0 0 1 4-4z" fill="#fff"/>
      <path d="M67 21v17h17z" fill="#D0DFF2"/>
      <line x1="38" y1="45" x2="66" y2="45" stroke="#94A8C3" stroke-width="4" stroke-linecap="round"/>
      <line x1="38" y1="56" x2="72" y2="56" stroke="#94A8C3" stroke-width="4" stroke-linecap="round"/>
      <line x1="38" y1="67" x2="68" y2="67" stroke="#94A8C3" stroke-width="4" stroke-linecap="round"/>
      <line x1="38" y1="78" x2="60" y2="78" stroke="#94A8C3" stroke-width="4" stroke-linecap="round"/>
      <g transform="translate(78, 70) rotate(42)">
        <rect x="-8" y="-26" width="16" height="18" rx="2.5" fill="#0F766E"/>
        <rect x="-8.5" y="-9" width="17" height="4.5" fill="#0B253A"/>
        <path d="M-7.5 -4.5h15l3 12-10.5 15-10.5-15z" fill="#14B8A6"/>
        <line x1="0" y1="6" x2="0" y2="22" stroke="#0B253A" stroke-width="2.2" stroke-linecap="round"/>
        <circle cx="0" cy="6" r="3.3" fill="#0B253A"/>
      </g>
    </svg>`;

  function escapeHtml(str) {
    return String(str || '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  function loadStore() {
    try {
      const parsed = JSON.parse(localStorage.getItem(STORAGE_KEY) || '{}');
      return {
        users: Array.isArray(parsed.users) ? parsed.users : [],
        docs: Array.isArray(parsed.docs) ? parsed.docs : []
      };
    } catch {
      return { users: [], docs: [] };
    }
  }

  function saveStore() {
    try { localStorage.setItem(STORAGE_KEY, JSON.stringify(store)); }
    catch { toast('Storage full — download your document to keep a backup.'); }
  }

  const store = loadStore();
  let currentUser = null;
  let isGuest = false;
  let dismissUpgrade = false;
  let activeFilter = 'all';
  let activeDoc = null;
  let editorMode = 'text';
  let zoomPct = 100;
  let activePdfTool = 'select';
  let pdfDocObj = null;
  let pdfPageNum = 1;
  let pdfJsPromise = null;
  let saveTimer = null;
  let toastTimer = null;

  const $ = (id) => document.getElementById(id);

  function toast(msg) {
    const el = $('toast');
    el.textContent = msg;
    el.classList.remove('hidden');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => el.classList.add('hidden'), 2800);
  }

  function showView(viewId) {
    ['view-auth', 'view-dashboard', 'view-editor', 'view-tool-runner', 'view-guide'].forEach((id) => {
      const node = $(id);
      if (node) node.classList.toggle('hidden', id !== viewId);
    });
  }

  function formatDate(ts) {
    return new Date(ts).toLocaleDateString(undefined, { month: 'short', day: 'numeric', year: 'numeric' });
  }

  function uid() {
    return 'd_' + Date.now().toString(36) + '_' + Math.random().toString(36).slice(2, 7);
  }

  function formatBytes(bytes) {
    const safe = Math.max(0, Number(bytes) || 0);
    if (safe < 1024) return `${safe} B`;
    const units = ['KB', 'MB', 'GB', 'TB'];
    const exp = Math.min(units.length, Math.floor(Math.log(safe) / Math.log(1024)));
    return `${(safe / Math.pow(1024, exp)).toFixed(1)} ${units[exp - 1]}`;
  }

  function estimateDocBytes(doc) {
    if (!doc) return 0;
    if (doc.fileSize) return Number(doc.fileSize);
    if (doc.pdfData) return Math.round((doc.pdfData.length * 3) / 4);
    return new TextEncoder().encode(doc.html || doc.plain || '').length;
  }

  const FAV_DOCS_KEY = 'smartbiz_fav_docs_v1';
  function loadFavDocs() {
    try { return new Set(JSON.parse(localStorage.getItem(FAV_DOCS_KEY) || '[]')); }
    catch { return new Set(); }
  }
  function saveFavDocs(set) {
    try { localStorage.setItem(FAV_DOCS_KEY, JSON.stringify([...set])); } catch {}
  }
  const favDocs = loadFavDocs();

  // Inject Logo Emblems & Font Size Presets
  document.querySelectorAll('.brand-logo-slot').forEach((slot) => {
    slot.innerHTML = LOGO_SVG(slot.dataset.logo || 44);
  });

  const sizeSelect = $('ctrl-size');
  [9, 10, 11, 12, 14, 15, 16, 18, 20, 24, 28, 32, 36, 44, 56].forEach((pt) => {
    const opt = document.createElement('option');
    opt.value = pt;
    opt.textContent = pt + ' pt';
    if (pt === 15) opt.selected = true;
    sizeSelect.appendChild(opt);
  });

  // Render Templates
  const templatesRow = $('templates-row');
  TEMPLATES.forEach((tpl) => {
    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className = 'template-card';
    btn.innerHTML = `<strong>${escapeHtml(tpl.title)}</strong><span>${escapeHtml(tpl.subtitle)}</span>`;
    btn.addEventListener('click', () => createFromTemplate(tpl));
    templatesRow.appendChild(btn);
  });

  // Splash Intro
  let splashDone = false;
  function dismissSplash() {
    if (splashDone) return;
    splashDone = true;
    $('view-splash').classList.add('fade-out');
    showView('view-auth');
    setTimeout(() => $('view-splash').classList.add('hidden'), 420);
  }
  $('view-splash').addEventListener('click', dismissSplash);
  $('view-splash').addEventListener('keydown', (e) => {
    if (e.key === 'Enter' || e.key === ' ') dismissSplash();
  });
  setTimeout(dismissSplash, 1750);

  // Auth & Guest Mode
  function enterGuest() {
    currentUser = { id: GUEST_ID, name: 'Guest', email: '' };
    isGuest = true;
    dismissUpgrade = false;
    openDashboard();
  }
  $('btn-guest').addEventListener('click', enterGuest);
  $('btn-signup-guest').addEventListener('click', enterGuest);

  $('btn-show-signup').addEventListener('click', () => {
    $('auth-login-pane').classList.add('hidden');
    $('auth-signup-pane').classList.remove('hidden');
    $('auth-error').classList.add('hidden');
  });
  $('btn-back-login').addEventListener('click', () => {
    $('auth-signup-pane').classList.add('hidden');
    $('auth-login-pane').classList.remove('hidden');
    $('signup-error').classList.add('hidden');
  });

  $('login-form').addEventListener('submit', (e) => {
    e.preventDefault();
    const email = $('login-email').value.trim().toLowerCase();
    const pass = $('login-password').value;
    const found = store.users.find((u) => u.email === email);
    if (!found || found.pass !== btoa(unescape(encodeURIComponent(pass)))) {
      $('auth-error').textContent = 'Invalid email or password. Try Continue as Guest or create an account.';
      $('auth-error').classList.remove('hidden');
      return;
    }
    $('auth-error').classList.add('hidden');
    currentUser = found;
    isGuest = false;
    openDashboard();
  });

  $('signup-form').addEventListener('submit', (e) => {
    e.preventDefault();
    const name = $('signup-name').value.trim();
    const email = $('signup-email').value.trim().toLowerCase();
    const pass = $('signup-password').value;
    if (store.users.some((u) => u.email === email)) {
      $('signup-error').textContent = 'An account with this email already exists.';
      $('signup-error').classList.remove('hidden');
      return;
    }
    const newUser = { id: uid(), name, email, pass: btoa(unescape(encodeURIComponent(pass))) };
    store.users.push(newUser);
    saveStore();
    $('auth-signup-pane').classList.add('hidden');
    $('auth-login-pane').classList.remove('hidden');
    $('auth-success').textContent = 'Account created! You can sign in now.';
    $('auth-success').classList.remove('hidden');
    $('login-email').value = email;
  });

  $('dash-logout-btn').addEventListener('click', () => {
    const wasGuest = isGuest;
    currentUser = null;
    isGuest = false;
    showView('view-auth');
    if (wasGuest) toast('Guest files stay saved in your browser for your next visit.');
  });

  // Dashboard
  function openDashboard() {
    $('guest-badge').classList.toggle('hidden', !isGuest);
    $('guest-upgrade-banner').classList.toggle('hidden', !(isGuest && !dismissUpgrade));
    $('dash-logout-btn').textContent = isGuest ? 'Exit Guest' : 'Sign Out';
    $('dashboard-subtitle').textContent = isGuest
      ? 'Local Guest Workspace • Saved in browser'
      : `Pro Text & PDF Studio • ${currentUser.name}`;
    renderDocs();
    showView('view-dashboard');
  }

  function renderDocs() {
    if (!currentUser) return;
    const q = $('dash-search').value.trim().toLowerCase();
    const userAll = store.docs.filter((d) => d.ownerId === currentUser.id);
    const totalBytes = userAll.reduce((sum, d) => sum + estimateDocBytes(d), 0);
    const totalEl = $('dash-total-size');
    if (totalEl) totalEl.textContent = `Total stored: ${formatBytes(totalBytes)}`;

    const list = userAll
      .filter((d) => {
        if (activeFilter === 'starred') return favDocs.has(d.id);
        if (activeFilter === 'pdf') return d.ext === 'pdf';
        if (activeFilter === 'text') return d.ext !== 'pdf';
        return true;
      })
      .filter((d) => !q || d.title.toLowerCase().includes(q) || (d.plain || '').toLowerCase().includes(q))
      .sort((a, b) => (favDocs.has(b.id) ? 1 : 0) - (favDocs.has(a.id) ? 1 : 0) || b.updatedAt - a.updatedAt);

    $('docs-count-title').textContent = `Your Documents (${list.length})`;
    const container = $('docs-list');
    container.innerHTML = '';

    if (!list.length) {
      const empty = document.createElement('div');
      empty.className = 'empty-card';
      empty.textContent = activeFilter === 'starred'
        ? 'No starred documents yet. Tap the star icon on any file to pin it here.'
        : q
          ? 'No documents match your search.'
          : 'Your white studio is ready. Drag & drop a PDF above, create a document, or pick a template.';
      container.appendChild(empty);
      return;
    }

    list.forEach((doc) => {
      const card = document.createElement('div');
      const isStar = favDocs.has(doc.id);
      card.className = `doc-card${isStar ? ' starred' : ''}`;
      const isPdf = doc.ext === 'pdf';
      const sz = formatBytes(estimateDocBytes(doc));
      card.innerHTML = `
        <div class="doc-badge ${isPdf ? 'pdf' : 'txt'}">${escapeHtml((doc.ext || 'txt').toUpperCase().slice(0, 4))}</div>
        <div class="doc-meta">
          <div class="doc-title-row">
            <strong>${escapeHtml(doc.title)}</strong>
            <span class="size-pill tabular">${sz}</span>
          </div>
          <span>${formatDate(doc.updatedAt)} &bull; ${doc.pdfData ? 'PDF Canvas' : 'Pro Text'}</span>
        </div>
        <div class="doc-card-actions">
          <button class="icon-btn sm star-btn${isStar ? ' active' : ''}" type="button" title="${isStar ? 'Unstar' : 'Star favorite'}" aria-label="Toggle favorite">${isStar ? '&#9733;' : '&#9734;'}</button>
          <button class="icon-btn sm doc-ren" type="button" title="Rename file" aria-label="Rename">&#9998;</button>
          <button class="icon-btn sm doc-dup" type="button" title="Duplicate copy" aria-label="Duplicate">&#10697;</button>
          <button class="icon-btn sm doc-del" type="button" title="Delete" aria-label="Delete">&#128465;</button>
        </div>
      `;
      card.querySelector('.star-btn').addEventListener('click', (e) => {
        e.stopPropagation();
        if (favDocs.has(doc.id)) favDocs.delete(doc.id); else favDocs.add(doc.id);
        saveFavDocs(favDocs);
        renderDocs();
      });
      card.querySelector('.doc-ren').addEventListener('click', (e) => {
        e.stopPropagation();
        const curBase = doc.title.replace(/\.[^.]+$/, '');
        const next = window.prompt(`Rename document (.${doc.ext || 'pdf'}):`, curBase);
        if (next && next.trim()) {
          const clean = next.trim().replace(/[^a-zA-Z0-9._\- ()]/g, '_');
          doc.title = `${clean}.${doc.ext || 'pdf'}`;
          doc.updatedAt = Date.now();
          saveStore();
          renderDocs();
          toast(`Renamed to ${doc.title}`);
        }
      });
      card.querySelector('.doc-dup').addEventListener('click', (e) => {
        e.stopPropagation();
        const base = doc.title.replace(/\.[^.]+$/, '');
        const copy = {
          ...doc,
          id: uid(),
          title: `${base} (Copy).${doc.ext || 'pdf'}`,
          updatedAt: Date.now()
        };
        store.docs.push(copy);
        saveStore();
        renderDocs();
        toast(`Duplicated as ${copy.title}`);
      });
      card.querySelector('.doc-del').addEventListener('click', (e) => {
        e.stopPropagation();
        store.docs = store.docs.filter((item) => item.id !== doc.id);
        favDocs.delete(doc.id);
        saveFavDocs(favDocs);
        saveStore();
        renderDocs();
        toast('Document deleted.');
      });
      card.addEventListener('click', () => openDoc(doc));
      container.appendChild(card);
    });
  }

  $('dash-search').addEventListener('input', renderDocs);
  document.querySelectorAll('.filter-chip').forEach((chip) => {
    chip.addEventListener('click', () => {
      document.querySelectorAll('.filter-chip').forEach((c) => c.classList.remove('active'));
      chip.classList.add('active');
      activeFilter = chip.dataset.filter;
      renderDocs();
    });
  });

  // Guest Upgrade Modal
  function openUpgradeModal() {
    const count = store.docs.filter((d) => d.ownerId === GUEST_ID).length;
    $('upgrade-desc').textContent = count > 0
      ? `All ${count} saved guest document${count === 1 ? '' : 's'} will move straight into your new account.`
      : 'Create your local profile to keep your studio organized.';
    $('upgrade-error').classList.add('hidden');
    $('modal-upgrade').classList.remove('hidden');
  }
  $('btn-open-upgrade').addEventListener('click', openUpgradeModal);
  $('guest-badge').addEventListener('click', openUpgradeModal);
  $('btn-dismiss-upgrade').addEventListener('click', () => {
    dismissUpgrade = true;
    $('guest-upgrade-banner').classList.add('hidden');
  });

  $('upgrade-form').addEventListener('submit', (e) => {
    e.preventDefault();
    const name = $('upgrade-name').value.trim();
    const email = $('upgrade-email').value.trim().toLowerCase();
    const pass = $('upgrade-password').value;
    if (store.users.some((u) => u.email === email)) {
      $('upgrade-error').textContent = 'An account with this email already exists.';
      $('upgrade-error').classList.remove('hidden');
      return;
    }
    const newUser = { id: uid(), name, email, pass: btoa(unescape(encodeURIComponent(pass))) };
    store.users.push(newUser);
    let moved = 0;
    store.docs.forEach((d) => {
      if (d.ownerId === GUEST_ID) {
        d.ownerId = newUser.id;
        moved++;
      }
    });
    saveStore();
    currentUser = newUser;
    isGuest = false;
    $('modal-upgrade').classList.add('hidden');
    openDashboard();
    toast(moved > 0 ? `Account created! Moved ${moved} guest file${moved === 1 ? '' : 's'}.` : `Welcome, ${name}!`);
  });

  // Create & Import Documents
  function createFromTemplate(tpl) {
    if (!currentUser) return;
    const doc = {
      id: uid(),
      ownerId: currentUser.id,
      title: tpl.fileName,
      ext: tpl.fileName.split('.').pop().toLowerCase() || 'pdf',
      html: tpl.html,
      plain: tpl.html.replace(/<[^>]+>/g, ' '),
      font: tpl.font,
      size: tpl.size,
      lineHeight: '1.45',
      pageSize: tpl.pageSize || 'a4',
      header: tpl.header || '',
      footer: tpl.footer || '',
      annotations: [],
      pdfData: null,
      updatedAt: Date.now()
    };
    store.docs.push(doc);
    saveStore();
    openDoc(doc);
  }

  $('dash-new-btn').addEventListener('click', () => createFromTemplate(TEMPLATES[0]));
  $('hero-new-doc').addEventListener('click', () => createFromTemplate(TEMPLATES[0]));

  const triggerImport = () => $('hidden-file-input').click();
  $('dash-import-btn').addEventListener('click', triggerImport);
  $('hero-import-pdf').addEventListener('click', triggerImport);

  $('hidden-file-input').addEventListener('change', (e) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file || !currentUser) return;
    handleImportedFile(file);
  });

  function handleImportedFile(file) {
    if (!file || !currentUser) return;
    const ext = file.name.split('.').pop().toLowerCase();
    if (ext === 'pdf' || file.type === 'application/pdf') {
      const reader = new FileReader();
      reader.onload = () => {
        const dataUrl = String(reader.result || '');
        const doc = {
          id: uid(),
          ownerId: currentUser.id,
          title: file.name,
          ext: 'pdf',
          fileSize: file.size,
          html: `<p>Imported PDF: <b>${escapeHtml(file.name)}</b>. Switch to <b>PDF Canvas</b> mode to add text boxes, whiteout cover blocks, and highlights directly on your pages.</p>`,
          plain: file.name,
          font: 'Inter, sans-serif',
          size: 15,
          lineHeight: '1.45',
          pageSize: 'a4',
          header: '',
          footer: '',
          annotations: [],
          pdfData: dataUrl.length < 3_500_000 ? dataUrl : null,
          updatedAt: Date.now()
        };
        if (!doc.pdfData) toast('Large PDF opened in session mode — download when finished.');
        store.docs.push(doc);
        saveStore();
        openDoc(doc, 'pdf', dataUrl);
        toast(`Loaded ${file.name} (${formatBytes(file.size)})`);
      };
      reader.readAsDataURL(file);
    } else {
      const reader = new FileReader();
      reader.onload = () => {
        const content = String(reader.result || '');
        const isHtml = ext === 'html' || ext === 'htm';
        const doc = {
          id: uid(),
          ownerId: currentUser.id,
          title: file.name,
          ext: ext || 'txt',
          fileSize: file.size,
          html: isHtml ? content : escapeHtml(content).replace(/\n/g, '<br>'),
          plain: content.replace(/<[^>]+>/g, ' '),
          font: 'Inter, sans-serif',
          size: 15,
          lineHeight: '1.45',
          pageSize: 'a4',
          header: '',
          footer: '',
          annotations: [],
          pdfData: null,
          updatedAt: Date.now()
        };
        store.docs.push(doc);
        saveStore();
        openDoc(doc, 'text');
        toast(`Loaded ${file.name} (${formatBytes(file.size)})`);
      };
      reader.readAsText(file);
    }
  }

  // Drag & Drop Upload on Hero Dropzone
  const heroDrop = document.querySelector('.sejda-dropzone');
  if (heroDrop) {
    ['dragenter', 'dragover'].forEach((evt) => {
      heroDrop.addEventListener(evt, (e) => {
        e.preventDefault();
        heroDrop.classList.add('drag-over');
      });
    });
    ['dragleave', 'drop'].forEach((evt) => {
      heroDrop.addEventListener(evt, (e) => {
        e.preventDefault();
        heroDrop.classList.remove('drag-over');
      });
    });
    heroDrop.addEventListener('drop', (e) => {
      const file = e.dataTransfer?.files?.[0];
      if (file) handleImportedFile(file);
    });
  }

  // Editor Core
  const surface = $('editor-surface');
  const paper = $('paper-sheet');

  function openDoc(doc, preferredMode, tempPdfDataUrl) {
    activeDoc = doc;
    $('editor-title').value = doc.title;
    $('paper-header-input').value = doc.header || '';
    $('paper-footer-input').value = doc.footer || '';
    surface.innerHTML = doc.html || '';
    surface.style.fontFamily = doc.font || 'Inter, sans-serif';
    surface.style.fontSize = (doc.size || 15) + 'px';
    surface.style.lineHeight = doc.lineHeight || '1.45';
    $('ctrl-font').value = doc.font || 'Inter, sans-serif';
    $('ctrl-size').value = String(doc.size || 15);
    $('ctrl-line-height').value = doc.lineHeight || '1.45';
    $('ctrl-page-size').value = doc.pageSize || 'a4';
    applyPageSize(doc.pageSize || 'a4');
    zoomPct = 100;
    applyZoom();
    updateStats();

    const pdfSource = tempPdfDataUrl || doc.pdfData;
    const hasPdf = Boolean(pdfSource);
    $('mode-switch').classList.toggle('hidden', !hasPdf);

    if (hasPdf && preferredMode !== 'text') {
      setEditorMode('pdf');
      loadPdfPreview(pdfSource);
    } else {
      setEditorMode('text');
    }
    showView('view-editor');
  }

  function setEditorMode(mode) {
    editorMode = mode;
    document.querySelectorAll('.seg-btn').forEach((b) => b.classList.toggle('active', b.dataset.mode === mode));
    $('text-canvas-wrap').classList.toggle('hidden', mode !== 'text');
    $('pdf-canvas-wrap').classList.toggle('hidden', mode !== 'pdf');
    $('pdf-toolbar').classList.toggle('hidden', mode !== 'pdf');
  }
  document.querySelectorAll('.seg-btn').forEach((b) => {
    b.addEventListener('click', () => setEditorMode(b.dataset.mode));
  });

  function saveCurrentDoc(silent = true) {
    if (!activeDoc) return;
    activeDoc.title = $('editor-title').value.trim() || 'Untitled Document.pdf';
    activeDoc.header = $('paper-header-input').value;
    activeDoc.footer = $('paper-footer-input').value;
    activeDoc.html = surface.innerHTML;
    activeDoc.plain = surface.innerText || '';
    activeDoc.font = $('ctrl-font').value;
    activeDoc.size = Number($('ctrl-size').value) || 15;
    activeDoc.lineHeight = $('ctrl-line-height').value;
    activeDoc.pageSize = $('ctrl-page-size').value;
    activeDoc.updatedAt = Date.now();
    saveStore();
    $('save-indicator').textContent = 'Saved';
    if (!silent) toast(`Saved "${activeDoc.title}"`);
  }

  function scheduleSave() {
    $('save-indicator').textContent = 'Saving…';
    clearTimeout(saveTimer);
    saveTimer = setTimeout(() => saveCurrentDoc(true), 450);
  }

  function applyPageSize(sz) {
    paper.classList.remove('size-a4', 'size-letter', 'size-legal');
    paper.classList.add('size-' + sz);
    $('paper-page-tag').textContent = sz.toUpperCase();
    updateStats();
  }

  function applyZoom() {
    $('zoom-label').textContent = zoomPct + '%';
    const scale = zoomPct / 100;
    paper.style.transform = scale === 1 ? '' : `scale(${scale})`;
    $('pdf-page-frame').style.transform = scale === 1 ? '' : `scale(${scale})`;
    $('pdf-page-frame').style.transformOrigin = 'top center';
  }

  function updateStats() {
    const txt = (surface.innerText || '').trim();
    const words = txt ? txt.split(/\s+/).length : 0;
    $('stat-words').textContent = `${words} word${words === 1 ? '' : 's'}`;
    $('stat-chars').textContent = `${txt.length} chars`;
    const statSize = $('stat-size');
    if (statSize) {
      const liveBytes = activeDoc?.pdfData
        ? estimateDocBytes(activeDoc)
        : new TextEncoder().encode(surface.innerHTML || '').length;
      statSize.textContent = `Size: ${formatBytes(liveBytes)}`;
    }
    const fontLabel = $('ctrl-font').options[$('ctrl-font').selectedIndex]?.text || 'Inter';
    $('stat-info').textContent = `${fontLabel} • ${$('ctrl-size').value}pt • ${$('ctrl-page-size').value.toUpperCase()}`;
  }

  surface.addEventListener('input', () => { updateStats(); scheduleSave(); });
  $('editor-title').addEventListener('input', scheduleSave);
  $('paper-header-input').addEventListener('input', scheduleSave);
  $('paper-footer-input').addEventListener('input', scheduleSave);

  $('editor-back').addEventListener('click', () => { saveCurrentDoc(true); openDashboard(); });
  $('btn-save').addEventListener('click', () => saveCurrentDoc(false));
  $('btn-zoom-in').addEventListener('click', () => { zoomPct = Math.min(180, zoomPct + 15); applyZoom(); });
  $('btn-zoom-out').addEventListener('click', () => { zoomPct = Math.max(60, zoomPct - 15); applyZoom(); });

  // Formatting Controls
  function exec(cmd, val = null) {
    surface.focus();
    document.execCommand(cmd, false, val);
    scheduleSave();
  }

  function applyInlineStyle(styleObj) {
    const sel = window.getSelection();
    if (sel && sel.rangeCount > 0 && !sel.isCollapsed && surface.contains(sel.anchorNode)) {
      const range = sel.getRangeAt(0);
      const span = document.createElement('span');
      Object.assign(span.style, styleObj);
      try {
        range.surroundContents(span);
      } catch {
        const frag = range.extractContents();
        span.appendChild(frag);
        range.insertNode(span);
      }
      scheduleSave();
      return true;
    }
    return false;
  }

  $('btn-undo').addEventListener('click', () => exec('undo'));
  $('btn-redo').addEventListener('click', () => exec('redo'));
  $('btn-bold').addEventListener('click', () => exec('bold'));
  $('btn-italic').addEventListener('click', () => exec('italic'));
  $('btn-underline').addEventListener('click', () => exec('underline'));
  $('btn-strike').addEventListener('click', () => exec('strikeThrough'));
  $('btn-bullets').addEventListener('click', () => exec('insertUnorderedList'));
  $('btn-numbers').addEventListener('click', () => exec('insertOrderedList'));
  $('btn-clear-fmt').addEventListener('click', () => { exec('removeFormat'); toast('Formatting cleared.'); });

  document.querySelectorAll('[data-align]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const map = { left: 'justifyLeft', center: 'justifyCenter', right: 'justifyRight', justify: 'justifyFull' };
      exec(map[btn.dataset.align]);
    });
  });

  $('ctrl-font').addEventListener('change', (e) => {
    const family = e.target.value;
    if (!applyInlineStyle({ fontFamily: family })) {
      surface.style.fontFamily = family;
    }
    updateStats();
    scheduleSave();
  });

  function setFontSize(pt) {
    const clamped = Math.max(8, Math.min(72, Number(pt) || 15));
    $('ctrl-size').value = String(clamped);
    if (![...sizeSelect.options].some((o) => Number(o.value) === clamped)) {
      const opt = document.createElement('option');
      opt.value = clamped;
      opt.textContent = clamped + ' pt';
      sizeSelect.appendChild(opt);
      sizeSelect.value = String(clamped);
    }
    if (!applyInlineStyle({ fontSize: clamped + 'px' })) {
      surface.style.fontSize = clamped + 'px';
    }
    updateStats();
    scheduleSave();
  }
  $('ctrl-size').addEventListener('change', (e) => setFontSize(e.target.value));
  $('btn-size-minus').addEventListener('click', () => setFontSize(Number($('ctrl-size').value) - 1));
  $('btn-size-plus').addEventListener('click', () => setFontSize(Number($('ctrl-size').value) + 1));

  $('ctrl-fg-color').addEventListener('input', (e) => {
    $('fg-swatch-bar').style.background = e.target.value;
    exec('foreColor', e.target.value);
  });
  $('ctrl-bg-color').addEventListener('input', (e) => {
    $('bg-swatch-bar').style.background = e.target.value;
    exec('hiliteColor', e.target.value);
  });
  $('btn-clear-hl').addEventListener('click', () => exec('hiliteColor', 'transparent'));

  $('ctrl-line-height').addEventListener('change', (e) => {
    surface.style.lineHeight = e.target.value;
    scheduleSave();
  });
  $('ctrl-page-size').addEventListener('change', (e) => {
    applyPageSize(e.target.value);
    scheduleSave();
  });

  function transformSelectedText(fn) {
    const sel = window.getSelection();
    if (sel && sel.rangeCount > 0 && !sel.isCollapsed && surface.contains(sel.anchorNode)) {
      const text = sel.toString();
      exec('insertText', fn(text));
    } else {
      surface.innerText = fn(surface.innerText || '');
      scheduleSave();
    }
  }
  $('btn-upper').addEventListener('click', () => transformSelectedText((t) => t.toUpperCase()));
  $('btn-lower').addEventListener('click', () => transformSelectedText((t) => t.toLowerCase()));
  $('btn-titlecase').addEventListener('click', () => transformSelectedText((t) => t.replace(/\b\w+/g, (w) => w[0].toUpperCase() + w.slice(1).toLowerCase())));

  // Find & Replace
  $('btn-toggle-find').addEventListener('click', () => $('find-panel').classList.toggle('hidden'));
  $('btn-close-find').addEventListener('click', () => $('find-panel').classList.add('hidden'));
  $('btn-replace-all').addEventListener('click', () => {
    const findStr = $('find-input').value;
    const repStr = $('replace-input').value;
    if (!findStr) { $('find-status').textContent = 'Enter search text first.'; return; }
    const esc = findStr.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
    const regex = new RegExp(esc, 'gi');
    const walker = document.createTreeWalker(surface, NodeFilter.SHOW_TEXT);
    let count = 0;
    const nodes = [];
    while (walker.nextNode()) nodes.push(walker.currentNode);
    nodes.forEach((n) => {
      const matches = n.nodeValue.match(regex);
      if (matches) {
        count += matches.length;
        n.nodeValue = n.nodeValue.replace(regex, repStr);
      }
    });
    $('find-status').textContent = count > 0 ? `Replaced ${count} match${count === 1 ? '' : 'es'}.` : 'No matches found.';
    updateStats();
    scheduleSave();
  });

  // Keyboard Shortcuts
  document.addEventListener('keydown', (e) => {
    if ($('view-editor').classList.contains('hidden')) return;
    if (e.ctrlKey || e.metaKey) {
      const k = e.key.toLowerCase();
      if (k === 's') { e.preventDefault(); saveCurrentDoc(false); }
      else if (k === 'f') { e.preventDefault(); $('find-panel').classList.remove('hidden'); $('find-input').focus(); }
      else if (k === 'p') { e.preventDefault(); $('modal-download').classList.remove('hidden'); }
    }
  });

  // PDF Canvas Overlay Rendering (uses pdf.js on demand)
  function ensurePdfJs() {
    if (window.pdfjsLib) return Promise.resolve(window.pdfjsLib);
    if (pdfJsPromise) return pdfJsPromise;
    pdfJsPromise = new Promise((resolve, reject) => {
      const s = document.createElement('script');
      s.src = 'https://cdnjs.cloudflare.com/ajax/libs/pdf.js/3.11.174/pdf.min.js';
      s.onload = () => {
        window.pdfjsLib.GlobalWorkerOptions.workerSrc = 'https://cdnjs.cloudflare.com/ajax/libs/pdf.js/3.11.174/pdf.worker.min.js';
        resolve(window.pdfjsLib);
      };
      s.onerror = () => reject(new Error('Could not load PDF viewer engine.'));
      document.head.appendChild(s);
    });
    return pdfJsPromise;
  }

  async function loadPdfPreview(dataUrl) {
    try {
      const lib = await ensurePdfJs();
      pdfDocObj = await lib.getDocument(dataUrl).promise;
      pdfPageNum = 1;
      await renderPdfPage();
    } catch {
      toast('PDF preview unavailable offline — switch to Pro Text mode or check internet.');
      setEditorMode('text');
    }
  }

  async function renderPdfPage() {
    if (!pdfDocObj) return;
    const page = await pdfDocObj.getPage(pdfPageNum);
    const viewport = page.getViewport({ scale: 1.35 });
    const canvas = $('pdf-render-canvas');
    canvas.width = viewport.width;
    canvas.height = viewport.height;
    await page.render({ canvasContext: canvas.getContext('2d'), viewport }).promise;
    $('pdf-page-label').textContent = `Page ${pdfPageNum} / ${pdfDocObj.numPages}`;
    renderPdfAnnotations();
  }

  $('pdf-prev').addEventListener('click', () => {
    if (pdfDocObj && pdfPageNum > 1) { pdfPageNum--; renderPdfPage(); }
  });
  $('pdf-next').addEventListener('click', () => {
    if (pdfDocObj && pdfPageNum < pdfDocObj.numPages) { pdfPageNum++; renderPdfPage(); }
  });

  document.querySelectorAll('.pdf-tool').forEach((btn) => {
    btn.addEventListener('click', () => {
      document.querySelectorAll('.pdf-tool').forEach((b) => b.classList.remove('active'));
      btn.classList.add('active');
      activePdfTool = btn.dataset.pdfTool;
      const hints = {
        select: 'Drag any text box or cover block to reposition.',
        text: 'Click anywhere on the PDF page to add editable text.',
        whiteout: 'Click on the PDF page to place a whiteout cover block.',
        highlight: 'Click on the PDF page to place a highlight strip.'
      };
      $('pdf-hint').textContent = hints[activePdfTool] || '';
    });
  });

  $('pdf-overlay-layer').addEventListener('click', (e) => {
    if (e.target !== $('pdf-overlay-layer') || !activeDoc || activePdfTool === 'select') return;
    const rect = $('pdf-overlay-layer').getBoundingClientRect();
    const x = Math.max(0, Math.min(0.85, (e.clientX - rect.left) / rect.width));
    const y = Math.max(0, Math.min(0.9, (e.clientY - rect.top) / rect.height));
    activeDoc.annotations = activeDoc.annotations || [];
    if (activePdfTool === 'text') {
      activeDoc.annotations.push({
        id: uid(), page: pdfPageNum, kind: 'text', x, y,
        text: 'Edit text here',
        color: $('ctrl-fg-color').value,
        size: Number($('ctrl-size').value) || 14,
        font: $('ctrl-font').value
      });
    } else {
      activeDoc.annotations.push({
        id: uid(), page: pdfPageNum, kind: activePdfTool,
        x, y, w: 0.28, h: activePdfTool === 'highlight' ? 0.036 : 0.05
      });
    }
    saveStore();
    renderPdfAnnotations();
    activePdfTool = 'select';
    document.querySelectorAll('.pdf-tool').forEach((b) => b.classList.toggle('active', b.dataset.pdfTool === 'select'));
  });

  function renderPdfAnnotations() {
    const layer = $('pdf-overlay-layer');
    layer.innerHTML = '';
    if (!activeDoc || !activeDoc.annotations) return;
    activeDoc.annotations.filter((a) => a.page === pdfPageNum).forEach((ann) => {
      let el;
      if (ann.kind === 'text') {
        el = document.createElement('div');
        el.className = 'pdf-ann-box';
        el.contentEditable = 'true';
        el.textContent = ann.text;
        el.style.left = (ann.x * 100) + '%';
        el.style.top = (ann.y * 100) + '%';
        el.style.color = ann.color || '#0F172A';
        el.style.fontSize = (ann.size || 14) + 'px';
        el.style.fontFamily = ann.font || 'Inter, sans-serif';
        el.addEventListener('input', () => { ann.text = el.textContent; saveStore(); });
      } else {
        el = document.createElement('div');
        el.className = 'pdf-mark ' + ann.kind;
        el.style.left = (ann.x * 100) + '%';
        el.style.top = (ann.y * 100) + '%';
        el.style.width = ((ann.w || 0.28) * 100) + '%';
        el.style.height = ((ann.h || 0.04) * 100) + '%';
      }
      const del = document.createElement('button');
      del.type = 'button';
      del.className = 'mark-del';
      del.textContent = '×';
      del.addEventListener('click', (ev) => {
        ev.stopPropagation();
        activeDoc.annotations = activeDoc.annotations.filter((x) => x.id !== ann.id);
        saveStore();
        renderPdfAnnotations();
      });
      el.appendChild(del);

      el.addEventListener('pointerdown', (ev) => {
        if (ev.target === del || (ann.kind === 'text' && document.activeElement === el)) return;
        const frameRect = layer.getBoundingClientRect();
        const startX = ev.clientX;
        const startY = ev.clientY;
        const origX = ann.x;
        const origY = ann.y;
        function move(me) {
          ann.x = Math.max(0, Math.min(0.92, origX + (me.clientX - startX) / frameRect.width));
          ann.y = Math.max(0, Math.min(0.94, origY + (me.clientY - startY) / frameRect.height));
          el.style.left = (ann.x * 100) + '%';
          el.style.top = (ann.y * 100) + '%';
        }
        function up() {
          window.removeEventListener('pointermove', move);
          window.removeEventListener('pointerup', up);
          saveStore();
        }
        window.addEventListener('pointermove', move);
        window.addEventListener('pointerup', up);
      });
      layer.appendChild(el);
    });
  }

  // Guided Flow Stepper (1. Upload -> 2. Edit -> 3. Download)
  function setEditorFlowStep(step) {
    const strip = $('editor-flow-strip');
    if (!strip) return;
    const order = { upload: 1, edit: 2, download: 3 };
    const activeNum = order[step] || 2;
    strip.querySelectorAll('[data-flow-step]').forEach((btn) => {
      const num = order[btn.dataset.flowStep] || 1;
      const badge = btn.querySelector('.flow-num');
      btn.classList.toggle('active', num === activeNum);
      btn.classList.toggle('done', num < activeNum);
      if (badge) badge.textContent = num < activeNum ? '✓' : String(num);
    });
  }

  document.querySelectorAll('#view-dashboard [data-flow-step]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const step = btn.dataset.flowStep;
      if (step === 'edit') $('hero-new-doc').click();
      else $('hero-import-pdf').click();
    });
  });

  document.querySelectorAll('#editor-flow-strip [data-flow-step]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const step = btn.dataset.flowStep;
      if (step === 'upload') $('editor-back').click();
      else if (step === 'edit') {
        $('modal-download').classList.add('hidden');
        setEditorFlowStep('edit');
      } else if (step === 'download') {
        openDownloadModal();
      }
    });
  });

  // Export & Download
  const openDownloadModal = () => {
    saveCurrentDoc(true);
    setEditorFlowStep('download');
    $('modal-download').classList.remove('hidden');
  };
  $('btn-download').addEventListener('click', openDownloadModal);
  const floatBtn = $('btn-apply-floating');
  if (floatBtn) floatBtn.addEventListener('click', openDownloadModal);

  document.querySelectorAll('[data-close-modal]').forEach((btn) => {
    btn.addEventListener('click', () => {
      $(btn.dataset.closeModal).classList.add('hidden');
      if (btn.dataset.closeModal === 'modal-download') setEditorFlowStep('edit');
    });
  });

  function triggerDownload(name, content, mime) {
    const blob = new Blob([content], { type: mime });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = name;
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }

  function cleanBaseName() {
    return (activeDoc?.title || 'SmartBiz_Document').replace(/\.[^.]+$/, '').replace(/[^a-zA-Z0-9._\- ]/g, '_');
  }

  $('exp-pdf').addEventListener('click', () => {
    $('modal-download').classList.add('hidden');
    setEditorFlowStep('edit');
    toast('Choose "Save as PDF" in the print dialog.');
    setTimeout(() => window.print(), 220);
  });

  $('exp-html').addEventListener('click', () => {
    const name = cleanBaseName() + '.html';
    const html = `<!DOCTYPE html><html lang="en"><head><meta charset="UTF-8"><title>${escapeHtml(cleanBaseName())}</title><style>body{font-family:${surface.style.fontFamily || 'Inter,sans-serif'};font-size:${surface.style.fontSize || '15px'};line-height:${surface.style.lineHeight || '1.45'};color:#111827;max-width:794px;margin:40px auto;padding:40px;background:#fff}</style></head><body>${activeDoc?.header ? `<div style="color:#4B5563;font-size:12px;margin-bottom:16px">${escapeHtml(activeDoc.header)}</div>` : ''}${surface.innerHTML}${activeDoc?.footer ? `<div style="color:#4B5563;font-size:12px;margin-top:24px;border-top:1px solid #cbd5e1;padding-top:8px">${escapeHtml(activeDoc.footer)}</div>` : ''}</body></html>`;
    triggerDownload(name, html, 'text/html;charset=utf-8');
    $('modal-download').classList.add('hidden');
    setEditorFlowStep('edit');
    toast(`Downloaded ${name}`);
  });

  $('exp-txt').addEventListener('click', () => {
    const name = cleanBaseName() + '.txt';
    triggerDownload(name, surface.innerText || '', 'text/plain;charset=utf-8');
    $('modal-download').classList.add('hidden');
    setEditorFlowStep('edit');
    toast(`Downloaded ${name}`);
  });
  document.addEventListener('keydown', (e) => {
    if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 's' && !$('view-editor').classList.contains('hidden')) {
      e.preventDefault();
      saveCurrentDoc(false);
    } else if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'f' && !$('view-editor').classList.contains('hidden')) {
      e.preventDefault();
      $('find-panel').classList.remove('hidden');
      $('find-input')?.focus();
    } else if (e.key === 'Escape') {
      ['modal-download', 'modal-upgrade', 'modal-signature', 'all-tools-overlay'].forEach((id) => {
        const el = $(id);
        if (el) el.classList.add('hidden');
      });
    }
  });

  window.SmartBizBridge = {
    showView,
    openDashboard,
    toast,
    escapeHtml,
    formatBytes,
    openBlankEditor: () => $('hero-new-doc').click(),
    triggerPdfDownload: (name, bytes, mime) => triggerDownload(name, bytes, mime)
  };
})();

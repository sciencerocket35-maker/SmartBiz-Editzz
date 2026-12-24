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
  let pdfBaseFrameWidth = 803;
  let pdfZoomAutoFitted = false;
  let activePdfTool = 'edit_text';
  let pdfDocObj = null;
  let currentPdfDataUrl = null;
  let pdfPageNum = 1;
  let pdfPagesState = [];
  let pdfThumbCache = {};
  let pdfLinesCache = {};
  let pdfFindMatches = [];
  let pdfFindActiveIdx = -1;
  let pendingImageSrc = null;
  let activeDrawDraft = null;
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

  function syncMobileNav(viewId) {
    const nav = $('mobile-bottom-nav');
    if (!nav) return;
    const showNav = viewId === 'view-dashboard' || viewId === 'view-tool-runner' || viewId === 'view-guide';
    nav.classList.toggle('hidden', !showNav);
    if (!showNav) return;
    const activeTab = viewId === 'view-guide' ? 'guide' : (viewId === 'view-tool-runner' ? 'tools' : 'home');
    nav.querySelectorAll('.mnav-item').forEach((btn) => {
      btn.classList.toggle('active', btn.dataset.mnav === activeTab);
    });
  }

  function showView(viewId) {
    ['view-auth', 'view-dashboard', 'view-editor', 'view-tool-runner', 'view-guide'].forEach((id) => {
      const node = $(id);
      if (node) node.classList.toggle('hidden', id !== viewId);
    });
    syncMobileNav(viewId);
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
    pdfZoomAutoFitted = false;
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
    const sb = $('pdf-page-sidebar');
    if (sb) {
      if (mode !== 'pdf') sb.classList.add('hidden');
      else if (window.innerWidth > 900) sb.classList.remove('hidden');
    }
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

  function computeFitZoomPct() {
    const scroller = document.querySelector('.canvas-scroll');
    const availW = scroller ? scroller.clientWidth - 24 : window.innerWidth - 24;
    if (availW <= 120 || !pdfBaseFrameWidth) return 100;
    const fit = Math.floor((availW / pdfBaseFrameWidth) * 100);
    return Math.max(45, Math.min(100, fit));
  }

  function applyZoom() {
    zoomPct = Math.max(45, Math.min(250, Math.round(zoomPct)));
    const zl = $('zoom-label');
    if (zl) zl.textContent = zoomPct + '%';
    const scale = zoomPct / 100;
    // Rich-text paper uses CSS scale on large screens, responsive fluid width on phones
    if (window.innerWidth <= 900) {
      paper.style.transform = '';
      paper.style.width = scale === 1 ? '100%' : Math.round(Math.max(280, window.innerWidth - 28) * scale) + 'px';
    } else {
      paper.style.width = '';
      paper.style.transform = scale === 1 ? '' : `scale(${scale})`;
    }
    // PDF frame uses TRUE layout width so zoomed pages scroll smoothly without left-edge clipping
    const frame = $('pdf-page-frame');
    if (frame) {
      frame.style.transform = '';
      if (pdfBaseFrameWidth > 0) {
        frame.style.width = Math.max(200, Math.round(pdfBaseFrameWidth * scale)) + 'px';
      }
      // Scale inline text overlay font sizes live without tearing down focus
      const effScale = 1.35 * scale;
      frame.querySelectorAll('.pdf-ann-box[data-pt-size]').forEach((box) => {
        const pt = Number(box.dataset.ptSize) || 12;
        box.style.fontSize = Math.max(6, pt * effScale) + 'px';
      });
    }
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
  $('btn-zoom-in').addEventListener('click', () => { zoomPct = Math.min(250, zoomPct + 15); applyZoom(); });
  $('btn-zoom-out').addEventListener('click', () => { zoomPct = Math.max(45, zoomPct - 15); applyZoom(); });
  if ($('zoom-label')) {
    $('zoom-label').title = 'Click to toggle Fit Width / 100%';
    $('zoom-label').addEventListener('click', () => {
      const fit = computeFitZoomPct();
      zoomPct = (Math.abs(zoomPct - 100) < 4 && fit < 98) ? fit : 100;
      applyZoom();
    });
  }

  // Smooth cross-device zoom: two-finger pinch (phone/tablet) + Ctrl/Cmd+wheel (laptop/PC)
  (function bindCanvasZoomGestures() {
    const scroller = document.querySelector('.canvas-scroll');
    if (!scroller) return;
    let pinchStartDist = 0;
    let pinchStartZoom = 100;
    let rafPending = false;
    const touchDist = (t1, t2) => Math.hypot(t2.clientX - t1.clientX, t2.clientY - t1.clientY);

    scroller.addEventListener('wheel', (ev) => {
      if (!ev.ctrlKey && !ev.metaKey) return;
      ev.preventDefault();
      const delta = ev.deltaY < 0 ? 10 : -10;
      zoomPct = Math.max(45, Math.min(250, zoomPct + delta));
      if (!rafPending) {
        rafPending = true;
        requestAnimationFrame(() => { rafPending = false; applyZoom(); });
      }
    }, { passive: false });

    scroller.addEventListener('touchstart', (ev) => {
      if (ev.touches.length === 2) {
        pinchStartDist = touchDist(ev.touches[0], ev.touches[1]);
        pinchStartZoom = zoomPct;
      }
    }, { passive: true });

    scroller.addEventListener('touchmove', (ev) => {
      if (ev.touches.length !== 2 || pinchStartDist <= 10) return;
      ev.preventDefault();
      const ratio = touchDist(ev.touches[0], ev.touches[1]) / pinchStartDist;
      zoomPct = Math.max(45, Math.min(250, Math.round(pinchStartZoom * ratio)));
      if (!rafPending) {
        rafPending = true;
        requestAnimationFrame(() => { rafPending = false; applyZoom(); });
      }
    }, { passive: false });

    scroller.addEventListener('touchend', (ev) => {
      if (ev.touches.length < 2) pinchStartDist = 0;
    }, { passive: true });
    scroller.addEventListener('touchcancel', () => { pinchStartDist = 0; }, { passive: true });
  })();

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

  let selectedPdfAnnId = null;
  let ribbonSnapshot = null;

  function captureRibbonSnapshot() {
    if (ribbonSnapshot) return;
    ribbonSnapshot = {
      font: $('ctrl-font').value,
      size: $('ctrl-size').value,
      color: $('ctrl-fg-color').value
    };
  }

  function restoreRibbonSnapshot() {
    if (!ribbonSnapshot) return;
    if ($('ctrl-font')) $('ctrl-font').value = ribbonSnapshot.font;
    if ($('ctrl-size')) $('ctrl-size').value = ribbonSnapshot.size;
    if ($('ctrl-fg-color')) {
      $('ctrl-fg-color').value = ribbonSnapshot.color;
      $('fg-swatch-bar').style.background = ribbonSnapshot.color;
    }
    ribbonSnapshot = null;
  }

  function cleanupUntouchedReplaceAnns(keepAnnId) {
    if (!activeDoc || !Array.isArray(activeDoc.annotations) || !window.SmartBizPdfPro) return;
    const before = activeDoc.annotations.length;
    activeDoc.annotations = activeDoc.annotations.filter((a) => {
      if (a.kind !== 'replace') return true;
      if (keepAnnId && a.id === keepAnnId) return true;
      return window.SmartBizPdfPro.isReplaceAnnotationModified(a);
    });
    if (activeDoc.annotations.length !== before) {
      saveStore();
    }
  }

  function getSelectedPdfAnn() {
    if (!activeDoc || !activeDoc.annotations || !selectedPdfAnnId) return null;
    return activeDoc.annotations.find((a) => a.id === selectedPdfAnnId && (a.kind === 'text' || a.kind === 'replace')) || null;
  }

  function syncRibbonToSelectedPdfAnn(ann) {
    if (!ann) return;
    captureRibbonSnapshot();
    if (ann.font && $('ctrl-font')) {
      const fontEl = $('ctrl-font');
      if ([...fontEl.options].some((o) => o.value === ann.font)) {
        fontEl.value = ann.font;
      } else if (window.SmartBizPdfPro && typeof window.SmartBizPdfPro.resolveFontFamilyKey === 'function') {
        const key = window.SmartBizPdfPro.resolveFontFamilyKey(ann.font);
        fontEl.value = key === 'TimesRoman'
          ? 'Merriweather, Georgia, serif'
          : key === 'Courier'
            ? "'JetBrains Mono', monospace"
            : 'Inter, sans-serif';
      }
    }
    const roundedSz = Math.max(8, Math.min(72, Math.round(Number(ann.size) || 12)));
    if (![...sizeSelect.options].some((o) => Number(o.value) === roundedSz)) {
      const opt = document.createElement('option');
      opt.value = roundedSz;
      opt.textContent = roundedSz + ' pt';
      sizeSelect.appendChild(opt);
    }
    sizeSelect.value = String(roundedSz);
    if (ann.color) {
      const normCol = window.SmartBizPdfPro ? window.SmartBizPdfPro.normalizeHexColor(ann.color, '#111827') : ann.color;
      $('ctrl-fg-color').value = normCol;
      $('fg-swatch-bar').style.background = normCol;
    }
  }

  function mutateSelectedPdfAnn(fn) {
    const ann = getSelectedPdfAnn();
    if (!ann) return false;
    fn(ann);
    saveStore();
    renderPdfAnnotations();
    return true;
  }

  $('btn-undo').addEventListener('click', () => exec('undo'));
  $('btn-redo').addEventListener('click', () => exec('redo'));
  $('btn-bold').addEventListener('click', () => {
    if (editorMode === 'pdf' && mutateSelectedPdfAnn((a) => { a.bold = !a.bold; })) return;
    exec('bold');
  });
  $('btn-italic').addEventListener('click', () => {
    if (editorMode === 'pdf' && mutateSelectedPdfAnn((a) => { a.italic = !a.italic; })) return;
    exec('italic');
  });
  $('btn-underline').addEventListener('click', () => {
    if (editorMode === 'pdf' && mutateSelectedPdfAnn((a) => { a.underline = !a.underline; })) return;
    exec('underline');
  });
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
    if (editorMode === 'pdf' && mutateSelectedPdfAnn((a) => { a.font = family; })) return;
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
    if (editorMode === 'pdf' && mutateSelectedPdfAnn((a) => { a.size = clamped; })) return;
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
    if (editorMode === 'pdf' && mutateSelectedPdfAnn((a) => { a.color = e.target.value; })) return;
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

  // Find & Replace (Multi-page for PDF Canvas + rich text replacement for Pro Text)
  $('btn-toggle-find').addEventListener('click', () => {
    $('find-panel').classList.toggle('hidden');
    if (!$('find-panel').classList.contains('hidden')) $('find-input')?.focus();
  });
  $('btn-close-find').addEventListener('click', () => {
    $('find-panel').classList.add('hidden');
    pdfFindMatches = [];
    pdfFindActiveIdx = -1;
    renderPdfAnnotations();
  });

  async function scanPdfFindMatches() {
    const query = $('find-input').value;
    const caseSens = Boolean($('find-match-case')?.checked);
    const listEl = $('find-matches-list');
    if (listEl) listEl.innerHTML = '';
    if (!query) {
      pdfFindMatches = [];
      pdfFindActiveIdx = -1;
      $('find-status').textContent = 'Enter search text first.';
      renderPdfAnnotations();
      return;
    }
    if (!pdfDocObj) return;
    $('find-status').textContent = 'Scanning all pages…';
    const pro = window.SmartBizPdfPro;
    const pageLinesList = [];
    for (let i = 0; i < pdfPagesState.length; i++) {
      const lp = pdfPagesState[i];
      if (!lp.origPage) continue;
      const lines = await extractLinesForOrigPage(lp.origPage);
      pageLinesList.push({ pageUid: lp.pageUid, pageIdx: i, origPage: lp.origPage, lines });
    }
    pdfFindMatches = pro.findMatchesAcrossPages(pageLinesList, query, caseSens);
    pdfFindActiveIdx = pdfFindMatches.length ? 0 : -1;
    if (!pdfFindMatches.length) {
      $('find-status').textContent = 'No matches found across PDF.';
      renderPdfAnnotations();
      return;
    }
    const pageSet = [...new Set(pdfFindMatches.map((m) => m.pageIdx + 1))].join(', ');
    $('find-status').textContent = `${pdfFindMatches.length} match${pdfFindMatches.length === 1 ? '' : 'es'} • Pages ${pageSet}`;
    if (listEl) {
      pdfFindMatches.slice(0, 40).forEach((m, idx) => {
        const b = document.createElement('button');
        b.type = 'button';
        b.className = 'find-match-item' + (idx === pdfFindActiveIdx ? ' active' : '');
        b.innerHTML = `<span style="overflow:hidden;text-overflow:ellipsis;white-space:nowrap">${escapeHtml(m.line.text.slice(0, 42))}</span><span class="find-match-badge">P${m.pageIdx + 1}</span>`;
        b.addEventListener('click', () => {
          pdfFindActiveIdx = idx;
          jumpToFindMatch();
        });
        listEl.appendChild(b);
      });
    }
    await jumpToFindMatch();
  }

  async function jumpToFindMatch() {
    if (pdfFindActiveIdx < 0 || pdfFindActiveIdx >= pdfFindMatches.length) return;
    const m = pdfFindMatches[pdfFindActiveIdx];
    const targetPageNum = m.pageIdx + 1;
    if (pdfPageNum !== targetPageNum) {
      pdfPageNum = targetPageNum;
      await renderPdfPage();
    } else {
      renderPdfAnnotations();
    }
    document.querySelectorAll('.find-match-item').forEach((el, idx) => el.classList.toggle('active', idx === pdfFindActiveIdx));
  }

  function applyReplaceToMatch(match, query, repStr, caseSens) {
    if (!activeDoc || !match) return false;
    activeDoc.annotations = activeDoc.annotations || [];
    const pro = window.SmartBizPdfPro;
    const lp = pdfPagesState[match.pageIdx];
    const pageUid = lp ? lp.pageUid : match.pageUid;
    let existing = activeDoc.annotations.find(
      (a) => (a.pageUid ? a.pageUid === pageUid : a.page === match.pageIdx + 1) &&
        a.kind === 'replace' &&
        Math.abs(a.x - match.line.x) < 0.01 &&
        Math.abs(a.y - match.line.y) < 0.01
    );
    if (existing) {
      const nextTxt = pro.replaceLineText(existing.text, query, repStr, caseSens);
      if (nextTxt === existing.text) return false;
      existing.text = nextTxt;
      return true;
    }
    const nextTxt = pro.replaceLineText(match.line.text, query, repStr, caseSens);
    if (nextTxt === match.line.text) return false;
    const detectedFont = match.line.fontFamily || 'Helvetica, Arial, sans-serif';
    activeDoc.annotations.push({
      id: uid(),
      page: match.pageIdx + 1,
      pageUid,
      kind: 'replace',
      x: match.line.x,
      y: match.line.y,
      w: match.line.w,
      h: match.line.h,
      cellLeft: typeof match.line.cellLeft === 'number' ? match.line.cellLeft : null,
      cellRight: typeof match.line.cellRight === 'number' ? match.line.cellRight : null,
      text: nextTxt,
      origText: match.line.text,
      color: match.line.inkColor || '#111827',
      bgColor: match.line.bgColor || '#FFFFFF',
      size: match.line.size || 12,
      bold: Boolean(match.line.bold),
      italic: Boolean(match.line.italic),
      underline: false,
      font: detectedFont,
      origColor: match.line.inkColor || '#111827',
      origSize: match.line.size || 12,
      origBold: Boolean(match.line.bold),
      origItalic: Boolean(match.line.italic),
      origUnderline: false,
      origFont: detectedFont
    });
    return true;
  }

  $('btn-find-scan')?.addEventListener('click', () => {
    if (editorMode === 'pdf') scanPdfFindMatches();
  });
  $('btn-find-prev')?.addEventListener('click', () => {
    if (!pdfFindMatches.length) return;
    pdfFindActiveIdx = (pdfFindActiveIdx - 1 + pdfFindMatches.length) % pdfFindMatches.length;
    jumpToFindMatch();
  });
  $('btn-find-next')?.addEventListener('click', () => {
    if (!pdfFindMatches.length) return;
    pdfFindActiveIdx = (pdfFindActiveIdx + 1) % pdfFindMatches.length;
    jumpToFindMatch();
  });
  $('btn-replace-one')?.addEventListener('click', async () => {
    if (editorMode !== 'pdf') return $('btn-replace-all').click();
    if (!pdfFindMatches.length) await scanPdfFindMatches();
    if (pdfFindActiveIdx < 0 || !pdfFindMatches[pdfFindActiveIdx]) return;
    const m = pdfFindMatches[pdfFindActiveIdx];
    const query = $('find-input').value;
    const repStr = $('replace-input').value;
    const caseSens = Boolean($('find-match-case')?.checked);
    const changed = applyReplaceToMatch(m, query, repStr, caseSens);
    saveStore();
    pdfFindMatches.splice(pdfFindActiveIdx, 1);
    if (pdfFindActiveIdx >= pdfFindMatches.length) pdfFindActiveIdx = pdfFindMatches.length - 1;
    $('find-status').textContent = changed ? `Replaced 1 match (${pdfFindMatches.length} left).` : 'Already replaced.';
    await renderPdfPage();
  });

  $('btn-replace-all').addEventListener('click', async () => {
    const findStr = $('find-input').value;
    const repStr = $('replace-input').value;
    const caseSens = Boolean($('find-match-case')?.checked);
    if (!findStr) { $('find-status').textContent = 'Enter search text first.'; return; }
    if (editorMode === 'pdf' && pdfDocObj) {
      await scanPdfFindMatches();
      let replacedCount = 0;
      const seenLines = new Set();
      pdfFindMatches.forEach((m) => {
        const key = `${m.pageUid}_${m.lineIdx}`;
        if (seenLines.has(key)) return;
        seenLines.add(key);
        if (applyReplaceToMatch(m, findStr, repStr, caseSens)) replacedCount++;
      });
      pdfFindMatches = [];
      pdfFindActiveIdx = -1;
      saveStore();
      $('find-status').textContent = replacedCount > 0 ? `Replaced across ${replacedCount} line${replacedCount === 1 ? '' : 's'}.` : 'No matches found.';
      if ($('find-matches-list')) $('find-matches-list').innerHTML = '';
      await renderPdfPage();
      return;
    }
    const esc = findStr.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
    const regex = new RegExp(esc, caseSens ? 'g' : 'gi');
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

  let pendingFocusAnnId = null;

  function currentLogicalPage() {
    return pdfPagesState[pdfPageNum - 1] || null;
  }

  function isDrawOrShapeTool(tool) {
    return tool === 'draw_pencil' || tool === 'shape_rect' || tool === 'shape_ellipse' || tool === 'shape_line';
  }

  function isPlacementTool(tool) {
    return tool === 'text' || tool === 'image' || tool === 'whiteout' || tool === 'highlight' ||
      tool === 'form_text' || tool === 'form_checkbox' || tool === 'form_radio';
  }

  function syncPdfToolLayers() {
    const textLayer = $('pdf-text-layer');
    const overLayer = $('pdf-overlay-layer');
    const drawLayer = $('pdf-draw-layer');
    if (textLayer) textLayer.classList.toggle('edit-mode-on', activePdfTool === 'edit_text');
    if (overLayer) overLayer.classList.toggle('interactive-place', isPlacementTool(activePdfTool));
    if (drawLayer) drawLayer.classList.toggle('draw-active', isDrawOrShapeTool(activePdfTool));
  }

  async function extractLinesForOrigPage(origPageNum) {
    if (!pdfDocObj || !origPageNum) return [];
    if (pdfLinesCache[origPageNum]) return pdfLinesCache[origPageNum];
    const lib = window.pdfjsLib;
    const pro = window.SmartBizPdfPro;
    const page = await pdfDocObj.getPage(origPageNum);
    const viewport = page.getViewport({ scale: 1.35 });
    let opList = null;
    try {
      if (typeof page.getOperatorList === 'function') opList = await page.getOperatorList();
    } catch {}
    const resolvePdfFontMeta = (fontKey, styleObj) => {
      let realName = '';
      let weight = null;
      let flags = null;
      try {
        if (page.commonObjs && typeof page.commonObjs.has === 'function' && page.commonObjs.has(fontKey)) {
          const fo = page.commonObjs.get(fontKey);
          if (fo) {
            realName = String(fo.name || fo.fallbackName || '');
            if (fo.fontWeight || fo.weight) weight = fo.fontWeight || fo.weight;
            flags = { bold: Boolean(fo.bold), forceBold: Boolean(fo.forceBold), black: Boolean(fo.black), italic: Boolean(fo.italic) };
          }
        }
      } catch {}
      const fam = String(styleObj?.fontFamily || '');
      const bold = pro.detectBoldFromFontMeta
        ? pro.detectBoldFromFontMeta(fontKey, realName, fam, weight, flags)
        : /bold|black|heavy|semibold|demi/i.test(realName || fam || fontKey);
      const italic = pro.detectItalicFromFontMeta
        ? pro.detectItalicFromFontMeta(fontKey, realName, fam, flags)
        : /italic|oblique/i.test(realName || fam || fontKey);
      return { realName, fam, bold, italic };
    };
    const textContent = await page.getTextContent();
    const spans = [];
    textContent.items.forEach((item) => {
      const str = String(item.str || '');
      if (!str.trim()) return;
      const tx = lib.Util.transform(viewport.transform, item.transform);
      const fontHeightPx = Math.max(8, Math.hypot(tx[2], tx[3]) || Math.abs(item.height * viewport.scale) || 12);
      const fm = resolvePdfFontMeta(item.fontName || '', textContent.styles?.[item.fontName]);
      spans.push({
        str,
        leftPx: tx[4],
        topPx: tx[5] - fontHeightPx * 0.88,
        widthPx: Math.max(6, (item.width || str.length * 5) * viewport.scale),
        heightPx: Math.max(10, fontHeightPx * 1.18),
        baselinePx: tx[5],
        ptSize: Math.max(7, Math.min(48, fontHeightPx / viewport.scale)),
        bold: fm.bold,
        italic: fm.italic,
        fontName: fm.realName || item.fontName || '',
        fontFamily: fm.fam
      });
    });
    let vectorRules = [];
    try {
      if (opList && window.SmartBizPdfStreamSuppress) {
        vectorRules = window.SmartBizPdfStreamSuppress.extractVerticalRulesFromOperatorList(opList, lib.OPS, viewport.transform, 10);
      }
    } catch {}
    const grouped = pro.groupSpansIntoLines(spans, viewport.width, viewport.height, { vectorRules });
    grouped.forEach((ln) => {
      if (vectorRules.length > 0) {
        const bounds = pro.findCellHorizontalBounds(null, viewport.width, viewport.height, ln.x, ln.y, ln.w, ln.h, vectorRules);
        if (ln.cellLeft === null && bounds.cellLeft !== null) ln.cellLeft = bounds.cellLeft;
        if (ln.cellRight === null && bounds.cellRight !== null) ln.cellRight = bounds.cellRight;
      }
    });
    pdfLinesCache[origPageNum] = grouped;
    return grouped;
  }

  async function renderSidebarThumbs() {
    if (!pdfDocObj || !window.SmartBizPdfEditorUI) return;
    const container = $('pdf-page-thumbs');
    const renderUI = () => {
      window.SmartBizPdfEditorUI.renderPageSidebar(container, pdfPagesState, pdfPageNum - 1, pdfThumbCache, {
        onSelect: async (idx) => { pdfPageNum = idx + 1; await renderPdfPage(); },
        onRotate: async (idx) => {
          pdfPagesState = window.SmartBizPdfPro.rotateLogicalPage(pdfPagesState, idx, 90);
          renderSidebarThumbs();
          await renderPdfPage();
        },
        onMove: async (fromIdx, toIdx) => {
          pdfPagesState = window.SmartBizPdfPro.moveLogicalPage(pdfPagesState, fromIdx, toIdx);
          pdfPageNum = toIdx + 1;
          renderSidebarThumbs();
          await renderPdfPage();
        },
        onDelete: async (idx) => {
          if (pdfPagesState.length <= 1) return;
          const removed = pdfPagesState[idx];
          pdfPagesState = window.SmartBizPdfPro.deleteLogicalPage(pdfPagesState, idx);
          if (activeDoc && removed) {
            activeDoc.annotations = (activeDoc.annotations || []).filter((a) => a.pageUid !== removed.pageUid);
            activeDoc.shapes = (activeDoc.shapes || []).filter((s) => s.pageUid !== removed.pageUid);
            saveStore();
          }
          pdfPageNum = Math.min(pdfPageNum, pdfPagesState.length);
          renderSidebarThumbs();
          await renderPdfPage();
        }
      });
    };
    renderUI();
    // Lazy-generate missing thumbnails
    for (const lp of pdfPagesState) {
      if (lp.origPage && !pdfThumbCache[lp.origPage]) {
        try {
          const p = await pdfDocObj.getPage(lp.origPage);
          const vp = p.getViewport({ scale: 0.25 });
          const c = document.createElement('canvas');
          c.width = Math.max(40, Math.round(vp.width));
          c.height = Math.max(50, Math.round(vp.height));
          await p.render({ canvasContext: c.getContext('2d'), viewport: vp }).promise;
          pdfThumbCache[lp.origPage] = c.toDataURL('image/jpeg', 0.65);
          renderUI();
        } catch {}
      }
    }
  }

  $('btn-toggle-pages')?.addEventListener('click', () => {
    $('pdf-page-sidebar')?.classList.toggle('hidden');
  });

  $('btn-insert-blank-page')?.addEventListener('click', async () => {
    if (!pdfDocObj) return;
    pdfPagesState = window.SmartBizPdfPro.insertBlankPage(pdfPagesState, pdfPageNum - 1);
    pdfPageNum++;
    await renderSidebarThumbs();
    await renderPdfPage();
    toast('Inserted blank A4 page.');
  });

  async function loadPdfPreview(dataUrl) {
    currentPdfDataUrl = dataUrl;
    pdfThumbCache = {};
    pdfLinesCache = {};
    pdfFindMatches = [];
    pdfFindActiveIdx = -1;
    try {
      const lib = await ensurePdfJs();
      pdfDocObj = await lib.getDocument(dataUrl).promise;
      pdfPagesState = window.SmartBizPdfPro.createInitialPages(pdfDocObj.numPages);
      // Tag any legacy annotations lacking pageUid
      if (activeDoc && Array.isArray(activeDoc.annotations)) {
        activeDoc.annotations.forEach((a) => {
          if (!a.pageUid && pdfPagesState[(a.page || 1) - 1]) {
            a.pageUid = pdfPagesState[(a.page || 1) - 1].pageUid;
          }
          if (window.SmartBizPdfPro) {
            window.SmartBizPdfPro.sanitizeAnnotationColors(a);
          }
        });
        // Drop any untouched replace boxes persisted from previous sessions
        if (window.SmartBizPdfPro) {
          activeDoc.annotations = activeDoc.annotations.filter((a) => a.kind !== 'replace' || window.SmartBizPdfPro.isReplaceAnnotationModified(a));
        }
      }
      pdfPageNum = 1;
      activePdfTool = 'edit_text';
      document.querySelectorAll('.pdf-tool').forEach((b) => b.classList.toggle('active', b.dataset.pdfTool === 'edit_text'));
      syncPdfToolLayers();
      await renderPdfPage();
      renderSidebarThumbs();
    } catch {
      toast('PDF preview unavailable offline — switch to Pro Text mode or check internet.');
      setEditorMode('text');
    }
  }

  async function renderPdfPage() {
    if (!pdfDocObj) return;
    const lp = currentLogicalPage();
    if (!lp) return;
    const canvas = $('pdf-render-canvas');
    if (lp.origPage) {
      const page = await pdfDocObj.getPage(lp.origPage);
      const baseRot = (page.rotate || 0) + (lp.rotation || 0);
      const viewport = page.getViewport({ scale: 1.35, rotation: baseRot % 360 });
      canvas.width = Math.max(1, Math.floor(viewport.width));
      canvas.height = Math.max(1, Math.floor(viewport.height));
      const ctx = canvas.getContext('2d', { willReadFrequently: true });
      ctx.fillStyle = '#FFFFFF';
      ctx.fillRect(0, 0, canvas.width, canvas.height);
      await page.render({ canvasContext: ctx, viewport }).promise;
      $('pdf-page-label').textContent = `Page ${pdfPageNum} / ${pdfPagesState.length}`;
      pdfBaseFrameWidth = canvas.width;
      if (!pdfZoomAutoFitted) {
        pdfZoomAutoFitted = true;
        const fit = computeFitZoomPct();
        if (fit < 98) zoomPct = fit;
      }
      applyZoom();
      await renderPdfTextHitboxes(page, viewport, ctx, lp);
    } else {
      // Blank A4 page
      canvas.width = Math.round(595 * 1.35);
      canvas.height = Math.round(842 * 1.35);
      const ctx = canvas.getContext('2d');
      ctx.fillStyle = '#FFFFFF';
      ctx.fillRect(0, 0, canvas.width, canvas.height);
      $('pdf-text-layer').innerHTML = '';
      $('pdf-page-label').textContent = `Page ${pdfPageNum} / ${pdfPagesState.length} (Blank)`;
      pdfBaseFrameWidth = canvas.width;
      applyZoom();
    }
    syncPdfToolLayers();
    renderPdfAnnotations();
    if (window.SmartBizPdfEditorUI) {
      window.SmartBizPdfEditorUI.renderDrawLayer($('pdf-draw-layer'), activeDoc?.shapes || [], lp.pageUid, (shapeId) => {
        if (!activeDoc) return;
        activeDoc.shapes = (activeDoc.shapes || []).filter((s) => s.id !== shapeId);
        saveStore();
        renderPdfPage();
      });
    }
  }

  async function renderPdfTextHitboxes(page, viewport, ctx, logicalPage) {
    const layer = $('pdf-text-layer');
    if (!layer) return;
    layer.innerHTML = '';
    try {
      const lib = window.pdfjsLib;
      const pro = window.SmartBizPdfPro;
      let opList = null;
      try {
        if (typeof page.getOperatorList === 'function') opList = await page.getOperatorList();
      } catch {}
      const bufW = ctx.canvas.width;
      const bufH = ctx.canvas.height;
      let imgData = null;
      try { imgData = ctx.getImageData(0, 0, bufW, bufH); } catch {}
      const rgbaData = imgData ? imgData.data : null;
      const sampleW = imgData ? imgData.width : bufW;
      const sampleH = imgData ? imgData.height : bufH;

      const textContent = await page.getTextContent();
      const spans = [];
      textContent.items.forEach((item) => {
        const str = String(item.str || '');
        if (!str.trim()) return;
        const tx = lib.Util.transform(viewport.transform, item.transform);
        const fontHeightPx = Math.max(8, Math.hypot(tx[2], tx[3]) || Math.abs(item.height * viewport.scale) || 12);
        const fontKey = item.fontName || '';
        const fam = String(textContent.styles?.[fontKey]?.fontFamily || '');
        let realName = '';
        let weight = null;
        let flags = null;
        try {
          if (page.commonObjs && typeof page.commonObjs.has === 'function' && page.commonObjs.has(fontKey)) {
            const fo = page.commonObjs.get(fontKey);
            if (fo) {
              realName = String(fo.name || fo.fallbackName || '');
              if (fo.fontWeight || fo.weight) weight = fo.fontWeight || fo.weight;
              flags = { bold: Boolean(fo.bold), forceBold: Boolean(fo.forceBold), black: Boolean(fo.black), italic: Boolean(fo.italic) };
            }
          }
        } catch {}
        const leftPx = tx[4];
        const topPx = tx[5] - fontHeightPx * 0.88;
        const widthPx = Math.max(6, (item.width || str.length * 5) * viewport.scale);
        const heightPx = Math.max(10, fontHeightPx * 1.18);
        let isBold = pro.detectBoldFromFontMeta
          ? pro.detectBoldFromFontMeta(fontKey, realName, fam, weight, flags)
          : /bold|black|heavy|semibold|demi/i.test(realName || fam || fontKey);
        if (!isBold && rgbaData && pro.hasExplicitFontWeight && pro.detectBoldFromPixels &&
            !pro.hasExplicitFontWeight(fontKey, realName, fam, weight, flags)) {
          isBold = pro.detectBoldFromPixels(rgbaData, sampleW, sampleH, leftPx / bufW, topPx / bufH, widthPx / bufW, heightPx / bufH);
        }
        const isItalic = pro.detectItalicFromFontMeta
          ? pro.detectItalicFromFontMeta(fontKey, realName, fam, flags)
          : /italic|oblique/i.test(realName || fam || fontKey);
        spans.push({
          str,
          leftPx,
          topPx,
          widthPx,
          heightPx,
          baselinePx: tx[5],
          ptSize: Math.max(7, Math.min(48, fontHeightPx / viewport.scale)),
          bold: isBold,
          italic: isItalic,
          fontName: realName || fontKey,
          fontFamily: fam
        });
      });

      let vectorRules = [];
      try {
        if (opList && window.SmartBizPdfStreamSuppress) {
          vectorRules = window.SmartBizPdfStreamSuppress.extractVerticalRulesFromOperatorList(opList, lib.OPS, viewport.transform, 10);
        }
      } catch {}

      const lines = pro.groupSpansIntoLines(
        spans,
        bufW,
        bufH,
        { rgbaData, width: sampleW, height: sampleH, vectorRules }
      );

      lines.forEach((ln) => {
        if (rgbaData || vectorRules.length > 0) {
          const bounds = pro.findCellHorizontalBounds(rgbaData, sampleW, sampleH, ln.x, ln.y, ln.w, ln.h, vectorRules);
          if (ln.cellLeft === null && bounds.cellLeft !== null) ln.cellLeft = bounds.cellLeft;
          if (ln.cellRight === null && bounds.cellRight !== null) ln.cellRight = bounds.cellRight;
        }
        const bgHex = rgbaData
          ? pro.sampleMedianBackgroundHex(rgbaData, sampleW, sampleH, ln.x, ln.y, ln.w, ln.h)
          : '#FFFFFF';
        const inkHex = rgbaData
          ? pro.sampleTextInkHex(rgbaData, sampleW, sampleH, ln.x, ln.y, ln.w, ln.h, bgHex)
          : '#111827';
        ln.bgColor = bgHex;
        ln.inkColor = inkHex;

        const hit = document.createElement('button');
        hit.type = 'button';
        hit.className = 'pdf-text-hit';
        hit.title = `Click to edit line: ${ln.text.slice(0, 60)}`;
        hit.style.left = (ln.x * 100) + '%';
        hit.style.top = (ln.y * 100) + '%';
        hit.style.width = (ln.w * 100) + '%';
        hit.style.height = (ln.h * 100) + '%';

        const openLineEditor = (e) => {
          e.stopPropagation();
          if (activePdfTool !== 'edit_text' || !activeDoc) return;
          activeDoc.annotations = activeDoc.annotations || [];
          cleanupUntouchedReplaceAnns(null);
          const existing = activeDoc.annotations.find(
            (a) => (a.pageUid ? a.pageUid === logicalPage.pageUid : a.page === pdfPageNum) &&
              a.kind === 'replace' && Math.abs(a.x - ln.x) < 0.01 && Math.abs(a.y - ln.y) < 0.01
          );
          if (existing) {
            pro.sanitizeAnnotationColors(existing);
            selectedPdfAnnId = existing.id;
            pendingFocusAnnId = existing.id;
            syncRibbonToSelectedPdfAnn(existing);
            renderPdfAnnotations();
            return;
          }
          const annId = uid();
          const detectedFont = ln.fontFamily || 'Helvetica, Arial, sans-serif';
          const newAnn = {
            id: annId,
            page: pdfPageNum,
            pageUid: logicalPage.pageUid,
            kind: 'replace',
            x: ln.x,
            y: ln.y,
            w: ln.w,
            h: ln.h,
            cellLeft: typeof ln.cellLeft === 'number' ? ln.cellLeft : null,
            cellRight: typeof ln.cellRight === 'number' ? ln.cellRight : null,
            text: ln.text,
            origText: ln.text,
            color: inkHex,
            origColor: inkHex,
            bgColor: bgHex,
            size: ln.size,
            origSize: ln.size,
            bold: ln.bold,
            origBold: ln.bold,
            italic: ln.italic,
            origItalic: ln.italic,
            underline: false,
            origUnderline: false,
            font: detectedFont,
            origFont: detectedFont
          };
          activeDoc.annotations.push(newAnn);
          selectedPdfAnnId = annId;
          pendingFocusAnnId = annId;
          syncRibbonToSelectedPdfAnn(newAnn);
          renderPdfAnnotations();
        };
        hit.addEventListener('click', openLineEditor);
        hit.addEventListener('dblclick', openLineEditor);
        layer.appendChild(hit);
      });
      if (logicalPage.origPage && (!logicalPage.rotation || logicalPage.rotation === 0)) {
        pdfLinesCache[logicalPage.origPage] = lines;
      }
    } catch {
      // Ignore if scanned PDF has no embedded text layer
    }
  }

  $('pdf-prev').addEventListener('click', () => {
    if (pdfDocObj && pdfPageNum > 1) { pdfPageNum--; renderPdfPage(); renderSidebarThumbs(); }
  });
  $('pdf-next').addEventListener('click', () => {
    if (pdfDocObj && pdfPageNum < pdfPagesState.length) { pdfPageNum++; renderPdfPage(); renderSidebarThumbs(); }
  });

  $('pdf-image-input')?.addEventListener('change', (e) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file || !activeDoc) return;
    const reader = new FileReader();
    reader.onload = () => {
      pendingImageSrc = String(reader.result || '');
      activePdfTool = 'image';
      document.querySelectorAll('.pdf-tool').forEach((b) => b.classList.toggle('active', b.dataset.pdfTool === 'image'));
      syncPdfToolLayers();
      $('pdf-hint').textContent = 'Click anywhere on the PDF page to drop your image!';
      toast('Image loaded — click the page to place it.');
    };
    reader.readAsDataURL(file);
  });

  document.querySelectorAll('.pdf-tool').forEach((btn) => {
    btn.addEventListener('click', () => {
      const tool = btn.dataset.pdfTool;
      if (!tool) return;
      if (tool === 'image') {
        $('pdf-image-input')?.click();
        return;
      }
      document.querySelectorAll('.pdf-tool').forEach((b) => b.classList.remove('active'));
      btn.classList.add('active');
      activePdfTool = tool;
      syncPdfToolLayers();
      const hints = {
        edit_text: 'Click or double-click any line to edit with auto background match!',
        select: 'Drag any text box, image, or form field to reposition.',
        text: 'Click anywhere on the PDF page to add new text.',
        whiteout: 'Click on the PDF page to place a whiteout cover block.',
        highlight: 'Click on the PDF page to place a highlight strip.',
        form_text: 'Click to place a real fillable PDF text field (double-click to rename).',
        form_checkbox: 'Click to place a real PDF checkbox (double-click to rename).',
        form_radio: 'Click to place a real PDF radio button (double-click to rename).',
        draw_pencil: 'Draw freehand on the page. Click any stroke to remove.',
        shape_rect: 'Drag on the page to draw a rectangle.',
        shape_ellipse: 'Drag on the page to draw an oval/ellipse.',
        shape_line: 'Drag on the page to draw a straight line.'
      };
      $('pdf-hint').textContent = hints[activePdfTool] || '';
    });
  });

  // Freehand Pencil & Shapes SVG drawing gestures
  const drawLayerEl = $('pdf-draw-layer');
  drawLayerEl?.addEventListener('pointerdown', (e) => {
    if (!isDrawOrShapeTool(activePdfTool) || !activeDoc) return;
    const lp = currentLogicalPage();
    if (!lp) return;
    e.preventDefault();
    const rect = drawLayerEl.getBoundingClientRect();
    const norm = (ev) => ({
      x: Math.max(0, Math.min(1, (ev.clientX - rect.left) / rect.width)),
      y: Math.max(0, Math.min(1, (ev.clientY - rect.top) / rect.height))
    });
    const start = norm(e);
    const color = $('pdf-draw-color')?.value || '#047857';
    const width = Number($('pdf-draw-width')?.value) || 3;
    activeDrawDraft = {
      id: uid(),
      pageUid: lp.pageUid,
      kind: activePdfTool,
      color,
      width,
      x1: start.x, y1: start.y, x2: start.x, y2: start.y,
      points: [start]
    };
    activeDoc.shapes = activeDoc.shapes || [];
    activeDoc.shapes.push(activeDrawDraft);

    const onMove = (me) => {
      if (!activeDrawDraft) return;
      const pt = norm(me);
      if (activeDrawDraft.kind === 'draw_pencil') {
        activeDrawDraft.points.push(pt);
      } else {
        activeDrawDraft.x2 = pt.x;
        activeDrawDraft.y2 = pt.y;
      }
      window.SmartBizPdfEditorUI.renderDrawLayer(drawLayerEl, activeDoc.shapes, lp.pageUid, null);
    };
    const onUp = () => {
      window.removeEventListener('pointermove', onMove);
      window.removeEventListener('pointerup', onUp);
      activeDrawDraft = null;
      saveStore();
      window.SmartBizPdfEditorUI.renderDrawLayer(drawLayerEl, activeDoc.shapes, lp.pageUid, (shapeId) => {
        activeDoc.shapes = (activeDoc.shapes || []).filter((s) => s.id !== shapeId);
        saveStore();
        renderPdfPage();
      });
    };
    window.addEventListener('pointermove', onMove);
    window.addEventListener('pointerup', onUp);
  });

  $('pdf-text-layer')?.addEventListener('click', (e) => {
    if (e.target !== $('pdf-text-layer') || !selectedPdfAnnId) return;
    cleanupUntouchedReplaceAnns(null);
    selectedPdfAnnId = null;
    restoreRibbonSnapshot();
    renderPdfAnnotations();
  });

  $('pdf-overlay-layer').addEventListener('click', (e) => {
    if (e.target !== $('pdf-overlay-layer') || !activeDoc) return;
    if (!isPlacementTool(activePdfTool)) {
      if (selectedPdfAnnId) {
        cleanupUntouchedReplaceAnns(null);
        selectedPdfAnnId = null;
        restoreRibbonSnapshot();
        renderPdfAnnotations();
      }
      return;
    }
    const lp = currentLogicalPage();
    if (!lp) return;
    const rect = $('pdf-overlay-layer').getBoundingClientRect();
    const x = Math.max(0, Math.min(0.85, (e.clientX - rect.left) / rect.width));
    const y = Math.max(0, Math.min(0.9, (e.clientY - rect.top) / rect.height));
    activeDoc.annotations = activeDoc.annotations || [];
    if (activePdfTool === 'text') {
      const annId = uid();
      activeDoc.annotations.push({
        id: annId, page: pdfPageNum, pageUid: lp.pageUid, kind: 'text', x, y,
        text: 'Edit text here',
        color: $('ctrl-fg-color').value,
        size: Number($('ctrl-size').value) || 13,
        font: $('ctrl-font').value
      });
      pendingFocusAnnId = annId;
      selectedPdfAnnId = annId;
    } else if (activePdfTool === 'image' && pendingImageSrc) {
      const annId = uid();
      activeDoc.annotations.push({
        id: annId, page: pdfPageNum, pageUid: lp.pageUid, kind: 'image',
        x, y, w: 0.24, h: 0.16, rotation: 0, src: pendingImageSrc
      });
      pendingImageSrc = null;
      selectedPdfAnnId = annId;
    } else if (activePdfTool === 'form_text' || activePdfTool === 'form_checkbox' || activePdfTool === 'form_radio') {
      const count = activeDoc.annotations.filter((a) => a.kind === activePdfTool).length + 1;
      const annId = uid();
      activeDoc.annotations.push({
        id: annId, page: pdfPageNum, pageUid: lp.pageUid, kind: activePdfTool,
        x, y,
        w: activePdfTool === 'form_text' ? 0.28 : 0.15,
        h: activePdfTool === 'form_text' ? 0.042 : 0.032,
        fieldName: activePdfTool === 'form_text' ? `field_${count}` : activePdfTool === 'form_checkbox' ? `check_${count}` : `choice_${count}`,
        label: activePdfTool === 'form_checkbox' ? `Check ${count}` : `Choice ${count}`,
        groupName: 'radio_group_1',
        value: '',
        checked: false
      });
      selectedPdfAnnId = annId;
    } else {
      activeDoc.annotations.push({
        id: uid(), page: pdfPageNum, pageUid: lp.pageUid, kind: activePdfTool,
        x, y, w: 0.28, h: activePdfTool === 'highlight' ? 0.036 : 0.05
      });
    }
    saveStore();
    renderPdfAnnotations();
    activePdfTool = 'select';
    syncPdfToolLayers();
    document.querySelectorAll('.pdf-tool').forEach((b) => b.classList.toggle('active', b.dataset.pdfTool === 'select'));
  });

  function renderPdfAnnotations() {
    const layer = $('pdf-overlay-layer');
    layer.innerHTML = '';
    if (!activeDoc || !activeDoc.annotations) return;
    const lp = currentLogicalPage();
    const scaleFactor = 1.35;

    // Highlight active Find & Replace match if on this page
    if (pdfFindActiveIdx >= 0 && pdfFindMatches[pdfFindActiveIdx]) {
      const m = pdfFindMatches[pdfFindActiveIdx];
      if (lp && m.pageUid === lp.pageUid) {
        const hl = document.createElement('div');
        hl.className = 'pdf-find-highlight';
        hl.style.left = (m.line.x * 100) + '%';
        hl.style.top = (m.line.y * 100) + '%';
        hl.style.width = (m.line.w * 100) + '%';
        hl.style.height = (m.line.h * 100) + '%';
        layer.appendChild(hl);
      }
    }

    const pageAnns = activeDoc.annotations.filter((a) =>
      lp && a.pageUid ? a.pageUid === lp.pageUid : a.page === pdfPageNum
    );
    pageAnns.forEach((ann) => {
      if (ann.kind === 'image' && window.SmartBizPdfEditorUI) {
        window.SmartBizPdfEditorUI.attachImageWidget(layer, ann, selectedPdfAnnId === ann.id, {
          onSelect: (id) => { selectedPdfAnnId = id; renderPdfAnnotations(); },
          onDelete: (id) => {
            if (selectedPdfAnnId === id) selectedPdfAnnId = null;
            activeDoc.annotations = activeDoc.annotations.filter((x) => x.id !== id);
            saveStore(); renderPdfAnnotations();
          },
          onChange: () => saveStore()
        });
        return;
      }
      if ((ann.kind === 'form_text' || ann.kind === 'form_checkbox' || ann.kind === 'form_radio') && window.SmartBizPdfEditorUI) {
        window.SmartBizPdfEditorUI.attachFormWidget(layer, ann, selectedPdfAnnId === ann.id, {
          onSelect: (id) => { selectedPdfAnnId = id; renderPdfAnnotations(); },
          onDelete: (id) => {
            if (selectedPdfAnnId === id) selectedPdfAnnId = null;
            activeDoc.annotations = activeDoc.annotations.filter((x) => x.id !== id);
            saveStore(); renderPdfAnnotations();
          },
          onChange: () => saveStore(),
          onRerender: () => { saveStore(); renderPdfAnnotations(); }
        });
        return;
      }
      let el;
      let textEl = null;
      const isText = ann.kind === 'text' || ann.kind === 'replace';
      if (isText) {
        if (window.SmartBizPdfPro) window.SmartBizPdfPro.sanitizeAnnotationColors(ann);
        el = document.createElement('div');
        el.className = 'pdf-ann-box' + (ann.kind === 'replace' ? ' is-replace' : '');
        if (ann.kind === 'replace' && ann.bgColor) el.style.background = ann.bgColor;
        el.style.left = (ann.x * 100) + '%';
        el.style.top = (ann.y * 100) + '%';
        if (ann.kind === 'replace') {
          if (ann.w) el.style.minWidth = (ann.w * 100) + '%';
          if (ann.h) el.style.height = (ann.h * 100) + '%';
          if (typeof ann.cellRight === 'number' && ann.cellRight > ann.x) {
            el.style.maxWidth = Math.max(1.2, (ann.cellRight - ann.x) * 100) + '%';
            el.classList.add('has-cell-right');
          }
        }
        el.dataset.ptSize = String(ann.size || 12);
        el.style.color = ann.color || '#111827';
        el.style.fontSize = Math.max(6, (ann.size || 12) * scaleFactor * (zoomPct / 100)) + 'px';
        el.style.fontWeight = ann.bold ? '700' : '400';
        el.style.fontStyle = ann.italic ? 'italic' : 'normal';
        el.style.textDecoration = ann.underline ? 'underline' : 'none';
        el.style.fontFamily = ann.font || 'Helvetica, Arial, sans-serif';
        if (selectedPdfAnnId === ann.id) el.classList.add('is-selected');

        // Dedicated inner editable span — toolbar buttons & × live OUTSIDE so they can never leak into text!
        textEl = document.createElement('span');
        textEl.className = 'pdf-ann-text';
        textEl.contentEditable = 'true';
        textEl.spellcheck = false;
        textEl.textContent = ann.text;
        textEl.addEventListener('input', () => {
          ann.text = textEl.textContent || '';
          saveStore();
        });
        textEl.addEventListener('keydown', (ev) => {
          if (ann.kind === 'replace' && ev.key === 'Enter') {
            ev.preventDefault();
            textEl.blur();
          } else if (ev.key === 'Escape') {
            ev.preventDefault();
            if (ann.kind === 'replace' && !window.SmartBizPdfPro.isReplaceAnnotationModified(ann)) {
              activeDoc.annotations = activeDoc.annotations.filter((x) => x.id !== ann.id);
              selectedPdfAnnId = null;
              restoreRibbonSnapshot();
              saveStore();
              renderPdfAnnotations();
            } else {
              textEl.blur();
            }
          }
        });
        textEl.addEventListener('blur', () => {
          // Wait briefly so toolbar clicks (B/I/A-/A+/color) don't discard mid-interaction
          setTimeout(() => {
            if (!activeDoc || !window.SmartBizPdfPro) return;
            const active = document.activeElement;
            if (active && (el.contains(active) || active.closest?.('.ribbon, .pdf-mini-bar, .find-panel'))) return;
            if (ann.kind === 'replace' && !window.SmartBizPdfPro.isReplaceAnnotationModified(ann)) {
              activeDoc.annotations = activeDoc.annotations.filter((x) => x.id !== ann.id);
              if (selectedPdfAnnId === ann.id) {
                selectedPdfAnnId = null;
                restoreRibbonSnapshot();
              }
              saveStore();
              renderPdfAnnotations();
            }
          }, 180);
        });
        el.appendChild(textEl);

        const selectBox = (ev) => {
          ev.stopPropagation();
          if (selectedPdfAnnId !== ann.id) {
            cleanupUntouchedReplaceAnns(ann.id);
            selectedPdfAnnId = ann.id;
            syncRibbonToSelectedPdfAnn(ann);
            renderPdfAnnotations();
          }
        };
        el.addEventListener('click', selectBox);
        el.addEventListener('dblclick', (ev) => {
          ev.stopPropagation();
          cleanupUntouchedReplaceAnns(ann.id);
          selectedPdfAnnId = ann.id;
          pendingFocusAnnId = ann.id;
          syncRibbonToSelectedPdfAnn(ann);
          renderPdfAnnotations();
        });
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
      del.title = ann.kind === 'replace' ? 'Revert to original PDF text' : 'Delete';
      del.textContent = '×';
      del.contentEditable = 'false';
      del.addEventListener('click', (ev) => {
        ev.stopPropagation();
        if (selectedPdfAnnId === ann.id) {
          selectedPdfAnnId = null;
          restoreRibbonSnapshot();
        }
        activeDoc.annotations = activeDoc.annotations.filter((x) => x.id !== ann.id);
        saveStore();
        renderPdfAnnotations();
      });
      el.appendChild(del);

      if (isText && selectedPdfAnnId === ann.id) {
        const bar = document.createElement('div');
        bar.className = 'pdf-mini-bar' + (ann.y > 0.78 ? ' flip-up' : '') + (ann.x > 0.52 ? ' align-right' : '');
        bar.contentEditable = 'false';
        bar.addEventListener('pointerdown', (ev) => ev.stopPropagation());
        bar.addEventListener('click', (ev) => ev.stopPropagation());

        const mkBtn = (label, title, active, onClick) => {
          const b = document.createElement('button');
          b.type = 'button';
          b.textContent = label;
          b.title = title;
          if (active) b.classList.add('active');
          b.addEventListener('click', (ev) => { ev.stopPropagation(); onClick(); });
          return b;
        };
        bar.appendChild(mkBtn('B', 'Bold', Boolean(ann.bold), () => { ann.bold = !ann.bold; saveStore(); renderPdfAnnotations(); }));
        bar.appendChild(mkBtn('I', 'Italic', Boolean(ann.italic), () => { ann.italic = !ann.italic; saveStore(); renderPdfAnnotations(); }));
        bar.appendChild(mkBtn('A−', 'Smaller text', false, () => {
          ann.size = Math.max(7, Math.round((Number(ann.size) || 12) - 1));
          syncRibbonToSelectedPdfAnn(ann);
          saveStore();
          renderPdfAnnotations();
        }));
        bar.appendChild(mkBtn('A+', 'Larger text', false, () => {
          ann.size = Math.min(48, Math.round((Number(ann.size) || 12) + 1));
          syncRibbonToSelectedPdfAnn(ann);
          saveStore();
          renderPdfAnnotations();
        }));
        const colorInp = document.createElement('input');
        colorInp.type = 'color';
        colorInp.title = 'Text color';
        colorInp.value = window.SmartBizPdfPro ? window.SmartBizPdfPro.normalizeHexColor(ann.color, '#111827') : (ann.color || '#111827');
        colorInp.addEventListener('input', (ev) => {
          ann.color = ev.target.value;
          el.style.color = ann.color;
          $('ctrl-fg-color').value = ann.color;
          $('fg-swatch-bar').style.background = ann.color;
          saveStore();
        });
        bar.appendChild(colorInp);
        const sep = document.createElement('span');
        sep.className = 'mini-sep';
        bar.appendChild(sep);
        bar.appendChild(mkBtn('Revert', ann.kind === 'replace' ? 'Revert to original text' : 'Delete box', false, () => {
          selectedPdfAnnId = null;
          restoreRibbonSnapshot();
          activeDoc.annotations = activeDoc.annotations.filter((x) => x.id !== ann.id);
          saveStore();
          renderPdfAnnotations();
        }));
        el.appendChild(bar);
      }

      el.addEventListener('pointerdown', (ev) => {
        if (ev.target === del || ev.target.closest?.('.pdf-mini-bar')) return;
        if (isText && (activePdfTool === 'edit_text' || ev.target === textEl || document.activeElement === textEl)) return;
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

      if (pendingFocusAnnId === ann.id && textEl) {
        pendingFocusAnnId = null;
        setTimeout(() => {
          textEl.focus();
          try {
            const range = document.createRange();
            range.selectNodeContents(textEl);
            const sel = window.getSelection();
            sel.removeAllRanges();
            sel.addRange(range);
          } catch {}
        }, 10);
      }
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

  // Mobile Bottom Navigation Bar
  const mnavHome = $('mnav-home');
  const mnavTools = $('mnav-tools');
  const mnavGuide = $('mnav-guide');
  const mnavUpload = $('mnav-upload');
  if (mnavHome) mnavHome.addEventListener('click', () => {
    const overlay = $('all-tools-overlay');
    if (overlay) overlay.classList.add('hidden');
    openDashboard();
  });
  if (mnavTools) mnavTools.addEventListener('click', () => {
    const btn = $('btn-all-tools');
    if (btn) btn.click();
  });
  if (mnavGuide) mnavGuide.addEventListener('click', () => {
    const overlay = $('all-tools-overlay');
    if (overlay) overlay.classList.add('hidden');
    const btn = $('btn-open-guide');
    if (btn) btn.click();
  });
  if (mnavUpload) mnavUpload.addEventListener('click', () => {
    const overlay = $('all-tools-overlay');
    if (overlay) overlay.classList.add('hidden');
    triggerImport();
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

  function loadScriptOnce(src) {
    return new Promise((resolve, reject) => {
      const s = document.createElement('script');
      s.src = src;
      s.async = true;
      s.onload = () => resolve();
      s.onerror = () => reject(new Error('Failed to load ' + src));
      document.head.appendChild(s);
    });
  }

  function hexToRgbNorm(hex) {
    const h = String(hex || '#111827').replace('#', '');
    if (h.length !== 6) return [0.07, 0.09, 0.15];
    return [
      parseInt(h.slice(0, 2), 16) / 255,
      parseInt(h.slice(2, 4), 16) / 255,
      parseInt(h.slice(4, 6), 16) / 255
    ];
  }

  $('exp-pdf').addEventListener('click', async () => {
    $('modal-download').classList.add('hidden');
    setEditorFlowStep('edit');
    if (editorMode === 'pdf' && currentPdfDataUrl && activeDoc) {
      try {
        cleanupUntouchedReplaceAnns(null);
        const cleanAnns = (activeDoc.annotations || []).filter(
          (a) => a.kind !== 'replace' || !window.SmartBizPdfPro || window.SmartBizPdfPro.isReplaceAnnotationModified(a)
        ).map((a) => (window.SmartBizPdfPro ? window.SmartBizPdfPro.sanitizeAnnotationColors(a) : a));
        toast('Baking edits, images, shapes & fillable forms into PDF…');
        if (!window.PDFLib) await loadScriptOnce('https://cdn.jsdelivr.net/npm/pdf-lib@1.17.1/dist/pdf-lib.min.js');
        const outBytes = await window.SmartBizPdfEditorUI.exportSejdaPdfBytes(
          currentPdfDataUrl,
          pdfPagesState,
          cleanAnns,
          activeDoc.shapes || []
        );
        const name = cleanBaseName() + '_edited.pdf';
        triggerDownload(name, outBytes, 'application/pdf');
        toast(`Saved edited PDF: ${name} (${formatBytes(outBytes.byteLength)})`);
        return;
      } catch (err) {
        toast('Could not bake edits directly — opening Print to PDF.');
      }
    }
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
      ['modal-download', 'modal-upgrade', 'modal-signature', 'all-tools-overlay', 'clean-wm-modal'].forEach((id) => {
        const el = $(id);
        if (el) el.classList.add('hidden');
      });
    }
  });

  // In-Editor Remove Watermark Modal (with live Before/After preview + Restore Original)
  (function bindEditorCleanWm() {
    const btnOpen = $('btn-clean-wm');
    const modal = $('clean-wm-modal');
    if (!btnOpen || !modal) return;
    let wmBackupDataUrl = null;
    let wmPreviewTimer = null;

    const dataUrlToBytes = (dataUrl) => {
      const b64 = String(dataUrl || '').split(',')[1] || '';
      const bin = atob(b64);
      const out = new Uint8Array(bin.length);
      for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
      return out;
    };
    const bytesToDataUrl = (bytes) => new Promise((resolve) => {
      const blob = new Blob([bytes], { type: 'application/pdf' });
      const reader = new FileReader();
      reader.onload = () => resolve(String(reader.result || ''));
      reader.readAsDataURL(blob);
    });

    const loadScriptOnce = (src) => new Promise((resolve, reject) => {
      const exists = Array.from(document.scripts).find((s) => s.src && s.src.includes(src));
      if (exists) return resolve();
      const el = document.createElement('script');
      el.src = src;
      el.onload = resolve;
      el.onerror = () => reject(new Error('Could not load PDF engine.'));
      document.head.appendChild(el);
    });

    const ensureEditorPdfLib = async () => {
      if (!window.PDFLib) await loadScriptOnce('https://cdn.jsdelivr.net/npm/pdf-lib@1.17.1/dist/pdf-lib.min.js');
      return window.PDFLib;
    };

    const runModalPreview = async () => {
      const srcUrl = currentPdfDataUrl || activeDoc?.pdfData;
      if (!srcUrl || !window.SmartBizWatermarkRemover || !window.pdfjsLib) return;
      const bCan = $('ed-wm-before-canvas');
      const aCan = $('ed-wm-after-canvas');
      const st = $('ed-wm-status');
      const mode = $('ed-wm-mode')?.value || 'auto';
      const sensitivity = Number($('ed-wm-sens')?.value ?? 55);
      const targetText = $('ed-wm-text')?.value || '';
      try {
        if (st) { st.textContent = 'Generating live Before / After preview…'; st.classList.remove('hidden'); }
        const origBytes = dataUrlToBytes(srcUrl);
        const origDoc = await window.pdfjsLib.getDocument({ data: origBytes.slice() }).promise;
        const pIdx = Math.max(1, Math.min(origDoc.numPages, currentLogicalPage()?.origPage || 1));
        const origPage = await origDoc.getPage(pIdx);
        const vp = origPage.getViewport({ scale: 0.9 });
        bCan.width = Math.max(1, Math.floor(vp.width));
        bCan.height = Math.max(1, Math.floor(vp.height));
        const bCtx = bCan.getContext('2d', { willReadFrequently: true });
        bCtx.fillStyle = '#FFFFFF';
        bCtx.fillRect(0, 0, bCan.width, bCan.height);
        await origPage.render({ canvasContext: bCtx, viewport: vp }).promise;

        const PDFLib = await ensureEditorPdfLib();
        const res = await window.SmartBizWatermarkRemover.removeWatermarksFromPdfBytes(
          origBytes,
          { mode, sensitivity, targetText },
          { PDFLib, pdfjsLib: window.pdfjsLib }
        );
        const cleanDoc = await window.pdfjsLib.getDocument({ data: res.bytes.slice() }).promise;
        const cleanPage = await cleanDoc.getPage(Math.min(cleanDoc.numPages, pIdx));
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
            ? `Found & cleaned ${s.totalRemoved} watermark item${s.totalRemoved === 1 ? '' : 's'} (text & borders untouched).`
            : 'No vector watermarks found — try Deep Clean for Scans or higher Strength.';
          st.classList.remove('hidden');
        }
      } catch (err) {
        if (st) { st.textContent = `Preview note: ${err?.message || 'Ready to clean.'}`; st.classList.remove('hidden'); }
      }
    };

    const schedulePreview = () => {
      clearTimeout(wmPreviewTimer);
      wmPreviewTimer = setTimeout(runModalPreview, 220);
    };

    const closeModal = () => modal.classList.add('hidden');
    btnOpen.addEventListener('click', () => {
      const srcUrl = currentPdfDataUrl || activeDoc?.pdfData;
      if (!srcUrl) { toast('Open a PDF first.'); return; }
      $('clean-wm-revert')?.classList.toggle('hidden', !wmBackupDataUrl);
      modal.classList.remove('hidden');
      schedulePreview();
    });
    $('clean-wm-close')?.addEventListener('click', closeModal);
    $('clean-wm-cancel')?.addEventListener('click', closeModal);
    modal.addEventListener('click', (e) => { if (e.target === modal) closeModal(); });
    $('ed-wm-mode')?.addEventListener('change', schedulePreview);
    $('ed-wm-sens')?.addEventListener('input', (e) => {
      if ($('ed-wm-sens-val')) $('ed-wm-sens-val').textContent = `${e.target.value}%`;
      schedulePreview();
    });
    $('ed-wm-text')?.addEventListener('input', schedulePreview);

    $('clean-wm-revert')?.addEventListener('click', async () => {
      if (!wmBackupDataUrl) return;
      currentPdfDataUrl = wmBackupDataUrl;
      if (activeDoc) { activeDoc.pdfData = wmBackupDataUrl; saveStore(); }
      wmBackupDataUrl = null;
      pdfLinesCache = {};
      await loadPdfPreview(currentPdfDataUrl);
      closeModal();
      toast('Original PDF restored.');
    });

    $('clean-wm-apply')?.addEventListener('click', async () => {
      const srcUrl = currentPdfDataUrl || activeDoc?.pdfData;
      if (!srcUrl || !window.SmartBizWatermarkRemover) return;
      const applyBtn = $('clean-wm-apply');
      applyBtn.disabled = true;
      applyBtn.textContent = 'Cleaning…';
      try {
        if (!wmBackupDataUrl) wmBackupDataUrl = srcUrl;
        const origBytes = dataUrlToBytes(srcUrl);
        const PDFLib = await ensureEditorPdfLib();
        const mode = $('ed-wm-mode')?.value || 'auto';
        const sensitivity = Number($('ed-wm-sens')?.value ?? 55);
        const targetText = $('ed-wm-text')?.value || '';
        const res = await window.SmartBizWatermarkRemover.removeWatermarksFromPdfBytes(
          origBytes,
          { mode, sensitivity, targetText },
          { PDFLib, pdfjsLib: window.pdfjsLib }
        );
        const cleanDataUrl = await bytesToDataUrl(res.bytes);
        currentPdfDataUrl = cleanDataUrl;
        if (activeDoc) { activeDoc.pdfData = cleanDataUrl; saveStore(); }
        pdfLinesCache = {};
        await loadPdfPreview(currentPdfDataUrl);
        closeModal();
        toast(res.stats.totalRemoved > 0
          ? `Removed ${res.stats.totalRemoved} watermark item${res.stats.totalRemoved === 1 ? '' : 's'} cleanly!`
          : 'PDF checked — no watermarks needed removal.');
      } catch (err) {
        toast(`Clean failed safely: ${err?.message || 'Original kept.'}`);
      } finally {
        applyBtn.disabled = false;
        applyBtn.textContent = 'Clean & Apply';
      }
    });
  })();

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

import { ashtpadis, fetchJson, plain } from './corpus.js';

const $ = selector => document.querySelector(selector);
const main = $('#main');
const header = $('#header');
const nav = $('#nav');
const dialog = $('#dialog');
const form = $('#dialog-form');
const storageKey = 'bani-for-all-v1';
const prefersDark = matchMedia('(prefers-color-scheme: dark)');
const settingsDefaults = {
  theme: 'system', black: false, appSize: '100', size: 36, weight: 450, spacing: 1.4,
  vishraam: false, ink: 'standard', speed: 15, mode: 'guru', sound: true,
};

let saved;
try { saved = JSON.parse(localStorage.getItem(storageKey)); } catch { saved = null; }
const state = {
  folders: [{ id: 'favorites', name: 'Favorites', color: 'violet' }],
  bookmarks: [], recent: [], daily: [], sehaj: [], counters: [], ashtpadi: 1,
  maala: { beads: 0, round: 1 }, ...saved,
  settings: { ...settingsDefaults, ...saved?.settings },
};
let toastTimer;
function notify(message) {
  const toast = $('#toast');
  toast.textContent = message;
  toast.hidden = false;
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => { toast.hidden = true; }, 3000);
}

function save() {
  try {
    localStorage.setItem(storageKey, JSON.stringify(state));
  } catch {
    notify('Device storage is unavailable. Changes are kept for this session.');
  }
}

function applySettings() {
  const root = document.documentElement;
  const settings = state.settings;
  const dark = settings.theme === 'dark' || (settings.theme === 'system' && prefersDark.matches);
  root.dataset.theme = dark ? 'dark' : 'light';
  root.dataset.dark = dark && settings.black ? 'black' : '';
  root.style.fontSize = `${settings.appSize}%`;
  root.style.setProperty('--reader-size', `${settings.size / 16}rem`);
  root.style.setProperty('--reader-weight', settings.weight);
  root.style.setProperty('--reader-spacing', settings.spacing);
  const ink = { standard: 'var(--ink)', soft: 'var(--muted)', tinted: 'var(--accent)' };
  root.style.setProperty('--reader-ink', ink[settings.ink]);
  $('meta[name="theme-color"]').content = dark ? (settings.black ? '#000000' : '#181421') : '#f5f2fb';
}
applySettings();
prefersDark.addEventListener('change', applySettings);

const paths = {
  home: '<path d="m3 11 9-8 9 8v9a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z"/>',
  search: '<circle cx="10.5" cy="10.5" r="6.5"/><path d="m16 16 4 4"/>',
  bookmark: '<path d="M6 4h12v17l-6-4-6 4z"/>',
  track: '<path d="M4 20h16M7 16v-4m5 4V8m5 8V4"/>',
  settings: '<path d="M4 7h16M4 17h16"/><circle cx="9" cy="7" r="2.5" fill="var(--soft)"/><circle cx="15" cy="17" r="2.5" fill="var(--soft)"/>',
  book: '<path d="M12 6v14m0-14c-3-2-6-3-9-2v14c3-1 6 0 9 2 3-2 6-3 9-2V4c-3-1-6 0-9 2Z"/>',
  library: '<path d="M4 5h4v14H4zm4 0h4v14H8zm6 1 4-1 3 13-4 1z"/>',
  chevron: '<path d="m9 6 6 6-6 6"/>',
  back: '<path d="m15 6-6 6 6 6"/>',
  close: '<path d="m6 6 12 12M18 6 6 18"/>',
  plus: '<path d="M12 5v14M5 12h14"/>',
  minus: '<path d="M5 12h14"/>',
  dots: '<circle cx="5" cy="12" r="1"/><circle cx="12" cy="12" r="1"/><circle cx="19" cy="12" r="1"/>',
  folder: '<path d="M3 19V5h7l2 3h9v11z"/>',
  play: '<path d="m8 5 12 7-12 7z"/>',
  pause: '<path d="M9 5v14m6-14v14"/>',
  maala: '<circle cx="12" cy="12" r="8" stroke-dasharray=".1 4"/><circle cx="12" cy="12" r="8" opacity=".3"/>',
  check: '<path d="m5 12 4 4L19 6"/>',
  download: '<path d="M12 3v12m-5-5 5 5 5-5M4 16v4h16v-4"/>',
};

function icon(name) {
  return `<svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${paths[name]}</svg>`;
}

function esc(value) {
  return String(value ?? '').replace(/[&<>"']/g, char => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;',
  })[char]);
}

function route(...parts) {
  return '#/' + parts.map(encodeURIComponent).join('/');
}

function readRoute() {
  try { return location.hash.slice(2).split('/').filter(Boolean).map(decodeURIComponent); }
  catch { return ['missing']; }
}

function go(...parts) {
  const hash = route(...parts);
  if (location.hash !== hash) {
    history.pushState({ baniNavigation: true }, '', hash);
    routeChanged();
  }
}

function iconButton(name, label, id, prop = '') {
  return `<button class="icon-button" id="${id}" type="button" aria-label="${esc(label)}" title="${esc(label)}" ${prop}>${icon(name)}</button>`;
}

function action(label, href, classes = 'secondary') {
  return `<a class="button ${classes}" href="${esc(href)}">${esc(label)}</a>`;
}

function empty(message) { return `<p class="empty">${esc(message)}</p>`; }
function pageHead(title, summary = '') {
  return `<div class="page-head"><h1>${esc(title)}</h1>${summary ? `<p class="muted">${esc(summary)}</p>` : ''}</div>`;
}

let library;
const tabs = [
  ['home', 'Home', 'home'], ['search', 'Search', 'search'],
  ['bookmarks', 'Bookmarks', 'bookmark'], ['track', 'Track', 'track'],
];

function shell(title, current, back = '', options = '') {
  const reading = ['bani', 'ang', 'shabad'].includes(current);
  document.body.classList.toggle('reading', reading);
  document.title = title ? `${title} · Bani For All` : 'Bani For All';
  header.innerHTML = `<div class="header-inner">${title
    ? `<a id="back" class="icon-button" aria-label="Back" href="${esc(back || route())}">${icon('back')}</a><span class="header-title">${esc(title)}</span>`
    : '<a class="brand" href="#/"><img src="./assets/icon.svg" alt=""> Bani For All</a>'}
    <div class="header-actions">${options || (current === 'home' ? `<a class="icon-button" href="#/settings" aria-label="Settings">${icon('settings')}</a>` : '')}</div></div>
    ${reading ? '<progress id="reader-progress" class="reader-progress" aria-label="Reading progress" max="100" value="0"></progress>' : ''}`;
  nav.innerHTML = tabs.map(([key, label, glyph]) =>
    `<a href="${key === 'home' ? route() : route(key)}" ${current === key ? 'aria-current="page"' : ''}>${icon(glyph)}${label}</a>`).join('');
}

function baniById(id) { return library.banis.find(bani => bani.id === id); }
function sourceById(id) { return library.sources.find(source => source.id === id); }
function baniRoute(id) { return id === 'SKMI' ? route('bani', id, state.ashtpadi) : route('bani', id); }

function displayLine(text, vishraam = false) {
  const marked = Array.from(text, (letter, index) => {
    const next = text[index + 1];
    if (letter === '॥' && next && (/[੦-੯]/u.test(next) || (/[੦-੯]/u.test(text[index - 1] ?? '') && /\S/u.test(next)))) {
      return letter + '\u2060';
    }
    return letter;
  }).join('');
  if (!vishraam) return esc(plain(marked));
  return marked.split(' ').map(word => {
    const tail = word.at(-1);
    if (!tail || !';,.'.includes(tail)) return esc(word);
    return `<span class="pause-${tail === ';' ? 'heavy' : 'light'}">${esc(word.slice(0, -1))}</span>`;
  }).join(' ');
}

function linePreview(hit, extra = '') {
  const source = sourceById(hit.source);
  const title = [source?.short, hit.page ? `Ang ${hit.page}` : null].filter(Boolean).join(' · ');
  const href = hit.ang ? route('ang', hit.source, hit.page) : route('shabad', hit.source, hit.shabad, hit.id);
  return `<a class="list-row" href="${href}" ${extra}><span class="grow">
    <span class="guru line-preview" lang="pa-Guru">${displayLine(hit.text, state.settings.vishraam)}</span>
    <small>${esc(title)}</small></span>${icon('chevron')}</a>`;
}

function home() {
  shell('', 'home');
  const tiles = [
    ['nitnem', 'Nitnem', `${library.nitnem.length} daily banis`, 'book', 'gold'],
    ['more', 'More banis', `${library.more.length} banis`, 'library', 'rose'],
    ['bookmarks', 'Bookmarks', 'Saved shabads', 'bookmark', 'blue'],
    ['track', 'Paath tracker', 'Daily and sehaj paath', 'track', 'green'],
  ];
  main.innerHTML = `<section class="hero"><div class="hero-copy"><h1>Bani For All</h1>
    <p>Read and search Gurbani.</p>
    <a class="button" href="#/search">${icon('search')} Search Gurbani</a></div>
    <img class="hero-icon" src="./assets/icon.svg" alt=""></section>
    <section class="section"><div class="section-head"><h2>Library</h2></div>
    <div class="grid">${tiles.map(([key, name, subtitle, glyph, color]) => `<a class="tile ${color}" href="${route(key)}">
    <span>${icon(glyph)}</span><strong>${name}</strong><small>${subtitle}</small></a>`).join('')}</div></section>
    <section class="section"><div class="section-head"><h2>Practice</h2></div>
    <div class="list"><a class="list-row" href="#/maala"><span class="folder-dot" data-color="violet">${icon('maala')}</span>
    <span class="grow"><strong>Simran Maala</strong><small>Count simran in rounds of 27 beads</small></span>${icon('chevron')}</a></div></section>
    ${state.recent.length ? `<section class="section"><div class="section-head"><h2>Recent shabads</h2></div><div class="list">${state.recent.slice(0, 3).map(hit => linePreview(hit)).join('')}</div></section>` : ''}
    ${state.bookmarks.length ? `<section class="section"><div class="section-head"><h2>Recently saved</h2></div><div class="list">${state.bookmarks.slice(0, 3).map(hit => linePreview(hit)).join('')}</div></section>` : ''}`;
}

function listBanis(which) {
  const nitnem = which === 'nitnem';
  const heading = nitnem ? 'Nitnem' : 'More banis';
  shell(heading, which);
  main.innerHTML = pageHead(heading, nitnem ? 'Daily banis in reading order' : '') +
    `<div class="list">${library[which].map(id => {
      const bani = baniById(id);
      const resume = id === 'SKMI' && state.ashtpadi > 1 ? ` · Ashtpadi ${state.ashtpadi}` : '';
      return `<a class="list-row" href="${baniRoute(id)}"><span class="grow"><strong>${esc(bani.name)}</strong>
      <span class="guru muted" lang="pa-Guru">${esc(bani.guru)}</span>${resume ? `<small>Continue${resume}</small>` : ''}</span>${icon('chevron')}</a>`;
    }).join('')}</div>`;
}

let worker;
let requestId = 0;
const pending = new Map();
function queryData(operation, params) {
  if (!worker) {
    worker = new Worker(new URL('./search-worker.js', import.meta.url), { type: 'module' });
    worker.addEventListener('message', ({ data }) => {
      const job = pending.get(data.request);
      if (!job) return;
      pending.delete(data.request);
      if (data.error) job.reject(new Error(data.error));
      else job.resolve(data.result);
    });
    worker.addEventListener('error', () => {
      for (const job of pending.values()) job.reject(new Error('The Gurbani reader could not start.'));
      pending.clear();
      worker.terminate();
      worker = undefined;
    });
  }
  return new Promise((resolve, reject) => {
    const request = ++requestId;
    pending.set(request, { resolve, reject });
    worker.postMessage({ request, operation, params });
  });
}

let searchQuery = '';
let searchSource = '';
let searchTimer;
function search() {
  shell('Search', 'search');
  const guru = state.settings.mode === 'guru';
  main.innerHTML = pageHead('Search Gurbani', 'Type the first letter of each word, or enter an Ang number.') +
    `<div class="search-field">${icon('search')}<input id="query" ${guru ? 'class="guru" inputmode="none"' : 'inputmode="search"'} type="text"
      aria-label="First letters or Ang number" autocomplete="off" autocapitalize="off" spellcheck="false" maxlength="64"
      placeholder="${guru ? 'ਸਨਕ' : 'e.g. ncr or 1194'}" value="${esc(searchQuery)}">
      ${iconButton('close', 'Clear search', 'clear-search')}</div>
    <div class="search-options">
      <button class="button ${guru ? 'primary' : 'secondary'}" id="guru-mode" aria-pressed="${guru}">Gurmukhi</button>
      <button class="button ${!guru ? 'primary' : 'secondary'}" id="latin-mode" aria-pressed="${!guru}">English</button>
      <select aria-label="Filter by scripture" id="scripture"><option value="">All scriptures</option>${library.sources.map(source =>
        `<option value="${source.id}" ${source.id === searchSource ? 'selected' : ''}>${esc(source.short)}</option>`).join('')}</select>
    </div>
    ${guru ? `<div class="keypad" id="keypad" aria-label="Gurmukhi keypad">${Array.from('ੳਅੲਸਹਕਖਗਘਙਚਛਜਝਞਟਠਡਢਣਤਥਦਧਨਪਫਬਭਮਯਰਲਵੜੴ').map(letter =>
      `<button type="button" class="guru" lang="pa-Guru" data-key="${letter}">${letter}</button>`).join('')}
      <button type="button" id="numeric-pad">123</button><button type="button" data-key="back" aria-label="Delete last letter">⌫</button></div>` : ''}
    <div class="search-results" id="results"></div>`;
  const input = $('#query');
  let numeric = false;
  const initialKeypad = $('#keypad')?.innerHTML;
  const updateQuery = value => {
    input.value = searchQuery = value.slice(0, 64);
    clearTimeout(searchTimer);
    searchTimer = setTimeout(showResults, 120);
  };
  input.addEventListener('input', () => updateQuery(input.value));
  $('#clear-search').onclick = () => updateQuery('');
  $('#scripture').onchange = event => {
    searchSource = event.target.value;
    showResults();
  };
  for (const [id, mode] of [['guru-mode', 'guru'], ['latin-mode', 'latin']]) {
    $(`#${id}`).onclick = () => {
      if (state.settings.mode === mode) return;
      state.settings.mode = mode;
      save();
      search();
      if (mode === 'latin') $('#query').focus();
    };
  }
  if (guru) $('#keypad').onclick = event => {
    const button = event.target.closest('button');
    if (!button) return;
    if (button.id === 'numeric-pad') {
      numeric = !numeric;
      $('#keypad').innerHTML = numeric ? Array.from('1234567890').map(digit =>
        `<button type="button" data-key="${digit}">${digit}</button>`).join('') +
        '<button type="button" id="numeric-pad" class="guru" aria-label="Gurmukhi keypad">ੳ</button><button type="button" data-key="back" aria-label="Delete last character">⌫</button>' : initialKeypad;
    } else {
      updateQuery(button.dataset.key === 'back' ? input.value.slice(0, -1) : input.value + button.dataset.key);
    }
  };

  let generation = 0;
  async function showResults() {
    const results = $('#results');
    if (!results || !input.isConnected) return;
    const generationId = ++generation;
    const query = searchQuery.trim();
    if (!query) {
      results.innerHTML = state.recent.length ?
        `<div class="section-head"><h2>Recent shabads</h2><button class="button secondary" id="clear-history">Clear history</button></div><div class="list">${state.recent.map(hit => linePreview(hit)).join('')}</div>` :
        empty('Try ਨਛਰ or ncr to find ਨਹੀ ਛੋਡਉ ਰੇ ਬਾਬਾ.');
      if ($('#clear-history')) $('#clear-history').onclick = () => confirmAction('Clear search history?', 'Your recent shabads will be removed.', () => {
        state.recent = [];
        save();
        showResults();
      });
      return;
    }
    results.innerHTML = '<p class="empty" role="status">Searching…</p>';
    try {
      const hits = await queryData('search', { query, filter: searchSource });
      if (!input.isConnected || generation !== generationId || query !== searchQuery.trim()) return;
      results.innerHTML = hits.length
        ? `<div class="section-head"><h2>Results</h2><small>${hits.length === 100 ? 'First 100' : hits.length}</small></div>
          <div class="list">${hits.map(hit => linePreview(hit)).join('')}</div>`
        : empty('No matches. Try fewer letters or change the scripture filter.');
    } catch (error) {
      if (input.isConnected && generation === generationId) results.innerHTML = empty(error.message);
    }
  }
  showResults();
}

let animation;
let scrollCleanup;
function stopScroll() {
  cancelAnimationFrame(animation);
  animation = undefined;
}

function readerControls(lines, isBani, onFinish) {
  const meter = $('#reader-progress');
  const range = $('#scroll-range');
  const play = $('#reader-play');
  const maxScroll = () => Math.max(0, document.documentElement.scrollHeight - window.innerHeight);
  function update() {
    const max = maxScroll();
    const progress = max ? Math.min(100, 100 * window.scrollY / max) : 0;
    meter.value = progress;
    range.value = progress;
    range.hidden = max < window.innerHeight * 1.5;
    if (max > 0 && window.scrollY >= max - 3) onFinish?.();
  }
  window.addEventListener('scroll', update, { passive: true });
  window.addEventListener('resize', update);
  scrollCleanup = () => {
    window.removeEventListener('scroll', update);
    window.removeEventListener('resize', update);
  };
  range.oninput = () => window.scrollTo(0, maxScroll() * range.value / 100);
  update();
  if (!isBani) return;
  const setPlaying = playing => {
    play.innerHTML = icon(playing ? 'pause' : 'play');
    play.setAttribute('aria-label', playing ? 'Pause auto-scroll' : 'Start auto-scroll');
    play.setAttribute('aria-pressed', playing);
  };
  play.onclick = () => {
    if (animation !== undefined) {
      stopScroll();
      setPlaying(false);
      return;
    }
    const words = lines.reduce((sum, line) => sum + plain(line.text).trim().split(/\s+/).length, 0);
    const pixelsPerMs = (($('.reader-text').offsetHeight / Math.max(words, 1)) * (2150 / state.settings.speed)) / 60000;
    let last = performance.now();
    let position = window.scrollY;
    function frame(time) {
      if (Math.abs(window.scrollY - position) > 2) position = window.scrollY;
      position += Math.min(40, time - last) * pixelsPerMs;
      last = time;
      window.scrollTo(0, position);
      if (position >= maxScroll()) {
        stopScroll();
        setPlaying(false);
      } else {
        animation = requestAnimationFrame(frame);
      }
    }
    setPlaying(true);
    animation = requestAnimationFrame(frame);
  };
}

function paintLines(lines, highlight) {
  $('#reader-text').innerHTML = lines.map(line =>
    `<div id="line-${esc(line.id)}" class="reader-line ${line.id === highlight ? 'highlight' : ''}">
    <span lang="pa-Guru">${displayLine(line.text, state.settings.vishraam)}</span>
    ${line.translit ? `<span class="translit">${esc(line.translit)}</span>` : ''}</div>`).join('');
}

async function reader(type, id, target, focus, version) {
  const bani = type === 'bani' ? baniById(id) : null;
  const source = type !== 'bani' ? sourceById(id) : null;
  if (!bani && !source) { missing(); return; }
  const ang = type === 'ang' ? Number(target) : null;
  const title = bani?.name || (ang ? `Ang ${ang}` : 'Shabad');
  const back = bani ? (library.nitnem.includes(id) ? route('nitnem') : route('more')) : route('search');
  const controls = (bani ? iconButton('play', 'Start auto-scroll', 'reader-play', 'aria-pressed="false" disabled') : '') +
    (type === 'shabad' ? iconButton('bookmark', 'Bookmark shabad', 'reader-bookmark', 'disabled') : '') +
    '<button class="icon-button" id="reader-settings" aria-label="Reader settings">Aa</button>';
  shell(title, type, back, controls);
  main.innerHTML = '<p class="empty" role="status">Loading Gurbani…</p>';
  $('#reader-settings').onclick = () => readerSettings();
  const lines = await queryData(type, { id, source: id, ang, shabad: target });
  if (version !== renderVersion) return;
  if (!lines.length) {
    main.innerHTML = pageHead(title) + empty('No Gurbani was found for this location.');
    return;
  }

  const isSukhmani = id === 'SKMI' && type === 'bani';
  const pages = isSukhmani ? ashtpadis(lines) : [];
  const page = Math.max(1, Math.min(Number(target) || state.ashtpadi || 1, pages.length));
  const shown = isSukhmani ? pages[page - 1] : lines;
  if (isSukhmani) {
    state.ashtpadi = page;
    save();
  }
  const selected = lines.find(line => line.id === focus) ?? lines[0];
  const hit = { ...selected, source: id };
  if (type === 'shabad') {
    state.recent = [hit, ...state.recent.filter(item => item.id !== hit.id || item.source !== id)].slice(0, 30);
    save();
    const bookmark = $('#reader-bookmark');
    function updateBookmark() {
      bookmark.setAttribute('aria-pressed', state.bookmarks.some(item => item.source === id && item.shabad === target));
    }
    bookmark.disabled = false;
    updateBookmark();
    bookmark.onclick = () => saveBookmark(hit, updateBookmark);
  }

  const morning = library.nitnem.slice(0, 5);
  const nextBani = morning[morning.indexOf(id) + 1];
  let previous = '';
  let next = '';
  let jump = '';
  if (type === 'ang') {
    previous = ang > 1 ? action('Previous Ang', route('ang', id, ang - 1)) : '';
    next = ang < source.maxAng ? action('Next Ang', route('ang', id, ang + 1), 'primary') : '';
    jump = `Go to Ang`;
  } else if (isSukhmani && pages.length > 1) {
    previous = page > 1 ? action('Previous ashtpadi', route('bani', id, page - 1)) : '';
    next = action(page < pages.length ? 'Next ashtpadi' : 'Start from 1', route('bani', id, page < pages.length ? page + 1 : 1), 'primary');
    jump = `Ashtpadi ${page}`;
  } else if (morning.includes(id) && nextBani) {
    next = action(`Next · ${baniById(nextBani).name}`, baniRoute(nextBani), 'primary');
  } else if (type === 'shabad' && selected.page && ['SGGS', 'SDGR'].includes(id)) {
    next = action(`Open Ang ${selected.page}`, route('ang', id, selected.page, selected.id), 'primary');
  }
  main.innerHTML = `<div class="reader-heading"><h1>${esc(title)}</h1>
    ${bani ? `<p class="guru" lang="pa-Guru">${esc(bani.guru)}</p>` : `<p class="muted">${esc(source.name)}${type === 'shabad' && selected.page ? ` · Ang ${selected.page}` : ''}</p>`}
    ${jump ? `<button class="button secondary" id="reader-jump">${esc(jump)}</button>` : ''}</div>
    <div id="reader-text" class="reader-text guru"></div>
    <input type="range" id="scroll-range" class="scroll-range" min="0" max="100" step="0.1" value="0" aria-label="Scroll through the reading" hidden>
    ${previous || next ? `<div class="reader-toolbar">${previous}<span></span>${next}</div>` : ''}`;
  paintLines(shown, focus);
  if ($('#reader-play')) $('#reader-play').disabled = false;
  $('#reader-settings').onclick = () => readerSettings(() => paintLines(shown, focus));
  if (jump) $('#reader-jump').onclick = () => {
    if (isSukhmani) {
      openDialog('Go to ashtpadi', field('Ashtpadi', select('page', pages.map((_, index) => [index + 1, index + 1]), page)),
        'Go', data => go('bani', id, data.get('page')));
    } else {
      openDialog('Go to Ang', field('Ang', numberInput('ang', ang, 1, source.maxAng)),
        'Go', data => go('ang', id, data.get('ang')));
    }
  };
  let finished = false;
  readerControls(shown, Boolean(bani), () => {
    if (isSukhmani && page === pages.length && !finished) {
      finished = true;
      state.ashtpadi = 1;
      save();
    }
  });
  if (focus) {
    await document.fonts.ready;
    if (version === renderVersion) document.getElementById(`line-${focus}`)?.scrollIntoView({ block: 'center' });
  }
}

function field(label, input) { return `<label class="field">${esc(label)}${input}</label>`; }
function input(name, value = '') {
  return `<input name="${name}" value="${esc(value)}" maxlength="70" required>`;
}
function numberInput(name, value, min, max) {
  return `<input type="number" inputmode="numeric" name="${name}" value="${value}" min="${min}" max="${max}" step="1" required>`;
}
function select(name, options, value) {
  return `<select name="${name}">${options.map(([key, label]) =>
    `<option value="${esc(key)}" ${String(key) === String(value) ? 'selected' : ''}>${esc(label)}</option>`).join('')}</select>`;
}
function check(name, label, value) {
  return `<label class="check"><input type="checkbox" name="${name}" ${value ? 'checked' : ''}>${esc(label)}</label>`;
}
function slider(name, label, value, min, max, step) {
  return field(`${label} · ${value}`, `<input type="range" name="${name}" data-label="${esc(label)}" value="${value}" min="${min}" max="${max}" step="${step}">`);
}

let dialogGeneration = 0;
function openDialog(title, fields, label, submit) {
  const currentDialog = ++dialogGeneration;
  $('#dialog-title').textContent = title;
  $('#dialog-fields').innerHTML = fields;
  $('#form-error').hidden = true;
  $('#dialog-save').textContent = label;
  $('#dialog-save').disabled = false;
  $('#dialog-close').onclick = () => dialog.close();
  form.onsubmit = async event => {
    event.preventDefault();
    $('#dialog-save').disabled = true;
    $('#form-error').hidden = true;
    try {
      await submit(new FormData(form));
      if (currentDialog === dialogGeneration && dialog.open) dialog.close();
    } catch (error) {
      if (currentDialog === dialogGeneration) {
        $('#form-error').textContent = error.message;
        $('#form-error').hidden = false;
      }
    } finally {
      if (currentDialog === dialogGeneration) $('#dialog-save').disabled = false;
    }
  };
  if (!dialog.open) dialog.showModal();
}

function confirmAction(title, message, callback) {
  openDialog(title, `<p>${esc(message)}</p>`, 'Confirm', callback);
}

function cleanTitle(data) {
  const name = data.get('name').trim();
  if (!name) throw new Error('Enter a title.');
  return name;
}

function readerSettings(repaint = () => {}) {
  const settings = state.settings;
  const fields = slider('size', 'Gurmukhi size', settings.size, 18, 48, 1) +
    slider('weight', 'Font weight', settings.weight, 300, 800, 50) +
    slider('spacing', 'Line spacing', settings.spacing, 1.2, 2.4, .1) +
    field('Text color', select('ink', [['standard', 'Standard'], ['soft', 'Soft'], ['tinted', 'Tinted']], settings.ink)) +
    field('Auto-scroll pace', select('speed', [22, 20, 18, 16, 15, 13, 12, 10, 9, 8].map(n => [n, `Japji Sahib in about ${n} min`]), settings.speed)) +
    check('vishraam', 'Color vishraam pauses', settings.vishraam);
  openDialog('Reader settings', fields, 'Save', data => {
    for (const key of ['size', 'weight', 'spacing', 'speed']) settings[key] = Number(data.get(key));
    settings.ink = data.get('ink');
    settings.vishraam = data.has('vishraam');
    save();
    applySettings();
    repaint();
  });
  for (const range of form.querySelectorAll('input[type="range"]')) {
    range.oninput = () => { range.previousSibling.textContent = `${range.dataset.label} · ${range.value}`; };
  }
}

const colors = [['violet', 'Violet'], ['rose', 'Rose'], ['gold', 'Gold'], ['blue', 'Blue'], ['green', 'Green']];
const makeId = () => crypto.randomUUID?.() ?? `${Date.now()}-${Math.random().toString(36).slice(2)}`;

function editFolder(folder, after = render) {
  openDialog(folder ? 'Edit folder' : 'New folder', field('Name', input('name', folder?.name)) +
    field('Color', select('color', colors, folder?.color ?? 'violet')), folder ? 'Save' : 'Create', data => {
    const name = cleanTitle(data);
    if (state.folders.some(item => item.id !== folder?.id && item.name.toLowerCase() === name.toLowerCase())) {
      throw new Error('A folder already uses that name.');
    }
    const result = folder ?? { id: makeId() };
    Object.assign(result, { name, color: data.get('color') });
    if (!folder) state.folders.push(result);
    save();
    after(result);
  });
}

function bookmarkFolders(selected) {
  return select('folder', state.folders.map(folder => [folder.id, folder.name]), selected);
}

function saveBookmark(hit, after, selectedFolder) {
  const hint = `<p class="guru muted" lang="pa-Guru">${displayLine(hit.text)}</p>`;
  openDialog('Save shabad', hint + field('Folder', bookmarkFolders(selectedFolder)) +
    '<button type="button" class="button secondary" id="new-folder-inline">New folder</button>', 'Save', data => {
    const folder = data.get('folder');
    state.bookmarks = [{ ...hit, folder, key: makeId() },
      ...state.bookmarks.filter(item => item.folder !== folder || item.shabad !== hit.shabad || item.source !== hit.source)];
    save();
    after();
    notify('Shabad saved');
  });
  $('#new-folder-inline').onclick = () => editFolder(null, folder => saveBookmark(hit, after, folder.id));
}

function bookmarkMenu(item) {
  openDialog('Manage bookmark', field('Move to folder', bookmarkFolders(item.folder)) +
    '<button class="button danger" type="button" id="delete-bookmark">Remove bookmark</button>', 'Move', data => {
    const folder = data.get('folder');
    state.bookmarks = state.bookmarks.filter(other => other.key === item.key ||
      other.folder !== folder || other.shabad !== item.shabad || other.source !== item.source);
    item.folder = folder;
    save();
    render();
  });
  $('#delete-bookmark').onclick = () => confirmAction('Remove bookmark?', 'This shabad will be removed from this folder.', () => {
    state.bookmarks = state.bookmarks.filter(other => other.key !== item.key);
    save();
    render();
  });
}

function bookmarks(id) {
  const folder = state.folders.find(item => item.id === id);
  if (id && !folder) { missing(); return; }
  shell(folder?.name ?? 'Bookmarks', 'bookmarks', folder ? route('bookmarks') : route());
  if (!folder) {
    main.innerHTML = pageHead('Bookmarks') + `<div class="section-head"><h2>Folders</h2>
      <button class="button secondary" id="new-folder">${icon('plus')} New folder</button></div>
      <div class="list">${state.folders.map(item => {
        const count = state.bookmarks.filter(hit => hit.folder === item.id).length;
        return `<a class="list-row" href="${route('bookmarks', item.id)}"><span class="folder-dot" data-color="${esc(item.color)}">${icon('folder')}</span>
          <span class="grow"><strong>${esc(item.name)}</strong><small>${count} ${count === 1 ? 'shabad' : 'shabads'}</small></span>${icon('chevron')}</a>`;
      }).join('')}</div>`;
    $('#new-folder').onclick = () => editFolder(null, () => render());
    return;
  }
  const contents = state.bookmarks.filter(item => item.folder === id);
  main.innerHTML = pageHead(folder.name) + `<div class="section-head"><h2>Saved shabads</h2>
    <div class="actions"><button class="button secondary" id="edit-folder">Edit folder</button>
    ${state.folders.length > 1 ? '<button class="button danger" id="delete-folder">Delete folder</button>' : ''}</div></div>
    ${contents.length ? `<div class="list">${contents.map(item => `<div class="list-row">
      <div class="grow bookmark-preview">${linePreview(item)}</div>
      ${iconButton('dots', 'Manage bookmark', `bookmark-${item.key}`)}</div>`).join('')}</div>` :
    empty('Open a shabad from Search and use its bookmark button to save it here.')}`;
  $('#edit-folder').onclick = () => editFolder(folder, () => render());
  if ($('#delete-folder')) $('#delete-folder').onclick = () => confirmAction(`Delete “${folder.name}”?`,
    'The bookmarks in this folder will also be removed.', () => {
      state.folders = state.folders.filter(item => item.id !== id);
      state.bookmarks = state.bookmarks.filter(item => item.folder !== id);
      save();
      go('bookmarks');
    });
  for (const item of contents) $(`#bookmark-${item.key}`).onclick = () => bookmarkMenu(item);
}

function trackerForm(type, item) {
  const titles = { daily: 'daily paath', sehaj: 'sehaj paath', counters: 'counter' };
  const fields = field('Title', input('name', item?.name ?? (type === 'sehaj' ? 'Sehaj paath' : ''))) +
    (type === 'daily' ? field('Color', select('color', colors, item?.color ?? 'violet')) : '') +
    (type === 'sehaj' ? field('Ang', numberInput('ang', item?.ang ?? 1, 1, sourceById('SGGS').maxAng)) +
      field('Start from pankti', '<select name="pankti" required><option value="">Loading…</option></select>') : '');
  openDialog(`${item ? 'Edit' : 'Add'} ${titles[type]}`, fields, item ? 'Save' : 'Add', data => {
    const name = cleanTitle(data);
    const fresh = { id: makeId(), name };
    if (type === 'daily') Object.assign(fresh, { dates: item?.dates ?? {}, color: data.get('color') });
    if (type === 'sehaj') Object.assign(fresh, { ang: Number(data.get('ang')), line: data.get('pankti') });
    if (type === 'counters') fresh.count = item?.count ?? 0;
    if (item) Object.assign(item, { ...fresh, id: item.id });
    else state[type].push(fresh);
    save();
    track();
  });
  if (item) {
    $('#dialog-fields').insertAdjacentHTML('beforeend', `<button class="button danger" id="delete-entry" type="button">Delete ${titles[type]}</button>`);
    $('#delete-entry').onclick = () => confirmAction(`Delete “${item.name}”?`, 'Its saved progress will be removed.', () => {
      state[type] = state[type].filter(entry => entry.id !== item.id);
      save();
      track();
    });
  }
  if (type !== 'sehaj') return;
  const ang = form.elements.ang;
  const pankti = form.elements.pankti;
  async function loadPanktis() {
    const value = Number(ang.value);
    pankti.innerHTML = '<option value="">Loading…</option>';
    if (!ang.checkValidity()) return;
    try {
      const lines = await queryData('ang', { source: 'SGGS', ang: value });
      if (!pankti.isConnected || value !== Number(ang.value)) return;
      pankti.innerHTML = lines.map((line, index) =>
        `<option value="${esc(line.id)}">${index + 1} · ${esc(plain(line.text))}</option>`).join('');
      if (value === item?.ang) pankti.value = item.line;
      if (pankti.selectedIndex < 0 && pankti.options.length) pankti.selectedIndex = 0;
    } catch (error) {
      if (pankti.isConnected) pankti.innerHTML = `<option value="">${esc(error.message)}</option>`;
    }
  }
  ang.oninput = loadPanktis;
  loadPanktis();
}

function recentDays() {
  const today = new Date();
  const formatter = new Intl.DateTimeFormat(undefined, { weekday: 'short' });
  const full = new Intl.DateTimeFormat(undefined, { dateStyle: 'full' });
  return Array.from({ length: 7 }, (_, index) => {
    const date = new Date(today.getFullYear(), today.getMonth(), today.getDate() - 6 + index, 12);
    const key = [date.getFullYear(), date.getMonth() + 1, date.getDate()].join('-');
    return { key, label: index === 6 ? 'Today' : formatter.format(date), full: full.format(date) };
  });
}
function track() {
  shell('Paath tracker', 'track');
  const days = recentDays();
  const sections = [
    ['daily', 'Daily paath', 'Add a paath to mark it done over the last seven days.'],
    ['sehaj', 'Sehaj paath', 'Save the Ang and pankti where you will continue.'],
    ['counters', 'Counters', 'Count extra paaths.'],
  ];
  main.innerHTML = pageHead('Paath tracker') + sections.map(([type, title, blank]) =>
    `<section class="section"><div class="section-head"><h2>${title}</h2><button class="button secondary" data-add="${type}" aria-label="Add ${title}">${icon('plus')} Add</button></div>
    ${state[type].length ? state[type].map(item => {
      let content;
      if (type === 'daily') {
        content = `<div class="days">${days.map(day => `<button class="day" data-date="${day.key}" data-item="${item.id}"
          aria-label="${esc(day.full)}" aria-pressed="${Boolean(item.dates[day.key])}">${day.label}
          <span aria-hidden="true">${item.dates[day.key] ? '✓' : '◯'}</span></button>`).join('')}</div>`;
      } else if (type === 'sehaj') {
        content = `<p class="muted">Continue from Ang ${item.ang}</p><div class="counter">
          ${action(`Open Ang ${item.ang}`, route('ang', 'SGGS', item.ang, item.line), 'primary')}</div>`;
      } else {
        content = `<div class="counter">${iconButton('minus', 'Subtract one', `minus-${item.id}`, item.count <= 0 ? 'disabled' : '')}
          <output aria-label="Count">${item.count}</output>${iconButton('plus', 'Add one', `plus-${item.id}`)}</div>`;
      }
      return `<article class="card"><div class="card-head"><h3>${type === 'daily' ? `<span class="tracker-color" data-color="${esc(item.color)}" aria-hidden="true"></span>` : ''}${esc(item.name)}</h3>
        ${iconButton('dots', `Edit ${item.name}`, `edit-${item.id}`)}</div>${content}</article>`;
    }).join('') : empty(blank)}</section>`).join('');
  for (const [type] of sections) {
    $(`[data-add="${type}"]`).onclick = () => trackerForm(type);
    for (const item of state[type]) $(`#edit-${item.id}`).onclick = () => trackerForm(type, item);
  }
  for (const button of main.querySelectorAll('.day')) {
    button.onclick = () => {
      const item = state.daily.find(entry => entry.id === button.dataset.item);
      const key = button.dataset.date;
      if (item.dates[key]) delete item.dates[key];
      else item.dates[key] = true;
      save();
      button.setAttribute('aria-pressed', Boolean(item.dates[key]));
      button.querySelector('span').textContent = item.dates[key] ? '✓' : '◯';
    };
  }
  for (const item of state.counters) {
    const minus = $(`#minus-${item.id}`);
    const plus = $(`#plus-${item.id}`);
    function count(delta) {
      item.count = Math.max(0, item.count + delta);
      save();
      plus.previousElementSibling.value = item.count;
      minus.disabled = item.count === 0;
    }
    minus.onclick = () => count(-1);
    plus.onclick = () => count(1);
  }
}

function maala() {
  shell('Simran Maala', 'maala');
  main.innerHTML = pageHead('Simran Maala', 'Pull down on the beads or tap Count bead.') +
    `<div class="maala" id="maala" aria-hidden="true"></div>
    <p id="maala-status" class="center muted" aria-live="polite"></p>
    <div class="center actions section">
      <button class="button secondary" id="maala-sound"></button>
      <button class="button primary" id="count-bead">Count bead</button>
      <button class="button secondary" id="reset-maala">Reset</button>
    </div>`;
  const ring = $('#maala');
  const sound = $('#maala-sound');
  const ticks = [new Audio('./assets/bead_tick.wav'), new Audio('./assets/bead_tick_high.wav')];
  let gesture;
  let lastCount = -Infinity;
  function paint() {
    const { beads, round } = state.maala;
    ring.innerHTML = Array.from({ length: 28 }, (_, index) => {
      const angle = index * Math.PI / 14 - Math.PI / 2;
      return `<span class="bead ${index === 0 ? 'guru-bead' : index <= beads ? 'done' : ''}"
        style="left:${50 + 41 * Math.cos(angle)}%; top:${50 + 41 * Math.sin(angle)}%"></span>`;
    }).join('') + `<div class="maala-count"><strong>${beads}/27</strong><small>Round ${round}</small></div>`;
    $('#maala-status').textContent = beads === 27 ? `Round ${round} complete` : `Round ${round} · ${beads} of 27 beads`;
    sound.textContent = state.settings.sound ? 'Sound on' : 'Sound off';
    sound.setAttribute('aria-pressed', state.settings.sound);
  }
  function count() {
    const now = performance.now();
    if (now - lastCount < 80) return;
    lastCount = now;
    if (state.maala.beads === 27) {
      state.maala = { beads: 1, round: state.maala.round + 1 };
    } else {
      state.maala.beads++;
    }
    if (state.settings.sound) {
      const audio = ticks[Number(state.maala.beads === 27)];
      audio.currentTime = 0;
      audio.play().catch(() => {});
    }
    save();
    paint();
  }
  ring.onpointerdown = event => {
    if (!event.isPrimary) return;
    ring.setPointerCapture(event.pointerId);
    gesture = { y: event.clientY, id: event.pointerId };
  };
  ring.onpointermove = event => {
    if (event.pointerId === gesture?.id && event.clientY - gesture.y >= 28) {
      gesture = null;
      count();
    }
  };
  ring.onpointercancel = ring.onpointerup = () => { gesture = null; };
  $('#count-bead').onclick = count;
  sound.onclick = () => {
    state.settings.sound = !state.settings.sound;
    save();
    paint();
  };
  $('#reset-maala').onclick = () => confirmAction('Reset Maala?', 'The bead count will return to round 1.', () => {
    state.maala = { beads: 0, round: 1 };
    save();
    paint();
  });
  paint();
}

const serviceWorker = 'serviceWorker' in navigator ?
  navigator.serviceWorker.register('./sw.js').then(() => true).catch(() => false) :
  Promise.resolve(false);
let downloadPromise;

async function offlineCache() {
  if (!await serviceWorker) throw new Error('Offline storage requires Safari over HTTPS or local development on localhost.');
  const registration = await navigator.serviceWorker.getRegistration();
  const worker = registration?.active ?? registration?.waiting ?? registration?.installing;
  if (!worker || worker.state === 'redundant') throw new Error('Offline setup could not finish. Reload while online and try again.');
  if (worker.state !== 'activated' && worker.state !== 'installed') {
    await new Promise((resolve, reject) => {
      worker.addEventListener('statechange', () => {
        if (worker.state === 'activated' || worker.state === 'installed') resolve();
        if (worker.state === 'redundant') reject(new Error('Offline setup could not finish. Reload while online and try again.'));
      });
    });
  }
  const prefix = `bani-for-all:${registration.scope}:`;
  const key = (await caches.keys()).find(name => name.startsWith(prefix));
  if (!key) throw new Error('Offline storage is unavailable.');
  return caches.open(key);
}

async function downloadLibrary(onProgress) {
  const cache = await offlineCache();
  let complete = 0;
  // Limit concurrent requests, especially for the two largest scripture files.
  for (let offset = 0; offset < library.files.length; offset += 3) {
    await Promise.all(library.files.slice(offset, offset + 3).map(async file => {
      const url = `./data/${file}`;
      if (!await cache.match(url)) await cache.add(url);
      onProgress(++complete);
    }));
  }
}

function settingsPage() {
  shell('Settings', 'settings');
  const prefs = state.settings;
  const installed = navigator.standalone || matchMedia('(display-mode: standalone)').matches;
  main.innerHTML = pageHead('Settings') + `<div class="settings">
    <section class="card settings"><h2>Appearance</h2>
      ${field('Theme', select('theme', [['system', 'Match device'], ['light', 'Light'], ['dark', 'Dark']], prefs.theme))}
      ${check('black', 'Pure black in dark mode', prefs.black)}
      ${field('App text size', select('appSize', [['100', 'Default'], ['115', 'Medium'], ['130', 'Large']], prefs.appSize))}
      <button id="manage-reading" class="button secondary">Reader settings</button></section>
    ${installed ? '' : `<section class="card settings"><h2>Add to iPhone Home Screen</h2><p>In Safari, tap Share, choose Add to Home Screen, turn on Open as Web App, then tap Add.</p></section>`}
    <section class="card settings"><h2>Offline library</h2>
      <p>Save the full Gurbani library on this device so reading and search work without a connection.</p>
      <button id="download" class="button primary">${icon('download')} Download for offline use</button>
      <p class="muted" id="download-status" role="status">About 19 MB on this device.</p></section>
    <section class="card settings"><h2>About</h2>
      <p>Bani For All uses the Gurbani and reading features of the original Android app. Your bookmarks, settings and paath progress are stored on this device.</p>
      <div class="actions">${action('Android source', 'https://github.com/adarsh1001/bani-for-all')}${action('Shabad OS', 'https://github.com/shabados/shabados')}${action('Credits', './NOTICE.md')}</div></section>
    </div>`;
  for (const key of ['theme', 'appSize', 'black']) {
    main.querySelector(`[name="${key}"]`).onchange = ({ target }) => {
      prefs[key] = key === 'black' ? target.checked : target.value;
      save();
      applySettings();
    };
  }
  $('#manage-reading').onclick = () => readerSettings();
  const button = $('#download');
  const status = $('#download-status');
  const ready = () => {
    status.textContent = 'The full library is ready for offline use.';
    button.disabled = true;
    button.textContent = 'Available offline';
  };
  offlineCache().then(async cache => {
    const cached = await Promise.all(library.files.map(file => cache.match(`./data/${file}`, { ignoreVary: true })));
    if (cached.every(Boolean)) ready();
  }).catch(() => {});
  button.onclick = async () => {
    button.disabled = true;
    try {
      downloadPromise ??= downloadLibrary(complete => {
        const description = $('#download-status');
        if (description) description.textContent = `Saving library… ${complete} of ${library.files.length} files`;
      });
      await downloadPromise;
      ready();
    } catch (error) {
      status.textContent = error.message || 'The download stopped. Try again while online.';
      button.disabled = false;
    } finally {
      downloadPromise = undefined;
    }
  };
}

function missing() {
  shell('Page unavailable', 'missing');
  main.innerHTML = pageHead('Page unavailable') + empty('This location could not be found.');
}

let renderVersion = 0;
async function render() {
  if (!library) return;
  const version = ++renderVersion;
  stopScroll();
  scrollCleanup?.();
  scrollCleanup = undefined;
  clearTimeout(searchTimer);
  if (dialog.open) dialog.close();
  const [page = 'home', id, target, focus] = readRoute();
  window.scrollTo(0, 0);
  try {
    switch (page) {
      case 'home': home(); break;
      case 'nitnem': case 'more': listBanis(page); break;
      case 'search': search(); break;
      case 'bani': case 'shabad': case 'ang': await reader(page, id, target, focus, version); break;
      case 'bookmarks': bookmarks(id); break;
      case 'track': track(); break;
      case 'maala': maala(); break;
      case 'settings': settingsPage(); break;
      default: missing();
    }
  } catch (error) {
    if (version === renderVersion) {
      main.innerHTML = empty(error.message || 'This page could not be loaded.') +
        '<div class="section"><button class="button secondary" id="retry">Try again</button></div>';
      $('#retry').onclick = render;
    }
  }
}

let renderedHash = location.hash;
function routeChanged() {
  if (location.hash === renderedHash) return;
  renderedHash = location.hash;
  render();
}
addEventListener('popstate', routeChanged);
addEventListener('hashchange', routeChanged);
document.addEventListener('click', event => {
  if (event.target.closest('.skip')) {
    event.preventDefault();
    main.focus();
    main.scrollIntoView();
    return;
  }
  const link = event.target.closest('a[href^="#/"]');
  if (!link || event.defaultPrevented || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey || event.button) return;
  event.preventDefault();
  if (link.id === 'back' && history.state?.baniNavigation) {
    history.back();
    return;
  }
  const hash = link.getAttribute('href');
  if (location.hash !== hash) {
    history.pushState({ baniNavigation: true }, '', hash);
    routeChanged();
    main.focus({ preventScroll: true });
  }
});

try {
  library = await fetchJson('./data/catalog.json');
  render();
} catch (error) {
  main.innerHTML = empty(error.message) + '<div class="section"><button class="button secondary" id="retry">Reload</button></div>';
  $('#retry').onclick = () => location.reload();
}

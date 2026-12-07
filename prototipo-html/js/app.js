/* AccessMap — lógica de la aplicación */
(() => {
  'use strict';

  const STORAGE_KEY = 'accessmap.v1';
  const LEVEL_ORDER = ['total', 'parcial', 'no', 'desconocido'];

  const state = {
    places: [],
    selectedId: null,
    filters: { features: new Set(), levels: new Set(), category: '', query: '' },
    addMode: false,
    pendingLatLng: null,
    userLatLng: null,
  };

  /* ---------- Utilidades ---------- */
  const $ = (sel, root = document) => root.querySelector(sel);
  const uid = () => Date.now().toString(36) + Math.random().toString(36).slice(2, 7);
  const today = () => new Date().toISOString().slice(0, 10);
  const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const norm = (s) => String(s ?? '').normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase();
  const fmtDate = (iso) => new Date(iso + 'T12:00:00').toLocaleDateString('es-MX', { day: 'numeric', month: 'short', year: 'numeric' });

  function distance(a, b) {
    const R = 6371000, rad = Math.PI / 180;
    const dLat = (b.lat - a.lat) * rad, dLng = (b.lng - a.lng) * rad;
    const h = Math.sin(dLat / 2) ** 2 + Math.cos(a.lat * rad) * Math.cos(b.lat * rad) * Math.sin(dLng / 2) ** 2;
    return 2 * R * Math.asin(Math.sqrt(h));
  }
  const fmtDist = (m) => (m < 1000 ? `${Math.round(m / 10) * 10} m` : `${(m / 1000).toFixed(1)} km`);

  function avgRating(p) {
    if (!p.reviews.length) return null;
    return p.reviews.reduce((s, r) => s + r.rating, 0) / p.reviews.length;
  }
  function starsHtml(n, label = true) {
    const r = Math.round(n);
    const aria = label ? ` role="img" aria-label="${n.toFixed(1)} de 5 estrellas"` : ' aria-hidden="true"';
    return `<span class="stars"${aria}>${'★'.repeat(r)}<span class="off">${'☆'.repeat(5 - r)}</span></span>`;
  }

  /** Sugiere un nivel a partir de las instalaciones registradas. */
  function suggestLevel(f) {
    if (f.rampa === true && f.puerta === true && f.bano === true && f.elevador !== false) return 'total';
    if (f.rampa === true || f.elevador === true) return 'parcial';
    if (f.rampa === false) return 'no';
    return 'desconocido';
  }

  function toast(msg) {
    const t = $('#toast');
    t.textContent = msg;
    t.classList.add('show');
    clearTimeout(toast._t);
    toast._t = setTimeout(() => t.classList.remove('show'), 2600);
  }

  /* ---------- Persistencia ---------- */
  function load() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (raw) { state.places = JSON.parse(raw); return; }
    } catch (e) { console.warn('No se pudieron leer los datos guardados', e); }
    state.places = structuredClone(SAMPLE_PLACES);
    save();
  }
  function save() {
    try { localStorage.setItem(STORAGE_KEY, JSON.stringify(state.places)); }
    catch (e) { toast('No se pudo guardar en este navegador.'); }
  }
  const getPlace = (id) => state.places.find((p) => p.id === id);

  /* ---------- Mapa ---------- */
  const map = L.map('map', { zoomControl: false }).setView(MAP_CENTER, MAP_ZOOM);
  L.control.zoom({ position: 'topright', zoomInTitle: 'Acercar', zoomOutTitle: 'Alejar' }).addTo(map);
  L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
    maxZoom: 19,
    attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>',
  }).addTo(map);

  const LocateControl = L.Control.extend({
    options: { position: 'topright' },
    onAdd() {
      const btn = L.DomUtil.create('button', 'locate-btn leaflet-bar');
      btn.type = 'button';
      btn.title = 'Mi ubicación';
      btn.setAttribute('aria-label', 'Centrar el mapa en mi ubicación');
      btn.innerHTML = '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M3 11 21 3l-8 18-2-8-8-2Z" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"/></svg>';
      L.DomEvent.disableClickPropagation(btn);
      btn.addEventListener('click', () => map.locate({ setView: true, maxZoom: 16 }));
      return btn;
    },
  });
  new LocateControl().addTo(map);

  let userMarker = null;
  map.on('locationfound', (e) => {
    state.userLatLng = e.latlng;
    if (userMarker) userMarker.setLatLng(e.latlng);
    else userMarker = L.circleMarker(e.latlng, { radius: 8, color: '#fff', weight: 3, fillColor: '#1a73e8', fillOpacity: 1 }).addTo(map).bindTooltip('Estás aquí');
    renderList();
  });
  map.on('locationerror', () => toast('No se pudo obtener tu ubicación.'));

  const markersLayer = L.layerGroup().addTo(map);
  const markers = new Map();

  function pinIcon(p, selected) {
    const cat = CATEGORIES[p.category] || { icon: '📍' };
    const size = selected ? 46 : 36;
    return L.divIcon({
      className: 'pin-wrap',
      html: `<div class="pin lvl-${p.level}${selected ? ' selected' : ''}"><span class="pin-icon">${cat.icon}</span><span class="pin-mark">${LEVELS[p.level].mark}</span></div>`,
      iconSize: [size, size],
      iconAnchor: [size / 2, size / 2],
    });
  }

  function renderMarkers() {
    markersLayer.clearLayers();
    markers.clear();
    for (const p of filteredPlaces()) {
      const m = L.marker([p.lat, p.lng], {
        icon: pinIcon(p, p.id === state.selectedId),
        title: `${p.name} — ${LEVELS[p.level].label}`,
        alt: p.name,
        riseOnHover: true,
        zIndexOffset: p.id === state.selectedId ? 1000 : 0,
      });
      m.on('click', () => selectPlace(p.id));
      m.addTo(markersLayer);
      markers.set(p.id, m);
    }
  }

  /* ---------- Filtros ---------- */
  function matches(p) {
    const f = state.filters;
    if (f.category && p.category !== f.category) return false;
    if (f.levels.size && !f.levels.has(p.level)) return false;
    for (const k of f.features) if (p.features[k] !== true) return false;
    if (f.query) {
      const hay = norm(`${p.name} ${p.address} ${CATEGORIES[p.category]?.label}`);
      if (!hay.includes(norm(f.query))) return false;
    }
    return true;
  }
  const filteredPlaces = () => state.places.filter(matches);

  function buildFilters() {
    const featBox = $('#filter-features');
    featBox.innerHTML = Object.entries(FEATURES).map(([k, f]) =>
      `<button type="button" class="chip" data-feature="${k}" aria-pressed="false"><span aria-hidden="true">${f.icon}</span> ${esc(f.short)}</button>`).join('');
    featBox.addEventListener('click', (e) => {
      const b = e.target.closest('[data-feature]');
      if (!b) return;
      toggleSet(state.filters.features, b.dataset.feature, b);
    });

    const lvlBox = $('#filter-levels');
    lvlBox.innerHTML = LEVEL_ORDER.map((k) =>
      `<button type="button" class="chip chip-lvl lvl-${k}" data-level="${k}" aria-pressed="false"><span class="dot" aria-hidden="true">${LEVELS[k].mark}</span> ${esc(LEVELS[k].short)}</button>`).join('');
    lvlBox.addEventListener('click', (e) => {
      const b = e.target.closest('[data-level]');
      if (!b) return;
      toggleSet(state.filters.levels, b.dataset.level, b);
    });

    const catSel = $('#filter-category');
    catSel.insertAdjacentHTML('beforeend', Object.entries(CATEGORIES).map(([k, c]) => `<option value="${k}">${c.icon} ${esc(c.label)}</option>`).join(''));
    catSel.addEventListener('change', () => { state.filters.category = catSel.value; refresh(); });

    $('#btn-clear-filters').addEventListener('click', () => {
      state.filters.features.clear();
      state.filters.levels.clear();
      state.filters.category = '';
      catSel.value = '';
      document.querySelectorAll('.filters [aria-pressed]').forEach((b) => b.setAttribute('aria-pressed', 'false'));
      refresh();
    });

    let t;
    $('#search').addEventListener('input', (e) => {
      clearTimeout(t);
      t = setTimeout(() => {
        state.filters.query = e.target.value.trim();
        if (state.selectedId) closeDetail(false);
        refresh();
      }, 150);
    });
  }

  function toggleSet(set, key, btn) {
    if (set.has(key)) set.delete(key); else set.add(key);
    btn.setAttribute('aria-pressed', String(set.has(key)));
    refresh();
  }

  /* ---------- Lista de resultados ---------- */
  function renderList() {
    const list = filteredPlaces();
    const origin = state.userLatLng || map.getCenter();
    list.sort((a, b) => distance(origin, a) - distance(origin, b));

    $('#results-count').textContent = list.length === 1 ? '1 lugar encontrado' : `${list.length} lugares encontrados`;
    $('#results').innerHTML = list.length ? list.map((p) => {
      const avg = avgRating(p);
      const open = p.reports.filter((r) => r.status === 'abierto').length;
      const feats = Object.keys(FEATURES).filter((k) => p.features[k] === true)
        .map((k) => `<span title="${esc(FEATURES[k].label)}">${FEATURES[k].icon}</span>`).join('');
      return `<li>
        <button type="button" class="result" data-id="${p.id}">
          <span class="result-pin lvl-${p.level}" aria-hidden="true">${CATEGORIES[p.category].icon}</span>
          <span class="result-main">
            <span class="result-name">${esc(p.name)}</span>
            <span class="result-meta"><span class="lvl-text lvl-${p.level}">${LEVELS[p.level].short}</span> · ${esc(CATEGORIES[p.category].label)} · ${fmtDist(distance(origin, p))}</span>
            <span class="result-feats">${feats || '<em>Sin instalaciones registradas</em>'}</span>
          </span>
          <span class="result-side">
            ${avg !== null ? `${starsHtml(avg)}` : ''}
            ${open ? `<span class="warn-pill" title="Reportes abiertos">⚠ ${open}</span>` : ''}
          </span>
        </button>
      </li>`;
    }).join('') : '<li class="empty">No hay lugares que cumplan con los filtros. Prueba quitar alguno o <button type="button" class="text-btn" data-action="add">agrega un lugar nuevo</button>.</li>';
  }

  $('#results').addEventListener('click', (e) => {
    if (e.target.closest('[data-action="add"]')) return startAddMode();
    const b = e.target.closest('.result');
    if (b) selectPlace(b.dataset.id, { fly: true });
  });

  /* ---------- Leyenda ---------- */
  function renderLegend() {
    const counts = Object.fromEntries(LEVEL_ORDER.map((k) => [k, 0]));
    state.places.forEach((p) => counts[p.level]++);
    $('#legend').innerHTML = LEVEL_ORDER.map((k) =>
      `<span class="legend-item"><span class="dot lvl-${k}" aria-hidden="true">${LEVELS[k].mark}</span>${LEVELS[k].short} <b>${counts[k]}</b></span>`).join('');
  }

  function renderReportsBadge() {
    const n = state.places.reduce((s, p) => s + p.reports.filter((r) => r.status === 'abierto').length, 0);
    const b = $('#reports-badge');
    b.hidden = n === 0;
    b.textContent = n;
    b.setAttribute('aria-label', `${n} abiertos`);
  }

  /* ---------- Detalle ---------- */
  function nearestWithBathroom(p) {
    let best = null;
    for (const q of state.places) {
      if (q.id === p.id || q.features.bano !== true) continue;
      const d = distance(p, q);
      if (!best || d < best.d) best = { place: q, d };
    }
    return best;
  }

  function selectPlace(id, { fly = false } = {}) {
    const p = getPlace(id);
    if (!p) return;
    state.selectedId = id;
    renderDetail(p);
    renderMarkers();
    if (fly) map.flyTo([p.lat, p.lng], Math.max(map.getZoom(), 17), { duration: 0.6 });
    else map.panTo([p.lat, p.lng]);
    history.replaceState(null, '', `#lugar=${id}`);
  }

  function closeDetail(focusList = true) {
    state.selectedId = null;
    $('#view-detail').hidden = true;
    $('#view-list').hidden = false;
    history.replaceState(null, '', location.pathname + location.search);
    renderMarkers();
    if (focusList) $('#search').focus();
  }

  function renderDetail(p) {
    const lvl = LEVELS[p.level];
    const cat = CATEGORIES[p.category];
    const avg = avgRating(p);
    const wc = p.features.bano === true ? null : nearestWithBathroom(p);
    const reports = [...p.reports].sort((a, b) => b.date.localeCompare(a.date));
    const reviews = [...p.reviews].sort((a, b) => b.date.localeCompare(a.date));

    const featVal = (v) => v === true ? '<span class="yes">Sí</span>' : v === false ? '<span class="no">No</span>' : '<span class="unk">Sin datos</span>';

    const view = $('#view-detail');
    view.innerHTML = `
      <div class="detail-head">
        <span class="detail-icon lvl-${p.level}" aria-hidden="true">${cat.icon}</span>
        <div class="detail-title">
          <h2 id="detail-name" tabindex="-1">${esc(p.name)}</h2>
          <p>${esc(cat.label)}</p>
        </div>
        <button type="button" class="icon-btn" data-action="close" aria-label="Cerrar detalle y volver a la lista">✕</button>
      </div>

      <div class="status-card lvl-${p.level}">
        <h3><span class="dot" aria-hidden="true">${lvl.mark}</span> ${lvl.label}</h3>
        <p>${lvl.desc}</p>
        ${p.features.bano === true
          ? '<p class="wc-row"><strong>🚻 Cuenta con baño adaptado</strong></p>'
          : wc ? `<p class="wc-row"><strong>Baño adaptado más cercano</strong>
              <button type="button" class="link-btn" data-goto="${wc.place.id}">${fmtDist(wc.d)} →<span class="sr-only"> en ${esc(wc.place.name)}</span></button></p>` : ''}
      </div>

      <h3 class="section-title">Instalaciones</h3>
      <ul class="feature-list">
        ${Object.entries(FEATURES).map(([k, f]) => `<li><span class="f-icon" aria-hidden="true">${f.icon}</span><span class="f-label">${esc(f.label)}:</span> ${featVal(p.features[k])}</li>`).join('')}
      </ul>
      ${p.description ? `<p class="description">${esc(p.description)}</p>` : ''}

      <ul class="actions">
        <li><span aria-hidden="true">📍</span> ${esc(p.address || 'Dirección no registrada')}</li>
        <li><a href="https://www.openstreetmap.org/directions?route=%3B${p.lat}%2C${p.lng}" target="_blank" rel="noopener"><span aria-hidden="true">🧭</span> Cómo llegar</a></li>
        <li><a href="https://www.openstreetmap.org/?mlat=${p.lat}&mlon=${p.lng}#map=19/${p.lat}/${p.lng}" target="_blank" rel="noopener"><span aria-hidden="true">🗺️</span> Abrir en OpenStreetMap</a></li>
        <li><button type="button" class="link-btn" data-action="share"><span aria-hidden="true">🔗</span> Compartir</button></li>
        <li><button type="button" class="link-btn" data-action="report"><span aria-hidden="true">⚑</span> Reportar un problema</button></li>
      </ul>

      <section class="block" aria-labelledby="h-reports">
        <h3 id="h-reports" class="section-title">Reportes de la comunidad ${reports.length ? `<span class="count">${reports.length}</span>` : ''}</h3>
        ${reports.length ? `<ul class="report-items">${reports.map((r) => `
          <li class="report-item ${r.status}">
            <div><strong>${esc(REPORT_TYPES[r.type] || 'Reporte')}</strong>
              <span class="status-pill ${r.status}">${r.status === 'abierto' ? 'Abierto' : 'Resuelto'}</span></div>
            ${r.text ? `<p>${esc(r.text)}</p>` : ''}
            <small>${fmtDate(r.date)}</small>
            ${r.status === 'abierto' ? `<button type="button" class="text-btn" data-resolve="${r.id}">Marcar como resuelto</button>` : ''}
          </li>`).join('')}</ul>` : '<p class="muted">Sin reportes. ¿Notaste algo? Avísale a la comunidad.</p>'}
        <form id="form-report" class="inline-form" hidden>
          <label class="field"><span>¿Qué problema encontraste?</span>
            <select name="type" required>${Object.entries(REPORT_TYPES).map(([k, v]) => `<option value="${k}">${esc(v)}</option>`).join('')}</select>
          </label>
          <label class="field"><span>Detalles</span><textarea name="text" rows="2" maxlength="300" placeholder="Ej. La rampa está bloqueada por una jardinera."></textarea></label>
          <div class="form-row">
            <button type="button" class="btn btn-ghost btn-small" data-action="cancel-report">Cancelar</button>
            <button type="submit" class="btn btn-small">Enviar reporte</button>
          </div>
        </form>
      </section>

      <section class="block" aria-labelledby="h-reviews">
        <h3 id="h-reviews" class="section-title">Reseñas ${avg !== null ? `<span class="avg">${starsHtml(avg)} ${avg.toFixed(1)} · ${reviews.length}</span>` : ''}</h3>
        ${reviews.length ? `<ul class="review-items">${reviews.map((r) => `
          <li><div class="review-head"><strong>${esc(r.author)}</strong> ${starsHtml(r.rating)}</div>
          ${r.text ? `<p>${esc(r.text)}</p>` : ''}<small>${fmtDate(r.date)}</small></li>`).join('')}</ul>`
          : '<p class="muted">Aún no hay reseñas. ¡Sé la primera persona en opinar!</p>'}

        <form id="form-review" class="inline-form">
          <h4>Escribe una reseña</h4>
          <fieldset class="star-input">
            <legend>¿Qué tan accesible te pareció? *</legend>
            ${[5, 4, 3, 2, 1].map((n) => `<input type="radio" id="star${n}" name="rating" value="${n}" required><label for="star${n}" title="${n} estrella${n > 1 ? 's' : ''}">★<span class="sr-only"> ${n} estrella${n > 1 ? 's' : ''}</span></label>`).join('')}
          </fieldset>
          <label class="field"><span>Tu nombre (opcional)</span><input name="author" maxlength="40" placeholder="Anónimo"></label>
          <label class="field"><span>Comentario</span><textarea name="text" rows="3" maxlength="400" placeholder="Cuéntanos cómo fue tu experiencia."></textarea></label>
          <button type="submit" class="btn btn-small">Publicar reseña</button>
        </form>
      </section>

      <p class="source">Agregado por la comunidad · ${fmtDate(p.createdAt)}</p>
    `;

    $('#view-list').hidden = true;
    view.hidden = false;
    $('#panel .panel-body').scrollTop = 0;
    $('#detail-name').focus({ preventScroll: true });

    $('#form-review', view).addEventListener('submit', (e) => {
      e.preventDefault();
      const fd = new FormData(e.target);
      p.reviews.push({
        id: uid(),
        author: (fd.get('author') || '').trim() || 'Anónimo',
        rating: Number(fd.get('rating')),
        text: (fd.get('text') || '').trim(),
        date: today(),
      });
      save();
      refresh();
      toast('¡Gracias por tu reseña!');
    });

    $('#form-report', view).addEventListener('submit', (e) => {
      e.preventDefault();
      const fd = new FormData(e.target);
      p.reports.push({ id: uid(), type: fd.get('type'), text: (fd.get('text') || '').trim(), date: today(), status: 'abierto' });
      save();
      refresh();
      toast('Reporte enviado. ¡Gracias por avisar!');
    });
  }

  $('#view-detail').addEventListener('click', (e) => {
    const p = getPlace(state.selectedId);
    if (!p) return;
    const t = e.target.closest('button');
    if (!t) return;
    const action = t.dataset.action;
    if (action === 'close') closeDetail();
    else if (action === 'share') sharePlace(p);
    else if (action === 'report') {
      const f = $('#form-report');
      f.hidden = false;
      f.scrollIntoView({ behavior: 'smooth', block: 'center' });
      f.querySelector('select').focus({ preventScroll: true });
    } else if (action === 'cancel-report') $('#form-report').hidden = true;
    else if (t.dataset.goto) selectPlace(t.dataset.goto, { fly: true });
    else if (t.dataset.resolve) resolveReport(p, t.dataset.resolve);
  });

  async function sharePlace(p) {
    const url = `${location.origin}${location.pathname}#lugar=${p.id}`;
    try {
      if (navigator.share) await navigator.share({ title: p.name, text: `${p.name} — ${LEVELS[p.level].label}`, url });
      else { await navigator.clipboard.writeText(url); toast('Enlace copiado al portapapeles.'); }
    } catch { /* cancelado */ }
  }

  function resolveReport(p, reportId) {
    const r = p.reports.find((x) => x.id === reportId);
    if (!r) return;
    r.status = 'resuelto';
    save();
    refresh();
    toast('Reporte marcado como resuelto.');
  }

  /* ---------- Agregar lugar ---------- */
  let tempMarker = null;

  function startAddMode() {
    if (state.selectedId) closeDetail(false);
    state.addMode = true;
    document.body.classList.add('add-mode');
    $('#add-banner').hidden = false;
    $('#btn-add-here').focus();
  }
  function stopAddMode() {
    state.addMode = false;
    document.body.classList.remove('add-mode');
    $('#add-banner').hidden = true;
    if (tempMarker) { tempMarker.remove(); tempMarker = null; }
  }

  function openAddDialog(latlng) {
    state.pendingLatLng = latlng;
    if (tempMarker) tempMarker.setLatLng(latlng);
    else tempMarker = L.marker(latlng, { icon: L.divIcon({ className: 'pin-wrap', html: '<div class="pin pin-new">+</div>', iconSize: [36, 36], iconAnchor: [18, 18] }) }).addTo(map);
    $('#add-coords').textContent = `Ubicación: ${latlng.lat.toFixed(5)}, ${latlng.lng.toFixed(5)}`;
    $('#form-add').reset();
    updateLevelHint();
    $('#dlg-add').showModal();
  }

  function buildAddForm() {
    $('#add-category').innerHTML = Object.entries(CATEGORIES).map(([k, c]) => `<option value="${k}">${c.icon} ${esc(c.label)}</option>`).join('');
    $('#add-level').insertAdjacentHTML('beforeend', LEVEL_ORDER.map((k) => `<option value="${k}">${esc(LEVELS[k].label)}</option>`).join(''));
    $('#add-features').innerHTML = Object.entries(FEATURES).map(([k, f]) => `
      <div class="tri" role="radiogroup" aria-label="${esc(f.label)}">
        <span class="tri-label"><span aria-hidden="true">${f.icon}</span> ${esc(f.label)}</span>
        <span class="tri-opts">
          <label><input type="radio" name="f_${k}" value="true"> Sí</label>
          <label><input type="radio" name="f_${k}" value="false"> No</label>
          <label><input type="radio" name="f_${k}" value="" checked> No sé</label>
        </span>
      </div>`).join('');
    $('#form-add').addEventListener('change', updateLevelHint);
  }

  function readAddFeatures(fd) {
    const out = {};
    for (const k of Object.keys(FEATURES)) {
      const v = fd.get(`f_${k}`);
      out[k] = v === 'true' ? true : v === 'false' ? false : null;
    }
    return out;
  }

  function updateLevelHint() {
    const fd = new FormData($('#form-add'));
    const lvl = suggestLevel(readAddFeatures(fd));
    $('#add-level').options[0].textContent = `Calcular automáticamente (${LEVELS[lvl].short})`;
  }

  $('#form-add').addEventListener('submit', (e) => {
    e.preventDefault();
    const fd = new FormData(e.target);
    const features = readAddFeatures(fd);
    const levelSel = fd.get('level');
    const place = {
      id: uid(),
      name: fd.get('name').trim(),
      category: fd.get('category'),
      level: levelSel === 'auto' ? suggestLevel(features) : levelSel,
      address: (fd.get('address') || '').trim(),
      lat: state.pendingLatLng.lat,
      lng: state.pendingLatLng.lng,
      features,
      description: (fd.get('description') || '').trim(),
      reviews: [],
      reports: [],
      createdAt: today(),
    };
    state.places.push(place);
    save();
    $('#dlg-add').close();
    stopAddMode();
    refresh();
    selectPlace(place.id);
    toast('¡Lugar agregado! Gracias por contribuir.');
  });

  map.on('click', (e) => { if (state.addMode) openAddDialog(e.latlng); });
  $('#btn-add').addEventListener('click', () => (state.addMode ? stopAddMode() : startAddMode()));
  $('#btn-add-here').addEventListener('click', () => openAddDialog(map.getCenter()));
  $('#btn-add-cancel').addEventListener('click', stopAddMode);

  /* ---------- Reportes (vista global) ---------- */
  function renderReportsDialog() {
    const status = document.querySelector('input[name="rep-status"]:checked').value;
    const items = state.places.flatMap((p) => p.reports.map((r) => ({ ...r, place: p })))
      .filter((r) => status === 'todos' || r.status === status)
      .sort((a, b) => b.date.localeCompare(a.date));
    $('#reports-list').innerHTML = items.length ? items.map((r) => `
      <li class="report-item ${r.status}">
        <div><strong>${esc(REPORT_TYPES[r.type] || 'Reporte')}</strong>
          <span class="status-pill ${r.status}">${r.status === 'abierto' ? 'Abierto' : 'Resuelto'}</span></div>
        <button type="button" class="link-btn" data-goto="${r.place.id}">${CATEGORIES[r.place.category].icon} ${esc(r.place.name)}</button>
        ${r.text ? `<p>${esc(r.text)}</p>` : ''}
        <small>${fmtDate(r.date)}</small>
        ${r.status === 'abierto' ? `<button type="button" class="text-btn" data-resolve="${r.id}" data-place="${r.place.id}">Marcar como resuelto</button>` : ''}
      </li>`).join('') : '<li class="muted">No hay reportes en esta categoría.</li>';
  }

  $('#btn-reports').addEventListener('click', () => { renderReportsDialog(); $('#dlg-reports').showModal(); });
  document.querySelectorAll('input[name="rep-status"]').forEach((r) => r.addEventListener('change', renderReportsDialog));
  $('#reports-list').addEventListener('click', (e) => {
    const t = e.target.closest('button');
    if (!t) return;
    if (t.dataset.resolve) { resolveReport(getPlace(t.dataset.place), t.dataset.resolve); renderReportsDialog(); }
    else if (t.dataset.goto) { $('#dlg-reports').close(); selectPlace(t.dataset.goto, { fly: true }); }
  });

  /* ---------- Acerca de ---------- */
  $('#btn-about').addEventListener('click', () => $('#dlg-about').showModal());
  $('#btn-reset').addEventListener('click', () => {
    if (!confirm('¿Borrar los lugares, reseñas y reportes agregados y volver a los datos de ejemplo?')) return;
    state.places = structuredClone(SAMPLE_PLACES);
    save();
    $('#dlg-about').close();
    closeDetail(false);
    refresh();
    toast('Datos de ejemplo restablecidos.');
  });

  /* ---------- Diálogos: cerrar ---------- */
  document.querySelectorAll('dialog').forEach((d) => {
    d.addEventListener('click', (e) => {
      if (e.target.closest('[data-close]') || e.target === d) d.close();
    });
  });

  document.addEventListener('keydown', (e) => {
    if (e.key !== 'Escape' || document.querySelector('dialog[open]')) return;
    if (state.addMode) stopAddMode();
    else if (state.selectedId) closeDetail();
  });

  /* ---------- Render general ---------- */
  function refresh() {
    renderMarkers();
    renderList();
    renderLegend();
    renderReportsBadge();
    const p = state.selectedId && getPlace(state.selectedId);
    if (p) renderDetail(p);
  }

  map.on('moveend', () => { if (!state.selectedId && !state.userLatLng) renderList(); });

  /* ---------- Inicio ---------- */
  load();
  buildFilters();
  buildAddForm();
  refresh();
  const m = location.hash.match(/lugar=([\w-]+)/);
  if (m && getPlace(m[1])) selectPlace(m[1], { fly: true });
})();

'use strict';

window.HT = (() => {
  const $ = (id) => document.getElementById(id);
  const stageLabels = {
    APPLIED: 'Applied', SHORTLISTED: 'Shortlisted', ASSESSMENT: 'Assessment',
    TECHNICAL_INTERVIEW: 'Technical interview', HR_INTERVIEW: 'HR interview', OFFER_RECEIVED: 'Offer received',
    ACCEPTED: 'Accepted', REJECTED: 'Rejected', WITHDRAWN: 'Withdrawn'
  };
  const sources = {REFERRAL: 'Referral', LINKEDIN: 'LinkedIn', COMPANY_WEBSITE: 'Company website', CAMPUS: 'Campus', OTHER: 'Other'};
  const states = {SCHEDULED: 'Scheduled', COMPLETED: 'Completed', CANCELLED: 'Cancelled'};
  const modes = {ONLINE: 'Online', PHONE: 'Phone', IN_PERSON: 'In person'};
  const colors = {
    APPLIED: 'blue', SHORTLISTED: 'teal', ASSESSMENT: 'amber', TECHNICAL_INTERVIEW: 'violet',
    HR_INTERVIEW: 'violet', OFFER_RECEIVED: 'teal', ACCEPTED: 'teal', REJECTED: 'red', WITHDRAWN: 'slate',
    SCHEDULED: 'blue', COMPLETED: 'teal', CANCELLED: 'slate', REVIEW: 'amber'
  };
  const zone = document.body.dataset.zone || 'UTC';
  const today = document.body.dataset.today;
  const screen = document.body.dataset.screen;
  const initial = JSON.parse(document.body.dataset.initial || 'null');
  const params = () => new URLSearchParams(window.location.search);

  function h(tag, attributes = {}, ...children) {
    const el = document.createElement(tag);
    for (const [name, value] of Object.entries(attributes)) {
      if (value === null || value === undefined || value === false) continue;
      if (name.startsWith('on') && typeof value === 'function') el.addEventListener(name.slice(2), value);
      else if (name === 'class') el.className = value;
      else el.setAttribute(name, value === true ? '' : value);
    }
    for (const child of children.flat(Infinity)) {
      if (child !== null && child !== undefined && child !== false) el.append(child);
    }
    return el;
  }

  function icon(name) {
    const ns = 'http://www.w3.org/2000/svg';
    const svg = document.createElementNS(ns, 'svg');
    svg.classList.add('icon');
    svg.setAttribute('aria-hidden', 'true');
    const use = document.createElementNS(ns, 'use');
    use.setAttribute('href', '#i-' + name);
    svg.append(use);
    return svg;
  }

  const stage = (value) => stageLabels[value] || '—';
  function chip(value) {
    const label = stageLabels[value] || states[value] || (value === 'REVIEW' ? 'Needs review' : value);
    return h('span', {class: 'chip ' + (colors[value] || 'slate')},
      h('span', {class: 'stage-mark ' + (colors[value] || 'slate'), 'aria-hidden': 'true'}), label);
  }

  const link = (label, href, kind = 'ghost', glyph) =>
    h('a', {href, class: 'button ' + kind}, glyph && icon(glyph), label);
  const button = (label, fn, kind = 'ghost', glyph) =>
    h('button', {type: 'button', class: 'button ' + kind, onclick: fn}, glyph && icon(glyph), label);
  const iconButton = (label, glyph, fn) =>
    h('button', {type: 'button', class: 'icon-button', title: label, 'aria-label': label, onclick: fn}, icon(glyph));
  const iconLink = (label, glyph, href) =>
    h('a', {href, class: 'icon-button', title: label, 'aria-label': label}, icon(glyph));
  const empty = (glyph, title, message, action) =>
    h('div', {class: 'empty'}, h('span', {class: 'metric-icon teal'}, icon(glyph)),
      h('strong', {}, title), message && h('p', {}, message), action);

  function day(value, options = {day: 'numeric', month: 'short', year: 'numeric'}) {
    if (!value) return '—';
    return new Intl.DateTimeFormat(undefined, {...options, timeZone: 'UTC'})
      .format(new Date(value + 'T12:00:00Z'));
  }

  function moment(value) {
    if (!value) return '—';
    return new Intl.DateTimeFormat(undefined, {dateStyle: 'medium', timeStyle: 'short', timeZone: zone}).format(new Date(value));
  }

  const wallFormatter = new Intl.DateTimeFormat('en-CA', {
    timeZone: zone, year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hourCycle: 'h23'
  });

  function wall(value) {
    const part = Object.fromEntries(wallFormatter.formatToParts(new Date(value)).map((p) => [p.type, p.value]));
    return part.year.padStart(4, '0') + '-' + part.month + '-' + part.day + 'T' + part.hour + ':' + part.minute;
  }

  function instant(local) {
    const target = Date.parse(local + ':00Z');
    if (!Number.isFinite(target)) throw new Error('Choose a valid interview date and time.');
    let guess = target;
    for (let i = 0; i < 4; i++) {
      const drift = target - Date.parse(wall(guess) + ':00Z');
      if (drift === 0) {
        const possible = [-120, -90, -60, -30, 0, 30, 60, 90, 120]
          .map((minutes) => guess + minutes * 60000).filter((candidate) => wall(candidate) === local);
        if (possible.length > 1) throw new Error('This time occurs twice in your time zone. Choose an unambiguous time.');
        return new Date(guess).toISOString();
      }
      guess += drift;
    }
    throw new Error('That local time falls in a clock change. Choose another time.');
  }

  const rounded = (value) => new Intl.NumberFormat(undefined, {maximumFractionDigits: 1}).format(value);
  const percent = (value) => rounded(value) + '%';
  const dateOnly = (value) => wall(value).slice(0, 10);

  function options(el, entries, blank, value) {
    el.replaceChildren();
    if (blank !== null && blank !== undefined) el.append(h('option', {value: ''}, blank));
    for (const [id, label] of Object.entries(entries)) el.append(h('option', {value: id}, label));
    if (value !== null && value !== undefined) el.value = value;
    return el;
  }

  function field(label, name, type, value, config = {}) {
    const {entries, blank, hint, full, ...attrs} = config;
    let control;
    if (type === 'select') control = options(h('select', {name, ...attrs}), entries, blank, value);
    else if (type === 'textarea') {
      control = h('textarea', {name, rows: 4, ...attrs});
      control.value = value ?? '';
    } else if (type === 'checkbox') {
      control = h('input', {type, name, ...attrs});
      control.checked = Boolean(value);
    } else {
      control = h('input', {name, type, ...attrs});
      if (type !== 'file') control.value = value ?? '';
    }
    return h('label', {class: [type === 'checkbox' ? 'checkbox' : '', full ? 'full' : ''].join(' ')},
      type === 'checkbox' ? control : h('span', {}, label), type === 'checkbox' ? label : control,
      hint && h('small', {}, hint));
  }

  function values(form) {
    return Object.fromEntries([...new FormData(form)].map(([key, val]) =>
      [key, typeof val === 'string' ? val.trim() || null : val]));
  }

  function setFilter(form, urlParams = params()) {
    for (const input of form.elements) {
      if (input.name && urlParams.has(input.name)) input.value = urlParams.get(input.name);
    }
  }

  function query(form) {
    const result = new URLSearchParams();
    for (const [key, raw] of new FormData(form)) {
      const value = raw.trim();
      if (value && !(key === 'sort' && value === 'updated')) result.set(key, value);
    }
    return result;
  }

  function url(path, queryParams) {
    return path + (queryParams && queryParams.size ? '?' + queryParams : '');
  }

  let accessToken;
  let refresh;
  const loginError = () => new Error('Your session has expired. Sign in again to continue.');
  async function issueToken() {
    if (accessToken) return accessToken;
    if (!refresh) {
      const csrf = document.querySelector('meta[name="csrf-token"]')?.content;
      const header = document.querySelector('meta[name="csrf-header"]')?.content;
      if (!csrf || !header) throw loginError();
      refresh = fetch('/auth/token', {method: 'POST', headers: {[header]: csrf}, redirect: 'manual'})
        .then(async (response) => {
          if (!response.ok) throw loginError();
          accessToken = (await response.json()).token;
          return accessToken;
        }).finally(() => { refresh = null; });
    }
    return refresh;
  }

  async function api(path, {method = 'GET', body, raw = false} = {}) {
    for (let attempt = 0; attempt < 2; attempt++) {
      const currentToken = await issueToken();
      const headers = {Authorization: 'Bearer ' + currentToken, Accept: raw ? '*/*' : 'application/json'};
      const multipart = body instanceof FormData;
      if (body !== undefined && !multipart) headers['Content-Type'] = 'application/json';
      const response = await fetch(path, {method, headers, credentials: 'omit',
        body: body === undefined || multipart ? body : JSON.stringify(body)});
      if (response.status === 401 && attempt === 0) {
        if (accessToken === currentToken) accessToken = null;
        continue;
      }
      if (!response.ok) {
        const error = await response.json().catch(() => ({}));
        const err = new Error(error.message || 'The request could not be completed.');
        err.fields = error.fieldErrors;
        err.status = response.status;
        throw err;
      }
      if (raw) return response;
      return response.status === 204 ? null : response.json();
    }
    throw loginError();
  }

  function showError(target, err, form) {
    if (!target) return;
    if (form) {
      for (const el of form.elements) el.removeAttribute('aria-invalid');
      form.querySelectorAll('.field-error').forEach((el) => el.remove());
    }
    target.hidden = !err;
    target.textContent = err ? err.message : '';
    if (!err) return;
    for (const [name, message] of Object.entries(err.fields || {})) {
      const control = form?.elements.namedItem(name);
      if (control?.closest('label')) {
        control.setAttribute('aria-invalid', 'true');
        control.closest('label').append(h('small', {class: 'field-error danger-text'}, message));
      }
    }
  }

  async function pending(control, task) {
    if (control?.disabled) return;
    if (control) {
      control.disabled = true;
      control.setAttribute('aria-busy', 'true');
    }
    try { return await task(); }
    finally {
      if (control) {
        control.disabled = false;
        control.removeAttribute('aria-busy');
      }
    }
  }

  function toast(message) {
    const el = h('div', {class: 'toast'}, icon('check'), message);
    $('toasts').append(el);
    window.setTimeout(() => el.remove(), 4400);
  }

  function flash(message) {
    sessionStorage.setItem('hiretrail-flash', message);
  }

  function modal({title, description, content, submitLabel = 'Save', intent = 'primary', submit}) {
    const dialog = $('modal');
    if (dialog.open) dialog.close();
    const error = h('div', {class: 'notice error', role: 'alert', hidden: true});
    const submitControl = h('button', {type: 'submit', class: 'button ' + intent}, submitLabel);
    const form = h('form', {onsubmit: async (event) => {
      event.preventDefault();
      showError(error, null, form);
      await pending(submitControl, async () => {
        try {
          await submit(form);
          dialog.close();
        } catch (err) { showError(error, err, form); }
      });
    }},
    content, error, h('div', {class: 'form-actions'},
      button('Cancel', () => dialog.close()), submitControl));
    dialog.replaceChildren(h('header', {class: 'panel-heading'},
      h('h2', {id: 'modal-title'}, title), iconButton('Close dialog', 'close', () => dialog.close())),
      description && h('p', {class: 'modal-description'}, description), form);
    dialog.showModal();
    return form;
  }

  function confirm(title, description, submitLabel, submit, danger = false) {
    return modal({title, description, submitLabel, submit, intent: danger ? 'danger' : 'primary'});
  }

  function rows(items, renderer, emptyNode) {
    if (!items.length) return emptyNode;
    const fragment = document.createDocumentFragment();
    fragment.append(...items.map(renderer));
    return fragment;
  }

  function row(glyph, title, subtitle, href, tail, color = 'teal') {
    const text = href ? h('a', {class: 'row-text', href}, title, subtitle && h('small', {}, subtitle))
      : h('div', {class: 'row-text'}, h('strong', {}, title), subtitle && h('small', {}, subtitle));
    return h('div', {class: 'row-item'}, h('span', {class: 'metric-icon ' + color}, icon(glyph)), text, tail);
  }

  function roundRow(round) {
    const date = dateOnly(round.scheduledAt);
    return h('div', {class: 'row-item'},
      h('span', {class: 'mini-calendar', 'aria-hidden': 'true'}, h('small', {}, day(date, {month: 'short'})),
        h('strong', {}, Number(date.slice(8)))),
      h('a', {class: 'row-text', href: '/interviews/' + round.id}, round.company + ' · ' + round.roundName,
        h('small', {}, moment(round.scheduledAt) + ' · ' + modes[round.mode])),
      chip(round.needsReview ? 'REVIEW' : round.state));
  }

  function details(items) {
    return h('dl', {class: 'detail-grid'}, items.map(([key, value, full]) =>
      h('div', {class: full ? 'full' : null}, h('dt', {}, key), h('dd', {class: full ? 'wrap-text' : null}, value ?? '—'))));
  }

  function safeLink(value, label = value) {
    if (!value) return null;
    try {
      const parsed = new URL(value);
      if (['http:', 'https:'].includes(parsed.protocol)) {
        return h('a', {href: parsed.href, target: '_blank', rel: 'noopener noreferrer', class: 'inline-link'}, label);
      }
    } catch (_) { /* A location or other plain text. */ }
    return value;
  }

  function bell(actions) {
    const count = actions.overdue.length + actions.dueToday.length
      + actions.upcomingInterviews.filter((round) => dateOnly(round.scheduledAt) === actions.today).length;
    $('bell-dot').hidden = count === 0;
    $('bell-dot').parentElement.setAttribute('aria-label', count === 0 ? 'Notifications' : 'Notifications, ' + count + ' due today or overdue');
  }

  async function choices() {
    const applications = [];
    let page = 0;
    do {
      const result = await api('/api/applications?size=100&page=' + page);
      applications.push(...result.content);
      if (++page >= result.totalPages) break;
    } while (true);
    return Object.fromEntries(applications.map((a) => [a.id, a.company + ' · ' + a.role]));
  }

  if ($('nav-toggle')) {
    const toggle = $('nav-toggle');
    function nav(open) {
      document.body.classList.toggle('nav-open', open);
      $('sidebar-backdrop').hidden = !open;
      toggle.setAttribute('aria-expanded', String(open));
      if (!open && document.activeElement?.closest('#sidebar')) toggle.focus();
      if (open) $('sidebar').querySelector('nav a').focus();
    }
    toggle.addEventListener('click', () => nav(toggle.getAttribute('aria-expanded') === 'false'));
    $('sidebar-backdrop').addEventListener('click', () => nav(false));
    document.addEventListener('keydown', (e) => { if (e.key === 'Escape' && document.body.classList.contains('nav-open')) nav(false); });
    document.addEventListener('click', (e) => {
      const account = document.querySelector('.account-menu[open]');
      if (account && !account.contains(e.target)) account.open = false;
    });
    $('logout-form').addEventListener('submit', () => { accessToken = null; });
    const message = sessionStorage.getItem('hiretrail-flash');
    if (message) {
      sessionStorage.removeItem('hiretrail-flash');
      toast(message);
    }
    const dictionaries = {sources, stages: stageLabels};
    document.querySelectorAll('select[data-options]').forEach((el) => options(el, dictionaries[el.dataset.options], el.dataset.empty));
    if (screen === 'dashboard') bell(initial.actionCenter);
    else if (screen !== 'actions') api('/api/action-center').then(bell).catch(() => {});
  }

  return {$, h, icon, chip, link, button, iconButton, iconLink, empty, day, moment, wall, instant, dateOnly,
    rounded, percent, fields: field, options, values, setFilter, query, url, api, showError, pending, toast, flash,
    modal, confirm, rows, row, roundRow, details, safeLink, bell, choices, stage, stageLabels, sources, modes, states,
    colors, screen, initial, params, zone, today};
})();

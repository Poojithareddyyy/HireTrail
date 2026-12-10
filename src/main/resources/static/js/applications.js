'use strict';

(() => {
  const t = window.HT;
  const {$, h} = t;

  function deleteApplication(app, after) {
    t.confirm('Delete application?', 'Remove ' + app.role + ' at ' + app.company
      + ' and its status history, interview rounds, questions and saved offers.', 'Delete application', async () => {
      await t.api('/api/applications/' + app.id, {method: 'DELETE'});
      await after();
    }, true);
  }

  function stageChange(app, stage, after) {
    t.modal({title: 'Change stage to ' + t.stage(stage) + '?', description: app.company + ' · ' + app.role,
      content: t.fields('Status note (optional)', 'note', 'textarea', '', {maxlength: 2000}),
      submitLabel: 'Save stage', submit: async (form) => {
        await t.api('/api/applications/' + app.id + '/status', {method: 'PATCH', body: {status: stage, note: t.values(form).note}});
        await after();
      }});
  }

  function appFormFields(app = {}, resumes = []) {
    return [
      t.fields('Company *', 'company', 'text', app.company, {required: true, maxlength: 150, placeholder: 'e.g. Acme'}),
      t.fields('Role *', 'role', 'text', app.role, {required: true, maxlength: 150, placeholder: 'e.g. Java developer'}),
      t.fields('Applied date *', 'appliedDate', 'date', app.appliedDate || t.today, {required: true, min: '1900-01-01', max: t.today}),
      t.fields('Source *', 'source', 'select', app.source, {required: true, entries: t.sources, blank: 'Choose source'}),
      t.fields('Job URL', 'jobUrl', 'url', app.jobUrl, {maxlength: 1000, placeholder: 'https://'}),
      t.fields('Location', 'location', 'text', app.location, {maxlength: 180}),
      t.fields('Expected salary', 'expectedSalary', 'number', app.expectedSalary, {min: 0, max: 999999999999.99, step: 0.01}),
      t.fields('Follow-up date', 'followUpDate', 'date', app.followUpDate),
      t.fields('Resume version', 'resumeId', 'select', app.resumeId,
        {entries: Object.fromEntries(resumes.map((r) => [r.id, r.label + ' · ' + t.day(r.versionDate || t.dateOnly(r.createdAt))])),
          blank: 'No resume linked'}),
      t.fields('Referral name', 'referralName', 'text', app.referralName, {maxlength: 150}),
      t.fields('Referral contact', 'referralContact', 'text', app.referralContact, {maxlength: 200}),
      t.fields('Job description', 'jdText', 'textarea', app.jdText, {maxlength: 20000, full: true}),
      t.fields('Notes', 'notes', 'textarea', app.notes, {maxlength: 12000, full: true})
    ];
  }

  function applicationPayload(form) {
    const values = t.values(form);
    const input = {};
    for (const key of ['company', 'role', 'appliedDate', 'source', 'jobUrl', 'location', 'followUpDate',
      'resumeId', 'referralName', 'referralContact', 'jdText', 'notes', 'expectedSalary']) input[key] = values[key] ?? null;
    input.resumeId = input.resumeId ? Number(input.resumeId) : null;
    input.expectedSalary = input.expectedSalary ?? null;
    input.allowDuplicate = Boolean(form.elements.allowDuplicate?.checked);
    return input;
  }

  function formScreen() {
    const {application, resumes} = t.initial;
    const form = $('application-form');
    $('application-fields').replaceChildren(...appFormFields(application, resumes));
    if (application) $('application-cancel').href = '/applications/' + application.id;
    form.onsubmit = (event) => {
      event.preventDefault();
      t.pending(event.submitter, async () => {
        t.showError($('page-error'), null, form);
        try {
          const path = '/api/applications' + (application ? '/' + application.id : '');
          const saved = await t.api(path, {method: application ? 'PUT' : 'POST', body: applicationPayload(form)});
          t.flash(application ? 'Application updated.' : 'Application added.');
          window.location.assign('/applications/' + saved.id);
        } catch (err) {
          if (err.status === 409 && err.message.includes('company, role')) $('duplicate').hidden = false;
          t.showError($('page-error'), err, form);
        }
      });
    };
  }

  function nextAction(app) {
    if (app.followUpDate && !app.followUpCompleted && !['ACCEPTED', 'REJECTED', 'WITHDRAWN'].includes(app.status)) {
      return 'Follow up ' + t.day(app.followUpDate, {day: 'numeric', month: 'short'});
    }
    return '—';
  }

  function applicationList() {
    const form = $('application-filters');
    let result = t.initial;
    let filters = t.params();
    let board = filters.get('view') === 'board';
    t.setFilter(form, filters);

    async function refresh(next, trigger) {
      t.showError($('page-error'), null, form);
      await t.pending(trigger, async () => {
        $('application-results').setAttribute('aria-busy', 'true');
        try {
          result = await t.api(t.url('/api/applications', next));
          if (result.page > 0 && result.page >= result.totalPages) {
            next.set('page', Math.max(0, result.totalPages - 1));
            result = await t.api(t.url('/api/applications', next));
          }
          filters = next;
          if (board) filters.set('view', 'board');
          window.history.replaceState(null, '', t.url('/applications', filters));
          render();
        } catch (err) { t.showError($('page-error'), err, form); }
        finally { $('application-results').removeAttribute('aria-busy'); }
      });
    }

    function controls(app) {
      return h('div', {class: 'cluster table-actions'},
        t.iconLink('View ' + app.company, 'external', '/applications/' + app.id),
        t.iconLink('Edit ' + app.company, 'edit', '/applications/' + app.id + '/edit'),
        t.iconButton('Delete ' + app.company, 'trash', () => deleteApplication(app, async () => {
          await refresh(new URLSearchParams(filters));
          t.toast('Application deleted.');
        })));
    }

    function table() {
      return h('div', {class: 'table-scroll'}, h('table', {}, h('thead', {}, h('tr', {},
        ['Company / Role', 'Source', 'Applied date', 'Stage', 'Next action', 'Actions'].map((label) => h('th', {scope: 'col'}, label)))),
      h('tbody', {}, result.content.map((app) => h('tr', {},
        h('td', {}, h('a', {href: '/applications/' + app.id, class: 'row-text'}, app.company, h('small', {}, app.role))),
        h('td', {}, t.sources[app.source]), h('td', {}, t.day(app.appliedDate)), h('td', {}, t.chip(app.status)),
        h('td', {}, nextAction(app)), h('td', {}, controls(app)))))));
    }

    function boardView() {
      return h('div', {class: 'board'}, Object.keys(t.stageLabels).map((key) => {
        const items = result.content.filter((app) => app.status === key);
        return h('section', {class: 'board-column'},
          h('h3', {}, t.stage(key) + ' · ' + items.length),
          items.map((app) => h('article', {class: 'board-card'},
            h('a', {class: 'row-text', href: '/applications/' + app.id}, app.company, h('small', {}, app.role)),
            h('small', {}, t.day(app.appliedDate) + (nextAction(app) !== '—' ? ' · ' + nextAction(app) : '')),
            controls(app))));
      }));
    }

    function render() {
      $('application-count').textContent = result.totalElements + (result.totalElements === 1 ? ' application' : ' applications')
        + (board && result.totalPages > 1 ? ' · Board shows this page' : '');
      $('list-view').setAttribute('aria-pressed', String(!board));
      $('board-view').setAttribute('aria-pressed', String(board));
      $('application-results').replaceChildren(result.content.length ? (board ? boardView() : table()) :
        t.empty('applications', 'No applications found', 'Add a new role or change your filters.',
          t.link('Add application', '/applications/new', 'ghost', 'plus')));
      const bar = $('pagination');
      bar.replaceChildren();
      if (result.totalPages > 1) {
        const previous = t.iconButton('Previous page', 'left', (event) => go(result.page - 1, event.currentTarget));
        const next = t.iconButton('Next page', 'right', (event) => go(result.page + 1, event.currentTarget));
        previous.disabled = result.page <= 0;
        next.disabled = result.page >= result.totalPages - 1;
        bar.append(previous, h('span', {}, 'Page ' + (result.page + 1) + ' of ' + result.totalPages), next);
      }
    }

    function go(page, trigger) {
      const next = new URLSearchParams(filters);
      if (page) next.set('page', page);
      else next.delete('page');
      refresh(next, trigger);
    }

    function switchView(value) {
      board = value;
      if (board) filters.set('view', 'board');
      else filters.delete('view');
      window.history.replaceState(null, '', t.url('/applications', filters));
      render();
    }

    $('list-view').onclick = () => switchView(false);
    $('board-view').onclick = () => switchView(true);
    form.onsubmit = (e) => { e.preventDefault(); refresh(t.query(form), e.submitter); };
    form.onreset = () => setTimeout(() => {
      for (const input of form.elements) if (input.name) input.value = input.name === 'sort' ? 'updated' : '';
      refresh(new URLSearchParams(), form.querySelector('button[type="submit"]'));
    }, 0);
    render();
  }

  function detailScreen() {
    let data = t.initial;
    let app = data.application;
    const root = '/api/applications/' + app.id;
    async function refresh(message) {
      data = await t.api(root);
      app = data.application;
      render();
      t.toast(message);
      t.api('/api/action-center').then(t.bell).catch(() => {});
    }

    function followUp() {
      const caption = app.followUpDate ? t.day(app.followUpDate) + (app.followUpCompleted ? ' · Completed' : '') : 'No reminder set';
      const controls = [
        t.button(app.followUpDate ? 'Reschedule' : 'Set date', () => {
          t.modal({title: 'Set follow-up date', content: t.fields('Follow-up date', 'date', 'date', app.followUpDate || t.today, {required: true}),
            submitLabel: 'Save date', submit: async (form) => {
              await t.api(root + '/follow-up', {method: 'PATCH', body: t.values(form)});
              await refresh('Follow-up date saved.');
            }});
        }, 'ghost', 'calendar')
      ];
      if (app.followUpDate && !app.followUpCompleted) controls.push(t.button('Mark done', () => {
        t.confirm('Complete follow-up?', 'Mark this reminder as done.', 'Mark done', async () => {
          await t.api(root + '/follow-up', {method: 'PATCH', body: {completed: true}});
          await refresh('Follow-up completed.');
        });
      }, 'ghost', 'check'));
      return h('div', {class: 'stack'}, h('p', {}, caption), h('div', {class: 'cluster'}, controls));
    }

    function render() {
      const visited = new Map(data.history.map((item) => [item.newStatus, item]));
      $('application-badge').replaceChildren(t.chip(app.status));
      $('stages').replaceChildren(h('div', {class: 'stage-checklist'}, Object.keys(t.stageLabels).map((key) => {
        const isCurrent = app.status === key;
        const item = visited.get(key);
        return h('button', {class: 'stage-control' + (isCurrent ? ' current' : ''), type: 'button',
          'aria-current': isCurrent ? 'step' : null, onclick: () => {
            if (isCurrent) { t.toast(t.stage(key) + ' is the current stage.'); return; }
            stageChange(app, key, () => refresh('Stage updated.'));
          }},
        h('span', {class: 'check-box', 'aria-hidden': 'true'}, item && t.icon('check')),
        h('span', {}, t.stage(key), h('small', {}, isCurrent ? 'Current stage' : item ? t.moment(item.changedAt) : 'Not recorded')));
      })));
      $('history').replaceChildren(h('ol', {class: 'timeline'}, data.history.map((entry) =>
        h('li', {}, h('strong', {}, entry.previousStatus ? t.stage(entry.previousStatus) + ' → ' + t.stage(entry.newStatus) : t.stage(entry.newStatus)),
          h('small', {}, t.moment(entry.changedAt)), entry.note && h('p', {class: 'wrap-text'}, entry.note)))));
      $('application-meta').replaceChildren(t.details([
        ['Company', app.company], ['Applied date', t.day(app.appliedDate)], ['Source', t.sources[app.source]],
        ['Location', app.location], ['Expected salary', app.expectedSalary === null ? null : String(app.expectedSalary)],
        ['Job URL', t.safeLink(app.jobUrl, 'Open job listing')],
        ['Resume version', app.resumeId ? h('a', {href: '/resumes/' + app.resumeId + '/download', class: 'inline-link'}, app.resumeLabel) : null],
        ['Referral', [app.referralName, app.referralContact].filter(Boolean).join(' · ') || null],
        ['Job description', app.jdText, true], ['Notes', app.notes, true]
      ]));
      $('application-follow-up').replaceChildren(followUp());
      $('application-rounds').replaceChildren(t.rows(data.interviews, t.roundRow,
        t.empty('calendar', 'No interview rounds', 'Schedule a round when you have a date and time.')));
    }

    $('delete-application').onclick = () => deleteApplication(app, () => {
      t.flash('Application deleted.');
      window.location.assign('/applications');
    });
    $('add-interview').onclick = () => t.editRound({appId: app.id, after: () => refresh('Interview scheduled.')});
    render();
  }

  t.applicationPayload = applicationPayload;
  t.appFormFields = appFormFields;
  if (t.screen === 'applications') applicationList();
  if (t.screen === 'application-form') formScreen();
  if (t.screen === 'application') detailScreen();
})();

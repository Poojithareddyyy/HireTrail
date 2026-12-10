'use strict';

(() => {
  const t = window.HT;
  const {$, h, fields} = t;
  const error = $('page-error');

  function referrals() {
    let items = t.initial;
    async function refresh(message) {
      items = await t.api('/api/referrals');
      render();
      t.toast(message);
    }

    function edit(referral) {
      t.modal({title: referral ? 'Edit referral' : 'Add referral',
        content: h('div', {class: 'form-grid'},
          fields('Company *', 'company', 'text', referral?.company, {required: true, maxlength: 150}),
          fields('Contact name *', 'contactName', 'text', referral?.contactName, {required: true, maxlength: 150}),
          fields('Contact details', 'contactDetails', 'text', referral?.contactDetails, {maxlength: 200, full: true}),
          fields('Contact date *', 'contactDate', 'date', referral?.contactDate || t.today, {required: true}),
          fields('Follow-up date', 'followUpDate', 'date', referral?.followUpDate),
          fields('Follow-up notes', 'notes', 'textarea', referral?.notes, {maxlength: 8000, full: true})),
        submitLabel: 'Save referral', submit: async (form) => {
          await t.api('/api/referrals' + (referral ? '/' + referral.id : ''),
            {method: referral ? 'PUT' : 'POST', body: t.values(form)});
          await refresh(referral ? 'Referral updated.' : 'Referral added.');
        }});
    }

    function render() {
      $('referral-list').replaceChildren(items.length ? h('div', {class: 'resume-grid'}, items.map((r) =>
        h('article', {class: 'card panel resume-card'},
          h('span', {class: 'metric-icon teal'}, t.icon('link')),
          h('div', {}, h('h2', {}, r.company), h('p', {class: 'muted'}, r.contactName)),
          t.details([['Contact details', r.contactDetails, true], ['Contact date', t.day(r.contactDate)],
            ['Follow-up date', t.day(r.followUpDate)], ['Follow-up notes', r.notes, true]]),
          h('div', {class: 'cluster'}, t.button('Edit', () => edit(r), 'ghost', 'edit'),
            t.iconButton('Delete referral for ' + r.company, 'trash', () => t.confirm('Delete referral?',
              'Remove the contact and follow-up notes for ' + r.company + '.', 'Delete referral', async () => {
                await t.api('/api/referrals/' + r.id, {method: 'DELETE'});
                await refresh('Referral deleted.');
              }, true)))))) :
        t.empty('link', 'No referrals saved', 'Add a contact when you have a referral to follow up on.'));
    }

    $('add-referral').onclick = () => edit();
    render();
  }

  function offers() {
    let items = t.initial;
    const currency = (o) => o.salaryAnnual === null ? '—' :
      new Intl.NumberFormat(undefined, {style: 'currency', currency: o.currency, currencyDisplay: 'code'}).format(o.salaryAnnual);
    async function refresh(message) {
      items = await t.api('/api/offers');
      render();
      t.toast(message);
    }

    async function edit(offer) {
      t.showError(error);
      try {
        const choices = offer ? null : await t.choices();
        if (choices && !Object.keys(choices).length) {
          t.modal({title: 'Add an application first', description: 'An offer needs an application to link to.',
            content: t.link('New application', '/applications/new'), submitLabel: 'Done', submit: () => {}});
          return;
        }
        t.modal({title: offer ? 'Edit offer' : 'Add offer',
          content: h('div', {class: 'form-grid'},
            choices && fields('Application *', 'applicationId', 'select', null, {entries: choices, blank: 'Choose application', required: true, full: true}),
            fields('Annual salary', 'salaryAnnual', 'number', offer?.salaryAnnual, {min: 0, max: 999999999999.99, step: 0.01}),
            fields('Currency *', 'currency', 'text', offer?.currency, {required: true, pattern: '[A-Za-z]{3}', maxlength: 3, placeholder: 'USD'}),
            fields('Location', 'location', 'text', offer?.location, {maxlength: 180}),
            fields('Employment type', 'employmentType', 'text', offer?.employmentType, {maxlength: 80, placeholder: 'e.g. Full-time'}),
            fields('Joining date', 'joiningDate', 'date', offer?.joiningDate),
            fields('Terms & notes', 'notes', 'textarea', offer?.notes, {maxlength: 8000, full: true})),
          submitLabel: 'Save offer', submit: async (form) => {
            const body = t.values(form);
            const path = offer ? '/api/offers/' + offer.id : '/api/applications/' + body.applicationId + '/offers';
            delete body.applicationId;
            await t.api(path, {method: offer ? 'PUT' : 'POST', body});
            await refresh(offer ? 'Offer updated.' : 'Offer added.');
          }});
      } catch (err) { t.showError(error, err); }
    }

    function render() {
      const groups = new Map();
      for (const offer of items) {
        if (!groups.has(offer.currency)) groups.set(offer.currency, []);
        groups.get(offer.currency).push(offer);
      }
      $('offer-list').replaceChildren(groups.size ? h('div', {class: 'stack'}, [...groups.entries()].map(([code, records]) =>
        h('section', {class: 'card panel'},
          h('header', {class: 'panel-heading'}, h('div', {}, h('h2', {}, code + ' offers'),
            h('p', {}, records.length + (records.length === 1 ? ' saved offer' : ' saved offers')))),
          h('div', {class: 'offer-grid'}, records.map((o) => h('article', {class: 'offer-column'},
            h('h3', {}, h('a', {href: '/applications/' + o.applicationId, class: 'inline-link'}, o.company)),
            h('p', {class: 'muted'}, o.role),
            h('strong', {class: 'offer-salary'}, currency(o)),
            t.details([['Location', o.location], ['Employment type', o.employmentType], ['Joining date', t.day(o.joiningDate)],
              ['Terms & notes', o.notes, true]]),
            h('div', {class: 'cluster spaced'}, t.button('Edit', () => edit(o), 'ghost', 'edit'),
              t.iconButton('Delete offer from ' + o.company, 'trash', () => t.confirm('Delete offer?',
                'Remove the saved offer terms for ' + o.company + '.', 'Delete offer', async () => {
                  await t.api('/api/offers/' + o.id, {method: 'DELETE'});
                  await refresh('Offer deleted.');
                }, true))))))))) :
        t.empty('gift', 'No offers saved', 'Add an offer from one of your tracked applications.'));
    }

    $('add-offer').onclick = (event) => t.pending(event.currentTarget, () => edit());
    render();
  }

  function csv() {
    const form = $('csv-form');
    const preview = $('csv-preview');
    const empty = () => t.empty('upload', 'No rows previewed', 'Choose a CSV to check rows before import.');
    preview.replaceChildren(empty());

    function showRows({rows}) {
      const checks = [];
      const tableRows = rows.map((item) => {
        const check = h('input', {type: 'checkbox', 'aria-label': 'Import row ' + item.row, disabled: item.errors.length > 0});
        check.checked = !item.errors.length && !item.duplicate;
        checks.push([check, item]);
        return h('tr', {}, h('td', {}, check), h('td', {}, item.row),
          h('td', {}, item.application?.company || '—'), h('td', {}, item.application?.role || '—'),
          h('td', {}, t.sources[item.application?.source] || '—'),
          h('td', {}, item.errors.length ? h('span', {class: 'danger-text'}, item.errors.join(' ')) :
            t.chip(item.duplicate ? 'Possible duplicate' : 'Ready')));
      });
      const submit = t.button('Import selected rows', () => t.pending(submit, async () => {
        t.showError(error);
        try {
          const selected = checks.filter(([check]) => check.checked).map(([, row]) => ({
            ...row.application, allowDuplicate: row.duplicate
          }));
          if (!selected.length) throw new Error('Select at least one valid row.');
          const created = await t.api('/api/applications/import', {method: 'POST', body: {rows: selected}});
          t.flash('Imported ' + created.length + (created.length === 1 ? ' application.' : ' applications.'));
          window.location.assign('/applications');
        } catch (err) { t.showError(error, err); }
      }), 'primary');
      preview.replaceChildren(h('div', {class: 'table-scroll'}, h('table', {},
        h('thead', {}, h('tr', {}, ['Import', 'Row', 'Company', 'Role', 'Source', 'Review'].map((label) =>
          h('th', {scope: 'col'}, label)))), h('tbody', {}, tableRows))),
      h('div', {class: 'form-actions'}, submit));
    }

    form.elements.file.onchange = () => { t.showError(error); preview.replaceChildren(empty()); };
    form.onsubmit = (event) => {
      event.preventDefault();
      t.pending(event.submitter, async () => {
        t.showError(error);
        try {
          const file = form.elements.file.files[0];
          if (!file || file.size > 256 * 1024) throw new Error('Choose a CSV file up to 256 KB.');
          const text = await file.text();
          const data = await t.api('/api/applications/import/preview', {method: 'POST', body: {text}});
          if (form.elements.file.files[0] === file) showRows(data);
        } catch (err) { t.showError(error, err); }
      });
    };
  }

  if (t.screen === 'referrals') referrals();
  if (t.screen === 'offers') offers();
  if (t.screen === 'import') csv();
})();

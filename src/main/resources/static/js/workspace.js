'use strict';

(() => {
  const t = window.HT;
  const {$, h, fields} = t;

  function resumes() {
    let items = t.initial;
    async function refresh(message) {
      items = await t.api('/api/resumes');
      render();
      t.toast(message);
    }

    function render() {
      $('resume-list').replaceChildren(items.length ? h('div', {class: 'resume-grid'}, items.map((r) =>
        h('article', {class: 'card panel resume-card'},
          h('span', {class: 'metric-icon violet'}, t.icon('file')),
          h('div', {}, h('h2', {}, r.label), h('small', {}, r.originalFilename + ' · '
            + t.day(r.versionDate || t.dateOnly(r.createdAt)) + ' · ' + t.rounded(r.sizeBytes / 1024) + ' KB')),
          h('div', {class: 'resume-stats'},
            h('div', {}, h('strong', {}, r.usageCount), h('small', {}, 'Linked applications')),
            h('div', {}, h('strong', {}, t.percent(r.shortlistRate)),
              h('small', {}, r.usageCount ? r.everShortlisted + ' of ' + r.usageCount + ' shortlisted' : 'No linked applications'))),
          h('div', {class: 'cluster'},
            t.link('Download PDF', '/resumes/' + r.id + '/download', 'ghost', 'download'),
            t.iconButton('Delete ' + r.label, 'trash', () => t.confirm('Delete this resume?',
              r.usageCount ? 'This version is linked to ' + r.usageCount + ' application(s). Unlink it before deleting.'
                : 'Remove this version from your resume vault.', 'Delete resume', async () => {
                await t.api('/api/resumes/' + r.id, {method: 'DELETE'});
                await refresh('Resume deleted.');
              }, true))))))
        : t.empty('file', 'No resumes uploaded', 'Upload a PDF and link that version when you record an application.'));
    }

    $('upload-resume').onclick = () => t.modal({title: 'Upload resume PDF',
      content: h('div', {class: 'form-grid'},
        fields('Version label *', 'label', 'text', null, {required: true, maxlength: 100, placeholder: 'e.g. Java developer · Dec 2026'}),
        fields('Version date', 'versionDate', 'date', t.today),
        fields('PDF file *', 'file', 'file', null, {accept: '.pdf,application/pdf', required: true, hint: 'PDF format, up to 5 MB', full: true})),
      submitLabel: 'Upload PDF', submit: async (form) => {
        const body = new FormData(form);
        if (!body.get('versionDate')) body.delete('versionDate');
        if (body.get('file').size > 5 * 1024 * 1024) throw new Error('Choose a PDF up to 5 MB.');
        await t.api('/api/resumes', {method: 'POST', body});
        await refresh('Resume uploaded.');
      }});
    render();
  }

  function profile() {
    const user = t.initial;
    const form = $('profile-form');
    const profileFields = $('profile-fields');
    const timezone = fields('Time zone *', 'timezone', 'text', user.timezone, {
      required: true, maxlength: 80, list: 'timezones', hint: 'Use an IANA zone such as Asia/Kolkata or America/New_York.'
    });
    profileFields.replaceChildren(
      fields('Full name *', 'name', 'text', user.name, {required: true, maxlength: 100}),
      fields('Email', 'email', 'email', user.email, {readonly: true}),
      timezone,
      fields('Weekly application goal', 'weeklyGoal', 'number', user.weeklyGoal, {min: 0, max: 1000, step: 1, hint: 'Leave blank to clear the goal.'}),
      h('datalist', {id: 'timezones'}, ['UTC', ...(Intl.supportedValuesOf?.('timeZone') || [])].map((zone) => h('option', {value: zone}))));
    form.onsubmit = (event) => {
      event.preventDefault();
      t.pending(event.submitter, async () => {
        const data = t.values(form);
        t.showError($('page-error'), null, form);
        try {
          await t.api('/api/me/preferences', {method: 'PATCH', body: {
            name: data.name, timezone: data.timezone, weeklyGoal: Number(data.weeklyGoal || 0)
          }});
          t.flash('Preferences saved.');
          window.location.reload();
        } catch (err) { t.showError($('page-error'), err, form); }
      });
    };
  }

  function capture() {
    const preview = $('capture-preview');
    const review = $('capture-review');
    const error = $('page-error');
    let previewedText;
    let applications = {};
    const initialReview = () => t.empty('bolt', 'Ready when you paste a message',
      'Preview the details, edit the fields, then confirm what to save.');
    review.replaceChildren(initialReview());
    $('capture-example').onclick = () => {
      preview.elements.text.value = 'Shortlisted for Java Developer at Acme. Technical interview on 15 December 2026 at 11:00 AM.';
      preview.elements.text.focus();
    };

    preview.elements.text.addEventListener('input', () => {
      if (previewedText === preview.elements.text.value) return;
      if (review.querySelector('form') && !review.dataset.partial) {
        review.replaceChildren(t.empty('bolt', 'The text has changed', 'Preview the updated message to review its details.'));
      }
    });

    preview.onsubmit = (event) => {
      event.preventDefault();
      const input = preview.elements.text.value;
      t.pending(event.submitter, async () => {
        t.showError(error);
        try {
          const [parsed, choices] = await Promise.all([
            t.api('/api/quick-capture/preview', {method: 'POST', body: {text: input}}),
            t.choices()
          ]);
          applications = choices;
          if (preview.elements.text.value !== input) return;
          previewedText = input;
          delete review.dataset.partial;
          renderReview(parsed, input);
        } catch (err) { t.showError(error, err); }
      });
    };

    function renderReview(parsed, text) {
      const indicator = (key) => parsed.indicators[key] || 'Extracted from the pasted text';
      const target = fields('Save to', 'target', 'select', 'new', {entries: {new: 'New application', existing: 'Existing application'}, full: true});
      const existing = fields('Existing application *', 'existingId', 'select', null, {entries: applications, blank: 'Choose application', full: true});
      const company = fields('Company *', 'company', 'text', parsed.company, {required: true, maxlength: 150, hint: indicator('company')});
      const role = fields('Role *', 'role', 'text', parsed.role, {required: true, maxlength: 150, hint: indicator('role')});
      const date = fields('Applied date *', 'appliedDate', 'date', null, {required: true, min: '1900-01-01', max: t.today});
      const source = fields('Source *', 'source', 'select', parsed.source, {required: true, entries: t.sources, blank: 'Choose source', hint: indicator('source')});
      const status = fields('Stage to record', 'status', 'select', parsed.status, {entries: t.stageLabels, blank: 'No stage change', hint: indicator('status'), full: true});
      const schedule = fields('Schedule an interview round', 'schedule', 'checkbox', Boolean(parsed.interviewDate && parsed.interviewTime), {full: true});
      const interviewDate = fields('Interview date *', 'interviewDate', 'date', parsed.interviewDate, {hint: indicator('interviewDate')});
      const interviewTime = fields('Interview time *', 'interviewTime', 'time', parsed.interviewTime?.slice(0, 5),
        {hint: indicator('interviewTime') + ' · ' + t.zone});
      const roundName = fields('Round name *', 'roundName', 'text', null, {maxlength: 120});
      const mode = fields('Mode *', 'mode', 'select', '', {entries: t.modes, blank: 'Choose mode'});
      const retain = fields('Keep the pasted text in the job description', 'retain', 'checkbox', false, {full: true});
      const allowDuplicate = fields('Save as a separate application despite the matching company, role and date',
        'allowDuplicate', 'checkbox', false, {full: true});
      allowDuplicate.hidden = true;
      const save = h('button', {type: 'submit', class: 'button primary'}, 'Confirm and save');
      const progress = h('div', {class: 'notice warning', hidden: true});
      const form = h('form', {class: 'form-grid'}, target, existing, company, role, date, source, status,
        schedule, interviewDate, interviewTime, roundName, mode, retain, allowDuplicate,
        h('div', {class: 'full'}, progress), h('div', {class: 'form-actions full'}, save));
      let plan;
      let appId;
      let descriptionSaved = false;
      let stageSaved = false;
      let roundSaved = false;

      function toggle() {
        const isNew = form.elements.target.value === 'new';
        for (const node of [company, role, date, source]) {
          node.hidden = !isNew;
          node.querySelector('input,select').disabled = !isNew;
        }
        existing.hidden = isNew;
        form.elements.existingId.disabled = isNew;
        form.elements.existingId.required = !isNew;
        const hasRound = form.elements.schedule.checked;
        for (const node of [interviewDate, interviewTime, roundName, mode]) {
          node.hidden = !hasRound;
          const control = node.querySelector('input,select');
          control.disabled = !hasRound;
          control.required = hasRound;
        }
      }

      form.elements.target.onchange = toggle;
      form.elements.schedule.onchange = toggle;
      form.onsubmit = (event) => {
        event.preventDefault();
        if (preview.elements.text.value !== previewedText && !plan) {
          t.showError(error, new Error('Preview the current text before saving.'));
          return;
        }
        t.pending(save, async () => {
          t.showError(error, null, form);
          try {
            if (!plan) {
              const values = t.values(form);
              const payload = t.applicationPayload(form);
              let round;
              if (form.elements.schedule.checked) round = {
                roundName: values.roundName, mode: values.mode,
                scheduledAt: t.instant(values.interviewDate + 'T' + values.interviewTime)
              };
              if (values.target === 'existing' && !values.status && !round && !form.elements.retain.checked) {
                throw new Error('Choose a stage change, an interview round or text to retain.');
              }
              plan = {values, payload, round, retainText: form.elements.retain.checked};
            }
            if (!appId && plan.values.target === 'new') {
              if (plan.retainText) plan.payload.jdText = text;
              appId = (await t.api('/api/applications', {method: 'POST', body: plan.payload})).id;
              descriptionSaved = true;
            } else if (!appId) appId = Number(plan.values.existingId);
            const path = '/api/applications/' + appId;
            if (plan.retainText && !descriptionSaved) {
              const {application} = await t.api(path);
              const sections = [application.jdText, text].filter(Boolean);
              if (application.jdText === text || application.jdText?.endsWith('\n\n' + text)) sections.pop();
              await t.api(path, {method: 'PUT', body: {...application, jdText: sections.join('\n\n')}});
              descriptionSaved = true;
            }
            if (plan.values.status && !stageSaved) {
              await t.api(path + '/status', {method: 'PATCH', body: {status: plan.values.status}});
              stageSaved = true;
            }
            if (plan.round && !roundSaved) {
              await t.api(path + '/interviews', {method: 'POST', body: plan.round});
              roundSaved = true;
            }
            t.flash('Quick capture saved.');
            window.location.assign('/applications/' + appId);
          } catch (err) {
            if (appId && (plan.values.target === 'new' || descriptionSaved || stageSaved || roundSaved)) {
              review.dataset.partial = 'true';
              for (const input of form.elements) if (input !== save) input.disabled = true;
              for (const input of preview.elements) input.disabled = true;
              progress.hidden = false;
              progress.replaceChildren('Some changes were saved. ', h('a', {class: 'inline-link', href: '/applications/' + appId},
                'View application'), ' or retry the remaining changes.');
              save.textContent = 'Retry remaining changes';
            } else {
              appId = null;
              plan = null;
              if (err.status === 409 && err.message.includes('company, role')) allowDuplicate.hidden = false;
            }
            t.showError(error, err, form);
          }
        });
      };
      review.replaceChildren(form);
      toggle();
    }
  }

  if (t.screen === 'resumes') resumes();
  if (t.screen === 'profile') profile();
  if (t.screen === 'capture') capture();
})();

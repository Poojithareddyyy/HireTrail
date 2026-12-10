'use strict';

(() => {
  const t = window.HT;
  const {$, h, fields} = t;

  async function editRound({appId, round, after}) {
    try {
      const applications = appId || round ? null : await t.choices();
      if (applications && !Object.keys(applications).length) {
        t.modal({title: 'Add an application first', description: 'An interview round belongs to a tracked application.',
          content: t.link('New application', '/applications/new', 'ghost', 'plus'),
          submitLabel: 'Done', submit: () => {}});
        return;
      }
      t.showError($('page-error'), null);
      const values = [
        applications && fields('Application *', 'applicationId', 'select', null, {
          entries: applications, blank: 'Choose an application', required: true, full: true
        }),
        fields('Round name *', 'roundName', 'text', round?.roundName, {required: true, maxlength: 120, placeholder: 'e.g. Technical screen'}),
        fields('Mode *', 'mode', 'select', round?.mode || 'ONLINE', {entries: t.modes, required: true}),
        fields('Date and time *', 'scheduledAt', 'datetime-local', round ? t.wall(round.scheduledAt) : '', {
          required: true, hint: t.zone, full: true
        }),
        fields('Meeting link or location', 'meetingLinkOrLocation', 'text', round?.meetingLinkOrLocation, {maxlength: 1000, full: true}),
        fields('Preparation notes', 'preparationNotes', 'textarea', round?.preparationNotes, {maxlength: 8000, full: true}),
        round && fields('Interview feedback', 'feedback', 'textarea', round.feedback, {maxlength: 8000, full: true})
      ];
      t.modal({
        title: round ? 'Edit interview' : 'Schedule interview', content: h('div', {class: 'form-grid'}, values),
        submitLabel: round ? 'Save changes' : 'Schedule round', submit: async (form) => {
          const body = t.values(form);
          body.scheduledAt = round && body.scheduledAt === t.wall(round.scheduledAt) ? round.scheduledAt : t.instant(body.scheduledAt);
          const app = appId || body.applicationId;
          delete body.applicationId;
          const result = await t.api(round ? '/api/interviews/' + round.id : '/api/applications/' + app + '/interviews',
            {method: round ? 'PUT' : 'POST', body});
          await after(result);
        }
      });
    } catch (err) { t.showError($('page-error'), err); }
  }

  const badge = (round) => t.chip(round.needsReview ? 'REVIEW' : round.state);

  function interviewList() {
    let items = t.initial;
    const filter = $('interview-filter');
    let selection = null;
    let month = t.today.slice(0, 7) + '-01';
    filter.value = t.params().get('view') || 'all';
    if (!filter.value) filter.value = 'all';
    $('interview-zone').textContent = 'Times shown in ' + t.zone;

    function shown() {
      const upcoming = (r) => r.state === 'SCHEDULED' && !r.needsReview;
      if (filter.value === 'upcoming') return items.filter(upcoming);
      if (filter.value === 'review') return items.filter((r) => r.needsReview);
      if (filter.value !== 'all') return items.filter((r) => r.state === filter.value);
      return [...items.filter(upcoming), ...items.filter((r) => !upcoming(r))];
    }

    function calendar() {
      $('calendar-title').textContent = t.day(month, {month: 'long', year: 'numeric'});
      const first = new Date(month + 'T12:00:00Z');
      const [year, m] = month.split('-').map(Number);
      const last = new Date(Date.UTC(year, m, 0, 12)).getUTCDate();
      const grid = h('div', {class: 'cal-grid'},
        ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'].map((day) => h('span', {class: 'cal-label'}, day)));
      for (let i = 0, leading = (first.getUTCDay() + 6) % 7; i < leading; i++) grid.append(h('span', {'aria-hidden': 'true'}));
      for (let n = 1; n <= last; n++) {
        const date = month.slice(0, 8) + String(n).padStart(2, '0');
        const rounds = items.filter((r) => t.dateOnly(r.scheduledAt) === date);
        const colorKeys = [...new Set(rounds.map((r) => r.needsReview ? 'REVIEW' : r.state))];
        grid.append(h(rounds.length ? 'button' : 'span', {
          class: 'cal-day' + (date === t.today ? ' today' : ''), type: rounds.length ? 'button' : null,
          'aria-pressed': rounds.length ? String(selection === date) : null,
          'aria-label': rounds.length ? t.day(date) + ', ' + rounds.length + (rounds.length === 1 ? ' interview' : ' interviews') : null,
          onclick: rounds.length ? () => { selection = selection === date ? null : date; calendar(); } : null
        }, n, colorKeys.length ? h('span', {class: 'cal-dots', 'aria-hidden': 'true'},
          colorKeys.map((key) => h('span', {class: 'stage-mark ' + t.colors[key]}))) : null));
      }
      $('calendar').replaceChildren(grid, h('div', {class: 'cluster spaced calendar-legend'},
        ['SCHEDULED', 'COMPLETED', 'CANCELLED', 'REVIEW'].map(t.chip)));
      $('calendar-selection').replaceChildren();
      if (selection) $('calendar-selection').append(h('h3', {class: 'spaced'}, t.day(selection)),
        ...items.filter((r) => t.dateOnly(r.scheduledAt) === selection).map(t.roundRow));
    }

    function render() {
      $('interview-list').replaceChildren(t.rows(shown(), t.roundRow,
        t.empty('calendar', 'No interviews in this view', 'Scheduled, completed and cancelled rounds appear here.')));
      calendar();
    }

    function changeMonth(direction) {
      const date = new Date(month + 'T12:00:00Z');
      date.setUTCMonth(date.getUTCMonth() + direction);
      month = date.toISOString().slice(0, 10);
      selection = null;
      calendar();
    }

    $('calendar-prev').onclick = () => changeMonth(-1);
    $('calendar-next').onclick = () => changeMonth(1);
    filter.onchange = () => {
      window.history.replaceState(null, '', filter.value === 'all' ? '/interviews' : '/interviews?view=' + filter.value);
      render();
    };
    $('add-interview').onclick = (event) => t.pending(event.currentTarget, () => editRound({after: async (round) => {
      items = await t.api('/api/interviews');
      month = t.dateOnly(round.scheduledAt).slice(0, 7) + '-01';
      selection = t.dateOnly(round.scheduledAt);
      filter.value = 'all';
      window.history.replaceState(null, '', '/interviews');
      render();
      t.toast('Interview scheduled.');
      t.api('/api/action-center').then(t.bell).catch(() => {});
    }}));
    render();
  }

  function editQuestion(interviewId, question, after) {
    t.modal({title: question ? 'Edit question' : 'Add interview question',
      content: h('div', {class: 'form-grid'},
        fields('Topic *', 'topic', 'text', question?.topic, {maxlength: 120, required: true, placeholder: 'e.g. Spring MVC'}),
        fields('Improvement tag', 'improvementTopic', 'text', question?.improvementTopic, {maxlength: 120, placeholder: 'e.g. SQL joins'}),
        fields('Question *', 'question', 'textarea', question?.question, {maxlength: 8000, required: true, full: true}),
        fields('Answer', 'answer', 'textarea', question?.answer, {maxlength: 12000, full: true}),
        fields('Improvement notes', 'improvementNotes', 'textarea', question?.improvementNotes, {maxlength: 8000, full: true}),
        fields('Feedback', 'feedback', 'textarea', question?.feedback, {maxlength: 8000, full: true})),
      submitLabel: question ? 'Save changes' : 'Save question',
      submit: async (form) => {
        await t.api(question ? '/api/questions/' + question.id : '/api/interviews/' + interviewId + '/questions',
          {method: question ? 'PUT' : 'POST', body: t.values(form)});
        await after(question ? 'Question updated.' : 'Question added.');
      }});
  }

  function questionCards(questions, after) {
    if (!questions.length) return t.empty('book', 'No questions found', 'Save questions from a completed interview or change your search.');
    return h('div', {class: 'question-list'}, questions.map((q) => h('details', {class: 'question-card'},
      h('summary', {}, t.chip(q.topic), q.question),
      h('p', {class: 'muted'}, q.company + ' · ' + q.role + ' · ',
        h('a', {class: 'inline-link', href: '/interviews/' + q.interviewId}, q.roundName)),
      t.details([['Answer', q.answer, true], ['Improvement notes', q.improvementNotes, true],
        ['Feedback', q.feedback, true], ['Improvement tag', q.improvementTopic]]),
      h('div', {class: 'cluster'}, t.button('Edit', () => editQuestion(q.interviewId, q, after), 'ghost', 'edit'),
        t.button('Delete', () => t.confirm('Delete this question?', 'Remove the question and its saved answer.',
          'Delete question', async () => {
            await t.api('/api/questions/' + q.id, {method: 'DELETE'});
            await after('Question deleted.');
          }, true), 'ghost', 'trash')))));
  }

  function interviewDetail() {
    let {interview: round, questions} = t.initial;
    const path = '/api/interviews/' + round.id;
    const finish = async (message) => {
      [round, questions] = await Promise.all([t.api(path), t.api(path + '/questions')]);
      render();
      t.toast(message);
      t.api('/api/action-center').then(t.bell).catch(() => {});
    };

    function change(state, title, text, submitLabel, success) {
      t.confirm(title, text, submitLabel, async () => {
        await t.api(path, {method: 'PATCH', body: {state}});
        await finish(success);
      });
    }

    function reschedule() {
      t.modal({title: 'Reschedule interview', description: 'Times are shown in ' + t.zone + '.',
        content: fields('New date and time *', 'scheduledAt', 'datetime-local', t.wall(round.scheduledAt), {required: true}),
        submitLabel: 'Save new time', submit: async (form) => {
          await t.api(path, {method: 'PATCH', body: {scheduledAt: t.instant(t.values(form).scheduledAt)}});
          await finish('Interview rescheduled.');
        }});
    }

    function render() {
      $('round-badge').replaceChildren(badge(round));
      document.querySelector('.page-heading h1').textContent = round.roundName;
      $('round-subtitle').replaceChildren(h('a', {href: '/applications/' + round.applicationId, class: 'inline-link'},
        round.company + ' · ' + round.role));
      $('round-controls').replaceChildren(...[
        round.state !== 'COMPLETED' && t.button('Reschedule', reschedule, 'ghost', 'calendar'),
        round.state === 'SCHEDULED' && t.button('Cancel round', () => change('CANCELLED', 'Cancel interview?',
          'The cancelled round will stay in your history.', 'Cancel interview', 'Interview cancelled.'), 'ghost', 'close'),
        round.state === 'SCHEDULED' && t.button('Mark completed', () => change('COMPLETED', 'Complete this interview?',
          'After completion you can save questions and takeaways.', 'Mark completed', 'Interview completed.'), 'primary', 'check'),
        t.iconButton('Delete interview', 'trash', () => t.confirm('Delete interview?', 'Remove this round and its saved questions.',
          'Delete interview', async () => {
            await t.api(path, {method: 'DELETE'});
            t.flash('Interview deleted.');
            window.location.assign('/interviews');
          }, true))].filter(Boolean));
      $('round-details').replaceChildren(t.details([
        ['Date and time', t.moment(round.scheduledAt) + ' · ' + t.zone], ['Mode', t.modes[round.mode]],
        ['Meeting link or location', t.safeLink(round.meetingLinkOrLocation), true],
        ['Preparation notes', round.preparationNotes, true], ['Feedback', round.feedback, true]
      ]));
      $('add-question').hidden = round.state !== 'COMPLETED';
      $('round-questions').replaceChildren(round.state !== 'COMPLETED' && !questions.length
        ? t.empty('book', 'Complete the round first', 'Mark the interview completed to add questions.')
        : questionCards(questions, finish));
    }

    $('edit-interview').onclick = () => editRound({round, after: () => finish('Interview updated.')});
    $('add-question').onclick = () => editQuestion(round.id, null, finish);
    render();
  }

  function knowledge() {
    const form = $('knowledge-filters');
    let queries = t.params();
    let questions = t.initial.questions;
    t.options(form.elements.interviewId, Object.fromEntries(t.initial.interviews.map((r) =>
      [r.id, r.company + ' · ' + r.roundName + ' · ' + t.day(t.dateOnly(r.scheduledAt))])), 'All interviews');
    t.setFilter(form);

    function render() {
      $('questions').replaceChildren(questionCards(questions, async (message) => {
        await search(queries);
        t.toast(message);
      }));
      const tags = new Map();
      for (const {improvementTopic: value} of questions) {
        if (!value) continue;
        const key = value.toLocaleLowerCase();
        const existing = tags.get(key) || {label: value, count: 0};
        existing.count++;
        tags.set(key, existing);
      }
      $('skill-gaps').replaceChildren(tags.size
        ? h('div', {class: 'cluster'}, [...tags.values()].sort((a, b) => b.count - a.count)
          .map(({label, count}) => t.chip(label + ' · ' + count)))
        : t.empty('target', 'No improvement tags in this view', 'Add a tag to a saved question to count it here.'));
    }

    async function search(next, trigger) {
      t.showError($('page-error'), null, form);
      await t.pending(trigger, async () => {
        try {
          questions = await t.api(t.url('/api/questions', next));
          queries = next;
          window.history.replaceState(null, '', t.url('/knowledge-bank', next));
          render();
        } catch (err) { t.showError($('page-error'), err, form); }
      });
    }

    form.onsubmit = (e) => { e.preventDefault(); search(t.query(form), e.submitter); };
    form.onreset = () => setTimeout(() => {
      [...form.elements].filter((input) => input.name).forEach((input) => { input.value = ''; });
      search(new URLSearchParams(), form.querySelector('button[type=submit]'));
    }, 0);
    render();
  }

  t.editRound = editRound;
  if (t.screen === 'interviews') interviewList();
  if (t.screen === 'interview') interviewDetail();
  if (t.screen === 'knowledge') knowledge();
})();

'use strict';

(() => {
  const t = window.HT;
  const {$, h} = t;
  if (!['dashboard', 'analytics', 'actions'].includes(t.screen)) return;
  const dashboard = t.screen === 'dashboard';
  const form = $('cohort-filters');
  const error = $('page-error');
  let filters = t.params();
  let data = t.initial;

  function filteredLink(path, options = {}) {
    const query = new URLSearchParams();
    ['from', 'to', 'source'].forEach((key) => { if (filters.has(key)) query.set(key, filters.get(key)); });
    Object.entries(options).forEach(([key, value]) => query.set(key, value));
    return t.url(path, query);
  }

  function metric(label, count, caption, glyph, color, href) {
    const node = h(href ? 'a' : 'div', {class: 'metric-card', href},
      h('span', {class: 'metric-icon ' + color}, t.icon(glyph)),
      h('span', {class: 'metric-label'}, label), h('strong', {}, count), h('small', {}, caption));
    if (href) {
      const arrow = t.icon('external');
      arrow.classList.add('metric-arrow');
      node.append(arrow);
    }
    return node;
  }

  function metrics() {
    $('metrics').replaceChildren(
      metric('Total applications', data.total, 'In this view', 'applications', 'blue', filteredLink('/applications')),
      metric('Ever shortlisted', data.everShortlisted, 'Recorded in history', 'star', 'teal', filteredLink('/applications', {metric: 'shortlisted'})),
      dashboard
        ? metric('Upcoming interviews', data.upcomingCount, 'All applications', 'calendar', 'violet', '/interviews?view=upcoming')
        : metric('Interviewed', data.interviewed, t.percent(data.rates.interview) + ' of applications', 'calendar', 'violet',
          filteredLink('/applications', {metric: 'interviewed'})),
      metric('Offers received', data.offersReceived, t.percent(data.rates.offer) + ' of applications', 'gift', 'amber',
        filteredLink('/applications', {metric: 'offers'})),
      metric('Currently rejected', data.rejected, 'Current stage', 'close', 'red',
        filteredLink('/applications', {status: 'REJECTED'})),
      metric('Shortlist rate', t.percent(data.rates.shortlist), data.total ? 'Of applications in view' : 'No applications in view',
        'chart', 'teal', dashboard ? filteredLink('/analytics') : null)
    );
  }

  function bar(label, count, total, color, href) {
    return h(href ? 'a' : 'div', {class: 'pipeline-row', href, 'aria-label': label + ': ' + count},
      h('span', {class: 'pipeline-name'}, h('span', {class: 'stage-mark ' + color, 'aria-hidden': 'true'}), label),
      h('span', {class: 'progress-track', 'aria-hidden': 'true'},
        h('span', {class: 'progress-fill ' + color, style: 'width:' + (total ? 100 * count / total : 0) + '%'})),
      h('strong', {}, count));
  }

  function pipeline() {
    $('pipeline').replaceChildren(...Object.keys(t.stageLabels).map((stage) =>
      bar(t.stage(stage), data.currentStatusCounts[stage] || 0, data.total, t.colors[stage],
        filteredLink('/applications', {status: stage}))));
  }

  function followRow(app, today, compact = false) {
    const caption = 'Due ' + t.day(app.followUpDate) + ' · ' + app.role;
    const late = app.followUpDate < today;
    return t.row('clock', app.company, caption, '/applications/' + app.id,
      compact ? t.chip(late ? 'Overdue' : 'Due today') :
        h('div', {class: 'cluster'},
          t.iconButton('Mark follow-up done for ' + app.company, 'check', () => complete(app)),
          t.iconButton('Reschedule follow-up for ' + app.company, 'calendar', () => reschedule(app))),
      late ? 'amber' : 'teal');
  }

  function renderDashboard() {
    metrics();
    pipeline();
    const a = data.actionCenter;
    t.bell(a);
    const pending = [...a.overdue, ...a.dueToday];
    const todayRounds = a.upcomingInterviews.filter((round) => t.dateOnly(round.scheduledAt) === a.today);
    const actionRows = [...pending.slice(0, 3).map((app) => followRow(app, a.today, true)),
      ...todayRounds.slice(0, 3).map(t.roundRow)];
    $('dashboard-actions').replaceChildren(...(actionRows.length ? actionRows :
      [t.empty('check', 'You’re caught up', 'Follow-ups due today, overdue reminders and today’s interviews will appear here.')]));
    $('recent').replaceChildren(t.rows(data.recentApplications, (app) =>
      t.row('applications', app.company, app.role, '/applications/' + app.id, t.chip(app.status), 'blue'),
    t.empty('applications', 'No applications in this view', 'Add a role to start tracking your progress.',
      t.link('Add application', '/applications/new', 'ghost', 'plus'))));
    $('upcoming').replaceChildren(t.rows(data.upcomingInterviews, t.roundRow,
      t.empty('calendar', 'No upcoming rounds', 'Scheduled interviews will appear here.', t.link('View interviews', '/interviews'))));
  }

  function breakdown(items, names) {
    if (!items.length) return t.empty('chart', 'No versions linked', 'Upload a resume and link it to an application.');
    return h('div', {class: 'table-scroll'}, h('table', {},
      h('thead', {}, h('tr', {}, names.map((name) => h('th', {scope: 'col'}, name)))),
      h('tbody', {}, items.map((b) => h('tr', {},
        h('td', {}, t.sources[b.label] || b.label), h('td', {}, b.total),
        h('td', {}, b.everShortlisted + ' · ' + t.percent(b.rates.shortlist)),
        h('td', {}, b.interviewed + ' · ' + t.percent(b.rates.interview)),
        h('td', {}, b.offersReceived + ' · ' + t.percent(b.rates.offer)))))));
  }

  function renderAnalytics() {
    metrics();
    pipeline();
    $('analytics-empty').hidden = data.total !== 0;
    $('funnel').replaceChildren(
      bar('Applied cohort', data.total, data.total, 'blue'),
      bar('Ever shortlisted', data.everShortlisted, data.total, 'teal', filteredLink('/applications', {metric: 'shortlisted'})),
      bar('Interviewed', data.interviewed, data.total, 'violet', filteredLink('/applications', {metric: 'interviewed'})),
      bar('Offers received', data.offersReceived, data.total, 'amber', filteredLink('/applications', {metric: 'offers'}))
    );
    const max = Math.max(1, ...data.weeklyTrend.map((week) => week.total));
    $('weekly').replaceChildren(data.weeklyTrend.length ? h('div', {class: 'week-chart', role: 'list', 'aria-label': 'Applications per week'},
      data.weeklyTrend.map((week) => h('div', {
        class: 'week-column', role: 'listitem', title: t.day(week.start) + ': ' + week.total + ' applications',
        'aria-label': t.day(week.start) + ': ' + week.total + ' applications'
      }, h('span', {class: 'week-bar', style: 'height:' + (week.total ? 100 * week.total / max : 3) + '%'}),
      h('small', {}, t.day(week.start, {month: 'short', day: 'numeric'}))))) :
      t.empty('chart', 'No weeks in this view'));
    const response = data.averageResponseDays === null ? 'No recorded response yet' : data.averageResponseDays + ' days';
    const prior = Object.entries(data.lastStageBeforeRejection);
    $('responses').replaceChildren(t.row('clock', response, 'Average response time · ' + data.responseSampleSize + ' recorded responses'),
      h('h3', {class: 'spaced'}, 'Last stage before rejection'),
      prior.length ? h('div', {class: 'pipeline spaced'}, prior.map(([key, count]) =>
        bar(t.stageLabels[key] || 'No prior stage recorded', count, data.rejected, t.colors[key] || 'slate'))) :
        h('p', {class: 'muted'}, 'No currently rejected applications in this view.'));
    const headings = ['Applications', 'Shortlisted', 'Interviewed', 'Offers'];
    $('source-breakdown').replaceChildren(breakdown(data.sourceBreakdown, ['Source', ...headings]));
    $('resume-breakdown').replaceChildren(breakdown(data.resumeBreakdown, ['Resume version', ...headings]));
  }

  async function refreshActions(message) {
    data = await t.api('/api/action-center');
    renderActions();
    t.toast(message);
  }

  function complete(app) {
    t.confirm('Complete follow-up?', 'Mark the reminder for ' + app.company + ' as done.', 'Mark done', async () => {
      await t.api('/api/applications/' + app.id + '/follow-up', {method: 'PATCH', body: {completed: true}});
      await refreshActions('Follow-up completed.');
    });
  }

  function reschedule(app) {
    t.modal({title: 'Reschedule follow-up', description: app.company + ' · ' + app.role,
      content: t.fields('Follow-up date', 'date', 'date', app.followUpDate, {required: true}),
      submitLabel: 'Save date', submit: async (form) => {
        await t.api('/api/applications/' + app.id + '/follow-up', {method: 'PATCH', body: t.values(form)});
        await refreshActions('Follow-up rescheduled.');
      }});
  }

  function renderActions() {
    t.bell(data);
    const lists = [['Overdue', data.overdue], ['Today', data.dueToday], ['Planned', data.planned]];
    $('follow-ups').replaceChildren(...(lists.some(([, items]) => items.length) ?
      lists.filter(([, items]) => items.length).map(([label, items]) => h('div', {class: 'follow-group'},
        h('h3', {}, label), items.map((app) => followRow(app, data.today)))) :
      [t.empty('check', 'No open reminders', 'Add a follow-up date to an active application.', t.link('View applications', '/applications'))]));
    $('stagnant').replaceChildren(t.rows(data.stagnant, ({application, days, threshold}) =>
      t.row('clock', application.company, application.role + ' · ' + days + ' days since the last status change',
        '/applications/' + application.id, t.chip(threshold + '+ days'), 'amber'),
    t.empty('target', 'No applications need a stage review', 'Applications without progress for at least seven days appear here.')));
    $('action-interviews').replaceChildren(t.rows(data.upcomingInterviews, t.roundRow, t.empty('calendar', 'No upcoming interviews')));
    const goal = data.weeklyGoal;
    $('weekly-goal').replaceChildren(goal.target ? h('div', {},
      h('p', {class: 'goal-value'}, goal.completed + ' / ' + goal.target),
      h('div', {class: 'progress-track', role: 'progressbar', 'aria-label': 'Weekly application goal',
        'aria-valuemin': '0', 'aria-valuemax': goal.target, 'aria-valuenow': Math.min(goal.completed, goal.target)},
      h('div', {class: 'progress-fill', style: 'width:' + Math.min(100, 100 * goal.completed / goal.target) + '%'})),
      h('small', {}, 'Week of ' + t.day(goal.weekStart))) :
      t.empty('target', goal.completed + (goal.completed === 1 ? ' application' : ' applications') + ' this week',
        'Set a target to see your progress here.', t.link('Set weekly goal', '/profile')));
  }

  if (t.screen === 'actions') {
    renderActions();
    return;
  }

  const render = dashboard ? renderDashboard : renderAnalytics;
  t.setFilter(form, filters);
  if (dashboard) {
    const toggle = $('filter-toggle');
    form.hidden = !filters.size;
    toggle.setAttribute('aria-expanded', String(!form.hidden));
    toggle.onclick = () => {
      form.hidden = !form.hidden;
      toggle.setAttribute('aria-expanded', String(!form.hidden));
    };
  }

  async function apply(next, submit) {
    t.showError(error, null, form);
    await t.pending(submit, async () => {
      try {
        data = await t.api(t.url(dashboard ? '/api/dashboard' : '/api/analytics', next));
        filters = next;
        window.history.replaceState(null, '', t.url(window.location.pathname, next));
        render();
      } catch (err) { t.showError(error, err, form); }
    });
  }

  form.onsubmit = (e) => { e.preventDefault(); apply(t.query(form), e.submitter); };
  form.onreset = () => setTimeout(() => { [...form.elements].filter((input) => input.name).forEach((input) => { input.value = ''; });
    apply(new URLSearchParams(), form.querySelector('[type="submit"]')); }, 0);
  render();
})();

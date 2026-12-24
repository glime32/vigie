const TEXTS = {
  en: {
    period: 'last 30 days', updated: t => `updated at ${t}`,
    noKey: 'This page needs the full link. Type /vigie on the server to get it.',
    refused: 'This link no longer works. Type /vigie on the server to get a new one.',
    unreachable: 'The server does not answer. Trying again every minute.',
    few: n => n === 0 ? 'No new player yet.' : `${n} new player${n > 1 ? 's' : ''} so far.`,
    fewLead: 'This page starts to say who stays once five of them have arrived more than a day ago.',
    recent: n => `${n} more arrived in the last 24\u00a0hours, too early to tell.`,
    headline: (lost, all, when) => `<b>${lost} of your ${all} new players</b> left ${when}.`,
    steady: all => `Your ${all} new players are staying.`,
    lead: (lost, all) => `This is where you lose the most. In all, ${lost} of ${all} left within the first hour and never came back.`,
    when: { 1: 'in their first minute', 5: 'between 1 and 5 minutes', 10: 'between 5 and 10 minutes', 30: 'between 10 and 30 minutes', 60: 'between half an hour and an hour', day: 'and did not come back another day', week: 'within the week' },
    step: { 0: 'arrived', 1: '1 min', 5: '5 min', 10: '10 min', 30: '30 min', 60: '1 h', day: 'another day', week: 'a week later' },
    short: { 0: 'all', 30: '30', 10: '10', 5: '5', 1: '1 min', day: '+1 d', week: '+7 d' },
    atMost: n => `up to ${T.players(n)} a day`,
    stillThere: 'still there', of: 'of', numbers: 'Numbers',
    before: 'Just before they left', typed: 'Commands they looked for', spots: 'Where they left',
    reasons: () => ({
      died: 'had died in the last minute', near: 'never went further than 50 blocks from where they arrived',
      idle: 'had not moved for two minutes', command: 'had typed a command that does not exist',
    }),
    noReason: 'Nothing they have in common yet.',
    source: d => `Before ${d}, these figures come from Plan.`,
    seen: (n, all) => n ? `Known for ${n} of these ${all} players. The others left before Vigie was here, and Plan does not record it.`
      : 'Not known yet: they left before Vigie was here, and Plan does not record it.',
    players: n => `${n.toLocaleString('en')} player${n === 1 ? '' : 's'}`,
    hours: 'When your players are here', best: (d, h, n) => `Most crowded: ${d} around ${h}, ${T.players(n)} on average. A good time for an event.`,
    days: 'New and returning players', fresh: 'new', back: 'returning', both: (n, b) => `${n} new, ${b} returning`,
    slow: 'Slowdowns', noSlow: 'None that lasted two minutes.',
    slowLine: (d, m, p, t) => [`${d}, ${m} min`, `${t} ms per tick, ${T.players(p)}`],
  },
  fr: {
    period: '30 derniers jours', updated: t => `à jour à ${t}`,
    noKey: 'Il faut le lien complet pour lire cette page. Tapez /vigie sur le serveur pour l’obtenir.',
    refused: 'Ce lien ne marche plus. Tapez /vigie sur le serveur pour en avoir un nouveau.',
    unreachable: 'Le serveur ne répond pas. Nouvel essai chaque minute.',
    few: n => n === 0 ? 'Pas encore de nouveau joueur.' : `${n} nouveau${n > 1 ? 'x' : ''} joueur${n > 1 ? 's' : ''} pour l’instant.`,
    fewLead: 'Cette page dira qui reste quand cinq d’entre eux seront arrivés depuis plus d’un jour.',
    recent: n => `${n} de plus ${n > 1 ? 'sont arrivés' : 'est arrivé'} depuis 24\u00a0heures, trop tôt pour savoir.`,
    headline: (lost, all, when) => `<b>${lost} de vos ${all} nouveaux joueurs</b> ${lost > 1 ? 'sont partis' : 'est parti'} ${when}.`,
    steady: all => `Vos ${all} nouveaux joueurs restent.`,
    lead: (lost, all) => `C’est là que vous en perdez le plus. En tout, ${lost} sur ${all} ${lost > 1 ? 'sont partis' : 'est parti'} dans la première heure sans jamais revenir.`,
    when: { 1: 'dès la première minute', 5: 'entre 1 et 5 minutes', 10: 'entre 5 et 10 minutes', 30: 'entre 10 et 30 minutes', 60: 'entre une demi-heure et une heure', day: 'sans revenir un autre jour', week: 'dans la semaine' },
    step: { 0: 'arrivés', 1: '1 min', 5: '5 min', 10: '10 min', 30: '30 min', 60: '1 h', day: 'un autre jour', week: '7 jours après' },
    short: { 0: 'tous', 30: '30', 10: '10', 5: '5', 1: '1 min', day: '+1 j', week: '+7 j' },
    atMost: n => `jusqu’à ${T.players(n)} par jour`,
    stillThere: 'encore là', of: 'sur', numbers: 'Les chiffres',
    before: 'Juste avant de partir', typed: 'Les commandes qu’ils cherchaient', spots: 'Où ils sont partis',
    reasons: n => n > 1 ? {
      died: 'venaient de mourir, moins d’une minute avant', near: 'ne se sont jamais éloignés de plus de 50 blocs de leur arrivée',
      idle: 'n’avaient pas bougé depuis deux minutes', command: 'avaient tapé une commande qui n’existe pas',
    } : {
      died: 'venait de mourir, moins d’une minute avant', near: 'ne s’est jamais éloigné de plus de 50 blocs de son arrivée',
      idle: 'n’avait pas bougé depuis deux minutes', command: 'avait tapé une commande qui n’existe pas',
    },
    noReason: 'Aucun point commun pour l’instant.',
    source: d => `Avant le ${d}, ces chiffres viennent de Plan.`,
    seen: (n, all) => n ? `Connu pour ${n} de ces ${all} joueurs. Les autres sont partis avant l’arrivée de Vigie, et Plan ne le note pas.`
      : 'Pas encore connu : ils sont partis avant l’arrivée de Vigie, et Plan ne le note pas.',
    players: n => `${n.toLocaleString('fr')} joueur${n < 2 ? '' : 's'}`,
    hours: 'Quand vos joueurs sont là', best: (d, h, n) => `Le plus de monde : ${d} vers ${h}, ${T.players(n)} en moyenne. Un bon moment pour un événement.`,
    days: 'Nouveaux et habitués', fresh: 'nouveaux', back: 'habitués', both: (n, b) => `${n} nouveau${n > 1 ? 'x' : ''}, ${b} habitué${b > 1 ? 's' : ''}`,
    slow: 'Ralentissements', noSlow: 'Aucun qui ait duré deux minutes.',
    slowLine: (d, m, p, t) => [`${d}, ${m} min`, `${t} ms par tick, ${T.players(p)}`],
  },
};

const lang = navigator.language.startsWith('fr') ? 'fr' : 'en';
const T = TEXTS[lang];
const $ = id => document.getElementById(id);
document.documentElement.lang = lang;
$('period').textContent = T.period;
for (const e of document.querySelectorAll('[data-text]')) e.textContent = T[e.dataset.text];

const svg = (w, h, body, label) => `<svg viewBox="0 0 ${w} ${h}" role="img" aria-label="${label}">${body}</svg>`;
const table = (head, rows) => `<details><summary>${T.numbers}</summary><table><tr>${head.map(c => `<th>${c}</th>`).join('')}</tr>`
  + rows.map(r => `<tr>${r.map(c => `<td>${c}</td>`).join('')}</tr>`).join('') + '</table></details>';
const list = (id, rows) => $(id).replaceChildren(...rows.map(cells => {
  const li = document.createElement('li');
  for (const [tag, text] of cells) li.append(Object.assign(document.createElement(tag), { textContent: text }));
  return li;
}));
const day = (n, style) => new Date(2024, 0, 1 + n).toLocaleDateString(lang, { weekday: style });
const hour = h => new Date(2024, 0, 1, h).toLocaleTimeString(lang, { hour: 'numeric' });
const percent = x => x.toLocaleString(lang, { style: 'percent' });

/** Share of newcomers still there, as a staircase. Each step has its own total: yesterday's arrivals cannot have come back a week later. */
function staircase(steps, worst) {
  const W = $('page').clientWidth - 40, H = 300, top = 34, bottom = 250, w = W / steps.length;
  const names = w < 80 ? { ...T.step, ...T.short } : T.step;
  const y = s => bottom - (bottom - top) * s.share;
  let line = `M0 ${y(steps[0])}`;
  steps.forEach((s, i) => line += `V${y(s)}H${(i + 1) * w}`);
  let body = `<path class="wash" d="${line}V${bottom}H0Z"/><path class="curve" d="${line}"/><line class="axis" x2="${W}" y1="${bottom}" y2="${bottom}"/>`;
  steps.forEach((s, i) => {
    const x = i * w;
    if (s === worst) body += `<line class="drop" x1="${x}" x2="${x}" y1="${y(steps[i - 1]) - 1}" y2="${y(s) + 1}"/>`
      + `<text class="loss" x="${x + 10}" y="${(y(steps[i - 1]) + y(s)) / 2 - 2}">−${s.lost}</text>`;
    // under the line, or above it when the axis is too close
    const label = y(s) + 24 < bottom - 8 ? y(s) + 24 : y(s) - 10;
    body += `<text class="value" x="${x + w / 2}" y="${label}" text-anchor="middle">${percent(s.share)}</text>`
      + `<text x="${x + w / 2}" y="${bottom + 24}" text-anchor="middle">${names[s.after]}</text>`
      + `<rect class="hit" x="${x}" y="0" width="${w}" height="${H}" data-tip="${T.step[s.after]} : ${s.left} ${T.of} ${s.of}"/>`;
  });
  $('steps').innerHTML = svg(W, H - 16, body, $('headline').textContent)
    + table(['', T.stillThere, T.of], steps.map(s => [T.step[s.after], s.left, s.of]));
}

function week(hours) {
  const max = Math.max(...hours.flat());
  let best = [0, 0], html = '<div class="grid"><span></span>';
  for (let h = 0; h < 24; h++) html += `<span>${h % 6 ? '' : hour(h)}</span>`;
  hours.forEach((row, d) => {
    html += `<span>${day(d, 'short')}</span>`;
    row.forEach((n, h) => {
      if (n > hours[best[0]][best[1]]) best = [d, h];
      html += `<i style="--v:${max ? (n / max).toFixed(2) : 0}" data-tip="${day(d, 'long')} ${hour(h)} : ${T.players(n)}"></i>`;
    });
  });
  const [d, h] = best;
  // two evenings are not enough to give advice
  $('best').textContent = hours.flat().filter(n => n > 0).length >= 40 ? T.best(day(d, 'long'), hour(h), Math.round(hours[d][h])) : '';
  $('hours').innerHTML = html + '</div>' + table(['', ...Array(24).keys()], hours.map((r, i) => [day(i, 'long'), ...r]));
}

/** Only the top of a stack is rounded, and less when it is low. */
function column(x, y, w, h, fill, rounded) {
  const r = rounded ? Math.min(3, h / 2) : 0;
  return `<path fill="${fill}" d="M${x} ${y + h}V${y + r}q0 ${-r} ${r} ${-r}h${w - 2 * r}q${r} 0 ${r} ${r}V${y + h}Z"/>`;
}

function month(days) {
  const W = $('page').clientWidth - 40, H = 210, bottom = 180, w = W / days.length, bar = Math.min(18, w * 0.65);
  const max = Math.max(1, ...days.map(d => d.fresh + d.back)), k = (bottom - 14) / max;
  const label = d => new Date(d.day + 'T12:00').toLocaleDateString(lang, { day: 'numeric', month: 'short' });
  let body = `<line class="axis" x2="${W}" y1="${bottom}" y2="${bottom}"/><text x="0" y="8">${T.atMost(max)}</text>`;
  days.forEach((d, i) => {
    const x = i * w + (w - bar) / 2, back = d.back * k, fresh = d.fresh * k;
    if (d.back) body += column(x, bottom - back, bar, back, 'var(--back)', !d.fresh);
    if (d.fresh) body += column(x, bottom - back - fresh, bar, Math.max(2, fresh - (d.back ? 2 : 0)), 'var(--new)', true);
    if (i % 7 === days.length % 7) body += `<text x="${x + bar / 2}" y="${bottom + 20}" text-anchor="middle">${label(d)}</text>`;
    body += `<rect class="hit" x="${i * w}" y="0" width="${w}" height="${H}" data-tip="${label(d)} : ${T.both(d.fresh, d.back)}"/>`;
  });
  $('days').innerHTML = `<div class="key"><span style="--c:var(--new)">${T.fresh}</span><span style="--c:var(--back)">${T.back}</span></div>`
    + svg(W, H, body, T.days) + table(['', T.fresh, T.back], days.map(d => [label(d), d.fresh, d.back]));
}

function show({ load, report: r }) {
  const steps = [{ after: 0, of: r.newcomers, left: r.newcomers }, ...r.steps].filter(s => s.of > 0);
  steps.forEach((s, i) => {
    s.share = s.left / s.of;
    // players lost at this step, out of those who had reached the one before
    s.lost = i ? Math.max(0, Math.round((steps[i - 1].share - s.share) * s.of)) : 0;
  });
  const worst = steps.slice(1).filter(s => s.after !== 'week').reduce((a, s) => s.lost > (a?.lost ?? 0) ? s : a, null);
  if (r.newcomers < 5) {
    $('headline').textContent = T.few(r.newcomers + r.recent);
    $('lead').textContent = T.fewLead;
  } else {
    $('headline').innerHTML = worst ? T.headline(worst.lost, r.newcomers, T.when[worst.after]) : T.steady(r.newcomers);
    $('lead').textContent = [r.lost && T.lead(r.lost, r.newcomers), r.recent && T.recent(r.recent)].filter(Boolean).join(' ');
  }
  $('steps').hidden = r.newcomers === 0;
  if (r.newcomers) staircase(steps, r.newcomers < 5 ? null : worst);

  $('source').textContent = r.planUntil ? T.source(new Date(r.planUntil * 1000).toLocaleDateString(lang, { day: 'numeric', month: 'long' })) : '';

  $('why').hidden = !r.lost;
  $('seen').textContent = r.seen < r.lost ? T.seen(r.seen, r.lost) : '';
  list('reasons', r.reasons.length ? r.reasons.map(x => [['b', x.players], ['span', T.reasons(x.players)[x.what]]]) : r.seen ? [[['span', ''], ['span', T.noReason]]] : []);
  $('typed-part').hidden = !r.typed.length;
  list('typed', r.typed.map(x => [['span', '/' + x.command], ['span', T.players(x.players)]]));
  $('spots-part').hidden = !r.spots.length;
  list('spots', r.spots.map(x => [['span', `${x.world}, X ${x.x} Z ${x.z}`], ['span', T.players(x.players)]]));

  week(r.hours);
  month(r.days);
  $('slow-part').hidden = !load;
  list('slow', r.slow.length ? r.slow.map(s => {
    const [when, what] = T.slowLine(new Date(s.start * 1000).toLocaleString(lang, { weekday: 'long', day: 'numeric', month: 'long', hour: 'numeric', minute: '2-digit' }), s.minutes, s.players, s.mspt.toLocaleString(lang));
    return [['span', when], ['span', what]];
  }) : [[['span', T.noSlow]]]);
}

function say(text) {
  $('notice').textContent = text;
  $('page').hidden = !!text && !$('steps').innerHTML;
}

let figures, received;

async function refresh() {
  const key = location.hash.slice(1);
  if (!key) return say(T.noKey);
  let answer;
  try {
    answer = await fetch('data', { headers: { 'X-Key': key } });
  } catch {
    return say(T.unreachable);
  }
  if (answer.status === 403) return say(T.refused);
  if (!answer.ok) return say(T.unreachable);
  $('page').hidden = false;
  const text = await answer.text();
  // drawing again would close the tables somebody has opened
  if (text !== received) show(figures = JSON.parse(received = text));
  say('');
  $('updated').textContent = T.updated(new Date().toLocaleTimeString(lang, { hour: 'numeric', minute: '2-digit' }));
}

addEventListener('pointermove', e => {
  const text = e.target.dataset?.tip, tip = $('tip');
  tip.hidden = !text;
  if (!text) return;
  tip.textContent = text;
  tip.style.left = Math.min(e.clientX + 14, innerWidth - tip.offsetWidth - 8) + 'px';
  tip.style.top = e.clientY - 36 + 'px';
});
addEventListener('scroll', () => $('tip').hidden = true, { passive: true });
let width = innerWidth;
addEventListener('resize', () => {
  if (figures && innerWidth !== width) show(figures);
  width = innerWidth;
});
addEventListener('hashchange', refresh);
refresh();
setInterval(refresh, 60_000);

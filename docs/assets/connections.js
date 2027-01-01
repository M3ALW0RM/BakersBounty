// Lays out the page with the connections: mods in a ring, an arrow for each connection, and its words on the arrow.
// Without this script, and on narrow screens with more than two mods, the connections are a plain list that says the same.
const web = document.querySelector('.web'), svg = web.querySelector('svg');
const mods = [...web.querySelectorAll('.mods li')], labels = [...web.querySelectorAll('.arrows li')];
const index = new Map(mods.map((mod, i) => [mod.dataset.mod, i]));
const links = labels.map(el => ({el, a: index.get(el.dataset.from), b: index.get(el.dataset.to)})).filter(l => l.a != null && l.b != null);
for (const link of links) link.pair = links.some(l => l.a === link.b && l.b === link.a);
const INKS = ['#8a5a2b', '#9c2f22', '#3f6b3a', '#2f6f74', '#6a4a86', '#a0721a', '#3d567d', '#8b3f62'];
const overlap = (p, q) => Math.max(0, Math.min(p.r, q.r) - Math.max(p.l, q.l)) * Math.max(0, Math.min(p.b, q.b) - Math.max(p.t, q.t));
const box = (x, y, w, h, gap = 0) => ({l: x - w / 2 - gap, r: x + w / 2 + gap, t: y - h / 2 - gap, b: y + h / 2 + gap});
const inside = (p, q) => p.x > q.l && p.x < q.r && p.y > q.t && p.y < q.b;

/** Mods that share the most arrows end up next to each other. */
function findOrder(n) {
  let best = [...Array(n).keys()], bestCost = Infinity;
  const cost = order => {
    const at = [];
    order.forEach((mod, spot) => at[mod] = spot);
    return links.reduce((sum, {a, b}) => { const d = Math.abs(at[a] - at[b]); return sum + Math.min(d, n - d) ** 2; }, 0);
  };
  const tryAll = (order, rest) => {
    if (!rest.length) { const c = cost(order); if (c < bestCost) { bestCost = c; best = order; } return; }
    rest.forEach((mod, i) => tryAll([...order, mod], rest.filter((_, k) => k !== i)));
  };
  if (n > 3 && n < 9) tryAll([0], best.slice(1));
  return best;
}
const order = findOrder(mods.length);

function layOut() {
  const n = mods.length, width = web.clientWidth, narrow = width < 620;
  web.classList.toggle('drawn', !narrow || n < 3);
  web.classList.toggle('many', n > 4);
  if (narrow && n > 2) { web.style.height = ''; svg.innerHTML = ''; return; }
  web.style.setProperty('--mod', (narrow ? 190 : n > 4 ? 170 : n > 2 ? 210 : 260) + 'px');
  web.style.setProperty('--words', (narrow ? 112 : n > 4 ? 130 : 170) + 'px');
  const height = narrow ? 680 : n > 4 ? 1080 : n > 2 ? 700 : 380;
  web.style.height = height + 'px';
  const nodes = [];
  const biggest = {w: Math.max(...mods.map(m => m.offsetWidth)), h: Math.max(...mods.map(m => m.offsetHeight))};
  const start = n === 2 && !narrow ? Math.PI : -Math.PI / 2;
  order.forEach((mod, spot) => {
    const angle = start + spot * 2 * Math.PI / n;
    const x = width / 2 + Math.sign(Math.cos(angle)) * Math.abs(Math.cos(angle)) ** (n > 4 ? .55 : 1) * (width - biggest.w) / 2, y = height / 2 + Math.sin(angle) * (height - biggest.h) / 2;
    const el = mods[mod];
    el.style.left = x + 'px';
    el.style.top = y + 'px';
    nodes[mod] = {x, y, box: box(x, y, el.offsetWidth, el.offsetHeight, 6)};
  });
  // Arrows, as points from the edge of one mod to the edge of the other. Two between the same mods bend apart
  for (const link of links) {
    const a = nodes[link.a], b = nodes[link.b], length = Math.hypot(b.x - a.x, b.y - a.y) || 1;
    const bend = link.pair ? (n === 2 ? narrow ? 170 : 210 : n > 4 ? 70 : 110) : 24;
    const cx = (a.x + b.x) / 2 + (b.y - a.y) / length * bend, cy = (a.y + b.y) / 2 - (b.x - a.x) / length * bend;
    const points = [];
    for (let i = 0; i <= 100; i++) {
      const t = i / 100, s = 1 - t;
      const p = {x: s * s * a.x + 2 * s * t * cx + t * t * b.x, y: s * s * a.y + 2 * s * t * cy + t * t * b.y};
      if (!inside(p, a.box) && !inside(p, b.box)) points.push(p);
    }
    link.points = points;
  }
  // Words go where they cover the least
  const placed = [];
  for (const link of links) {
    const w = link.el.offsetWidth, h = link.el.offsetHeight, points = link.points;
    let best = null, bestCost = Infinity;
    for (let f = .2; f <= .8; f += .03) {
      const p = points[Math.round(f * (points.length - 1))];
      if (!p) continue;
      const x = Math.min(Math.max(p.x, w / 2), width - w / 2), own = box(x, p.y, w, h, 4);
      let cost = Math.abs(f - .5) * 400 + (own.t < 0 || own.b > height ? 1e5 : 0);
      for (const node of nodes) cost += overlap(own, node.box) * 6;
      for (const other of placed) cost += overlap(own, other) * 8;
      for (const other of links) {
        if (other !== link) cost += other.points.filter(q => inside(q, own)).length * 25;
        for (const q of other.points.slice(-9)) if (inside(q, own)) cost += 300;
      }
      if (cost < bestCost) { bestCost = cost; best = {x, y: p.y, own}; }
    }
    if (!best) continue;
    placed.push(best.own);
    link.el.style.left = best.x + 'px';
    link.el.style.top = best.y + 'px';
  }
  svg.setAttribute('viewBox', `0 0 ${width} ${height}`);
  svg.innerHTML = links.map(link => {
    const points = link.points, end = points.at(-1), from = points.at(-7);
    if (!from) return '';
    const angle = Math.atan2(end.y - from.y, end.x - from.x), ink = INKS[link.a % INKS.length];
    const head = [-.45, .45].map(d => `${end.x - Math.cos(angle + d) * 15} ${end.y - Math.sin(angle + d) * 15}`);
    return `<g data-from="${link.el.dataset.from}" data-to="${link.el.dataset.to}" stroke="${ink}"><path d="M${points.map(p => p.x.toFixed(1) + ' ' + p.y.toFixed(1)).join('L')}"/><path d="M${head[0]}L${end.x} ${end.y}L${head[1]}"/></g>`;
  }).join('');
}

// Pointing at a mod shows only its own arrows
for (const mod of mods) {
  const show = on => web.querySelectorAll('[data-from]').forEach(el => el.classList.toggle('faded', on && el.dataset.from !== mod.dataset.mod && el.dataset.to !== mod.dataset.mod));
  for (const type of ['pointerenter', 'focusin']) mod.addEventListener(type, () => show(true));
  for (const type of ['pointerleave', 'focusout']) mod.addEventListener(type, () => show(false));
}
Promise.all([document.fonts.ready, ...[...web.querySelectorAll('img')].map(img => img.decode().catch(() => {}))]).then(() => {
  layOut();
  new ResizeObserver(layOut).observe(web.parentElement);
});

/*
 * The world of Shepherd's Delight: skies for every kind of weather, the cloud that is also a sheep, the Weather Rack and
 * what lies on it. Everything takes a frame number, so it can move.
 */
(function (global) {
  'use strict';
  const { C, rng, canvas, px, rect, shade, order, draw, sprite, bevel, compose, outline, shaded, heights } = PX;

  /** Sky from top to bottom, then the far hills and the ground, for every kind of weather. */
  const WEATHER = {
    sun: {
      sky: ['#451a3c', '#7a2344', '#b93345', '#e65846', '#ff9355', '#ffd07a'],
      far: '#8f2f4a', farTop: '#c2484e', near: '#5c2446', nearTop: '#7d3149',
      grass: ['#d9b04e', '#a78a3f', '#6f6a38', '#4b5033'], soil: ['#5b3a2c', '#472b26', '#362023'],
      wool: ['#fffaf0', '#ffe3cb', '#f5b399', '#c96f74'], tint: 1,
    },
    rain: {
      sky: ['#1d2a45', '#283b5a', '#36506f', '#4a6a87', '#64879e', '#84a5b4'],
      far: '#36536a', farTop: '#456679', near: '#28415a', nearTop: '#34506a',
      grass: ['#6fae63', '#4c8b56', '#386f4c', '#2b5541'], soil: ['#4a3a38', '#382c30', '#292129'],
      wool: ['#e6eff4', '#b4c6d3', '#8099ae', '#546b86'], tint: 0.86,
    },
    snow: {
      sky: ['#2f4268', '#41598a', '#5b79a8', '#7e9dc4', '#a5bfdb', '#cddff0'],
      far: '#a9c0dc', farTop: '#dce9f6', near: '#7f9cc2', nearTop: '#c5d8ec',
      grass: ['#ffffff', '#e8f2fb', '#bfd3e8', '#7d9a86'], soil: ['#55454a', '#41353e', '#302732'],
      wool: ['#ffffff', '#eef5fc', '#bed0e4', '#8aa2c4'], tint: 0.95,
    },
    storm: {
      sky: ['#0f0c22', '#191433', '#251c46', '#33265a', '#46326c', '#5e417b'],
      far: '#2d2350', farTop: '#3c2f63', near: '#1d1739', nearTop: '#292049',
      grass: ['#4b7058', '#365849', '#28443f', '#1e3337'], soil: ['#32262f', '#251c28', '#1a1420'],
      wool: ['#aa9cc6', '#756a99', '#4f4675', '#332b54'], tint: 0.68,
    },
    night: {
      sky: ['#0d1030', '#141a42', '#1d2655', '#2a3568', '#3c4679', '#5b5a8a'],
      far: '#222b57', farTop: '#2f396a', near: '#171d43', nearTop: '#212954',
      grass: ['#4d7d6b', '#38625a', '#294b4c', '#1f393f'], soil: ['#33293a', '#271f2f', '#1c1725'],
      wool: ['#e3e1f4', '#b3b1d6', '#7f7eae', '#565685'], tint: 0.75,
    },
  };

  const pick = (list, t) => list[Math.max(0, Math.min(list.length - 1, t))];

  /** Rounded silhouettes for the hills: layered sines, sampled per column. */
  function hill(x, seed, base, size) {
    return Math.round(base + Math.sin(x / 17 + seed) * size + Math.sin(x / 7.3 + seed * 2.1) * size * 0.35);
  }

  /**
   * Paints one weather's landscape into a w×h colour map (rows of hex colours): dithered sky down to `horizon`, two rows
   * of hills, and ground from `ground(x)` down. `bright` lifts everything, for the moment lightning strikes.
   */
  function landscape(kind, w, h, o) {
    const W = WEATHER[kind], n = W.sky.length - 1, rand = rng(o.seed || 7), map = [];
    const k = o.bright || 1;
    const blade = Array.from({ length: w }, () => rand());
    for (let y = 0; y < h; y++) {
      const row = [];
      for (let x = 0; x < w; x++) {
        const f = Math.min(n - 0.001, (y / o.horizon) * n), i = Math.floor(f);
        let col = order(x, y) < f - i ? W.sky[i + 1] : W.sky[i];
        const far = hill(x, 1.7 + (o.seed || 0), o.horizon - 5, 3), near = hill(x, 4.2 + (o.seed || 0), o.horizon - 1, 2);
        if (y >= far) col = y === far ? W.farTop : W.far;
        if (y >= near) col = y === near ? W.nearTop : W.near;
        const g = y - o.ground(x);
        if (g >= 0) {
          const lip = blade[x] < 0.35 ? 1 : 0; // The grass hangs over the soil unevenly.
          if (g < 4 + lip) col = pick(W.grass, g - (blade[(x * 7) % w] < 0.4 ? 0 : g > 1 ? 1 : 0));
          else col = pick(W.soil, Math.floor((g - 4) / 3.5) + (order(x * 3, y * 5) < 0.3 ? 1 : 0));
        }
        row.push(k === 1 ? col : shade(col, k));
      }
      map.push(row);
    }
    return map;
  }

  /** Copies a landscape to the canvas. With `next`, `mix` (0..1) of its pixels show through, in dither order. */
  function paint(ctx, map, next, mix, x0 = 0, y0 = 0) {
    for (let y = 0; y < map.length; y++) for (let x = 0; x < map[0].length; x++) {
      px(ctx, x0 + x, y0 + y, next && order(x, y) < mix ? next[y][x] : map[y][x]);
    }
  }

  // ------------------------------------------------------- the cloud sheep
  // A round body with puffs of wool all around it.
  const BODY = { x: 20.5, y: 10.5, rx: 12.5, ry: 7 };
  const PUFFS = Array.from({ length: 11 }, (_, k) => {
    const a = (k / 11) * Math.PI * 2 - 0.3;
    return [BODY.x + Math.cos(a) * 11.2, BODY.y + Math.sin(a) * 5.9, 4.3];
  });

  function face(eyes) {
    return sprite([
      '...www...',
      '..wwwww..',
      'eewwwwwee',
      'eefffffee',
      eyes === 'shut' ? '.fffffff.' : '.fofffof.',
      eyes === 'shut' ? '.fkfffkf.' : '.fofffof.',
      '.fffffff.',
      '..fpppf..',
      '..ffnff..',
      '...fff...',
    ], { w: 'W', e: '#c98a7c', f: '#f3c9ae', o: C.ink, k: '#a8697a', p: '#f7dcc8', n: '#d07a86' });
  }

  /**
   * The cloud sheep, 38×23. `wool` takes [light, fill, dark, deep]. Its legs dangle: `step` swaps them. `eyes` can be
   * open, shut or angry.
   */
  function cloudSheep(kind, { eyes = 'open', step = 0 } = {}) {
    const wool = WEATHER[kind].wool, tint = WEATHER[kind].tint, W = 36, H = 21;
    const data = Array.from({ length: H }, () => Array(W).fill(null));
    // Legs behind the wool.
    [[11, 0], [15, 1], [23, 1], [27, 0]].forEach(([x, odd]) => {
      const len = 3 + ((step + odd) % 2);
      for (let j = 0; j < len; j++) for (let i = 0; i < 2; i++) data[15 + j][x + i] = shade(j === len - 1 ? '#3d2a3a' : i ? '#8a5a60' : '#b07a74', tint);
    });
    for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
      const X = x + 0.5, Y = y + 0.5, u = (X - BODY.x) / BODY.rx, v = (Y - BODY.y) / BODY.ry;
      let light = u * u + v * v <= 1 ? -u * 0.45 - v * 0.85 : null;
      PUFFS.forEach(([cx, cy, r]) => {
        const dx = (X - cx) / r, dy = (Y - cy) / r;
        // Each puff is round itself, and shaded by where it sits on the body.
        if (dx * dx + dy * dy <= 1) light = Math.max(light ?? -9, -u * 0.4 - v * 0.6 - dx * 0.25 - dy * 0.4);
      });
      if (light === null) continue;
      // Curls of wool.
      if ((x * 3 + y * 5) % 17 === 0 && light < 0.6) light -= 0.35;
      data[y][x] = light > 0.42 ? wool[0] : light > -0.12 ? wool[1] : light > -0.62 ? wool[2] : wool[3];
    }
    // The head hangs at the front, a little lower than the wool.
    const head = face(eyes);
    head.data.forEach((row, j) => row.forEach((c, i) => {
      if (c) data[6 + j][1 + i] = c === 'W' ? wool[j === 0 ? 0 : 1] : shade(c, tint === 1 ? 1 : 0.5 + tint / 2);
    }));
    if (eyes === 'angry') { // Two brows, pulled together.
      [[2, 9], [3, 10], [8, 9], [7, 10]].forEach(([x, y]) => { data[y][x] = C.ink; });
    }
    return outline({ w: W, h: H, data });
  }

  // ------------------------------------------------------ sheep in the grass
  /** A small sheep, 12×9. `pose` is stand, graze or sleep. */
  function sheep(kind, pose = 'stand', blink = false) {
    const wool = WEATHER[kind].wool, t = WEATHER[kind].tint;
    const rows = {
      stand: ['...aaaaa..', '.haaaaaaa.', 'hehaaaaaab', 'hhhaaaaabb', '.hbaaaabbb', '..bbbbbbb.', '..l.l.l.l.', '..l.l.l.l.'],
      graze: ['...aaaaa..', '..aaaaaaa.', '..aaaaaaab', '..aaaaaabb', '.hbaaaabbb', 'hehbbbbbb.', 'hhhl.l.l.l', '.h.l.l.l.l'],
      sleep: ['..........', '..........', '...aaaaa..', '.haaaaaaa.', 'hhhaaaaaab', 'hkhaaaaabb', 'hhbaaaabbb', '.bbbbbbbb.'],
    }[pose];
    return outline(sprite(rows, {
      a: wool[0], b: wool[2], h: shade('#7a5560', t), e: blink ? shade('#7a5560', t) : C.white, k: shade('#3d2a3a', t), l: shade('#4d3444', t),
    }));
  }

  // ------------------------------------------------------- the Weather Rack
  /** The rack from the front, `w`×16, with the mesh that the food lies on at the top. */
  function rack(w = 42) {
    const h = 16, data = Array.from({ length: h }, () => Array(w).fill(null));
    const set = (x, y, c) => { data[y][x] = c; };
    // Seen a little from above: a frame around the mesh, narrower at the back.
    for (let y = 0; y < 4; y++) {
      const inset = 3 - y;
      for (let x = inset; x < w - inset; x++) {
        const edge = y === 0 || x < inset + 2 || x >= w - inset - 2;
        set(x, y, edge ? (y === 0 ? C.woodLight : C.wood) : (x + y) % 3 === 0 ? C.creamDim : (x - y + 30) % 3 === 0 ? C.creamDark : '#5a3a3a');
      }
    }
    for (let x = 0; x < w; x++) { set(x, 4, C.woodLight); set(x, 5, C.wood); set(x, 6, C.woodDark); }
    // Copper corners.
    [0, 1, 2, w - 3, w - 2, w - 1].forEach((x) => { set(x, 4, C.copperLight); set(x, 5, C.copper); set(x, 6, C.copperDark); });
    [[3, 1], [w - 6, 1]].forEach(([x]) => {
      for (let y = 7; y < h; y++) { set(x, y, C.woodLight); set(x + 1, y, C.wood); set(x + 2, y, C.woodDark); }
    });
    for (let x = 6; x < w - 6; x++) { set(x, 11, C.wood); set(x, 12, C.woodDark); }
    return outline({ w, h, data });
  }

  // ---------------------------------------------------------- the shepherd
  /** The shepherd, 16×25 with room for the umbrella, leaning on a crook. `gear` is what the weather asks for: umbrella, snow or nothing. */
  function shepherd(kind, { gear } = {}) {
    const t = WEATHER[kind].tint, k = (c) => shade(c, t);
    const person = sprite([
      '...........cc.',
      '..........c..c',
      '....yyyy.....c',
      '...yyyyyy....c',
      '..uuuuuuuu..c.',
      '....ssss....c.',
      '....sksk....c.',
      '....ssss....c.',
      '...rrrrrr...c.',
      '..bbbbbbbb..c.',
      '..bBbbbbBbbsc.',
      '..bBbbbbB.b.c.',
      '..bBbbbbB...c.',
      '..sBbbbbB...c.',
      '...bbbbbb...c.',
      '...bbbbbb...c.',
      '...dd..dd...c.',
      '...dd..dd...c.',
    ], { c: k(C.woodLight), y: k(gear === 'snow' ? '#ffffff' : '#ecc765'), u: k('#c1913f'), s: k('#eebc97'), k: C.ink, r: k(C.red), b: k('#5c7bb8'), B: k('#43598f'), d: k('#4a3040') });
    const top = sprite([
      '......r......',
      '...rrrwrrr...',
      '.rrrrwwwrrrr.',
      'rrrrrwwwrrrrr',
      'r.rr..w..rr.r',
      '......c......',
      '......c......',
    ], { r: k(C.red), w: k(C.cream), c: k(C.woodLight) });
    return outline(compose(14, 23, gear === 'umbrella' ? [[person, 0, 5], [top, 0, 0]] : [[person, 0, 5]]));
  }

  // ----------------------------------------------- food before the weather
  const RAW = {
    tomato: () => shaded(['....gg....', '..gggggg..', '.rrrggrrr.', 'rrrrrrrrrr', 'rhrrrrrrrr', 'rrrrrrrrrr', '.rrrrrrrr.', '..rrrrrr..'],
      { g: { fill: C.leaf, light: C.leafLight, dark: C.leafDark }, r: { fill: '#e0463f', light: '#ff7a5c', dark: '#a02a3c' }, h: { fill: '#ffc3a4' } }, { flat: 'h' }),
    beef: () => shaded(['..mmmmmm...', '.mmmmmmmmm.', 'mmwwmmmmmmm', 'mmwwmmfmmmm', 'mmmmmffmmmm', '.mmmmmmmmm.', '..fffffff..'],
      { m: { fill: '#c9404a', light: '#ee7a70', dark: '#8c2740' }, w: { fill: C.cream }, f: { fill: '#f2b9a8', dark: '#d58c86' } }, { flat: 'w' }),
    kelp: () => shaded(['.kkkkkkkk.', 'kkkkkkkkkk', 'kklkkkklkk', 'kkkkllkkkk', 'kklkkkklkk', 'kkkkkkkkkk', '.kkkkkkkk.'],
      { k: { fill: '#3d5438', light: '#5d7a4b', dark: '#26372c' }, l: { fill: '#2c4030' } }, { flat: 'l' }),
    berries: () => shaded(['.....gg...', '...gggg...', '.rr..g.rr.', 'rrrr.grrrr', 'rhrr.rrhrr', '.rr.rrrrr.', '...rrrr...', '...rhrr...', '....rr....'],
      { g: { fill: C.leaf, light: C.leafLight, dark: C.leafDark }, r: { fill: '#d93a4b', light: '#ff7d78', dark: '#97243f' }, h: { fill: '#ffd0c4' } }, { flat: 'h' }),
    glowBerries: () => shaded(['.....gg...', '...gggg...', '.rr..g.rr.', 'rrrr.grrrr', 'rhrr.rrhrr', '.rr.rrrrr.', '...rrrr...', '...rhrr...', '....rr....'],
      { g: { fill: C.leaf, light: C.leafLight, dark: C.leafDark }, r: { fill: '#f59a34', light: '#ffd06a', dark: '#b95f22' }, h: { fill: '#fff2b8' } }, { flat: 'h' }),
    potato: () => shaded(['...pppp...', '.pppppppp.', 'pppppdpppp', 'ppdppppppp', 'pppppppdpp', '.pppdpppp.', '...ppppp..'],
      { p: { fill: '#d5a857', light: '#f3d48a', dark: '#9c7136' }, d: { fill: '#9c7136' } }, { flat: 'd' }),
  };

  // ------------------------------------------------------- weather effects
  /** The sun, with rings of light that breathe. */
  function sun(ctx, cx, cy, r, i, mask) {
    const reach = r * 1.9 + (Math.floor(i / 4) % 2);
    for (let y = Math.floor(cy - reach); y <= cy + reach; y++) for (let x = Math.floor(cx - reach); x <= cx + reach; x++) {
      if (mask && !mask(x, y)) continue;
      const d = Math.hypot(x + 0.5 - cx, y + 0.5 - cy);
      if (d <= r) px(ctx, x, y, d > r - 1.2 ? '#ffd36b' : d > r * 0.62 ? '#ffe58f' : '#fff3c4');
      else if (d < reach && order(x, y) < (1 - (d - r) / (reach - r)) * 0.85) px(ctx, x, y, d < r * 1.4 ? '#ffb968' : '#ff8f5a');
    }
  }

  function moon(ctx, cx, cy, r, mask) {
    for (let y = Math.floor(cy - r); y <= cy + r; y++) for (let x = Math.floor(cx - r); x <= cx + r; x++) {
      if (mask && !mask(x, y)) continue;
      const d = Math.hypot(x + 0.5 - cx, y + 0.5 - cy), bite = Math.hypot(x + 0.5 - cx - r * 0.55, y + 0.5 - cy + r * 0.35);
      if (d <= r && bite > r * 0.85) px(ctx, x, y, d > r - 1.2 ? '#d9cfe8' : '#fbf4ff');
    }
  }

  function stars(ctx, w, h, i, seed, count, mask) {
    const rand = rng(seed);
    for (let k = 0; k < count; k++) {
      const x = Math.floor(rand() * w), y = Math.floor(rand() * h), beat = Math.floor(rand() * 24), bright = rand() < 0.3;
      if (mask && !mask(x, y)) continue;
      const on = (i + beat) % 24;
      px(ctx, x, y, on < 3 ? C.white : bright ? '#cfd2f3' : '#8286bd');
      if (on < 2 && bright) [[-1, 0], [1, 0], [0, -1], [0, 1]].forEach(([a, b]) => { if (!mask || mask(x + a, y + b)) px(ctx, x + a, y + b, '#8286bd'); });
    }
  }

  /**
   * Rain between x0 and x1, falling from `top` to `bottom(x)`. It loops every `span / 3` frames. `amount` (0..1) thins
   * it out.
   */
  function rain(ctx, i, x0, x1, top, bottom, o = {}) {
    const rand = rng(o.seed || 3), span = o.span || 48, count = Math.round((x1 - x0) * (o.density || 0.75));
    for (let k = 0; k < count; k++) {
      const x = x0 + Math.floor(rand() * (x1 - x0)), start = Math.floor(rand() * span), on = rand() < (o.amount ?? 1);
      if (!on) continue;
      const floor = bottom(x), y = top + ((start + i * 3) % span);
      for (let j = 0; j < 3; j++) {
        if (y + j < floor && y + j >= top) px(ctx, x, y + j, j === 2 ? C.ice : j ? C.rain : C.rainDark);
      }
      if (y + 3 >= floor && y < floor + 3) { px(ctx, x - 1, floor - 1, C.rain); px(ctx, x + 1, floor - 1, C.rain); } // It splashes.
    }
  }

  /** Snow, looping every `span / 0.75` frames. */
  function snow(ctx, i, x0, x1, top, bottom, o = {}) {
    const rand = rng(o.seed || 5), span = o.span || 48, count = Math.round((x1 - x0) * (o.density || 0.9));
    for (let k = 0; k < count; k++) {
      const base = x0 + Math.floor(rand() * (x1 - x0)), start = Math.floor(rand() * span), phase = Math.floor(rand() * 8), big = rand() < 0.3;
      if (rand() >= (o.amount ?? 1)) continue;
      const y = top + Math.floor((start + i * 0.75) % span), x = base + [0, 0, 1, 1, 1, 0, 0, -1][(Math.floor(i / 3) + phase) % 8];
      if (y >= bottom(x) || x < x0 || x >= x1) continue;
      px(ctx, x, y, C.white);
      if (big) { px(ctx, x + 1, y, C.ice); if (y + 1 < bottom(x)) px(ctx, x, y + 1, C.ice); }
    }
  }

  /** A bolt from (x0, y0) to (x1, y1), jagged in a different way for every seed. */
  function bolt(ctx, x0, y0, x1, y1, seed) {
    const rand = rng(seed), parts = Math.max(2, Math.round((y1 - y0) / 4));
    let x = x0, y = y0;
    for (let k = 1; k <= parts; k++) {
      const X = k === parts ? x1 : Math.round(x0 + ((x1 - x0) * k) / parts + (rand() - 0.5) * 7), Y = Math.round(y0 + ((y1 - y0) * k) / parts);
      for (let j = y; j < Y; j++) {
        const at = Math.round(x + ((X - x) * (j - y)) / (Y - y));
        px(ctx, at - 1, j, C.boltDark); px(ctx, at + 2, j, C.boltDark); px(ctx, at, j, C.white); px(ctx, at + 1, j, C.bolt);
      }
      for (let a = Math.min(x, X); a <= Math.max(x, X); a++) px(ctx, a, Y - 1, C.bolt);
      x = X; y = Y;
    }
  }

  /** Little stars around (cx, cy) when food is done: `age` counts frames since then. */
  function sparkle(ctx, cx, cy, age, color, core = C.white) {
    if (age < 0 || age > 7) return;
    [[-9, -4], [8, -7], [-6, 5], [10, 3], [0, -10]].forEach(([dx, dy], k) => {
      const a = age - k;
      if (a < 0 || a > 3) return;
      const x = cx + dx, y = cy + dy - Math.floor(age / 3);
      px(ctx, x, y, core);
      if (a === 1 || a === 2) [[-1, 0], [1, 0], [0, -1], [0, 1]].forEach(([i, j]) => px(ctx, x + i, y + j, color));
      if (a === 2) [[-2, 0], [2, 0], [0, -2], [0, 2]].forEach(([i, j]) => px(ctx, x + i, y + j, color));
    });
  }

  global.SCENE = { WEATHER, landscape, paint, cloudSheep, sheep, shepherd, rack, RAW, sun, moon, stars, rain, snow, bolt, sparkle, hill };
})(window);

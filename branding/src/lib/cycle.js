/*
 * One picture that lives through all the weather: sunset, rain, snow and a thunderstorm, and round again.
 * Used by the banner.
 */
(function (global) {
  'use strict';
  const { order, shade } = PX;
  const { landscape } = SCENE;

  /**
   * `parts` are kinds of weather, each lasting `len` frames, the last `fade` of which dissolve into the next.
   * `at(i)` tells what frame `i` looks like: { kind, next, mix, k, lit, colour(x, y) }.
   */
  function cycle(parts, len, fade, w, h, o) {
    const maps = Object.fromEntries(parts.map((kind) => [kind, landscape(kind, w, h, o)]));
    const flash = landscape('storm', w, h, { ...o, bright: 2 });
    return {
      frames: parts.length * len,
      at(i) {
        const p = Math.floor(i / len) % parts.length, k = i % len, kind = parts[p], next = parts[(p + 1) % parts.length];
        const mix = Math.max(0, (k - (len - fade) + 1) / (fade + 1));
        const lit = kind === 'storm' && o.flashes && o.flashes.includes(k);
        return {
          kind, next, mix, k, lit,
          /** How much of `what` is around: 1 in the middle of it, 0 when it's another kind. */
          amount: (what) => (kind === what ? 1 - mix : next === what ? mix : 0),
          paint: (ctx) => SCENE.paint(ctx, lit ? flash : maps[kind], mix ? maps[next] : null, mix),
          /** Whether pixel (x, y) already shows the next weather. */
          turned: (x, y) => mix > 0 && order(x, y) < mix,
          /** Draws one of two sprites per pixel, following the dissolve. */
          draw(ctx, make, x0, y0) {
            const a = make(kind), b = mix ? make(next) : null;
            for (let y = 0; y < a.h; y++) for (let x = 0; x < a.w; x++) {
              const c = b && order(x0 + x, y0 + y) < mix ? b.data[y] && b.data[y][x] : a.data[y][x];
              if (c) PX.px(ctx, x0 + x, y0 + y, lit ? shade(c, 1.25) : c);
            }
          },
        };
      },
    };
  }

  global.cycle = cycle;
})(window);

// Generates neutral placeholder pictures (a plain cartoon owl) so the project builds
// without any third-party artwork. Replace them with your own in private/res (see README).
// Usage: node tools/make_placeholders.js
const fs = require('fs'), zlib = require('zlib'), path = require('path');
const W = 704, H = 1520;

function png(w, h, px) {
  const raw = Buffer.alloc((w * 4 + 1) * h);
  for (let y = 0; y < h; y++) { raw[y * (w * 4 + 1)] = 0; px.copy(raw, y * (w * 4 + 1) + 1, y * w * 4, (y + 1) * w * 4); }
  const crcT = Array.from({ length: 256 }, (_, n) => { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; return c >>> 0; });
  const crc = b => { let c = 0xffffffff; for (const x of b) c = crcT[(c ^ x) & 255] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
  const chunk = (t, d) => { const l = Buffer.alloc(4); l.writeUInt32BE(d.length); const td = Buffer.concat([Buffer.from(t), d]); const c = Buffer.alloc(4); c.writeUInt32BE(crc(td)); return Buffer.concat([l, td, c]); };
  const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4); ihdr[8] = 8; ihdr[9] = 6;
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw, { level: 9 })), chunk('IEND', Buffer.alloc(0))]);
}

function scene(night) {
  const px = Buffer.alloc(W * H * 4);
  const set = (x, y, c) => { const i = (y * W + x) * 4; px[i] = c[0]; px[i + 1] = c[1]; px[i + 2] = c[2]; px[i + 3] = 255; };
  const lerp = (a, b, t) => a.map((v, i) => Math.round(v + (b[i] - v) * t));
  const top = night ? [18, 24, 58] : [110, 180, 235], bot = night ? [20, 50, 40] : [150, 205, 120];
  const inEll = (x, y, cx, cy, rx, ry) => ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 <= 1;
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
    let c = lerp(top, bot, y / H);
    if (night && inEll(x, y, 470, 400, 46, 46) && !inEll(x, y, 492, 386, 44, 44)) c = [245, 232, 170];        // moon
    if (!night && inEll(x, y, 150, 220, 55, 55)) c = [255, 244, 190];                                          // sun
    if (y > 930 && y < 985 + Math.sin(x / 60) * 8) c = night ? [70, 52, 40] : [120, 88, 60];                  // branch
    if (inEll(x, y, 360, 760, 170, 205)) c = night ? [120, 104, 92] : [168, 140, 112];                       // body
    if (inEll(x, y, 360, 820, 100, 110)) c = night ? [170, 162, 150] : [232, 222, 205];                      // belly
    for (const [ex, ey] of [[289, 663], [417, 649]]) {
      if (inEll(x, y, ex, ey, 58, 58)) c = night ? [215, 210, 200] : [250, 248, 240];                       // eye disc
      if (inEll(x, y, ex, ey, 15, 23)) c = [58, 42, 34];                                                     // pupil
    }
    if (y >= 676 && y <= 708 && Math.abs(x - 357) <= (708 - y) * 0.55) c = [235, 140, 70];                    // beak
    set(x, y, c);
  }
  return png(W, H, px);
}

const out = path.join(__dirname, '..', 'app', 'src', 'main', 'res', 'drawable-nodpi');
fs.mkdirSync(out, { recursive: true });
fs.writeFileSync(path.join(out, 'owl_night.png'), scene(true));
fs.writeFileSync(path.join(out, 'owl_day.png'), scene(false));
console.log('placeholders written to', out);

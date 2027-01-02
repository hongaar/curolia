// Makes the pictures of the Google Play listing in the look of the website: the screenshots of
// the real app with a title, the feature graphic and the icon.
//
//   node scripts/store-listing.mjs <screenshots> <output directory>
//
// The first directory holds phone/, tablet-7/ and tablet-10/ with the screenshots that
// android-store-shots.sh took. CHROMIUM_PATH names a browser when Playwright has none of its own. Which ones are shown, and their titles, is store/slides.json.
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { chromium } from "playwright";

const repo = path.join(
  path.dirname(fileURLToPath(import.meta.url)),
  "../../..",
);
const [raw, out] = process.argv.slice(2);
if (!raw || !out)
  throw new Error("Usage: store-listing.mjs <screenshots> <output directory>");
fs.mkdirSync(out, { recursive: true });
const uri = (f, type) =>
  `data:${type};base64,${fs.readFileSync(f).toString("base64")}`;
const font = (n) =>
  uri(`${repo}/apps/mobile/android/app/src/main/res/font/${n}.ttf`, "font/ttf");
const terrain = (n) =>
  uri(`${repo}/packages/site/src/assets/terrain/${n}.svg`, "image/svg+xml");
const logo = (dark) =>
  uri(`${repo}/packages/brand/icon${dark ? "-dark" : ""}.svg`, "image/svg+xml");
/** A screenshot, as the workflow saves it (png) or as read back from its log (jpg). */
const shotUri = (device, name) => {
  for (const [end, type] of [
    ["png", "image/png"],
    ["jpg", "image/jpeg"],
  ]) {
    const file = path.join(raw, device, `${name}.${end}`);
    if (fs.existsSync(file)) return uri(file, type);
  }
  throw new Error(`No screenshot "${name}" for ${device} in ${raw}.`);
};

const css = `
@font-face{font-family:Glyphic;src:url(${font("faculty_glyphic")})}
@font-face{font-family:Geist;src:url(${font("geist")});font-weight:100 900}
*{box-sizing:border-box;margin:0}
body{font-family:Geist,sans-serif;-webkit-font-smoothing:antialiased}
.slide{position:relative;overflow:hidden;width:var(--w);height:var(--h);background:#f6efd9 url(${terrain("map-light")}) center/calc(var(--w)*1.6) auto;color:#1b2440}
.slide.dark{background:#141d3a url(${terrain("map-night")}) center/calc(var(--w)*1.6) auto;color:#eef1e6}
h1{font:400 var(--title)/1.08 Glyphic,serif;letter-spacing:-.02em;text-align:center;position:absolute;left:0;right:0;top:var(--top);padding:0 calc(var(--w)*.07);text-wrap:balance}
h1 em{font-style:normal;color:#0f5c3f}
.dark h1 em{color:#74cba1}
.shot{position:absolute;left:50%;transform:translateX(-50%);top:var(--shotTop);width:var(--shotW);border-radius:var(--r);border:calc(var(--w)*.008) solid #fffbf2;box-shadow:0 calc(var(--w)*.03) calc(var(--w)*.07) calc(var(--w)*-.02) rgb(27 36 64/.55),0 0 0 1px rgb(27 36 64/.12);overflow:hidden;background:#fffbf2}
.dark .shot{border-color:#1e2a52;background:#1e2a52;box-shadow:0 calc(var(--w)*.03) calc(var(--w)*.07) calc(var(--w)*-.02) rgb(0 0 0/.8),0 0 0 1px rgb(238 241 230/.14)}
.shot img{display:block;width:100%}
`;
// Sizes per device: the picture, the title, and how wide the screenshot is shown.
// "bleed" shows the screenshot wider and lets it run off the bottom edge.
const devices = {
  phone: {
    w: 1080,
    h: 1920,
    title: 82,
    top: 96,
    shotTop: 318,
    shotW: 700,
    bleedW: 860,
    r: 46,
  },
  "tablet-7": {
    w: 1215,
    h: 2160,
    title: 88,
    top: 104,
    shotTop: 340,
    shotW: 1080,
    bleedW: 1120,
    r: 38,
  },
  "tablet-10": {
    w: 1620,
    h: 2880,
    title: 118,
    top: 138,
    shotTop: 452,
    shotW: 1440,
    bleedW: 1500,
    r: 48,
  },
};
const photo = (n) =>
  uri(`${repo}/apps/mobile/store/photos/${n}.jpg`, "image/jpeg");

// The feature graphic: the website's opening, with the trip's route around the photo.
async function feature(browser) {
  const shapes = fs.readFileSync(
    `${repo}/packages/site/src/content/terrain-shapes.gen.ts`,
    "utf8",
  );
  const hero = shapes.match(/hero: \{\s*path: "([^"]+)"/)[1];
  const h = 424,
    w = Math.round(h * 0.805),
    x = 610,
    y = 38;
  const stops = [
    ["lupins", 520, 426, "#3b6fd9", 74],
    ["hokitika-gorge", 940, 116, "#3b6fd9", 92],
    ["kea", 952, 372, "#e0662a", 80],
  ];
  const marker = ([n, cx, cy, c, d]) =>
    `<div style="position:absolute;left:${cx - d / 2}px;top:${cy - d / 2}px;width:${d}px;height:${d}px;border-radius:50%;border:4px solid #fffbf2;outline:4px solid ${c};background:url(${photo(n)}) center/cover;box-shadow:0 10px 18px -6px rgb(27 36 64/.6)"></div>`;
  const page = await browser.newPage({
    viewport: { width: 1024, height: 500 },
  });
  await page.setContent(`<style>${css}
  .f{position:relative;width:1024px;height:500px;overflow:hidden;background:#f6efd9;color:#1b2440}
  .f>*{position:absolute}</style>
  <div class="f">
    <img src="${terrain("hero-ground")}" style="width:${w * 4.183}px;left:${x - w * 1.686}px;top:${y - h * 1.228}px;transform:scale(1.07);transform-origin:${w * 2.186}px ${h * 1.728}px;opacity:.95">
    <svg width="1024" height="500" style="left:0;top:0"><defs><clipPath id="c" clipPathUnits="objectBoundingBox"><path d="${hero}"/></clipPath></defs></svg>
    <div style="left:${x - 11}px;top:${y - 12}px;width:${w + 22}px;height:${h + 24}px;background:#fffbf2;clip-path:url(#c)"></div>
    <div style="left:${x}px;top:${y}px;width:${w}px;height:${h}px;background:url(${photo("glacier-valley")}) 60% 50%/cover;clip-path:url(#c)"></div>
    <svg width="1024" height="500" style="left:0;top:0" fill="none"><path d="M520 426C600 486 700 470 760 400S850 170 940 116S1010 300 952 372" stroke="#fffbf2" stroke-width="9" stroke-linecap="round" stroke-opacity=".55"/><path d="M520 426C600 486 700 470 760 400S850 170 940 116S1010 300 952 372" stroke="#e8731c" stroke-width="5.5" stroke-linecap="round" stroke-dasharray=".1 12"/></svg>
    ${stops.map(marker).join("")}
    <div style="left:64px;top:92px;display:flex;align-items:center;gap:18px"><img src="${logo()}" style="width:78px"><span style="font:400 58px/1 Glyphic;letter-spacing:-.02em">Curolia</span></div>
    <div style="left:64px;top:206px;font:400 62px/1.06 Glyphic;letter-spacing:-.025em">Remember every<br>place <span style="color:#0f5c3f">you go</span></div>
  </div>`);
  await page.evaluate(() => document.fonts.ready);
  await page.waitForTimeout(300);
  await page.screenshot({ path: path.join(out, "feature-graphic.png") });
  await page.close();
}

async function icon(browser) {
  const page = await browser.newPage({ viewport: { width: 512, height: 512 } });
  await page.setContent(
    `<body style="margin:0;background:#fff;display:grid;place-items:center;height:512px"><img src="${logo()}" style="width:340px;height:340px"></body>`,
  );
  await page.screenshot({ path: path.join(out, "icon.png") });
  await page.close();
}
const slides = JSON.parse(
  fs.readFileSync(`${repo}/apps/mobile/store/slides.json`, "utf8"),
);

const browser = await chromium.launch({
  executablePath: process.env.CHROMIUM_PATH,
});
for (const [device, d] of Object.entries(devices)) {
  const page = await browser.newPage({ viewport: { width: d.w, height: d.h } });
  let n = 0;
  for (const s of slides[device] ?? []) {
    const img = shotUri(device, s.shot);
    n++;
    const vars = `--w:${d.w}px;--h:${d.h}px;--title:${d.title}px;--top:${d.top}px;--shotTop:${d.shotTop}px;--shotW:${s.bleed ? d.bleedW : d.shotW}px;--r:${d.r}px`;
    await page.setContent(
      `<style>${css}</style><div class="slide ${s.dark ? "dark" : ""}" style="${vars}"><h1>${s.title}</h1><div class="shot"><img src="${img}"></div></div>`,
    );
    await page.evaluate(() => document.fonts.ready);
    const file = path.join(
      out,
      `${device}-${String(n).padStart(2, "0")}-${s.name}.png`,
    );
    await page.screenshot({ path: file, omitBackground: false });
    console.log(file);
  }
  await page.close();
}
await feature(browser);
await icon(browser);
await browser.close();

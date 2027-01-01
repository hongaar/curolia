/**
 * Draws the pictures at the top of the sign-in emails (packages/supabase/supabase/templates)
 * into apps/web/public/email. Mail apps show no SVG and load no fonts, so the map and the logo
 * go into one JPEG, in a light and a dark version.
 *
 * Needs a browser and network access for the fonts, so it is run by hand:
 * npm run generate:email -w @curolia/site
 */
import { mkdirSync, readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { chromium } from "playwright";

const width = 600;
const height = 190;

const packages = new URL("../../", import.meta.url);
const outDir = new URL("../apps/web/public/email/", packages);

function dataUrl(path: string, type: string) {
  const data = readFileSync(new URL(path, packages)).toString("base64");
  return `data:${type};base64,${data}`;
}

const themes = {
  light: {
    paper: "#f6efd9",
    ink: "#1b2440",
    trail: "#e8731c",
    map: "map-light.svg",
    logo: "icon.svg",
  },
  dark: {
    paper: "#141d3a",
    ink: "#eef1e6",
    trail: "#f0803c",
    map: "map-night.svg",
    logo: "icon-dark.svg",
  },
};

const emails = {
  confirmation: {
    mapOffset: "-330px -250px",
    trail: "M-10 176C70 120 150 190 240 156S350 84 420 92 480 140 524 104",
    pin: "524 104",
  },
  recovery: {
    mapOffset: "-330px -590px",
    trail:
      "M-10 120C60 190 150 180 210 140S300 70 350 104 350 180 290 168 300 88 400 84 480 130 524 110",
    pin: "524 110",
  },
};

mkdirSync(outDir, { recursive: true });
const browser = await chromium.launch();
const page = await browser.newPage({
  viewport: { width, height },
  deviceScaleFactor: 2,
});

for (const [name, email] of Object.entries(emails)) {
  for (const [themeName, theme] of Object.entries(themes)) {
    const map = dataUrl(
      `site/src/assets/terrain/${theme.map}`,
      "image/svg+xml",
    );
    await page.setContent(
      `<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Faculty+Glyphic">
      <style>
        body { margin: 0; overflow: hidden; height: ${height}px; background: ${theme.paper} url(${map}) ${email.mapOffset} / 1150px auto; }
        svg { position: absolute; inset: 0; }
        .logo { position: absolute; left: 40px; top: 30px; display: flex; align-items: center; gap: 10px; font: 27px "Faculty Glyphic"; color: ${theme.ink}; }
      </style>
      <svg width="${width}" height="${height}"><path d="${email.trail}" fill="none" stroke="${theme.trail}" stroke-width="4.5" stroke-linecap="round" stroke-dasharray="0.1 11"/>
        <g transform="translate(${email.pin})">
          <ellipse cy="1" rx="9" ry="3" opacity=".18"/>
          <path d="M0 0C-5-9-15-17-15-28a15 15 0 1 1 30 0C15-17 5-9 0 0Z" fill="${theme.trail}"/>
          <circle cy="-28" r="5.5" fill="#fffbf2"/>
        </g></svg>
      <div class="logo"><img src="${dataUrl(`brand/${theme.logo}`, "image/svg+xml")}" height="42">Curolia</div>`,
      { waitUntil: "networkidle" },
    );
    const fontsLoaded = await page.evaluate(
      () =>
        document.fonts.check('27px "Faculty Glyphic"') &&
        document.fonts.size > 0,
    );
    if (!fontsLoaded) throw new Error("The fonts did not load.");
    await page.screenshot({
      path: fileURLToPath(new URL(`${name}-${themeName}.jpg`, outDir)),
      type: "jpeg",
      quality: 80,
    });
  }
}

await browser.close();

# Agent notes (Curolia monorepo)

## Keeping these instructions current

- This repository is the **only source of truth for agent instructions**. Any other agent memory (a tool's project memory, chat history) is derived from it, and the repository wins where they differ.
- When you learn a lasting rule, product decision or fact about the project, write it here or in the relevant README, in the same PR as the change or in a small one of its own. Update other memory only alongside that.
- This repository is **public**. Leave out account details, personal information, quotes from people and work in progress.
- Builds, tests, releases and deploys must run on GitHub Actions and the repository's own scripts. **No infrastructure may depend on an AI agent** or its scheduled tasks.

## Monorepo scripts (root `package.json`)

- The **root** `package.json` should only expose **`turbo run …`** for build/lint/typecheck/test/dev (plus **`prettier`** **`format`** / **`format:check`**, since Prettier is a direct root devDependency). Do **not** add thin wrappers that chain **`npm run -w`** or other workspaces from root (e.g. avoid **`codegen && turbo build`**).
- **CI/CD** and **developers** orchestrate codegen and checks via **Turbo** (e.g. `npx turbo run lint typecheck test build`). Prefer Turbo **`codegen`**: **`@curolia/brand`** (`generate:web`) then **`@curolia/web`** (`plugins:sync`), wired with package-scoped task dependencies in the root **`turbo.json`**. Do **not** add root **`package.json`** chains of **`npm run -w …`**. Underlying scripts stay on each workspace **`package.json`**; each participating package exposes its own local script for Turbo to run.
- Keep task orchestration in the root **`turbo.json`**. Avoid per-package **`turbo.json`** files unless a package has a genuinely local, package-specific graph that cannot be expressed clearly from the root.

## Releases

- Merging to **`main`** does **not** deploy. **`release.yml`** keeps one release PR (**`next-release`** → **`releases`**) with everything tested on `main`; merging it, by hand or on the weekly schedule, starts **`deploy.yml`**. Do not merge or push to **`releases`** unless asked to release. See **Releases** in **`README.md`**.
- **`staging.yml`** deploys the newest tested `main` commit to **next.curolia.com**, with its own database. Check changes there before a release. It must never name a production Supabase or Vercel project. See **Staging** in **`README.md`**.
- The same workflow then publishes that commit's Android app to Google Play's **internal testing** track, using the staging database. Releases publish to Google Play only on the track in **`PLAY_STORE_RELEASE_TRACK`**, never on `internal`. See **Google Play** in **`README.md`**.
- When users will notice a change, add a line **`What's new: …`** to the PR description: one plain sentence for users, without code terms (e.g. `What's new: You can now swipe between photos on touch screens.`). The release PR collects these for the app's What's new section; without one, it uses the title of **`feat`** PRs.

## Pull requests and dependencies

- Agents may merge a PR when all its checks are green and they are confident in the change. Otherwise leave it for the maintainer's review. Merging to **`main`** is not releasing.
- **E2E is not a required check**, so GitHub lets a PR merge while it is red or still running. Wait for it: a red Test run on `main` keeps later commits out of the release PR.
- **iOS** has no automatic check, because GitHub has too few Xcode 27 machines. After a change to the native project or Capacitor packages, start **Actions → iOS** by hand. A run cancelled after 15 minutes with "not acquired by Runner" says nothing about the build; start it again.
- Commits merged with the workflow token (Dependabot auto-merge) start no Test run on `main`. They reach the release PR with the next merge made by a user account.
- Dependabot branches often fail because their lockfile nests duplicate copies of `vitest`, `vite` or `react-router`. Combine the updates and re-resolve those lockfile entries.
- **`tsc`** is **TypeScript 7** (`@typescript/native` in the root `package.json`). The package named **`typescript`** is an alias of TypeScript 6 (`@typescript/typescript6`), because `typescript-eslint`, Storybook and the Vercel CLI still use its JavaScript API. Drop the alias once they support 7. Keep **`@types/node`** on the Node.js major in `engines`. Dependabot skips the `typescript` and `@types/node` majors (`.github/dependabot.yml`).
- Import **`@capacitor/geolocation`** lazily and only in the native apps; it loads about 70 KB on import.

## Android app

- The Android app (`apps/mobile/android`) shows the web app in a Capacitor web view, except for the screens that are rebuilt natively, so a web feature is also an Android feature. Check new screens at phone size with the status bar and back button rules under **Product decisions**.
- **`apps/mobile/parity.json`** lists every page in `apps/web/src/pages` and every plugin, with how Android shows it: `webview`, or `native` once it is rebuilt in Kotlin. A test in `turbo run test` fails when a page or plugin is missing from the list, so add the entry in the PR that adds the feature.
- A `native` entry names its Android test in **`test`**. A PR that changes such a page or plugin on the web makes the same change in the Android code and its test, or says in its description why Android needs none.
- A feature that works in a browser but not in the web view (file downloads, pop-up sign-in, links that open a new tab) is not done until it works in the app.

### Checking Android work without a phone

- **Build and unit tests** run anywhere with Java 21, Node.js 24 and access to `dl.google.com`: `source <(apps/mobile/scripts/setup-android-sdk.sh)`, then `npx turbo run sync --filter=@curolia/mobile` (with `VITE_SUPABASE_URL` and `VITE_SUPABASE_PUBLISHABLE_KEY` set; the staging values in `staging.yml` are public), then `./gradlew assembleDebug verifyRoborazziDebug` in `apps/mobile/android`. Revert what `cap sync` changes in the manifest and the iOS project before committing.
- **Native screens** are written in Kotlin with Jetpack Compose under `apps/mobile/android/app/src/main/java/com/curolia/app/ui`, inside **`CuroliaTheme`**. Its colors are generated from `packages/ui/src/styles/tokens.css` by **`npm run generate:theme -w @curolia/mobile`**; a test fails when they are out of date. Do not write color values in Kotlin.
- **A native screen replaces one web route.** The web router stays in charge of where the person is: the route wraps its page in **`NativeScreenRoute`** (`apps/web/src/routes/native-screen-route.tsx`), which in the Android app asks the **`NativeScreen`** plugin (`nav/NativeScreenPlugin.kt`) to draw the screen over the web view and hides it when the route closes or another screen covers it. The screen sends its back arrow and links back to the router. To add one: write the screen under `ui/`, name it in the plugin's `screens` and in `nativeScreens` (`apps/web/src/lib/native-screen.ts`), wrap the route, and set the page to `native` in `parity.json`.
- **The native map** (`ui/map/`, MapLibre Native) is unfinished and behind the feature flag **`nativeMap`**. The web app still works out which map an address means (`native-map-page.tsx`) and passes it to the screen, which stays alive while another screen covers it. Such a kept screen must not take Android's back button while it is covered: check `LocalScreenInFront` in its `BackHandler`. The Android check builds its app with the flag on (`VITE_FEATURE_NATIVE_MAP`), adds a few pins to the new account (`android-seed-pins.py`) and prints a picture of the map, so look at that picture after changing the map. Which markers are drawn as one group, and where a tap on a group zooms to, is `MapCollisions.kt`: the same rules, numbers and test cases as `apps/web/src/lib/pin-map-collisions.ts`, so change both together. Markers are pictures drawn by `MarkerImages.kt` to the sizes of `MapMarker` in `packages/ui`; photo markers are not drawn yet. A tapped pin opens a sheet over the lower half with its title, days, tags and text; dragging it up or its button opens the pin's page (still a web screen), which stands in for the sheet's full height. A screen takes what it needs from the web app as `params` of `useNativeScreen` (text only, so lists go as JSON); when they change, the screen that is already up gets the new ones and keeps its state. The map's name opens the list of maps the web app passes; tag filters and "Fit pins" sit at the bottom right. Search opens from the bottom left (`MapSearch.kt`): it looks through the open map's pins on the phone and asks Photon for places, as the web does; maps, people and commands are not in it. "My location" (`MapLocation.kt`) is our own button up to Android 16 and, from Android 17, the button Android draws itself (`androidx.core.locationbutton`), as on the web; the emulator in the check runs Android 16, so only the first is checked. Icons Material's small set lacks are drawn from the web's Lucide paths in `MapIcons.kt`, not by adding the large icon library.
- **The native pin page** (`ui/pin/`) is unfinished and behind the feature flag **`nativePin`**; the Android check builds its app with the flag on. The web app works out which pin an address means and whether the person may change it (`native-pin-page.tsx`); an address that leads to no pin gets the web page. The screen shows the title, days, place, the pins before and after it in order of days (`tripPlace`) with the trip as a line of dots (`TripTimeline.kt`, laid out by the rules of `TripTimeline` in `packages/ui`), tags, text, photos, links and who made or changed the pin. The place follows the web's `pinLocationLabel`, and the text is drawn by `Markdown.kt`, which knows paragraphs, headings, lists, bold, italic, code and links. Photos are loaded by Coil from addresses that `SupabaseRest.signedPhotoUrls` signs; a screen takes a `photo` slot, so its pictures need no network. A tapped photo opens over the whole screen, where a swipe goes to the next, two fingers or a double tap zoom in (`PhotoZoom.kt`) and Android's back button closes it. Still missing: pictures of links, weather, the linked place and plugin sections.
- **The native pin form** (`ui/edit/`) is unfinished and behind the feature flag **`nativePinEdit`**; the Android check builds its app with the flag on. It changes a pin's title, days, text and tags, with the web form's rules for the days, saves them straight to the database (`PinEditSource`), and deletes the pin after asking. For the place, photos and links it opens the web's form, which is the same address with `?form=full`. A native screen that saves calls `Changes.pinsChanged()`, so that kept screens such as the map read their pins again, and the web app forgets what it had loaded when the screen closes (`native-pin-edit-page.tsx`).
- **The native blog and gallery** (`ui/list/`) are one screen with two looks, behind the feature flag **`nativeLists`**; the Android check builds its app with the flag on. They load the map's pins and photos once (`ListSource`), order them by the web's rules (`orderedPins`) and share the switch between map, blog and gallery with the native map (`ViewTabs`). A card or story opens the pin's page. The header chooses the order, which the phone keeps for each map, and the tags to keep; the chosen tags are shared with the native map (`TagFilters`) for as long as the app runs. Still missing: the owner's card and the web's shrinking header.
- **Data for native screens** comes from `data/SupabaseRest.kt`, which calls Supabase's REST API as the signed-in person. Keep each screen's composable free of loading code (`NotificationsScreen` takes its state, `NotificationsRoute` loads it), so its pictures need no network.
- **Pictures of native screens** are drawn without a phone or emulator: `./gradlew recordRoborazziDebug` writes them to `app/src/test/screenshots`, and the Android check fails when a screen no longer matches its picture (`verifyRoborazziDebug`). Give every native screen a screenshot test in light and dark, look at the picture, and commit it.
- **The Supabase session** is kept in native code (`session/SessionStore.kt`), so native and web screens share one sign-in. Only that class refreshes it; in the Android app supabase-js reads and writes it through the `Session` plugin (`apps/web/src/lib/native-session-storage.ts`) with its own refresh turned off. Native code that calls Supabase takes its token from `sessionStore(context).fresh()`. Signing in and out stay on the web screens.
- The Compose version is the newest that accepts Capacitor's `compileSdkVersion`; raise both together.
- **An emulator** needs hardware virtualization (`/dev/kvm`), which cloud containers lack. The **Android** check starts the app on one for every pull request with **`apps/mobile/scripts/android-smoke.sh`**. The check's app uses the staging database, and the script then signs up with a new account, opens the native notifications screen, restarts the app to see that it is still signed in, and on the native map opens the list of maps, filters by a tag, finds a pin with the search, asks for the phone's position, checks the map's counters, opens a pin's page with its photo, changes its title on the native form, looks at the gallery and the blog, and deletes a pin. Its log prints the text on screen, any crash and a small copy of each screenshot, which **`apps/mobile/scripts/android-log-pictures.sh`** turns back into files; the `android-smoke` download has the screenshot, the screen's text and the device log. Extend that script when a change needs more than the first screen, and read the result from the run.
- **Web screens** are checked in a phone-sized browser as before; the web view runs the same code.
- What no check covers is how the app feels on a real phone: say so in the PR when a change depends on it.

## Database TypeScript types

- **Do not hand-edit** `apps/web/src/lib/database.types.ts`. It is generated from the Supabase schema. Do **not** paste or invent table definitions here to “fix” TypeScript when codegen has not run yet—doing so drifts from the real DB, duplicates partial edits (other tables/columns change too), and violates this repo’s single source of truth.
- After adding or changing migrations, apply them to the **local** database, then regenerate types. Prefer migrating without wiping data:

  ```bash
  npm run db:migrate -w @curolia/supabase
  npm run db:types -w @curolia/supabase
  ```

  (`db:types` runs `supabase gen types typescript --local > apps/web/src/lib/database.types.ts` from the `@curolia/supabase` package and requires local Supabase to be running with migrations applied.)

- In migrations, write extension functions and types with their schema (`extensions.digest`, `extensions.geometry`). Staging applies migrations with a login that does not have `extensions` on its search path, so they fail there without it.
- Use `npm run db:reset -w @curolia/supabase` only when you intentionally want a full local reset, not as the default after routine schema changes.

## E2E tests (`@curolia/e2e`)

- **Playwright** critical-path suite in **`tests/e2e`**: map load, pin detail (desktop side panel + mobile bottom sheet), pan/zoom, collision, search, explore, settings, auth, plugins, marketing hydration. Asserts **no errors**, **UI behavior**, and **perf budgets** (counter probe + baseline timing deltas).
- **Not** part of the default **`turbo run test`** graph — run via **`npx turbo run e2e --filter=@curolia/e2e`** (Turbo runs **`@curolia/web#codegen`** first per **`turbo.json`**). CI uses the same Turbo task in **`.github/workflows/test.yml`**. The workspace scripts **`npm run e2e -w @curolia/e2e`** invoke Playwright only; use Turbo unless you have already run codegen.
- **Prerequisites:** local Supabase running (`npm run db:start -w @curolia/supabase`). Seed the namespaced E2E user/map (**additive**, never **`db:reset`**):

  ```bash
  npm run db:seed:e2e -w @curolia/supabase
  npx turbo run e2e --filter=@curolia/e2e   # full suite
  npx turbo run e2e --filter=@curolia/e2e -- --grep @smoke   # smoke subset
  ```

- **Supabase credentials** are **not** hardcoded. **`db:seed:e2e`** and **`e2e`** scripts load **`SUPABASE_URL`**, **`SUPABASE_SECRET_KEY`**, and Vite publishable key from **`supabase status -o env`** via **`packages/supabase/scripts/run-with-local-supabase-env.mjs`**. Override by exporting those vars yourself; seed fails fast if they are missing.
- **Perf probe:** when **`VITE_E2E=1`** (set by Playwright `webServer`), **`apps/web`** exposes **`window.__curoliaPerf`** counters on hot paths (`markerRestack`, `collisionZoomSearch`, `sheetAnimationReset`, …). Prod-stripped; instrument with **`perfCount()`** / **`perfProbeCount()`** only behind that gate.
- **Baselines:** each run writes **`tests/.metrics/metrics.json`** (gitignored); compare with **`npm run compare-baseline -w @curolia/e2e`** against **`tests/baselines/main.json`** (counters: any increase; timings: +25%). PRs fail on regressions (`E2E_ENFORCE_BASELINE=1`); **`main`** reports warnings and does not block CD. Do **not** auto-commit the baseline — update it with **Actions → Update E2E baseline** (or `--refresh-baseline` locally). See **`tests/e2e/README.md`**.
- **Page cost benchmark:** **`npx turbo run bench --filter=@curolia/e2e`** measures a **production build** (JS/CSS size, Supabase requests, repeated requests, markers) for landing, login, map, blog and gallery against hard limits in **`tests/baselines/page-cost.json`**. Same enforcement as above. Keep the entry bundle small: app routes live behind **`apps/web/src/routes/lazy-app-area.tsx`**, so do not import app code from **`App.tsx`**, **`main.tsx`** or the login page. The same goes for the styles of a feature that few maps show or that is behind a flag: give it a component of its own and load that lazily, as with **`@curolia/ui/map-timeline`**.
- **CSS order across chunks is not guaranteed.** When a CSS module overrides another component's rule, make the override more specific (or lower the base with **`:where()`**) instead of relying on import order.
- When adding map-critical flows or perf-sensitive paths, extend specs in **`tests/e2e/specs/`** and tighten budgets in **`tests/e2e/lib/budgets.ts`** after observing real numbers locally.

### Running E2E in a sandboxed container

- Start `dockerd`, run `npx turbo run functions:sync codegen`, then start Supabase. If its images can't be pulled, set `SUPABASE_INTERNAL_IMAGE_REGISTRY=docker.io`.
- If Playwright's own Chromium can't be downloaded, temporarily point `executablePath` at the installed browser and turn video off, in the Playwright config and global setup. Do not commit that.
- Blocked hosts (jsDelivr, Gravatar) cause console errors, "emojis is not iterable" and a failing `@curolia/ui` test run. A missing user id means `seed.json` is stale. CI is the real check for these.
- Android builds need `dl.google.com`; see **Checking Android work without a phone**.

## Performance

- **Map speed is a top priority**: a slow map makes the whole app feel bad. Do not raise a performance limit or refresh a baseline without the maintainer's approval, and only as a temporary step while the speed is brought back.
- **The native Android map** counts its work in `MapPerf.kt`. `MapSpeedTest` limits the pairs of pins compared when a 750-pin map is grouped, and the Android check's journey ends by holding its counters against **`apps/mobile/map-budgets.json`** (`regroups` varies with the frames of a camera move, so its limit only catches a runaway; the others are exact). The same rule applies to these limits.
- A counter that varies between runs has more than once been a real bug, such as a late redraw. Trace it before calling it runner noise. The desktop and mobile Playwright projects write to the same metric name, so the mobile run overwrites desktop.
- After splitting code, compare computed styles of the old and new builds; E2E does not catch a changed CSS order. After changing how data is requested, run the full E2E suite, because faster lookups can expose races.
- The dev server mounts the map twice (React strict mode), so a map opened with a `bbox` link is framed wrong there. Check first-load camera behavior in a production build.

## Product decisions

- **Errors from third-party providers** (Last.fm, Google, Spotify, …) are never shown to users. Show Curolia's own message and keep the provider's error in the server logs.
- **Pin cover:** the photo with `photos.is_cover`, else the pin's first photo. Use `pinCoverPhoto()` wherever a pin shows a single photo.
- **Route between pins on the map:** always orange dots (`pin-map-route-layers.ts`), never the colors of the pins. The dots beside the open pin are larger. They are one dashed line layer; drawing each dot as an icon made a map with 750 pins slow. The native Android map does not draw the route yet and gets the same style.
- **Timeline in the map view:** a panel below the map, not a view of its own. Maps where some pins have dates show its handle at the bottom center; it starts collapsed. On for everyone; the flag **`timelineView`** can still turn it off.
- **Trip timeline on a pin:** pins from the same day are separate dots on one row, clearly closer together than pins from different days.
- **Phone bottom sheets** on the map open at half the screen, then full screen. Do not add more heights.
- **Tapped pins and marker groups** stay clear of the top menu and the bottom controls.
- **Phone search** opens from a button at the bottom left into a bar over the top; there is no always visible bar.
- **Phone blog and gallery** keep only the logo in view once scrolled, on a round button that fits closely around it. A tap on it opens the rest of the header, a second tap goes to the map home, and scrolling on closes it again.
- **Logo:** use the full mark at every size, with the lighter `icon-dark` colors on dark surfaces. There is no simplified small version.
- **Full-screen UI** must not overlap the phone's status bar and must still look right in mobile browsers. Android's back button closes an open photo or sheet before it leaves the app. Check with the DevTools protocol's `Emulation.setSafeAreaInsetsOverride`.
- **Profile visibility:** only **Public** profiles may be indexed by search engines. **Unlisted** profiles are open to anyone with the link, but known search and AI crawlers are refused, and search and the discover list on What's new leave them out. They can be followed without approval, and their name still shows on their public maps and in follower lists.

## Plugin packages

- Implementations live under **`packages/plugins/<plugin-id>/`** (e.g. `@curolia/plugin-ical`). The root `package.json` **workspaces** list must include **`packages/plugins/*`** so nested plugin packages participate in the monorepo install.
- Inter-package deps use **`file:`** specifiers (e.g. `@curolia/web` → `packages/plugin-contract`) so installs work on npm versions that do not support the `workspace:` protocol.
- Shared **manifest / contribution types** live in **`@curolia/plugin-contract`** (`packages/plugin-contract`). Use that for declaring global settings, per-map settings, app hooks, and Edge Function metadata.
- **`@curolia/brand`** and **plugin registry** (`apps/web/scripts/generate-plugin-registry.mjs`, **`npm run plugins:sync -w @curolia/web`**) must not run from **`apps/web` lifecycle hooks**. Run them via Turbo **`codegen`** (or the two workspace commands directly) before builds/typechecks in **CI**, before **`vercel build`** in the deploy workflow, or locally—never from chained root **`package.json`** scripts.

- **Supabase Edge Functions** for a plugin live under `packages/plugins/<id>/supabase/functions/<slug>/`. After changing plugin-owned function sources, sync into the Supabase CLI project (before `npm run functions:start -w @curolia/supabase` or remote `supabase functions deploy`):

  ```bash
  npx turbo run functions:sync
  ```

- **`functions:sync`** also:
  - copies each plugin’s `supabase/functions/<slug>/` into `packages/supabase/supabase/functions/` (those copies are gitignored)
  - runs `packages/supabase/scripts/extract-plugin-oauth-registry.ts` (via `tsx`) so `scopes-registry.gen.ts` is built from each plugin’s `src/oauth-registry.ts` (preferred; no React/CSS) or `pluginManifest.contributions.oauth` in `src/index.ts`
  - merges companion scopes at authorize time (e.g. Google OIDC `openid` / `email` / `profile`) via `@curolia/plugin-oauth` (`oauth-companion-scopes.ts`); the extractor’s strip step must match that module
  - keeps shared Edge helpers in each function’s own `lib/` (not a cross-function `_shared/` folder)

- **Plugin UI** belongs in `packages/plugins/<id>/`: manifest, config parsers, and React surfaces (`PinFormSection`, `PinDetailSection`, `PinPhotoImportSlot`, …) stay with the plugin (`react` and other host libs as `peerDependencies`). `apps/web` is the host—it wires routes, mounts contribution slots from the generated registry, and composes `@curolia/ui` primitives; it does not own plugin-specific panels. See `packages/plugin-contract/README.md` for pin surfaces and output scopes.

## Static pages (`@curolia/site`)

- Marketing and legal **pages** (`LandingPage`, `ContactPageContent`, `PrivacyPolicyPageContent`, `TermsPageContent`, `OpenSourceLicensesPageContent`) and embeddable **content** live in **`packages/site`**. Import via `@curolia/site/pages` and `@curolia/site/content`.
- **`apps/web`** wires routes in `App.tsx` and composes the product **About** dialog (`apps/web/src/components/about/about-dialog.tsx`) from `@curolia/ui/about-dialog` primitives and `@curolia/site/content`. **`@curolia/ui` must not** import other `@curolia/*` packages.
- **Storybook** for site: `npm run dev -w @curolia/site` (port 6007). Config is aligned with `@curolia/ui` but **duplicated** under `packages/site/.storybook` and `packages/site/src/storybook` so packages can diverge independently.
- **Landing page content** is in **`packages/site/content/`**: one JSON file per page in **`pages/`**, the menu and footer in **`site.json`**, photos in **`media/`** (named in content as `/media/…`). Change text and pictures there, not in the components. Sections alternate the text between right and left in the order they are listed. The end of the page (photo, open source text, call to sign up) is shared in `site.json`; a page's own `closing` replaces only the parts it fills in (`pageClosing()`).
- **Content editor:** **`/admin/index.html`** is Sveltia CMS, a browser app that edits those files through GitHub (a saved entry becomes a pull request) or in a local checkout (**Work with Local Repository**, with `npm run dev -w @curolia/web`). Its fields are listed in **`apps/web/public/admin/config.yml`** and typed in **`packages/site/src/content/landing-types.ts`**: change both together, and let components cope with empty optional fields. The editor itself is copied from `node_modules` by **`cms:sync`** (part of `codegen`).
- **Sections only audience pages use** (`steps`, `sources`) each keep their styles in a plain stylesheet of their own (**`packages/site/src/styles/landing-steps.css`**, **`landing-sources.css`**, `lx-` class names) that the section links itself, so a page loads only what it shows. `landing.module.css` is part of the first load of every page, the map included, so put styles there only when the home page needs them.
- **Stories** are files of their own in **`packages/site/content/stories/`**; a page names a story in a section of kind `story`, and `withStories()` fills it in. A new story in the editor asks for the address of a public pin and copies its title, date, place and text; **Copy photos from the pin** then saves scaled-down copies of its photos with the story. Everything stays editable, and a story can be written by hand. Each story also has a page of its own at **`/stories/<file name>`** (`story-page.tsx`), which shows its `body` (Markdown; a heading becomes a large quote) or else the short text; a story with a `body` gets a link to that page wherever it is shown. This is **`apps/web/public/admin/story-tools.js`** (plain JavaScript with the editor's own React, no build step), which asks **`GET /api/pin-story?url=…`** on production (`apps/web/src/ssr/pin-story.ts`, public and unlisted maps only).
- **Audience pages** live at **`/for/<name>`**. A new page file with such an address gets its route, sitemap entry and search description by itself (`audiencePaths`). Other addresses have no route, so the editor refuses them. A page's **`theme`** picks its colors: each look is a small stylesheet of its own (**`packages/site/src/styles/landing-theme-*.css`**) that sets the colors and map tiles `landing.module.css` reads, so a new look is a new file plus an entry in `themeHrefs` and the editor's list. A dark look also sets `--button-ink`, `--print-ink` and `--glass` (see `landing-theme-night.css`).
- **Pictures of the app** on public pages are drawn, not captured: they look like the app but show only the controls that explain the section (the map's name, the view switch, tags, dates) and may differ a little from it. Use real photos from the site, the same example map across the pictures, and a subject that fits the page.
- **Dark mode:** the default look (no `theme`, or `map`) follows the app's theme. `landing.module.css` sets its dark colors under `.dark`, the class next-themes puts on the page; the other looks stay as they are. Where a light and a dark picture exist (the logo, a feature's `screenshot.darkSrc`), both are in the page and the classes `markLight` and `markDark` show one. The pictures of the app in `content/media/landing/screen-*.jpg` come in such pairs, so make both when one changes.
- **Text pages** (privacy, terms, open source, contact) are in **`packages/site/content/texts/`**, one file each, with the long text in Markdown. **`markdown-text.tsx`** draws only what the editor's buttons offer (headings, lists, bold, italic, links), to keep a Markdown library out of the first load. A page's `prints` are up to two photos beside the text on wide screens (`text-prints.tsx`). The About dialog shows the same texts. Licenses, plugins and developers stay in code, because they are built from generated data.
- **Live preview:** the editor shows **`/cms-preview/index.html`** beside its form and sends it the unsaved entry (**`packages/site/src/cms/`**). That page is a Vite build of its own (**`apps/web/vite.cms-preview.config.ts`**), so it cannot change how the app's files are split, and it runs without cookies or storage. Prettier skips `packages/site/content/`, because the editor writes its own layout.
- **Sign in pages** (login, sign up, forgot and reset password) sit in **`SignInShell`** (`packages/site/src/pages/sign-in-shell.tsx`): the map, the logo and, on wide screens, the photo and title from `signIn` in `site.json`. The form inside stays the app's (`LoginLayout embedded`).
- **Static pages share the landing pages' look**: `MarketingLayout`, `MarketingHeader` and `MarketingFooter` (**`packages/site/src/shell/marketing-shell.tsx`**) are the landing header, map and footer. `site.module.css` maps the app's colors to the map's on these pages. The plugins page groups plugins by what they do in **`src/content/plugins-overview.tsx`**; name a new plugin in a group there.
- **Contour map artwork** (`src/assets/terrain/*.svg`, `src/content/terrain-shapes.gen.ts`) is generated by **`npm run generate:terrain -w @curolia/site`** from `src/lib/terrain.ts` and committed. A test fails when the committed files are out of date.
- On the landing page, name a plugin only where it fits the section, and only plugins that work today (no experimental or upcoming ones).

## Web styling (`@curolia/ui`)

- **Design tokens and global CSS** live in **`packages/ui/src/styles/`** (import **`@curolia/ui/styles`** from `apps/web` `main.tsx`). Do not add Tailwind or app-local component CSS in **`apps/web`** or **`packages/plugins`**.
- **Primitives** (`Button`, `Dialog`, …) use **CSS modules** + **Base UI** under **`packages/ui/src/components/<slug>/`** (one directory per component: **`<slug>.tsx`**, optional **`<slug>.module.css`**, **`index.ts`**, optional **`<slug>.stories.tsx`**).
- **`package.json` `exports`** use one entry per slug: **`./<slug>`** → **`./src/components/<slug>/index.ts`** (no aliases—e.g. `@curolia/ui/main-toolbar`, not `main-toolbar-panel`). Add a matching export when you add a component directory.
- **Storybook** (`npm run dev -w @curolia/ui`): colocate **`*.stories.tsx`** in the component directory; use a **literal** flat `title: "…"` (no `Components/` prefix) plus **`componentStoryMeta(summary, usage)`** from **`src/storybook/docs.ts`** (CSF cannot index dynamic meta factories). Per-story notes use **`storyDocs("…")`**. Prop tables come from Storybook's TypeScript docgen, not a central registry. **`.storybook/storybook.lock`** is written by the Storybook CLI; commit it and never edit it. Docs **Show code** is post-processed by **`src/storybook/transform-story-source.ts`**. After UI changes run **`npx turbo run typecheck`** / Storybook build as usual.
  - **New components and variants need stories.** When you add a **`@curolia/ui`** component, export, or meaningful visual variant (new prop, state, layout shell), add or extend **`*.stories.tsx`** in the same directory in the same change—include at least a default story plus any non-obvious states (empty, loading, mobile sheet, stacked/badge, long scroll lists, etc.). **`apps/web`** does not run Storybook; extract presentational UI into **`@curolia/ui`** when you want it documented and previewed there.
  - **Args** ([Storybook args](https://storybook.js.org/docs/writing-stories/args)): set `component` on meta and drive demos with story **`args`** so the default render passes props through. Put shared defaults on **`meta.args`**. Use **`satisfies Meta<typeof Component>`** and **`type Story = StoryObj<typeof meta>`** for typed controls.
  - **Interactive props** (checkbox, switch, pickers, lightbox `open`, etc.): `render: function Render()` plus **`useStoryArgs`** from **`src/storybook/args.ts`** (re-exports `storybook/preview-api`). Read with `const [{ prop }, updateArgs] = useStoryArgs<…>()` and call **`updateArgs({ prop: next })`** in handlers—do **not** use React **`useState`** in story `render` (composite layout demos like App Shell / Map may still use local state inside helper components).
  - Omit custom **`render`** when **`args`** alone is enough; use **`render: (args) => …`** / **`render: function Render(args) { … }`** only for composition (labels, portals, multi-instance rows).
- **`apps/web`** and **`packages/plugins`** compose UI via **`@curolia/ui` props and named components only**—no inline `className` utility strings (ESLint enforces this in `apps/web`) and no CSS module class imports from `@curolia/ui`.
- **Share styling through components and props, not exported class names.** When two surfaces need the same look (e.g. sidebar dropdown vs popover picker rows), add a focused component in **`@curolia/ui`** that owns the CSS module and accepts props such as **`icon`**, **`label`**, **`active`**. Do **not** export helpers like **`fooClassName()`**, raw **`styles`** objects, or other class-string factories for cross-file reuse—those leak module internals and drift quickly. Keep class names private to the component directory; expose behavior via named components and typed props instead.
- **Keep `@curolia/ui` generic; put product behavior in `apps/web`.** **`@curolia/ui`** exports reusable primitives and layout (buttons, search field chrome, result rows, map panels, …) with neutral names and no Curolia domain logic. **`apps/web`** composes those primitives into features (toolbar search, map page, pin flows, routing). Do not name ui components after app features (e.g. avoid **`GlobalSearch`** in ui—use **`search`** primitives; the app feature is **`Search`** in **`apps/web`**). Prefer **`SearchCombobox`** (or **`useSearchListKeyboard`**) for simple autocomplete pickers; use richer **`search`** primitives when the app needs custom sections, trailing toolbar actions, or non-standard dismiss/select behavior.
- A scrolling area that shows a **`PinPhotoGallery`** needs **`scrollbar-gutter: stable`**. The photos are sized to the width, so a scrollbar that comes and goes with their height makes them flicker.
- After changing plugin-owned UI, no `functions:sync` change is needed; run **`npx turbo run typecheck`** / **`build`** as usual.

## Feature flags

- Flags live in **`apps/web/src/lib/feature-flags.ts`**: add an entry with a description and a default, then read **`featureFlags.<name>`**. Changing the default in a PR switches a feature for everyone.
- To try the other side in one browser, open the app with **`?feature=<name>:off`** (or **`:on`**, **`:reset`**); the browser remembers it. Locally, **`VITE_FEATURE_<NAME>`** works too. The deploy workflows do not pass those variables on.
- A flag keeps two versions of a feature only until the choice is final. Then remove the flag and the unused version.

## Backwards compatibility

The app is in production for only two users (owner + one test user). **Do not** add backwards-compatibility code: no runtime migration paths, deprecated URL redirects, dual parsers, deprecation shims, or “support both formats” logic. Prefer clean breaks—update routes, APIs, and types directly and remove old code in the same change.

The **only** acceptable migration path is a **one-off Supabase SQL migration** to transform existing data at deploy time. Application code should assume the new shape only; no ongoing runtime compatibility layer.

## Git commits

- Use **[Conventional Commits](https://www.conventionalcommits.org/)**: `type(scope): short imperative summary` (e.g. `feat(web): add profile-scoped map URLs`, `fix(supabase): …`, `refactor(ui): …`).
- Common types: **`feat`**, **`fix`**, **`refactor`**, **`chore`**, **`docs`**, **`test`**, **`ci`**, **`build`**. Pick the type that best matches the change; optional **`scope`** is usually the workspace or area (`web`, `ui`, `supabase`, `routing`, …).
- Keep the subject line concise; add a body only when the “why” is not obvious from the subject.

## Public REST API (`@curolia/api`, alpha)

- Host-agnostic router in **`packages/api/src`** (`handle(request, deps, { basePath })`, no runtime deps). The Supabase adapter is **`packages/api/supabase/functions/api/index.ts`**; **`functions:sync`** copies it plus `src/*.ts` into `packages/supabase/supabase/functions/api/` (gitignored). To serve from another host (e.g. `api.curolia.com`), add a thin adapter with a different `basePath` and set **`VITE_PUBLIC_API_URL`** for the docs.
- Auth: **`api_keys`** stores only sha256 hashes (`create_api_key` / `resolve_api_key` RPCs). The function queries Postgres directly (**`SUPABASE_DB_URL`**, auto-provided): each request is a transaction with **`set local role authenticated`** and the owner's **`request.jwt.claims`** (as PostgREST does), so RLS and `auth.uid()` RPCs apply without JWTs or Supabase API keys. Handlers write parameterized SQL through the **`Db`** interface; cast JSON params as **`$n::text::jsonb`**.
- Plugins opt in via **`contributions.api`** and a React-free **`src/api-registry.ts`** (extracted into `api-registry.gen.ts` by `functions:sync`). Only list non-secret `mapConfigKeys`.
- v1 is **alpha**: change it freely, no backwards compatibility. Keep **`src/openapi.ts`** in sync with handlers—the `/developers` docs page renders from it.

# Curolia

Place memory app: **pins** (visits and spots) grouped in **maps** (collections you own or share), with a MapLibre view, blog, tags, photos, and plugins. Stack: **npm workspaces**, **Turborepo**, **Vite + React + TypeScript**, **shadcn/ui**, **Supabase** (Auth, Postgres, Storage), **MapLibre**.

## Monorepo

- `apps/web` — SPA package `**@curolia/web`\*\* (`turbo --filter=@curolia/web`)
- `apps/mobile` — Capacitor host `**@curolia/mobile**` (`android/`, `ios/` live here)
- `packages/supabase/supabase/` — Supabase project (migrations, `config.toml`, `functions/`) via `**@curolia/supabase**`
- `packages/brand/` — app logo + theme config (`**@curolia/brand**`) and generators for web/native branding assets
- `packages/plugin-contract` — shared plugin manifest / contribution types (`@curolia/plugin-contract`)
- `packages/plugins/*` — optional plugin packages (e.g. `@curolia/plugin-ical`); Edge sources sync into `packages/supabase/supabase/functions/` via `npx turbo run functions:sync`. Structured plugin payloads attached to pins (and future entities) use `**public.plugin_entity_data**` (see migrations). Plugins that need OAuth or external dashboards document setup in **their own README** (e.g. `[packages/plugins/google-photos/README.md](packages/plugins/google-photos/README.md)`, `[packages/plugins/spotify/README.md](packages/plugins/spotify/README.md)`, `[packages/plugins/lastfm/README.md](packages/plugins/lastfm/README.md)`).

Plugin architecture details: `[packages/plugin-contract/README.md](packages/plugin-contract/README.md)`.

See `[AGENTS.md](AGENTS.md)` for codegen rules (including **never hand-editing** `database.types.ts`).

Root scripts are Turborepo + Prettier only; see `**AGENTS.md` → Monorepo scripts**. The root `**turbo.json`\*\* owns cross-package ordering: branding runs before the web plugin registry, web checks/builds depend on codegen, and mobile sync depends on the web build.

Common commands (from repo root):

```bash
npm ci
npm run dev         # Turbo dev: Supabase stack/functions, Vite, Storybook
npm run build       # turbo run build
npx turbo run lint typecheck test build   # CI shape; Turbo pulls required codegen
npx turbo run sync --filter=@curolia/mobile   # prepare the iOS project; Turbo builds web and native assets first
npm run open:ios -w @curolia/mobile
npx turbo run generate:native android:content   # prepare the Android project, then open apps/mobile/android in Android Studio
```

The production **Vercel** job runs `**npx turbo run codegen`** after install, then `**vercel build**`with`**apps/web/vercel.json**` `**buildCommand**`: `**npm run build**`(the`**@curolia/web\*\*` Vite/TSC pipeline only).

## Hybrid Mobile (PWA + Capacitor)

- Web app ships as a PWA (installable + offline static shell caching).
- The iOS app lives under `**apps/mobile/ios**` and shows `**apps/web/dist**` in a Capacitor web view (`capacitor.config.json` is next to that folder). The Android app under `**apps/mobile/android**` is a native app in Kotlin, without Capacitor or the web app's files.
- From the repo root, let Turbo prepare them:
  - iOS: `npx turbo run sync --filter=@curolia/mobile` — builds web with `apps/web/.env`, regenerates native icons/splash, and runs `cap sync ios`; then `npm run open:ios -w @curolia/mobile`
  - Android: `npx turbo run generate:native android:content` — regenerates the icons and writes the texts the app shows; then open `apps/mobile/android` in Android Studio
- Signed-in app routes use `StackLayout`: the geographic **map** view and **blog** for the active collection stay mounted as the base layer; settings, pin detail, and other screens stack on top (back restores the base instantly). Mobile / native add slide transitions and hide the floating nav on stack screens; desktop keeps the nav and swaps stack layers without animation. Android hardware back pops the stack or exits on the base map/blog routes.

For iOS development, install **Xcode 27+** (required by Capacitor 9) and CocoaPods. For Android, install **Android Studio 2026.1.4+** with SDK 37. The apps support iOS 16+ and Android 8+ (API 26).

### Native emulator / simulator (local Supabase + live reload)

Native shells use the **Vite dev server** with the same `apps/web/.env` as the browser (`127.0.0.1:54321`). On **Android emulators**, the app rewrites that to `10.0.2.2` at runtime — no separate env file or dev script.

Start local Supabase first (`npm run dev` from repo root, or `npm run db:start -w @curolia/supabase`).

```bash
npm run dev -w @curolia/web              # terminal 1
npm run dev:android -w @curolia/mobile   # or dev:ios — terminal 2
```

Save a file in the editor and the WebView reloads automatically.

### Release versioning

Curolia uses a **single monotonic integer** for every surface (web, Android, iOS) — not semver. The same commit deployed to production gets the same number everywhere.

| Context                              | Version source                                                    |
| ------------------------------------ | ----------------------------------------------------------------- |
| **Production deploy** (`deploy.yml`) | `github.run_number` of that workflow run                          |
| **Internal testing** (`staging.yml`) | `next-<run number>`, with Android version code 1,000,000 + that   |
| **Local / PR builds**                | `dev` (`DEFAULT_APP_VERSION` in `scripts/resolve-app-version.ts`) |

Flow on deploy:

1. `resolve-version` job (`.github/actions/app-version`) computes `APP_VERSION` once per deploy.
2. **Vercel** sets `APP_VERSION` during `vercel build` → baked into `VITE_APP_VERSION` (About dialog, Bugsink `release`).
3. **Google Play** passes the same integer as `versionCode` and `versionName`, and runs `scripts/sync-native-version.ts` so the iOS Xcode project matches for future TestFlight/App Store jobs.

Helpers:

```bash
npm run version:resolve        # print resolved version (respects APP_VERSION env)
npm run version:sync-native    # write resolved version into iOS MARKETING_VERSION / CURRENT_PROJECT_VERSION
```

Android uses the same local defaults in `apps/mobile/android/app/build.gradle`; CI overrides with `-PversionCode` / `-PversionName`.

### Mobile CI/CD offload

Native builds are integrated into `.github/workflows/test.yml`:

- `android` job (Linux): `gradlew` under `apps/mobile/android`
- `ios` job (`xcode-27` runner): simulator `xcodebuild` under `apps/mobile/ios/App` (no signing)

Both jobs depend on the main `ci` job. The iOS job runs `**npx turbo run sync --filter=@curolia/mobile**`, so Turbo prepares native assets and builds the web output before Capacitor sync; the Android job runs `**npx turbo run generate:native android:content**`.

**GitHub Actions APK/IPA:** `VITE_SUPABASE_URL` and `VITE_SUPABASE_PUBLISHABLE_KEY` are injected per job (see workflow `ci`, `android`, `ios`). They must point at your **hosted** Supabase project (not `127.0.0.1`). Those jobs use `**environment: production`** so **GitHub environment secrets** work; a workflow-wide `env` block **cannot\*\* read environment-only secrets. If the `production` environment limits which branches may deploy, pull-request runs might not see those secrets — use repository secrets for PR CI, relax the rule, or add a separate environment for builds.

### Google Play (automated publishing)

Two workflows build a signed Android App Bundle with the same steps (`.github/actions/android-bundle`) and keep it as a download on the run:

- **Internal testing:** after each [staging](#staging) deploy, [`staging.yml`](.github/workflows/staging.yml) publishes the same commit to the `internal` track (up to 100 testers). That app uses the staging database, so testers sign in with their next.curolia.com account. It also shows the screens that Android draws itself and that are still switched off in releases. A small "Staging" tab on the left edge of every screen tells testers that these are not their real maps (`CUROLIA_ENVIRONMENT=staging`, which a release never sets). This is off until the repository variable `ENABLE_PLAY_STORE_DEPLOY` is `true`.
- **Releases:** [`deploy.yml`](.github/workflows/deploy.yml) publishes the released commit, with the production database, to the track named in `PLAY_STORE_RELEASE_TRACK`. Without that variable a release publishes nothing to Google Play. Never set it to `internal`: the app on that track would switch between the two databases, and its testers would be signed out each time.

Internal testing builds have higher version codes than releases, so a tester on both tracks keeps getting the internal build. See [Release versioning](#release-versioning).

Google Play tests each uploaded build with a robot that fills in forms. The database refuses sign-ups from the addresses Google publishes for its test devices (`private.refuse_test_robot_sign_up`), because emails to made-up addresses bounce and mail providers block senders with many bounces. The staging and deploy workflows turn that check on in Supabase. Android's `firebase.test.lab` setting does not identify these devices.

#### One-time setup

1. **Create the app** in [Play Console](https://play.google.com/console) (name Curolia, app, free). The package name `com.curolia.app` is fixed by the first upload.
2. **Create an upload key** and store the file and password somewhere safe. With Play App Signing, Google holds the key that signs what users install, and a lost upload key can be [reset](https://support.google.com/googleplay/android-developer/answer/9842756).

   ```bash
   keytool -genkeypair -v \
     -keystore curolia-upload.keystore \
     -alias curolia \
     -keyalg RSA -keysize 2048 -validity 10000
   base64 -i curolia-upload.keystore | pbcopy   # paste into ANDROID_KEYSTORE_BASE64
   ```

3. **Add the four `ANDROID_*` secrets** below to the GitHub `production` environment.
4. **Build the first bundle:** Actions → Deploy → Run workflow on `main`, with Google Play set to `build-only`. This also redeploys Supabase and Vercel from `main`. Download the bundle from the finished run and unzip it.
5. **Upload it by hand** in Play Console → Testing → Internal testing, add testers, and roll it out. Google's API cannot publish to an app that has no bundle yet.
6. **Give CI access:** in [Google Cloud Console](https://console.cloud.google.com/apis/library/androidpublisher.googleapis.com), enable the Google Play Android Developer API, create a service account without any roles, and download a JSON key. In Play Console → Users and permissions, invite the service account's email with **Release apps to testing tracks** for Curolia. Save the JSON as `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON`.
7. **Test it:** run Deploy again with Google Play set to `publish`, which uses the `internal` track when `PLAY_STORE_RELEASE_TRACK` is not set. If Play answers "Only releases with status draft may be created on draft app", set `PLAY_STORE_RELEASE_STATUS` to `draft` until the app setup in Play Console is complete.
8. **Turn it on:** set `ENABLE_PLAY_STORE_DEPLOY` to `true`.

#### GitHub `production` environment secrets

| Secret                             | Purpose                                                             |
| ---------------------------------- | ------------------------------------------------------------------- |
| `ANDROID_KEYSTORE_BASE64`          | Base64-encoded upload keystore                                      |
| `ANDROID_KEYSTORE_PASSWORD`        | Keystore password                                                   |
| `ANDROID_KEY_ALIAS`                | Key alias (`curolia` with the command above)                        |
| `ANDROID_KEY_PASSWORD`             | Key password (same as the keystore password with the command above) |
| `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON` | Full JSON key of the service account; not needed for `build-only`   |
| `GOOGLE_SERVICES_JSON_BASE64`      | Firebase `google-services.json`; see **Push notifications**         |

#### Repository variables

| Variable                    | Default     | Purpose                                                             |
| --------------------------- | ----------- | ------------------------------------------------------------------- |
| `ENABLE_PLAY_STORE_DEPLOY`  | _(off)_     | `true` publishes every tested `main` commit to internal testing     |
| `PLAY_STORE_RELEASE_TRACK`  | _(off)_     | Track for releases: `alpha` (closed), `beta` (open) or `production` |
| `PLAY_STORE_RELEASE_STATUS` | `completed` | `draft` uploads without rolling out; needed while the app is draft  |

#### Before a public release

- Finish the store listing, content rating, data safety form, and privacy policy link (`/privacy`).
- Google requires apps with sign-up to offer [account deletion](https://support.google.com/googleplay/android-developer/answer/13327111) in the app and on a web page. Both are there (see [Deleting an account](#deleting-an-account)); enter `https://curolia.com/delete-account` under **Data deletion** in the data safety form.
- Google asks apps with content made by users for reporting and blocking inside the app. The website and the Android app have both; see [Reports and blocks](#reports-and-blocks).
- The terms do not say yet which content and behavior are not allowed, which Google's [user-generated content policy](https://support.google.com/googleplay/android-developer/answer/9876937) asks for. Sign-up already asks people to agree to the terms, as that policy requires.
- Submit the Advertising ID and Location permission declarations in Play Console, and make the target age match the privacy policy.
- Personal developer accounts created after 13 November 2023 need a [closed test](https://support.google.com/googleplay/android-developer/answer/14151465) with at least 12 testers for 14 days in a row before they can apply for production.

To release to everyone, grant the service account **Release to production** and set `PLAY_STORE_RELEASE_TRACK` to `production`, or set it to `alpha` and promote that closed testing build from Play Console. Never promote a build from the internal testing track: it uses the staging database, so real people would land on next.curolia.com's data.

## Supabase (local, recommended for now)

Prerequisites: [Docker](https://docs.docker.com/get-docker/) (or another engine the [Supabase CLI](https://supabase.com/docs/guides/cli/getting-started) can use).

From the repo root:

```bash
npm install
npm run db:start -w @curolia/supabase
npm run db:reset -w @curolia/supabase   # optional: wipe local DB and re-apply all migrations
npm run db:status -w @curolia/supabase
```

Point the web app at the local API (defaults are stable):

1. Create `apps/web/.env` (see `[apps/web/.env.example](apps/web/.env.example)`).
2. Set `VITE_SUPABASE_URL` to the **API URL** from `npm run db:status -w @curolia/supabase` (usually `http://127.0.0.1:54321`).
3. Set `VITE_SUPABASE_PUBLISHABLE_KEY` to the **publishable key** (`sb_publishable_…`) from that same command.

Then run `**npm run dev`** from the **repo root** (Turbo runs `**@curolia/supabase#stack`** once: `supabase start`+`**functions:sync**`, then `**supabase functions serve**`, **Vite**, and **Storybook** (port 6006) in parallel after that). Open the web app URL from Vite's output. [Studio](http://127.0.0.1:54323) lists tables and auth users. [Mailpit](http://127.0.0.1:54324) catches auth emails if you turn confirmations back on.

Stopping: Ctrl+C stops the Turbo dev tasks; `**npm run db:stop -w @curolia/supabase`\*\* stops Docker when you're done.

**Edge Functions:** `**npm run dev`** pulls plugin handlers in via `**stack**`. After changing files under `**packages/plugins/\*/supabase/functions/**`, restart `**npm run dev**`(or run`**npx turbo run functions:sync**`and restart`**functions serve\*\*` only).

### Push notifications

The Android app shows everything that appears under **Notifications** as a push notification too, for people who turned it on in the app's settings. The web and the iOS app have no push notifications, so they do not show the setting.

A new notification puts a message for each of the person's phones in `public.push_notification_outbox`, and the database calls the **`push-dispatch`** Edge Function at once (`pg_net`). That sends it with Firebase Cloud Messaging. What fails for a moment is tried again every few minutes for a day (`private.run_push_dispatch()`, on `pg_cron`). `public.push_tokens` holds the phones, by their Firebase installation id. The app adds its phone when push is on, and removes it when the person signs out.

**One-time setup:**

1. In the [Firebase console](https://console.firebase.google.com/), create a project (Google Analytics is not needed) and add an Android app with the package name `com.curolia.app`. Download its `google-services.json`, skip the other steps, and save the file as the secret `GOOGLE_SERVICES_JSON_BASE64` in the GitHub environment **production**: `base64 -w0 google-services.json` (on macOS `base64 -i google-services.json`).
2. In the same project, open Project settings → Service accounts → **Generate new private key**. Save the whole JSON as the secret `FIREBASE_SERVICE_ACCOUNT_JSON` in both GitHub environments, **staging** and **production**.

The next staging deploy and the next release then turn it on by themselves (`scripts/set-up-push.sh`). Without these secrets the workflows give a warning and everything else works.

To see what was sent and why something was not, in the SQL editor:

```sql
select created_at, status, attempts, title, last_error
from public.push_notification_outbox order by created_at desc limit 20;
```

**Locally:** set `PUSH_DISPATCH_SECRET` and `FIREBASE_SERVICE_ACCOUNT_JSON` in `packages/supabase/supabase/functions/.env`, and the same secret in the database (`update private.worker_config set value = '…' where key = 'push_dispatch_secret'`). Build the app with `google-services.json` in `apps/mobile/android/app`.

### Plugin sync jobs (background POI sync, etc.)

Plugin-owned `**plugin-sync-dispatch**` / `***-dispatch**` workers process rows in `**public.plugin_sync_jobs**`. `**pg_cron**` invokes dispatch using `**private.worker_config**` (not the browser).

**Local:**

1. Add `**PLUGIN_SYNC_DISPATCH_SECRET`** to `**packages/supabase/supabase/functions/.env**`(generate with `openssl rand -base64 32`).
2. After migrations, sync the secret into the local DB (so pg_cron can call dispatch):

```bash
 npm run db:sync-dispatch-secret -w @curolia/supabase
```

3. Restart `**functions serve**` after editing `**.env**`.

**Production (manual, one-time per secret rotation):**

1. Set `**PLUGIN_SYNC_DISPATCH_SECRET**` in Supabase **Edge Function secrets** (Dashboard → Edge Functions → Secrets). Generate with `openssl rand -base64 32`.
2. Copy the same value into `**private.worker_config**` so pg_cron can authenticate dispatch calls. In the Supabase SQL editor (or any linked `supabase db query --linked` session), run:

```sql
update private.worker_config
set value = '<your-plugin-sync-dispatch-secret>'
where key = 'plugin_sync_dispatch_secret';

update private.worker_config
set value = 'https://<project-ref>.supabase.co/functions/v1'
where key = 'plugin_sync_functions_base';
```

Replace `<project-ref>` with your Supabase project ref and use the same secret as step 1. The deploy workflow does **not** run this automatically.

### Deleting an account

People delete their own account under **Settings → Delete account** on the web and in the Android app; `/delete-account` explains it without signing in. The **`delete-account`** Edge Function checks the session and the typed email address, calls `public.delete_account()` and then deletes the stored files that function answers with.

- **Goes:** the sign-in, the profile, every map the person owns with all its content (also when it is shared), their comments and reactions everywhere, follows, notifications, API keys and linked plugin accounts.
- **Stays:** pins and photos they added to someone else's map, without their name, and reports: those about them keep their copy of what was reported, those they made lose the name.

It happens at once and cannot be undone. To delete an account for someone who cannot sign in, check that they own the email address, then run `select public.delete_account('<user id>')` in the SQL editor; the files it lists are left to the storage cleanup below. To try it, use the local stack or a new account on staging, never a real account.

### Cleaning up unused images

Deleting a pin or a map removes its photos from the database, not their files from the storage. A daily job in the database (`private.run_storage_cleanup()`, on `pg_cron`) finds stored files that nothing uses, keeps them on a list for seven days and then has the **`storage-cleanup`** Edge Function delete them. It uses the address and secret of the plugin sync jobs above.

- **What counts as used** is the view `private.used_files`. Files stored less than a day ago are left alone.
- **Deleting is off** until `unused_files_delete` in `private.worker_config` is `on`. Until then the job only keeps the list.
- **Nothing is deleted** when more than a quarter of all files (and more than 20) would go at once.

To see the list and what the last runs did, in the SQL editor:

```sql
select * from private.unused_files order by found_at desc;
select * from private.storage_cleanup_runs order by id desc limit 10;
```

### Plugin OAuth + Edge config (local)

Plugin OAuth is handled by the `**plugin-oauth**` Edge Function; encrypted tokens live in `**user_plugin_oauth_tokens**`. Provider client IDs/secrets and dashboard steps are **per plugin** — see:

- [Google Photos](packages/plugins/google-photos/README.md)
- [Spotify](packages/plugins/spotify/README.md)
- [Last.fm](packages/plugins/lastfm/README.md)

Common steps:

1. Run Supabase and functions (see above). After changing files under `**packages/plugins/*/supabase/functions/`**, run `**npx turbo run functions:sync**`and restart`**functions serve\*\*` if needed.
2. `**apps/web/.env**`: `VITE_SUPABASE_URL`, `VITE_SUPABASE_PUBLISHABLE_KEY` (see `[apps/web/.env.example](apps/web/.env.example)`).
3. `**packages/supabase/supabase/functions/.env**`: copy from `[.env.example](packages/supabase/supabase/functions/.env.example)`. Always set `**PLUGIN_OAUTH_ENCRYPTION_KEY**` (generate with `openssl rand -base64 32`) and `**PUBLIC_APP_ORIGIN**` (e.g. `http://127.0.0.1:5173`). Add provider vars for the plugins you use (`**GOOGLE_***`, `**SPOTIFY_***`, `**LASTFM_API_KEY**`). For push notifications see **Push notifications** above; for plugin sync jobs set `**PLUGIN_SYNC_DISPATCH_SECRET**` (see **Plugin sync jobs** above). Restart `**npm run functions:start -w @curolia/supabase`\*\* after edits.
4. `**redirect_uri` / Kong:** locally, Edge may see `SUPABASE_URL` as `**http://kong:8000`**. `**plugin-oauth**`maps that to`**http://127.0.0.1:54321**`for the OAuth callback when the hostname is`kong`. Override with `**SUPABASE_PUBLIC_PORT**`or`**PLUGIN_OAUTH_CALLBACK_URL**` if needed.

On first signup, a **profile**, personal **map**, and **owner** membership are created automatically (via the migration trigger).

### Hosted Supabase later

Use `supabase link` against your cloud project, then `supabase db push` for migrations. Copy that project’s URL and anon/publishable key into `apps/web/.env` for deployed or hybrid setups.

## Deploy (Vercel)

Configure the Vercel project **Root Directory** to `**apps/web`\*\* so it picks up `[apps/web/vercel.json](apps/web/vercel.json)`.

That file installs from the repo root, runs `**npm run build**` inside `**apps/web**` (`**buildCommand**`). `**codegen**` is executed through Turbo in CI **before** `vercel build` so generated assets exist. `**outputDirectory`** is `**dist**`relative to`**apps/web\*\*`.

Set the same Supabase env vars for Production (and Preview): `VITE_SUPABASE_URL`, `VITE_SUPABASE_PUBLISHABLE_KEY`.

Link the CLI from `apps/web` (creates `apps/web/.vercel/`) if you deploy locally: `cd apps/web && npx vercel link`.

### Releases

Merging to `main` does not deploy. [`release.yml`](.github/workflows/release.yml) collects merged changes in one release PR (`next-release` → `releases`) and production deploys when that PR merges:

- **Every Monday at 9:13 Amsterdam time** the release PR merges by itself. With nothing new, nothing happens.
- **To release sooner**, merge the release PR.
- **To hold a release**, mark the release PR as a draft. It then waits until you merge it or mark it as ready.

The release PR also proposes the text for the app's **What's new** section: the most important change, followed by "& more…". It picks that change from the PR descriptions:

1. The newest PR with a line `Highlight: …`.
2. Without one, the `What's new: …` line of the largest feature (`feat`), or else of the largest other change.
3. Without those, the title of the largest feature.

To announce something else, edit the text in the release PR's description, or clear it to post nothing; later merges leave an edited text alone. Adding a `Highlight: …` line to a merged PR's description works too, from the next update of the release PR on. The entry appears once the web deploy succeeds, and app admins can still edit it or add an image in the app. The full list of changes is folded up below it.

The PR only includes commits whose whole Test run passed on `main`, so a failing `main` keeps the last good commit ready to release. Everything up to that commit goes out together, database migrations included.

The `releases` branch has no app code: `COMMIT` is the commit last sent to production and `RELEASES.md` lists what each release contained. It has its own small workflow that starts the deploy when someone merges the PR, because GitHub runs that event from the branch merged into. Never merge `main` into it: the workflow token may not push workflow changes, which would block the weekly release.

If a deploy fails, re-run the failed jobs in its Deploy run. Actions → Release → Run workflow deploys the commit in `COMMIT` again. Actions → Deploy → Run workflow deploys any branch or commit without touching the release PR.

Merged PRs carry a label for each place where they are live:

| Label                 | Live on                                                    |
| --------------------- | ---------------------------------------------------------- |
| `staging: web`        | [next.curolia.com](https://next.curolia.com)               |
| `staging: android`    | the Android app on Google Play's internal testing track    |
| `production: web`     | the public website                                         |
| `production: android` | the Android app on the track in `PLAY_STORE_RELEASE_TRACK` |

The staging and deploy workflows set them with [`label-live-prs.sh`](scripts/label-live-prs.sh) once a deploy succeeds, and take them off again when an older commit is deployed. The Android labels mean that the build was sent to Google Play; its review can take longer. Filter the PR list with, for example, `is:merged -label:"production: web"` to see what is not released yet.

### Readable error reports

Error reports in Bugsink show real file names and lines, because every release sends its source maps there. [`upload-source-maps.sh`](scripts/upload-source-maps.sh) does this for the website and the Android app, just before they ship, and then deletes the maps from the build, so they are never public.

The Android app reports its crashes to the same Bugsink project, when it is built with `VITE_BUGSINK_DSN`: a crash is written to a file as the app stops and sent the next time it opens, with the app's version, the Android version and the phone's model, and nothing that names the person. Its reports need no maps, because the app keeps the names of its classes.

It needs the secret `BUGSINK_AUTH_TOKEN` in the GitHub `production` environment: a token from Bugsink → Tokens → Add Token, limited to the project, with only the capability `debug-files:upload`. Without the token, or when Bugsink does not answer, the release goes on with a warning in its Deploy run, and the errors of that release stay hard to read. Errors from before a release with source maps do not become readable afterwards.

### Staging

[next.curolia.com](https://next.curolia.com) runs the newest commit whose whole Test run passed on `main`: the same code the open release PR holds. [`staging.yml`](.github/workflows/staging.yml) updates it after each of those runs, database migrations and Edge Functions included. Actions → Staging → Run workflow deploys it again.

- Staging has its own Supabase and Vercel projects, both named `curolia-staging`. Accounts are separate from production, so sign up there separately.
- The workflow sets the staging site URL, redirect URLs and email confirmation in Supabase, and the root directory, framework and Node.js version in Vercel. It overwrites changes made to those in the dashboards.
- To test with your own maps, run Actions → [Copy maps to staging](.github/workflows/copy-maps-to-staging.yml) with your profile URL name on staging. It copies the maps you own in production, photos included, to the staging account with the same email address. It only reads production. Run it again for fresh data: that replaces the earlier copies, with any changes you made to them on staging, and leaves your other staging maps alone. A map deleted in production stays on staging until you delete it there. Plugin sign-ins, calendar feed addresses, members, comments and reactions are not copied.
- Accounts don't need email confirmation. Staging has no mail server of its own, so password reset emails only reach members of the Supabase organization.
- Plugins that need a key or background sync do nothing until their secrets are set in the staging Supabase project (see `packages/supabase/supabase/functions/.env.example`).
- Search engines are told not to index it. Analytics, error reports, push and the iOS app are production only.
- The Android app on Google Play's internal testing track is built from the same commit and uses the staging database (see [Google Play](#google-play-automated-publishing)). That job reads the upload key and the Google Play account from the `production` environment, and nothing else from it.
- Supabase pauses free projects after a week without activity. If the workflow says the project is paused, restore it in the Supabase dashboard and run the workflow again.

The workflow runs in the `staging` GitHub environment; limit that to the `main` branch. It needs three secrets there: `SUPABASE_ACCESS_TOKEN`, `VERCEL_TOKEN` and `VERCEL_ORG_ID`. The workflow names the staging projects itself, so it needs no project ids or database password.

### Production: Supabase (GitHub Actions) + web (Vercel Git)

Production web deploy is orchestrated by GitHub Actions (`.github/workflows/deploy.yml`) from `**apps/web**` using the `vercel` npm scripts (`vercel pull` / `vercel build` / `vercel deploy --prebuilt`).
Vercel Git auto-deploy is disabled (`apps/web/vercel.json` → `git.deploymentEnabled: false`) so deployments happen only through the deploy workflow.

The `[.github/workflows/deploy.yml](.github/workflows/deploy.yml)` workflow runs on every [release](#releases). It runs `**npx turbo run functions:sync**` (copies plugin packages’ function sources into `packages/supabase/supabase/functions/`), then `**supabase db push**` and `**supabase functions deploy --use-api**` from `packages/supabase`. This keeps deployed Edge code aligned with `packages/plugins/*`, not only last-run sync output. Plugin sync dispatch credentials (`**PLUGIN_SYNC_DISPATCH_SECRET**` / `**private.worker_config**`) are configured manually — see **Plugin sync jobs** above.

`supabase` deploy runs before the `vercel` and `**play-store**` jobs so database/functions are updated before the production web deployment and Google Play upload (see **Google Play** under Hybrid Mobile; Play Store is gated by `**PLAY_STORE_RELEASE_TRACK`\*\*).

GitHub [secrets](https://docs.github.com/en/actions/security-for-github-actions/security-guides/using-secrets-in-github-actions) for the `production` environment (or repository): `SUPABASE_ACCESS_TOKEN`, `SUPABASE_PROJECT_REF`, `SUPABASE_DB_PASSWORD`. The database password is the Supabase project **Database** password (Settings → Database). `**PLUGIN_SYNC_DISPATCH_SECRET**` is set only in Supabase (Edge Function secrets + `**private.worker_config**`), not in GitHub Actions.

### GitHub environment bootstrap (from scratch)

Create a GitHub Actions environment named `production` and add these secrets before running the full CI/CD pipeline:

- Supabase deploy:
  - `SUPABASE_ACCESS_TOKEN`
  - `SUPABASE_PROJECT_REF`
  - `SUPABASE_DB_PASSWORD`
- Vercel deploy:
  - `VERCEL_TOKEN`
  - `VERCEL_ORG_ID`
  - `VERCEL_PROJECT_ID`
- Frontend runtime/build env (mirrored from Vercel Production env):
  - `VITE_SUPABASE_URL`
  - `VITE_SUPABASE_PUBLISHABLE_KEY`
- Google Play deploy (see **Google Play** under Hybrid Mobile):
  - `ANDROID_KEYSTORE_BASE64`
  - `ANDROID_KEYSTORE_PASSWORD`
  - `ANDROID_KEY_ALIAS`
  - `ANDROID_KEY_PASSWORD`
  - `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON`
  - `GOOGLE_SERVICES_JSON_BASE64` and `FIREBASE_SERVICE_ACCOUNT_JSON` _(push notifications; the second also in the environment `staging`)_
- Error reports:
  - `BUGSINK_AUTH_TOKEN` _(optional; see [Readable error reports](#readable-error-reports))_

Optional hardening:

- keep production secrets scoped to the `production` environment (not repo-wide)
- require manual approval for the `production` environment if you want a deploy gate

### Vercel-to-GitHub env sync (manual)

When env vars are already configured in Vercel UI, copy these frontend vars manually into the GitHub `production` environment secrets:

- `VITE_SUPABASE_URL`
- `VITE_SUPABASE_PUBLISHABLE_KEY`
- `VITE_UMAMI_WEBSITE_ID` _(optional; omit to disable analytics)_
- `VITE_BUGSINK_DSN` _(optional; omit to disable error reports)_
- `VITE_TURNSTILE_SITE_KEY` _(optional; see [Sign-in emails and captcha](#sign-in-emails-and-captcha))_

### Passkeys

People add a passkey under Settings and can then sign in with it instead of their password. The deploy workflows turn this on in Supabase, for `curolia.com` in production and `next.curolia.com` on staging, so a passkey from one does not work on the other. Changing `webauthn_rp_id` breaks every passkey people have added. Locally, open the app at `http://localhost:5173`, because browsers refuse passkeys on an IP address. The iOS app runs on `localhost` and does not offer passkeys.

The Android app uses the same passkeys as the website. Two things allow that, and both name the certificate Google Play signs the app with (Play Console → **App integrity** → **App signing key certificate**): `apps/web/public/.well-known/assetlinks.json` on the website, and the `android:apk-key-hash:…` in `webauthn_rp_origins` in both deploy workflows, which is the same fingerprint in another notation. A test in `apps/mobile` checks that they match. An app you build yourself is signed with another key, so passkeys do not work in it.

### Changing the password

People change their password under Settings with their current password. Supabase checks that one only while `security_update_password_require_current_password` is on, and otherwise accepts anything; the deploy workflows turn it on. The Supabase CLI has no setting for it, so a local stack accepts a wrong current password. A new password after an emailed reset link does not need the current one.

### Sign-in emails and captcha

Both are settings of the production Supabase project, so no password or secret key is stored in this repository.

**Captcha:** the sign-up, sign-in and password reset forms use [Cloudflare Turnstile](https://developers.cloudflare.com/turnstile/), which only shows itself when it wants a click. Keep this order, because Supabase refuses every sign-in without a captcha token once it is on:

1. Create a **Managed** Turnstile widget with the hostnames `curolia.com` and `localhost`. The mobile apps run on `localhost`.
2. Save its site key as `VITE_TURNSTILE_SITE_KEY` in the GitHub `production` environment, then [release](#releases).
3. When the web app and the Android build are out, turn on captcha protection under Authentication → Attack Protection in Supabase, with Turnstile and the widget's secret key. Older app builds can't sign in from then on, but people who are signed in stay signed in.

**Emails:** Supabase's own mail service allows only a few emails an hour, so production sends through [Maileroo](https://maileroo.com/). Verify the domain there, turn off open and click tracking so that confirmation links stay unchanged, and create an SMTP account. Enter it under Authentication → Emails → SMTP Settings in Supabase: host `smtp.maileroo.com`, port `587`.

The app sends two emails: confirm your email address, and reset your password. Their text and design are in **`packages/supabase/supabase/templates`**, with the `<title>` as the subject, and each deploy copies them to production, so do not edit them in Supabase. The pictures at the top are in **`apps/web/public/email`**, drawn by **`npm run generate:email -w @curolia/site`**. Staging sends no emails.

The links in the emails open a page of the app (`/confirm-email`, `/reset-password`) with a one-time token, and the token is used only when the person presses the button there. Some mail servers open every link to check it, and would use up a link that works by itself. Do not use `{{ .ConfirmationURL }}` in a template for that reason.

Mail apps support only part of HTML and CSS; look up each feature on [caniemail.com](https://www.caniemail.com/). Put every style that must work in `style` attributes, use tables, give colored cells a `bgcolor`, and keep the `<style>` blocks for phone widths and dark mode. Classic Outlook ignores padding on links, so the button repeats it as `mso-padding-alt` on its cell. HTML comments, and so Outlook's conditional comments, do not survive Supabase's templates.

### Plugin OAuth + Edge config (production)

Put **OAuth and plugin secrets in the Supabase project** (Dashboard → Edge Functions secrets or `supabase secrets set`), not in Vercel. Browser/build vars stay `**VITE_SUPABASE_*`\*\* only.

Generate `**PLUGIN_OAUTH_ENCRYPTION_KEY**` with `openssl rand -base64 32`. Include `**PUBLIC_APP_ORIGIN**` (your deployed web origin) plus whichever providers you enable, for example:

```bash
cd packages/supabase && npx supabase secrets set \
  PLUGIN_OAUTH_ENCRYPTION_KEY=<base64 32-byte key> \
  PLUGIN_SYNC_DISPATCH_SECRET=<base64 32-byte key> \
  PUBLIC_APP_ORIGIN=https://<your-vercel-domain> \
  GOOGLE_CLIENT_ID=... \
  GOOGLE_CLIENT_SECRET=... \
  SPOTIFY_CLIENT_ID=...
  SPOTIFY_CLIENT_SECRET=...  # required for spotify Edge (track/playlist metadata)
```

Provider-specific redirect URIs and dashboards: [Google Photos](packages/plugins/google-photos/README.md), [Spotify](packages/plugins/spotify/README.md), [Last.fm](packages/plugins/lastfm/README.md). The `**plugin-oauth**` callback path is always `**/functions/v1/plugin-oauth?action=callback**` on your Supabase API URL.

Production checklist:

1. In each provider’s developer console, register the Supabase callback URL `https://<project-ref>.supabase.co/functions/v1/plugin-oauth?action=callback` where required.
2. Vercel **Preview + Production**: `VITE_SUPABASE_URL`, `VITE_SUPABASE_PUBLISHABLE_KEY`, and optionally `VITE_UMAMI_WEBSITE_ID` for analytics.
3. `**config.toml`**: `plugin-oauth` keeps `**verify_jwt = false\*\*` (browser redirect has no JWT); other functions verify JWT in the handler if needed.
4. After setting Edge Function secrets, update `**private.worker_config**` for plugin sync dispatch (see **Plugin sync jobs**).
5. Deploy: GitHub workflow runs `**functions:sync**`, `**supabase db push**`, `**supabase functions deploy --use-api**`, then Vercel prebuilt deploy.

## Reports and blocks

Signed-in people can report a profile, map, pin or comment, and block another person. The database enforces both (`20270102100100_reports_and_blocks.sql`).

- **Reports** go to the app admins (`public.app_admins`): a notification, and the page **`/reports`**, which Settings links to for them. An admin can dismiss a report, delete the comment, hide the map, or suspend the account. A hidden map is private, and its owner cannot share it, until an admin restores it. A suspended account has a private profile and private maps and cannot comment, react, follow or invite. Maps stay private after a restore, until their owner shares them again. The owner gets a notification when a map is hidden or restored and when the account is suspended or the suspension is lifted. Google Play expects reports to be acted on, so look at them regularly.
- **Blocks** work both ways: neither person sees the other's profile, maps, comments or reactions while signed in, and they cannot follow or invite each other. A map they are both a member of stays open to both. Blocked people are listed in Settings, with a button to unblock them.

To make someone an admin, run `insert into public.app_admins (user_id) values ('<user id>');`.

## Editing the public pages

The texts and photos of the landing pages are files in `packages/site/content/`. Edit them by hand, or with the content editor ([Sveltia CMS](https://sveltiacms.app/)), which shows the page beside the form and updates it while you type.

- **Online:** open [next.curolia.com/admin](https://next.curolia.com/admin), choose **Sign In Using Access Token** and paste a GitHub token for this repository with read and write access to **Contents** and **Pull requests**. **Save** opens a pull request with your draft, where the checks run; **Publish** merges it. Staging shows it a few minutes later, production with the next release.
- **On your computer:** run `npm run dev -w @curolia/web`, open `http://localhost:5173/admin/index.html` in Chrome or Edge and choose **Work with Local Repository**. Saving writes the files in your checkout; commit them as usual.

**Stories** have their own list in the editor. A new story first asks for the address of a pin on a public map: paste it to copy the pin's title, date, place and text, then press **Copy photos from the pin** to copy its photos. Leave the question empty to write a story by hand. Either way every field can be changed afterwards. A landing page shows a story once a **Story** section on that page names it.

Photos are stored in `packages/site/content/media/`. Keep them under about 300 KB; 1400 px wide is plenty.

## Explore places (map dataset)

Map **Explore** static categories (parks, cafés, etc.) use a global PostGIS `places` catalog and the `places` Edge Function—not the Geoapify POI nearby flow. Page 1 is always a fast DB bbox query; optional continuation pages refresh stale viewport tiles from Overpass and upsert into the catalog. Background wikidata/commons enrichment runs via `place-enrichment-dispatch` and pg_cron.

Technical reference: [`docs/places-explore.md`](docs/places-explore.md) (schema, paginated API, tile cache, web client wiring, local ops).

## TODO

### Geoapify Places: multi-category requests

The POI plugin queries Geoapify’s Places API from `packages/plugins/poi/supabase/functions/poi/index.ts`. **Do not pass many top-level category groups in a single `categories=` parameter.**

Geoapify confirmed (Jun 2026) two related limitations when diverse categories are combined:

1. **Empty responses** — some pairs return zero features when matches exist nearby (e.g. `healthcare` + `tourism` at Zeist; pairwise tests in [chat ae41d8aa](ae41d8aa-911e-4609-a0fa-d68ef4867e2e)).
2. **Skewed ranking** — a single combined list favours some groups (e.g. Utrecht Domplein: mostly `tourism` artwork/statues while `catering`-only at the same spot returns cafés/restaurants).

**Current workaround (max two Places requests for nearby):**

| Request          | Categories                                                       | Notes                                         |
| ---------------- | ---------------------------------------------------------------- | --------------------------------------------- |
| 1 — destinations | `commercial`, `catering`, `service`, `amenity`, … (no `tourism`) | Fills the nearby list first                   |
| 2 — tourism      | `tourism`                                                        | Merged only after destination slots are taken |

`healthcare` is still omitted — it needs its own request and would exceed the two-call budget; re-enable when we accept a third call or Geoapify fixes combined search.

**Text search** uses Nominatim (one request), biased to the pin and clipped to `POI_TEXT_SEARCH_RADIUS_M` (5 km) — wider than the 40 m nearby list radius.

**Regression checks:** Utrecht Domplein (cafés not drowned by artwork), Zeist hospital coords (healthcare batch when re-enabled).

### E2E: temporary workarounds to remove

Two stopgaps keep the Playwright suite (`tests/e2e`) green; both should be fixed properly.

1. **React “Encountered a script tag” console error** — `next-themes`’ `ThemeProvider` (`apps/web/src/main.tsx`) renders an inline `<script>`; React ≥ 19.3 logs a dev-mode `console.error` on client render. The E2E suite currently ignores it in `isBenignConsoleError` (`tests/e2e/fixtures/test.ts`). **Fix:** stop rendering the script on client renders while keeping it in prerendered marketing HTML (it prevents a theme flash there), e.g. a no-flash script in `index.html` / prerender output plus a script-less theme provider (or upstream `next-themes` fix). Then remove the allowlist entry.
2. **E2E job pinned to `ubuntu-24.04`** — Playwright < 1.65 refused to install Chromium on `ubuntu26.04-x64`, so the E2E job in `.github/workflows/test.yml` was pinned to `ubuntu-24.04`. `@playwright/test` is now 1.65.1, which works on 26.04 (local runs are fine). **Fix:** switch the job back to `ubuntu-latest` and confirm CI is green.

### Dead code / unused exports cleanup

**[Knip](https://knip.dev)** checks the npm packages in CI (`npx turbo run packages:check`, set up in `knip.config.ts`), but not unused files and exports. A one-off scan for those (`npx knip --files --exports`) flagged likely leftovers from refactors:

**Likely safe to remove (verify first):**

- `apps/web/src/components/layout/curolia-loading-splash.tsx` — unused re-export; callers use `@curolia/ui/loading-splash` directly
- `apps/web/src/components/map/map-toolbar.tsx` — unused re-export; callers use `@curolia/ui/map-toolbar` directly
- `apps/web/src/components/pins/pin-photo-lightbox.tsx` — unused re-export; callers use `@curolia/ui/pin-photo-lightbox` directly

**Review before deleting (may be intentional public API or stale helpers):**

- Unused exports in `apps/web/src/lib/` (e.g. `map-view-params.ts`, `pin-dates.ts`, `photon-geocode.ts`, `pin-text-search.ts`, …)
- Unused exports in `apps/web/src/components/pins/pin-links-list.tsx`, `apps/web/src/plugins/registry.ts`, Storybook helpers under `packages/ui/src/storybook/`

**Expected Knip false positives (ignore or configure out):**

- Supabase Edge Function entrypoints under `packages/supabase/supabase/functions/` and synced copies under `packages/plugins/*/supabase/functions/`
- Codegen / script entrypoints (e.g. `packages/supabase/scripts/extract-plugin-oauth-registry.ts`, plugin `oauth-registry.ts` sources)
- `apps/web/src/curolia-ui-styles.d.ts` — TypeScript module shim for `import "@curolia/ui/styles"`, not a runtime import
- Storybook-only files and tests

**Already cleaned up:** Vite starter files in `apps/web/src/assets/`, thin route wrappers, unused `login-layout` exports. Marketing/legal pages live in `@curolia/site`; About dialog is composed in `apps/web`.

## Roadmap

- **Public HTTP API** — service role + API keys behind a small Node layer or Edge Functions when you need non-Supabase clients.

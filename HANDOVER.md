# Capture Animals: handover for a new agent

Read this first, then `README.md` (setup, API behaviour, Android build). Where
they disagree, this file is newer. Written 2026-10-19; sections 3, 4, 7 and 8
brought up to date on 2026-11-11 (release 0.91).

## 1. What the product is

A real-world creature collection game. Players photograph wild animals; a
classifier names the species, and if it's on the player's state list they
earn its badge in their **Field Guide**. Each of the 50 US states has its own
list of ~100 animals (~930 distinct species overall), each with a 40×40
pixel-art sprite that lives in an animated **habitat** scene.

Around that core: photo scores (1–5 stars), 16 minigames with coins, a shop of
skins and habitat decorations, sets, friends and their Field Guides, galleries with
likes and comments, a news feed, parks ("hotspots") maps, live weather and
seasons in the habitat, states unlocked by where your photos were taken.

- Owner: **kuro** (GitHub `kurosatto`). Solo hobby project that may be
  monetized later. Kid-friendly audience.
- Name in the app: **Capture Animals**. Repo name stays `CollectAnimals`.
- Release version: `release.json`. Android package
  `com.captureanimals.app`, US-only release planned.

## 2. Repository map

| Path | What's there |
|---|---|
| `backend/app/main.py` | FastAPI app: auth, states, species/dex, captures (upload → identify → badge), collection, sets, challenges, weather, app version, static files |
| `backend/app/social.py` | Albums, galleries, likes, comments, feed, friends, profiles, `/media` |
| `backend/app/notices.py` | Web Push (own RFC 8291 + VAPID implementation) and `/me/activity` polling |
| `backend/app/classifier.py` | Loads the torch checkpoint lazily; API and tests run without torch |
| `backend/app/{scoring,goals,places,states,weather,household,limits,storage}.py` | Photo scores, sets/challenges, location blurring and place names, state lookup, api.weather.gov, pets-and-pests, rate limits, photo storage |
| `backend/app/config.py` | Every setting, read from env vars (see §5) |
| `backend/app/static/index.html` | The whole web client (~2.3k lines, vanilla JS, no build step) |
| `backend/app/static/habitat.js` | Habitat engine (scenes per state: per-state terrain backdrops in `habFarScene`, water kinds in `HAB_WATER_KIND`, landmarks; perches, motion, weather, seasons, real sun and moon). **Shared with Android** |
| `backend/app/static/decor.js`, `species/decor.json`, `tools/make_decor.py` | The ~100 shop decorations for your own habitat: catalog, sprites (`species/sprites/decor/`), placement (12 meadow spots, pond, beach, sea, sky) and the animal visits (perch, hide, ride, slide...). Admin accounts own every shop item |
| `backend/app/static/sw.js`, `manifest.webmanifest`, `icons/` | PWA (install, offline Field Guide) |
| `backend/tests/` | pytest, ~105 tests, ~2 min |
| `android/` | Kotlin + Jetpack Compose app. Runs the ONNX model on the phone offline; talks to the server when signed in |
| `android/app/src/main/assets/{habitat,parks}.html` | WebView wrappers around `habitat.js` and the Leaflet parks map |
| `ml/` | `fetch_inat.py` (iNaturalist photos), `train.py`, `predict.py`, `export_onnx.py` (Android), `build_ranges/hotspots/seasons/states.py` (map data) |
| `species/states.json` | The 50 states: code, name, species CSV, optional outline/ranges/hotspots/places/seasons/dex, bounds, grid, `utc_offset`, `inat_place_id` |
| `species/<state>_100.csv`, `details.csv`, `<state>_dex.csv` | Lists (slug, names, category, rarity), shared facts and safety columns, per-state text |
| `species/habitats.csv`, `tools/make_where_to_find.py` | One hand-written habitat line per animal; the script joins it with each state's top parks (hotspots) into `<state>_dex.csv` "Where to find it" for every state except CA and NC (hand-written). Re-run after hotspots or species lists change, and add a habitat line for any new animal it reports |
| `species/household.csv` | Pets and pests (dog, cat, rats...): recognized by name only, no badge |
| `species/sets.json`, `events.json` | Sets/challenges data |
| `species/sprites/` | Generated sprites, silhouettes, `anim/` frame sheets, `placeholder*.png` ("?" egg) |
| `tools/` | Sprite drawing in code: `pixel.py` (canvas), `archetypes.py` (body plans), `make_sprites.py`, `species_<st>.py` per state; tab icons (`make_tab_icons.py`) and the app logo, Anna's Hummingbird, at every size (`make_app_icons.py`) |
| `scripts/` | `seed_demo.py` (bot friends), `seed_admin.py`, `publish_server_url.py` (tells the app the new tunnel URL) |
| `.github/workflows/tests.yml` | CI: backend pytest + Android unit tests, debug APK, unsigned release bundle, 16 KB page-alignment check |

## 3. How it all runs today

- **Game server**: an Oracle Cloud Always Free VM (Ampere ARM, no GPU, Ubuntu 24.04)
  at `https://captureanimals.duckdns.org`, Caddy HTTPS. Setup and operations:
  `deploy/server/README.md`. Nightly server backups; kuro's PC copies them to
  `D:\AnimalCollect\releases\server-backups`. The APK is served from the server.
- **kuro's Windows PC** (RTX 4080 Laptop, 12 GB) does what the cloud sandbox can't:
  iNaturalist/Hugging Face downloads, training, Android builds (APK + signed AAB),
  and deploying to the server. It's reached through the Remote Control thread
  "Better animal identification". It often sleeps or goes offline; PC work waits.
- **Keep PC load light** (kuro killed jobs over lag): lowest priority; on "pause"
  stop GPU jobs completely, restart on "resume". C: is nearly full: everything lives
  under `D:\AnimalCollect`.
- **Release flow**: a cloud thread merges to `main`, the coordinator relays it to the
  PC thread, which redeploys the server and publishes the APK/AAB. Play Store uploads
  use the newest `D:\AnimalCollect\releases\CaptureAnimals-<version>.aab`; the
  upload key never goes in the repo.

## 4. The identification model

- **Server (live since 2026-11-03)**: v7, `convnext_base.fb_in22k_ft_in1k` (MIT),
  val top-1 83.0%, ~80% correct badges. v6 is kept on the server as a one-minute
  fallback. Swapping the server model needs kuro's own OK in the PC thread.
- **Phone (offline)**: v6, `convnext_nano.in12k_ft_in1k` (Apache-2.0), last stage
  fine-tuned (`ml/finetune.py`), 1,696 classes (200 per state + pets/pests + human),
  ONNX float32. `species/model_extras.json` lists model-only animals that answer
  "coming soon" with no badge.
- At ID time the backend drops classes outside the photo's state and rescales; a
  capture counts above `MATCH_THRESHOLD`. "Not this animal?" offers the top 5.
- **Licensing**: ~91% of iNaturalist photos are CC-BY-NC, so the shipped model isn't
  cleared for commercial use. A commercial-photos-only model exists (badges 74% -> 52%);
  kuro keeps it as an option, not shipped.
- The cloud sandbox can't reach `api.inaturalist.org` or `huggingface.co`: model work
  goes through the PC.

## 5. Running and testing locally

```bash
pip install -r backend/requirements.txt pytest httpx
cd backend && python -m pytest -q          # 104 passed, 1 skipped on 2026-10-19
uvicorn app.main:app --reload              # http://127.0.0.1:8000, works without a model
```

Useful env vars (`backend/app/config.py`): `MODEL_PATH` (default
`models/ca100.pt`), `MATCH_THRESHOLD`, `DATABASE_URL` (SQLite by default),
`UPLOAD_DIR`, `STORAGE_BACKEND`, `PUBLIC=1` (hides docs and error details),
`ANDROID_APK_DIR`, `SCORE_OLD_PHOTOS=0`, `SECRET_KEY` (else generated once in
`backend/.secret_key`). The Web Push key lives in `backend/.vapid_private.pem`;
losing it breaks every push subscription.

Web previews: `?weather=rain,windy`, `?season=winter` and
`?at=2026-10-26T05:00:00Z` force the habitat's weather, season and sky time.

## 6. Conventions and design rules

**Wording**
- Players **capture** animals ("captured", "Not captured yet"), never
  catch/caught in UI text. API paths and field names keep their old names
  (`caught`, `/captures` etc.).
- The collection is the **Field Guide**. No "Dex", "Pokédex", "Pokémon",
  "Pokémon Snap" or other trademarks anywhere a player can see.
- Never show "Watch from far away with zoom, and stay with an adult." (kuro
  had it removed everywhere.) No "maybe out" / "out of season" wording.

**Code**
- **Look (0.37.0, phone fit)**: Field Journal colours and leather bars, but no italic
  or handwritten fonts: Pixelify Sans (headings, buttons, labels) + Space Grotesk (text),
  both OFL, in `static/vendor/fonts` and `res/font`. The habitat is the first thing on the
  Habitat tab, edge to edge on phones, with no photo frame or tape. One-line top bar.
  **No generic emojis in the UI**: use the 16 px pixel icons from `tools/make_ui_icons.py`
  (`ui_ic_<name>.png`: pin, coin, shop, lock, bell, sun, moon, warn, chat, trophy, palette,
  sound, logout) via `ico()`/`icoText()` (web), `mgIco()` (minigames.js), `IconText` (Android).
  Check layouts at 360 px wide.
- **Sideways phones (0.95.0)**: a phone held sideways (landscape, under 520 px/dp tall) gets the tabs
  as a leather strip down the left side and a slimmer top bar; the habitat, log-in scene, photos and
  maps are sized to the screen's height so they show whole, and the full-screen photo puts comments
  beside the picture. Web: the `@media (orientation: landscape) and (max-height:520px)` block at the
  end of index.html's style. Android: `isSideways()`, `SideTabs`, `habitatWidthFor()`, `fitSideways()`
  (JournalTheme.kt / MainActivity.kt). MainActivity handles rotation itself (`configChanges`), so
  turning the phone never reloads the habitat or a game. Check layouts at 740x360 too.
  habitat.js draws the wide scene from `HAB_WIDE` (440 px), not 520.
- **Place picker (0.99.15)**: every list of places (sign-up, "Which state or country?",
  "Where was this photo taken?", Your places) is grouped by region. With more than 8 places in
  several regions it opens on the regions (United States, Europe; a one-place region such as
  Singapore is its own row) and a tap drills in, with "All places" / back to return. Web:
  `placeGroups()` + `pickState()`; Android: `StateList.groups()` + `RegionDrill`.
- **Native app shell (0.99.14)**: navigation works like a phone app, not a web page. Five tabs:
  Habitat, Field Guide, a raised camera **shutter** (Capture screen; on a phone it opens the camera
  straight away), Games, Friends (Feed / Friends / My photos as a segmented control at its top).
  Fixed leather app bar with the screen's name, a back arrow on Parks, the place pill and your
  picture, which opens a menu sheet (profile, places, reports, install, log out, version). Pop-ups
  are bottom sheets on phones (drag down / tap outside / back to close); filter chips scroll
  sideways; the phone's back button returns to the Habitat tab. Web: the "Native app shell" CSS
  block and `showTab()`/`openSheet()` in index.html (hashes #catch #dex #capture #games #feed
  #friends #photos #parks). Android: `BottomTabs`, `Shutter`, `SocialTabs` (MainActivity.kt),
  `SheetDialog` (SocialScreen.kt, used for the account and comments sheets).
- Change habitat and map behaviour in `habitat.js` and the web first;
  Android packages `backend/app/static` and `species/` as assets, so it picks
  them up on its next build. Keep web and Android at feature parity.
- Sprites have 16 frames per pose (12 before 0.93) (`pixel.FRAMES`); body plans animate from `s.t`
  (0..1) via `s.wave()` / `s.cyc(...)`, and still poses breathe, blink and swish
  tails. They stay at the original 1:1 pixels (`pixel.SS = 1`): kuro tried 2x
  (0.35.0 preview) and preferred the old look. The apps always draw an animal 40
  units square (`HAB_UNIT`) and pick frames with `habCyc()` / `habIdleFrame()`.
- 1.1 motion rework (kuro, 2026-12: "amateur and clanky"; picked "B" from a sample, and
  rejected 2x sprites a second time, so keep 40 px): `Sprite.cyc` passes through its keys
  on a looping Catmull-Rom curve (smoothstep per key made every 4-key table play as hold,
  jump, hold); quads walk with a long stride, body dip, head nod and tail/ear follow-through
  (`mammal.WALK_*`); critters bound with planted feet and body pitch; songbirds in
  `archetypes.HOPPERS` hop. `index.json` "motion" holds per-animal notes: `gait` [walk, run]
  = drawing units one loop covers (the habitat plays steps by distance, `habGaitFrame`),
  `hop`, `bound` (songbird bounding flight, `habBound` path). The habitat canvas is
  `HAB_RES = 4` device pixels per scenery unit: art is scaled up whole, but animals move
  between pixels; ground animals ease in and out (`habEase`, `a.v`). Flying birds with
  walk + land rows come down to the meadow now and then (`habGroundStep`: modes toGround /
  ground, `habTakeOff`), hop or walk about pecking, and climb back up (`a.cruise`).
- Sheet rows are `pixel.ACTS` (idle, walk, fly, swim, sleep, sit, look, back, eat,
  dive, hide, run, groom, sad, land); append new rows at the end so the apps' row indices stay
  valid. `run` is the gallop / bound (habitat: fleeing or chasing; Trail Run) and
  `groom` the animal's own idle behaviour (dog scratches, cat/squirrel washes, bird
  and duck preen, lizard push-ups, frog calls, snake raises its head).
- 0.47.0 remake: four-legged mammals are `tools/mammal.py` (`quad`): a skeleton per
  build with two-bone legs placed by inverse kinematics from the gait, chest/barrel/
  haunch torso, detailed head, every pose drawn (no warp, breathing swells the chest).
  `lizard`, `turtle` and `fish` were redrawn too. Species that paint markings in the
  old fixed coordinates are carried along: these body plans set a translation
  (`s.fwd`/`s.xs`/`s.ys`) after drawing so later species calls follow the head.
  `eat` is grazing (quad, critter) or pecking (bird, wader, gull, raptor), also
  used for drinking. `dive` (plunge divers, leaping dolphins and whales) is drawn
  pitched from 55 degrees nose up to 75 nose down (`make_sprites.DIVE_DEG`,
  `habPitchFrame()`), `hide` is reef animals and jellies pulling in.
- 0.96.0 bird remake: every bird flies on jointed 3-D wings (`tools/birdwing.py`): arm and
  hand with their own stroke angles, wrist fold on the upstroke, drawn secondaries and
  primaries (pointed, rounded, slotted "fingers"), seen a little from above and in front
  (`VIEW_DEG`, `YAW`), lit per wing part, far wing dimmer. `FLIGHT_KINDS` (by slug) picks
  each kind's wing shape and beat (songbird bursts and closed-wing bounds, steady duck and
  pigeon beats, slow heron beats, gull/raptor/vulture flap-and-glide); fly frame 0 is always
  a gliding frame. Body plans call `draw_wing` for the far wing, draw the body and head,
  then the near wing, and `s.seal()` so species' standing-pose extras don't float in the
  sky. New sheet row `land` (made in `make_sprites._made_pose` for winged birds): the
  habitat plays it over a bird's last `HAB_LAND_D` units to a perch and backwards for
  `HAB_TAKEOFF` s after leaving one. Perched birds got a drawn folded wing (`_folded_wing`).
- 0.97.0 Europe: 42 European countries (Turkey included) are playable "states" in
  `species/states.json` with `"region": "europe"` and ISO alpha-3 codes (GBR, DEU,
  TUR; two letters would clash with US states). `species/europe.json` is now an empty
  staging file for future countries (`ml/build_countries.py`). Maps, seasons and park
  hotspots came from the GBIF copy of iNat research-grade sightings
  (`ml/build_maps_gbif.py`, `ml/build_hotspots.py`). Weather is MET Norway (credited,
  degrees C), scenery borrows a similar US state's scene (`HAB_TWIN` in habitat.js).
  Pickers group "United States" then "Europe" and say "state or country".
  The photo ID model only knows Europe's animals once model v8 is trained on the PC.
- 0.98.0 Singapore (SGP, `"region": "asia"`): the first Asian country, picked under
  "Asia". Built in the cloud without iNaturalist: `ml/build_countries.py --gbif` drafts
  the 100-species list from GBIF's copy of iNat research-grade sightings (CC0/CC BY only),
  outline + planning areas from geoBoundaries (URA Master Plan 2014, Singapore Open Data
  Licence, attribution required). Own scenery in habitat.js (`HAB_SCENES.SGP`: rain
  trees, generic skyline, kelong, mangrove, container ship; `HAB_TROPICS` = no winter,
  monsoon wording). 87 new sprites in `tools/species_sg.py`, with new drawings for
  monkeys (`_primate`), colugo, slow loris, pangolin, mudskipper and mouse-deer (a
  proportion swap on the deer skeleton). iNat place id 6734 is unverified; the ID model
  knows Singapore's new animals only after the next model is trained on the PC.
- 0.99.0 Famous landmarks on the skyline (`HAB_SIGHTS` at the end of habitat.js):
  Singapore's three towers with the ship-shaped garden deck (plus the observation
  wheel, lotus museum and garden "supertrees"), one sight for each of the 42 European
  countries (Eiffel Tower, clock tower, leaning tower, Atomium, stave church...), the
  Golden Gate Bridge (CA) and Mount Rushmore (SD). Generic silhouettes, no signs or logos.
  A sight is drawn behind the foothills (`habSight`, after the far scenery), keyed by the
  real place, not its `HAB_TWIN`. Switzerland has its own far scene (the Matterhorn), and
  the Alpine countries now twin Wyoming's grey granite instead of Colorado's maroon peaks.
  Preview: render `habBackground(habLayout(w), phase, twin, {}, place)` in a page.
- 0.99.1-0.99.13 overnight polish (2026-11-26; tonight's releases are 0.99.x patches so 1.0.0 stays free
  for the launch; versionCode is major*10000+minor*100+patch, so 0.100.0 would clash with 1.0.0):
  - Smoothness: dawn/dusk/night light is applied per shown 40 px frame (`habFrame(..., phase)`), never to
    whole sheets (that froze low-end phones ~1.4 s). 120/144 Hz screens draw the habitat every other
    frame. Minigames draw between fixed 1/120 s physics steps (`mgLerpIn/Out`, `MG_LERP`): add any new
    per-run position field that is drawn to `MG_LERP`, or it will stutter on 90/120 Hz phones.
  - Habitat life: mammals with a `look` row turn round on the spot (`habStepTurning`, `habFacing`);
    birds land on decoration perches with the `land` row; footprints on the shore strip and on snowy
    meadows (`habPrintStep`); animals drop off and wake one by one over ~5 s, settling (`sit`) before
    sleep and grooming on waking (`habAwake` keeps `a.awShown`/`a.flipAt`; `habAwakeNow` is the raw rule).
  - Tap calls: `habVoice` synthesizes each animal's call with Web Audio (`HAB_VOICES`: slug pattern,
    voice, groups); no sound files. "Calls on/off" (`#hab-calls`, localStorage `hab.calls`).
  - Seeds: tapping the empty meadow (own habitat) drops a temporary decoration (`habSeed`, act `peck`);
    nearby seed eaters (`HAB_WHO.seedeater`) come and peck it up.
  - Minigame ghost: Sky Glide, Trail Run and River Swim replay your best try see-through
    (`mgGhostKeep/Save/Draw`, localStorage `mg.ghost.<level>`). Since 0.99.9 also Mud Slide, Nectar Rush,
    Burrow Dig, Echo Flight, Plunge Dive, Big Splash, Branch Leap and Freeze! (`MG_GHOST_MORE`, format v2:
    x, y, row/frame/flip, scale per sample, recorded from `mgAnimal`'s `r.drawn`). Not Claw Catch, Tide
    Pool Spin, Call Back, Feeder Rush or School Swim. "Ghost on/off" in the game bar (`#mg-ghost-btn`, localStorage
    `mg.ghost` = "0" hides it; the ghost is still kept).
  - Newcomers: a newly captured animal walks, flies or swims in from the edge, twinkling, and introduces
    itself ("New here: ...") (`habNewcomers`, `habArrive`; localStorage `hab.seen.<state>` lists the welcomed
    slugs, and the first habitat a phone sees counts as already moved in; an empty list, before the
    collection loads, is never saved as seen).
  - When the light changes (dawn, dusk, Peek at night) the old background fades out over the new one
    (`hab.bgOld`, `HAB_BG_FADE`).
  - Minigames chime and say "New best!" the moment a try passes your best % (`mgPassBest`, sfx `best`;
    only when the best is 5-99%, never in practice or the demo).
  - Resuming a paused minigame counts "3, 2, 1" (1.5 s, mode `count`, `MG_COUNT`) before play goes on; the
    resuming tap never counts as a flap or press. Clicking to another window (window blur) pauses too.
  - Chorus: once sound has been unlocked by a tap and calls are on, an awake animal calls quietly every
    9-22 s (`habChorus`, volume via `habVoice(a, vol)` and a gain bus `habAudio.bus`).
  - "Picture" button (`#hab-snap`) saves the habitat as a 3x nearest-neighbour PNG (`habSavePicture`).
    Website: a download. Android 10+ (since 0.99.16): `AndroidHabitat.savePicture` puts it in
    Pictures/Capture Animals via MediaStore (no permission needed); the button is hidden on Android 8-9.
  - Minigames buzz briefly on a bump and a cleared level where the phone can (`MG_BUZZ`, `navigator.vibrate`;
    Android declares VIBRATE), never in the how-to-play demo.
  - Animals notice you: a finger or mouse moving slowly near an awake walker makes it stop, turn to it and
    watch with the `look` row for ~2 s, then lose interest for 4 s (`habNoticeAt` on pointermove, `habNotice`, `a.notice`).
  - Shooting stars cross clear night skies every 25-75 s (`habMeteor`). Field Guide page (website) has
    "Hear its call" (`#dex-call`, `habVoice({ s }, 1, true)`: plays even with habitat calls off).
- kuro doesn't want pictures stretched, squashed or turned to fake motion: every
  movement in the habitat is a drawn frame. Bends of a whole drawing are done in
  the sprite generator (`Sprite.pitch` / `Sprite.bend`), drawn pixel by pixel.
  Birds of prey use the `raptor()` body plan.
- A big collection takes turns in the habitat (0.51): up to 32 animals out on a phone
  (44 on wide screens), a new mix every 20 minutes (`habOutNow`, `HAB_ROOM`).
- Habitat interactions live in habitat.js (`habReact` on tap, `habSocial` for
  animals noticing each other, `habTimers`): bolting, looking at you (`?`),
  swooping, pulling in, drinking at the pond, pecking, singing, freezing under a
  hawk, play chase, gulls following a pelican's fish.
- A new species needs a drawing function in `tools/species_<st>.py` (else it
  shows the "?" egg). A state's habitat should feature a **signature landmark**
  for that state (TX mesas and windmill, FL mangroves and a launch pad, NY
  Statue of Liberty, VA Assateague lighthouse and ponies), one state at a
  time, biggest first.
- New offline-capable game-data endpoints go in `isGameData` in `sw.js`.
  Photos, feeds and POSTs are never cached.
- Map tiles: USGS National Map topo only (public domain). Never OpenStreetMap
  tiles (their usage policy forbids this).
- Field Guide sighting maps sit on a drawn atlas plate per state,
  `backend/app/static/maps/<CODE>.webp`, made by `tools/make_state_maps.py`
  (Natural Earth 1:10m + AWS Terrain Tiles relief, both free for commercial use).
  The same script rewrites `species/<state>_outline.json` (Great Lakes cut out)
  with the `frame` the image covers; web and Android place sightings with it.
- Each release that merges bumps `release.json` (minor version) and `VERSION` in `sw.js`
  (plus `ASSETS` when sprites change), so phones pick up the update.

**Safety and privacy (kid-friendly)**
- Danger/caution animals (`safety` column in `details.csv`) get full framing
  in photo scores and no quests that push close-ups, night
  visits or revisits. No exact locations for danger/protected species.
- Locations others see are blurred: ~10 km for common animals, park/town only
  for rare, region only for legendary. Friends get ~100 m.
- Photo scores never depend on time or place (players can edit those).

**Licensing (the game may be monetized)**
- Experiments can use anything. What **ships** must be commercially licensed:
  model weights, their pretraining data, and training photos. ~91% of the
  iNaturalist photos are CC-BY-NC, so the current model is **not** cleared to
  ship commercially; the plan is to retrain on CC0/CC-BY photos only with a
  license manifest.
- Sprites are original (drawn in code), CC0.
- Player uploads will need clear terms: consent for display and training
  (training opt-in, off by default), retention, deletion, location privacy.

## 7. Working with kuro

- **Work autonomously.** kuro checks in rarely. Pick sensible defaults, do the
  reversible work (branches, PRs, scratch analysis), and report results with
  what you decided. Don't park work on questions.
- **Merging** (kuro, 2026-10-31): "from now on just merge things, don't ask me."
  Merge your own PRs and version bumps once CI is green, then say which release
  merged so the PC thread deploys it. Still show previews before building a big
  batch of new content (kuro picks), and server model swaps need kuro's OK.
- Don't do irreversible or outward-facing things without asking: deleting
  data or branches, spending money, creating cloud accounts, publishing.
- Reply in short, plain language with screenshots when UI changes. Shared
  screenshots and notes live in the project's files folder.
- **Features kuro rejected; don't re-propose**: seasonal events that need
  upkeep, weekly outing-day goals or streaks, keeping every photo per animal,
  card duels, "first in state" badges, the buddy system (removed in #65),
  typed species search that *awards a badge* in "None of these" (removed in
  #47). Typed naming came back on 2026-10-29 as **training labels only**
  (see "What was it?" below). kuro prefers features that **run
  themselves** and **cost little storage**.
- Hosting: stay on the PC ($0) until there are users. If moving, the
  recommendation on record is FastAPI on a cheap host + Postgres + Cloudflare
  R2 (via `storage.py`), optionally Firebase Auth only. Not a full Firebase
  rewrite.

## 8. State of play (2026-12-19)

- **1.0.0 is the launch release** (2026-12-19, versionCode 10000): the build for the Google Play
  closed test and then production (US only). Launch steps left for kuro are in docs/play-store.md.
  After launch, fixes go out as 1.0.x and features as 1.x.0 (versionCode is major*10000+minor*100+patch,
  so a part never goes past 99). 1.0.1 (2026-12-22): empty "No photos yet" notes span the whole photo grid
  instead of one word per line, and "your area" instead of "your state" where no place is picked yet.
  1.0.2: maps outside the US (Europe, Singapore) draw OpenFreeMap (OpenStreetMap data, no key, commercial use
  OK) with MapLibre GL instead of USGS tiles, which only cover the US. `static/basemap.js` `addBasemap()` picks
  the source (USGS west of 60° W) for the web Parks map, the capture place editor and Android parks.html;
  MapLibre (vendor/maplibre, ~1 MB) loads only when a non-US map is shown.
- 1.1.0 (2026-12-24): motion rework (smoother walks and bounds, eased starts and stops,
  steps matched to the ground, smooth movement between pixels, songbirds landing to hop and peck).
- Before 1.0.0: 0.99.x patches. Since 0.92: minigame polish and how-to-play
  demos, 42 European countries + Singapore (0.94-0.98, model v8 on the server), skyline landmarks (0.99.0),
  overnight polish (0.99.1-0.99.12), native app shell (0.99.14), region place picker (0.99.15).
  From 2026-12-02 a thread "Keep improving the game in rounds" ships one small fix per 0.99.x patch
  (0.99.16 Android habitat Picture; 0.99.17 capture answer scrolled into view on phones, no bot-friends request on every visit, "My photos · 9" heading, Android account sheet lists your achievements like the website; 0.99.18 a game's page hides the minigames intro so Play fits on a sideways phone, Add friend beside its box; 0.99.19 chip buttons at least 34 px tall on touch screens, Field Guide hides an empty Hotspots row and says how to unlock fun facts; 0.99.20 the same on Android; 0.99.21 "Capture another" button under the capture answer; 0.99.22 offline Field Guide works right after the first visit; 0.99.23 place picker notes span the full width; 0.99.24 "1 coin" not "1 coins" in minigames; 0.99.25 "What was it?" knows every game animal, so European and Singapore players can name theirs (`python ml/build_animal_names.py --add-game` after adding places); 0.99.26 the name search puts animals of your part of the world first ("robin" finds the European Robin in Europe); 0.99.27 Field Guide sizes and weights show metric first outside the US (dex.metric_first, States.kt metricFirst); 0.99.28 park distances in km outside the US; 0.99.29 "About 600 g (1.3 lb)" keeps its "about" in front; 0.99.30 US-only measures like "2 ft tall at shoulder" get a worked-out metric reading outside the US; 0.99.31 "a few grams (under 0.1 oz)" not "under a few grams"; 0.99.32 Android Field Guide lists the minigames a captured animal can play, from species/minigame_kinds.json (re-run `node tools/levelcheck/kinds.js` when animals or minigame kinds change); 0.99.33 the "near me" feed radius is in miles for US places; 0.99.34 Android range map note says miles first in the US, km first elsewhere; 0.99.35 Android feed has "Near me" like the website; 0.99.36 and "Only animals I haven't captured"; 0.99.37 Android My photos sorts by Newest, Best photos or Most liked; 0.99.38 Android keeps decoded sprites in a small cache so long lists scroll smoothly; 0.99.39 Android decodes photo thumbnails at a fraction of full size (Online.sampleSize); 0.99.40 the same for photos saved on the phone, decoded off the main thread (LocalPhotos); 0.99.41 Android Field Guide reads fun facts, minigames and the map plate off the main thread; 0.99.42 Android Field Guide entry shows everyone's photos of the animal (SpeciesPhotos); 0.99.43 Android Field Guide names and colours animals a friend has captured; 0.99.44 photo grids and the feed load smaller copies of album photos (/media/key?w=, made on the fly, nothing stored); 0.99.45 Android Field Guide entry and park lists keep an animal's name hidden until you or a friend capture it, like the website; 0.99.46 the photo viewer shows the grid's smaller copy at once, then the full photo; 0.99.47 the feed loads the next page by itself at the end of the list; 0.99.48 indexes for the /media photo lookup, and add_missing_columns() now also creates indexes added to existing tables; 0.99.49 web photo viewer steps to the next or previous photo (‹ › buttons, swipe, arrow keys); 0.99.50 the same ‹ › buttons in the Android photo viewer; 0.99.51 comments and new usernames refuse a short list of strong swear words and slurs (app/kind.py; animal words like tit, booby and shag pass); 0.99.52 feed photos step in the viewer too, and stepping past the last one loads the next page).
- Things the 0.99.25+ rounds added that a new agent should know:
  - Units: places outside the US read metric first. Server `dex.metric_first` (+ `_to_metric` for US-only
    parts) and Android `metricFirst`/`usToMetric` in States.kt; park distances (`fmtMiles`, `formatMiles`),
    the feed's Near me radius (`feedRadii`, miles in the US, server floor 10 km) and the Android
    sighting-map note follow the place's region.
  - "What was it?" names: `species/animal_names.json` has every game animal (`python ml/build_animal_names.py
    --add-game` after adding places) and `regions` (usa/europe/asia indices) so search puts local animals first.
  - `species/minigame_kinds.json` (Android Field Guide's Minigames line) comes from `node tools/levelcheck/kinds.js`;
    re-run it when animals or minigame kinds change. `check.js` is seeded now, so a run repeats.
  - Android CI sometimes fails with "Could not resolve all artifacts for configuration 'classpath'"; one rerun fixes it.
  - Photos: `/media/{key}?w=256|512|800` sends a scaled copy made on the fly (`social._shrunk`, an LRU in
    memory, nothing stored). Grids and the feed ask for it (web `thumbUrl`, Android `Online.thumbPath`); the
    viewer shows that copy first, then the full photo, and steps to neighbouring photos (web `card._open` /
    `viewerFrom`, Android `SocialState.viewingList`).
  - Android names: signed in, `/me/collection` also names animals a friend has captured (`UiState.friendSeen`);
    tiles, the entry page (`named`) and park chips show "???" until you or a friend capture one, as on the web.
  - New indexes on existing tables: `add_missing_columns()` creates them on start (`Index.create(checkfirst=True)`),
    so `index=True` on a model column is enough.
- Older history below (as of 2026-11-11):
- Release 0.91.0 (your own photo viewer no longer repeats the date under your name, since the full time and place show just below; 0.90.0 long names in My photos shrink and wrap to three lines on phones instead of being cut off; 0.89.0 page background glow shows once at the top, no second gray patch on short pages in dark mode; 0.88.0 long Field Guide names shrink and wrap to three lines on phones so they fit; 0.87.0 minigame Practice button sits beside Play; 0.86.0 profile buttons spaced apart, Field Guide pin/warning icons spaced from their text; 0.85.0 friend names in the Friends list full size, not tiny button text; 0.84.0 photo grids 7 a row on computers instead of 4 giant photos; 0.83.0 minigame cards 8 a row on computers instead of 4 huge ones; 0.82.0 Field Guide tiles roomier on tablets and computers so names fit; 0.81.0 profile says "N likes" instead of a ♥ glyph, like toasts drop it; 0.80.0 pixel heart icon (ui_ic_heart) on like buttons, web and Android, faded until liked; 0.79.0 pixel flag icon (ui_ic_flag) replaces the ⚑ glyph on Report buttons, flat comment buttons; 0.78.0 web photo album shows how many photos, like Android; 0.77.0 Field Guide entries list the minigames an animal can play, web; 0.76.0 log-in links wrap cleanly on phones; 0.75.0 friendlier photo error messages; 0.74.0 locked achievements list closest-to-done first; 0.73.0 owned shop skins say where to wear them; 0.72.0 Parks list gives park names the room; 0.71.0 Field Guide tiles show names on two lines; 0.70.0 habitat note says "It's fall, under a full moon." in whole sentences; 0.69.0 photo grids show names on two lines; 0.68.0 removing a friend asks first; 0.67.0 Field Guide entries name their sets; 0.66.0 Sets list nearest-to-done first; 0.65.0 more Field Guide sets for every state; 0.64.0 "Where to find it" for all states; review rounds 1-15 were 0.49-0.63). Recent work: Field Journal look (0.34), phone fit
  and pixel icons instead of emojis (0.37), all animals redrawn with drawn-frame
  animations at 40 px (0.38-0.47), per-state painted habitat scenery (0.43-0.48),
  one long hard level per minigame with `tools/levelcheck` (0.46; check.js per game, leap.js for Branch Leap, claw.js for Claw Catch).
  Opening a game plays a "how to play" demo of the level's first seconds (0.92): `node tools/levelcheck/demo.js`
  records it into `species/sprites/game/demos.json`; re-run it whenever a level changes. Losing plays the
  animal's drawn "sad" row (last row of every sheet) before the try-again panel; minigames never tilt sprites.
  Practice mode (0.55): a "Practice" button per game; flags every 2 s, a bump goes back to one at least 1.5 s earlier; no points, coins or bests (mgFlag/mgBackToFlag in minigames.js).
- Review rounds 1-9 (0.49-0.57), in short: phone layout fixes, a/an grammar
  (`app/words.py`), plain-word validation errors (`friendly_error`, no input echo),
  account privacy switches, habitat turn-taking, Field Guide order and "First
  captured" date, policy pages in the Field Journal look (privacy policy now names
  Oracle Cloud), photos under 32 px refused, Practice mode, `mgToast` instead of
  `alert()` in shared JS (alert() does nothing in the Android WebView), and the
  app's WebView pages (assets/*.html) in Field Journal colours and fonts.
- Google Play: developer account verified; listing doc and reviewer account exist;
  closed test needs 12+ testers for 14 days.
- **kuro's taste** (keep to it): kid-friendly; realistic field-guide pixel art,
  animals in profile, no stretched/squashed/rotated sprites; no generic emojis;
  Geometry-Dash-hard minigames; features that run themselves with little storage.
  Rejected: seasonal events, weekly streaks/challenges, card duels, buddy system,
  "first in state" badges, keeping every photo per animal, colour variants on main pages.
- Android 0.34+ hasn't been checked on a real phone; check layouts at 360 px.
- Testing the web app without the model: run the backend with a fake classifier
  (see `backend/tests/test_api.py` `FakeClassifier`) and drive it with Playwright at
  360x740; that is how the review rounds found the phone layout bugs.

## 8b. "What was it?" (player labels for retraining)

After "None of these" (or a photo with nothing to pick) the player can type and
pick what the animal really was from `species/animal_names.json`: ~8,800 North
American animals plus ~55 broad groups ("Some kind of beetle", "No animal in the
photo"). It never awards a badge. Answers land in the `named_photos` table
(`label` = scientific name or `group:<id>`, plus the model's guess and state).
A 512 px training copy of the photo is kept only while the player has "Share
photos to teach the game" on (off by default); turning it off or deleting the
account deletes the copies. Android bundles the list and queues answers on the
phone (`NameQueue`) until signed in and online (`POST /me/named-photos`).
Rebuild the list with `ml/build_animal_names.py` (iNaturalist Open Dataset
counts for ranking, common names from the CC BY 4.0 common-species dataset).

## 9. Gotchas

- GitHub's **default branch is `claude/ecstatic-noether-82qfta`** (the initial
  scaffold), not `main`. A plain `git clone` checks out that stale branch.
  Always work from and target **`main`**.
- Several Claude threads work in parallel. The PC thread sometimes builds the
  same feature on its own branch; compare and keep the fuller one.
- The cloud sandbox can't delete remote branches (the git proxy blocks ref
  deletes); the PC session can.
- Android can't be compiled in the cloud. Push and let CI build it.
- The Android WebViews (Habitat.kt, Minigames.kt, ParksMap.kt) have no
  WebChromeClient: `alert()`, `confirm()` and `prompt()` silently do nothing there.
  Shared JS (habitat.js, minigames.js, decor.js) must show messages in the page.
- The Android photo picker strips GPS, so gallery picks usually have no place
  unless the player sets one.
- Deleting your album photo un-catches the animal (badge, captures and files
  go). Intentional.
- `restar_scores()` and `score_old_photos()` run at startup and touch the DB.

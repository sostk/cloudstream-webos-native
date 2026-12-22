# Agent Status Report

Date/time: 2026-10-20
Branch/commit: `main` (project repository; see `git log`)
Native App Kit commit: `8e4f9f7585a96d76f8d1cc3593c88fefc45f228d` (upstream main, no local patches;
pinned in tools/fetch-kit.sh; the project's kit changes are merged upstream, docs/kit-patches/README.md)
CloudStream: source `eb962b4fb7b1387b8de42ec58000cee0a01fe741`; pre-release APK sha256 `add4b760…6d83`
Runtime: Alpine art_standalone 0_git20251009-r3 (aarch64 on the TV, x86_64 on the host), wolfSSL 5.9.4
rebuilt with `WOLFSSL_ASN_ALLOW_0_SERIAL` (docs/runtime/tls.md)
Target TV / firmware: LG OLED65C1PTB, webOS 6.5.3 (kisscurl-koli), firmware 03.53.45, Developer Mode
Toolchain / NDK: arm-webos-linux-gnueabi gcc 12.2.0; OpenJDK 17 + D8 8.5.35 and clang/lld in alpine:edge containers

## Current phase and gate
Phase: 5/6 (TV UI and playback) in progress; the app `apps/csweb-tv` (org.csweb.tv 0.1.0) runs on the host
and on the TV.
Runtime feasibility: **PASS** (scoped; see docs/FEASIBILITY_DECISION.md)

## StreamPlay's Compose settings on the PC (#62, 2026-12-22)
StreamPlay's settings are a Jetpack Compose screen in a `DialogFragment`. They now open and work in the runtime
on the PC; not yet run on the TV.
- The runtime gives `openSettings` a live `AppCompatActivity`: created, started and resumed, its fragment host
  attached, as CloudStream's MainActivity. The DialogFragment's `AppCompatDialog` is shown, laid out by a view
  root and a 60 Hz Choreographer on the main looper, and Compose composes, measures and lays out the plugin's UI.
- What made that possible: CloudStream's `resources.arsc`, `res/*.xml` and manifest are kept in cloudstream.jar
  (make_dist), so AppCompat finds its `Theme.AppCompat` theme (the application's, from the manifest) and its own
  layouts. Themes and styled attributes (`Theme.obtainStyledAttributes` with Android's order of XML, style,
  default style and theme), colour selectors, `<include>`, layout params from XML and library view classes built
  by reflection. Android's View measure/layout/attach, drawable state, focus and key dispatch; WindowInsets;
  `android.text` spans, StaticLayout and BoringLayout (widths from approximate metrics: no fonts); about 150
  generated `android.view` type stubs for AndroidX and Compose.
- The screen is described from Compose's semantics tree, what TalkBack reads: labels, buttons, switches (named
  by the label beside them), text fields; keys `c<id>`. Answers act through Compose's own semantics actions
  (OnClick, SetText). An answer naming a node that has since gone is not an error: the screen is described again.
- StreamPlay v752 (unmodified): the settings list (statistics, sections, 20 sub-screens); Feature Toggles opened,
  StreamPlay-Anime switched off and saved, off again in a new process, switched back on and saved; back and close.
- Regressions: all 40 distinct plugins of evidence/plugins give the same events as the last commit with their
  settings (8 show dialogs), no uncaught exceptions; CineStream's settings description unchanged. Compat tests
  356 (was 291), 0 compiler warnings. cloudstream.jar grows from 65 to 73 MB; median run 60 ms longer on the PC.
- On the TV (2026-12-22, LG C1, webOS 6.5.3, CI package of 477c4a0, muted): Phisher repo added by deep link,
  StreamPlay v766 installed, its settings open in under 4 s as a centred 1200 px window. The first try found
  Provider Toggles failing to compose (android.util.Size, which Compose's saved state names) and, after that,
  saving failing on the read-only search box; fixed (e27e70a, 7e5c97e, 1c5aa2d) with the layout the TV showed
  (header in one row, each provider a named check box beside its Test button, d8a0387, 2abbb71). Then on the
  TV: 2Embed unticked, saved, reopened as "74 / 75 enabled", ticked and saved back (75 / 75). No missing
  classes in the runtime log. On the PC all 16 sub-pages of v766 open.
- On the TV (2026-12-22, CI package of 3965075, StreamPlay v767, muted): Feature Toggles and Link Filters open
  and look right; emoji icons no longer draw a missing-glyph box after them (kit e3c4301). The value pickers
  (Compose AlertDialogs: Preferred language, Fewest torrent seeders) open as their own centred dialog with
  the current choice ticked (5733a8a, 61cccf7); Back closes a picker, then StreamPlay's own Back returns
  from a sub-page to the main page, then closes the settings (05826a5). Nothing was saved in this round.
- Focus in plugin dialogs took about 1.4 s a key on the TV (and 1.1 to 1.7 s on the PC): a dialog whose
  list fills it asked for a new layout on every layout, so every frame re-measured StreamPlay's settings
  and the repository page under them (about 1,000 views), 2 to 3 times. Fixed (440aff6): on the PC focus
  now moves in about 3 ms; the dialog's heights are unchanged. On the TV: see the next entry.
- Plugin settings slow to open and laggy (StreamPlay, CineStream): every layout re-measured the whole tree,
  page under the dialog included, about 7 times a view (7,423 measures, 175 to 264 ms in a PC debug build,
  3 times as a dialog opened), and every frame drew the whole repository page, rows scrolled off it too.
  Fixed in the kit (0a88bd6): a change inside a dialog lays out only the dialogs, a pass measures each view
  once per size, and views wholly outside a clipping ancestor are not drawn. PC, StreamPlay v766 over the
  Phisher repository page: dialog focusable 100 ms after the plugin sends it (was 713 ms), worst frame under
  12 ms (was 537), frames with the dialog open 8 ms (were 20 to 40), draw calls 35 (were 314); screenshots
  byte-identical before and after. CineStream v487: dialog focusable 15 ms after it arrives, frames 5 ms.
  On the TV (2026-12-23, CI package of c263cfb, StreamPlay v767 over the Phisher repository page, muted):
  focus moves 4 to 6 ms after each Down (was about 1.4 s); the dialog is focusable 0.2 s after the plugin
  sends it, the plugin itself takes 2.0 s from OK to sending it; a sub-page opens in 0.5 s and Back to the
  main page takes 1.1 s; 35 draw calls a frame with the dialog open. Nothing was changed in the settings.
  CineStream v487 on the TV (2026-12-23, same package; Megix repository added with a cloudstreamrepo:// launch
  link, CineStream installed from it): settings focusable 0.44 s after OK (plugin 0.25 s), focus moves in
  4 to 12 ms, Active Catalogs expands in 20 ms, Providers (63 rows, 1,862 views) in 67 ms at 60 frames a
  second (worst 34 ms); Back cancels and closes in 0.2 s. Nothing was saved.
- Plugin settings looked uneven (buttons as wide as their text, switches out of line, titles as plain text): the
  runtime kept the plugins' widths and text sizes but did not send them, and the app guessed. Now sent and used
  (2026-12-23), and drawn as one set of rows (docs/runtime/dialog-protocol.md, Layout). Seen in the app on the
  PC with unmodified CineStream v487, StreamPlay v766, PlayFy, Cricify and SubscriptionManager; on the TV with CineStream v487
  and StreamPlay v767 (CI package of 0e6147b, muted): as on the PC, focus moves in 2 to 8 ms a key.
- CineStream's switches never saved: they are not clickable, a tap goes to the row around them, whose listener
  notes the change; the runtime turned the switch without it. Fixed (22ba6f4). On the TV (2026-12-23, package of
  22ba6f4): CineSimkl off, saved, the plugin's "Restart Required" shown, 2 providers loaded instead of 3, still off
  when reopened; then turned on again and saved.
- Not done: scrolling long Compose lists that compose only what is visible (LazyColumn: the TV app scrolls its
  own copy of what was composed; none of StreamPlay v766's 16 pages has one: each scrolls a column whose
  items are all composed, up to 80 on Provider Toggles, checked on the PC 2026-12-22), typing into StreamPlay's read-only text boxes (the plugin's choice; how it
  takes text on Android TV is not known).

## Redesign (2026-12-16)
The whole interface was redrawn to the approved mockups (docs/design/redesign/, dark theme): side menu,
Gabarito in larger sizes, artwork filling the hero in its own colour, yellow accent, white focus, side
panels instead of centred dialogs, floating player controls and an up-next card, dark cloud hills on the
start, setup and profile screens. The flows are unchanged.
- Arrows: only Left opens the side menu; Up and Down stay in their column in Settings; Home's source button
  is reached with Up from the hero's buttons.
- Kit 396fa25. Host: ctest 147/147, `python3 -m unittest discover -s tests` 32 run, 1 skipped.
  `webos-release` csweb-tv-ipk builds, check-package passed (99.1 MB).
- Screens: evidence/app-host/20261216-redesign/ (host build, test plugin).
- After the first review: poster-only heroes are filled with the blurred poster, the fade is dithered (no
  bands), yellow artwork darkens to amber, smaller text is larger, side panels are cards as tall as their
  content, tick boxes read on white, the profile's focus is an even ring.
- The kit's SDL now carries our exported-window guard; tools/patch-legacy-sdl.py leaves it alone (both
  together broke every second TV build). Python tests: 32 run, 1 skipped.
- On the LG C1 (webOS 6.5.3), 2026-12-16, package 0.10.1 over 0.10.0: profile, plugins and history kept;
  Home, source picker, details and a live stream with the player controls checked. Menus average 16.3-16.6 ms
  a frame with 1-4 late frames per 300; one slow frame of 80-100 ms while the app starts, cause not looked
  into. Found there and fixed: wide pictures sent as posters now fill the hero, long source names are cut
  before they reach the poster.

## Title pages, live links, blue accent (2026-12-16)
- The accent is CloudStream's blue (colorPrimary #3D50FA) instead of yellow: progress, switches, tags, and
  chosen chips, which are now filled.
- A live stream's page looks for its links at once and lists them (name, source, quality, why one cannot play).
  Choosing one plays it; Play livestream plays the best; Look again repeats the search. The player gets the links
  already found and only asks the provider again when the search was cut short. Links older than 20 minutes are
  looked for again, as RepoLinkGenerator's cache does.
- As ResultFragmentTv: Play starts the episode after the last one watched, Resume (with the time left) takes
  Play's place and works for movies too, and a series opens on the season being watched, else season 1 (specials no
  longer come first).
- Seasons and episodes fit under the hero without scrolling, the focused episode's synopsis shows in the hero,
  a long plot has Read more, a page that failed to load has Try again.
- Checked on the PC with a sample plugin (not a real provider): evidence/app-host/20261216-title-pages. ctest
  145/145.
- On the LG C1 (0.10.5, 2026-12-16) with the installed PlayZTV plugin, unmodified: a live event's page listed
  2 links 0.3 s after its details; one cannot play (not a web address), the other played 2.4 s after it was chosen,
  buffering once for 2.3 s at the start. Back returned to the link, then to the event on Home. Home with the full-width
  artwork drew a frame every 19-20 ms, the screen's own 50 Hz. Not tried there: movie and series pages, Resume.
- After that check (0.10.6): the count separates links that cannot play ("4 available, 1 cannot play
  here"), and Read more on a live page is only its icon, so it no longer covers the artwork's writing.
- The link that could not play was a placeholder: PlayZTV's server gives "Ok" instead of an address, for 36 of 214
  links (35 of 66 events, PlayZTVProvider v49 run unmodified on the PC). A live page no longer lists links with no
  address; the player's Sources shows them as "no stream address" when it loads the links itself.
- 0.10.6 installed and checked on the LG C1 (2026-12-16): a live event with a placeholder listed only its real link, one
  with nothing else said "None yet"; a series resumed at the right episode with subtitles and Back returned to Resume;
  series and movie pages opened; about 20 ms per frame. A movie was not played on the TV.
- Found there, fixed in 0.10.7: a film that its plugin sends as a series of one episode said
  "Play E1" and listed that episode; it is now one film, as in CloudStream (`getMovie`). The selected frame of a poster
  with no title ends at the picture. Both checked on the LG C1 with 0.10.7 the same day; that film also played there
  (4 s from its link to the picture) and then offered "Resume".
- Cast photos (0.10.8): many plugins (CNCVerse's Netflix, Prime Video, Hotstar, Disney) send only
  the actors' names. An addition to CloudStream: the title is looked up on TMDB, with the CloudStream key the search
  suggestions already used (`search/tmdb.cpp`), and photos are taken only from that title's own cast. Nobody with a
  photo: a row of names. "Find missing cast photos on TMDB" in Settings turns it off; off, no request is made. Not found
  there: "Roadies Rebirth". TMDB's notice is in Settings, About. Checked
  on the LG C1 (2026-12-16): 13 of 13 photos for a film 0.75 s after its details, the names row for "Roadies Rebirth".

## Player controls redrawn (2026-12-16, 0.10.9)
No panel: the title (top left), the quality tags (top right), a timeline from margin to margin and one row of buttons
stand on the picture, which darkens softly at the top and bottom. Only what has focus is filled. The timeline is thin,
thickens with focus, and shows the target time over its knob while jumping. Position and length replace the time left;
"Ends at" is beside the source. Live streams show "LIVE" and no timeline. The controls fade and slide, and subtitles move
with them. Looking for links shows the title over its artwork. The up-next card is at the right. Down from the timeline
goes to play/pause; subtitles that turn on by themselves show no message. Sources, Subtitles, Tracks, Episodes, jump times
and auto-hide are unchanged. Extensions: a repository's address stays on one line. ctest 146/146, Python 32 (1 skipped),
check-package passed. Host screenshots: evidence/app-host/20261216-player (the host shows no video: the picture behind
the controls was added). On the LG C1 (2026-12-16,
0.10.9): an episode resumed and played under the new controls, which read over bright and dark scenes, hid by themselves
and took the subtitles with them; about 20 ms a frame in the player; both long repository addresses on one line; no
warnings in the log. Later the same day: a jump along the timeline (83 ms), the up-next card and its Back, "LIVE" without
a timeline.
- Live streams that stopped after 30 s (#61): the kit read only the first Period of a live MPD, so playback ended when
  the server went on in another (programme change, ad break). Fixed in kit 96b0388, found and checked with the real
  PlayZTV plugin on the PC (25 min, four changes): docs/kit-patches/0008-dash-live-by-time.md. In 0.10.11, installed on
  the LG C1 2026-12-16; not yet watched there past such a change.
- Tabs: the side menu stands still and only the page fades in; choosing the open tab returns to the control left.
  Tiles: a thin focus ring instead of the white block. Checked on the PC; in 0.10.11.
- Home's source picker: narrower, slim rows, type filters on one line, pinned sources first (CloudStream's
  `pinnedProviders`; Right on a row reaches its pin, as the kit gives no key release for a hold), letters to jump by from
  12 sources on (Left), CH up and down by pages. Dialogs that only ask stand in the middle of the screen. Checked on the
  PC with the real PlayZTV plugin, the long list with 47 made-up entries; CH keys not tried. In 0.10.12, installed on the LG C1
  2026-12-16, not tried there.
- Title page: a round Back button in the top left margin (Up, or Left from the first button); the page still starts on
  Play or Resume. In line with the title since 0.10.14 (in the margin in 0.10.13).
- Home: the clock and the source button stay in place while the page scrolls under them; arrows among the rows never end
  on the button, only the pointer or the featured title's buttons reach it.
- Title page: what a plugin leaves out (plot, year, length, rating, genres, backdrop, cast) comes from TMDB, only for the
  same name in the same year or the next to it; "Fill in missing details from TMDB" in Settings turns it off. An
  addition to CloudStream. Round cast photos.
- Dolby Vision showing green and pink (LG C1, YTS MX's 4K link, 2026-12-16): the file's header says 8.1, but its picture is SDR
  (10 bit, BT.709) and the first 20 s, copied from the TV as it played, hold not one RPU. The app declared
  Dolby Vision on the header's word and the TV converted SDR as if it were. Since kit 396fa25 the stream decides: 8.1 is
  declared only with an RPU, 10 bit and a base layer that does not say it is something other than HDR10; else the base
  layer plays. A record and RPU that disagree on 5 or 8: the RPU's. HDR10+ also leaves suffix SEIs, and the log names
  what the first unit holds. "Prefer Dolby Vision" off plays 8.1 and 7 as HDR10. Tested with files made for each case, and the
  copied start is now taken as SDR with every packet delivered; in 0.10.16, confirmed by the owner on the LG C1.
- Backdrops from TMDB for every film and series it can tell for sure (same rule as the details), before the plugin's own, on the
  title page and Home's featured title. The plugin's shows when TMDB has none, is off in Settings, or takes over 1.5 s. The pictures share the
  kit's fixed limits (48 MB decoded, 64 MB textures); one page measured 199 MB against 195 MB without. Checked on the PC; in 0.10.17.
- The PIN page fills the screen (248x176 keys, was 150x92) and is used for choosing a profile as well as setting, changing and removing
  a PIN or deleting a locked profile, which had a small text field. A new PIN is entered twice. Checked on the PC; in 0.10.18.
- StreamPlay (Phisher, #62) did not load: its load() asks ActivityManager for the device's memory and UiModeManager whether it is
  a TV, and the runtime had neither. Both added, with the TV's own numbers (/proc/meminfo). StreamPlay v752, unmodified, on
  the host runtime with 2615 MB and 4 cores (2026-12-17): both providers, home, search and details; links from 73 of its sources in 36-41 s
  (31 for a 1968 film, 6 for an episode). Not available: its source that needs a WebView, and its settings, which are
  drawn with Jetpack Compose. Compat tests 255. On the LG C1 since 0.11.1:
  loads in about 6 s and plays.

## Web pages for plugins (2026-12-17)
`android.webkit.WebView` runs on Lightwebview, one `lwv-host` process a page (tools/build-webview-host.sh), in all three packages.
Unmodified plugins on the LG C1, DNS over HTTPS on:
- 0.11.5 (2026-12-18): PPV channels found links in 5-9 s; DaddyLive 2 links in 56 s; MultiMovies 4 in 17 s. All played, no dropped
  frames, no crash. The engine took up to 59 MB; its disk cache 17 MB.
- 0.11.6 (2026-12-18): a live page and the player share one link search (runtime/link_search). DaddyLive: Play pressed with the search
  running had 7 links at once and played about 6 s after Skip loading; all 9 after 98 s.
- A Cloudflare check that needs a real browser is not passed; the app says so.
- Slim and legacy packages with the engine: built and checked by CI. The legacy one is not run on a TV.
- Slim 1.0.0 from the release, over 0.11.6 on the LG C1 (2026-12-18): it downloaded runtime-aarch64 (75 MB) in 21 s and kept the
  profile, history and six plugins; Home in 45 s. CloudStream's official repository added with a cloudstreamrepo:// link, Internet
  Archive installed (loaded in 0.1 s); a Big Buck Bunny clip played at once. The 4K 60 fps film paused every few seconds: it needs
  about 1.0 MB/s and archive.org gave the TV 0.97 MB/s (the PC 2.1); about 30 % of frames were dropped. Found: opening a repository
  leaves the focus on the side menu; the Internet Archive's descriptions show their HTML tags.
- Fixed after that run (PC, real app with the official plugins): a repository page starts in its plugin list once it loads;
  plots and episode descriptions are shown as CloudStream's fromHtml shows them (Big Buck Bunny 4K: no tags); the kit draws an
  empty line empty instead of a missing-glyph box (kit 757374c). On the LG C1 the same day (full package, 1.0.1 from 1325e48):
  the repository page's focus went to its first plugin once the list loaded; Big Buck Bunny 4K shows its description without tags
  or boxes, in two paragraphs under Read more. No crash.
- Films kept their shape (#61, 2026-12-18): every video was given the whole screen, so anything not 16:9 was stretched.
  The picture is now fitted by its shape (kit 1aaaf5a reads the pixel shape too), with CloudStream's Resize button (Fit
  to screen, Stretch, Zoom; per profile). PC, Sintel 1126x480 from the Internet Archive: 0,131 1920x818, then
  1920x1080, then -308,0 2535x1080. Not yet on the TV. NDL (fallback backend) cannot crop: Zoom there is cut to the
  screen.
- Share logs (#62, #66, 2026-12-18): Settings → About → Share logs shows a QR code; a phone on the home network
  downloads one text file of the app's logs (this run, the run before, both runtime logs, the last crash), every line
  masked again. Served only while the dialog is open, at a 128-bit random path; anything else is 404. Without a network
  address the dialog lists the latest warnings and errors. PC: QR read from the live screen, file fetched (200, 30 KB),
  wrong or missing secret 404, no unmasked query values or cookies in it. TV: no firewall (INPUT policy ACCEPT), and a
  listener in the root shell was reached from the PC; the app's own server works there (below).
- TV test of 1.0.2 (2026-12-18, LG OLED65C1PTB, webOS 6.5.3, muted): a first try was interrupted when the TV went to
  standby before playback. Second try, Starfish backend, Sintel 1126x480: Fit at 0,131 1920x818 (bars above and below),
  Stretch at 0,0 1920x1080 with its toast, Zoom at -308,0 2535x1080 cropped by the TV, then back to Fit. Share logs:
  QR read from the TV's screen, the file fetched from the PC at 192.168.50.33 (200, 72 KB, nothing unmasked), a wrong
  secret 404, the port closed on Done. Small issue: the resize toast sits over the seek bar while the controls show.
  Fixed the same day: toasts are raised above the timeline while the controls show (kit eed6f64).
- CineStream's settings (#66, 2026-12-18): 67 Android methods were missing; the compat layer now has them (colour
  states, drawables, insets, units, animate() that ends at once, key and touch events, a dialog's window, text
  watchers, the keyboard service, a runtime-only clipboard, progress bars). Its settings open with all seven
  sections; a clickable header row is described as a button, so sections open. Saving did nothing for any plugin
  using CloudStream's setKey: CloudStreamApp.context was never set; it is now, as attachBaseContext sets it.
  Service mode on the PC: a typed Febbox token staged, Save, kept under showbox_ui_token, shown as Saved when the
  settings open again. In the app on the PC (Megix repo, CineStream v487): the dialog and a section render; rows
  with text beside a switch or buttons fit (kit 7b87546 measures filling text at its real width). On the TV
  (2026-12-18, LG C1, 1.0.2 test build with CI's runtime, muted): Megix repo added by cloudstreamrepo:// link,
  CineStream v487 installed (loaded in 508 ms); its settings opened, API Tokens expanded, a dummy token typed with
  the TV's keyboard, staged ("Staged — tap outer Save to apply"), saved, shown as Saved on reopening, then cleared
  and saved again (key gone from the preferences file). Found there: a settings window left open past the 600 s
  limit stayed on screen with nothing answering it; the limit now restarts with every answer and a request cut
  off closes its windows (be4d624, 790a520), checked on the PC with an 8 s limit, not yet on the TV.
- StreamPlay's settings (#62): built with Jetpack Compose, which the runtime cannot describe. They showed nothing and
  the app said the plugin had no settings; the runtime now reports an unsupported Compose screen and the app says so.

## New hero and side menu (2026-12-16)
From the approved mockup (docs/design/redesign/home). The hero's artwork runs from edge to edge behind the menu
and fades into the page; a poster-only title has its poster blurred over all of it and sharp at the right; wide
posters stand whole at the right. The menu has no panel; its icons always show their names (the
mockup's icons-only menu that opened was built first, then replaced at the user's request), so the page never moves. Home starts on Resume, and the other tabs on their first control. The page is darker
(#15161A), buttons are round. Switches that are off show their track. Screenshots made with sample titles:
evidence/app-host/20261216-hero (home-wide and home-failed still show the menu without names). ctest 145/145. On the TV: see above.

## Home remembers each source's last page (2026-12-16)
The rows and featured title of the four sources used last are kept (library/home_pages: names, addresses and
posters; 12 rows of 20; live titles 3 hours, the rest 7 days) and shown at once at start and when a source is
chosen. Rows are replaced in place when the source answers, the selected title stays selected, rows it no longer
sends go, and a source that fails clears them and shows its message. Checked on the host over two starts with
the plugin runtime paused; ctest 145/145. On the LG C1 with 0.10.4: the source's kept row stands about 5 s after
launch, its fresh one comes at 14.5 s in the same place. Not checked on the TV: opening a kept title early, changing source,
a failing source, a plugin replaced while Home shows it.

## Home while loading (2026-12-16)
Home keeps its layout from the start: the title watched last is the hero (Resume) while the source loads, and
stays there at start until Another pick or the next visit; pulsing shapes stand in for the rows, and for the
hero too when there is no history. Until the source answers it says "Loading …", "taking a while" after 10 s, and a message with Try again / Choose a source when it fails. The same
when the source is changed or its plugin is replaced; other plugins leave Home alone. The splash waits for
the stored plugins to be read (4 s at most). Checked on the host with the plugin runtime paused (app start,
slow source, changed source, plugin that does not load); replacing the shown source's plugin was not run.
ctest 144/144. 
On the LG C1 the same day, 0.10.2 then 0.10.3 over 0.10.1. 0.10.2 opened on a live match that was days old, so
live titles are now left out of that hero and have no progress bar or minutes left in Continue watching. A
wide picture sent as a poster is shown whole, clear of the title, with a fade under the clock. Checked on the
TV with 0.10.3: start, hero, Another pick, moving around Home; first row 13.4 s after start (plugin load 8.7 s).
Frames there are 19.9 ms (median) because the screen was in its 50 Hz mode: osd_irq counts 100 a second (120
is expected at 60 Hz); the 16.3-16.6 ms above were measured after the Chromecast had woken the TV. 0-2 late
frames per 300 once Home is up, 14 in the first 300. Not checked on the TV: Resume, changing source, messages.

## Completed work
- Phases 0-1: audits, TV probe, runtime evaluation, Android compat layer + csloader, plugin resources and
  settings dialogs, relocatable runtime, on-TV plugin execution, long-lived runtime service, AOT runtime.
- CSWeb TV app, mirroring CloudStream's own flows (MainActivity, HomeFragment, SearchFragment,
  ResultFragment, GeneratorPlayer, LibraryFragment, ExtensionsFragment, AccountSelectActivity):
  - Extensions: repositories (URL, cloudstreamrepo://, shortcodes), plugin install with hash checks,
    update, remove, plugin settings dialogs; plugin data kept across reboots (DB8 snapshot).
  - Home: one chosen source (None/Random/provider) with its main page, Continue watching.
  - Search: all allowed providers in parallel, grouped results, history, TvType chips.
  - Details: metadata, season/dub groups, episode ranges, bookmarks (WatchType), resume, cast row,
    recommendations.
  - Player: loadLinks with Skip loading, CloudStream link priorities, next mirror on error, sources,
    subtitles (plugin files, stream tracks, auto-select language, sync offset, size/box style), audio,
    resume position, next episode (autoplay setting), Episodes overlay, seek times from Settings.
  - Library: WatchType tabs, sort orders of the local list.
  - Settings: provider languages, preferred media, Test extensions (CloudStream's provider test),
    preferred quality, autoplay, seek times, subtitle language/size/style, show cast, clear history,
    profiles; app and runtime state.
  - Profiles: local profiles with their own library, home source, chips and history; optional 4-digit
    PIN (stored as a digest); "Who's watching?" picker at start (design 13: round avatars, colours,
    PIN pad).
  - Start: CloudStream's splash (the cloud on the app background); first-run setup (welcome,
    "Who's watching?" profiles, then Extensions or Home) until HAS_DONE_SETUP_KEY is set.
  - Look: CloudStream's cloud as the launcher icon with a "webOS" label (tools/make_brand.py);
    frosted glass over artwork (blurred backdrop composed per panel, glass.hpp) for the top bar and
    the buttons over posters. Host only so far; not yet seen on the TV.
  - Deep links: cloudstreamrepo://, https://cs.repo?…, cloudstreamsearch://.
- Kit change 0003 (upstream PR #3): every URL query value redacted in logs (stream tokens).
- Kit change 0004 (upstream PR #4): long labels (YouTube descriptions) no longer stall the UI (found on the TV with the
  app's stall sampler, `/tmp/<app>/stalls.log`).
- Kit change 0005 (upstream PR #5): DASH with several Periods; WebM DASH (VP9, Opus) indexed by its Cues.
- Kit change 0006 (upstream PR #6): the player's HTTP transport keeps cookies (Set-Cookie on a playlist, checked on
  segments), as CloudStream's Cronet source does; link headers reach every request.
- YouTube: NewPipe set up as in CloudStream; separate audio tracks merged (MergedSource); plays on
  the TV (4K VP9, no dropped frames).
- ClearKey DRM links (DrmExtractorLink) for DASH and MP4; Widevine/PlayReady listed as unsupported.
- Subtitle headers (SubtitleFile.headers) sent as CloudStream does.
- `csweb-media-probe`: host tool, a URL through the player's source.
- Conformance fixture v2 (own test plugin): adds a two-season series with actors.

## Commands executed (latest session)
| Command | Exit | Notes |
|---|---:|---|
| `git -C external/webos-native-app-kit checkout 5f91c56` (local patches stashed) | 0 | upstream main with PRs #1-#6 |
| `cmake --build --preset host-debug -j6` | 0 | no warnings |
| `ctest --test-dir build/host-debug -j8` (kit + app), 4 runs | 0 | 108/108 (one earlier run failed csweb.merged_source: race, fixed) |
| csweb tests under `host-tsan` (`setarch -R`) | 0 | 15 suites, 0 reports after fixes |
| `docker run … eclipse-temurin:17-jdk sh test-plugins/conformance/build.sh` | 0 | fixture v2 sha256 b964798d… |
| `cmake --build --preset webos-release --target csweb-tv-ipk` | 0 | 77.9 MB, sha256 84c0e258…, check-package passed |
| `tools/install.sh … --private-runtime runtime-aarch64` | 1 | TV unreachable (powered off) |

## Tests
- Passed: kit host suite 109 (csweb: sha256, zip_check, repository, runtime_types, plugin_store,
  runtime_client, episode_groups, redact, deep_link, library, dir_snapshot, preferences, provider_test,
  profiles, link_priority, subtitle_file, glass, merged_source, http_url); app suites under ThreadSanitizer; compat 165; scripted host UI runs (settings, chips, picker,
  subtitle sync, provider tests, profiles and PIN, library sort, series/episodes/cast).
- Provider test on the host: Internet Archive passes; Dailymotion fails inside CloudStream's bundled
  Dailymotion extractor (the API now sends `subtitles.data` as an array); Invidious' public instance fails.
- Not yet on the TV: this session's features (the TV was off after the 0.1 first-launch run).

## Evidence
- TV: `evidence/device/20261019-csweb-tv-0.1-first/` (AOT runtime ready ~0.5 s, first frame ~1 s,
  repository deep link), earlier probe runs under `evidence/device/`.
- Host app: `evidence/app-host/20261019-csweb-tv-0.1-stage2/`; TLS: `evidence/runtime-host/tls/`.

## Runtime inputs and CI (2026-10-20)
- Runtime inputs pinned (runtime/inputs.lock: CloudStream pre-release + 88 Alpine packages, all identical to the
  tested root) and mirrored with the sources of what ships on release runtime-inputs-1 (docs/runtime/inputs.md).
- tools/build-runtime.sh builds runtime-aarch64 from them: 96 of the 97 tested files byte-identical (wolfSSL and
  boot image included); trust/cacerts differs only in entry timestamps (same 121 certificates).
- Licence notices: runtime-aarch64/licenses/ (NOTICES.md, packages.tsv, texts/ from each package's source);
  licenses/SOURCE.txt names this repository.
- CI builds the full package (with runtime) on pull requests and main; a weekly job builds from the latest
  upstream inputs and reports what moved. Full package checked locally (check-package); not yet on the TV.

## Risks/blockers
- Fixed 2026-10-20: a plugin URL with a space ("builds/My Plugin.cs3") stayed on "Installing…" for
  ever: the kit's HttpClient refuses whitespace without a callback and the app ignored that. URLs are
  now sent as OkHttp sends them (%20) and a refused request ends in an error
  (evidence/app-host/20261020-install-url-space). Not yet checked on the TV.
- Fixed 2026-10-20: MergedSource opened its audio streams on separate threads that wrote one
  `std::vector<bool>` (shared bits), so an opened audio track could be recorded as failed and dropped
  (YouTube's separate audio). Found as a flaky test, confirmed by ThreadSanitizer.
- Features not built, by platform limits or scope: downloads (no writable storage; removed at the
  user's request), AniList/MAL/Simkl sync (OAuth needs a browser), trailers (YouTube), AniSkip,
  OpenSubtitles search, playback speed (the kit's PlaybackController has no rate control), NSFW toggle
  (the runtime keeps CloudStream's default, adult off), pinned providers, backup/restore.
- Plugins needing custom/AndroidX views or fragments are unsupported. (WebView: see Web pages, 2026-12-17.)
- MainAPI.getVideoInterceptor (OkHttp interceptors on video requests) is not applied: the player's
  requests are native. Hierarchical sidx DASH, TTML subtitles and Widevine/PlayReady do not play.
- Licence audit of the bundled runtime still metadata-only (needed before any redistribution).
- Package 78 MB; the AOT boot image is tied to the app id through /tmp/<app id>/rt.

## Next tasks
1. Install the current ipk on the TV; with the remote: install DailymotionProvider and
   InternetArchiveProvider, play an Internet Archive item (patched wolfSSL on the TV), try profiles,
   settings, Test extensions; collect logs into evidence/device/.
2. Phase 7: licence audit (runtime notices done; app/kit side to review), security review, compatibility matrix, release report.

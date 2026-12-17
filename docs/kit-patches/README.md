# Kit patches

The project builds on Native App Kit `757374cbcde3324b1c766f6c4f16e991e6aee9c3` (upstream `main`,
moved to 2026-12-18) with no patches. `external/webos-native-app-kit` is a checkout of that commit with
any `*.patch` files here applied (none now), made or checked by `tools/fetch-kit.sh` (which holds the
pinned commit; CI uses it too):

    tools/fetch-kit.sh

Earlier the project carried six patches on `e10f35ecd6e27987cc866b28caea6be66a023fcc`. All six were
offered upstream on 2026-10-20 as separate pull requests (one commit each, with extra tests and guide
updates, checked with `tools/test.sh` host-debug and host-asan; 0006 also under ThreadSanitizer) and
were merged:

| Note | Upstream pull request | Merge commit |
|---|---|---|
| [0001 extra app dirs](0001-extra-app-dirs.md) | https://github.com/Native-Webos/webos-native-app-kit/pull/1 | `bb22abc` |
| [0002 private runtimes](0002-private-runtimes.md) | https://github.com/Native-Webos/webos-native-app-kit/pull/2 | `0410e9c` |
| [0003 redact URL queries](0003-redact-url-queries.md) | https://github.com/Native-Webos/webos-native-app-kit/pull/3 | `68cc31f` |
| [0004 label ellipsis cost](0004-label-ellipsis-cost.md) | https://github.com/Native-Webos/webos-native-app-kit/pull/4 | `2dc11f7` |
| [0005 DASH periods, WebM](0005-dash-periods-webm.md) | https://github.com/Native-Webos/webos-native-app-kit/pull/5 | `febd6fa` |
| [0006 HTTP cookies](0006-http-cookies.md) | https://github.com/Native-Webos/webos-native-app-kit/pull/6 | `5f91c56` |

The notes stay as the record of why each change was needed and how it was tested on the TV. The
`*.patch` files were removed when the project moved to `5f91c56`; they are in this repository's
history. The upstream versions differ slightly from them: 0001 lives in `cmake/ExtraApps.cmake` with
path checks, 0002's CMake comment is more precise, and every one has more tests.

A future kit change goes here again as `NNNN-name.md` + `NNNN-name.patch` against the commit above,
and upstream as a pull request.

## Later upstream changes from this project

| Change | Pull request | Merge commit |
|---|---|---|
| `HttpClient::send` and `auth::Session::send` are `[[nodiscard]]` (a refused request never calls back; the app's plugin install waited for ever on a URL with a space, fixed in the app in `0d8f40e`) | https://github.com/Native-Webos/webos-native-app-kit/pull/7 | `74f339a` |
| `e2e.shows.back_cancels_details` accepts any cancel before the slow reply (it failed on CI runners at 1.0-1.3 s) | https://github.com/Native-Webos/webos-native-app-kit/pull/8 | `085b06d` |
| Live DASH follows new segments by the clock between MPD updates and keeps every rendition of the bitrate ladder listed (stalls with dropped frames, and switches landing up to 30 s in the past, on the LG C1; test stream: `tools/abr-test/`, project PR #7) | https://github.com/Native-Webos/webos-native-app-kit/pull/9 | `937da4f` |
| The controller reads the source on its own thread, so a waiting read no longer starves the decoder; it pauses the backend and the clock to buffer when a stream runs dry instead of letting Starfish drop every late frame; live DASH joins behind the edge of every rendition by its longest segments (stutter and dropped frames on live DASH, LG C1) | https://github.com/Native-Webos/webos-native-app-kit/pull/10 | `5b07b2d` |
| The controller fails on a backend error instead of playing on over a black picture, names the call a stuck playback thread is in, and reports a seek's target as the position until it is on screen (issues #15 and #18; [0007](0007-backend-error-seek-target.md)) | https://github.com/Native-Webos/webos-native-app-kit/pull/12 | `7fe49ab` |

Kit `96b0388` (2026-12-16, issue #61) follows live DASH from Period to Period and by segment time; see
[0008](0008-dash-live-by-time.md).

Kit `a487bdc` (moved to 2026-12-16 from `ff3011e`) plays through Starfish on webOS 1 and 2, loads
libcurl by its older SONAMEs (locking OpenSSL 1.0), fails SDL's exported window where the compositor
has none, and keeps `libgcc_s` out of apps built with the NDK's gcc 16. Host tests: 144/144.

Kit `8e4f9f7` (2026-11-18, issue #39) joins live DASH as ExoPlayer's `DashMediaSource` does: the
ServiceDescription latency target, else `suggestedPresentationDelay`, else 30 s, but never closer
than `minBufferTime`. PlayZTV's CDN streams say 2 s with a 30 s `minBufferTime`; joining 4 s from
the edge fetched segments still being written, the bitrate fell and playback stalled. It also
brings kit `812ed89` (Starfish counts LOADCOMPLETED by its number).

Kit `a4ca3b6` (2026-11-16) masks URL path segments that are tokens in every log line, so media
lines no longer keep signed CDN paths (`https://<cdn>/<redacted>/v.mp4`).

Kit `862e307` (moved to 2026-11-16 for issue #25) makes directional focus prefer candidates in the
source's beam only as Android's `FocusFinder.beamBeats` does: Up from a card no longer jumps past the
buttons beside its row to the nav bar. It also brings the kit's commits since `312f365`: anchored narrow
dialogs, a chromeless `TextField`, pointer events to the app delegate first, Back/Exit/Home for surface
groups, glibc program trees and `SUPPORT_GIP` in packaging. The app calls none of these yet; the
build tested on the LG C1 on 2026-11-16 included them.

Kit `312f365` (moved to 2026-11-09 for issue #15) also brings the kit's own ACB video plane for webOS
3.x/4.x (`ffb2c20`), a 10 s bound on a Starfish `Unload` that never returns (`6f42268`), the reopen on
the fallback decoder when Starfish refuses a stream before its first picture (`211fe95`) and the
bounded NDL unload (`a2fe228`). The app's own generated `LegacyStarfishBackend` and `legacy_acb.cpp`
were removed then; see [legacy playback](../legacy-playback.md).

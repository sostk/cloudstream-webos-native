# Kit patch 0008: live DASH windows followed by segment time

Applies to Native App Kit `a487bdc677fa90e1f54a21f7458326f42cc09530`; `tools/fetch-kit.sh` applies it.
Patch: `0008-dash-live-by-time.patch` (media/src/adaptive_source.cpp, tests/integration/test_adaptive_source.cpp).

## Why

Issue [#61](https://github.com/sostk/cloudstream-webos-native/issues/61): live streams stop after about 30 s. Seen on
the LG C1 with 0.10.9 (2026-12-16): a DASH live stream joined 30 s behind the end of the 104 segments first listed,
played exactly those 30 s and then buffered for ever, with no warning in the log. The MPD was being fetched again, but
nothing in it counted as new.

A SegmentTimeline whose segments are named by `$Time$` needs no `@startNumber` (AWS MediaPackage's
TIME_WITH_TIMELINE leaves it out). Each MPD then numbers its sliding window from 1, and the refresher appended only
segments with a higher number than the last one. When the window also grew, it appended a later segment and left one out.

## What

`renumber_by_time` lines a new list up with the known one through the segment both have at the same time, and numbers
the rest on from there. Where the numbers were right the shift is 0 and nothing changes. HLS is untouched (it has
`renumber_by_url` for the same fault).

## Tests

`adaptive source live: a DASH SegmentTimeline window without @startNumber is followed by segment time`: a window that
slides, and one that slides and grows. Without the fix 150 and 200 of the 250 frames arrive; with it all 250, in order.
The stream's own MPD was not read (the log redacts its address), so that it has this shape is inferred from its symptoms.

Not yet offered upstream.

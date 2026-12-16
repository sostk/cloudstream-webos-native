# Kit change 0008: live DASH from Period to Period, and by segment time

In the kit since `96b0388` (2026-12-16); this project carried the first half as a patch in 0.10.10.

## Why

Issue [#61](https://github.com/sostk/cloudstream-webos-native/issues/61): live streams stop after about 30 s. Seen on
the LG C1 with 0.10.9 (2026-12-16): a DASH live stream joined 30 s behind the end of the 104 segments first listed,
played exactly those 30 s and then buffered for ever, with no warning in the log.

1. **Periods.** The unmodified PlayZTV plugin, run on the PC, gave the stream's real MPDs. It has `@startNumber`, so the
   first explanation (below) was wrong for it. Its server closes a Period and opens another at a programme change or an
   ad break, 33 to 160 s apart during breaks, and lists the old ones for five minutes. The kit read only the first
   Period of a live MPD: it never saw the segments that followed, and a stream opened after a change joined at the old
   Period's end (11 segments, 21.8 s left, about five minutes behind live in one run).
2. **Numbers.** A SegmentTimeline named by `$Time$` needs no `@startNumber` (AWS MediaPackage's TIME_WITH_TIMELINE). Each
   MPD then numbers its window from 1, and nothing in it looked new. A real fault, but not seen in this stream.

## What

`join_periods` makes one list per rendition out of all Periods; a segment names its Period (initialisation segment,
timeline). A reader stays within one Period and its lane reopens in the next. `renumber_by_time` lines a new list up with
the known one by segment time. HLS is untouched.

## Tests

- Kit: two new integration tests and a unit test. On the old code the Period test waits for ever, the number test gets
  150 and 200 of 250 frames. host-debug 146/146; host-asan clean but for a fault in this project's own episode group test
  (fixed); the adaptive source tests under ThreadSanitizer 31/31, no races.
- PC, real plugin and stream: 25 minutes, all four Period changes after the start crossed in picture and sound.
  The PC has no video output, so this shows the stream is followed, not the picture.
- LG C1: in 0.10.11, installed 2026-12-16; not yet watched past a Period change there.

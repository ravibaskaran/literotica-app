# P5-04 / P5-00.3 reading latency protocol

This protocol measures tap-to-first-readable-paragraph for progressive reading against the prior full-fetch candidate. It follows [Phase 5 acceptance](PHASE-5-ACCEPTANCE.md) and [Toolchain](TOOLCHAIN.md).

## Status

**Blocked.** Host helpers, tests and the Reader open metric landed in `cf6fcc6`, but no device or live measurement has been run. The 50% median target and any percentage improvement are **not claimed**. P5-00.3 is blocked on a connected handset, an approved eligible live work and live network.

## Environment

Record for every run:

- Device: Poco X6 Pro, Android 16 (handset `KRTCNJXCR4JZ55OV` when attached; temporary `wm size 784x1632` / `wm density 320` only with owner permission).
- Builds: prior signed candidate (`3A8401A9...` baseline in `.cache/baseline/`) versus a new build of the same build type; record commit IDs and APK hashes. Do not mix debug and release comparisons.
- Network: same Wi-Fi or mobile network for both builds; record connection type, signal and whether a VPN is active.
- State: isolated approved test state on the device. Never clear or overwrite the owner's personal data. Cold cache means the approved story has no stored partial/complete/saved revision before the run; warm opens and resume are recorded separately and never mixed into the uncached result.

## Sample and procedure

1. Select at least 9 uncached eligible live stories spanning different page counts (include single-page, short multi-page and long multi-page works). The same story set, order and reading distance apply to both builds.
2. For each run, start from cold cache, tap the story, and measure wall-clock time from the tap/open request to the first readable paragraph actually laid out on screen.
   - AppState records `lastReaderOpenMetrics` (`strategy`, `pagesTotal`, `pagesFetched`, `requestToFirstParagraphMs`, `requestToLoadedMs`) using `System.nanoTime` when the open request starts and ReaderScreen reports the first required block layout through `onLayout`.
   - Do not measure spinner dismissal or network completion. A layout callback on the required first block (focus/resume block, or first block on a fresh open) is the endpoint.
   - Never log or record prose, credentials, tokens or response bodies. Record only page count, elapsed milliseconds, request count and failure category.
3. Capture both builds on the same phone, network and stories. Keep baseline full-fetch and progressive runs paired per story where possible.
4. Abandoned opens, failures, challenges and denials are counted separately, never silently discarded. Stop on denial, rate limiting or a Cloudflare challenge; never bypass a challenge.
5. Report for each build: sample size, median tap-to-first-paragraph, interquartile range (IQR), range, failure count and request counts. `core/ReadingPerformance.kt` provides `medianMillis` and `summarizeReadingTimings` for median summaries; IQR/range are computed from the recorded samples.
6. Request budget check for the same reading distance: no duplicate in-flight page reads, at most one adjacent page prefetched ahead of the visible page, no speculative fetch beyond one adjacent page, and cancelled prefetch on reader exit or work switch. AppState exposes `readerPageFetchCount` (reader open and prefetch page requests), `storyPageFetchCount` (total page requests including downloads, no content) and `lastReaderOpenMetrics.pagesFetched` for this check.

## Target and reporting

Target: at least 50% lower median uncached tap-to-first-paragraph time:

`(baseline median - progressive median) / baseline median`

Use at least three comparable successful pairs within authorized limits, report every sample and the failure list, and compare request counts for the same reading distance. If fewer than three comparable pairs or no approved device/live access exist, record the result as **Blocked / unverified** and do not state a percentage.

## Current result

Not measured. No device/live runs have been executed for P5-04.4; P5-00.3 baseline measurement is also blocked. No 50% or other latency claim is made.

# Public source gate

**Native live Browse, Search and Read remain gated.** Anonymous checks on the public catalogue and Search returned HTTP 403. A denial does not identify the cause, and the browser's ability to display a page does not authorize a separate native client. No session reuse, retries after denial or body harvesting.

The guest browser reached and rendered the [Advanced Story Search form](../design/NATIVE-STORY-SEARCH.md) after an automatic security check, without a manual CAPTCHA. A query returned story links; a repeat with Non-Erotic and date sort selected also returned story links. This proves browser access only. No supported native data source was verified in the official Search documentation; no traffic was replayed and no browser state or clearance was copied.

LitApp now tests these screens natively with bundled samples; it does not offer guest browser browsing. The public [story index](https://www.literotica.com/stories) provides the category labels only. Its descriptions, counts, feeds and story text are not bundled. Browser observations below are source research, not live app evidence.

The signed-out website also displayed the public story directory, a category feed, and a public story. This is not Android or native data-source evidence.

Reopen E8-S06/S07 when a permitted source can be independently verified for identity, attribution, ordering, pagination, media and failure behavior. See [Readiness](READINESS.md).

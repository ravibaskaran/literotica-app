# Synthetic access-state fixtures

Every file in this directory is synthetic test input. No real-site response,
account data, cookie, or private reading history is included. The `.invalid`
URLs in `cases.tsv` are documentation anchors only. Tests send requests only to
MockWebServer loopback.

`synthetic-normal.json` and `synthetic-unparseable.html` are shared with the
Rust host parser test. The over-cap body is generated in the JVM test so a large
body does not need to be checked in.

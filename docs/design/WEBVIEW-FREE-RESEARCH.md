# WebView-free architecture rationale

LitApp renders guest fixtures, Reader and Library natively. Account and future confirmed verification are the only browser handoffs. No browser session is copied.

- Android browser handoff keeps browser state under browser control. An existing session in the same profile may be available there, but LitApp never looks at it. [Chrome's browser integration documentation](https://developer.chrome.com/docs/android/custom-tabs) explains browser-owned session reuse. The current implementation needs only Android's platform browser intent; no Custom Tabs dependency is required.
- Literotica documents [Advanced Search](https://www.literotica.com/faq/search/advanced-search) and [the control panel](https://www.literotica.com/faq/control-panel/member-control-panel) as website workflows. Use the real site for these operations.
- [Native public source evidence](../delivery/PUBLIC-FOCUS-SOURCE.md) has not verified a usable contract. A public link is neither a permission to scrape nor an offline work. No stored credentials, private session import, site manipulation or denied-request workarounds.
- A [Trusted Web Activity](https://developer.chrome.com/docs/android/trusted-web-activity) requires website association and still renders web content. [Verified App Links](https://developer.android.com/training/app-links/verify-applinks) also require an association, so LitApp does not intercept Literotica's domain or depend on a verified callback.
- Optional explicit public URL sharing or user-selected file import is separate from the build. Neither can grant browser access, permission to import member works, or live catalogue coverage.

[Live handoff](LIVE-WEB-V1-PROPOSAL.md) describes the current behavior; [Readiness](../delivery/READINESS.md) distinguishes shipped code from acceptance evidence.

# UI design goals

## Design a library a reader can recognize

Use warm paper or deep green, crisp serif work titles, sans-serif controls and a single ink-like accent. Explore can be visually expressive. The reader should put the next line of prose where the eye expects it. Works should remain recognizable across search, reading history and offline storage.

The compact reference is 392 × 816 dp, exported at 2×. UI-Reference.pdf presents the same route in both palettes. Browser examples show proposed handoff context; Literotica controls the appearance of its own pages. The sample member and all work metadata are fictional.

## The cover is typography

**Ordinary work:** show its title as actual typeset text on a deterministic jacket. Use an editorial rule near the top, a category label where space permits, and a band of 14 fine geometric lines in the lower 29%. Keep title text above the band. The title and byline next to a thumbnail remain the primary readable label. No generated pictures, scene inference, remote image-generation calls or external font downloads are needed.

**Illustrated work:** when an eligible, permitted work attachment is available, show it with a separate title and attribution. The attached-illustration render uses a synthetic route map to demonstrate framing. The illustrated-work fallback render uses a title jacket. The supplied account screenshots are never cover assets.

**Layout:** use the same recipe in 44 × 59 dp thumbnails, larger shelf cards and detail plates. Hide the category micro-label on small jackets. Let large titles wrap across 2–4 lines; reduce within the permitted scale, then ellipsize when space runs out. Always expose the full title adjacent to the jacket and in accessibility semantics. Use platform text layout with script-aware line breaking, bidirectional support and grapheme-safe overflow. Give an untitled work an explicit localized label. Distinct identities may share a palette; the visible title distinguishes them.

**Deterministic tokens:** exports/design-tokens.json fixes the six palette triples in order. The three motifs are a slow wave, folded contours and a close wave. Hash recipe and test vectors are in ARCHITECTURE.md and exports/cover-vectors.json. Art ink/paper stays stable between light and dark. Surrounding surfaces, text, dividers, buttons, system bars and focus states use the active app palette. Add a theme-aware keyline if a jacket visually blends into the surface.

## Theming contract

| Preference | Behaviour |
|---|---|
| App → System (default) | Resolve to Android’s current light/dark setting and respond to changes while open. |
| App → Light / Dark | Persist the override in DataStore; apply before the first content frame where possible. Use coherent launch-screen and system-bar colours. |
| Reader → Use app theme (default) | Reader canvas, prose, controls and sheets follow the app. |
| Reader → Paper / Sepia / Night | Override reading surfaces while inside the reader only. Leaving it restores the app palette. |
| Browser | Supply supported browser toolbar colour hints. Keep visible site origin. Website content, login and challenge styling remain site-owned. |

Use semantic colour roles from the tokens file. For a pressed control, tint from its active colour; style selected choices with an icon or text as well as colour. Validate body text contrast at 4.5:1 or better and interactive graphical indicators at 3:1 where applicable. Exclude jacket decorations from focus. Expose the work, author and state once as a coherent accessible group.

## Mobile patterns

- Top-level destinations: Explore, Search, Library, Account. Give each independent scroll/query state. On tablets, use a navigation rail and optionally a two-pane shelf; keep reader measure bounded.
- Keep the bottom bar off the reading surface. Provide explicit Reading tools, Contents, Appearance and Bookmark actions. A tap-to-hide shortcut supplements an accessible menu. Use logical anchors for font, theme and orientation changes.
- Use a measured title style around 36 sp for major headings, 20–22 sp for reading and 14–16 sp for interactive text. Begin with 20–24 dp gutters. Respect Android font scaling. At 200%, stack actions, increase row heights and allow sheets to scroll.
- Allocate 48 × 48 dp touch targets for interactive icons and chips even when the visible glyph is smaller. Prevent overlapping hit bounds. Test TalkBack order, keyboard focus and Android Back for every overlay.
- State names carry meaning: “Save on this device”, “My Favorites · public”, “Download”, and “Bookmark this position” are four distinct actions. An external-link icon accompanies account operations; screen-reader labels include “opens Literotica”.
- Announce downloading, paused, saved, blocked, unavailable and no results distinctly. Keep complete cached content and working local actions accessible during errors. If an access check repeats, offer continuing on the website. Never make a fake CAPTCHA, browser login form or success screen.
- Avoid layout jumps when thumbnails load. Reserve the image frame, allow images to respect data settings and keep detailed illustrations out of high-density rows by default.

## Review priorities

1. Compare paired Explore, Search, Library, Account, Reader, sheet/control and challenge-return surfaces. Look for bright flashes, illegible secondary text and invisible controls.
2. Test ordinary, illustrated-with-attachment, and illustrated-without-attachment works together. The fallback must look intentional and stable.
3. On device, navigate directly to a series part, restore a bookmark after process death, switch theme while scrolled, and use sign-in/Back without losing position.
4. Ask a reader to save one private local item and one public site Favorite. They should be able to predict visibility before acting.
5. Have a tester narrate what a manual verification permits. The design succeeds when they know they can continue in the browser and that litapp can still be restricted.

## How the reference apps shaped these screens

| UI reference | Choice in litapp |
|---|---|
| Libby groups progress, appearance, bookmarks and navigation in its reader controls. | Keep Reader focused on prose. Put position and chapter navigation within reach, and restore the same paragraph after a visit to another screen. |
| Kobo’s Android reader lets people adjust spacing and margins. | Give Appearance a live text preview. Keep the reader’s page palette and typography independent of the rest of the app. |
| The Awesome Android UI catalogue includes Android navigation, lists and visual effects. | Use familiar bottom navigation for the four daily destinations. Put account tasks in grouped rows and reserve expressive graphics for jackets. |
| Impeccable emphasizes typography, hierarchy and interface critique. | Let the story title do the visual work. Check the same screen with long titles, an empty library and both themes before adding ornament. |

Sources: [Libby reader](https://help.libbyapp.com/en-us/6063.htm), [Kobo reading layout](https://help.kobo.com/hc/en-us/articles/360017865293), [Awesome Android UI](https://github.com/wasabeef/awesome-android-ui), [Impeccable](https://github.com/pbakaus/impeccable), [Android accessibility defaults](https://developer.android.com/develop/ui/compose/accessibility/api-defaults).

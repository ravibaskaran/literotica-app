# LitApp 0.4.0 visual proposal: Tactile shelf, quiet page

**Status: owner-approved as the 0.4.2 design baseline on 2026-12-25. The native Compose implementation is in 0.4.1-0.4.2; `docs/design/UI-BASELINE.md` records the approval. The owner waived rendered visual comparison, expanded-width rail/landscape visual review, 200% font, TalkBack, rotation and reduced-motion device checks.**

Evidence for review (392 x 816 dp, fictional sample content, generated HTML mockups, not device captures; files are in the ignored project-local `.cache/0.4.1-run/design/` directory and are review drafts, not tracked baseline assets):
- Light: `.cache/0.4.1-run/design/proposal-light.png`
- Dark: `.cache/0.4.1-run/design/proposal-dark.png`
- Source mockup: `.cache/0.4.1-run/design/proposal.html`

The mockups show eight representative views per theme: Browse, Search, Story details, Reader, Library, Account guest, Account signed in and a signed-in collection.

## 1. Direction

**Tactile shelf, quiet page.** Keep LitApp's warm parchment, ink-green type, Georgia book voice, serif story titles, tactile chicklets and six `CoverPalettes`. Colour belongs on the shelf (navigation, destination chicklets, jacket spines, category spines) and stays out of long-form prose. The reading surface stays calm, and the system remains recognisably LitApp rather than a generic Material skin.

Impeccable scoped context reported no `PRODUCT.md` or `DESIGN.md`; this proposal is a project-local draft for approval, not a new product identity. `UI/UX Pro Max` and `jakubkrehel/skills` were not present in the installed skill directories, so they were not consulted or installed. Web-specific Impeccable advice was adapted for Android Compose.

## 2. Tokens and roles

Keep the nine existing `Palette` roles and light/dark pairs in `Theme.kt` (`bg`, `ink`, `mut`, `act`, `on`, `soft`, `rule`, `acc`, `panel`) and the approved density tokens. Add only semantic roles derived from existing colours, with no new dependencies:

| Role | Light | Dark | Use |
|---|---|---|---|
| Shelf pine | `#183D35` on `#FFF9E8` (11.36:1) | `#26594D` on `#FFF9E8` (7.63:1) | Top Stories, Read Later, selected tags, primary actions |
| Shelf terracotta | `#97452E` on `#FFF9E8` (6.23:1) | `#A8523A` on `#FFF9E8` (5.08:1) | Contests, Favorites, website labels and errors |
| Shelf slate | `#334C5C` on `#FFF9E8` (8.57:1) | `#415F73` on `#FFF9E8` (6.42:1) | Top Tags, Activity |
| Shelf plum | `#4B3A56` on `#FFF9E8` (9.79:1) | `#6A4F75` on `#FFF9E8` (6.68:1) | Custom website Lists |
| Shelf olive | `#525937` on `#FFF9E8` | `#5D663E` on `#FFF9E8` | Authors |
| Removable filter | `#204A40` on `#E2E9DC` (8.00:1) | `#C4DDC2` on `#2B4135` (7.57:1) | Active filters with remove action |

Base text contrast remains 13.38:1 light and 13.47:1 dark for `ink` on `bg`; `mut` on `bg` is 5.93:1 light and 9.08:1 dark. Every chicklet pairs its own ink with its fill; never grey secondary text on a coloured chicklet.

## 3. Typography, spacing, shape, icons and motion

- **Type roles (all `sp`):** screen title Georgia 32–36sp, section heading Georgia 22–24sp, story title Georgia 19–20sp, body sans 14–15sp (line height 1.45–1.55), supporting sans 12–13sp, control/label sans 12–14sp semibold. Fields keep real labels; decorative uppercase kickers above headings are removed. Reader prose stays Georgia 20–21sp with 1.55 line height and a 560dp max measure on expanded widths.
- **Spacing:** 4/8/12/16/24/32 rhythm driven by `LocalDensityTokens` (Compact gutter 16dp, Spacious 20dp, section gap 12/20dp, row padding 8/14dp, grid gap 8/12dp). Replace hard-coded gutters in local screens.
- **Shape:** cards 14dp with 1dp `rule` outline; chicklets 12dp with a 3dp tactile lip and 2dp press depression; tags 9dp, outlined, flat (no lip) so filters stay quiet; inputs 12dp; primary/secondary buttons 10dp; dialogs use Material shape but themed colours.
- **Icons:** one consistent set: existing `LitIcons` plus Material `AutoMirrored` icons, 18–20dp in 48dp targets; no Unicode arrows or plus/minus glyphs for actions. Trailing chevrons use `AutoMirrored`. Website destinations use the globe icon with an explicit Website label; local items use device/book/download icons with an On this device label.
- **Touch:** every interactive element has a 48dp minimum target, including tags (48dp outer box around a 32–34dp keycap), segmented controls, sticky action buttons and icon buttons; at least 8dp between adjacent targets where space allows.
- **Motion:** restrained and Android-native: the existing small press depression (70–90ms), standard Compose content crossfade for loading/selected content, no looping or decorative animation. Motion is never the only state cue; selected tags also invert colour and expose selected semantics. Honor the system animation scale (`LocalMotionDurationScale` or Compose animation APIs) with instant cuts when animations are removed.

## 4. One tag system across Browse, Tags, Search, Details and Reader

Replace `TagChicklet`, `FlowChip`, `SelectableChip`, `TabChip` and one-off chips with one shared `TagChip` primitive with explicit variants:

| Variant | Visual | Semantics | Where |
|---|---|---|---|
| `Navigation` | Neutral outlined 9dp chip, leading `#`, ink text, 48dp target | `Role.Button`, label "Tag X, opens story search" | Browse Popular tags, Tags hub, Story details, Reader Story info sheet |
| `Selectable` | Neutral outlined when off; solid Shelf Pine with cream text when on; no chevron | `toggleable`/`selectable` with real `selected` state and `Role.Checkbox` (multi-select) or `Role.RadioButton` (single) | Advanced filters, Tags hub multi-select, Search sort/highlight chips |
| `Removable` | Soft pine tint, ink `act`, trailing close icon inside the same 48dp target | `Role.Button`, "Remove filter tag X"; separate clear-all control | Active search/filter chips |
| `Static` | Neutral outlined chip, non-interactive | No click role; read-only metadata | Story details metadata, counts |

In Reader prose, no tag chips are painted over or beside the text. Tags appear only in Story details or the Reader Story info sheet as neutral `Navigation` chips. Top trending tags on Browse may use the existing hot pine/terracotta chicklet treatment, but share dimensions, type and semantics with `TagChip`.

## 5. Component consolidation

- `HubChickletCard`: one tactile destination chicklet with tone, icon, title, subtitle, 48dp+ target, merged semantics (`title, subtitle, opens ...`). Add Account tones: Favorites terracotta, Read Later pine, Activity slate, Lists plum.
- `TagChip`: variants above, single 48dp hit policy and token colours.
- `AppButton`: primary, tonal, outlined, text and destructive variants with disabled semantics and 48dp minimum.
- `AppTextField`: shared tonal input with visible label, optional leading/trailing icon, 48dp minimum, IME action; replaces `TonalField`, `StorySearchField`, `AccountTextField` and ad hoc `BasicTextField` call sites.
- `AppTabs`: Material-backed or `selectable` tabs with `Role.Tab`, real selected state, 48dp height and horizontal scrolling; replaces `EditorialTabRow`, `AccountTabChip`, `SegmentedPeriodBar` and local tab rows. Keep underline tabs for content categories and segmented bar only for time periods.
- `AppRow`: one row/card row with leading icon container, title, subtitle, optional source badge, trailing AutoMirrored chevron, 56dp minimum, merged source/state label. Replaces `GroupedRow`, `WebsiteRow`, `MemberListRow`, `MemberToolRowItem` and duplicated local rows.
- `SourceBadge`: `Website` (globe, terracotta tint) vs `Local` (book/download, pine soft); every row or section that mixes website and device data must show one.
- `AppStateBlock`: loading / empty / error / challenge / disabled states with polite live region, retry CTA and `heading()` titles. Replaces duplicated loading text, `EmptyStateIllustration` variants and browser-error text.
- `BrowserLaunchFeedback`: single live-region error/retry component used by every browser handoff; capture the Boolean result at every call site.
- `ScreenTitle` and `SectionHeading`: semantic headings, no decorative kicker layer; replace `SectionKicker` usages where the heading already carries meaning.
- `ScrollableAlertDialog`: bounded, scrollable backup preview/confirmation dialogs for 200% font and landscape.

## 6. Screen-by-screen proposal

### Browse (FOCUS-BROWSE / NATIVE-GUEST)
Keep the wordmark, tonal search bar, 2x2 solid chicklet deck (Top Stories, Contests, Top Tags, Authors), Popular tags and alpha-grouped A-Z categories with real counts and colour spines. Use one `TagChip(Navigation)` style for Popular tags, remove the decorative `SectionKicker`, split the Search field and Filters control into sibling 48dp targets, allow categories to wrap at large text, use locale-aware alpha grouping and change the search hint to "Search stories". Bottom navigation gains real tab/selected semantics and `sp` labels.

### Search and Advanced Filters (STORY-SEARCH)
Keep one native story-only flow, tonal 48dp input, paired Tags/Author fields that stack/FlowRow at large text, wrapping filter chips and pinned Reset/Search bar with `imePadding()`. Use `TagChip(Selectable)` for sort/highlight flags and category multiselect with real checkbox/radio semantics, and `TagChip(Removable)` for active filters. Results keep server total vs local excluded/hidden/unsupported messaging; loading/empty/error states use `AppStateBlock`. Replace the non-virtualized category FlowRow in Advanced Filters with a lazy/chunked list.

### Story details (LOCAL-WORK)
One serif title, byline/meta with `tnum`, then `TagChip(Navigation)` rows with caption "Tags open story search". Primary Read/Resume + secondary Save offline button share `AppButton`. Grouped card with consistent rows: Author, Series, Reading list, Similar stories (Website badge). Local save vs offline copy copy stays explicit; no "available offline" claim without download.

### Reader (FOCUS-READ / LOCAL-READ)
Low-chrome top bar with 48dp back/bookmark/more targets and no decorative kicker. Georgia prose, 21sp/1.55, max measure, no colourful tag decoration in prose. Progress footer uses tabular numerals and clear page/chapter wording. Story info sheet uses neutral `TagChip(Navigation)` and a visible handle; no motion-only state cues. Reader palette rules stay independent from app appearance.

### Library, downloads, local tools (LOCAL-LIBRARY)
Downloads first with inline progress (determinate percentage when pages known, indeterminate otherwise) and a single merged semantic progress label. Empty state uses `AppStateBlock` with Browse CTA. Reading hub and Local tools use `AppRow` with `SourceBadge(Local)`; density tokens apply everywhere. Offline search moves to `Dispatchers.IO` with explicit Loading/Empty/Error/Results states; device list mutations show retryable errors; storage loading copy is "Reading storage figures…". Backup/restore dialogs scroll and preview every included/excluded/skipped count, including queue/presets/suggestions exclusions.

### Account guest (RECOVERY / NATIVE-GUEST)
Native Sign in form with a single clear heading, session-only notice (`App session only` badge for B), labelled 48dp fields, accessible password reveal, single submit and cancel. No decorative kicker; no Remember in SessionOnly. Secondary website links use named `BrowserDestination` rows with a Website badge and `BrowserLaunchFeedback`; never a generic Control Panel action.

### Account signed in
Use a compact 2x2 `HubChickletCard` deck only for the four primary member destinations: **Favorites** (terracotta), **Read Later** (pine), **Activity** (slate) and **Lists** (plum). Each includes an icon, title, source/scope subtitle and arrow, with merged semantics. Status row: green dot + "Signed in" + session-only note + visible Sign out. Website tools remain grouped `AppRow`s with Website badges, ordered below local information; no generic browser CTA. Empty states require a completed successful load; Current and Archive get separate scroll states; tabs use `AppTabs`; pending route copy uses friendly destination names.

### Signed-in collection (Favorites / Read Later / custom list)
Colour-coded collection header chicklet matching the destination tone, explicit Website/public/read-only metadata, shared `AppTextField` filter, `AppTabs`/segmented sort chips that respect allowed sorts, story rows with `On this device: Unread` local badge vs `Website list` badge, and an honest read-only footer. Keep source return context (section, list, query, sort, scroll) on Reader/Details Back.

## 7. Adaptivity, accessibility and states

- **Width classes:** compact width keeps the four-destination Material navigation bar; expanded width (landscape/multi-window >=600dp) uses a Material navigation rail with the same destinations and caps content at 640dp (Reader prose 560dp). Use a pure, testable width-class helper.
- **Large text:** no fixed-height text rows; use `heightIn(min = 48dp)`, `FlowRow` or Column switches for paired controls, two-line allowances for choice labels and scrollable dialogs. Icons and jackets account for font scale.
- **TalkBack:** real roles (`Role.Tab`, `Role.Button`, `Role.Checkbox`, `Role.RadioButton`), `selected`/`toggleable` state, `heading()` screen/section titles, merged source/state labels, polite live regions for loading/empty/error and announcements, and focus order matching visual order.
- **States:** every route defines loading, empty, error/retry, disabled, offline and challenge branches before visual polish; no empty message before a completed success; browser launch failures always visible and retryable.
- **Contrast:** palette roles above; no raw hex outside `Theme.kt` / cover/reader palettes; add contrast tests for new chicklet tones.
- **Distinguish ownership:** Website badge + globe + "Opens literotica.com" for browser/site data; Local badge + device/book/download icon for device data; never mix them without labels.

## 8. Approval requested

The owner's 0.4.1 assignment explicitly directed implementation of this direction ("Tactile shelf, quiet page", colourful signed-in Account destination chicklets, unified tags, consistent typography, restrained motion). **0.4.1 implements:**

1. Tactile shelf, quiet page direction and the four Account destination tones (Favorites terracotta, Read Later pine, Activity slate, Lists plum) as a compact 2x2 signed-in Account dashboard.
2. Unified `TagChip` variants (navigation, selectable, removable, static) in Browse/Tags/Search/Story details/Reader info.
3. `AppType` editorial roles, shared `SectionHeading`/`FieldLabel`/`AppButton`/`SourceBadge` primitives, removal of decorative uppercase `SectionKicker` eyebrows, and motion gated by `rememberMotionEnabled()` (system animator scale).
4. Accessibility/semantics, 48dp touch targets, density gutters, live regions, large-text wrapping and a bounded cover-parameter cache.

**Still awaiting explicit owner sign-off before promotion:** the binding `docs/design/UI-BASELINE.md` paired references remain unchanged. 0.4.2 implements the expanded-width navigation rail at >=600dp (content cap 640dp, Reader prose 560dp, pure `AdaptiveLayout` helper) and restores the deeper Details stack after a tag search; rendered light/dark, 200% font, landscape and TalkBack checks remain device-open, and the mockup sheets are drafts, not device captures. Independent technical and testing work continues without baseline promotion.

# Native public Focus target

**Gated live-data design.** The guest UI is native and fixture-backed until a permitted public source is verified.

- Browse: one unpinned category list plus the shared **Search stories** shortcut. Category rows open their feeds.
- Search: use [Native Story Search](NATIVE-STORY-SEARCH.md) for current design, complete advanced-field verification, native results, sorting, pagination, and Reader return state.
- Read: attributed, ordered and complete native content. Keep page controls and a way to show reading controls without a persistent address bar.
- Unsupported, denied and unavailable routes stay native with Retry. Only confirmed verification can expose a browser action. No synthetic live results.

Select FOCUS-BROWSE, FOCUS-SEARCH and FOCUS-READ in the [canonical UI baseline](UI-BASELINE.md). Native integration remains gated in the [backlog](../delivery/BACKLOG.md).

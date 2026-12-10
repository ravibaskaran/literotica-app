# UI goals

Give reading space priority. Keep guest navigation native and show status only when it affects what the reader can do.

| Surface | Primary behavior |
|---|---|
| Browse | Target: one A–Z category list, no pins or category-name filter. **Search stories** opens the same native Search as the bottom tab. Category rows open their feeds. |
| Search | Target: native Literotica story results and all verified advanced story controls. Results open Reader and Back restores state. Keep fixtures explicit until a live source is verified. See [Story Search](NATIVE-STORY-SEARCH.md). |
| Account | **Open control panel in browser**. No signed-in badge, local login fields or account counts. |
| Reader and Library | Library opens on Downloads. Keep lists and history secondary. No duplicate offline Library button. |
| Future live guest states | Add verified content only. Keep ordinary failures native; reserve a browser action for confirmed verification. See [guest recovery](LIVE-FIRST-OFFLINE-FLOW.md). |

Use a minimum 48 dp primary touch target, readable large text and names for screen readers. A missing browser gets a clear in-app message. No persistent URL field or browser toolbar in LitApp. Select all visual references from the [canonical UI baseline](UI-BASELINE.md).

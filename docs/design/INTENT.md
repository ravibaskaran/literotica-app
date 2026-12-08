# Product intent

Build a responsive, unofficial Android reader for the Literotica catalogue. A reader should be able to find a work, decide whether to read it, return to the same sentence after an interruption, and use their real Literotica membership when they want to manage their online activity.

## Product decisions

- The canonical work title is the cover. A deterministic on-device renderer draws a typeset jacket from title and stable identity. Ordinary stories, poems and recordings have a recognizable visual identity without any image service.
- An illustrated work may display an eligible image attached to that very work. The design includes both the positive path and the missing-image path. The supplied attachments are account-interface screenshots. The positive example uses a fictional geometric map as a stand-in.
- The entire native app supports System, Light and Dark. The reader inherits the app theme unless the reader chooses an explicit page palette.
- Guest reading is first-class. Local downloads, bookmarks, notes, private lists and history work independently of the browser session.
- The Account tab covers the destinations in the supplied signed-in menu. First-party credentials, personal information, account changes, votes and publishing submissions are entered or confirmed on Literotica in the user’s browser. The app can launch the official site from within the Android experience.
- If Literotica asks for verification, the reader can complete the real site-provided prompt manually and continue in that same browser. Going Back returns to their original app screen.
- Design towards sub-16 ms reader frames at 60 Hz. Measure frame duration, missed deadlines and memory on representative physical devices before making a performance claim.

## Five journeys that define success

1. Discover a new story with no cover image. Identify it again by its title and repeatable jacket in search, detail, history and offline library.
2. Set Dark in app preferences. Browse, search, open a dialog, read, visit Account and cold-start the app with a consistent palette. Changing the device theme in System mode updates native screens in place.
3. Open an illustrated work offline. Read its saved text immediately. A saved eligible image appears when available. Otherwise the title jacket and preserved image dimensions keep the layout stable.
4. Use Account → My Favorites to manage a public online list. Choose Save on device to record a private local item instead. Each action names its destination and ownership before the tap.
5. Reach a restricted story, choose Open browser to verify, and complete the site’s check by hand. Stay on that page to read or manage the account. A blocked native retry still gives access to an existing offline copy.

## Scope

Catalogue discovery includes categories, tags, lists, awards, authors, series, search and filters supported by verified page contracts. Reading covers prose, poetry, supported audio, typography, content navigation and saved positions. Membership covers the complete supplied menu plus documented common actions, with an expandable official control-panel destination for account-specific or future features. Account-only data and sign-in never become prerequisites for reading a complete local download.

The handoff proposes mobile experiences and implementation boundaries. Signed-in operations were researched through official documentation and the two supplied screenshots. No private account was opened, changed or authenticated during this revision.

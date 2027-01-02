# LitApp

**An unofficial Android reader for Literotica, for adults (18+).** Browse as a guest, settle into a story and come back to the passage where you stopped. LitApp is not affiliated with Literotica or LitXDB.

[Source on GitLab](https://gitlab.com/zephyrxircon/literotica-app) · [Report an issue](https://github.com/ravibaskaran/literotica-app/issues) · [Release status](docs/delivery/READINESS.md)

## What you can do

- **Discover stories.** Browse categories or search by author or tag. Open story information to preview tags and details.
- **Read your way.** Switch between scrolling and pages. Adjust type, spacing and colours, find text, bookmark a passage or jump between chapters.
- **Keep a local Library.** Organise lists and a reading queue. Download eligible single-page stories for offline reading. Multi-page stories need a connection.
- **Listen on your device.** Narration needs a downloaded Google voice with Google set as the default speech engine. Reading does not require speech services.
- **Sign in if you want to.** Read Favourites, Read Later, supported lists and Activity. Account changes happen on the website. Signing out leaves your local Library in place.

## Privacy and control

Literotica is the default search provider. LitXDB is optional. Its 18+ confirmation stays on the device. **Selecting LitXDB or confirming it from Search can send the current valid, nonempty query immediately.** Use Search to submit subsequent queries. LitApp does not share Literotica credentials with LitXDB.

LitApp does not save your password. If you opt to stay signed in, it stores session information using Android encryption and checks the session again on restart. Expired sessions require a new sign-in.

Backups include reading progress, history, bookmarks and local lists. A v2 backup can include downloaded text only with explicit export permission for that story and revision. Downloading alone does not grant permission. Protect backup files as private reading data.

## Availability

LitApp is in testing, not a general release. The current candidate targets **Android 8.0 or newer on ARM64**. Source on main may include changes not present in the candidate. F-Droid and similar repositories are planned distribution options, not confirmed listings.

## Building and contributing

Start with the [Linux CI workflow](.github/workflows/host-ci.yml) or [Windows toolchain notes](docs/delivery/TOOLCHAIN.md). The Android interface uses Kotlin and Jetpack Compose. Build the Rust core for `aarch64-linux-android` and stage the native library before assembling the Android app. The workflow shows the pinned tools and checks.

GitLab mirrors [GitHub upstream](https://github.com/ravibaskaran/literotica-app). Please report problems upstream with your app version, Android version and brief steps to reproduce. Leave out credentials, private reading history and personal screenshots.

## Licence

The LitApp application code is available under your choice of the [MIT licence](LICENSE-MIT) or [Apache License 2.0](LICENSE-APACHE-2.0) (`MIT OR Apache-2.0`). Third-party libraries, assets, trademarks, stories and other third-party content remain subject to their own terms. These licences grant no rights to redistribute third-party stories.

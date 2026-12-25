# AUGH!

[![circus](https://build.brkn.lol/badge/augh.svg)](https://build.brkn.lol/badge/augh)

<p align="center">
  <img src="app/src/main/res/drawable-nodpi/augh_icon.png" alt="AUGH! icon" width="160">
</p>

<p align="center"><strong>Make a sign. Make it loud. Make it extremely unnecessary.</strong></p>

AUGH! (pronunciation: [ɑːhhhh](https://youtu.be/99tzO1y3PGo)) is a colorful Android sign maker
for custom full-screen text. Your signs pile up on the home page: tap one to hold it up, or tap
its pencil and type straight onto it.

## Features

- Any number of saved signs, each a stripe of its own colours. Search, reorder, duplicate, and
  delete them with undo.
- The sign is the editor: words grow and stretch until they fill it, whatever you type.
- Turn the phone sideways to show the sign, and back to go on editing. "Show it" does the same when
  rotation is locked.
- As many pages as a sign needs, each with its own look. Add, duplicate, delete with undo, and
  reorder them by dragging or from a menu.
- Colour pairs that read well from a distance, or any mix of text and background colour.
- Modern, display, editorial, and mono letters, at the top, in the middle, or at the bottom.
- Still, scrolling, blinking, flashing, and inverting signs, and an opt-in full strobe.
- Optional PowerPoint-era page transitions: fade, wipe, blinds, checkerboard, and spin.
- Optional tap actions: invert, flash, beep, or go to the next page.
- Works offline, follows Android's dark theme, and stays still when animations are turned off.
- Optional, redacted crash reports controlled from Settings.

## Automation intents

Other Android apps can launch or control AUGH! through the exported `MainActivity`. The action
names are also available as `AughIntents` when depending on the app's source/API constants.

- `dev.pschmitt.augh.action.PRESENT` starts full-screen Present mode. Pass `EXTRA_TEXT` or
  `EXTRA_PAGES`, plus optional styling extras such as `EXTRA_FOREGROUND`, `EXTRA_BACKGROUND`,
  `EXTRA_FONT`, `EXTRA_ANIMATION`, `EXTRA_SPEED`, `EXTRA_BLINK_INTENSITY`, `EXTRA_TRANSITION`,
  `EXTRA_TAP_ACTION`, and `EXTRA_KEEP_SCREEN_AWAKE`.
  The presentation is shown as is and is not saved: the signs made in the app stay as they were.
  What the intent leaves out comes from the sign last edited or shown.
- `dev.pschmitt.augh.action.NEXT_PAGE` and `PREVIOUS_PAGE` switch presentation pages.
- `dev.pschmitt.augh.action.TRIGGER_ACTION` performs the configured tap action as if the
  presentation had been tapped.

`EXTRA_PAGES` accepts either a `StringArrayList` or a `String[]`; `EXTRA_TEXT` also accepts the
standard `android.intent.extra.TEXT`. Enum styling values use their names, for example `RED`,
`CREAM`, `SANS`, `BLINK`, `FADE`, or `NEXT_PAGE`. Speed and blink intensity are floats from
`0.0` to `4.0` (with high-intensity mode required above `1.0`), and keep-screen-awake is a boolean. A simple shell example:

```sh
adb shell am start -n dev.pschmitt.augh/.MainActivity \
  -a dev.pschmitt.augh.action.PRESENT \
  --es dev.pschmitt.augh.extra.TEXT "PLEASE WAIT" \
  --es dev.pschmitt.augh.extra.FOREGROUND RED
adb shell am start -n dev.pschmitt.augh/.MainActivity \
  -a dev.pschmitt.augh.action.NEXT_PAGE
```

## Screenshots

<p>
  <img src="docs/images/home.png" alt="AUGH! home page with signs as full-width stripes" width="24%">
  <img src="docs/images/editor.png" alt="AUGH! editor with the sign above its pages and colours" width="24%">
  <img src="docs/images/present.png" alt="AUGH! sign shown in landscape" width="48%">
</p>

## Install

Not published on Google Play or F-Droid yet. Install and auto-update via Obtainium, or download
an APK directly from the [releases page](https://github.com/pschmitt/augh/releases).

[<img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" alt="Get it on Obtainium" height="60">][obtainium-link]

The badge follows the rolling `latest` prerelease and selects the non-debug release APK.

[obtainium-link]: https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22dev.pschmitt.augh%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fpschmitt%2Faugh%22%2C%22author%22%3A%22pschmitt%22%2C%22name%22%3A%22augh%22%2C%22preferredApkIndex%22%3A0%2C%22additionalSettings%22%3A%22%7B%5C%22includePrereleases%5C%22%3Atrue%2C%5C%22fallbackToOlderReleases%5C%22%3Atrue%2C%5C%22apkFilterRegEx%5C%22%3A%5C%22augh-.%2A-release%5C%5C%5C%5C.apk%24%5C%22%2C%5C%22invertAPKFilter%5C%22%3Afalse%2C%5C%22autoApkFilterByArch%5C%22%3Atrue%2C%5C%22trackOnly%5C%22%3Afalse%7D%22%7D

Managing apps declaratively with [declaroid](https://github.com/pschmitt/declaroid) instead? Add:

```yaml
- name: "AUGH!"
  pkg: dev.pschmitt.augh
  store: github
  repo: pschmitt/augh
```

### Google Play publishing

The `Play Store` workflow publishes signed Android App Bundles to the internal-testing track when
a semantic-version tag such as `1.0.0` is pushed. The version code counts commits
(`scripts/version-code.sh`), as in every other build, so each later commit has a higher one.

Before the first tag, complete the one-time setup:

1. In Google Cloud, create a project, enable the Google Play Developer API, and create a service
   account.
2. In Play Console, grant that service account access to AUGH! with permission to release to
   testing tracks, then download its JSON key.
3. Create a persistent upload keystore, enroll in Play App Signing during the first release, and
   keep the keystore safe. The same upload key must be used for every CI bundle.
4. Add these GitHub repository secrets: `PLAY_SERVICE_ACCOUNT_JSON`, `CI_KEYSTORE_BASE64`,
   `CI_KEYSTORE_PASSWORD`, `CI_KEY_ALIAS`, and `CI_KEY_PASSWORD`.
5. Finish the Play Console app content, store listing, declarations, and internal-testers setup.

The workflow currently targets internal testing; promote it to production only after the first
internal release has been tested and Play Console requirements are complete.

Privacy policy: [PRIVACY.md](https://github.com/pschmitt/augh/blob/main/PRIVACY.md).

## Development

Gradle builds intentionally run on `$ANDROID_REMOTE_HOST` or `$ANDROID_REMOTE_HOST`, not on the local workstation:

```sh
just check
just build
just deploy-all
```

`just deploy-all` fetches the remote debug APK and installs it on the fleet's test devices,
resolved through [adbhub](https://github.com/pschmitt/adbhub) (`just deploy DEV` targets one).
The debug application id is `dev.pschmitt.augh.debug`.

See [AGENTS.md](AGENTS.md) for repository conventions and [TODO.md](TODO.md) for the running
backlog. This project is licensed under [GPL-3.0](LICENSE). The bundled [Archivo][archivo] typeface is
licensed under the [SIL Open Font License 1.1](app/src/main/assets/licenses/Archivo-OFL.txt); its
[line metrics are modified](app/src/main/assets/licenses/README.txt).

[archivo]: https://github.com/Omnibus-Type/Archivo

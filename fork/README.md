# Partita: what the fork changes

Partita is a fork of [Tempus](https://github.com/eddyizm/tempus) (GPL-3.0), a Subsonic client for Android.
It adds a Library screen built for large collections, genre families, and a larger mini player tinted from
the cover. Everything else is Tempus, built as its `degoogled` flavor (no Google Cast, no Google services).

Base: the Tempus release named by `versionName` in `defaultConfig` of `app/build.gradle`.

## Where the fork lives

All fork changes stay in these paths. Edits to upstream code files carry a `Partita` comment, so upstream
releases merge with few conflicts.

| Path | Role |
|---|---|
| `app/build.gradle` | Application id `io.github.tdebuilt.partita`, numbering from `fork/version.properties`, `degoogled` flavor only, one universal APK, signing key, `forkBrand` resources, `ForkStringsTask` |
| `app/src/main/AndroidManifest.xml` | Launcher label `@string/fork_app_name` (one line) |
| `app/src/main/java/com/eddyizm/tempus/fork/` | Library screen (`library/`), cover tint of the mini player (`CoverTint.kt`) |
| `app/src/fork/res/` | Name, layouts, menu, icons and strings (English, French) of the fork |
| `app/src/forkBrand/res/` | Partita icon: launcher (foreground, background, monochrome themed icon), splash, toolbar and About logo. Added to the `release` and `debug` build types, whose resources win over the `degoogled` flavor's own, left untouched |
| `ForkStringsTask` (`app/build.gradle`) | Rewrites "Tempus" to "Partita" in upstream strings (About, widget, crash screen...), every language, into `build/generated/forkStrings/res`. Upstream string files stay untouched. Technical names in code keep "Tempus" (Subsonic client name, local network service name, User-Agent), so servers and other Tempus devices still recognise the client |
| `app/src/test/java/com/eddyizm/tempus/fork/` | Tests of sorts, columns, A–Z index, genre families and merge, tint contrast |
| `app/src/main/res/navigation/nav_graph.xml` | `libraryFragment` points to `ForkLibraryFragment` (one line) |
| `player_header_bottom_sheet.xml`, `PlayerBottomSheetFragment.java` | Mini player: 56 dp cover, previous button, large round play button; calls `CoverTint` |
| `MainActivity.java`, `res/values/dimens.xml` | Mini player height 72 dp instead of 56 |
| `Preferences.kt`, `global_preferences.xml` | Tile size L (3) by default instead of XL |
| `SongRepository.java` (`getSongsByGenres`) | Tracks of a genre's spelling variants add up without duplicates (merged genres); each answer used to replace the previous one |
| `fork/version.properties` | Partita version, applied over upstream numbering |

The application id changes, the `namespace` does not (`com.eddyizm.tempus`, `R` class): upstream code stays
untouched, and Partita installs next to Tempus.

Upstream's GitHub update check only runs in the `tempus` flavor, which the fork does not build: Partita
never calls the GitHub API.

Removed from upstream: GitHub workflows and issue templates, `CONTRIBUTING.md`, `AGENTS.md`, `_config.yml`,
`USAGE.md` and its screenshots (`mockup/`), the Tempus store listing and changelogs (`fastlane/metadata`,
replaced by Partita's). When an upstream merge touches them, keep them deleted.

## Version numbers

The `versionCode` and `versionName` lines of `defaultConfig` stay Tempus's, so each upstream release changes
them without conflict. The `degoogled` flavor replaces them with `fork/version.properties`; About shows the
Tempus base read from those upstream lines. `code` only ever goes up. A name with a suffix (`1.0.0-rc6`) is
published as a pre-release.

## Upstream releases

- `upstream` remote: `eddyizm/tempus`, read only. No pull requests to upstream: the fork changes
  Tempus's behaviour directly.
- `main`: upstream's history, then the fork.
- Taking an upstream release in: merge its tag into `main` on a work branch, resolve conflicts (keep the
  removed files deleted), raise `fork/version.properties` (a release candidate goes up one rank, a stable
  release opens the next minor in `rc1`), run the tests and the release build, then merge into `main` and
  release.

## Build

```bash
echo "sdk.dir=$HOME/Android/Sdk" > local.properties
./gradlew testDegoogledDebugUnitTest
./gradlew assembleRelease      # app/build/outputs/apk/release/app-release.apk
```

A release build is signed with `keystore.properties` at the repository root (see
`keystore.properties_sample`), otherwise `~/.android/partita-release.properties`. Without either the
release APK is unsigned.

## Store screenshots

Rendered without a phone, with the invented library of `FakeSubsonicServer`, into `fastlane/metadata`:
`./gradlew testDegoogledDebugUnitTest -Pscreenshots --tests '*StoreScreenshots*'`.

## F-Droid

Not submitted yet. The draft recipe, [`fdroid/io.github.tdebuilt.partita.yml`](fdroid/io.github.tdebuilt.partita.yml),
is the one of Tempus with Partita's names. F-Droid refuses the prebuilt
`libs/lib-decoder-ffmpeg-release.aar`: the recipe deletes `libs/` and builds the library from the FFmpeg and
Media3 sources first. Checked on 2026-12-13 by running its steps on `v1.0.0`: the native libraries are
identical to those of `libs/`, and the content of the APK to that of the released one. Keep the FFmpeg commit, the
Media3 version and the NDK in step with upstream's recipe at each upstream merge.

## Before a Play Store release

- Privacy policy: [`PRIVACY_POLICY.md`](../PRIVACY_POLICY.md).
- Permission declarations: `FOREGROUND_SERVICE_MEDIA_PLAYBACK` (playback), `FOREGROUND_SERVICE_DATA_SYNC`
  (downloads), `FOREGROUND_SERVICE_CONNECTED_DEVICE`, `NEARBY_WIFI_DEVICES` and `ACCESS_LOCAL_NETWORK`
  (remote playback on the local network).
- `usesCleartextTraffic` is on, inherited from upstream: many self-hosted servers answer in plain HTTP on
  the local network. Explain it in the review, or limit it with a network security config.
- Feature graphic of Partita (upstream's was removed with its listing).
- Play App Signing re-signs with Google's key: Play builds and builds signed here do not update each other.

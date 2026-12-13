# Partita

[![Latest release](https://img.shields.io/github/v/release/tdebuilt/partita)](https://github.com/tdebuilt/partita/releases/latest)
[![License: GPL-3.0](https://img.shields.io/github/license/tdebuilt/partita)](LICENSE)

A music player for Android that plays your own library from a Subsonic-compatible server: Navidrome,
Gonic, LMS, Nextcloud Music, Ampache, Airsonic Advanced and more. Partita is a fork of
[Tempus](https://github.com/eddyizm/tempus) and keeps all of it: streaming and downloads, playlists,
gapless playback, ReplayGain, podcasts, internet radio, instant mix, transcoding, scrobbling, equalizer,
widget, remote playback on another device of the local network, many languages. No Google services, no
ads, no tracking.

What Partita changes:

- **A Library screen built for big collections**: albums, artists, playlists and genres as tabs, sorts
  (A–Z, added, played, most played, year, artist, random), grid or list, and an A–Z index on the side.
- **Genres grouped into families** (rock, jazz, electronic...), with sub-genres underneath; spellings of one
  genre ("Synth-Pop", "Synthpop") are merged into one tile that plays all their tracks.
- **A larger mini player**: bigger cover, a previous button and a large round play button, tinted from
  the cover of the current track.

<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" alt="Albums" width="180">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" alt="Genres by family" width="180">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" alt="Artists" width="180">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" alt="An album" width="180">
</p>

## Install

Partita needs Android 7.0 or later. It is not on Google Play or F-Droid: it is distributed as an APK in
this repository's [releases](https://github.com/tdebuilt/partita/releases).

### With Obtainium (recommended, automatic updates)

[<img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" alt="Get it on Obtainium" height="54">](https://apps.obtainium.imranr.dev/redirect.html?r=obtainium://add/https://github.com/tdebuilt/partita)

1. Install [Obtainium](https://github.com/ImranR98/Obtainium).
2. Tap the badge above on your phone, or in Obtainium tap **Add app** and paste
   `https://github.com/tdebuilt/partita`.
3. Tap **Install**. Obtainium then checks for new releases and offers updates.

To also receive release candidates (versions like `1.1.0-rc1`), turn on **Include prereleases** in the
app's settings in Obtainium.

### By hand

1. Open the [latest release](https://github.com/tdebuilt/partita/releases/latest) on your phone and
   download `partita-<version>.apk`.
2. Open the file. Android asks once to allow installs from your browser or file manager: allow it, then
   tap **Install**.
3. For an update, install the newer APK the same way: your servers and settings are kept.

### Check the APK (optional)

Every release is signed with the same key. Its SHA-256 certificate fingerprint is:

```
E8:C8:22:8B:14:54:02:71:F7:8C:04:F3:DD:7A:E9:E8:63:A9:24:64:84:F8:7B:3C:FE:8B:F9:C6:E8:1D:77:0C
```

`apksigner verify --print-certs partita-<version>.apk` prints it, and Obtainium or AppVerifier can compare
it. Android refuses an update signed with another key.

## First steps

1. Open Partita and add your server: its address (for example `https://music.example.com`), your user
   name and password. Partita talks to that server only.
2. Allow **notifications** when asked: Android needs them for the playback controls.
3. Open **Library** to browse; the sort chips and the grid or list switch are at the top.

For everything else (playlists, downloads, radio, podcasts, Android Auto), upstream's
[usage guide](https://github.com/eddyizm/tempus/blob/main/USAGE.md) applies to Partita.

Partita installs next to Tempus and does not share its data. Tempus can export its settings (Settings →
Backups) and Partita can import them; server logins are not in the export, add your server again.

## Privacy

Partita connects only to the servers you add, to the radio streams and podcast feeds you add, and to
other Partita or Tempus devices on your local network when you use remote playback. It
collects nothing, has no account of its own, no ads and no tracking. See [`PRIVACY_POLICY.md`](PRIVACY_POLICY.md).

## Build from source

See [`fork/README.md`](fork/README.md): what the fork changes, build, signing and upstream releases.

## License and credits

GPL-3.0, see [`LICENSE`](LICENSE). Partita is a fork of [Tempus](https://github.com/eddyizm/tempus) by
eddyizm, itself a fork of [Tempo](https://github.com/CappielloAntonio/tempo) by CappielloAntonio. Partita
changes © 2026 tdelix. Partita is not affiliated with the Tempus or Tempo projects.

More from the same author: [github.com/tdebuilt](https://github.com/tdebuilt).

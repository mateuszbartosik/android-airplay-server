# AirPlay Receiver, TV edition

A fork of [jqssun/android-airplay-server](https://github.com/jqssun/android-airplay-server) with a
remote-first interface for Google TV / Android TV, styled after tvOS. The AirPlay engine
(UxPlay, decoders, audio) is unchanged.

What is different on TV:

- A quiet home screen: a landscape photo from Unsplash that changes every 15 seconds, the
  receiver name and its status. Settings and power sit small in the top-right corner, and
  nothing is highlighted until the remote is touched.
- Mirroring goes straight to full screen; a small capsule names the sending device for a few
  seconds and comes back when any remote key is pressed.
- AirPlay video (the AirPlay button inside an app) gets an Apple TV style player: OK pauses,
  left and right jump 10 seconds, down reaches playback speed and picture size.
- Music gets a "Now Playing" screen with a slowly drifting background made from the cover.
  The artwork can turn into a spinning record in nine pressings (black, cover colour, clear,
  marble, splatter, liquid, half and half, three colours, picture disc), coloured from the cover.
- When a session that opened the app ends, the TV goes back to the app that was on before.
- Receiver names are kept to plain letters, since iPhones hide names with letters like ą or ł.
- Updates itself from the latest GitHub release (Settings > Updates, or the pill on the home
  screen when a new build is out).
- AirPlay PIN shown in a large dialog readable from the sofa.
- Settings and diagnostics in a two-pane layout; text settings are edited in a dialog so the
  keyboard does not pop up while scrolling.
- Polish translation of the whole app.

Phones and tablets keep the original interface.

## Install

Every push to the `tvos` branch builds a signed APK and publishes it as the latest release:

    https://github.com/<owner>/android-airplay-server/releases/latest/download/airplay-tv.apk

Repository secrets used by the build:

- `TV_SIGNING_PASSWORD` decrypts `signing/tv.jks.enc`, the release keystore, so every build
  carries the same signature and updates install over each other. Without it the build signs
  with a temporary key.
- `UNSPLASH_ACCESS_KEY` (optional) is the Access Key of an Unsplash app, for the home screen
  photos. Without it the home screen shows slowly moving colour fields instead.

## Credits

- [UxPlay](https://github.com/FDH2/UxPlay) for the AirPlay protocol (GPL-3.0)
- [jqssun/android-airplay-server](https://github.com/jqssun/android-airplay-server) for the Android receiver (GPL-3.0)
- [Inter](https://github.com/rsms/inter) typeface by The Inter Project Authors (SIL Open Font License 1.1)
- Home screen photos from [Unsplash](https://unsplash.com), credited on screen

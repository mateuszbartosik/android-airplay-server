# AirPlay Receiver, TV edition

A fork of [jqssun/android-airplay-server](https://github.com/jqssun/android-airplay-server) with a
remote-first interface for Google TV / Android TV, styled after tvOS. The AirPlay engine
(UxPlay, decoders, audio) is unchanged.

What is different on TV:

- Full-screen home with the receiver name, live status, IP address and the three steps to
  connect from an iPhone (Control Center > Screen Mirroring > pick the TV).
- Mirroring goes straight to full screen; a small capsule shows the source and resolution
  for a few seconds and comes back when any remote key is pressed.
- Music gets a "Now Playing" screen with blurred artwork, progress and transport controls; the artwork can switch to a spinning vinyl record.
- AirPlay PIN shown in a large dialog readable from the sofa.
- Settings and diagnostics in a two-pane layout; text settings are edited in a dialog so the
  keyboard does not pop up while scrolling.
- Slowly drifting ambient background.
- The receiver uses the TV's own device name on first launch.
- Polish translation of the whole app.

Phones and tablets keep the original interface.

## Install

Every push to the `tvos` branch builds a signed APK and publishes it as the latest release:

    https://github.com/<owner>/android-airplay-server/releases/latest/download/airplay-tv.apk

The APK is signed with a key that the workflow generates once and keeps in the Actions
cache. For a key that never changes, add two repository secrets: `TV_SIGNING_KEY` (the
keystore as base64, alias `tv`) and `TV_SIGNING_PASSWORD`.

## Credits

- [UxPlay](https://github.com/FDH2/UxPlay) for the AirPlay protocol (GPL-3.0)
- [jqssun/android-airplay-server](https://github.com/jqssun/android-airplay-server) for the Android receiver (GPL-3.0)
- [Inter](https://github.com/rsms/inter) typeface by The Inter Project Authors (SIL Open Font License 1.1)

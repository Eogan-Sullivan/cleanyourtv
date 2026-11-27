# Personal Sony launcher

This is a private fork for the Sony BRAVIA VH22. It updates the original
`com.gathin.tvhome` package with the existing signing key, rather than installing a
second launcher. The original checkout and the exact APK pulled from the TV are kept
separately. Do not commit the contents of `../launcher-recovery/`, `../../backup/`,
or screenshots: they can contain keys and private device information.

Home uses the generated coastal artwork and shows local, Dublin and Chicago time. The
five pinned apps and the existing Sony remote mappings remain in `app/src/main/res/values/config.xml`.
The Music overlay appears when Spotify has an active playing session; Up from the dock
reaches its controls and Up again reaches the header. It needs notification access for
`Spotify controls`, which lets Android expose media sessions. Turn that access off in
TV settings if it is no longer wanted. The overlay is hidden during app-grid browsing.

Wi-Fi QR contains the currently configured network's connection details and is shown
only when selected. The details are encrypted with a key held by Android Keystore on the
TV, and the TV's current network name must match before the QR is displayed. If the
network name or password changes, the QR needs updating; a password change with the same
network name cannot be detected automatically. Sharing this code gives access to the
same network as the TV. The one-time setup obtained the network details from the user's
computer, without placing them in this repository. Never share screenshots of the QR.

The Smart home tile opens Google TV's built-in Home panel on the Sony. It uses
the household already connected to the TV through Google Home. Use the remote's
Settings button and its Home panel tile if the direct shortcut is unavailable.

The direct Google Home Android SDK experiment stopped before OAuth consent on the
BRAVIA VH22. Play services 26.44.32 reported `Home.Permissions.API` as
`API_UNAVAILABLE` even though the signed APK matched the Android OAuth registration.
The exact launcher APK from before the experiment is saved at
`work/launcher-recovery/personal-before-google-home.apk` in the parent checkout.

## Continue Watching

From Home, select the **Continue Watching** play icon, choose **Enable shared list**,
and allow Android's TV Listings permission. Netflix and Disney+ each have their own
title list populated by Android Watch Next. Press Left from a title to reach its service
icon. The panel remembers your place for each service until you close it. Move up or down
to preview artwork and press OK to open the selected title in its streaming app. The list is shared
across the TV, so anyone using the launcher can see it while it is enabled. Select
the gear in the panel and confirm **Turn off** to stop reading the list.

TMDB poster matching is configured by the TV administrator. Save the API Read
Access Token in the ignored `tmdb-read-token.local` file and stream it into the
launcher’s private credential file over authorized ADB. The credential is kept
out of the APK. This sends Disney+ movie and series names to TMDB while the panel
is open. The launcher uses Disney+ artwork when a TMDB poster is unavailable.

```sh
adb shell -T 'content write --uri content://com.gathin.tvhome.tmdb/token' < tmdb-read-token.local
adb shell 'content query --uri content://com.gathin.tvhome.tmdb/status'
```

Write an empty stream to the same URI to clear the TV's credential.

Hold OK on the launcher’s Settings button and select **Credits** for TMDB attribution.
The TMDB logo is by Travis Bell. It is included as a PNG rendering of the
[TMDB logo on Wikimedia Commons](https://commons.wikimedia.org/wiki/File:Tmdb.new.logo.svg)
under [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/).

## Build

The existing `cleanyourtv-android-build` Docker image contains JDK 17 and Android SDK 34;
`cleanyourtv-gradle` is its Gradle cache and signing-key volume. From this directory:

```sh
docker run --rm --network none -v cleanyourtv-gradle:/gradle -v "$PWD":/workspace -w /workspace cleanyourtv-android-build:latest ./gradlew --offline --no-daemon :app:testReleaseUnitTest :app:lintRelease :app:assembleRelease :weather:lintRelease :weather:assembleRelease
```

The release APK is `app/build/outputs/apk/release/app-release.apk`. Keep the original
signing key backup private. Verify the signing certificate matches the installed APK
before any future update. The upstream `build-and-install` scripts were copied as source
history; do not use them for this personal build because they assume the upstream layout
and Home handover. Follow the TV safety instructions in the parent checkout.

## Restore the original launcher APK

The exact original APK is in the parent checkout at
`work/launcher-recovery/installed-original.apk`. It was compared byte-for-byte with the
local release build before the update. With ADB temporarily enabled and the TV reachable,
run from the parent checkout (substitute the TV's address locally):

```sh
TV_HOST=<tv ip> tools/venv/bin/python tools/b64push.py work/launcher-recovery/installed-original.apk /data/local/tmp/original-launcher.apk
TV_HOST=<tv ip> tools/venv/bin/python tools/tv.py 'pm install -r /data/local/tmp/original-launcher.apk'
TV_HOST=<tv ip> tools/venv/bin/python tools/tv.py 'am start -n com.gathin.tvhome/.MainActivity'
TV_HOST=<tv ip> tools/venv/bin/python tools/tv.py --screenshot shots/restore-check.png
```

Confirm the previous launcher appears and physically test its remote buttons. During the
rollback test Google TV appeared first, so the direct start above was needed. After any
reinstall, check that `HomeKeyService` remains enabled and bound; Android may clear it. Do not
force-stop the launcher to check remote helpers: that disables those helpers. Follow the
parent `PROMPT.md` to close Wireless debugging, Network/ADB debugging and USB debugging,
revoke authorizations, and verify closed ports after the session. The original signing
key copy is `work/launcher-recovery/debug.keystore`, readable only by the local owner.

## Weather

Weather for Whitechurch, County Cork, and Chicago comes from Open-Meteo. A separate
TV package (`tv.cleanyour.weather`) handles the weather requests. The component fetches on request, caches for 30 minutes, and can show
a recent cached reading if offline. Home requests a refresh only while visible.

Future location selection and streaming investigations are recorded in `TODO.md`.

## Screensaver

The selected personal screensaver shows the cliff image, clock, weather and active
Spotify track with a playback progress bar. It has no controls; any remote key wakes
the TV. Its information moves slightly on the left to reduce burn-in. The previous
Sony screensaver setting was saved in the parent checkout at
`work/launcher-recovery/screensaver-settings-before.txt`. To restore that component
with ADB temporarily enabled, run from the parent checkout:

```sh
TV_HOST=<tv ip> tools/venv/bin/python tools/tv.py 'settings put secure screensaver_components com.sony.dtv.livingfit/com.sony.dtv.livingfit.MainDreamService'
```

`work/launcher-recovery/personal-before-dream.apk` is the personal launcher APK saved
before this screensaver change. Keep it and its signing key private. Spotify details
require the previously granted notification access; weather uses the separate weather
component. If either is unavailable, the screensaver leaves it out or reports that
weather is unavailable.

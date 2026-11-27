# Sky app: supported launcher integration research

Status: public-source research and read-only checks of the installed Sony app.
The normal app shortcut works. The Sony check found no visible Watch Next entries
from Sky and no declared title-link activity filter.

## Findings

- The personal launcher's configured Sky dock package is `com.flextv.skyqside`. Public
  searches did not locate reliable vendor documentation identifying that package or its
  supported deep links. This is a search limitation, not proof the app has no links;
  do not assume it is the official Sky Go app or construct links from its name.
- Android TV provides a [Watch Next mechanism](https://developer.android.com/training/tv/discovery/watch-next-add-programs)
  through which a participating app can publish partially watched and other eligible
  content. The [Watch Next program schema](https://developer.android.com/reference/kotlin/android/media/tv/TvContract.WatchNextPrograms)
  includes optional playback position and intent URI fields. An entry is useful only
  if the installed app actually publishes one, it includes a usable intent, the current
  profile may expose it, and this launcher is allowed to read it. Any of these may fail.
- Android's [guidance for live-TV providers](https://developer.android.com/training/tv/discovery/guidelines-tv-providers)
  distinguishes an eligible live **program** from a general live channel and places
  restrictions on when an unfinished broadcast should appear in Watch Next. A continue
  watching row therefore does not by itself provide an all-channels live-TV guide.
- The [Android TV Input Framework](https://source.android.com/docs/devices/tv)
  restricts full TV Provider database access to privileged/system apps; individual
  inputs have package-scoped access to their own records. Watch Next and searchable
  rows have their own rules, so test the exact rows and columns separately. Successful
  inspection as the ADB shell is not evidence that this unprivileged launcher can read
  the same data.
- Android documents [live-channel deep-link behavior](https://developer.android.com/training/tv/get-started/navigation)
  for participating apps, but this does not establish that `com.flextv.skyqside`
  publishes any live, film, series or resume links. Normal app launch remains the only
  existing confirmed action in this project.

## Safe next steps

1. Identify the installed app's displayed name, publisher and version through Android's
   app information, then look for official developer documentation for that exact app.
2. With the TV available, inspect only its package metadata and exported intent filters
   without launching private components, changing its state, or collecting credentials.
   An exported activity or URI scheme is a lead, not evidence of a supported contract.
3. Determine whether the app publishes Watch Next entries, and whether the ordinary
   launcher can read them with its actual permissions. Treat viewing history, profiles,
   artwork and account identifiers as private; do not commit them or share screenshots.
4. Only where the app documents or demonstrably supplies a public destination, test
   live TV and individual titles using the user's normal account and entitlements. Record
   whether it resumes playback, opens a detail page, or falls back, and test Back/Home.
   Never bypass DRM, authentication, store protection or geographic restrictions.
5. Preserve a simple Sky app shortcut when no supported or reliable path exists. No
   implementation should be started until the capability, user experience and privacy
   implications are agreed.

## Sony BRAVIA VH22 check

The installed `com.flextv.skyqside` reports version 3.8. Its package resolver
listing showed a LEANBACK launcher entry and no VIEW, scheme or host filter.
A temporary ordinary app with the same TV Listings permission as the personal
launcher projected only publisher package names from Watch Next. Of 25 visible
entries, zero belonged to Sky. The probe was removed. No accounts or titles
were accessed, and playback was not started during this check.

This is a snapshot of what the launcher could read. The result could differ
after new playback or an app update.

## Installed APK component inspection

Android SDK `aapt` decoded the installed 3.8 APK manifest locally.
The APK SHA-256 was
`9f834702bbfed778f7c4b2a394135143a635d968d1419b630a88a3b0fc7d88b1`.
REA’s Android code and resource providers were unavailable because the local
setup lacked the configured JADX MCP JAR and apktool launcher.

The standard Home shortcut resolves to `com.andyhax.MainActivity`. The
manifest also exports `com.flextv.livestore.MainActivity`,
`com.flextv.livestore.SportActivity` and a login activity. These have no
declared intent filters. The sports activity is a candidate for a section
shortcut. Its initial screen, required inputs and behavior with the TV’s
existing account were not tested. The live-TV, movie, series and catch-up
activities and players are declared non-exported. The APK inventory showed no
named shortcuts resource. These declarations do not establish whether any
dynamic shortcuts or exported-activity intent extras exist.

## REA Android analysis

REA's Android providers were subsequently installed and verified with the same APK.
The REA CLI successfully indexed 7,737 classes through JADX 0.7.1
(`ev_06c427ba0e10fbcee0ccf58a1b3763ab7a8c87e8093bf6bc1f6cc77c94b47587`)
and decoded 2,039 files through Apktool 2.12.1
(`ev_0b35b2977e12918434b59daa54c3900a0b0508674d5618f4f991e7cc2388ed52`).
The existing Codex REA registration now selects these local providers and JDK 17.
A fresh Codex session will start REA with the new environment.

JADX recovered the secondary app entry point's `onCreate` body. It sets up its
screen and initialization and shows no direct channel or title intent parsing in
that body
(`ev_f0a363fdcd0657367fef35518a553446f4ea1669d2e5d178e865506c12af6038`).
The TV entry point's and Sports entry point's `onCreate` methods are native, so
this Java pass did not recover their bodies
(`ev_36a1491df0335e3a6e69568eda56b3103922a0409ebd8dc1ad7467d03684a660`,
`ev_609f501160ff5826813bd1921a23f3aa23c9d72a75de746f442492ccd7029988`).
This establishes a boundary on the static result. Direct launch arguments and
catalogue access remain unverified.

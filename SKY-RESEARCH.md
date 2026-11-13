# Sky app: supported launcher integration research

Status: investigation only. This review did not inspect or change the TV, launch the
Sky app, access accounts or implement any feature. No claim below establishes what the
installed app actually supports.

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

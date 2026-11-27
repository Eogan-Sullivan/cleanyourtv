# Disney+ and Netflix: continue-watching research

Status: Watch Next entries from both services were readable on this Sony with
Android's TV Listings permission. The launcher implements an opt-in, shared Continue
Watching panel. The earlier ungranted probes and manually selected title-link tests
are retained below for context.

## What the services establish

- Netflix provides a Continue Watching experience inside its TV app and viewing
  activity is associated with individual profiles. Its own help pages describe
  [TV navigation](https://help.netflix.com/en/node/321880164349028),
  [profile-specific viewing activity](https://help.netflix.com/en/node/101917), and
  [profile locks and restricted titles](https://help.netflix.com/en/node/127831).
  These are user-interface features; they do not themselves grant another launcher
  access to the account's viewing history.
- Disney+ describes a Continue Watching section inside its app for unfinished shows
  and movies, and distinguishes it from a profile's manually curated Watchlist.
  [Disney+ Help](https://help.disneyplus.com/ar/article/disneyplus-managing-watchlist).
  That documentation does not establish a public API or a third-party launcher data
  contract for this feature.
- I did not find current, first-party public documentation granting an ordinary
  third-party launcher access to either service's private, profile-specific
  continue-watching list or a supported general deep-link contract for these installed
  TV app versions. This is a research limit, not proof that no partner integration or
  public destination exists. A title link alone is not a way to discover the user's
  latest shows, and may open a details page instead of resuming playback.

## Potential Android TV route

Android TV's [Watch Next API](https://developer.android.com/training/tv/discovery/watch-next-add-programs)
lets a participating provider publish eligible continue-watching and next-episode
programs. Its [program fields](https://developer.android.com/reference/android/media/tv/TvContract.WatchNextPrograms)
include information such as the title, playback position, artwork and an intent URI.
Publishing on Google TV's Continue Watching row requires Google certification.
Participation by Netflix and Disney+ on **this TV** has not yet been established.

The newer [Engage SDK Continue Watching API](https://developer.android.com/guide/playcore/engage/tv/continue-watching/client)
is a distinct publisher integration that sends a replacement list; Google notes its
surfaces may combine and omit items. Its existence does **not** establish a public
reader API for arbitrary third-party launchers, or that either installed app uses it.

[Android's TV Input Framework documentation](https://source.android.com/docs/devices/tv)
and [TvContractCompat source](https://android.googlesource.com/platform/frameworks/support/+/6cf009e2939410a0844205d1a49ae45249b0f858/tvprovider/tvprovider/src/main/java/androidx/tvprovider/media/tv/TvContractCompat.java)
describe restrictions on access to TV listing data. Exact cross-app visibility for
Watch Next on this Sony and for this launcher's unprivileged UID must be measured; do
not infer it from a shell query, the presence of a URI column, or a Google TV row.
Watch Next's table also does not support arbitrary SQL selection in ContentResolver
queries. App-published data may be incomplete, empty, stale, or filtered by profile.

## Safe feasibility sequence before implementation

1. Record only app versions and declared/exported Android intent filters for
   `com.netflix.ninja` and `com.disney.disneyplus`. A filter is a lead, not proof of a
   stable public or user-authorized deep-link contract.
2. With the user's normal profiles, establish whether each app publishes Watch Next
   entries after ordinary viewing. Compare the system's observations against access
   by an ordinary unprivileged app using the personal launcher's actual permissions;
   do not infer app access from ADB shell output. Record only counts, source packages,
   and broad URI/action categories in notes; keep titles, artwork and account/profile
   identifiers private.
3. If an authorized, readable item contains a public destination, verify on the TV
   whether selecting it resolves to the intended installed app and resumes the right
   episode or movie with normal profile, PIN, region and subscription checks. Check
   stale, removed, signed-out, unsupported and missing-art cases; return to Home and
   test remote navigation.
4. If no supported readable source exists, retain the app shortcut and report the
   limitation. Do not scrape account credentials, bypass authentication or DRM, depend
   on private APIs, or invent deep links. No code changes are justified until the
   capability and user-facing privacy behavior are established.

## Read-only Sony observations

On the Sony, the installed Netflix app reports version `13.2.2 build 27249`; the
installed Disney+ app reports `26.20.0+rc3-2026.11.02`. The app versions can change.
Inspection of Android's package manager metadata showed:

- Netflix declares `VIEW` intent filters for its HTTPS domain, including `/title...`
  and `/watch...` paths. Android resolved a representative title-shaped URL to its
  `MainActivity` without launching it. The dummy URL was used only for intent matching;
  the result does not establish that it names a real title, opens playback or resumes.
- Disney+ declares a `VIEW` intent filter for its HTTPS domain. Android resolved the
  domain root to its main activity without launching it. That does not establish a
  valid title URL or whether a title can be resumed.
- An ADB-shell query of the Android TV Provider Watch Next URI returned `No result found`
  while projecting only row IDs and source package names. This is a snapshot, not
  proof that the services never publish entries or that Google TV stores no viewing
  information elsewhere. Shell access is not the launcher's app access.
- `run-as` refused to assume the personal launcher's identity because the installed
  launcher is not debuggable. Therefore a query using the actual launcher UID, and
  access to entries once present, remain untested. No viewing titles, artwork, profile
  identifiers or account data were collected for these observations.

The most useful next test is to use the household's ordinary profiles to watch briefly
in each app, then repeat the source-package-only query. If entries appear, separately
verify that a normal launcher identity can read them and that the supplied intents
actually resume the correct profile and title. Keep normal app-launch fallbacks.

## Follow-up after ordinary viewing

The user played briefly in both apps and returned to Home. Repeating the same
source-package-only ADB shell query still returned `No result found.` No titles or
profile information were collected.

The empty result has a significant limitation: in the [AOSP TV Provider query
implementation](https://android.googlesource.com/platform/packages/providers/TvProvider/+/master/src/com/android/providers/tv/TvProvider.java),
a caller without broad EPG access can be restricted to its own package's rows. The
shell package did not list `ACCESS_ALL_EPG_DATA` or `READ_TV_LISTINGS` in its package
dump on this TV, though that alone does not establish every shell-UID exception or the
Sony provider's exact behavior. Consequently, the shell query **cannot establish**
that Netflix or Disney+ publishes no entries. The personal launcher has not been
proven able to read another app's entries either. The Android implementation and
signature/privileged permission make this an important limitation to verify rather
than a feature to assume.

The evidence supports investigating individual app links as a separate question from
obtaining a household's profile-specific continue-watching list. A read-only probe
running with an ordinary app UID would be needed to test the latter route, and a real
user-authorized title link would be needed to test actual playback/resume behavior.
At that point no such probe or streaming feature had been installed or implemented;
the subsequent launcher-identity test is recorded below.

## Launcher-identity test

A temporary, locally built and signed debuggable version of the personal launcher added
a read-only receiver that queried only the Watch Next source-package column. It ran
under `com.gathin.tvhome`'s own app UID and held the same permissions as the release
launcher. The query returned zero visible rows, including zero from each streaming app.
Android reported that the launcher had neither `ACCESS_ALL_EPG_DATA` nor
`READ_TV_LISTINGS`. The result contained counts and permission booleans only; the probe
never requested titles, artwork, viewing positions or profile details.

This establishes what the launcher could see at test time, not whether Netflix or
Disney+ publish entries that Android filters out, whether Google TV stores them
elsewhere, or whether a documented service-specific integration exists. It does not
establish that an individual title link will resume playback.

The exact previous release APK was reinstalled immediately after the query, and its
checksum was confirmed against the saved copy. `run-as` again reported that the
launcher was not debuggable; the original Home helper and screensaver selection remained
enabled. The user confirmed that the physical Home button worked. The temporary probe
was built outside the personal source repository and is not part of the installed app.

## User-observed title-link tests

The user selected one series already in Continue Watching in each app. Public service
URLs were used; no account data or viewing positions were queried or recorded.

- **Disney+:** The selected public series link opened that series' details page, not
  playback. Because the app had previously been on that same series, a second public
  link for a different series was delivered while Disney+ was in the foreground. The
  user confirmed that it switched to the second series' details page. This demonstrates
  title-page navigation for those links in this app state, not automatic discovery,
  profile selection, direct playback, or resume.
- **Netflix:** A public title link corresponding to the selected series was attempted
  twice from Home and once with Netflix already in front. Android reported that the
  final intent was delivered to the current topmost activity, but the user observed
  the existing, unrelated title page each time. This link did not reliably reach the
  intended title in this test; it does not rule out other supported link forms, a
  catalog/region difference, or different app states.

The diagnostic build was removed by restoring the exact prior release APK before these
tests. The user confirmed the physical Home button worked. The TV was returned to
Home after testing. Screenshots and viewing history were not collected.


## Sony results with TV Listings permission

A temporary app queried only the source package on the Sony BRAVIA VH22. Without
permissions it saw zero entries. With the user-grantable `android.permission.READ_TV_LISTINGS`
permission it saw 26 entries in total, including four Netflix and thirteen Disney+
entries. The app was removed after the test. The installed stock Google TV launcher
holds the broader signature/privileged `ACCESS_ALL_EPG_DATA` permission.
[AOSP's TV Provider query code](https://android.googlesource.com/platform/packages/providers/TvProvider/+/master/src/com/android/providers/tv/TvProvider.java#2029)
explains the distinction. TV Listings permission includes searchable entries from
other publishers.

A second probe checked only the link shapes. All 17 Netflix and Disney+ rows supplied
HTTPS VIEW links to their respective domains. The rows represented in-progress movies
and episodes, plus next episodes from Disney+. The probe logged package and link
categories with counts and did not record titles, URLs or account identifiers.

Watch Next's public fields identify the publisher and program. They do not expose the
active Netflix or Disney+ profile. The user opted into a shared list for the TV.
The launcher asks before querying, queries on each visit, displays only eligible
Netflix and Disney+ entries and opens each publisher link in its own app. It keeps
the opt-in preference locally and keeps titles in memory only while the panel is
open. Turning the list off stops the reads.

## Release test on the Sony

The signed launcher was updated over the existing install. The owner opened the
panel, enabled the shared list and granted TV Listings access through Android.
The owner then selected entries from both services and confirmed each opened the
intended title and resumed playback at the previous position. The Home button
helper rebound after the update. The exact previous launcher is saved at
`work/launcher-recovery/personal-before-continue-watching.apk` in the parent checkout.

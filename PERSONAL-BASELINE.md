# Personal launcher baseline

Copied from the local cleanyourtv launcher, including the Sony-specific `config.xml`.
This repository is independent of the upstream checkout. The current upstream working
configuration and its recovery material remain in the parent checkout's ignored `work/`
and `backup/` directories. `work/launcher-recovery/current-local-build.apk` is a copy
of the local release output; it has not been verified against the installed TV package.

Do not run the copied `build-and-install` scripts against the TV for this fork: they
assume the original package and Home handover. The personal version uses the existing application ID to update the installed app.
Confirm that the cached signing key matches the installed app and that recovery is viable
before installing it over the working launcher.
A debug signing key was found in the existing `cleanyourtv-gradle` Docker volume, but
its match to the installed TV app has not been verified. Preserve this volume and key.

The Sony configuration pins Sky, Netflix, Disney+, Spotify and NordVPN in that order,
and includes the existing remote and volume settings. Actual remote behaviour and Home
state still require confirmation on the TV. Backups contain private device information;
keep them and credentials out of version control.

## Verified on the Sony

The Home activity was in the foreground, although Android's HOME resolver reported the
stock Google launcher. Preserve the current accessibility-helper setup and do not assume
changing the resolver is necessary. The exact installed APK was pulled to the private
recovery directory and matches the previously saved local build byte for byte. The fork
build and installed APK use the same signing certificate. A private copy of the existing
debug key is also in the recovery directory; protect it and keep it out of Git.

Spotify exposes an active media session, but its metadata and transport controls have
not yet been verified during actual playback. No Spotify or smart-home integration is
implemented in this baseline. Do not install this incomplete visual draft over the
working launcher until remote navigation, recovery and the remaining features have been
verified on the TV.

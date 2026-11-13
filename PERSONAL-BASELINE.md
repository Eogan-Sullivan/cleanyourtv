# Personal launcher baseline

Copied from the local cleanyourtv launcher, including the Sony-specific `config.xml`.
This repository is independent of the upstream checkout. The current upstream working
configuration and its recovery material remain in the parent checkout's ignored `work/`
and `backup/` directories. `work/launcher-recovery/current-local-build.apk` is a copy
of the local release output; it has not been verified against the installed TV package.

Do not run the copied `build-and-install` scripts against the TV for this fork: they
assume the original package and Home handover. Establish a distinct application ID,
confirm signing and recovery, and test a manual installation before changing Home.
The original debug signing key was not found in the current environment. Do not generate
or replace a key under the assumption it can update the installed launcher.

The Sony configuration pins Sky, Netflix, Disney+, Spotify and NordVPN in that order,
and includes the existing remote and volume settings. Actual remote behaviour and Home
state still require confirmation on the TV. Backups contain private device information;
keep them and credentials out of version control.

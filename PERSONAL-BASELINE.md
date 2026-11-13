# Sony baseline and recovery

The personal fork began from the original local launcher source and Sony-specific
configuration. The five dock apps and the remote mappings were retained. The original
APK pulled from the TV matched the existing local release output byte for byte; a
private copy and the existing debug signing key are in the parent checkout's
`work/launcher-recovery/` directory. The personal APK uses the same package and signing
certificate. Keep this directory, the TV backups and screenshots out of version control.

Before the update the user confirmed that Crunchyroll opened Sky, held-volume repeat,
Inputs and voice worked. The personal launcher was in front even though the Android
HOME resolver named the stock Google launcher, so the existing helper configuration
was preserved and the resolver was not changed.

The Sony exposes Spotify metadata and advertised playback actions through an Android
media session while playing. Notification access for the personal Spotify listener
was enabled to support the Home overlay. The Wi-Fi QR was configured from the user's
computer after confirming that computer and TV were on the same network. The user
confirmed the resulting QR offered the correct network; credentials are encrypted on
the TV and do not belong in the repository.

Google Home is not connected. Google's SDK requires developer sign-in and an OAuth
project; the Sony authorization flow and the household's device and scene availability
have not been established. The Home button reports that limitation and makes no device
changes.

See `PERSONAL-README.md` for build and recovery instructions. Do not run the copied
upstream `build-and-install` scripts from this independent fork.

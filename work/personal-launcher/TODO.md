# Personal launcher to-do

- Let users choose and persist their own two clock and weather locations instead of
  using the current fixed locations.
- Add a Sky picker to Home for live channels, films and TV shows, with each selection
  opening directly in the installed Sky app. Verify what the app exposes, including
  any published catalogue and supported launch intents, before implementing the picker.
  See `SKY-RESEARCH.md` for the findings on the Sony.

## Done

- [x] Google Home. The launcher’s Smart home tile opens the built-in Google TV Home
  panel. Verified on the Sony BRAVIA VH22, where the household’s devices appeared.
- [x] Netflix and Disney+ Continue Watching. The opt-in shared panel reads Android
  Watch Next. Both services opened the intended title and resumed playback in the
  Sony test. See `STREAMING-RESEARCH.md` for the permission and profile limits.

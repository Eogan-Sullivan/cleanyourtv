# Personal launcher to-do

- Let users choose and persist their own two clock and weather locations instead of
  using the current fixed locations.
- Investigate whether Disney+ and Netflix expose a supported, authorized way to show
  the user's recently watched shows and films on Home and launch directly into them.
  Establish profile/account privacy, app support and failure behavior before designing
  or implementing anything. Public-source and read-only Sony findings are in
  `STREAMING-RESEARCH.md`; the launcher-identity query saw no rows. Disney+ public
  links opened show details during testing, but the tested Netflix link did not reach
  the intended show. The user prefers to wait for automatic lists instead of adding
  manually selected Disney+ shortcuts.
- Investigate the Sky app's supported entry points and whether Home can reopen recent
  viewing or launch directly into live TV, films or shows. Verify what the installed
  version actually supports before implementing anything. See `SKY-RESEARCH.md` for
  the initial public-source findings and safe next steps.

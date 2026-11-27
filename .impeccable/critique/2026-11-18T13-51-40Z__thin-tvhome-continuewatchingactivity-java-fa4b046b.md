---
target: Continue Watching panel
total_score: 26
max_score: 40
na_heuristics: 
p0_count: 0
p1_count: 2
target_identity: "file:/home/eogan-sullivan/Projects/cleanyourtv/work/personal-launcher/app/src/main/java/com/gathin/tvhome/ContinueWatchingActivity.java"
target_fingerprint: "sha256:53f5edaba570f2704987d2386e93a167e69ff89fea74eaecec862f4c0dc15dd7"
target_path: /home/eogan-sullivan/Projects/cleanyourtv/work/personal-launcher/app/src/main/java/com/gathin/tvhome/ContinueWatchingActivity.java
timestamp: 2026-11-18T13-51-40Z
slug: thin-tvhome-continuewatchingactivity-java-fa4b046b
---
Method: dual-agent (A: design_review · B: evidence)

# Continue Watching critique

**26/40 — Acceptable.** The split picker is right for the Sony. It keeps the home screen visible, gives the artwork room to retain its shape, and separates the current service from remote focus. The shared settings-row styling gives title rows and utility controls similar visual weight.

| # | Heuristic | Score | Observation |
|---|---|---:|---|
| 1 | System status | 2 | Artwork loading and failure both leave a blank stage. |
| 2 | Match to the real world | 3 | Familiar service and title labels. |
| 3 | User control | 3 | Back and Close are available. Returning resets the focused row. |
| 4 | Consistency | 3 | Clear tab and title focus, but similar styling for browsing and settings. |
| 5 | Error prevention | 2 | One press on the large footer action disables the shared list. |
| 6 | Recognition | 3 | Matching title and artwork make current selection clear. |
| 7 | Efficiency | 2 | Switching services loses list position. |
| 8 | Minimalism | 3 | One preview reduces visual noise. The footer competes with it. |
| 9 | Recovery | 2 | Failed list loads have no in-panel retry. |
| 10 | Help | 3 | Clear first-run permission explanation. |

## Priorities

1. **P1 — Keep your place.** Remember the focused title and scroll position per service during a picker session, including when returning from playback. Fall back to the most recent item if it disappears. `$impeccable harden`
2. **P1 — De-emphasize disabling the shared list.** Move the setting away from ordinary dismissal. Confirm or make the change easy to undo. `$impeccable clarify`
3. **P2 — Give preview and list failures distinct states.** Maintain the selected title, show modest loading and unavailable states, and offer Retry only when a list fetch fails. `$impeccable harden`
4. **P2 — Make the list easier to scan from the sofa.** Hint when more titles are below and allow two lines in the focused caption. Verify semantic button and tab roles with TalkBack. `$impeccable adapt`

## Viewer checks

A returning viewer loses position after bouncing between services. A first-time viewer sees a persistent setting at the same weight as Close. A viewer who relies on screen magnification or TalkBack may need a full caption and clearer control semantics.

The demonstrated flow groups choices into two service tabs, a title list, and two footer actions. The most abrupt moments are a blank preview while focus moves and losing progress through the list on return. Portrait artwork occupying only the middle of the stage is the expected result of preserving proportions. Review stage opacity with busier wallpaper before changing the artwork fit.

## Evidence

Two independent assessments used Sony screenshots from the final layout with fictional titles and sample artwork plus the installed panel source. The web-oriented detector returned an empty result for the Java target and provides no native coverage. These captures do not establish TalkBack, playback, slow-network behavior or other screen configurations.

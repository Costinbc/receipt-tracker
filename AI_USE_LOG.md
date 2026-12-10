# AI-use log

You are encouraged to use AI throughout this project. In return you keep this log. It is part of
every milestone, not just Lab 3, so keep adding to it all semester. It is quick if you do it as you
work and painful if you reconstruct it later.

The point is not to prove you used AI, or that you did not. The point is to show that you **own** what
you submitted: that you understood what the model produced, judged it, and decided what to keep. In
the defense you must be able to explain and modify any of it.

## How to log

One row per meaningful AI interaction. You do not need to log trivial autocompletions; do log
anything where the model produced a chunk of code or a design decision you accepted or rejected.

Each member keeps their own section (the project handout asks for this), and the log is append-only.

## Member 1: Costin Bosoaga (costinbc)

| Date | What you were trying to do | Tool + what you prompted (short) | What the model produced | What you accepted, rejected or changed, WHY, and how you verified it |
|---|---|---|---|---|
| 2026-10-31 | Find an app idea | Claude Code: gave it the handout and guidelines, asked for project ideas | A few app ideas, then feedback on our own ideas | It had bad or complicated ideas, we picked our receipt and expenses tracker idea because it has real life use and I would use it myself |
| 2026-10-31 | Build the prototype | Claude Code: I set up the git repo and told it to create a draft. Then to add the fake data. | Compose screens, fake data, navigation | Ran it on the emulator to check if it loads successfully and it did |
| 2026-12-05 | Review Dragos's PRs #6 and #7 | Claude Code: asked it to review both PRs and look for actual bugs that could impact users | A list of possible bugs, like Save inserting twice on a quick double tap | Checked each one in the code before posting. Also asked Dragos to run the emulator tests, since CI only runs the JVM ones |
| 2026-12-08 | Review Dragos's PRs #9 and #10 | Claude Code: same, a review against the M2 requirements | A few comments, plus a claim that some uploads would fail | Posted the comments I agreed with. It was too sure about the upload bug and even quoted an error it never checked, so I made it prove it first. (it couldn't find it in the documentation) However, the bug was real and I fixed it in #12 |
| 2026-12-09 | Test sync against our real Supabase project (#12) | Claude Code: I set up the project in supabase and tested it, also asked CC to do a check | Fixes for the two bugs it found and a manual test list in the README | All tests passed on the fake server but the real one rejected everything, so this was worth doing.  |
| 2026-12-09 | Notification permission (#12) | Claude Code: asked for the permission flow from the project handout | An explanation before asking, and a way back after a refusal | Tried it on the emulator by refusing twice. Fixed the restart case Dragos found in review |
| 2026-12-09 | Edit, delete and sync status (#13) | Claude Code: asked for edit and delete screens and a way to see what is not synced | Edit and delete screens, a "Not synced yet" mark and a Sync button | Tested offline on the emulator and checked the changes reached Supabase. Fixed Dragos's three review comments |
| 2026-12-10 | Review Dragos's PRs #15 and #16 | Claude Code: asked if they need fixes and if they work with our changes | Two small merge conflicts and one build error | Had it actually try the merge in a copy instead of guessing. Everything builds and passes |

## Member 2: Andronic Dragos-Sebastian (AndronicD)

| Date | What you were trying to do | Tool + what you prompted (short) | What the model produced | What you accepted, rejected or changed, WHY, and how you verified it |
|---|---|---|---|---|
| 2026-11-01 | Review Costin's prototype before merging | Copilot CLI: gave it the handout and the repo, asked what breaks under the Part 4 stress tests | 10 findings, from `Double` for money to `remember` vs `rememberSaveable` | Posted most on PR #1. Two were wrong, and I only found out by running the app: `add()` does insert at index 0, and Navigation Compose does restore the detail route. I now verify findings on the emulator before posting. |
| 2026-11-01 | Store money correctly and parse the receipt total | Copilot CLI: asked if `Double` was fine for money, then for a regex parser for a messy Romanian receipt | `Long` minor units, and a keyword parser with a confidence score | Took both. Did the `Long` migration myself because it becomes the Room column at M2. Rewrote the parser heuristics: prefer the last keyword line, take the right-most amount. A Python mirror over 13 fixtures caught the regex matching `01.11.2026` as `1.11`. |
| 2026-11-01 | Test the code and the running app | Copilot CLI: asked for unit tests per trap, then to drive the emulator over adb and measure | 24 JVM tests, plus rotation, process-death and 515-item runs | A test failed for a real reason: this JVM is `ro_RO`, so `"%.2f"` gives `187,45`. `formatted()` now takes a `Locale`. Kept the measured numbers in `reflection.md`. Rejected its read of airplane mode as a pass: there is no `INTERNET` permission, so nothing could fail. |
| 2026-12-05 | Move the screens onto ViewModels (#6) | Copilot CLI: asked for ViewModels with `SavedStateHandle`, repository interfaces and unit tests | ViewModels, a fake repository, ViewModel tests | Kept the structure. 5 tests failed at first with messages like "List is empty". The real cause was that the dispatcher rule and `runTest` used different schedulers, so I now pass the rule's dispatcher in. It also kept `toDouble() * 100` for totals: `19.99` gives `1998.99…`, so I switched to `BigDecimal`. |
| 2026-12-05 | Store expenses in Room (#7) | Copilot CLI: asked for the entity, DAO, database and a migration test | Room setup, converters, migration test | Added Room and KSP to the build before the schema, so a version clash showed early. Ran the migration test on the emulator, because CI only runs JVM tests. After Costin's review it proposed one delay until next month to refresh the total. I rejected that: `delay` counts uptime and misses deep sleep. The app now polls every 60 s instead. |
| 2026-12-08 | Exchange rates and the Supabase client (#9) | Copilot CLI: asked for a Retrofit client for Frankfurter, cached in Room, tested with MockWebServer | Client, cache, repository, tests | Kept it. Checked the rate direction on a real response (1 RON = X EUR, so converting to RON divides). On a failed or empty response the old cache stays, so the total does not go blank offline. |
| 2026-12-08 | Offline sync and budget alerts (#10) | Copilot CLI: asked for a WorkManager sync with Supabase, then the budget alert | Syncer, workers, scheduler, DataStore budget, notifier | Used revisions, not a pending flag: a flag would mark an edit made during an upload as synced. After review I made the periodic sync hourly instead of every 15 minutes, to save battery. A DataStore test also failed on Windows, so it now uses `OkioStorage`. Verified with `ExpenseSyncerTest` against a fake server and the manual Supabase check in the README. |
| 2026-12-10 | Review Costin's #12 and #13 | Copilot CLI: built both heads, ran the tests, asked for bugs | A list of findings, including "`explicitNulls = false` breaks mixed batches" | Dropped that finding after reading `ExpenseDto`: `updated_at` is its only nullable field. Posted five short line comments, each checked against the code. |
| 2026-12-10 | Android and Kotlin cleanup (#15), `SYSTEMS.md` | Copilot CLI: asked for a refactor by platform standards in small steps, then a five-question systems note | One commit per step: `strings.xml`, an `Application` class, Lint in CI; a draft note | Its import re-sorting moved unrelated lines, so I reverted to minimal diffs. Turned off Lint's "newer version" checks, because they fail CI with no change in the repo. Checked every claim in `SYSTEMS.md` against the code and cut it from 850 to 570 words. Verified with 85 unit tests, 56 instrumented tests and a clean Lint run. |

## One thing AI got wrong, or could not tell us, on this project

AI cannot tell you what it did not look at. Its review of the prototype read as authoritative, but
two findings were false and three real bugs were missing: no date field, a hardcoded RON currency,
and an airplane-mode pass that only happens because the app never asks for `INTERNET`. All three
are invisible in the source and obvious in thirty seconds on an emulator. It was also most
confident where it should have hesitated, picking `Double` for money and writing a month total that
drops a currency. That code looks fine and returns wrong numbers. We now treat AI output as a draft
to run and measure, not a draft to read and approve.

**M2 (Dragos):** AI writes code that is right on a JVM and wrong on a phone. It proposed a
month-long `delay`, which drifts in deep sleep. It proposed a 15-minute sync, which costs battery
for little gain. It also wrote a test that relied on file renames that Windows does not allow. All
of it compiled and passed locally. Each was caught by asking what Doze, the battery or a teammate's
machine does to the code, a question the model did not ask itself.

**M2 (Costin):** passing tests are not the same as working. Our sync tests all passed against a
fake server, but the real one rejected every request the first time. AI also sounds just as sure
when it is guessing, so I now ask where a claim comes from and only trust what I see working.

## Prompts worth remembering

Optionally, keep a few prompts that worked especially well or especially badly, with a note on why.
This is useful for you, and for your team if you are working in one.

Note on stress testing from a prompt. Asking "is this fast enough?" only gets an opinion. What
worked was telling the model to install the app on the emulator, drive it over adb, and for each
Part 4 scenario name the command, run it, and show a screenshot. No claim without a command behind
it. That is what found the real bugs, and what caught two of our own review findings being wrong.

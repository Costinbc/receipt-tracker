# Contributions

Team: Costin Bosoaga ([@Costinbc](https://github.com/Costinbc)) and Andronic Dragos-Sebastian
([@AndronicD](https://github.com/AndronicD)). Each PR was reviewed by the other member. The peer
evaluation is submitted separately.

## Ownership

The owner of an area answers for it in the defense.

| Milestone | Area | Owner | Main PRs |
|---|---|---|---|
| M1 | Prototype | Collective | #1, #2, #3 |
| M2 | Architecture (MVVM, repositories, ViewModels) | Andronic Dragos-Sebastian | #6 |
| M2 | Persistence (Room, offline-first sync) | Andronic Dragos-Sebastian | #7, #10 |
| M2 | Networking (Supabase backend, REST clients) | Costin Bosoaga | #12, #13 (#9 by Dragos) |
| M3 | DI and testing | To be agreed | |
| M3 | Integrated concept | To be agreed | |

## Contribution statements

### Andronic Dragos-Sebastian

**Owned:** architecture and persistence in M2.

**Built:**
- **M1:** the receipt total parser, money stored as `Long` minor units, and the month summaries
  (#2). I also reviewed the prototype on the emulator (#1).
- **M2:**
  - Moved the screens onto ViewModels behind repository interfaces (#6).
  - Replaced the in-memory list with Room (#7).
  - Added the exchange-rate and Supabase REST clients (#9).
  - Built the offline sync with WorkManager, plus the monthly budget and its alerts (#10).
- **Review and cleanup:** reviewed #12 and #13. Wrote the Android and Kotlin refactor (#15) and
  `SYSTEMS.md`.

**Honest account:** I wrote most of the M2 data layer, with heavy AI help that is logged in
`AI_USE_LOG.md`. Costin built the prototype the app grew from. He also set up the real Supabase
backend and made it work end to end, and added editing, deleting and the sync status. Networking is
his area for the defense even though I wrote the first client in #9, because #12 is where it was
made to work against the real server.

### Costin Bosoaga

_To be written by Costin: what you owned, what you built, and an honest account of your share._

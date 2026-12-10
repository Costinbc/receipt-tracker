# ReceiptTracker

An offline-first Android expense tracker, built for the Mobile Computing course (UPB, 2026–2027).

## Project documents

- [app-idea.md](app-idea.md): the idea and the planned features.
- [SYSTEMS.md](SYSTEMS.md): where data and work live (phone or cloud), and why.
- [AI_USE_LOG.md](AI_USE_LOG.md): how we used AI, per member.
- [reflection.md](reflection.md): the M1 reflection and stress tests.

## Ownership

| Milestone | Area | Owner | Main PRs |
|---|---|---|---|
| M2 | Architecture | Dragos (AndronicD) | #6 |
| M2 | Persistence | Dragos (AndronicD) | #7 |
| M2 | Networking and sync | Costin (Costinbc) | #12, #13 (built on Dragos's #9 and #10) |

## Architecture

MVVM with one-way data flow. Composables are stateless and only render a ViewModel's state. The
ViewModels talk to repository interfaces, so tests can use fakes. Room is the single source of
truth: the UI observes it and never waits for the network.

| Package | What it holds |
|---|---|
| `ui` | Compose screens, their ViewModels and the navigation graph |
| `domain` | Models (expense, money, budget, month summary) and the repository interfaces |
| `data/local` | Room database, DAO and migrations |
| `data/remote` | Retrofit clients for Supabase (expenses) and Frankfurter (exchange rates) |
| `data/repository` | Repository implementations over Room, the APIs and DataStore |
| `data/sync` | Sync logic and the WorkManager jobs that run it |
| `budget` | Monthly budget check and its notification |
| `receipt` | On-device parser that finds the total in receipt text |
| `di` | `ServiceLocator`, which builds and shares the dependencies |

## Build and run

Open the project in Android Studio and run the `app` configuration, or from a terminal:

```
./gradlew installDebug
./gradlew testDebugUnitTest          # JVM unit tests
./gradlew connectedDebugAndroidTest  # Room, sync and UI tests; needs an emulator or a phone
./gradlew lintDebug                  # Android Lint
```

CI builds the app and runs the unit tests on every pull request.

The app works fully without any setup. Exchange rates come from [Frankfurter](https://frankfurter.dev)
and need no key.

## Supabase (optional)

Without Supabase the app stays local-only. To try the Supabase backend:

1. Create a Supabase project and run [`supabase/schema.sql`](supabase/schema.sql) in its SQL editor.
2. Add the project's URL and anon key to `local.properties` (not committed):
   ```
   SUPABASE_URL=https://<project>.supabase.co
   SUPABASE_ANON_KEY=<anon key>
   ```
3. Rebuild and install. The keys are read at build time, so a running app does not pick them up.

### Checking that sync works

The Supabase **Table Editor** shows the `expenses` table, so each step can be checked on both sides.
Background sync waits for a network and may take a few seconds to start.

1. **Upload:** add two expenses, one with a note and one without. Both rows appear in the table with
   the same `id` the phone made, and a server-set `updated_at`.
2. **Offline:** turn on airplane mode and add an expense. It is saved and listed at once. Turn
   airplane mode off: the row reaches the table without opening the app again. While offline the
   row says "Not synced yet"; the mark goes away once it is uploaded.
3. **Another phone:** insert a row in the Table Editor (any new UUID as `id`, `deleted` false). It
   shows up in the app at the next sync: tap **Sync**, or wait for the next save or the hourly sync.
4. **Delete from another phone:** set `deleted` to true on that row. It disappears from the app at the
   next sync.
5. **Edit and delete on the phone:** open an expense, tap **Edit**, change the merchant and save; then
   delete another one. In the table the first row has the new merchant and the second has `deleted`
   true (the row is kept, so other phones learn about the delete).

Conflicts (both phones changing the same expense) are covered by the instrumented `ExpenseSyncerTest`
against a fake server, not by this manual check.

Android Studio's **App Inspection → Background Task Inspector** shows the sync work, its network
constraint and its retries.

## Known limitation: no user accounts yet

The prototype has no sign-in. The row-level security policies in `supabase/schema.sql` let the
**anon role read, insert and update every row** in `expenses` (hard deletes are blocked; a delete is
a tombstone update). Anyone with the app's anon key can therefore see and change all expenses in the
project. Use a test project only, with no real data.

Per-user data needs Supabase Auth and an owner column checked by the policies. That is future work.

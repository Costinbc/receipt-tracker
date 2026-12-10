# ReceiptTracker

An offline-first Android expense tracker, built for the Mobile Computing course (UPB, 2026–2027).
See [app-idea.md](app-idea.md) for the idea and the planned features.

## Build and run

Open the project in Android Studio and run the `app` configuration, or from a terminal:

```
./gradlew installDebug
./gradlew testDebugUnitTest
```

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

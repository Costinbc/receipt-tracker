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

## Known limitation: no user accounts yet

The prototype has no sign-in. The row-level security policies in `supabase/schema.sql` let the
**anon role read, insert and update every row** in `expenses` (hard deletes are blocked; a delete is
a tombstone update). Anyone with the app's anon key can therefore see and change all expenses in the
project. Use a test project only, with no real data.

Per-user data needs Supabase Auth and an owner column checked by the policies. That is future work.

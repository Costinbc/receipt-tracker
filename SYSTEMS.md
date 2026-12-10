# Systems design note

Where ReceiptTracker keeps its data and does its work, and why.

## What binds?

Connectivity. Expenses are logged at the till, in basement shops and abroad without roaming, so any
step that waits for the network fails when it is needed most. Then privacy: receipts show where
someone shops and what they buy. Then energy: the phone sits in Doze most of the day.

## What will you do?

The phone is the source of truth. Every write goes to Room first and the UI only observes Room, so
adding, editing, browsing and the month total all work offline.

The cloud (Supabase over REST) is a backup and a meeting point for the user's other phones. After
each write, WorkManager queues one sync that runs when a network is available, with exponential
backoff. An hourly sync is the safety net. A sync pushes local changes as upserts by UUID, then
pulls what changed since a server-stamped cursor. Deletes travel as tombstones.

Budget alerts (80% and over) are computed on the phone right after each save, with no network.
Exchange rates are the only cloud-only data. They are fetched once a day and cached with their date.

Receipt reading stays on the phone. Today a unit-tested regex parser finds the total. M3 adds
on-device text recognition (ML Kit) behind a `ReceiptScanner` interface. The photo never leaves the
device.

## What are you giving up?

**Freshness:** another phone sees a change at its next sync, an hour or more under Doze. The Sync
button is the manual way out.

**Merging:** an unsynced local edit is never overwritten by a pull, but if two phones edit the same
expense, the last upload wins the whole row.

**Exact rates:** totals use rates up to a day old, which is small next to a monthly budget.

**Security:** there are no accounts yet; the anon role can read and write every row.

**Some OCR accuracy:** a cloud model may read a crumpled receipt better; the user corrects the form.

## What breaks?

**The network drops mid-sync.** Every step can be repeated: upserts, revisions marked synced only
after the server accepts them, and a cursor that moves only after rows are stored. WorkManager
retries; `ExpenseSyncerTest` covers it.

**A late commit on the server.** Postgres stamps `now()` at the start of the transaction, so a slow
upload can land behind the cursor. The pull re-reads 30 s before it.

**Doze and force-stop.** These delay or cancel background work. The `Application` class schedules it
again on the next start.

**No permission, no rates, a lost phone.** With notifications denied, warnings show only in the app.
With no rates yet, a mixed-currency month says "connect once" instead of a wrong sum. Changes made
since the last sync are lost with the phone.

## What would change your mind?

**Shared budgets** or frequent edits from two phones: move conflicts to the server, with accounts
and field-level merges.

**Wrong totals from on-device OCR:** in M3 we measure accuracy, latency and bytes sent on a fixed
set of receipts. If on-device picks the wrong total too often, add a cloud fallback, used only
online, at low confidence and with consent.

**Battery cost of the hourly sync:** sync less often and on app open. If users notice stale data,
have the server push a message instead of polling.

**Photo sync:** once photos sync, compress them and upload only on unmetered networks.

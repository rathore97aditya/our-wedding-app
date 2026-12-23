# Our Wedding

A small Android app to plan a wedding between two people: functions, tasks, budget and payments,
vendors, guests and shopping. Native Java, no libraries. Two devices sync through one shared file
picked with Android's file picker (for example in Google Drive). No server, no account in the app.

- `core/` has no Android code: `Schema` says what each record holds (like a JPA entity), `Store` is the
  repository (last write wins per record), `Book` is the service layer, `SyncFile` merges with the
  shared file, `Update` reads the version file.
- `Form` and `Screens` build the UI from the schema.
- Tests: `test/CoreTest.java` (plain JVM, needs org.json).
- Build: `sh build.sh <versionCode> <keystore> [seed.json]`.
- Publish an update: `sh publish.sh <versionCode> <keystore> <checkout> "<what changed>"`, then commit
  and push the checkout. Never pass a seed file to a published build.

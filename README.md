# Creditor

A loan book for small lenders: loans, installments, payments, reminder messages and backup.
It keeps records only. It does not offer or arrange loans.

Kotlin, Jetpack Compose, Room, WorkManager. Android 8.0 (API 26) and newer.

| Folder in `app/src/main/java/.../creditor` | What is there |
|---|---|
| `domain` | All the rules: money, schedules, reminders, message templates, backup format. Plain Kotlin, covered by the unit tests. |
| `data` | Database, settings, Google Drive |
| `work` | Daily reminder list and daily backup |
| `ui` | Screens |

- Run the tests: `./gradlew testDebugUnitTest`
- Google Drive needs a one-time setup before linking works: `docs/google-drive-setup.md`
- Publishing: `docs/play-store.md`

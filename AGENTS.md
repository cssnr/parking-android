# Agent Guide

ParKing Android app using Jetpack Compose, Material 3 and Room 3.

To detect when the user leaves their car (disconnects from a bluetooth device) and log their GPS location.

1. User enters/starts car and bluetooth connects automatically
2. User arrives at location and stops car, bluetooth disconnects
3. This is the exact time and location when the car was parked!
4. App gets the exact GPS location and records it to the database

- `app/` - Android app source
- `gradle/libs.versions.toml` - Library versions
- `Taskfile.yml` - [task](https://github.com/go-task/task) commands

## Android

- applicationId = org.cssnr.parking
- minSdk = 26
- targetSdk = 37
- compileSdk = 37

## Commands

ALWAYS use the `task *` commands

| Command        | Purpose                                  |
| -------------- | ---------------------------------------- |
| `task test`    | Run JVM unit tests                       |
| `task lint`    | Gradle Lint - DO NOT RUN                 |
| `task compile` | Compile Kotlin - DO NOT truncate output  |
| `task debug`   | Build debug variant (APK)                |
| `task release` | Build release variant (APK)              |
| `task bundle`  | Build Android App Bundle (AAB)           |
| `task check`   | Prettier check (check non-kotlin files)  |
| `task format`  | Prettier write (format non-kotlin files) |

Do NOT run task lint/compile/debug/release/bundle every turn unless it is REQUIRED!!!

## Testing

To test on a device use the `adb` command. If no devices are running and attached, ask the user to do this!

DO NOT uninstall the application to clear data, use: `adb shell pm clear`

## Keeping AI Chat Context in Sync

When adding, removing, or updating a setting (or permission/tracking logic), keep these files in sync so AI Chat Support stays accurate:

| What changed                        | Files to update                                                                                                                                                           |
| ----------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Setting value or default            | `data/SettingsRepository.kt` or `data/AutomaticRepository.kt` (under `app/src/main/java/org/cssnr/parking/`) — source of truth                                            |
| Setting label or options            | `app/src/main/res/values/strings.xml`, `SettingsScreen.kt` (in `ui/screens/`), and `chat/SupportContextBuilder.kt` (`historyLabels` for Prune History is duplicated here) |
| Auto-collected context sent to AI   | `chat/SupportContextBuilder.kt` (`buildSupportContext` — formats all context fields)                                                                                      |
| Tracking status or permission rules | `ui/AutomaticTrackingStatus.kt` and `data/ParkingRecorder.kt` — mirror logic changes in `chat/SupportContextBuilder.kt`                                                   |
| History summary fields/queries      | `data/db/HistoryDao.kt` and `data/HistoryRepository.kt`                                                                                                                   |

Also, always update:

1. `.github/files/INSTRUCTIONS.md` — setting names, options, defaults, and troubleshooting steps. If context fields change, also update **Auto-Collected Context (In-App Chat)** and **AI Chat Support**. (Bundled into assets automatically by `syncChatKnowledge` in `app/build.gradle.kts`.)
2. `README.md` and `PRIVACY.md` (AI Chat Support sections) — if what data is sent to the chat service changes.

Never include GPS coordinates, street addresses, or Bluetooth MAC addresses in `buildSupportContext`.

After Kotlin changes run `task test`. After Markdown changes run `task format` then `task check`.

# pangkas

_Pangkas_ is Indonesian for to trim. This is a storage scanner for one phone: it shows what is
eating the space, by folder and by type, biggest first, and clears what you choose into a trash
you can undo. AGPL-3.0.

It has no internet permission at all, so nothing it reads can leave the phone.

The roadmap is [ROADMAP.md](ROADMAP.md): one line per item, each pointing at its issue.

## What it shows

- **Free and used**, from the system's own numbers for the volume.
- **By type**: images, video, audio, documents, archives, APKs, other.
- **By folder**, biggest first. Tap a folder to see its own children and files, and choose from
  there.
- **By app**, from Android's per-app measurement: data, cache and the installed APK for every
  app, largest first. Tap an app to open its own storage screen, where Android lets you clear
  its cache.

## Clearing, and what "cleared" actually means

Three actions, and they are not the same thing:

- **Trash** moves the item into Pangkas's own trash on the same volume. That is a rename, so it
  is instant, and anything in the trash can be put back. **The bytes stay on the phone.**
- **Empty trash** deletes what is in there for good. That is the step that gives the space back,
  and it cannot be undone.
- **Delete** skips the trash and frees the space immediately, after a confirmation.

So "in the trash" and "free" are two different numbers, and the app shows both instead of
pretending the first is the second. On a phone that is short of space that difference is the
whole point: trashing 2 GB does not give you 2 GB today.

## Two measurements, because Android keeps them apart

Android closes one app's private directories to every other app, so a file scan cannot see
`Android/data` even with all-files access. Those folders are often where the space goes.

- The **file scan** needs Android's all-files access. It reads names and sizes under shared
  storage, and it skips `Android/data` and `Android/obb` because asking for them only produces
  errors. How many folders refused to open is shown at the bottom of the scan.
- The **per-app measurement** needs usage access. It asks Android for each app's own numbers,
  which is the only way to see inside `Android/data`.

The app never presents one number as the other. See
[docs/android-14-storage.md](docs/android-14-storage.md) for what the platform allows, with
sources.

## Permissions, and why

| permission | why |
|---|---|
| `MANAGE_EXTERNAL_STORAGE` | the file scan: names and sizes across shared storage, and moving or deleting what you choose. Granted on a system settings screen, not a dialog |
| `PACKAGE_USAGE_STATS` | the per-app measurement. Granted the same way, from the Apps screen |
| `QUERY_ALL_PACKAGES` | naming the apps that measurement returns |

There is no `INTERNET` permission. There is no analytics, no account, no sync.

## Honest limits

- **`Android/data` and `Android/obb` of other apps cannot be read.** Not by this app, not by any
  app on Android 11 and later. Their size comes from the per-app measurement instead, and their
  contents can only be cleared from that app's own screen.
- **The trash is Pangkas's own, not the system's.** Android's system trash covers media only and
  holds the bytes for a system-defined period before deleting them, which is the opposite of what
  you need when the phone is full. See issue
  [#5](https://github.com/irvan-putra/pangkas/issues/5).
- **The trash lives inside Pangkas's own app storage**, so uninstalling Pangkas deletes whatever
  is still in it. Empty it or put things back first.
- **Moving to the trash is instant only on the same volume.** An item on another volume is
  copied, which needs room for the copy while the phone is already full.
- **One volume is scanned**: the primary shared storage. An SD card is not scanned yet
  ([#1](https://github.com/irvan-putra/pangkas/issues/1)).
- **Android 11 and up.** All-files access does not exist before that.
- **No signed release yet** ([#3](https://github.com/irvan-putra/pangkas/issues/3)). The APK in
  the CI artifacts is a debug build.

## Build and check

- `gradle testDebugUnitTest lintDebug assembleDebug` (JDK 17, Android SDK 35).
- CI (`.github/workflows/build.yml`): unit tests, Android Lint, the debug APK, the launcher icon
  check, and the rendered screens as artifacts.
- The screens are rendered in tests at the target phone's size (Galaxy A24, 411x891dp) and
  written to `app/build/outputs/ui/`, so a layout that is wrong can be seen.

---

Built with AI assistance (Instinct). Not everything has been reviewed by Irvan.

# pangkas

_Pangkas_ is Indonesian for to trim. This is a storage scanner for one phone: it shows what is
eating the space, by folder and by type, biggest first, and moves what you choose into one
visible folder you empty yourself in your file app. AGPL-3.0.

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

## Moving things out, the Marie Kondo way

There is one action: **Move**. It moves what you chose into a single visible folder at the top of
your storage:

    /storage/emulated/0/Pangkas

Pangkas never deletes anything. There is no delete button, no empty-trash button and no in-app
restore, because the deletion is yours to make in your file app:

- **To free the space**, open that folder in the system file app and delete what is in it.
- **To change your mind**, move the item back out of that folder.
- **Nothing is overwritten.** A name already in the folder gets a number, the way file apps do
  (`photo.jpg`, `photo (2).jpg`).

The app still shows two numbers, because they are not the same number: what is sitting in the
Pangkas folder, and what is actually free. Moving a file there does not free a byte; it only
decides. On a phone that is short of space, that difference is the whole point.

A move inside one volume is a rename, so it needs no free space at all and is instant. The copy
fallback only exists for an item on another volume, which this version does not scan.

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
- **Pangkas cannot free space by itself.** It moves, and the deleting happens in your file app.
  That is deliberate: one app that both measures and destroys is a worse trade than a folder you
  can see.
- **The Pangkas folder is yours, not the app's.** It is plain shared storage, so it survives
  uninstalling Pangkas, and nothing in it disappears with the app.
- **Media moved there can show up again in your gallery**, because the folder is ordinary shared
  storage and the system indexes it. Pangkas cannot hide files from other apps.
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

# What Android 14 lets a storage scanner do

Written for Pangkas on 2026-12-20, checked against the Android developer documentation the same
day. It is here so the app's compromises are decisions with a source, not guesses.

## All-files access

`MANAGE_EXTERNAL_STORAGE`, granted from a system settings screen
(`Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION`) and read back with
`Environment.isExternalStorageManager()`.

What it grants:

- read and write access to all files in shared storage, by direct file path
- access to the `MediaStore.Files` table
- the root of a USB OTG drive and of an SD card
- write access to all internal storage directories **except** `/Android/data/`, `/sdcard/Android`
  and most of its subdirectories

What it does not grant, at any point: **another app's private directory**. Those live under
`Android/data/` on a storage volume and stay closed to every other app. So a scan cannot see
them, and Pangkas skips `Android/data` and `Android/obb` instead of collecting permission errors
for every one.

Source: <https://developer.android.com/training/data-storage/manage-all-files>

## The per-app measurement

`StorageStatsManager.queryStatsForPackage()` returns an app's data, cache and APK bytes, and it
does include the app's `Android/data` contents. It needs usage access
(`PACKAGE_USAGE_STATS` through the app-ops check), which the user grants on a system screen.
That is why Pangkas has two measurements rather than one: the file scan sees files, this sees
apps, and neither sees what the other sees.

The per-app list is also the only place Pangkas can point at the space inside another app's
private directory: tapping an app opens that app's own storage screen, where Android offers
"clear cache".

## Android's own trash, and why Pangkas does not use it

`MediaStore.createTrashRequest()` asks the user to move a group of **media** items to the
device's trash. The documentation says items in the trash "are permanently deleted after a
system-defined time period". Two consequences matter here:

- It covers media that MediaStore indexes. Documents, archives, APKs and folders have no system
  trash at all.
- Until that period ends, the item is in the trash rather than gone. Moving 2 GB there is undo
  and safety, not 2 GB of free space today.

Pangkas needs the undo *and* the space, and it needs both for every kind of file, so it keeps its
own trash: a rename into a directory on the same volume, restorable, and emptied on demand. The
cost is stated in the README: it lives inside Pangkas's app storage, so uninstalling Pangkas
deletes whatever is still in it.

Sources: <https://developer.android.com/training/data-storage/shared/media>
(see "Manage groups of media files"), <https://developer.android.com/about/versions/11/privacy/storage>

## What Android 14 changed that does not apply here

Android 14's Selected Photos Access (`READ_MEDIA_VISUAL_USER_SELECTED`) lets a user give an app
only some of their photos. It applies to apps that read media through `MediaStore` with the
granular media permissions. Pangkas reads files by path under all-files access and does not
request `READ_MEDIA_*` at all, so it neither needs the permission nor gets a partial library.

Source: <https://developer.android.com/about/versions/14/changes/partial-photo-video-access>

## Why minSdk is 30

All-files access arrived in Android 11 (API 30), and it is the app. Below that there is nothing
to scan with, so the app does not install there rather than installing and doing nothing.

## Volume and path details that bite

- Shared storage is `/storage/emulated/0`; a card is `/storage/XXXX-XXXX`. The trash keeps one
  directory per volume so a move is a rename, and falls back to copy-then-delete only across
  volumes.
- `File.listFiles()` returns `null` for a directory the app may not read, and an empty array for
  one that is empty. Pangkas counts the first as unreadable and says how many.

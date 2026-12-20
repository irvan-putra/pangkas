# Roadmap

Ideas and gaps, one line each, each pointing at its issue. Built work is in the README, not here.

- **Scan a second volume (SD card).** The scan covers primary shared storage only. The trash
  already picks a directory per volume, so the move side is ready. Issue
  [#1](https://github.com/irvan-putra/pangkas/issues/1).
- **Home-screen widget with free space.** A 1x1 counter of free space, and a wider size showing
  the biggest folder, in the family's widget style. Issue
  [#2](https://github.com/irvan-putra/pangkas/issues/2).
- **Signed release APK.** Debug only so far: needs the family signing workflow and the release
  gate. Issue [#3](https://github.com/irvan-putra/pangkas/issues/3).
- **Coverage and mutation gates at 100%.** Unit tests cover the scan, the tree, the trash and the
  formatting. The Android glue (permissions, per-app reader, the screens) is covered only by the
  three render tests. Issue [#4](https://github.com/irvan-putra/pangkas/issues/4).
- **Offer Android's own media trash as an option.** `MediaStore.createTrashRequest` exists for
  media, and it is not used here. Issue [#5](https://github.com/irvan-putra/pangkas/issues/5).
- **Find duplicate files.** Same-size candidates compared by content hash, to clear the second
  copy instead of the only one. Issue [#6](https://github.com/irvan-putra/pangkas/issues/6).

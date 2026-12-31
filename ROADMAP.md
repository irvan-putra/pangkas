# Roadmap

Ideas and gaps, one line each, each pointing at its issue. Built work is in the README, not here.

- **Scan a second volume (SD card).** The scan covers primary shared storage only. The Pangkas
  folder is already chosen per volume, so the move side works on a card too. Issue
  [#1](https://github.com/irvan-putra/pangkas/issues/1).
- **Home-screen widget with free space.** A 1x1 counter of free space, and a wider size showing
  the biggest folder, in the family's widget style. Issue
  [#2](https://github.com/irvan-putra/pangkas/issues/2).
- **Signed release APK.** Debug only so far: needs the family signing workflow and the release
  gate. Issue [#3](https://github.com/irvan-putra/pangkas/issues/3).
- **Coverage and mutation gates at 100%.** Unit tests cover the scan, the tree, the folder moves and the
  formatting. The Android glue (permissions, per-app reader, the screens) is covered only by the
  three render tests. Issue [#4](https://github.com/irvan-putra/pangkas/issues/4).
- **Open the Pangkas folder in the file app.** The path is shown as selectable text; a button that
  opens the folder in whatever file app is installed would save a copy-paste. Issue
  [#7](https://github.com/irvan-putra/pangkas/issues/7).
- **Find duplicate files.** Same-size candidates compared by content hash, to clear the second
  copy instead of the only one. Issue [#6](https://github.com/irvan-putra/pangkas/issues/6).
- **Mutation testing.** The app's JVM unit tests get a PIT gate, and the web side a Stryker one. Issue [#8](https://github.com/irvan-putra/pangkas/issues/8).

**The app**

- [Home-screen widget with free space](https://github.com/irvan-putra/pangkas/issues/2)
- [Find duplicate files](https://github.com/irvan-putra/pangkas/issues/6)
- [Open the Pangkas folder in the file app](https://github.com/irvan-putra/pangkas/issues/7)

**Coverage and checks**

- [Coverage and mutation gates at 100%](https://github.com/irvan-putra/pangkas/issues/4)
- [Mutation testing: PIT on the JVM unit tests, the gate and the first measurement](https://github.com/irvan-putra/pangkas/issues/8)
- [Coverage gate red: passed on 0166d9fa and failed on the next head](https://github.com/irvan-putra/pangkas/issues/9)

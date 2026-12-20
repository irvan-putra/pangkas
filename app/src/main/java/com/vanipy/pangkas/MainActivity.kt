package com.vanipy.pangkas

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.Executors

/**
 * One screen at a time, rebuilt on every change: a phone that is short of space does not need a
 * bigger app, and a list of a few dozen rows is cheap to build again.
 */
open class MainActivity : Activity() {

    private enum class Screen { WALK, HOME, FOLDER, APPS, SET_ASIDE }

    private val worker = Executors.newSingleThreadExecutor()

    private lateinit var title: TextView
    private lateinit var nav: android.widget.Button
    private lateinit var subtitle: TextView
    private lateinit var status: TextView
    private lateinit var body: LinearLayout
    private lateinit var actions: LinearLayout
    private lateinit var setAside: PangkasFolder

    private var screen = Screen.WALK
    private var folderPath: String? = null
    private var outcome: ScanOutcome? = null
    private var usage: AppUsageResult? = null
    private var scanning = false
    private var walk: Walk? = null
    private var collecting = false
    private var previewToken = 0
    private var stale = false
    private val selected = LinkedHashSet<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = primaryRoot() ?: File("/storage/emulated/0")
        setAside = PangkasFolder(File(root, PangkasFolder.FOLDER_NAME))
        setContentView(buildShell())
        render()
    }

    override fun onResume() {
        super.onResume()
        if (allFilesGranted() && walk == null && !collecting) startWalk()
        if (allFilesGranted() && outcome == null && !scanning) startScan()
        render()
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }

    // ---- shell -------------------------------------------------------------------------

    private fun buildShell(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(Views.dp(this@MainActivity, 18), Views.dp(this@MainActivity, 16), Views.dp(this@MainActivity, 18), 0)
        }
        title = Views.text(this, "pangkas", 22f, Views.INK, bold = true)
        subtitle = Views.text(this, "", 13f, Views.MUTED)
        status = Views.text(this, "", 13f, Views.MUTED).apply {
            setPadding(0, Views.dp(this@MainActivity, 6), 0, Views.dp(this@MainActivity, 6))
        }
        body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroller = ScrollView(this).apply { addView(body) }
        // The action bar stays at the bottom, above the system navigation, so acting on a choice
        // never means scrolling back up a long list.
        actions = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, Views.dp(this@MainActivity, 8), 0, Views.dp(this@MainActivity, 10))
        }
        // Navigation belongs in the header with the title, not floating between content blocks.
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        headerRow.addView(title, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        nav = Views.button(this, "← Back") { }.apply { visibility = View.GONE }
        headerRow.addView(nav)
        root.addView(headerRow)
        root.addView(subtitle)
        root.addView(status)
        root.addView(scroller, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(actions)
        return root
    }

    // ---- state -------------------------------------------------------------------------

    private fun startScan() {
        val root = primaryRoot() ?: return
        scanning = true
        status.text = "Scanning ${root.absolutePath}…"
        worker.execute {
            val walker = ScanWalker(onProgress = { files, bytes ->
                runOnUiThread { status.text = "Scanning… ${files} files, ${Bytes.format(bytes)}" }
            })
            val result = walker.scan(root)
            runOnUiThread {
                scanning = false
                outcome = result
                stale = false
                selected.clear()
                render()
            }
        }
    }

    /** Collects what the walk offers, off the main thread. */
    private fun startWalk() {
        val root = primaryRoot() ?: return
        collecting = true
        status.text = "Looking for the biggest things on the phone…"
        worker.execute {
            val candidates = Walk.collect(root)
            val ordered = Walk.arrange(candidates, ORDER)
            runOnUiThread {
                collecting = false
                walk = Walk(ordered)
                render()
            }
        }
    }

    private fun startUsageRead() {
        if (!usageGranted()) return
        status.text = "Reading app sizes…"
        worker.execute {
            val result = AppUsageReader(this).read()
            runOnUiThread {
                usage = result
                render()
            }
        }
    }

    private fun primaryRoot(): File? = Environment.getExternalStorageDirectory()

    /** Overridable so the screen tests can render past the permission gate. */
    protected open fun allFilesGranted(): Boolean = StorageAccess.canReadAllFiles()

    protected open fun usageGranted(): Boolean = StorageAccess.hasUsageAccess(this)

    // ---- render ------------------------------------------------------------------------

    private fun render() {
        body.removeAllViews()
        actions.removeAllViews()
        nav.visibility = View.GONE
        previewToken++
        if (!allFilesGranted()) {
            subtitle.text = "needs access to your files"
            status.text = ""
            renderPermission()
            return
        }
        when (screen) {
            Screen.WALK -> renderWalk()
            Screen.HOME -> renderHome()
            Screen.FOLDER -> renderFolder(folderPath ?: return renderHome())
            Screen.APPS -> renderApps()
            Screen.SET_ASIDE -> renderSetAside()
        }
    }

    private fun renderPermission() {
        subtitle.text = "needs access to your files"
        body.addView(Views.text(this, "To measure what is using your storage, pangkas needs Android's all-files access. Nothing leaves the phone: the app has no internet permission at all.", 15f))
        body.addView(Views.button(this, "Allow access to files") {
            startActivity(StorageAccess.allFilesIntent(this))
        }, topMargin(14))
        body.addView(Views.text(this, "Android keeps two of these. All-files access lets pangkas see files. Usage access, asked for later on the Apps screen, lets it read Android's own per-app sizes.", 13f, Views.MUTED), topMargin(10))
    }

    private fun renderWalk() {
        subtitle.text = "one thing at a time"
        val session = walk
        if (session == null) {
            status.text = if (collecting) status.text else "Nothing to walk through yet."
            body.addView(Views.button(this, "Start the walk") { startWalk() }, topMargin(8))
            return
        }
        nav.visibility = View.VISIBLE
        nav.text = "\u2190 Sizes"
        nav.setOnClickListener {
            screen = Screen.HOME
            render()
        }
        val item = session.current()
        if (session.finished || item == null) {
            renderWalkSummary(session)
            return
        }
        status.text = "${session.position + 1} of ${session.total} · ${session.letGoCount} let go, ${Bytes.format(session.letGoBytes)}"
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, Views.dp(this@MainActivity, 26), 0, 0)
        }
        card.addView(Views.text(this, item.kind.label.lowercase().removeSuffix("s"), 13f, Views.MUTED))
        card.addView(Views.text(this, item.name, 22f, Views.INK, bold = true), topMargin(6))
        var previewNote: TextView? = null
        if (PreviewLoader.wantsPreview(item.kind)) {
            val image = ImageView(this).apply {
                adjustViewBounds = true
                scaleType = ImageView.ScaleType.FIT_CENTER
                maxHeight = (resources.displayMetrics.heightPixels * 0.42).toInt()
            }
            card.addView(image, topMargin(12))
            previewNote = Views.text(this, "", 12.5f, Views.MUTED)
            loadPreview(item, image, previewNote)
        }
        card.addView(Views.text(this, Bytes.format(item.sizeBytes), 34f, Views.ACCENT, bold = true), topMargin(10))
        previewNote?.let { card.addView(it, topMargin(4)) }
        card.addView(Views.text(this, File(item.path).parent ?: item.path, 12.5f, Views.MUTED), topMargin(10))
        card.addView(
            Views.text(
                this,
                DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(item.modifiedAtMillis)),
                12.5f,
                Views.MUTED,
            ),
            topMargin(2),
        )
        body.addView(card)

        actions.addView(Views.text(this, "Letting go moves it to the Pangkas folder. Nothing is deleted.", 12f, Views.MUTED))
        actions.addView(
            buttonRow(
                Views.button(this, "Keep it") { session.keep(); render() },
                Views.button(this, "Let it go") { letGo(item) },
            ),
            topMargin(4),
        )
    }

    /** Hands one file to another app: the share sheet only, no account and no Drive API. */
    private fun share(file: File) {
        val uri = PangkasProvider.uriFor(this, file)
        val type = contentResolver.getType(uri) ?: "application/octet-stream"
        val send = Intent(Intent.ACTION_SEND).apply {
            this.type = type
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(send, "Send ${file.name}"))
    }

    /** Loads the picture off the main thread; a slow video frame must not freeze the walk. */
    private fun loadPreview(item: WalkCandidate, image: ImageView, note: TextView) {
        val token = previewToken
        worker.execute {
            val result = PreviewLoader().load(File(item.path), item.kind)
            runOnUiThread {
                if (token != previewToken) return@runOnUiThread
                val bitmap = result.bitmap
                if (bitmap != null) {
                    image.setImageBitmap(bitmap)
                    note.visibility = View.GONE
                } else {
                    image.visibility = View.GONE
                    note.text = result.note ?: "no preview for this file"
                }
            }
        }
    }

    private fun renderWalkSummary(session: Walk) {
        status.text = "that is the end of the walk"
        body.addView(Views.text(this, "Done.", 22f, Views.INK, bold = true), topMargin(20))
        body.addView(
            Views.text(this, "${session.letGoCount} let go, ${Bytes.format(session.letGoBytes)}. ${session.keptCount} kept.", 16f),
            topMargin(10),
        )
        body.addView(
            Views.text(
                this,
                "Nothing has been deleted. To get that space back, open the Pangkas folder in your file app and delete what is in it.",
                14f,
            ),
            topMargin(12),
        )
        body.addView(Views.text(this, setAside.folder.absolutePath, 13f, Views.INK).apply { setTextIsSelectable(true) }, topMargin(6))
        actions.addView(buttonRow(Views.button(this, "Walk again") { walk = null; startWalk(); render() }), topMargin(4))
    }

    private fun letGo(item: WalkCandidate) {
        val session = walk ?: return
        actions.removeAllViews()
        actions.addView(Views.text(this, "Moving ${item.name}\u2026", 13f, Views.MUTED))
        worker.execute {
            val moved = try {
                setAside.move(File(item.path))
                true
            } catch (error: Exception) {
                false
            }
            runOnUiThread {
                session.letGo(moved)
                stale = true
                if (!moved) Toast.makeText(this, "Could not move ${item.name}", Toast.LENGTH_LONG).show()
                render()
            }
        }
    }

    private fun renderHome() {
        val result = outcome
        subtitle.text = "what is using the space"
        if (result == null) {
            status.text = if (scanning) status.text else "Not scanned yet."
            body.addView(Views.button(this, "Scan now") { startScan() }, topMargin(8))
            return
        }
        val root = primaryRoot()
        val total = result.tree.totalBytes
        status.text = buildString {
            append("${files(result.tree.fileCount)} in ${Bytes.format(total)}, scanned in ${result.elapsedMillis / 1000.0} s")
            if (stale) append(" · storage changed since, rescan")
        }

        val stat = root?.let { StatFs(it.path) }
        if (stat != null && stat.totalBytes > 0) {
            val free = stat.availableBytes
            val capacity = stat.totalBytes
            val used = capacity - free
            val card = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            card.addView(Views.text(this, "${Bytes.format(free)} free of ${Bytes.format(capacity)}", 17f, Views.INK, bold = true))
            card.addView(Views.bar(this, Bytes.fraction(used, capacity), Views.MUTED), topMargin(6))
            card.addView(Views.text(this, "${Bytes.format(used)} used by everything on the phone", 12.5f, Views.MUTED), topMargin(4))
            body.addView(card)
        }

        body.addView(
            evenButtonRow(
                Views.button(this, "Walk") { screen = Screen.WALK; render() },
                Views.button(this, "Rescan") { startScan() },
                Views.button(this, "Apps") { screen = Screen.APPS; render() },
                Views.button(this, "Folder") { screen = Screen.SET_ASIDE; render() },
            ),
            topMargin(12),
        )

        section("By type")
        for (kind in FileKind.entries) {
            val bytes = result.tree.typeTotals[kind] ?: continue
            body.addView(Views.statRow(this, kind.label, "", Bytes.format(bytes), Bytes.fraction(bytes, total)))
        }

        section("Folders, biggest first")
        for (folder in result.tree.topLevel().filterNot { it.name == "Android" }.take(25)) {
            val row = Views.statRow(this, folder.name, files(folder.fileCount), Bytes.format(folder.totalBytes), Bytes.fraction(folder.totalBytes, total))
            row.setOnClickListener { open(folder.path) }
            body.addView(row)
        }

        body.addView(
            Views.text(this, "The Android folder is left out above: its readable parts are named under Messaging apps, and its unreadable parts are measured on the Apps screen.", 12.5f, Views.MUTED),
            topMargin(10),
        )

        renderMessagingApps(root)

        if (result.unreadable.isNotEmpty()) {
            section("Could not read")
            body.addView(Views.text(this, "${result.unreadable.size} folders refused to open. The biggest are usually other apps' private folders, which Android closes to every app; their size is on the Apps screen.", 13f, Views.MUTED))
        }
        body.addView(Views.text(this, "Android's own per-app storage is measured separately on the Apps screen, because a file scan is not allowed inside Android/data.", 13f, Views.MUTED), topMargin(16))
    }

    /** The messaging apps that hide their files, with what can honestly be seen of each. */
    private fun renderMessagingApps(root: File?) {
        if (root == null) return
        val present = MessagingApps.present(
            installed = { packageName -> isInstalled(packageName) },
            folderExists = { path -> File(root, path).exists() },
        )
        if (present.isEmpty()) return
        section("Messaging apps")
        val tree = outcome?.tree
        for (app in present) {
            val folder = MessagingApps.folderFor(root, app)
            if (app.readable && folder != null) {
                val bytes = tree?.folder(folder.absolutePath)?.totalBytes
                val row = Views.statRow(
                    this,
                    app.label,
                    if (bytes == null) "media folder" else "media folder",
                    if (bytes == null) "" else Bytes.format(bytes),
                    null,
                )
                row.setOnClickListener { open(folder.absolutePath) }
                body.addView(row)
            } else {
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(0, Views.dp(this@MainActivity, 10), 0, Views.dp(this@MainActivity, 6))
                }
                row.addView(Views.text(this, app.label, 15f))
                row.addView(
                    Views.text(this, "Android closes this app's folder to every app, even with all-files access, so its files cannot be listed here.", 12.5f, Views.MUTED),
                )
                row.addView(Views.button(this, "Open ${app.label} storage") {
                    startActivity(StorageAccess.appInfoIntent(this, app.packageName))
                })
                body.addView(row)
            }
        }
    }

    private fun isInstalled(packageName: String): Boolean = try {
        packageManager.getPackageInfo(packageName, 0)
        true
    } catch (missing: android.content.pm.PackageManager.NameNotFoundException) {
        false
    }

    private fun renderFolder(path: String) {
        val tree = outcome?.tree
        val folder = tree?.folder(path)
        subtitle.text = folder?.let { "${files(it.fileCount)}, ${Bytes.format(it.totalBytes)}" } ?: path
        status.text = tree?.root?.let { root -> path.removePrefix(root.path).trim('/').ifEmpty { root.name } } ?: path
        nav.visibility = View.VISIBLE
        nav.text = "← Up"
        nav.setOnClickListener {
            val parent = File(path).parent
            if (parent == null || tree == null || !parent.startsWith(tree.root.path)) {
                screen = Screen.HOME
                render()
            } else {
                open(parent)
            }
        }
        if (folder == null) {
            body.addView(Views.text(this, "That folder is not in the last scan.", 14f, Views.MUTED), topMargin(10))
            return
        }

        val chosen = selected.size
        val chosenBytes = selected.sumOf { setAside.sizeOf(File(it)) }
        actions.addView(
            Views.text(
                this,
                if (chosen == 0) "Nothing chosen yet" else "$chosen chosen, ${Bytes.format(chosenBytes)}",
                13f,
                if (chosen == 0) Views.MUTED else Views.INK,
                bold = chosen > 0,
            ),
        )
        actions.addView(
            buttonRow(
                Views.button(this, if (chosen > 0) "Move ($chosen)" else "Move") { confirmMove() }.apply { isEnabled = chosen > 0 },
                Views.button(this, "Clear") { selected.clear(); render() }.apply { isEnabled = chosen > 0 },
            ),
            topMargin(4),
        )

        for (child in folder.children.sortedByDescending { it.totalBytes }) {
            body.addView(
                Views.pickRow(
                    context = this,
                    label = child.name,
                    detail = "folder · ${files(child.fileCount)}",
                    size = Bytes.format(child.totalBytes),
                    checked = selected.contains(child.path),
                    onCheck = { chosen -> toggle(child.path, chosen) },
                    onOpen = { open(child.path) },
                ),
            )
        }

        val files = File(path).listFiles()?.filter { it.isFile }?.sortedByDescending { it.length() } ?: emptyList()
        val shown = files.take(200)
        for (file in shown) {
            body.addView(
                Views.pickRow(
                    context = this,
                    label = file.name,
                    detail = FileKind.of(file.name).label.lowercase(),
                    size = Bytes.format(file.length()),
                    checked = selected.contains(file.absolutePath),
                    onCheck = { chosen -> toggle(file.absolutePath, chosen) },
                    onOpen = null,
                ),
            )
        }
        if (files.size > shown.size) {
            body.addView(Views.text(this, "Showing the 200 biggest of ${files.size} files here.", 12.5f, Views.MUTED), topMargin(8))
        }
    }

    private fun renderApps() {
        subtitle.text = "measured by Android, per app"
        if (!usageGranted()) {
            status.text = ""
            body.addView(Views.text(this, "Android keeps each app's size to itself. To show it, pangkas needs usage access, which you grant on the next screen.", 15f))
            body.addView(Views.button(this, "Allow usage access") { startActivity(StorageAccess.usageAccessIntent()) }, topMargin(12))
            return
        }
        val result = usage
        if (result == null) {
            status.text = "Reading app sizes…"
            startUsageRead()
            return
        }
        status.text = "${result.apps.size} apps, ${Bytes.format(result.totalBytes)}" +
            if (result.unreadable > 0) " · ${result.unreadable} could not be measured" else ""
        body.addView(Views.button(this, "Refresh") { usage = null; startUsageRead() })
        val total = result.totalBytes
        for (app in result.apps.take(60)) {
            val row = Views.statRow(
                this,
                app.label,
                "${app.packageName} · cache ${Bytes.format(app.cacheBytes)}",
                Bytes.format(app.totalBytes),
                Bytes.fraction(app.totalBytes, total),
            )
            row.setOnClickListener { startActivity(StorageAccess.appInfoIntent(this, app.packageName)) }
            body.addView(row)
        }
        body.addView(Views.text(this, "Tap an app to open its own storage screen, where Android lets you clear its cache.", 12.5f, Views.MUTED), topMargin(10))
    }

    private fun renderSetAside() {
        subtitle.text = "what you have decided to let go of"
        val entries = setAside.entries()
        val bytes = entries.sumOf { it.sizeBytes }
        status.text = "${items(entries.size)}, ${Bytes.format(bytes)} still on the phone"
        body.addView(
            Views.text(
                this,
                "Pangkas cannot delete anything. To get this space back, open the folder below in your file app and delete what is in it. To keep something after all, move it back out of that folder.",
                14f,
            ),
        )
        body.addView(
            Views.text(this, setAside.folder.absolutePath, 13f, Views.INK).apply { setTextIsSelectable(true) },
            topMargin(6),
        )
        nav.visibility = View.VISIBLE
        nav.text = "← Back"
        nav.setOnClickListener {
            screen = Screen.HOME
            render()
        }
        if (entries.isEmpty()) {
            body.addView(Views.text(this, "Nothing has been moved here yet.", 15f, Views.MUTED), topMargin(8))
            return
        }
        val format = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
        for (entry in entries) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, Views.dp(this@MainActivity, 8), 0, Views.dp(this@MainActivity, 8))
            }
            row.addView(Views.text(this, entry.file.name, 15f))
            row.addView(Views.text(this, "${Bytes.format(entry.sizeBytes)} · ${format.format(Date(entry.movedAtMillis))}", 12f, Views.MUTED))
            if (entry.file.isFile) {
                row.addView(Views.button(this, "Share") { share(entry.file) })
            } else {
                row.addView(Views.text(this, "A folder cannot go through the share sheet. Share the files inside it, or upload it from Drive.", 12f, Views.MUTED))
            }
            body.addView(row)
        }
    }

    // ---- actions -----------------------------------------------------------------------

    private fun open(path: String) {
        screen = Screen.FOLDER
        folderPath = path
        render()
    }

    private fun toggle(path: String, chosen: Boolean) {
        if (chosen) selected.add(path) else selected.remove(path)
        render()
    }

    private fun confirmMove() {
        val paths = selected.toList()
        if (paths.isEmpty()) return
        val bytes = paths.sumOf { setAside.sizeOf(File(it)) }
        AlertDialog.Builder(this)
            .setTitle("Move ${paths.size} items into the Pangkas folder?")
            .setMessage(
                "They go to ${setAside.folder.absolutePath}, and ${Bytes.format(bytes)} stays on the phone until you delete them in your file app. " +
                    "Pangkas cannot delete anything, and nothing is overwritten: a name already there gets a number.",
            )
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Move") { _, _ -> moveToPangkas(paths) }
            .show()
    }

    private fun moveToPangkas(paths: List<String>) {
        status.text = "Moving ${paths.size} items into the Pangkas folder…"
        worker.execute {
            var moved = 0
            val failures = ArrayList<String>()
            for (path in paths) {
                try {
                    setAside.move(File(path))
                    moved++
                } catch (error: Exception) {
                    failures.add("${File(path).name}: ${error.message}")
                }
            }
            runOnUiThread {
                selected.clear()
                stale = true
                screen = Screen.SET_ASIDE
                render()
                if (failures.isNotEmpty()) {
                    Toast.makeText(this, "$moved moved, ${failures.size} failed", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun sizeOf(file: File): Long =
        if (file.isDirectory) file.walkTopDown().filter { it.isFile }.sumOf { it.length() } else file.length()

    // ---- small helpers -----------------------------------------------------------------

    /** Which order the walk runs in. One constant, so his answer changes one line. */
    private val ORDER = WalkOrder.KIND

    private fun files(count: Int): String = if (count == 1) "1 file" else "$count files"

    private fun items(count: Int): String = if (count == 1) "1 item" else "$count items"

    private fun section(label: String) {
        body.addView(Views.text(this, label, 13f, Views.MUTED, bold = true).apply {
            setPadding(0, Views.dp(this@MainActivity, 20), 0, Views.dp(this@MainActivity, 2))
        })
    }

    /** Buttons that share the width equally and keep their labels on one line at phone width. */
    private fun evenButtonRow(vararg buttons: View): View =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.START
            for (button in buttons) {
                (button as android.widget.Button).apply {
                    textSize = 13f
                    minWidth = 0
                    minimumWidth = 0
                    setPadding(Views.dp(this@MainActivity, 4), paddingTop, Views.dp(this@MainActivity, 4), paddingBottom)
                }
                addView(button, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            }
        }

    private fun buttonRow(vararg buttons: View): View =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.START
            for (button in buttons) addView(button)
        }

    private fun topMargin(dp: Int): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = Views.dp(this@MainActivity, dp)
        }
}

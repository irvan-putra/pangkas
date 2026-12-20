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

    private enum class Screen { HOME, FOLDER, APPS, TRASH }

    private val worker = Executors.newSingleThreadExecutor()

    private lateinit var title: TextView
    private lateinit var subtitle: TextView
    private lateinit var status: TextView
    private lateinit var body: LinearLayout
    private lateinit var trash: FileTrash

    private var screen = Screen.HOME
    private var folderPath: String? = null
    private var outcome: ScanOutcome? = null
    private var usage: AppUsageResult? = null
    private var scanning = false
    private var stale = false
    private val selected = LinkedHashSet<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        trash = FileTrash(trashDirs(), TrashLog(File(filesDir, "trash.log")))
        setContentView(buildShell())
        render()
    }

    override fun onResume() {
        super.onResume()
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
        root.addView(title)
        root.addView(subtitle)
        root.addView(status)
        root.addView(scroller, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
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

    private fun trashDirs(): List<File> {
        val dirs = getExternalFilesDirs("trash").mapNotNull { it }
        return if (dirs.isEmpty()) listOf(File(filesDir, "trash")) else dirs
    }

    // ---- render ------------------------------------------------------------------------

    private fun render() {
        body.removeAllViews()
        if (!allFilesGranted()) {
            subtitle.text = "needs access to your files"
            status.text = ""
            renderPermission()
            return
        }
        when (screen) {
            Screen.HOME -> renderHome()
            Screen.FOLDER -> renderFolder(folderPath ?: return renderHome())
            Screen.APPS -> renderApps()
            Screen.TRASH -> renderTrash()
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

        body.addView(buttonRow(
            Views.button(this, "Rescan") { startScan() },
            Views.button(this, "Apps") { screen = Screen.APPS; render() },
            Views.button(this, "Trash (${trash.entries().size})") { screen = Screen.TRASH; render() },
        ), topMargin(12))

        section("By type")
        for (kind in FileKind.entries) {
            val bytes = result.tree.typeTotals[kind] ?: continue
            body.addView(Views.statRow(this, kind.label, "", Bytes.format(bytes), Bytes.fraction(bytes, total)))
        }

        section("Folders, biggest first")
        for (folder in result.tree.topLevel().take(25)) {
            val row = Views.statRow(this, folder.name, files(folder.fileCount), Bytes.format(folder.totalBytes), Bytes.fraction(folder.totalBytes, total))
            row.setOnClickListener { open(folder.path) }
            body.addView(row)
        }

        if (result.unreadable.isNotEmpty()) {
            section("Could not read")
            body.addView(Views.text(this, "${result.unreadable.size} folders refused to open. The biggest are usually other apps' private folders, which Android closes to every app; their size is on the Apps screen.", 13f, Views.MUTED))
        }
        body.addView(Views.text(this, "Android's own per-app storage is measured separately on the Apps screen, because a file scan is not allowed inside Android/data.", 13f, Views.MUTED), topMargin(16))
    }

    private fun renderFolder(path: String) {
        val tree = outcome?.tree
        val folder = tree?.folder(path)
        subtitle.text = folder?.let { "${files(it.fileCount)}, ${Bytes.format(it.totalBytes)}" } ?: path
        status.text = tree?.root?.let { root -> path.removePrefix(root.path).trim('/').ifEmpty { root.name } } ?: path
        val crumbs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        crumbs.addView(Views.button(this, "← Up") {
            val parent = File(path).parent
            if (parent == null || tree == null || !parent.startsWith(tree.root.path)) screen = Screen.HOME else open(parent)
            render()
        })
        body.addView(crumbs)
        if (folder == null) {
            body.addView(Views.text(this, "That folder is not in the last scan.", 14f, Views.MUTED), topMargin(10))
            return
        }

        val chosen = selected.size
        val actionRow = buttonRow(
            Views.button(this, if (chosen > 0) "Trash ($chosen)" else "Trash") { confirmTrash() }.apply { isEnabled = chosen > 0 },
            Views.button(this, if (chosen > 0) "Delete ($chosen)" else "Delete") { confirmDelete() }.apply { isEnabled = chosen > 0 },
            Views.button(this, "Clear") { selected.clear(); render() }.apply { isEnabled = chosen > 0 },
        )
        body.addView(Views.text(this, if (chosen == 0) "Nothing chosen yet" else "$chosen chosen", 13f, Views.MUTED), topMargin(12))
        body.addView(actionRow, topMargin(4))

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

    private fun renderTrash() {
        subtitle.text = "kept on the phone until you empty it"
        val entries = trash.entries()
        val bytes = entries.sumOf { it.sizeBytes }
        status.text = "${entries.size} items, ${Bytes.format(bytes)} still on the phone"
        if (entries.isEmpty()) {
            body.addView(Views.text(this, "The trash is empty.", 15f, Views.MUTED))
            return
        }
        body.addView(Views.text(this, "Nothing here has given your space back yet. Emptying the trash is the step that does, and it cannot be undone.", 14f))
        body.addView(buttonRow(
            Views.button(this, "Empty trash (${Bytes.format(bytes)})") { confirmEmpty() },
            Views.button(this, "Back") { screen = Screen.HOME; render() },
        ), topMargin(10))
        val format = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
        for (entry in entries.sortedByDescending { it.trashedAtMillis }) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, Views.dp(this@MainActivity, 8), 0, Views.dp(this@MainActivity, 8))
            }
            row.addView(Views.text(this, File(entry.originalPath).name, 15f))
            row.addView(Views.text(this, "${Bytes.format(entry.sizeBytes)} · ${format.format(Date(entry.trashedAtMillis))} · ${entry.originalPath}", 12f, Views.MUTED))
            row.addView(Views.button(this, "Put it back") { restore(entry) })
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

    private fun confirmTrash() {
        val paths = selected.toList()
        if (paths.isEmpty()) return
        val bytes = paths.sumOf { sizeOf(File(it)) }
        AlertDialog.Builder(this)
            .setTitle("Move ${paths.size} items to the trash?")
            .setMessage("${Bytes.format(bytes)} stays on the phone until you empty the trash. You can put anything back from there.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Move") { _, _ -> moveToTrash(paths) }
            .show()
    }

    private fun moveToTrash(paths: List<String>) {
        status.text = "Moving ${paths.size} items to the trash…"
        worker.execute {
            var moved = 0
            val failures = ArrayList<String>()
            for (path in paths) {
                try {
                    trash.move(File(path), System.currentTimeMillis())
                    moved++
                } catch (error: Exception) {
                    failures.add("${File(path).name}: ${error.message}")
                }
            }
            runOnUiThread {
                selected.clear()
                stale = true
                screen = Screen.TRASH
                render()
                if (failures.isNotEmpty()) {
                    Toast.makeText(this, "$moved moved, ${failures.size} failed", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun confirmDelete() {
        val paths = selected.toList()
        if (paths.isEmpty()) return
        val bytes = paths.sumOf { sizeOf(File(it)) }
        AlertDialog.Builder(this)
            .setTitle("Delete ${paths.size} items for good?")
            .setMessage("${Bytes.format(bytes)} is freed immediately and this cannot be undone. The trash is the reversible choice.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete") { _, _ -> deleteNow(paths) }
            .show()
    }

    private fun deleteNow(paths: List<String>) {
        status.text = "Deleting…"
        worker.execute {
            var freed = 0L
            var failed = 0
            for (path in paths) {
                val file = File(path)
                val size = sizeOf(file)
                val gone = if (file.isDirectory) file.deleteRecursively() else file.delete()
                if (gone) freed += size else failed++
            }
            val freedBytes = freed
            runOnUiThread {
                selected.clear()
                stale = true
                Toast.makeText(this, "Freed ${Bytes.format(freedBytes)}${if (failed > 0) ", $failed failed" else ""}", Toast.LENGTH_LONG).show()
                render()
            }
        }
    }

    private fun confirmEmpty() {
        val entries = trash.entries()
        val bytes = entries.sumOf { it.sizeBytes }
        AlertDialog.Builder(this)
            .setTitle("Empty the trash?")
            .setMessage("This deletes ${entries.size} items (${Bytes.format(bytes)}) for good and frees that space now. It cannot be undone.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Empty") { _, _ ->
                worker.execute {
                    val result = trash.empty()
                    runOnUiThread {
                        stale = true
                        Toast.makeText(this, "Freed ${Bytes.format(result.freedBytes)}", Toast.LENGTH_LONG).show()
                        render()
                    }
                }
            }
            .show()
    }

    private fun restore(entry: TrashEntry) {
        worker.execute {
            val restored = trash.restore(entry)
            runOnUiThread {
                stale = true
                if (!restored) Toast.makeText(this, "That item was already gone from the trash", Toast.LENGTH_LONG).show()
                render()
            }
        }
    }

    private fun sizeOf(file: File): Long =
        if (file.isDirectory) file.walkTopDown().filter { it.isFile }.sumOf { it.length() } else file.length()

    // ---- small helpers -----------------------------------------------------------------

    private fun files(count: Int): String = if (count == 1) "1 file" else "$count files"

    private fun section(label: String) {
        body.addView(Views.text(this, label, 13f, Views.MUTED, bold = true).apply {
            setPadding(0, Views.dp(this@MainActivity, 20), 0, Views.dp(this@MainActivity, 2))
        })
    }

    private fun buttonRow(vararg buttons: View): LinearLayout =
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

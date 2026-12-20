package com.vanipy.pangkas

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Environment
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/** A MainActivity that has not been granted file access, for the permission screen. */
class DeniedMainActivity : MainActivity() {
    override fun allFilesGranted(): Boolean = false
    override fun usageGranted(): Boolean = false
}

/** A MainActivity that is allowed past the permission gate, so the screens can be drawn. */
class GrantedMainActivity : MainActivity() {
    override fun allFilesGranted(): Boolean = true
    override fun usageGranted(): Boolean = false
}

/**
 * Renders the screens at the target phone's size (Galaxy A24: 411x891dp) and writes the PNGs,
 * so a layout that is wrong can be seen instead of guessed at from the code.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class UiRenderTest {

    private fun render(view: View, name: String): File {
        val width = View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY)
        val height = View.MeasureSpec.makeMeasureSpec(2340, View.MeasureSpec.EXACTLY)
        view.measure(width, height)
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        val bitmap = Bitmap.createBitmap(view.measuredWidth, view.measuredHeight, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val directory = File("build/outputs/ui").apply { mkdirs() }
        val file = File(directory, name)
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }

    /** Clicks the row whose label is [label], the way a finger would. */
    private fun clickRow(view: View, label: String): Boolean {
        if (view is TextView && view.text?.toString() == label) {
            val row = view.parent?.parent as? View ?: return false
            row.performClick()
            return true
        }
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                if (clickRow(view.getChildAt(index), label)) return true
            }
        }
        return false
    }

    private fun idle(millis: Long) {
        val until = System.currentTimeMillis() + millis
        while (System.currentTimeMillis() < until) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
    }

    @Test
    fun `renders the permission screen before access is granted`() {
        val activity = Robolectric.buildActivity(DeniedMainActivity::class.java).setup().get()
        idle(200)
        val file = render(activity.window.decorView, "permission.png")
        assertTrue(file.length() > 0)
    }

    @Test
    fun `renders a scan of a real folder tree`() {
        val root = Environment.getExternalStorageDirectory()
        fun put(path: String, bytes: Int) {
            val file = File(root, path)
            file.parentFile.mkdirs()
            file.writeBytes(ByteArray(bytes))
        }
        put("DCIM/Camera/IMG_0001.jpg", 4_000_000)
        put("DCIM/Camera/VID_0002.mp4", 90_000_000)
        put("Download/lease.pdf", 2_500_000)
        put("WhatsApp/Media/WhatsApp Video/clip.mp4", 40_000_000)
        put("Music/song.mp3", 6_000_000)
        put("Documents/notes.txt", 12_000)

        val activity = Robolectric.buildActivity(GrantedMainActivity::class.java).setup().get()
        idle(3_000)
        val home = render(activity.window.decorView, "home.png")
        assertTrue("home screen was not rendered", home.length() > 0)

        assertTrue("DCIM row was not found", clickRow(activity.window.decorView, "DCIM"))
        idle(300)
        val folder = render(activity.window.decorView, "folder.png")
        assertTrue("folder screen was not rendered", folder.length() > 0)
    }
}

package com.vanipy.pangkas

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import java.io.File
import java.io.FileNotFoundException

/**
 * A read-only window onto the Pangkas folder, so a file can go to another app through the share
 * sheet without handing out a `file://` path (which Android has refused since 7.0).
 *
 * It is deliberately narrow: read-only, nothing but files inside the Pangkas folder, and every
 * request is checked against the canonical folder path, so a crafted URI cannot climb out with
 * `..` or a symlink. It adds no permission and no account; the only thing it exposes is a file the
 * user already chose to park there.
 */
class PangkasProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw SecurityException("Pangkas only shares files read-only")
        val file = resolve(uri) ?: throw FileNotFoundException("not a Pangkas file: $uri")
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        val file = resolve(uri) ?: return null
        val columns = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        val cursor = MatrixCursor(columns)
        cursor.addRow(
            columns.map { column ->
                when (column) {
                    OpenableColumns.DISPLAY_NAME -> file.name
                    OpenableColumns.SIZE -> file.length()
                    else -> null
                }
            }.toTypedArray(),
        )
        return cursor
    }

    override fun getType(uri: Uri): String {
        val name = resolve(uri)?.name ?: return "application/octet-stream"
        val extension = name.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "application/octet-stream"
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException("read-only")
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("read-only")
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("read-only")

    private fun resolve(uri: Uri): File? {
        val context = context ?: return null
        val root = File(Environment.getExternalStorageDirectory(), PangkasFolder.FOLDER_NAME)
        val relative = uri.pathSegments.joinToString("/")
        return inside(root, File(root, relative))
    }

    companion object {
        const val AUTHORITY = "com.vanipy.pangkas.files"

        /** A file inside [root], or null when the path is missing, outside it, or a directory. */
        fun inside(root: File, candidate: File): File? {
            val rootPath = root.canonicalPath + File.separator
            val path = try {
                candidate.canonicalPath
            } catch (error: java.io.IOException) {
                return null
            }
            if (!path.startsWith(rootPath)) return null
            val file = File(path)
            if (!file.isFile) return null
            return file
        }

        fun uriFor(context: Context, file: File): Uri {
            val root = File(Environment.getExternalStorageDirectory(), PangkasFolder.FOLDER_NAME)
            val relative = file.canonicalPath.removePrefix(root.canonicalPath + File.separator)
            return Uri.Builder().scheme("content").authority(AUTHORITY).appendPath(relative).build()
        }
    }
}

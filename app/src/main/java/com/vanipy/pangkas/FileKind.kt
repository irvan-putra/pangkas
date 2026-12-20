package com.vanipy.pangkas

/**
 * What a file is, by extension. Only media kinds are offered to the system trash on Android,
 * and Pangkas does not use that trash at all (see README), so this is for the by-type summary
 * and for the icon next to a file name.
 */
enum class FileKind(val label: String, val media: Boolean) {
    IMAGE("Images", true),
    VIDEO("Video", true),
    AUDIO("Audio", true),
    DOCUMENT("Documents", false),
    ARCHIVE("Archives", false),
    APK("APKs", false),
    OTHER("Other", false);

    companion object {
        private val BY_EXTENSION: Map<String, FileKind> = buildMap {
            fun add(kind: FileKind, vararg extensions: String) {
                for (extension in extensions) put(extension, kind)
            }
            add(IMAGE, "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "avif", "dng", "tif", "tiff")
            add(VIDEO, "mp4", "m4v", "mkv", "mov", "avi", "3gp", "webm", "mts", "ts")
            add(AUDIO, "mp3", "m4a", "aac", "ogg", "opus", "wav", "flac", "amr", "mid", "wma")
            add(
                DOCUMENT,
                "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv", "epub",
                "rtf", "odt", "ods", "odp", "json", "xml",
            )
            add(ARCHIVE, "zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz", "iso", "jar")
            add(APK, "apk", "apks", "xapk", "aab")
        }

        fun of(fileName: String): FileKind {
            val dot = fileName.lastIndexOf('.')
            if (dot < 0 || dot == fileName.length - 1) return OTHER
            return BY_EXTENSION[fileName.substring(dot + 1).lowercase()] ?: OTHER
        }
    }
}

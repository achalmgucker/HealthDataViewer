package de.achalmgucker.healthdataviewer.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/**
 * Passes a GPX file to other apps. The file lives only in the app's cache and is shared solely
 * when the user taps a button, via the Android chooser.
 */
object RouteSharing {

    private const val MIME_GPX = "application/gpx+xml"

    /** Writes [content] as [fileName] to the cache (older exports are deleted). */
    fun writeGpx(context: Context, fileName: String, content: String): Uri {
        val dir = File(context.cacheDir, "routes").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, fileName).apply { writeText(content) }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    /** Opens the file in an app that can display GPX (e.g. OsmAnd, Google Earth). */
    fun open(context: Context, uri: Uri, chooserTitle: String) {
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, MIME_GPX)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    /** Shares the file, e.g. by e-mail, messenger or with Komoot. */
    fun share(context: Context, uri: Uri, chooserTitle: String) {
        val intent = Intent(Intent.ACTION_SEND)
            .setType(MIME_GPX)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}

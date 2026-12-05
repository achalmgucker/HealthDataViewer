package de.achalmgucker.healthdataviewer.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/**
 * Gibt eine GPX-Datei an andere Apps weiter. Die Datei liegt nur im Cache der App und wird
 * ausschließlich auf Knopfdruck des Nutzers über das Android-Auswahlmenü geteilt.
 */
object RouteSharing {

    private const val MIME_GPX = "application/gpx+xml"

    /** Schreibt [content] als [fileName] in den Cache (ältere Exporte werden gelöscht). */
    fun writeGpx(context: Context, fileName: String, content: String): Uri {
        val dir = File(context.cacheDir, "routes").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, fileName).apply { writeText(content) }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    /** Öffnet die Datei in einer App, die GPX anzeigen kann (z. B. OsmAnd, Google Earth). */
    fun open(context: Context, uri: Uri, chooserTitle: String) {
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, MIME_GPX)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    /** Teilt die Datei, z. B. per Mail, Messenger oder an Komoot. */
    fun share(context: Context, uri: Uri, chooserTitle: String) {
        val intent = Intent(Intent.ACTION_SEND)
            .setType(MIME_GPX)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}

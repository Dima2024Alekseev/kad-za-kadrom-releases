package com.example.kadzakadrom

import android.app.Activity
import android.content.Intent
import android.webkit.JavascriptInterface
import androidx.core.content.FileProvider
import java.io.File

class ExportBridge(private val activity: Activity) {

    @JavascriptInterface
    fun exportJson(jsonString: String) {
        try {
            val cacheDir = File(activity.cacheDir, "backups").apply { mkdirs() }
            val file = File(cacheDir, "kad-za-kadrom-backup.json")
            file.writeText(jsonString, Charsets.UTF_8)

            val uri = FileProvider.getUriForFile(
                activity,
                "${activity.packageName}.fileprovider",
                file
            )

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            val chooser = Intent.createChooser(intent, "Сохранить резервную копию").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            activity.startActivity(chooser)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}

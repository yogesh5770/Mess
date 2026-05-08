package com.mess.app.user.update

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Environment
import androidx.core.content.FileProvider
import java.io.File

object UpdateHelper {
    private var downloadId: Long = -1
    
    private fun getDirectDownloadUrl(url: String): String {
        return try {
            if (url.contains("drive.google.com") || url.contains("drive.usercontent.google.com") || url.contains("docs.google.com")) {
                val fileId = when {
                    url.contains("id=") -> url.split("id=")[1].split("&")[0]
                    url.contains("/file/d/") -> url.split("/file/d/")[1].split("/")[0].split("?")[0]
                    url.contains("/d/") -> url.split("/d/")[1].split("/")[0].split("?")[0]
                    else -> ""
                }
                if (fileId.isNotEmpty()) {
                    // This is the official Google endpoint for direct file downloading
                    "https://drive.google.com/uc?id=$fileId&export=download"
                } else url
            } else url
        } catch (e: Exception) { url }
    }

    fun startUpdate(context: Context, url: String): Long {
        val fileName = "MessAppUpdate.apk"
        val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val directUrl = getDirectDownloadUrl(url)
        
        val directory = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        val downloadFile = File(directory, fileName)
        if (downloadFile.exists()) downloadFile.delete()

        val request = DownloadManager.Request(Uri.parse(directUrl))
            .setTitle("Downloading Mess App Update")
            .setDescription("Updating to latest version...")
            .setMimeType("application/vnd.android.package-archive")
            .addRequestHeader("User-Agent", "Mozilla/5.0 (Android; Mobile; rv:100.0) Gecko/100.0 Firefox/100.0") // Helps bypass some bot detection
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationUri(Uri.fromFile(downloadFile))
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(true)

        return downloadManager.enqueue(request)
    }

    fun installApk(context: Context) {
        val fileName = "MessAppUpdate.apk"
        val directory = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        val downloadFile = File(directory, fileName)
        
        if (downloadFile.exists()) {
            // Check if file is reasonably large (at least 1MB)
            if (downloadFile.length() < 1024 * 1024) {
                android.widget.Toast.makeText(context, "Download failed or corrupted. Check Drive link permissions.", android.widget.Toast.LENGTH_LONG).show()
                return
            }

            val fileUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                downloadFile
            )

            val intent = Intent(Intent.ACTION_VIEW)
            intent.setDataAndType(fileUri, "application/vnd.android.package-archive")
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(intent)
        } else {
            android.widget.Toast.makeText(context, "Download not found. Please try again.", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
}

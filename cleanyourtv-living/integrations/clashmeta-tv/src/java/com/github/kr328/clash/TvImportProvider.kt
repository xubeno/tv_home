/* GPL-3.0-only. Private ADB import pipe, protected by android.permission.DUMP. */
package com.github.kr328.clash

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.Bundle
import java.io.File
import java.io.FileNotFoundException

/** Never exposes an HTTP listener or puts a configuration in shared storage. */
class TvImportProvider : ContentProvider() {
    override fun onCreate() = true
    override fun getType(uri: Uri) = if (uri.path == "/subscription") "application/json" else "application/yaml"
    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val app = requireNotNull(context)
        app.enforceCallingPermission(android.Manifest.permission.DUMP, "Private TV import status")
        if (method != "status") return null
        val prefs = TvWakeSupport.prefs(app)
        return Bundle().apply {
            putBoolean("pending", File(app.filesDir, "tv-pending-import.yaml").exists())
            putBoolean("validated", prefs.getBoolean("tv_private_import_passed", false))
            putBoolean("failed", prefs.getBoolean("tv_private_import_failed", false))
            putBoolean("subscriptionPending", File(app.filesDir, "tv-pending-subscription.json").exists())
            putBoolean("subscriptionValidated", prefs.getBoolean("tv_private_subscription_passed", false))
            putBoolean("subscriptionFailed", prefs.getBoolean("tv_private_subscription_failed", false))
        }
    }
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val subscription = uri.path == "/subscription"
        if ((!subscription && uri.path != "/configuration") || mode != "w") throw FileNotFoundException("Unsupported import operation")
        val app = requireNotNull(context)
        val filename = if (subscription) "tv-pending-subscription.json" else "tv-pending-import.yaml"
        val pipe = ParcelFileDescriptor.createReliablePipe()
        Thread({
            val temp = File(app.filesDir, "$filename.part")
            try {
                ParcelFileDescriptor.AutoCloseInputStream(pipe[0]).use { input ->
                    temp.outputStream().use { output ->
                        val bytes = ByteArray(32768)
                        var total = 0
                        while (true) {
                            val count = input.read(bytes)
                            if (count < 0) break
                            total += count
                            require(total <= if (subscription) 65536 else 8 * 1024 * 1024) { "Import too large" }
                            output.write(bytes, 0, count)
                        }
                        require(total > 0) { "Empty configuration" }
                    }
                }
                val dest = File(app.filesDir, filename)
                check(temp.renameTo(dest))
            } catch (_: Exception) {
                temp.delete()
            }
        }, "TV private configuration import").start()
        return pipe[1]
    }
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
}

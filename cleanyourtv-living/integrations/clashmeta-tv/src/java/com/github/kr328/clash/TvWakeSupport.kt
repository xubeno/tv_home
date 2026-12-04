/* GPL-3.0-only. Resume only a manually started session in the same Android boot. */
package com.github.kr328.clash

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.VpnService
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import com.github.kr328.clash.common.constants.Intents
import com.github.kr328.clash.remote.StatusClient
import com.github.kr328.clash.service.PreferenceProvider
import com.github.kr328.clash.util.startClashService

internal object TvWakeSupport {
    private var installed = false
    fun prefs(context: Context) = PreferenceProvider.createSharedPreferencesFromContext(context)
    fun boot(context: Context) = Settings.Global.getInt(context.contentResolver, "boot_count", -1)
    fun requested(context: Context, wanted: Boolean) {
        // A local hint lets the embedded Home avoid starting the VPN process just to read preferences.
        context.getSharedPreferences("tv_vpn_wake", Context.MODE_PRIVATE).edit()
            .putBoolean("wanted", wanted).putInt("boot", boot(context)).apply()
        prefs(context).edit().putBoolean("tv_wanted", wanted).putInt("tv_boot", boot(context))
            .putLong("tv_handled_off", prefs(context).getLong("tv_screen_off", 0)).apply()
    }
    fun resume(context: Context) {
        val p = prefs(context)
        if (!TvPolicy.mayResume(p.getBoolean("tv_wanted", false), p.getBoolean("tv_resume_on_wake", true),
                p.getInt("tv_boot", -1), boot(context), p.getLong("tv_screen_off", 0), p.getLong("tv_handled_off", 0))) return
        // A wake event never grants VPN permission or starts a new boot's session.
        if (VpnService.prepare(context) != null) return
        if (StatusClient(context).currentProfile() == null) context.startClashService()
        p.edit().putLong("tv_handled_off", p.getLong("tv_screen_off", 0)).apply()
    }
    fun install(context: Context) {
        if (installed) return
        installed = true
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                when (intent.action) {
                    Intent.ACTION_SCREEN_OFF -> prefs(c).edit().putLong("tv_screen_off", SystemClock.elapsedRealtime()).apply()
                    Intent.ACTION_SCREEN_ON -> resume(c)
                    Intents.ACTION_CLASH_REQUEST_STOP -> if (!prefs(c).getBoolean("tv_restart", false)) requested(c, false)
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intents.ACTION_CLASH_REQUEST_STOP)
        }
        if (Build.VERSION.SDK_INT >= 33) context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") context.registerReceiver(receiver, filter)
    }
}

/** Explicit same-signature wake hint from the desktop, with no credentials in the intent. */
class TvWakeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == context.packageName + ".TV_WAKE") runCatching { TvWakeSupport.resume(context) }
    }
}

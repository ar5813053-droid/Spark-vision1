package com.skvision.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Base64
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream

/**
 * Phase 11: local-only notification mirror into VR.
 * Does not upload content. Respects notification access permission.
 */
class SkNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        instance = this
        Log.i(TAG, "listener connected")
        pushEvent("nl-connected", "")
    }

    override fun onListenerDisconnected() {
        instance = null
        Log.i(TAG, "listener disconnected")
        pushEvent("nl-disconnected", "")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null || sbn.isOngoing) return
        try {
            val json = sbnToJson(sbn, includeIcon = true)
            pushEvent("nl-posted", json.toString())
        } catch (e: Exception) {
            Log.w(TAG, "posted parse failed", e)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) return
        try {
            val o = JSONObject()
            o.put("key", sbn.key)
            o.put("id", sbn.id)
            o.put("pkg", sbn.packageName)
            pushEvent("nl-removed", o.toString())
        } catch (_: Exception) {}
    }

    fun dismissKey(key: String) {
        try {
            cancelNotification(key)
        } catch (e: Exception) {
            Log.w(TAG, "dismiss failed", e)
        }
    }

    fun activeJson(): String {
        return try {
            val arr = JSONArray()
            activeNotifications?.forEach { sbn ->
                if (!sbn.isOngoing) {
                    try { arr.put(sbnToJson(sbn, includeIcon = false)) } catch (_: Exception) {}
                }
            }
            arr.toString()
        } catch (_: Exception) {
            "[]"
        }
    }

    private fun sbnToJson(sbn: StatusBarNotification, includeIcon: Boolean): JSONObject {
        val n = sbn.notification
        val extras = n.extras
        val title = extras?.getCharSequence("android.title")?.toString() ?: ""
        val text = extras?.getCharSequence("android.text")?.toString()
            ?: extras?.getCharSequence("android.bigText")?.toString()
            ?: ""
        val o = JSONObject()
        o.put("key", sbn.key)
        o.put("id", sbn.id)
        o.put("pkg", sbn.packageName)
        o.put("postTime", sbn.postTime)
        o.put("title", title.take(120))
        o.put("text", text.take(200))
        var appName = sbn.packageName
        try {
            val ai = packageManager.getApplicationInfo(sbn.packageName, 0)
            appName = packageManager.getApplicationLabel(ai).toString()
        } catch (_: Exception) {}
        o.put("app", appName.take(40))
        if (includeIcon) {
            try {
                val icon = n.getLargeIcon()?.loadDrawable(this)
                    ?: n.smallIcon?.loadDrawable(this)
                    ?: packageManager.getApplicationIcon(sbn.packageName)
                o.put("icon", drawableToB64(icon, 48))
            } catch (_: Exception) {
                o.put("icon", "")
            }
        } else {
            o.put("icon", "")
        }
        return o
    }

    private fun drawableToB64(d: Drawable?, size: Int): String {
        if (d == null) return ""
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        d.setBounds(0, 0, size, size)
        d.draw(c)
        val bos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 80, bos)
        bmp.recycle()
        return Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)
    }

    companion object {
        private const val TAG = "SkNotifListener"
        @Volatile var instance: SkNotificationListener? = null
        @Volatile var eventSink: ((String, String) -> Unit)? = null

        fun pushEvent(event: String, detail: String) {
            eventSink?.invoke(event, detail)
        }

        fun isEnabled(ctx: Context): Boolean {
            val cn = ComponentName(ctx, SkNotificationListener::class.java)
            val flat = Settings.Secure.getString(ctx.contentResolver, "enabled_notification_listeners")
            return flat?.split(":")?.any {
                ComponentName.unflattenFromString(it)?.equals(cn) == true
                        || it.contains(ctx.packageName)
            } == true
        }

        fun openSettings(ctx: Context) {
            val i = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
        }
    }
}

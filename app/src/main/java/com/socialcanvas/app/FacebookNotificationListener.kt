package com.socialcanvas.app

import android.app.Notification
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import org.json.JSONArray
import org.json.JSONObject

data class CapturedNotification(
    val key: String,
    val source: String,
    val title: String,
    val text: String,
    val whenMillis: Long
)

internal object NotificationCaptureStore {
    private const val PREFS = "socialcanvas_notification_capture"
    private const val ITEMS = "items"
    private const val MAX_ITEMS = 100

    fun read(context: Context): List<CapturedNotification> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(ITEMS, "[]") ?: "[]"
        val array = runCatching { JSONArray(raw) }.getOrElse { JSONArray() }
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                add(CapturedNotification(
                    item.optString("key"),
                    item.optString("source"),
                    item.optString("title"),
                    item.optString("text"),
                    item.optLong("when")
                ))
            }
        }
    }

    fun add(context: Context, item: CapturedNotification) {
        val all = read(context).filterNot { it.key == item.key }.toMutableList()
        all.add(0, item)
        val array = JSONArray()
        all.take(MAX_ITEMS).forEach {
            array.put(JSONObject().put("key", it.key).put("source", it.source)
                .put("title", it.title).put("text", it.text).put("when", it.whenMillis))
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(ITEMS, array.toString()).apply()
    }
}

class FacebookNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val source = when (sbn.packageName) {
            "com.facebook.katana" -> "Facebook"
            "com.facebook.orca" -> "Messenger"
            else -> return
        }
        val extras = sbn.notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT))?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return
        NotificationCaptureStore.add(
            this,
            CapturedNotification(sbn.key, source, title, text, sbn.postTime)
        )
    }
}

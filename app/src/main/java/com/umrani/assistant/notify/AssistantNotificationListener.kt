package com.umrani.assistant.notify

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Intent
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Receives every notification on the phone (after the user grants
 * notification access once) and keeps the recent ones in [NotificationStore]
 * so the assistant can read them aloud and reply by voice.
 */
class AssistantNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        try {
            if (sbn == null) return
            // Skip our own notifications and ongoing/system noise.
            if (sbn.packageName == packageName) return
            val notification = sbn.notification ?: return
            if (notification.flags and Notification.FLAG_ONGOING_EVENT != 0) return

            val extras = notification.extras
            val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
            val text = (extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: extras?.getCharSequence(Notification.EXTRA_TEXT))
                ?.toString()?.trim().orEmpty()
            if (title.isEmpty() && text.isEmpty()) return

            val appLabel = try {
                val pm = packageManager
                pm.getApplicationLabel(pm.getApplicationInfo(sbn.packageName, 0)).toString()
            } catch (_: Exception) {
                sbn.packageName
            }

            NotificationStore.add(
                StoredNotification(
                    packageName = sbn.packageName,
                    appLabel = appLabel,
                    title = title,
                    text = text,
                    timeMillis = sbn.postTime,
                    notification = notification
                )
            )
        } catch (_: Exception) {
            // A malformed notification must never crash the listener.
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        // Recent notifications are kept for reading even after dismissal;
        // the store trims itself to the latest entries.
    }
}

/** One remembered notification, including its actions for voice replies. */
data class StoredNotification(
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val timeMillis: Long,
    val notification: Notification
)

/**
 * In-memory store of the latest notifications. Nothing is written to disk,
 * so notification content never leaves the phone or survives a restart.
 */
object NotificationStore {

    private const val MAX_KEPT = 20
    private val items = ArrayDeque<StoredNotification>()

    @Synchronized
    fun add(item: StoredNotification) {
        // Replace an identical earlier entry (chat apps repost updates).
        items.removeAll {
            it.packageName == item.packageName && it.title == item.title && it.text == item.text
        }
        items.addLast(item)
        while (items.size > MAX_KEPT) items.removeFirst()
    }

    /** Readable summary of the last five notifications, newest first. */
    @Synchronized
    fun recentSummary(): String {
        if (items.isEmpty()) {
            return "There are no recent notifications. " +
                "If this seems wrong, please check that notification access is allowed for the assistant."
        }
        val timeFormat = SimpleDateFormat("h:mm a", Locale.US)
        val recent = items.toList().takeLast(5).reversed()
        val lines = recent.map { item ->
            val who = when {
                item.title.isNotEmpty() -> "${item.appLabel}, from ${item.title}"
                else -> item.appLabel
            }
            val body = if (item.text.isNotEmpty()) ": ${item.text}" else ""
            "$who at ${timeFormat.format(Date(item.timeMillis))}$body"
        }
        return "Your latest notifications: " + lines.joinToString(". ") + "."
    }

    /**
     * Sends a voice reply through the matching notification's reply action
     * (the same mechanism Android Auto uses). [appOrSender] is matched
     * against the app name and the notification title/sender.
     */
    @Synchronized
    fun reply(appOrSender: String, message: String): String {
        val query = appOrSender.trim().lowercase(Locale.US)
        if (message.isBlank()) return "What should the reply say?"
        if (items.isEmpty()) return "There are no recent notifications to reply to."

        // Newest first; prefer a notification that actually has a reply action.
        val candidates = items.toList().reversed().filter { item ->
            query.isEmpty() ||
                item.appLabel.lowercase(Locale.US).contains(query) ||
                item.title.lowercase(Locale.US).contains(query) ||
                item.packageName.lowercase(Locale.US).contains(query.replace(" ", ""))
        }
        if (candidates.isEmpty()) {
            return "I could not find a recent notification from $appOrSender."
        }
        for (item in candidates) {
            val action = item.notification.actions?.firstOrNull { act ->
                !act.remoteInputs.isNullOrEmpty()
            } ?: continue
            val remoteInput = action.remoteInputs?.firstOrNull() ?: continue
            return try {
                val results = Bundle()
                results.putCharSequence(remoteInput.resultKey, message)
                val fillIn = Intent()
                RemoteInput.addResultsToIntent(arrayOf(remoteInput), fillIn, results)
                action.actionIntent.send(null, 0, fillIn)
                val who = if (item.title.isNotEmpty()) item.title else item.appLabel
                "Reply sent to $who on ${item.appLabel}."
            } catch (e: PendingIntent.CanceledException) {
                "That notification is no longer active, so the reply could not be sent."
            } catch (e: Exception) {
                "I could not send the reply: ${e.message ?: "unknown error"}"
            }
        }
        return "The latest notification from $appOrSender does not support direct replies."
    }
}

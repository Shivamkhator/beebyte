package com.BeeByte.app.core.events

import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.util.Log
import com.BeeByte.app.core.model.ActivityEventSink
import com.BeeByte.app.core.model.ActivityId
import com.BeeByte.app.core.model.NotificationActionController
import com.BeeByte.app.core.model.NotificationActionSpec
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

internal data class StoredNotificationEntry(
    val contentIntent: PendingIntent?,
    val actionsById: Map<String, Notification.Action>
)

internal object NotificationRegistry {
    private val entries = ConcurrentHashMap<String, StoredNotificationEntry>()
    @Volatile
    private var listenerRef: WeakReference<NotificationListenerService>? = null

    fun attachListener(service: NotificationListenerService) {
        listenerRef = WeakReference(service)
    }

    fun detachListener(service: NotificationListenerService) {
        if (listenerRef?.get() === service) {
            listenerRef = null
        }
    }

    fun put(key: String, notification: Notification): List<NotificationActionSpec> {
        val actionMap = linkedMapOf<String, Notification.Action>()
        val specs = notification.actions.orEmpty().mapIndexedNotNull { index, action ->
            val title = action.title?.toString()?.trim().orEmpty()
            if (title.isEmpty() || action.actionIntent == null) return@mapIndexedNotNull null
            val id = index.toString()
            actionMap[id] = action
            NotificationActionSpec(
                id = id,
                title = title,
                hasRemoteInput = !action.remoteInputs.isNullOrEmpty()
            )
        }
        entries[key] = StoredNotificationEntry(
            contentIntent = notification.contentIntent,
            actionsById = actionMap
        )
        return specs
    }

    fun remove(key: String) {
        entries.remove(key)
    }

    fun clear() {
        entries.clear()
    }

    fun get(key: String): StoredNotificationEntry? = entries[key]

    fun cancelSystemNotification(key: String) {
        runCatching { listenerRef?.get()?.cancelNotification(key) }
    }
}

/**
 * Executes notification-backed actions (open source app, fire button/inline reply, dismiss, OTP copy).
 */
@Singleton
class NotificationActionStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val activitySink: ActivityEventSink
) : NotificationActionController {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private fun allowedBalOptions(): Bundle? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                )
                .toBundle()
        } else {
            null
        }

    override fun openNotification(notificationKey: String) {
        val pendingIntent = NotificationRegistry.get(notificationKey)?.contentIntent ?: return
        runCatching {
            val opts = allowedBalOptions()
            if (opts != null) {
                pendingIntent.send(context, 0, null, null, null, null, opts)
            } else {
                pendingIntent.send()
            }
        }.onFailure {
            Log.w(TAG, "Failed to open notification contentIntent for $notificationKey", it)
        }
    }

    override fun triggerAction(notificationKey: String, actionId: String, replyText: String?) {
        val action = NotificationRegistry.get(notificationKey)?.actionsById?.get(actionId) ?: return
        val pendingIntent = action.actionIntent ?: return
        val opts = allowedBalOptions()
        runCatching {
            val remoteInputs = action.remoteInputs
            if (!remoteInputs.isNullOrEmpty() && !replyText.isNullOrBlank()) {
                val fillIn = Intent()
                val bundle = Bundle()
                for (input in remoteInputs) {
                    bundle.putCharSequence(input.resultKey, replyText)
                }
                RemoteInput.addResultsToIntent(remoteInputs, fillIn, bundle)
                if (opts != null) {
                    pendingIntent.send(context, 0, fillIn, null, null, null, opts)
                } else {
                    pendingIntent.send(context, 0, fillIn)
                }
            } else {
                if (opts != null) {
                    pendingIntent.send(context, 0, null, null, null, null, opts)
                } else {
                    pendingIntent.send()
                }
            }
        }.onFailure {
            Log.w(TAG, "Failed to trigger notification action $actionId", it)
        }
    }

    override fun dismissNotification(notificationKey: String, activityId: ActivityId) {
        if (notificationKey.isNotBlank()) {
            NotificationRegistry.cancelSystemNotification(notificationKey)
            RichNotificationBus.remove(notificationKey)
            NavigationNotificationBus.remove(notificationKey)
        }
        scope.launch {
            activitySink.removeActivity(activityId)
        }
    }

    override fun copyText(label: String, text: String) {
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    private companion object {
        const val TAG = "BeeByteNotifActions"
    }
}

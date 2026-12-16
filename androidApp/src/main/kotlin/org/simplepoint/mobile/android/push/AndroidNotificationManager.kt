package org.simplepoint.mobile.android.push

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import org.simplepoint.mobile.android.MainActivity
import org.simplepoint.mobile.android.R
import org.simplepoint.mobile.core.push.IncomingNotificationAlert
import org.simplepoint.mobile.core.push.IncomingNotificationKind

/**
 * Manages native Android notification channels, runtime permission checks, system notification
 * posting for incoming real-time SSE / reconciled alerts, and safe tap-to-open deep-link intents.
 */
object AndroidNotificationManager {

    const val CHANNEL_URGENT = "sp_notifications_urgent"
    const val CHANNEL_GENERAL = "sp_notifications_general"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val urgent = NotificationChannel(
            CHANNEL_URGENT,
            "紧急通知与待办审批",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "用于高优先级系统安全提醒、审批待办及流程催办通知"
            enableVibration(true)
            setShowBadge(true)
        }
        val general = NotificationChannel(
            CHANNEL_GENERAL,
            "系统通知与业务消息",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "用于系统公告、审批结果与一般业务消息提醒"
            setShowBadge(true)
        }
        manager.createNotificationChannel(urgent)
        manager.createNotificationChannel(general)
    }

    /** Returns true only when BOTH system notifications are enabled and API 33+ runtime permission is granted. */
    fun isNotificationPermissionGranted(context: Context): Boolean {
        val appEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (!appEnabled) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    /** Opens the Android OS Notification Settings screen directly for this app. */
    fun openSystemNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    @SuppressLint("MissingPermission")
    fun postIncomingAlert(context: Context, alert: IncomingNotificationAlert): Boolean {
        if (!isNotificationPermissionGranted(context)) return false
        ensureChannels(context)
        val isHighPriority = alert.priority.equals("URGENT", ignoreCase = true) ||
            alert.priority.equals("HIGH", ignoreCase = true)
        val channelId = if (isHighPriority) CHANNEL_URGENT else CHANNEL_GENERAL
        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_PUSH_SERVER_ID, alert.serverId)
            alert.tenantId?.takeIf { it.isNotBlank() }?.let {
                putExtra(MainActivity.EXTRA_PUSH_TENANT_ID, it)
            }
            alert.routePath?.takeIf { it.isNotBlank() }?.let {
                putExtra(MainActivity.EXTRA_PUSH_ROUTE, it)
            }
            alert.source?.takeIf { it.isNotBlank() }?.let {
                putExtra(MainActivity.EXTRA_PUSH_SOURCE, it)
            }
            putExtra(MainActivity.EXTRA_PUSH_NOTIFICATION_ID, alert.id)
            putExtra(MainActivity.EXTRA_PUSH_NOTIFICATION_KIND, alert.kind.name)
        }
        val requestCode = ("${alert.kind.name}:${alert.id}").hashCode()
        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val sanitizedBody = alert.body
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            ?.take(180)
            ?.takeIf { it.isNotEmpty() }
            ?: if (alert.kind == IncomingNotificationKind.PERSONAL_MESSAGE) {
                "收到一条新的业务消息，点击查看详情"
            } else {
                "收到一条新的系统通知，点击查看详情"
            }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(alert.title.ifBlank { "SimplePoint 通知" })
            .setContentText(sanitizedBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(sanitizedBody))
            .setPriority(
                if (isHighPriority) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT
            )
            .setCategory(
                if (alert.kind == IncomingNotificationKind.PERSONAL_MESSAGE) {
                    NotificationCompat.CATEGORY_MESSAGE
                } else {
                    NotificationCompat.CATEGORY_STATUS
                }
            )
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(requestCode, notification)
            true
        }.getOrDefault(false)
    }

    /** Sends an immediate local verification notification to validate OS permission, channel, and tap routing. */
    fun postTestNotification(
        context: Context,
        serverId: String,
        tenantId: String?
    ): Boolean = postIncomingAlert(
        context = context,
        alert = IncomingNotificationAlert(
            id = "local-test-${System.currentTimeMillis()}",
            kind = IncomingNotificationKind.SYSTEM,
            serverId = serverId,
            tenantId = tenantId,
            title = "SimplePoint 推送通道验证成功",
            body = "系统通知权限与实时接收通道已就绪，点击可返回消息中心。",
            priority = "HIGH",
            routePath = "/my/messages",
            source = "SYSTEM"
        )
    )
}

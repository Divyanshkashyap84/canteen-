package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R

data class PrivateAlertPayload(
    val publicTitle: String,
    val publicBody: String,
    val privateTitle: String,
    val privateBody: String,
)

enum class OpsAlertType(val publicTitle: String, val publicBody: String) {
    NEW_PAYMENT_EVIDENCE(
        publicTitle = "Smart Canteen Admin",
        publicBody = "New payment evidence submitted for review.",
    ),
    ORDER_CONFIRMED(
        publicTitle = "Smart Canteen Admin",
        publicBody = "A confirmed order entered the kitchen queue.",
    ),
    PREP_DEADLINE_UPCOMING(
        publicTitle = "Smart Canteen Admin",
        publicBody = "Upcoming pickup break preparation alert.",
    ),
    ORDER_DELAYED(
        publicTitle = "Smart Canteen Admin",
        publicBody = "A kitchen order needs attention.",
    ),
    PAYMENT_REVIEW_REQUIRED(
        publicTitle = "Smart Canteen Admin",
        publicBody = "Payment reconciliation review required.",
    ),
    REFUND_REVIEW_REQUIRED(
        publicTitle = "Smart Canteen Admin",
        publicBody = "Refund review action pending.",
    ),
}

/**
 * Lock-screen-private Android operational notifications.
 *
 * Guarantees that student names, mobile numbers, emails, UTRs, and payment amounts
 * are NEVER rendered in the public lock-screen version.
 */
object CanteenNotificationHelper {

    const val CHANNEL_OPS_ID = "canteen_ops_alerts"
    private const val CHANNEL_OPS_NAME = "Canteen Operations Alerts"

    fun buildPrivateAlertPayload(
        type: OpsAlertType,
        privateTitle: String,
        privateBody: String,
    ): PrivateAlertPayload = PrivateAlertPayload(
        publicTitle = type.publicTitle,
        publicBody = type.publicBody,
        privateTitle = privateTitle,
        privateBody = privateBody,
    )

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existing = manager.getNotificationChannel(CHANNEL_OPS_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_OPS_ID,
                    CHANNEL_OPS_NAME,
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = "Operational alerts for new orders, payment reviews, and kitchen deadlines. Private details hidden on lock screen."
                    lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun postOperationalAlert(
        context: Context,
        notificationId: Int,
        type: OpsAlertType,
        privateTitle: String,
        privateBody: String,
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannel(context)
        val payload = buildPrivateAlertPayload(type, privateTitle, privateBody)

        val publicNotification = NotificationCompat.Builder(context, CHANNEL_OPS_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(payload.publicTitle)
            .setContentText(payload.publicBody)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .build()

        val privateNotification = NotificationCompat.Builder(context, CHANNEL_OPS_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(payload.privateTitle)
            .setContentText(payload.privateBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(payload.privateBody))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicNotification)
            .setAutoCancel(true)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, privateNotification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}

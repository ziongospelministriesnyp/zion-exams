package com.ziongospelministries.zionexams

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class ZionFirebaseMessagingService : FirebaseMessagingService() {

    companion object {
        const val CHANNEL_ID = "zion_exam_announcements_v2"
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        // Subscribe refreshed installations to the broadcast topic.
        com.google.firebase.messaging.FirebaseMessaging.getInstance()
            .subscribeToTopic("zion-exams-all")
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val isAppUpdate = message.data["type"] == "app_update" ||
            message.data["action"] == "app_update"
        val title = message.notification?.title
            ?: message.data["title"]
            ?: if (isAppUpdate) "ZION EXAMS update available" else "ZION EXAMS"
        val body = message.notification?.body
            ?: message.data["body"]
            ?: message.data["message"]
            ?: if (isAppUpdate) "Tap to open ZION EXAMS and update the app." else "You have a new announcement."

        // When the app is visible, surface the message inside the app only.
        // When it is backgrounded or closed, post a normal Android notification.
        if (MainActivity.isVisible) {
            sendBroadcast(
                Intent(MainActivity.ACTION_SHOW_IN_APP_NOTIFICATION)
                    .setPackage(packageName)
                    .putExtra("title", title)
                    .putExtra("body", body)
                    .putExtra(MainActivity.EXTRA_OPEN_UPDATE, isAppUpdate)
            )
            return
        }

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return

        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            if (isAppUpdate) putExtra(MainActivity.EXTRA_OPEN_UPDATE, true)
        }
        val pendingIntent = launchIntent?.let {
            PendingIntent.getActivity(
                this,
                if (isAppUpdate) 7102 else 0,
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
            )
        }

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setPriority(Notification.PRIORITY_HIGH)
        }

        builder
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_MESSAGE)

        if (pendingIntent != null) builder.setContentIntent(pendingIntent)

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            @Suppress("DEPRECATION")
            builder.setVibrate(longArrayOf(0, 500, 250, 500))
        }

        val notification = builder.build()
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), notification)
    }
}

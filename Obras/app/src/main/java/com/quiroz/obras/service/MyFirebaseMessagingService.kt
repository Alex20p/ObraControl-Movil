package com.quiroz.obras.service

import kotlinx.coroutines.*
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.quiroz.obras.MainActivity
import com.quiroz.obras.R

class MyFirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        if(com.google.firebase.auth.FirebaseAuth.getInstance().currentUser!=null) CoroutineScope(Dispatchers.IO).launch { runCatching { com.quiroz.obras.data.remote.GestionApi.bind(token) } }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)

        val title = remoteMessage.notification?.title ?: remoteMessage.data["title"] ?: "ObraControl"
        val body = remoteMessage.notification?.body ?: remoteMessage.data["body"] ?: "Nueva notificación de obra."

        showNotification(title, body)
    }

    private fun showNotification(title: String, message: String) {
        val channelId = "obracontrol_notifications_channel"
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Notificaciones ObraControl",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notificaciones de alertas de stock, solicitudes y avances de obra."
            }
            notificationManager.createNotificationChannel(channel)
        }

        val intent = (packageManager.getLaunchIntentForPackage(packageName) ?: return).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        notificationManager.notify(System.currentTimeMillis().toInt(), notification)
    }
}

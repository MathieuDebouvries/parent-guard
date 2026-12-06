package com.parentguard.app.fcm

import android.app.PendingIntent
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.parentguard.app.MainActivity
import com.parentguard.app.R
import com.parentguard.app.data.AppPrefs
import com.parentguard.app.data.Role
import com.parentguard.app.firebase.FamilyRepository
import com.parentguard.app.util.Notifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Reçoit les messages Firebase Cloud Messaging.
 *
 * Objectif principal : prévenir le parent d'un SOS **même quand l'app est fermée**.
 * Le push est émis par la Cloud Function `onSosCreated` à chaque SOS écrit dans
 * Firestore (voir le dossier `functions/` et `PUSH_SETUP.md`).
 */
class ParentGuardMessagingService : FirebaseMessagingService() {

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        val childName = data["childName"] ?: message.notification?.title ?: "Votre enfant"
        val body = data["body"]
            ?: message.notification?.body
            ?: "Alerte SOS reçue. Ouvre ParentGuard."
        showSosNotification(childName, body)
    }

    /** Le token FCM peut changer : si cet appareil est un parent appairé, on le ré-enregistre. */
    override fun onNewToken(token: String) {
        val prefs = AppPrefs(this)
        val familyId = prefs.familyId
        if (prefs.role == Role.PARENT && familyId != null) {
            CoroutineScope(Dispatchers.IO).launch {
                runCatching { FamilyRepository.saveParentToken(familyId, token) }
            }
        }
    }

    private fun showSosNotification(childName: String, body: String) {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(this, Notifications.CHANNEL_SOS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.notif_sos, childName))
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()

        // POST_NOTIFICATIONS est demandé dans le parcours ; si refusé, notify() est simplement ignoré.
        runCatching {
            NotificationManagerCompat.from(this).notify(Notifications.NOTIF_SOS, notif)
        }
    }
}

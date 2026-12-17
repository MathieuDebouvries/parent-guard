package com.parentguard.app.fcm

import android.app.PendingIntent
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.parentguard.app.MainActivity
import com.parentguard.app.R
import com.parentguard.app.child.MicRecordingService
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

        // Demande d'écoute ambiante adressée à l'enfant : lance l'enregistrement d'un extrait.
        if (data["type"] == TYPE_MIC_REQUEST) {
            handleMicRequest(data)
            return
        }

        // Par défaut : alerte SOS affichée côté parent.
        val childName = data["childName"] ?: message.notification?.title ?: getString(R.string.sos_default_child)
        val body = data["body"]
            ?: message.notification?.body
            ?: getString(R.string.sos_default_body)
        showSosNotification(childName, body)
    }

    /**
     * Côté enfant : un push « mic_request » demande l'enregistrement d'un court extrait.
     * On ne démarre le service que si cet appareil est bien l'enfant appairé.
     */
    private fun handleMicRequest(data: Map<String, String>) {
        val prefs = AppPrefs(this)
        if (prefs.role != Role.CHILD || prefs.familyId == null) return

        val requestId = data["requestId"] ?: return
        val durationSec = data["durationSec"]?.toIntOrNull()
            ?: MicRecordingService.DEFAULT_DURATION_SEC

        MicRecordingService.start(this, requestId, durationSec)
    }

    /** Le token FCM peut changer : on le ré-enregistre selon le rôle de l'appareil appairé. */
    override fun onNewToken(token: String) {
        val prefs = AppPrefs(this)
        val familyId = prefs.familyId ?: return
        when (prefs.role) {
            Role.PARENT -> CoroutineScope(Dispatchers.IO).launch {
                runCatching { FamilyRepository.saveParentToken(familyId, token) }
            }
            Role.CHILD -> prefs.childId?.let { childId ->
                CoroutineScope(Dispatchers.IO).launch {
                    runCatching { FamilyRepository.saveChildToken(familyId, childId, token) }
                }
            }
            else -> Unit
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

    companion object {
        /** Type de data-message FCM déclenchant une écoute ambiante côté enfant. */
        const val TYPE_MIC_REQUEST = "mic_request"
    }
}

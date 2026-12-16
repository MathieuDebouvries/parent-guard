package com.parentguard.app.child

import android.Manifest
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.parentguard.app.R
import com.parentguard.app.data.AppPrefs
import com.parentguard.app.firebase.FamilyRepository
import com.parentguard.app.util.Notifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/**
 * Service en avant-plan qui enregistre un court extrait sonore de l'environnement de l'enfant,
 * à la demande du parent (« écoute ambiante »), puis l'envoie sur Firebase Storage.
 *
 * Conformité Google Play (impératif) :
 *  - une **notification visible permanente** est affichée pendant tout l'enregistrement ;
 *  - l'enregistrement est **limité dans le temps** (jamais d'écoute continue secrète) ;
 *  - sans la permission micro accordée, le service ne fait rien.
 *
 * Déclenché (plus tard, étapes 2-3) par un push FCM « mic_request » reçu côté enfant.
 */
class MicRecordingService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var recorder: MediaRecorder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val requestId = intent?.getStringExtra(EXTRA_REQUEST_ID)
        val durationSec = (intent?.getIntExtra(EXTRA_DURATION_SEC, DEFAULT_DURATION_SEC)
            ?: DEFAULT_DURATION_SEC).coerceIn(MIN_DURATION_SEC, MAX_DURATION_SEC)

        val prefs = AppPrefs(this)
        val familyId = prefs.familyId
        val childId = prefs.childId

        // Sécurité : sans requête valide ni micro autorisé, on n'enregistre rien.
        if (requestId == null || familyId == null || childId == null || !hasMicPermission()) {
            if (requestId != null && familyId != null) {
                scope.launch {
                    runCatching {
                        FamilyRepository.markMicRequestFailed(familyId, requestId, "mic_not_available")
                    }
                    cleanupAndStop()
                }
            } else {
                stopSelf()
            }
            return START_NOT_STICKY
        }

        startAsForeground()
        startRecording(familyId, childId, requestId, durationSec)
        return START_NOT_STICKY
    }

    private fun hasMicPermission(): Boolean =
        ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun startAsForeground() {
        val notif = NotificationCompat.Builder(this, Notifications.CHANNEL_MIC)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.notif_mic_title))
            .setContentText(getString(R.string.notif_mic_text))
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        ServiceCompat.startForeground(
            this, Notifications.NOTIF_MIC, notif,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0
        )
    }

    private fun startRecording(
        familyId: String, childId: String, requestId: String, durationSec: Int,
    ) {
        val file = File(cacheDir, "mic_$requestId.m4a")
        val rec = buildRecorder().apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioEncodingBitRate(64_000)
            setAudioSamplingRate(44_100)
            setOutputFile(file.absolutePath)
        }
        recorder = rec

        val started = runCatching {
            rec.prepare()
            rec.start()
        }.isSuccess

        if (!started) {
            scope.launch {
                runCatching { FamilyRepository.markMicRequestFailed(familyId, requestId, "record_start_failed") }
                file.delete()
                cleanupAndStop()
            }
            return
        }

        scope.launch {
            delay(durationSec * 1000L)
            stopRecorderQuietly()
            runCatching {
                FamilyRepository.uploadMicClipAndMarkReady(familyId, childId, requestId, file, durationSec)
            }.onFailure {
                runCatching { FamilyRepository.markMicRequestFailed(familyId, requestId, "upload_failed") }
            }
            file.delete()
            cleanupAndStop()
        }
    }

    @Suppress("DEPRECATION")
    private fun buildRecorder(): MediaRecorder =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(this) else MediaRecorder()

    private fun stopRecorderQuietly() {
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
    }

    private fun cleanupAndStop() {
        stopRecorderQuietly()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopRecorderQuietly()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val EXTRA_REQUEST_ID = "request_id"
        const val EXTRA_DURATION_SEC = "duration_sec"

        const val DEFAULT_DURATION_SEC = 30
        const val MIN_DURATION_SEC = 5
        const val MAX_DURATION_SEC = 120

        /** Démarre l'enregistrement d'un extrait de `durationSec` secondes pour la requête donnée. */
        fun start(context: Context, requestId: String, durationSec: Int = DEFAULT_DURATION_SEC) {
            val i = Intent(context, MicRecordingService::class.java).apply {
                putExtra(EXTRA_REQUEST_ID, requestId)
                putExtra(EXTRA_DURATION_SEC, durationSec)
            }
            context.startForegroundService(i)
        }
    }
}

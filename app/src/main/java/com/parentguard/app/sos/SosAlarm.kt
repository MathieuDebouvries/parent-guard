package com.parentguard.app.sos

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Alarme du SOS : son d'urgence à plein volume sur le flux ALARME + vibration,
 * en boucle jusqu'à [stop]. Conçue pour être « très forte » et se faire remarquer.
 *
 * Utilise la sonnerie d'alarme par défaut du système (aucun fichier audio à embarquer).
 * L'état est volontairement statique : il n'y a qu'une seule alarme SOS à la fois.
 */
object SosAlarm {

    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null

    /** Volume d'alarme avant de monter à fond, pour le restaurer à l'arrêt. */
    private var previousAlarmVolume: Int? = null

    val isPlaying: Boolean get() = player != null

    fun start(context: Context) {
        if (player != null) return // déjà en cours
        val app = context.applicationContext
        startSound(app)
        startVibration(app)
    }

    fun stop(context: Context) {
        player?.let { mp ->
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        player = null

        vibrator?.let { runCatching { it.cancel() } }
        vibrator = null

        // Restaure le volume d'alarme d'origine.
        previousAlarmVolume?.let { prev ->
            val audio = context.applicationContext
                .getSystemService(Context.AUDIO_SERVICE) as AudioManager
            runCatching { audio.setStreamVolume(AudioManager.STREAM_ALARM, prev, 0) }
        }
        previousAlarmVolume = null
    }

    private fun startSound(context: Context) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

        // Monte le volume d'alarme au maximum (peut échouer si « Ne pas déranger » est actif).
        runCatching {
            previousAlarmVolume = audio.getStreamVolume(AudioManager.STREAM_ALARM)
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            audio.setStreamVolume(AudioManager.STREAM_ALARM, max, 0)
        }

        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: return

        runCatching {
            player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(context, uri)
                isLooping = true
                prepare()
                start()
            }
        }.onFailure {
            player?.let { runCatching { it.release() } }
            player = null
        }
    }

    private fun startVibration(context: Context) {
        val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        if (!vib.hasVibrator()) return
        vibrator = vib
        // Motif soutenu répété en boucle (index de répétition = 0).
        val pattern = longArrayOf(0, 500, 300, 500, 300)
        runCatching { vib.vibrate(VibrationEffect.createWaveform(pattern, 0)) }
    }
}

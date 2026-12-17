package com.parentguard.app.ui.child

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.parentguard.app.R
import com.parentguard.app.ui.theme.Cyan

/**
 * Écran de verrouillage affiché pendant une pause programmée.
 * Lancé par-dessus les autres apps. L'appui "retour" est neutralisé ;
 * seuls les appels et le SOS restent accessibles (à câbler côté système).
 *
 * Se referme automatiquement dès que la pause se termine : on observe le flag
 * `blocking_active` (remis à faux par BlockingAlarmReceiver à l'heure de fin).
 */
class LockActivity : ComponentActivity() {

    private val prefs: SharedPreferences by lazy {
        getSharedPreferences(PREFS, MODE_PRIVATE)
    }

    private val blockingListener =
        SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
            if (key == KEY_BLOCK && !sp.getBoolean(KEY_BLOCK, false)) finish()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Si la pause est déjà terminée, ne pas afficher l'écran.
        if (!prefs.getBoolean(KEY_BLOCK, false)) {
            finish()
            return
        }
        prefs.registerOnSharedPreferenceChangeListener(blockingListener)

        val until = intent.getStringExtra(EXTRA_UNTIL)

        setContent {
            Box(
                Modifier.fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF0C1026), Color(0xFF05070F)))),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    Modifier.padding(30.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier.size(72.dp).background(Color.White.copy(0.08f), RoundedCornerShape(22.dp)),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.Bedtime, null, tint = Cyan, modifier = Modifier.size(34.dp)) }
                    Spacer(Modifier.height(18.dp))
                    Text(stringResource(R.string.lock_pause_time), color = Color.White,
                        style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (until != null) stringResource(R.string.lock_unlocked_at, until) else stringResource(R.string.lock_unlocked_end),
                        color = Color(0xFF8EA0D8), fontSize = 20.sp
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(R.string.lock_calls_available),
                        color = Color(0xFF9AA3C4), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }

    override fun onDestroy() {
        prefs.unregisterOnSharedPreferenceChangeListener(blockingListener)
        super.onDestroy()
    }

    // Neutralise le retour pendant la pause.
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { /* bloqué volontairement */ }

    companion object {
        private const val PREFS = "parentguard"
        private const val KEY_BLOCK = "blocking_active"
        const val EXTRA_UNTIL = "extra_until"

        /** Affiche l'écran de pause. [until] = heure de fin lisible (ex. "07:00"), optionnelle. */
        fun show(context: Context, until: String? = null) {
            context.startActivity(
                Intent(context, LockActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .apply { if (until != null) putExtra(EXTRA_UNTIL, until) }
            )
        }
    }
}

package com.parentguard.app.ui.child

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.parentguard.app.ui.theme.Cyan

/**
 * Écran de verrouillage affiché pendant une pause programmée.
 * Lancé par-dessus les autres apps. L'appui "retour" est volontairement neutralisé ;
 * seuls les appels et le SOS restent accessibles (à câbler côté système).
 */
class LockActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
                    Text("C'est l'heure de la pause 🌙", color = Color.White,
                        style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(10.dp))
                    Text("21:00", color = Color.White, fontSize = 44.sp)
                    Text("Débloqué demain à 07:00", color = Color(0xFF8EA0D8),
                        style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(16.dp))
                    Text("Les appels et le bouton SOS restent disponibles.",
                        color = Color(0xFF9AA3C4), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }

    // Neutralise le retour pendant la pause (démo).
    override fun onBackPressed() { /* bloqué volontairement */ }

    companion object {
        fun show(context: Context) {
            context.startActivity(
                Intent(context, LockActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}

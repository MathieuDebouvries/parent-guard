package com.parentguard.app.ui.child

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.parentguard.app.R
import com.parentguard.app.child.ChildServices
import com.parentguard.app.data.AppPrefs
import com.parentguard.app.sos.SosManager
import com.parentguard.app.ui.theme.Cyan
import com.parentguard.app.ui.theme.Primary
import com.parentguard.app.ui.theme.Sos

private val KidBg = Brush.verticalGradient(listOf(Color(0xFF141A38), Color(0xFF0C1026)))

@Composable
fun ChildRoot(prefs: AppPrefs) {
    val context = LocalContext.current
    var fired by remember { mutableStateOf(false) }

    // (Re)démarre le suivi de position et les pauses selon les permissions accordées.
    LaunchedEffect(Unit) { ChildServices.startAll(context) }

    Box(
        Modifier.fillMaxSize().background(KidBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(Modifier.fillMaxSize()) {
            // En-tête
            Row(
                Modifier.fillMaxWidth().padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(38.dp).background(Brush.linearGradient(listOf(Cyan, Primary)), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) { Text("L", color = Color.White, fontWeight = FontWeight.SemiBold) }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(stringResource(R.string.child_greeting), color = Color.White, style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.child_connected), color = Color(0xFF8EA0D8),
                        style = MaterialTheme.typography.bodyMedium)
                }
            }

            // Bouton SOS
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Button(
                    onClick = {
                        fired = true
                        SosManager.trigger(context, prefs.childName)
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Sos),
                    modifier = Modifier.size(178.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("SOS", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.child_sos_press), color = Color.White.copy(0.9f), fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
                    }
                }
                Spacer(Modifier.height(14.dp))
                AnimatedVisibility(!fired) {
                    Text(
                        stringResource(R.string.child_sos_hint),
                        color = Color(0xFFAEB9E4), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                AnimatedVisibility(fired) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            color = Sos.copy(0.16f), shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Text(
                                stringResource(R.string.child_sos_sent),
                                color = Color.White, textAlign = TextAlign.Center,
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = {
                                SosManager.stopAlarm(context)
                                fired = false
                            }
                        ) { Text(stringResource(R.string.child_stop_alarm)) }
                    }
                }
            }

            // Bandeau d'infos
            Row(
                Modifier.fillMaxWidth().padding(18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KidStat(Icons.Rounded.Place, stringResource(R.string.child_stat_shared), stringResource(R.string.child_stat_location), Modifier.weight(1f))
                KidStat(Icons.Rounded.Schedule, "1h30", stringResource(R.string.child_stat_before_pause), Modifier.weight(1f))
                KidStat(Icons.Rounded.Call, stringResource(R.string.child_stat_call), stringResource(R.string.child_stat_family), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun KidStat(icon: ImageVector, value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(0.06f))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = Cyan, modifier = Modifier.size(18.dp))
        Text(value, color = Color.White, style = MaterialTheme.typography.titleMedium)
        Text(label, color = Color(0xFF8EA0D8), fontSize = 10.sp)
    }
}

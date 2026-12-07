package com.parentguard.app.ui.parent

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.parentguard.app.data.AppPrefs
import com.parentguard.app.firebase.Contact
import com.parentguard.app.firebase.FamilyRepository
import com.parentguard.app.listen.ListenForegroundService
import kotlinx.coroutines.flow.flowOf
import com.parentguard.app.location.LocationForegroundService
import com.parentguard.app.schedule.BlockRule
import com.parentguard.app.schedule.SampleRules
import com.parentguard.app.ui.components.*
import com.parentguard.app.ui.theme.*

@Composable
private fun Modifier.screen(): Modifier = this
    .fillMaxSize()
    .verticalScroll(rememberScrollState())
    .padding(horizontal = 16.dp)

@Composable
private fun ScreenTitle(title: String, subtitle: String) {
    Spacer(Modifier.height(8.dp))
    Text(title, style = MaterialTheme.typography.headlineSmall)
    Text(subtitle, style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(12.dp))
}

/* ----------------------------- CARTE ----------------------------- */
@Composable
fun ParentMapScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Column(modifier.screen()) {
        ScreenTitle("Localisation", "Position en temps réel")

        // Aperçu carte. La vraie carte nécessite le SDK Google Maps + clé API.
        Box(
            Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.Place, null, tint = Primary, modifier = Modifier.size(34.dp))
                Text("Carte Google Maps", style = MaterialTheme.typography.titleMedium)
                Text("À brancher : Maps SDK + clé API",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(12.dp))
        PgCard {
            RowItem(Icons.Rounded.Place, Primary, "École Jules-Ferry", "12 rue des Lilas · précis à 8 m") {
                StatusPill("Zone sûre", Safe)
            }
        }

        Button(
            onClick = { LocationForegroundService.start(context) },
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
        ) { Text("Démarrer le suivi de position") }
        OutlinedButton(
            onClick = { LocationForegroundService.stop(context) },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        ) { Text("Arrêter le suivi") }

        SectionLabel("Zones sûres")
        SafeZoneRow(Icons.Rounded.Home, Safe, "Maison", initial = true)
        Spacer(Modifier.height(9.dp))
        SafeZoneRow(Icons.Rounded.School, Warn, "École", initial = true)
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SafeZoneRow(icon: androidx.compose.ui.graphics.vector.ImageVector, bg: Color, name: String, initial: Boolean) {
    var on by remember { mutableStateOf(initial) }
    PgCard {
        RowItem(icon, bg, name, "Alerte à l'arrivée et au départ") {
            Switch(checked = on, onCheckedChange = { on = it })
        }
    }
}

/* ----------------------------- ÉCOUTE ----------------------------- */
@Composable
fun ParentListenScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var listening by remember { mutableStateOf(false) }

    Column(modifier.screen()) {
        ScreenTitle("Écoute transparente", "Entendre l'environnement de l'enfant")

        PgCard(padding = 18.dp) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(96.dp).background(Cyan.copy(0.15f), RoundedCornerShape(48.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier.size(64.dp).background(Cyan, RoundedCornerShape(32.dp)),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.Mic, null, tint = Color.White, modifier = Modifier.size(30.dp)) }
                }
                Spacer(Modifier.height(12.dp))
                if (listening) StatusPill("● En écoute", Sos) else Text("Micro inactif",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Button(
            onClick = {
                listening = !listening
                if (listening) ListenForegroundService.start(context)
                else ListenForegroundService.stop(context)
            },
            colors = ButtonDefaults.buttonColors(containerColor = if (listening) Sos else Cyan),
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
        ) { Text(if (listening) "Arrêter l'écoute" else "Démarrer l'écoute") }

        // Avertissement transparence / légalité
        Card(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            shape = RoundedCornerShape(13.dp),
            colors = CardDefaults.cardColors(containerColor = Warn.copy(0.10f)),
            border = androidx.compose.foundation.BorderStroke(1.dp, Warn.copy(0.3f))
        ) {
            Row(Modifier.padding(12.dp)) {
                Icon(Icons.Rounded.Warning, null, tint = Warn, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(9.dp))
                Column {
                    Text("L'enfant est prévenu.", fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Une notification et le voyant micro s'affichent sur son téléphone pendant l'écoute. Enregistrer des tiers peut être illégal.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

/* ----------------------------- BLOCAGE ----------------------------- */
@Composable
fun ParentBlockScreen(prefs: AppPrefs, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var blockNow by remember { mutableStateOf(prefs.blockingActive) }

    Column(modifier.screen()) {
        ScreenTitle("Blocage & horaires", "Pauses programmées, sans action manuelle")

        PgCard {
            RowItem(Icons.Rounded.Lock, Sos, "Bloquer maintenant", "Verrouille le téléphone de l'enfant") {
                Switch(checked = blockNow, onCheckedChange = {
                    blockNow = it
                    prefs.blockingActive = it
                    if (it) com.parentguard.app.ui.child.LockActivity.show(context)
                })
            }
        }

        SectionLabel("Pauses programmées")
        SampleRules.forEach { rule -> ScheduleRow(rule) ; Spacer(Modifier.height(9.dp)) }

        SectionLabel("Toujours autorisé")
        PgCard {
            RowItem(Icons.Rounded.Call, Safe, "Appels & SOS", "Jamais bloqués, même en pause") {
                StatusPill("Actif", Safe)
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ScheduleRow(rule: BlockRule) {
    var on by remember { mutableStateOf(rule.enabled) }
    PgCard(padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${rule.emoji} ${rule.start} → ${rule.end}", style = MaterialTheme.typography.titleMedium)
                Text(rule.days, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = on, onCheckedChange = { on = it })
        }
    }
}

/* ----------------------------- CONTACTS ----------------------------- */
@Composable
fun ParentContactsScreen(prefs: AppPrefs, modifier: Modifier = Modifier) {
    val familyId = prefs.familyId
    val flow = remember(familyId) {
        if (familyId != null) FamilyRepository.observeContacts(familyId) else flowOf(emptyList())
    }
    val contacts by flow.collectAsState(initial = emptyList())

    Column(modifier.screen()) {
        ScreenTitle("Répertoire", "Contacts de l'enfant · ${contacts.size}")
        when {
            familyId == null -> ContactsHint("Appaire d'abord un enfant.")
            contacts.isEmpty() -> ContactsHint(
                "Aucun contact reçu. Vérifie que l'app de l'enfant a la permission Contacts et une connexion internet."
            )
            else -> PgCard {
                contacts.forEachIndexed { i, c ->
                    if (i > 0) HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(36.dp).background(Primary, RoundedCornerShape(18.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                c.name.take(1).uppercase().ifBlank { "?" },
                                color = Color.White, fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                c.phone, style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ContactsHint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

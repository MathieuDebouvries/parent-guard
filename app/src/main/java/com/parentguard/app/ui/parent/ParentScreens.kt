package com.parentguard.app.ui.parent

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import com.parentguard.app.data.AppPrefs
import com.parentguard.app.firebase.Contact
import com.parentguard.app.firebase.FamilyRepository
import com.parentguard.app.listen.ListenForegroundService
import kotlinx.coroutines.flow.flowOf
import com.parentguard.app.location.LocationForegroundService
import com.parentguard.app.schedule.BlockRule
import com.parentguard.app.ui.components.*
import com.parentguard.app.ui.theme.*
import java.util.UUID
import kotlinx.coroutines.launch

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
fun ParentMapScreen(prefs: AppPrefs, modifier: Modifier = Modifier) {
    val familyId = prefs.familyId

    // Position de l'enfant observée en temps réel depuis Firestore.
    val childFlow = remember(familyId) {
        if (familyId != null) FamilyRepository.observeChild(familyId) else flowOf(null)
    }
    val child by childFlow.collectAsState(initial = null)
    val childLatLng = child?.let { c ->
        val la = c.lat
        val lo = c.lng
        if (la != null && lo != null) LatLng(la, lo) else null
    }

    val cam = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(LatLng(48.8566, 2.3522), 11f) // Paris par défaut
    }
    LaunchedEffect(childLatLng) {
        childLatLng?.let { cam.position = CameraPosition.fromLatLngZoom(it, 15f) }
    }

    Column(modifier.screen()) {
        ScreenTitle("Localisation", "Position en temps réel")

        Box(
            Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            GoogleMap(modifier = Modifier.fillMaxSize(), cameraPositionState = cam) {
                childLatLng?.let {
                    Marker(state = MarkerState(position = it), title = child?.name ?: "Enfant")
                }
            }
            if (childLatLng == null) {
                Text(
                    "En attente de la position de l'enfant…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        val battery = child?.battery ?: -1
        PgCard {
            RowItem(
                Icons.Rounded.Place, Primary,
                child?.name?.ifBlank { "Enfant" } ?: "Enfant",
                if (childLatLng != null) "Position partagée" else "Aucune position reçue"
            ) {
                StatusPill(if (battery in 0..100) "$battery%" else "—", if (childLatLng != null) Safe else Warn)
            }
        }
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
    val scope = rememberCoroutineScope()
    val familyId = prefs.familyId

    var blockNow by remember { mutableStateOf(prefs.blockingActive) }
    var rules by remember { mutableStateOf<List<BlockRule>>(emptyList()) }
    var editorFor by remember { mutableStateOf<BlockRule?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    // Écoute en direct les règles depuis Firestore.
    DisposableEffect(familyId) {
        if (familyId == null) {
            onDispose { }
        } else {
            val reg = FamilyRepository.listenBlockRules(familyId) { list ->
                rules = list.sortedBy { it.startMinutes }
            }
            onDispose { reg.remove() }
        }
    }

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

        Row(
            Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Pauses programmées", style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f))
            TextButton(onClick = { editorFor = null; showEditor = true }, enabled = familyId != null) {
                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Ajouter")
            }
        }

        when {
            familyId == null -> HintText("Appaire d'abord un enfant pour définir des pauses.")
            rules.isEmpty() -> HintText("Aucune pause programmée. Touche « Ajouter » pour en créer une.")
            else -> rules.forEach { rule ->
                BlockRuleCard(
                    rule = rule,
                    onToggle = { en ->
                        scope.launch {
                            runCatching { FamilyRepository.saveBlockRule(familyId, rule.copy(enabled = en)) }
                        }
                    },
                    onEdit = { editorFor = rule; showEditor = true },
                    onDelete = {
                        scope.launch {
                            runCatching { FamilyRepository.deleteBlockRule(familyId, rule.id) }
                        }
                    },
                )
                Spacer(Modifier.height(9.dp))
            }
        }

        SectionLabel("Toujours autorisé")
        PgCard {
            RowItem(Icons.Rounded.Call, Safe, "Appels & SOS", "Jamais bloqués, même en pause") {
                StatusPill("Actif", Safe)
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    if (showEditor && familyId != null) {
        BlockRuleEditorDialog(
            initial = editorFor,
            onDismiss = { showEditor = false },
            onSave = { rule ->
                scope.launch { runCatching { FamilyRepository.saveBlockRule(familyId, rule) } }
                showEditor = false
            },
        )
    }
}

@Composable
private fun HintText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

@Composable
private fun BlockRuleCard(
    rule: BlockRule,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    PgCard(padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable { onEdit() }) {
                Text("${rule.emoji} ${rule.startHHmm} → ${rule.endHHmm}",
                    style = MaterialTheme.typography.titleMedium)
                Text("${rule.label} · ${rule.daysLabel}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.Delete, "Supprimer",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = rule.enabled, onCheckedChange = onToggle)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BlockRuleEditorDialog(
    initial: BlockRule?,
    onDismiss: () -> Unit,
    onSave: (BlockRule) -> Unit,
) {
    var label by remember { mutableStateOf(initial?.label ?: "") }
    var startMin by remember { mutableIntStateOf(initial?.startMinutes ?: 21 * 60) }
    var endMin by remember { mutableIntStateOf(initial?.endMinutes ?: 7 * 60) }
    var days by remember { mutableStateOf(initial?.days ?: BlockRule.ALL_DAYS) }
    var picking by remember { mutableStateOf<String?>(null) } // "start" | "end" | null

    val dayOrder = listOf(2, 3, 4, 5, 6, 7, 1) // Lun..Dim
    val dayLabels = mapOf(1 to "D", 2 to "L", 3 to "M", 4 to "M", 5 to "J", 6 to "V", 7 to "S")

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    BlockRule(
                        id = initial?.id ?: UUID.randomUUID().toString(),
                        label = label.ifBlank { "Pause" },
                        emoji = initial?.emoji ?: "🌙",
                        startMinutes = startMin,
                        endMinutes = endMin,
                        days = days.ifEmpty { BlockRule.ALL_DAYS },
                        enabled = initial?.enabled ?: true,
                    )
                )
            }) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
        title = { Text(if (initial == null) "Nouvelle pause" else "Modifier la pause") },
        text = {
            Column {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Nom (ex. Dodo, École)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { picking = "start" }, modifier = Modifier.weight(1f)) {
                        Text("Début ${BlockRule.hhmm(startMin)}")
                    }
                    OutlinedButton(onClick = { picking = "end" }, modifier = Modifier.weight(1f)) {
                        Text("Fin ${BlockRule.hhmm(endMin)}")
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Jours", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    dayOrder.forEach { d ->
                        val sel = d in days
                        FilterChip(
                            selected = sel,
                            onClick = { days = if (sel) days - d else days + d },
                            label = { Text(dayLabels[d] ?: "?") }
                        )
                    }
                }
            }
        }
    )

    if (picking != null) {
        TimePickerDialog(
            initialMinutes = if (picking == "start") startMin else endMin,
            onDismiss = { picking = null },
            onConfirm = { mins ->
                if (picking == "start") startMin = mins else endMin = mins
                picking = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialog(
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val state = rememberTimePickerState(
        initialHour = (initialMinutes / 60) % 24,
        initialMinute = initialMinutes % 60,
        is24Hour = true,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
        text = { TimeInput(state = state) }
    )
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

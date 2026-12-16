package com.parentguard.app.ui.parent

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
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
import android.text.format.DateUtils
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import android.media.MediaPlayer
import com.parentguard.app.billing.BillingManager
import com.parentguard.app.billing.Tier
import com.parentguard.app.data.AppPrefs
import com.parentguard.app.firebase.Contact
import com.parentguard.app.firebase.FamilyRepository
import com.parentguard.app.firebase.MicClip
import com.parentguard.app.firebase.Zone
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.util.UUID
import com.parentguard.app.location.LocationForegroundService
import com.parentguard.app.schedule.BlockRule
import com.parentguard.app.ui.components.*
import com.parentguard.app.ui.theme.*

@Composable
private fun Modifier.screen(): Modifier = this
    .fillMaxSize()
    .verticalScroll(rememberScrollState())
    .padding(horizontal = 16.dp)

/**
 * Affiche [content] si la formule active est au moins [required], sinon une carte
 * « verrou » invitant à passer à la formule requise.
 */
@Composable
fun TierGate(
    required: Tier,
    featureName: String,
    onUpgrade: () -> Unit,
    content: @Composable () -> Unit,
) {
    val tier by BillingManager.tier.collectAsState()
    if (tier.atLeast(required)) {
        content()
        return
    }
    PgCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Lock, null, tint = Warn, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Réservé à la formule ${required.labelFr}",
                    style = MaterialTheme.typography.titleMedium)
                Text("$featureName est inclus dans ${required.labelFr}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = onUpgrade, modifier = Modifier.fillMaxWidth()) {
            Text("Passer à ${required.labelFr}")
        }
    }
}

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
fun ParentMapScreen(
    prefs: AppPrefs,
    modifier: Modifier = Modifier,
    onOpenSubscription: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val familyId = prefs.familyId
    val tier by BillingManager.tier.collectAsState()

    val childFlow = remember(familyId) {
        if (familyId != null) FamilyRepository.observeChild(familyId) else flowOf(null)
    }
    val child by childFlow.collectAsState(initial = null)
    val childLatLng = child?.let { c ->
        val la = c.lat
        val lo = c.lng
        if (la != null && lo != null) LatLng(la, lo) else null
    }

    val zones by remember(familyId) {
        if (familyId != null) FamilyRepository.observeZones(familyId) else flowOf(emptyList())
    }.collectAsState(initial = emptyList())
    val events by remember(familyId) {
        if (familyId != null) FamilyRepository.observeZoneEvents(familyId) else flowOf(emptyList())
    }.collectAsState(initial = emptyList())

    val cam = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(LatLng(48.8566, 2.3522), 11f) // Paris par défaut
    }
    LaunchedEffect(childLatLng) {
        childLatLng?.let { cam.position = CameraPosition.fromLatLngZoom(it, 15f) }
    }

    // Centre d'une nouvelle zone à créer (appui long sur la carte, ou bouton) ; null = pas de dialogue.
    var newZoneCenter by remember { mutableStateOf<LatLng?>(null) }

    Column(modifier.screen()) {
        ScreenTitle("Localisation & zones", "Position en direct · alertes d'entrée/sortie")

        Box(
            Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            GoogleMap(
                modifier = Modifier.fillMaxSize(),
                cameraPositionState = cam,
                onMapLongClick = { if (tier.canUseZones) newZoneCenter = it },
            ) {
                childLatLng?.let {
                    Marker(state = MarkerState(position = it), title = child?.name ?: "Enfant")
                }
                zones.forEach { z ->
                    Circle(
                        center = LatLng(z.lat, z.lng),
                        radius = z.radius.toDouble(),
                        strokeColor = Safe,
                        strokeWidth = 3f,
                        fillColor = Safe.copy(alpha = 0.15f),
                    )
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
        Text(
            "Astuce : appui long sur la carte pour créer une zone à cet endroit.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )

      TierGate(Tier.BASIC, "Les zones de sécurité", onOpenSubscription) {
       Column {
        Row(
            Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Zones sûres", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            TextButton(
                onClick = { newZoneCenter = childLatLng ?: cam.position.target },
                enabled = familyId != null
            ) {
                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Ajouter")
            }
        }

        when {
            familyId == null -> ZonesHint("Appaire d'abord un enfant pour définir des zones.")
            zones.isEmpty() -> ZonesHint("Aucune zone. Appui long sur la carte (ou « Ajouter ») pour en créer une.")
            else -> zones.forEach { z ->
                PgCard(padding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Place, null, tint = Safe, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(z.name, style = MaterialTheme.typography.titleMedium)
                            Text("Rayon ${z.radius.toInt()} m",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = {
                            scope.launch { runCatching { FamilyRepository.deleteZone(familyId, z.id) } }
                        }) {
                            Icon(Icons.Rounded.Delete, "Supprimer",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Spacer(Modifier.height(9.dp))
            }
        }
       }
      }

        if (events.isNotEmpty()) {
            SectionLabel("Dernières entrées / sorties")
            PgCard {
                events.forEachIndexed { i, ev ->
                    if (i > 0) HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    val zoneName = zones.find { it.id == ev.zoneId }?.name ?: "Zone"
                    val isEnter = ev.type == "enter"
                    Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (isEnter) Icons.AutoMirrored.Rounded.Login else Icons.AutoMirrored.Rounded.Logout,
                            null, tint = if (isEnter) Safe else Warn, modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${if (isEnter) "Entrée" else "Sortie"} · $zoneName",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                DateUtils.getRelativeTimeSpanString(ev.atMillis).toString(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    newZoneCenter?.let { center ->
        ZoneEditorDialog(
            onDismiss = { newZoneCenter = null },
            onSave = { name, radius ->
                if (familyId != null) {
                    scope.launch {
                        runCatching {
                            FamilyRepository.saveZone(
                                familyId,
                                Zone(UUID.randomUUID().toString(), name, center.latitude, center.longitude, radius)
                            )
                        }
                    }
                }
                newZoneCenter = null
            }
        )
    }
}

@Composable
private fun ZonesHint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

@Composable
private fun ZoneEditorDialog(onDismiss: () -> Unit, onSave: (String, Float) -> Unit) {
    var name by remember { mutableStateOf("") }
    var radius by remember { mutableFloatStateOf(150f) }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onSave(name.ifBlank { "Zone" }, radius) }) { Text("Créer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
        title = { Text("Nouvelle zone sûre") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nom (ex. École, Maison)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Text("Rayon : ${radius.toInt()} m", style = MaterialTheme.typography.bodyMedium)
                Slider(value = radius, onValueChange = { radius = it }, valueRange = 50f..500f, steps = 8)
                Text(
                    "Centrée sur le point choisi sur la carte.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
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

/* ----------------------------- BLOCAGE ----------------------------- */
@Composable
fun ParentBlockScreen(
    prefs: AppPrefs,
    modifier: Modifier = Modifier,
    onOpenSubscription: () -> Unit = {},
) {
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

      TierGate(Tier.BASIC, "Le blocage et les horaires", onOpenSubscription) {
       Column {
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

/* ----------------------------- ÉCOUTE AMBIANTE ----------------------------- */

/** Quota mensuel d'écoute ambiante (doit correspondre à MIC_QUOTA_SEC de la Cloud Function). */
private const val MIC_QUOTA_SEC = 20 * 60

@Composable
fun ParentListenScreen(
    prefs: AppPrefs,
    modifier: Modifier = Modifier,
    onOpenSubscription: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val familyId = prefs.familyId

    val clips by remember(familyId) {
        if (familyId != null) FamilyRepository.observeMicRequests(familyId) else flowOf(emptyList())
    }.collectAsState(initial = emptyList())

    // Quota mensuel consommé (20 min/mois).
    val monthKey = remember { YearMonth.now().toString() }
    val usedSec by remember(familyId, monthKey) {
        if (familyId != null) FamilyRepository.observeMicUsageSec(familyId, monthKey) else flowOf(0)
    }.collectAsState(initial = 0)
    val remainingMin = ((MIC_QUOTA_SEC - usedSec).coerceAtLeast(0)) / 60

    // Durée sélectionnée pour la prochaine écoute (en secondes).
    var durationSec by remember { mutableIntStateOf(30) }
    var requesting by remember { mutableStateOf(false) }

    // Lecteur audio partagé, libéré quand on quitte l'écran.
    val player = remember { MediaPlayer() }
    var playingId by remember { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) {
        onDispose { runCatching { player.release() } }
    }

    fun play(clip: MicClip) {
        val url = clip.url ?: return
        runCatching {
            player.reset()
            player.setDataSource(url)
            player.setOnCompletionListener { playingId = null }
            player.setOnPreparedListener { it.start(); playingId = clip.id }
            player.prepareAsync()
        }
    }

    Column(modifier.screen()) {
        ScreenTitle("Écoute ambiante", "Écoute un court extrait de l'environnement de l'enfant")

      TierGate(Tier.PREMIUM, "L'écoute ambiante", onOpenSubscription) {
       Column {
        PgCard {
            Column {
                Text("Nouvelle écoute", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "L'enfant verra une notification « Micro activé » pendant l'enregistrement.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Quota : $remainingMin min restantes ce mois-ci (sur 20).",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (remainingMin <= 0) Sos else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Text("Durée", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 60).forEach { sec ->
                        FilterChip(
                            selected = durationSec == sec,
                            onClick = { durationSec = sec },
                            label = { Text("${sec}s") }
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                val quotaOk = usedSec + durationSec <= MIC_QUOTA_SEC
                Button(
                    onClick = {
                        if (familyId == null || requesting || !quotaOk) return@Button
                        requesting = true
                        scope.launch {
                            runCatching { FamilyRepository.requestMic(familyId, prefs.childId, durationSec) }
                            requesting = false
                        }
                    },
                    enabled = familyId != null && !requesting && quotaOk,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Mic, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        when {
                            requesting -> "Demande en cours…"
                            !quotaOk -> "Quota mensuel atteint"
                            else -> "Écouter maintenant"
                        }
                    )
                }
            }
        }

        SectionLabel("Extraits")
        when {
            familyId == null -> HintText("Appaire d'abord un enfant pour utiliser l'écoute.")
            clips.isEmpty() -> HintText("Aucun extrait. Touche « Écouter maintenant » pour en demander un.")
            else -> clips.forEach { clip ->
                MicClipCard(
                    clip = clip,
                    isPlaying = playingId == clip.id,
                    onPlay = { play(clip) },
                )
                Spacer(Modifier.height(9.dp))
            }
        }
       }
      }
        Spacer(Modifier.height(16.dp))
    }
}

/** Traduit un code d'erreur d'écoute en message lisible pour le parent. */
private fun micErrorLabel(error: String?): String = when (error) {
    "not_premium" -> "Échec · réservé au Premium"
    "quota_exceeded" -> "Échec · quota mensuel atteint"
    "no_child_token" -> "Échec · enfant injoignable"
    "mic_not_available" -> "Échec · micro non autorisé sur le téléphone enfant"
    "record_start_failed" -> "Échec · enregistrement impossible"
    "upload_failed" -> "Échec · envoi du clip impossible"
    "push_failed" -> "Échec · notification non reçue"
    else -> "Échec"
}

@Composable
private fun MicClipCard(clip: MicClip, isPlaying: Boolean, onPlay: () -> Unit) {
    PgCard(padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Extrait de ${clip.durationSec}s",
                    style = MaterialTheme.typography.titleMedium
                )
                val sub = when (clip.status) {
                    "ready" -> DateUtils.getRelativeTimeSpanString(clip.createdAtMillis).toString()
                    "pending", "sent" -> "Enregistrement en cours…"
                    "failed" -> micErrorLabel(clip.error)
                    else -> clip.status
                }
                Text(
                    sub,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            when (clip.status) {
                "ready" -> IconButton(onClick = onPlay) {
                    Icon(
                        if (isPlaying) Icons.AutoMirrored.Rounded.VolumeUp else Icons.Rounded.PlayArrow,
                        "Écouter", tint = Primary
                    )
                }
                "pending", "sent" -> CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                "failed" -> Icon(Icons.Rounded.ErrorOutline, null, tint = Sos)
                else -> {}
            }
        }
    }
}

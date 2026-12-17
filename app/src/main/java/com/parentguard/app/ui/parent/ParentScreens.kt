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
import androidx.compose.ui.res.stringResource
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
import com.parentguard.app.R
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
                Text(stringResource(R.string.gate_title, stringResource(required.labelRes)),
                    style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.gate_desc, featureName, stringResource(required.labelRes)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = onUpgrade, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.gate_upgrade, stringResource(required.labelRes)))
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
        ScreenTitle(stringResource(R.string.map_title), stringResource(R.string.map_subtitle))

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
                    Marker(state = MarkerState(position = it), title = child?.name ?: stringResource(R.string.default_child_name))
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
                    stringResource(R.string.map_waiting_position),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            stringResource(R.string.map_tip),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )

      TierGate(Tier.BASIC, stringResource(R.string.gate_feature_zones), onOpenSubscription) {
       Column {
        Row(
            Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.map_safe_zones), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            TextButton(
                onClick = { newZoneCenter = childLatLng ?: cam.position.target },
                enabled = familyId != null
            ) {
                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.action_add))
            }
        }

        when {
            familyId == null -> ZonesHint(stringResource(R.string.zones_hint_no_child))
            zones.isEmpty() -> ZonesHint(stringResource(R.string.zones_hint_empty))
            else -> zones.forEach { z ->
                PgCard(padding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Place, null, tint = Safe, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(z.name, style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(R.string.zone_radius, z.radius.toInt()),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = {
                            scope.launch { runCatching { FamilyRepository.deleteZone(familyId, z.id) } }
                        }) {
                            Icon(Icons.Rounded.Delete, stringResource(R.string.cd_delete_item),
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
            SectionLabel(stringResource(R.string.section_zone_events))
            PgCard {
                events.forEachIndexed { i, ev ->
                    if (i > 0) HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    val zoneName = zones.find { it.id == ev.zoneId }?.name ?: stringResource(R.string.default_zone_name)
                    val isEnter = ev.type == "enter"
                    Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (isEnter) Icons.AutoMirrored.Rounded.Login else Icons.AutoMirrored.Rounded.Logout,
                            null, tint = if (isEnter) Safe else Warn, modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(if (isEnter) R.string.zone_event_enter else R.string.zone_event_exit, zoneName),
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
    val zoneDefault = stringResource(R.string.default_zone_name)
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onSave(name.ifBlank { zoneDefault }, radius) }) { Text(stringResource(R.string.action_create)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        title = { Text(stringResource(R.string.zone_dialog_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.zone_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.zone_radius_slider, radius.toInt()), style = MaterialTheme.typography.bodyMedium)
                Slider(value = radius, onValueChange = { radius = it }, valueRange = 50f..500f, steps = 8)
                Text(
                    stringResource(R.string.zone_centered_hint),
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
        RowItem(icon, bg, name, stringResource(R.string.safezone_alert_desc)) {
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
        ScreenTitle(stringResource(R.string.block_title), stringResource(R.string.block_subtitle))

      TierGate(Tier.BASIC, stringResource(R.string.gate_feature_blocking), onOpenSubscription) {
       Column {
        PgCard {
            RowItem(Icons.Rounded.Lock, Sos, stringResource(R.string.block_now), stringResource(R.string.block_now_desc)) {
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
            Text(stringResource(R.string.block_scheduled_pauses), style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f))
            TextButton(onClick = { editorFor = null; showEditor = true }, enabled = familyId != null) {
                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.action_add))
            }
        }

        when {
            familyId == null -> HintText(stringResource(R.string.block_hint_no_child))
            rules.isEmpty() -> HintText(stringResource(R.string.block_hint_empty))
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

        SectionLabel(stringResource(R.string.block_always_allowed))
        PgCard {
            RowItem(Icons.Rounded.Call, Safe, stringResource(R.string.block_calls_sos), stringResource(R.string.block_calls_sos_desc)) {
                StatusPill(stringResource(R.string.status_on), Safe)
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

/** Libellé localisé des jours d'une règle de pause (ex. « Lun–Ven », « Lun, Mer »). */
@Composable
private fun blockDaysLabel(days: Set<Int>): String = when {
    days.size == 7 -> stringResource(R.string.days_every)
    days == BlockRule.WEEKDAYS -> stringResource(R.string.days_weekdays)
    days == BlockRule.WEEKEND -> stringResource(R.string.days_weekend)
    days.isEmpty() -> stringResource(R.string.days_never)
    else -> {
        val abbr = mapOf(
            1 to stringResource(R.string.day_abbr_sun),
            2 to stringResource(R.string.day_abbr_mon),
            3 to stringResource(R.string.day_abbr_tue),
            4 to stringResource(R.string.day_abbr_wed),
            5 to stringResource(R.string.day_abbr_thu),
            6 to stringResource(R.string.day_abbr_fri),
            7 to stringResource(R.string.day_abbr_sat),
        )
        (1..7).filter { it in days }.joinToString(", ") { abbr[it] ?: "?" }
    }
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
                Text("${rule.label} · ${blockDaysLabel(rule.days)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.Delete, stringResource(R.string.cd_delete_item),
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
    val pauseDefault = stringResource(R.string.default_pause_name)

    val dayOrder = listOf(2, 3, 4, 5, 6, 7, 1) // Lun..Dim
    val dayLabels = mapOf(
        1 to stringResource(R.string.day_sun),
        2 to stringResource(R.string.day_mon),
        3 to stringResource(R.string.day_tue),
        4 to stringResource(R.string.day_wed),
        5 to stringResource(R.string.day_thu),
        6 to stringResource(R.string.day_fri),
        7 to stringResource(R.string.day_sat),
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    BlockRule(
                        id = initial?.id ?: UUID.randomUUID().toString(),
                        label = label.ifBlank { pauseDefault },
                        emoji = initial?.emoji ?: "🌙",
                        startMinutes = startMin,
                        endMinutes = endMin,
                        days = days.ifEmpty { BlockRule.ALL_DAYS },
                        enabled = initial?.enabled ?: true,
                    )
                )
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        title = { Text(stringResource(if (initial == null) R.string.block_rule_new else R.string.block_rule_edit)) },
        text = {
            Column {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(stringResource(R.string.block_rule_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { picking = "start" }, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.block_rule_start, BlockRule.hhmm(startMin)))
                    }
                    OutlinedButton(onClick = { picking = "end" }, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.block_rule_end, BlockRule.hhmm(endMin)))
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.block_rule_days), style = MaterialTheme.typography.labelLarge)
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
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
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
        ScreenTitle(stringResource(R.string.contacts_title), stringResource(R.string.contacts_subtitle, contacts.size))
        when {
            familyId == null -> ContactsHint(stringResource(R.string.contacts_hint_no_child))
            contacts.isEmpty() -> ContactsHint(stringResource(R.string.contacts_hint_empty))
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
        ScreenTitle(stringResource(R.string.listen_title), stringResource(R.string.listen_subtitle))

      TierGate(Tier.PREMIUM, stringResource(R.string.gate_feature_listening), onOpenSubscription) {
       Column {
        PgCard {
            Column {
                Text(stringResource(R.string.listen_new), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.listen_notice),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.listen_quota, remainingMin, MIC_QUOTA_SEC / 60),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (remainingMin <= 0) Sos else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.listen_duration), style = MaterialTheme.typography.labelLarge)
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
                            requesting -> stringResource(R.string.listen_requesting)
                            !quotaOk -> stringResource(R.string.listen_quota_reached)
                            else -> stringResource(R.string.listen_now)
                        }
                    )
                }
            }
        }

        SectionLabel(stringResource(R.string.listen_clips))
        when {
            familyId == null -> HintText(stringResource(R.string.listen_hint_no_child))
            clips.isEmpty() -> HintText(stringResource(R.string.listen_hint_empty))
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

/** Traduit un code d'erreur d'écoute en message lisible (localisé) pour le parent. */
private fun micErrorLabel(context: android.content.Context, error: String?): String = when (error) {
    "not_premium" -> context.getString(R.string.mic_err_not_premium)
    "quota_exceeded" -> context.getString(R.string.mic_err_quota)
    "no_child_token" -> context.getString(R.string.mic_err_no_token)
    "mic_not_available" -> context.getString(R.string.mic_err_mic_unavailable)
    "record_start_failed" -> context.getString(R.string.mic_err_record)
    "upload_failed" -> context.getString(R.string.mic_err_upload)
    "push_failed" -> context.getString(R.string.mic_err_push)
    else -> context.getString(R.string.mic_err_generic)
}

@Composable
private fun MicClipCard(clip: MicClip, isPlaying: Boolean, onPlay: () -> Unit) {
    val context = LocalContext.current
    PgCard(padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.clip_extract, clip.durationSec),
                    style = MaterialTheme.typography.titleMedium
                )
                val sub = when (clip.status) {
                    "ready" -> DateUtils.getRelativeTimeSpanString(clip.createdAtMillis).toString()
                    "pending", "sent" -> stringResource(R.string.clip_recording)
                    "failed" -> micErrorLabel(context, clip.error)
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
                        stringResource(R.string.cd_listen), tint = Primary
                    )
                }
                "pending", "sent" -> CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                "failed" -> Icon(Icons.Rounded.ErrorOutline, null, tint = Sos)
                else -> {}
            }
        }
    }
}

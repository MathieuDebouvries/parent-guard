package com.parentguard.app.ui.child

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.parentguard.app.R
import com.parentguard.app.admin.AdminManager
import com.parentguard.app.permissions.Perms
import com.parentguard.app.ui.components.IconBadge
import com.parentguard.app.ui.theme.*

private const val NOTIF = "notif"
private const val LOC_FG = "loc_fg"
private const val LOC_BG = "loc_bg"
private const val CONTACTS = "contacts"
private const val ALARMS = "alarms"
private const val OVERLAY = "overlay"
private const val ADMIN = "admin"

private data class PermItem(
    val key: String,
    val icon: ImageVector,
    val tint: Color,
    @StringRes val titleRes: Int,
    @StringRes val descRes: Int,
)

private val ITEMS = listOf(
    PermItem(NOTIF, Icons.Rounded.Notifications, Primary, R.string.perm_notif_title, R.string.perm_notif_desc),
    PermItem(LOC_FG, Icons.Rounded.Place, Primary, R.string.perm_loc_fg_title, R.string.perm_loc_fg_desc),
    PermItem(LOC_BG, Icons.Rounded.MyLocation, Cyan, R.string.perm_loc_bg_title, R.string.perm_loc_bg_desc),
    PermItem(CONTACTS, Icons.Rounded.Contacts, Safe, R.string.perm_contacts_title, R.string.perm_contacts_desc),
    PermItem(ALARMS, Icons.Rounded.Alarm, Warn, R.string.perm_alarms_title, R.string.perm_alarms_desc),
    PermItem(OVERLAY, Icons.Rounded.Layers, Warn, R.string.perm_overlay_title, R.string.perm_overlay_desc),
    PermItem(ADMIN, Icons.Rounded.Shield, Sos, R.string.perm_admin_title, R.string.perm_admin_desc),
)

/**
 * Parcours de permissions au premier lancement côté enfant.
 * Chaque étape explique l'usage, affiche son état et lance la bonne demande.
 * Les réglages système (alarmes, overlay, admin) sont re-vérifiés au retour sur l'écran.
 */
@Composable
fun ChildSetupScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Recalcule les états à chaque retour au premier plan (retour des réglages).
    var tick by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val runtimeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { tick++ }
    val bgLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { tick++ }
    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { tick++ }

    fun granted(key: String): Boolean = when (key) {
        NOTIF -> Perms.notifications(context)
        LOC_FG -> Perms.locationForeground(context)
        LOC_BG -> Perms.locationBackground(context)
        CONTACTS -> Perms.contacts(context)
        ALARMS -> Perms.exactAlarms(context)
        OVERLAY -> Perms.overlay(context)
        ADMIN -> Perms.deviceAdmin(context)
        else -> false
    }

    fun pkgUri() = Uri.parse("package:${context.packageName}")

    fun request(key: String) {
        when (key) {
            NOTIF -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                runtimeLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
            LOC_FG -> runtimeLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
            LOC_BG -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                bgLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            CONTACTS -> runtimeLauncher.launch(arrayOf(Manifest.permission.READ_CONTACTS))
            ALARMS -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                settingsLauncher.launch(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkgUri()))
            OVERLAY -> settingsLauncher.launch(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkgUri())
            )
            ADMIN -> settingsLauncher.launch(AdminManager(context).enableIntent())
        }
    }

    // Lire `tick` force le recalcul des états après chaque demande / retour de réglages.
    val states = tick.let { ITEMS.map { item -> item to granted(item.key) } }
    val grantedCount = states.count { it.second }

    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)
            ) {
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.setup_title), style = MaterialTheme.typography.headlineSmall)
                Text(
                    stringResource(R.string.setup_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { grantedCount / ITEMS.size.toFloat() },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
                )
                Text(
                    stringResource(R.string.setup_progress, grantedCount, ITEMS.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )

                Spacer(Modifier.height(14.dp))
                states.forEach { (item, ok) ->
                    val blockedBg = item.key == LOC_BG && !granted(LOC_FG) && !ok
                    PermissionRow(item, ok, blockedBg) { request(item.key) }
                    Spacer(Modifier.height(10.dp))
                }
                Spacer(Modifier.height(8.dp))
            }

            // Barre d'action
            Surface(tonalElevation = 2.dp) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Button(
                        onClick = onDone,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = grantedCount == ITEMS.size
                    ) { Text(if (grantedCount == ITEMS.size) stringResource(R.string.action_finish) else stringResource(R.string.setup_allow_all_to_finish)) }
                    TextButton(
                        onClick = onDone,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    ) { Text(stringResource(R.string.setup_continue_anyway)) }
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    item: PermItem,
    granted: Boolean,
    blocked: Boolean,
    onRequest: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(item.icon, if (granted) Safe else item.tint)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(item.titleRes), style = MaterialTheme.typography.titleMedium)
                Text(
                    if (blocked) stringResource(R.string.perm_loc_bg_blocked) else stringResource(item.descRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            when {
                granted -> Icon(Icons.Rounded.CheckCircle, stringResource(R.string.cd_granted), tint = Safe)
                blocked -> Icon(Icons.Rounded.Lock, stringResource(R.string.cd_locked),
                    tint = MaterialTheme.colorScheme.outline)
                else -> FilledTonalButton(onClick = onRequest) { Text(stringResource(R.string.action_allow)) }
            }
        }
    }
}

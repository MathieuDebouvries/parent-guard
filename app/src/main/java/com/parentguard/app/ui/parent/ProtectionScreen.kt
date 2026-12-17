package com.parentguard.app.ui.parent

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.parentguard.app.R
import com.parentguard.app.admin.AdminManager
import com.parentguard.app.data.AppPrefs
import com.parentguard.app.ui.components.IconBadge
import com.parentguard.app.ui.components.RowItem
import com.parentguard.app.ui.components.StatusPill
import com.parentguard.app.ui.pin.PinMode
import com.parentguard.app.ui.pin.PinScreen
import com.parentguard.app.ui.theme.Safe
import com.parentguard.app.ui.theme.Sos
import com.parentguard.app.ui.theme.Warn

/**
 * Réglages sensibles, accessibles seulement après re-saisie du code parent (géré en amont).
 * Permet d'activer/désactiver le Device Admin (anti-désinstallation) et de changer le code.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProtectionScreen(prefs: AppPrefs, onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val admin = remember { AdminManager(context) }

    var tick by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { tick++ }

    var changingPin by remember { mutableStateOf(false) }
    var confirmDisable by remember { mutableStateOf(false) }

    if (changingPin) {
        PinScreen(mode = PinMode.CREATE, prefs = prefs, onSuccess = { changingPin = false })
        return
    }

    val adminActive = tick.let { admin.isActive() }

    if (confirmDisable) {
        AlertDialog(
            onDismissRequest = { confirmDisable = false },
            icon = { Icon(Icons.Rounded.Warning, null, tint = Sos) },
            title = { Text(stringResource(R.string.protection_disable_title)) },
            text = {
                Text(stringResource(R.string.protection_disable_text))
            },
            confirmButton = {
                TextButton(onClick = {
                    admin.disable()
                    confirmDisable = false
                    tick++
                }) { Text(stringResource(R.string.protection_disable_confirm), color = Sos) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDisable = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.protection_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back))
                    }
                }
            )
        }
    ) { inner ->
        Column(
            Modifier
                .padding(inner)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(8.dp))

            // --- Device Admin ---
            Card(
                Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Rounded.Shield, if (adminActive) Safe else Sos)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.protection_anti_uninstall), style = MaterialTheme.typography.titleMedium)
                            Text(
                                stringResource(R.string.protection_anti_uninstall_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(if (adminActive) stringResource(R.string.status_active) else stringResource(R.string.status_inactive), if (adminActive) Safe else Sos)
                    }
                    Spacer(Modifier.height(14.dp))
                    if (adminActive) {
                        OutlinedButton(
                            onClick = { confirmDisable = true },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(stringResource(R.string.protection_disable_button), color = Sos) }
                    } else {
                        Button(
                            onClick = { settingsLauncher.launch(admin.enableIntent()) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(stringResource(R.string.protection_enable_button)) }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // --- Changer le code parent ---
            Card(
                onClick = { changingPin = true },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    RowItem(
                        icon = Icons.Rounded.Key,
                        iconBg = MaterialTheme.colorScheme.primary,
                        title = stringResource(R.string.protection_change_pin),
                        subtitle = stringResource(R.string.protection_change_pin_desc),
                        modifier = Modifier.weight(1f)
                    )
                    Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.Top) {
                Icon(Icons.Rounded.Warning, null, tint = Warn, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(9.dp))
                Text(
                    stringResource(R.string.protection_warning),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

package com.parentguard.app.ui.parent

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.StringRes
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.parentguard.app.R
import com.parentguard.app.data.AppPrefs
import com.parentguard.app.firebase.FamilyRepository
import com.parentguard.app.ui.pin.PinMode
import com.parentguard.app.ui.pin.PinScreen

private enum class ParentTab(@StringRes val labelRes: Int, val icon: ImageVector) {
    HOME(R.string.tab_home, Icons.Rounded.Home),
    MAP(R.string.tab_map, Icons.Rounded.Place),
    BLOCK(R.string.tab_block, Icons.Rounded.Block),
    LISTEN(R.string.tab_listen, Icons.Rounded.Mic),
    CONTACTS(R.string.tab_contacts, Icons.Rounded.Contacts),
}

@Composable
fun ParentRoot(prefs: AppPrefs) {
    val context = LocalContext.current

    // Demande l'autorisation de notifications (Android 13+) au premier lancement,
    // pour que les alertes SOS push s'affichent sans réglage manuel.
    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* le token FCM est enregistré indépendamment ; rien à faire du résultat ici */ }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Enregistre le token FCM de ce parent pour recevoir les push SOS, même app fermée.
    LaunchedEffect(Unit) {
        prefs.familyId?.let { fid ->
            runCatching { FamilyRepository.registerParentToken(fid) }
        }
    }

    var tab by remember { mutableStateOf(ParentTab.HOME) }
    var showProtection by remember { mutableStateOf(false) }
    var protectionUnlocked by remember { mutableStateOf(false) }
    var showSubscription by remember { mutableStateOf(false) }

    // Écran Abonnement (paywall).
    if (showSubscription) {
        SubscriptionScreen(prefs, onBack = { showSubscription = false })
        return
    }

    // Écran Protection : re-saisie du code parent avant d'y accéder.
    if (showProtection) {
        if (protectionUnlocked) {
            ProtectionScreen(prefs, onBack = {
                showProtection = false
                protectionUnlocked = false
            })
        } else {
            PinScreen(mode = PinMode.UNLOCK, prefs = prefs, onSuccess = { protectionUnlocked = true })
        }
        return
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                ParentTab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(t.icon, contentDescription = stringResource(t.labelRes)) },
                        label = { Text(stringResource(t.labelRes)) }
                    )
                }
            }
        }
    ) { inner ->
        val m = Modifier.padding(inner)
        when (tab) {
            ParentTab.HOME -> ParentDashboardScreen(
                prefs, m,
                onOpenTab = { tab = it.toTab() },
                onOpenProtection = { showProtection = true },
                onOpenSubscription = { showSubscription = true }
            )
            ParentTab.MAP -> ParentMapScreen(prefs, m, onOpenSubscription = { showSubscription = true })
            ParentTab.BLOCK -> ParentBlockScreen(prefs, m, onOpenSubscription = { showSubscription = true })
            ParentTab.LISTEN -> ParentListenScreen(prefs, m, onOpenSubscription = { showSubscription = true })
            ParentTab.CONTACTS -> ParentContactsScreen(prefs, m)
        }
    }
}

// Petit pont pour permettre aux cartes "accès rapide" du dashboard d'ouvrir un onglet.
enum class QuickTarget { MAP, BLOCK }
private fun QuickTarget.toTab() = when (this) {
    QuickTarget.MAP -> ParentTab.MAP
    QuickTarget.BLOCK -> ParentTab.BLOCK
}

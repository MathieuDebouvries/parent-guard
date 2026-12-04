package com.parentguard.app.ui.parent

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
import com.parentguard.app.data.AppPrefs
import com.parentguard.app.firebase.FamilyRepository
import com.parentguard.app.ui.pin.PinMode
import com.parentguard.app.ui.pin.PinScreen

private enum class ParentTab(val label: String, val icon: ImageVector) {
    HOME("Accueil", Icons.Rounded.Home),
    MAP("Carte", Icons.Rounded.Place),
    LISTEN("Écoute", Icons.Rounded.Mic),
    BLOCK("Blocage", Icons.Rounded.Block),
    CONTACTS("Contacts", Icons.Rounded.Contacts),
}

@Composable
fun ParentRoot(prefs: AppPrefs) {
    // Enregistre le token FCM de ce parent pour recevoir les push SOS, même app fermée.
    LaunchedEffect(Unit) {
        prefs.familyId?.let { fid ->
            runCatching { FamilyRepository.registerParentToken(fid) }
        }
    }

    var tab by remember { mutableStateOf(ParentTab.HOME) }
    var showProtection by remember { mutableStateOf(false) }
    var protectionUnlocked by remember { mutableStateOf(false) }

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
                        icon = { Icon(t.icon, contentDescription = t.label) },
                        label = { Text(t.label) }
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
                onOpenProtection = { showProtection = true }
            )
            ParentTab.MAP -> ParentMapScreen(m)
            ParentTab.LISTEN -> ParentListenScreen(m)
            ParentTab.BLOCK -> ParentBlockScreen(prefs, m)
            ParentTab.CONTACTS -> ParentContactsScreen(m)
        }
    }
}

// Petit pont pour permettre aux cartes "accès rapide" du dashboard d'ouvrir un onglet.
enum class QuickTarget { MAP, LISTEN, BLOCK }
private fun QuickTarget.toTab() = when (this) {
    QuickTarget.MAP -> ParentTab.MAP
    QuickTarget.LISTEN -> ParentTab.LISTEN
    QuickTarget.BLOCK -> ParentTab.BLOCK
}

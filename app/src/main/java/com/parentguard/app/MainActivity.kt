package com.parentguard.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.parentguard.app.data.AppPrefs
import com.parentguard.app.data.Role
import com.parentguard.app.ui.child.ChildRoot
import com.parentguard.app.ui.child.ChildSetupScreen
import com.parentguard.app.ui.onboarding.ChildPairingScreen
import com.parentguard.app.ui.onboarding.ParentPairingScreen
import com.parentguard.app.ui.onboarding.RoleScreen
import com.parentguard.app.ui.parent.ParentRoot
import com.parentguard.app.ui.pin.PinMode
import com.parentguard.app.ui.pin.PinScreen
import com.parentguard.app.ui.theme.ParentGuardTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val prefs = AppPrefs(this)

        setContent {
            ParentGuardTheme {
                var role by remember { mutableStateOf(prefs.role) }
                // Déverrouillé pour la session en cours après création/saisie du PIN.
                var unlocked by remember { mutableStateOf(false) }
                // Parcours de permissions enfant terminé (persisté).
                var childReady by remember { mutableStateOf(prefs.childSetupComplete) }
                // Appareil relié à une famille (parent créé / enfant rejoint).
                var paired by remember { mutableStateOf(prefs.isPaired) }

                when (role) {
                    Role.UNSET -> RoleScreen(
                        onPick = { chosen ->
                            prefs.role = chosen
                            role = chosen
                        }
                    )
                    Role.PARENT -> when {
                        // 1er lancement : créer le PIN ; ensuite : le saisir pour entrer.
                        !unlocked -> PinScreen(
                            mode = if (prefs.hasPin()) PinMode.UNLOCK else PinMode.CREATE,
                            prefs = prefs,
                            onSuccess = { unlocked = true }
                        )
                        // Créer la famille et afficher le code d'appairage.
                        !paired -> ParentPairingScreen(prefs, onReady = { paired = true })
                        else -> ParentRoot(prefs = prefs)
                    }
                    Role.CHILD -> when {
                        // Rejoindre la famille via le code du parent.
                        !paired -> ChildPairingScreen(prefs, onPaired = { paired = true })
                        !childReady -> ChildSetupScreen(onDone = {
                            prefs.childSetupComplete = true
                            childReady = true
                        })
                        else -> ChildRoot(prefs = prefs)
                    }
                }
            }
        }
    }
}

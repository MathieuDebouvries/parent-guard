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
import com.parentguard.app.ui.onboarding.RoleScreen
import com.parentguard.app.ui.parent.ParentRoot
import com.parentguard.app.ui.theme.ParentGuardTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val prefs = AppPrefs(this)

        setContent {
            ParentGuardTheme {
                var role by remember { mutableStateOf(prefs.role) }

                when (role) {
                    Role.UNSET -> RoleScreen(
                        onPick = { chosen ->
                            prefs.role = chosen
                            role = chosen
                        }
                    )
                    Role.PARENT -> ParentRoot(prefs = prefs)
                    Role.CHILD -> ChildRoot(prefs = prefs)
                }
            }
        }
    }
}

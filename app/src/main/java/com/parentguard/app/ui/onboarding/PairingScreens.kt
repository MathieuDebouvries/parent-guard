package com.parentguard.app.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.parentguard.app.R
import com.parentguard.app.data.AppPrefs
import com.parentguard.app.firebase.FamilyRepository
import com.parentguard.app.ui.theme.Cyan
import com.parentguard.app.ui.theme.Primary
import com.parentguard.app.ui.theme.Sos
import kotlinx.coroutines.launch

/* ----------------------------- CÔTÉ PARENT ----------------------------- */

/** Crée la famille (une fois) et affiche le code à communiquer à l'enfant. */
@Composable
fun ParentPairingScreen(prefs: AppPrefs, onReady: () -> Unit) {
    var code by remember { mutableStateOf(prefs.pairingCode) }
    var error by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (prefs.familyId == null || prefs.pairingCode == null) {
            runCatching { FamilyRepository.createFamily() }
                .onSuccess { (fid, c) ->
                    prefs.familyId = fid
                    prefs.pairingCode = c
                    code = c
                }
                .onFailure { error = true }
        }
    }

    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().padding(24.dp).windowInsetsPadding(WindowInsets.safeDrawing),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(40.dp))
            Icon(Icons.Rounded.Link, null, tint = Primary, modifier = Modifier.size(44.dp))
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.pairing_parent_title), style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center)
            Text(
                stringResource(R.string.pairing_parent_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(32.dp))
            Box(
                Modifier.fillMaxWidth().background(
                    MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(18.dp)
                ).padding(vertical = 26.dp),
                contentAlignment = Alignment.Center
            ) {
                when {
                    error -> Text(stringResource(R.string.pairing_firebase_error), color = Sos)
                    code == null -> CircularProgressIndicator()
                    else -> Text(
                        code!!, fontSize = 40.sp, fontWeight = FontWeight.Bold,
                        letterSpacing = 8.sp, color = Primary
                    )
                }
            }

            Spacer(Modifier.weight(1f))
            Button(
                onClick = onReady,
                enabled = code != null,
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.action_continue)) }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/* ----------------------------- CÔTÉ ENFANT ----------------------------- */

/** L'enfant saisit le code fourni par le parent pour rejoindre la famille. */
@Composable
fun ChildPairingScreen(prefs: AppPrefs, onPaired: () -> Unit) {
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val codeNotFound = stringResource(R.string.pairing_code_not_found)

    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().padding(24.dp).windowInsetsPadding(WindowInsets.safeDrawing),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(40.dp))
            Box(
                Modifier.size(64.dp).background(Cyan.copy(0.15f), RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.Link, null, tint = Cyan, modifier = Modifier.size(30.dp)) }
            Spacer(Modifier.height(18.dp))
            Text(stringResource(R.string.pairing_child_title), style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(R.string.pairing_child_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(28.dp))
            OutlinedTextField(
                value = code,
                onValueChange = { if (it.length <= 6) { code = it.uppercase(); error = null } },
                label = { Text(stringResource(R.string.pairing_code_label)) },
                singleLine = true,
                isError = error != null,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                modifier = Modifier.fillMaxWidth()
            )
            if (error != null) {
                Text(error!!, color = Sos, style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 6.dp).align(Alignment.Start))
            }

            Spacer(Modifier.weight(1f))
            Button(
                onClick = {
                    loading = true
                    error = null
                    scope.launch {
                        val fid = runCatching { FamilyRepository.joinFamily(code) }.getOrNull()
                        loading = false
                        if (fid != null) {
                            prefs.familyId = fid
                            prefs.childId = FamilyRepository.uid
                            onPaired()
                        } else {
                            error = codeNotFound
                        }
                    }
                },
                enabled = code.length == 6 && !loading,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (loading) CircularProgressIndicator(
                    modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary
                ) else Text(stringResource(R.string.pairing_join_button))
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

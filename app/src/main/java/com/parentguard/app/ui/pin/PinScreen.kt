package com.parentguard.app.ui.pin

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.parentguard.app.R
import com.parentguard.app.data.AppPrefs
import com.parentguard.app.ui.theme.Cyan
import com.parentguard.app.ui.theme.Primary
import com.parentguard.app.ui.theme.Sos

enum class PinMode { CREATE, UNLOCK }

private const val PIN_LENGTH = 4

/**
 * Écran de code PIN réutilisable.
 *  - CREATE : saisie puis confirmation, enregistre le PIN haché.
 *  - UNLOCK : saisie vérifiée contre le PIN stocké.
 * Appelle [onSuccess] une fois le PIN créé ou validé.
 */
@Composable
fun PinScreen(
    mode: PinMode,
    prefs: AppPrefs,
    onSuccess: () -> Unit,
) {
    var entry by remember { mutableStateOf("") }
    var firstPin by remember { mutableStateOf<String?>(null) } // CREATE : 1re saisie
    var error by remember { mutableStateOf<String?>(null) }

    val confirming = mode == PinMode.CREATE && firstPin != null
    val title = when {
        mode == PinMode.UNLOCK -> stringResource(R.string.pin_title_unlock)
        confirming -> stringResource(R.string.pin_title_confirm)
        else -> stringResource(R.string.pin_title_create)
    }
    val subtitle = when {
        mode == PinMode.UNLOCK -> stringResource(R.string.pin_subtitle_unlock)
        confirming -> stringResource(R.string.pin_subtitle_confirm)
        else -> stringResource(R.string.pin_subtitle_create)
    }

    // Hissées hors des fonctions non-composables ci-dessous.
    val errMismatch = stringResource(R.string.pin_error_mismatch)
    val errIncorrect = stringResource(R.string.pin_error_incorrect)

    fun submit(pin: String) {
        when (mode) {
            PinMode.CREATE -> {
                val first = firstPin
                if (first == null) {
                    firstPin = pin
                    entry = ""
                } else if (first == pin) {
                    prefs.setPin(pin)
                    onSuccess()
                } else {
                    error = errMismatch
                    firstPin = null
                    entry = ""
                }
            }
            PinMode.UNLOCK -> {
                if (prefs.verifyPin(pin)) {
                    onSuccess()
                } else {
                    error = errIncorrect
                    entry = ""
                }
            }
        }
    }

    fun press(digit: String) {
        if (entry.length >= PIN_LENGTH) return
        error = null
        entry += digit
        if (entry.length == PIN_LENGTH) submit(entry)
    }

    // Petit effet de secousse sur erreur
    val shake by animateDpAsState(
        targetValue = if (error != null) 6.dp else 0.dp,
        label = "shake"
    )

    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(24.dp)
                .windowInsetsPadding(WindowInsets.safeDrawing),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(32.dp))
            Box(
                Modifier.size(64.dp)
                    .background(Brush.linearGradient(listOf(Primary, Cyan)), CircleShape),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.Lock, null, tint = Color.White, modifier = Modifier.size(30.dp)) }

            Spacer(Modifier.height(20.dp))
            Text(title, style = MaterialTheme.typography.headlineSmall)
            Text(
                subtitle, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(28.dp))
            // Points indicateurs
            Row(
                Modifier.offset(x = shake),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                repeat(PIN_LENGTH) { i ->
                    val filled = i < entry.length
                    Box(
                        Modifier.size(16.dp).clip(CircleShape).background(
                            when {
                                error != null -> Sos
                                filled -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.outline
                            }
                        )
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                error ?: " ",
                color = Sos, style = MaterialTheme.typography.bodyMedium
            )

            Spacer(Modifier.weight(1f))
            Keypad(onDigit = ::press, onBackspace = {
                if (entry.isNotEmpty()) entry = entry.dropLast(1)
                error = null
            })
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun Keypad(onDigit: (String) -> Unit, onBackspace: () -> Unit) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("", "0", "⌫"),
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                row.forEach { key ->
                    when (key) {
                        "" -> Spacer(Modifier.size(70.dp))
                        "⌫" -> KeyButton(onClick = onBackspace) {
                            Icon(Icons.AutoMirrored.Rounded.Backspace, stringResource(R.string.cd_delete),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        else -> KeyButton(onClick = { onDigit(key) }) {
                            Text(key, fontSize = 26.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.size(70.dp)
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
    }
}

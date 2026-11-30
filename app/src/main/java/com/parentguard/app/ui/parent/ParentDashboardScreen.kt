package com.parentguard.app.ui.parent

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.parentguard.app.data.AppPrefs
import com.parentguard.app.ui.components.*
import com.parentguard.app.ui.theme.*

@Composable
fun ParentDashboardScreen(
    prefs: AppPrefs,
    modifier: Modifier = Modifier,
    onOpenTab: (QuickTarget) -> Unit,
    onOpenProtection: () -> Unit,
) {
    val name = prefs.childName
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Bonjour 👋", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Tout est sous contrôle.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onOpenProtection) {
                Icon(Icons.Rounded.Settings, "Protection et réglages")
            }
        }
        Spacer(Modifier.height(14.dp))

        // Carte statut enfant (héro)
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(Primary, Color(0xFF1D2FB0))))
                .padding(16.dp)
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(44.dp).background(Color.White.copy(0.18f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) { Text(name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.SemiBold) }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text(name, color = Color.White, style = MaterialTheme.typography.titleMedium)
                        Text("📍 École Jules-Ferry · il y a 2 min", color = Color.White.copy(0.85f),
                            style = MaterialTheme.typography.bodyMedium)
                    }
                    StatusPill("En sûreté", Safe)
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeroStat("87%", "Batterie", Modifier.weight(1f))
                    HeroStat("2h14", "Écran", Modifier.weight(1f))
                    HeroStat("OK", "Zone sûre", Modifier.weight(1f))
                }
            }
        }

        SectionLabel("Accès rapide")
        QuickCard(Icons.Rounded.Place, Primary, "Localiser $name", "Carte en temps réel · zones sûres",
            pill = "Live" to Safe) { onOpenTab(QuickTarget.MAP) }
        Spacer(Modifier.height(10.dp))
        QuickCard(Icons.Rounded.Mic, Cyan, "Écoute transparente", "Avec notification côté enfant") {
            onOpenTab(QuickTarget.LISTEN)
        }
        Spacer(Modifier.height(10.dp))
        QuickCard(Icons.Rounded.Block, Warn, "Blocage & horaires", "Pause prévue à 21:00",
            pill = "3 règles" to Warn) { onOpenTab(QuickTarget.BLOCK) }

        SectionLabel("Dernières alertes")
        PgCard {
            RowItem(Icons.Rounded.Check, Safe, "Arrivée à l'école", "08:12 · zone sûre")
            Spacer(Modifier.height(12.dp))
            RowItem(Icons.Rounded.Schedule, Primary, "Pause du soir activée", "Hier 21:00")
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun HeroStat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .background(Color.White.copy(0.12f), RoundedCornerShape(13.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Text(value, color = Color.White, style = MaterialTheme.typography.titleLarge)
        Text(label, color = Color.White.copy(0.82f), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun QuickCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconBg: Color,
    title: String,
    subtitle: String,
    pill: Pair<String, Color>? = null,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, iconBg)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            pill?.let { StatusPill(it.first, it.second) }
        }
    }
}

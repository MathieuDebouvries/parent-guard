package com.parentguard.app.ui.parent

import android.app.Activity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parentguard.app.R
import com.parentguard.app.billing.BillingIds
import com.parentguard.app.billing.BillingManager
import com.parentguard.app.billing.Tier
import com.parentguard.app.data.AppPrefs
import com.parentguard.app.ui.components.PgCard
import com.parentguard.app.ui.components.StatusPill
import com.parentguard.app.ui.theme.Primary
import com.parentguard.app.ui.theme.Safe

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionScreen(prefs: AppPrefs, onBack: () -> Unit) {
    val context = LocalContext.current
    val activity = context as? Activity

    val currentTier by BillingManager.tier.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.sub_title)) },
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
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.sub_current, stringResource(currentTier.labelRes)),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                stringResource(R.string.sub_blurb),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))

            TierCard(
                tier = Tier.FREE,
                current = currentTier,
                features = listOf(stringResource(R.string.feat_realtime_location), stringResource(R.string.feat_sos_button)),
                productId = null,
                activity = activity,
            )
            Spacer(Modifier.height(12.dp))

            TierCard(
                tier = Tier.BASIC,
                current = currentTier,
                features = listOf(
                    stringResource(R.string.feat_all_free),
                    stringResource(R.string.feat_safe_zones),
                    stringResource(R.string.feat_schedules),
                ),
                productId = BillingIds.PRODUCT_BASIC,
                activity = activity,
            )
            Spacer(Modifier.height(12.dp))

            TierCard(
                tier = Tier.PREMIUM,
                current = currentTier,
                features = listOf(
                    stringResource(R.string.feat_all_basic),
                    stringResource(R.string.feat_app_blocking),
                    stringResource(R.string.feat_mic_listening),
                ),
                productId = BillingIds.PRODUCT_PREMIUM,
                activity = activity,
            )

            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(R.string.sub_payment_note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun TierCard(
    tier: Tier,
    current: Tier,
    features: List<String>,
    productId: String?,
    activity: Activity?,
) {
    val isCurrent = current == tier
    PgCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(tier.labelRes), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (isCurrent) StatusPill(stringResource(R.string.sub_current_pill), Safe)
        }
        Spacer(Modifier.height(10.dp))
        features.forEach { f ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                Icon(Icons.Rounded.Check, null, tint = Safe, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(f, style = MaterialTheme.typography.bodyMedium)
            }
        }

        if (productId != null && !isCurrent) {
            Spacer(Modifier.height(12.dp))
            val monthly = BillingManager.formattedPrice(productId, BillingIds.PLAN_MONTHLY)
            val yearly = BillingManager.formattedPrice(productId, BillingIds.PLAN_YEARLY)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { activity?.let { BillingManager.purchase(it, productId, BillingIds.PLAN_MONTHLY) } },
                    enabled = activity != null,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(monthly?.let { stringResource(R.string.sub_per_month, it) } ?: stringResource(R.string.sub_monthly))
                }
                OutlinedButton(
                    onClick = { activity?.let { BillingManager.purchase(it, productId, BillingIds.PLAN_YEARLY) } },
                    enabled = activity != null,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(yearly?.let { stringResource(R.string.sub_per_year, it) } ?: stringResource(R.string.sub_yearly))
                }
            }
        }
    }
}

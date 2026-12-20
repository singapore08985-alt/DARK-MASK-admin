package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.darkmask.core.DarkMaskConstants
import com.darkmask.core.RecentChange
import com.darkmask.core.StoreStatus
import com.example.R
import com.example.data.DashboardMetrics
import com.example.ui.AdminDestination
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonBadge
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonPurpleSoft
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    storeName: String,
    adminEmail: String,
    metrics: DashboardMetrics,
    recentChanges: List<RecentChange>,
    syncError: String?,
    isWideScreen: Boolean,
    onRetrySync: () -> Unit,
    onNavigate: (AdminDestination) -> Unit,
    onNewApp: () -> Unit,
    modifier: Modifier = Modifier,
    aiMaintenanceEnabled: Boolean = false,
    aiConfigSynced: Boolean = false,
    pendingPaymentsCount: Int = 0,
    unreadPaymentsCount: Int = 0,
    recentChangesError: String? = null,
    onOpenPaymentRequests: () -> Unit = {}
) {
  val statusTint = when (metrics.storeStatus) {
    StoreStatus.OPEN -> EmeraldGlow
    StoreStatus.CLOSED -> CrimsonGlow
    StoreStatus.MAINTENANCE -> AmberGlow
  }

  LazyColumn(
      modifier = modifier
          .fillMaxSize()
          .testTag("dashboard_screen"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    item {
      Box(
          modifier = Modifier
              .fillMaxWidth()
              .height(176.dp)
              .clip(RoundedCornerShape(24.dp))
              .border(
                  1.dp,
                  Brush.linearGradient(
                      listOf(NeonPurple.copy(alpha = 0.7f), ElectricBlue.copy(alpha = 0.6f))
                  ),
                  RoundedCornerShape(24.dp)
              )
      ) {
        Image(
            painter = painterResource(id = R.drawable.img_admin_hero),
            contentDescription = "Command center banner",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            ObsidianVoid.copy(alpha = 0.92f),
                            ObsidianVoid.copy(alpha = 0.65f),
                            ObsidianVoid.copy(alpha = 0.25f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
          ) {
            NeonBadge(
                text = "Store ${metrics.storeStatus.label}",
                color = statusTint,
                dot = true
            )
            IconButton(
                onClick = onRetrySync,
                modifier = Modifier.testTag("dashboard_refresh_button")
            ) {
              Icon(
                  imageVector = Icons.Rounded.Refresh,
                  contentDescription = "Refresh live database sync",
                  tint = ElectricBlueSoft
              )
            }
          }
          Column {
            Text(
                text = storeName.ifBlank { DarkMaskConstants.DEFAULT_STORE_NAME },
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Icon(
                  imageVector = Icons.Rounded.VerifiedUser,
                  contentDescription = null,
                  tint = NeonPurpleSoft,
                  modifier = Modifier.size(14.dp)
              )
              Text(
                  text = adminEmail.ifBlank { "Authorized Owner" },
                  style = MaterialTheme.typography.labelSmall,
                  color = TextSecondary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
              )
            }
          }
        }
      }
    }

    if (!syncError.isNullOrBlank()) {
      item {
        GlassCard(
            accentBrush = Brush.linearGradient(listOf(CrimsonGlow, AmberGlow)),
            contentPadding = PaddingValues(14.dp)
        ) {
          Text(
              text = "Database Sync Alert",
              style = MaterialTheme.typography.labelLarge,
              color = CrimsonGlow
          )
          Spacer(Modifier.height(4.dp))
          Text(
              text = syncError,
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary
          )
        }
      }
    }

    item {
      val aiAccent = if (aiMaintenanceEnabled) AmberGlow else ElectricBlue
      GlassCard(
          modifier = Modifier
              .fillMaxWidth()
              .testTag("dashboard_ai_control_card"),
          accentBrush = Brush.linearGradient(
              listOf(
                  if (aiMaintenanceEnabled) AmberGlow.copy(alpha = 0.75f) else NeonPurple.copy(alpha = 0.7f),
                  ElectricBlue.copy(alpha = 0.6f)
              )
          ),
          contentPadding = PaddingValues(16.dp),
          onClick = { onNavigate(AdminDestination.AI_CONTROL) }
      ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Box(
              modifier = Modifier
                  .size(44.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(aiAccent.copy(alpha = 0.16f)),
              contentAlignment = Alignment.Center
          ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = "Main AI Control Center",
                tint = aiAccent,
                modifier = Modifier.size(24.dp)
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Text(
                  text = "Main AI Control Center",
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = TextPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
              )
            }
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              NeonBadge(
                  text = if (aiMaintenanceEnabled) "Maintenance ON" else "Operational",
                  color = if (aiMaintenanceEnabled) AmberGlow else EmeraldGlow,
                  dot = true
              )
              if (aiConfigSynced) {
                Text(
                    text = "Synced",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricBlueSoft
                )
              }
            }
          }
          Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
              contentDescription = "Open Main AI Control Center",
              tint = ElectricBlueSoft,
              modifier = Modifier.size(22.dp)
          )
        }
      }
    }

    item {
      val payAccent = if (pendingPaymentsCount > 0 || unreadPaymentsCount > 0) AmberGlow else EmeraldGlow
      GlassCard(
          modifier = Modifier
              .fillMaxWidth()
              .testTag("dashboard_payment_requests_card"),
          accentBrush = Brush.linearGradient(
              listOf(payAccent.copy(alpha = 0.7f), ElectricBlue.copy(alpha = 0.45f))
          ),
          contentPadding = PaddingValues(16.dp),
          onClick = onOpenPaymentRequests
      ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Box(
              modifier = Modifier
                  .size(44.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(payAccent.copy(alpha = 0.16f)),
              contentAlignment = Alignment.Center
          ) {
            Icon(
                imageVector = Icons.Rounded.ReceiptLong,
                contentDescription = "Payment Requests",
                tint = payAccent,
                modifier = Modifier.size(24.dp)
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Payment Requests",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              NeonBadge(
                  text = if (pendingPaymentsCount > 0) "$pendingPaymentsCount Pending" else "All Clear",
                  color = payAccent,
                  dot = true
              )
              if (unreadPaymentsCount > 0) {
                NeonBadge(
                    text = "$unreadPaymentsCount New",
                    color = CrimsonGlow
                )
              }
            }
          }
          Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
              contentDescription = "Open Payment Requests",
              tint = ElectricBlueSoft,
              modifier = Modifier.size(22.dp)
          )
        }
      }
    }

    item {
      Text(
          text = "Live Command Metrics",
          style = MaterialTheme.typography.titleLarge,
          color = TextPrimary
      )
      Spacer(Modifier.height(10.dp))
      val metricItems = listOf(
          MetricTileData("Total Apps", metrics.totalApps.toString(), Icons.Rounded.Apps, ElectricBlue, "All catalog entries"),
          MetricTileData("Published", metrics.publishedApps.toString(), Icons.Rounded.Public, EmeraldGlow, "Live on public store"),
          MetricTileData("Draft Apps", metrics.draftApps.toString(), Icons.Rounded.EditNote, NeonPurpleSoft, "Private admin only"),
          MetricTileData("Categories", metrics.totalCategories.toString(), Icons.Rounded.Category, ElectricBlueSoft, "${metrics.enabledCategories} enabled"),
          MetricTileData("Featured", metrics.featuredApps.toString(), Icons.Rounded.Star, AmberGlow, "Pinned at store top"),
          MetricTileData("Store Status", metrics.storeStatus.label, Icons.Rounded.Storefront, statusTint, "Public visibility")
      )

      val columns = if (isWideScreen) 3 else 2
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        metricItems.chunked(columns).forEach { rowItems ->
          Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            rowItems.forEach { item ->
              MetricGlassCard(
                  data = item,
                  modifier = Modifier.weight(1f)
              )
            }
            repeat(columns - rowItems.size) {
              Spacer(Modifier.weight(1f))
            }
          }
        }
      }
    }

    item {
      Text(
          text = "Quick Actions",
          style = MaterialTheme.typography.titleLarge,
          color = TextPrimary
      )
      Spacer(Modifier.height(10.dp))
      LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
          QuickActionChip(
              label = if (pendingPaymentsCount > 0) "Payments ($pendingPaymentsCount)" else "Payment Requests",
              icon = Icons.Rounded.ReceiptLong,
              accent = if (pendingPaymentsCount > 0) AmberGlow else EmeraldGlow,
              onClick = onOpenPaymentRequests,
              testTag = "quick_payment_requests"
          )
        }
        item {
          QuickActionChip(
              label = "AI Control",
              icon = Icons.Rounded.AutoAwesome,
              accent = ElectricBlue,
              onClick = { onNavigate(AdminDestination.AI_CONTROL) },
              testTag = "quick_ai_control"
          )
        }
        item {
          QuickActionChip(
              label = "Add New App",
              icon = Icons.Rounded.AddCircle,
              accent = NeonPurple,
              onClick = onNewApp,
              testTag = "quick_add_app"
          )
        }
        item {
          QuickActionChip(
              label = "INR Pricing",
              icon = Icons.Rounded.CurrencyRupee,
              accent = ElectricBlue,
              onClick = { onNavigate(AdminDestination.PRICING) },
              testTag = "quick_pricing"
          )
        }
        item {
          QuickActionChip(
              label = "Categories",
              icon = Icons.Rounded.Category,
              accent = EmeraldGlow,
              onClick = { onNavigate(AdminDestination.CATEGORIES) },
              testTag = "quick_categories"
          )
        }
        item {
          QuickActionChip(
              label = "Store Settings",
              icon = Icons.Rounded.Storefront,
              accent = AmberGlow,
              onClick = { onNavigate(AdminDestination.STORE) },
              testTag = "quick_store"
          )
        }
      }
    }

    item {
      Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
              imageVector = Icons.Rounded.History,
              contentDescription = null,
              tint = ElectricBlueSoft,
              modifier = Modifier.size(20.dp)
          )
          Text(
              text = "Recent Changes",
              style = MaterialTheme.typography.titleLarge,
              color = TextPrimary
          )
        }
        Text(
            text = "${recentChanges.size} logs",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
      }
    }

    if (!recentChangesError.isNullOrBlank()) {
      item {
        GlassCard(
            modifier = Modifier.testTag("recent_changes_error_card"),
            accentBrush = Brush.linearGradient(
                listOf(AmberGlow.copy(alpha = 0.7f), CrimsonGlow.copy(alpha = 0.55f))
            ),
            contentPadding = PaddingValues(16.dp)
        ) {
          Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                  text = "/recentChanges Sync Warning",
                  style = MaterialTheme.typography.titleMedium,
                  color = AmberGlow
              )
              Spacer(Modifier.height(4.dp))
              Text(
                  text = recentChangesError,
                  style = MaterialTheme.typography.bodySmall,
                  color = TextSecondary
              )
            }
            IconButton(
                onClick = onRetrySync,
                modifier = Modifier.testTag("recent_changes_retry_button")
            ) {
              Icon(
                  imageVector = Icons.Rounded.Refresh,
                  contentDescription = "Retry recent changes sync",
                  tint = AmberGlow
              )
            }
          }
        }
      }
    }

    if (recentChanges.isEmpty()) {
      item {
        GlassCard(contentPadding = PaddingValues(18.dp)) {
          Text(
              text = stringResource(R.string.empty_recent_changes),
              style = MaterialTheme.typography.bodyMedium,
              color = TextSecondary
          )
          Spacer(Modifier.height(4.dp))
          Text(
              text = "Every draft save, publish, price change, and store update will be logged here in real time.",
              style = MaterialTheme.typography.bodySmall,
              color = TextMuted
          )
        }
      }
    } else {
      items(recentChanges.take(12), key = { it.id }) { change ->
        RecentChangeRow(change)
      }
    }

    item { Spacer(Modifier.height(72.dp)) }
  }
}

private data class MetricTileData(
    val title: String,
    val value: String,
    val icon: ImageVector,
    val accent: Color,
    val footnote: String
)

@Composable
private fun MetricGlassCard(
    data: MetricTileData,
    modifier: Modifier = Modifier
) {
  GlassCard(
      modifier = modifier,
      accentBrush = Brush.linearGradient(
          listOf(data.accent.copy(alpha = 0.55f), GlassBorderSubtle.copy(alpha = 0.5f))
      ),
      contentPadding = PaddingValues(15.dp)
  ) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
          text = data.title.uppercase(),
          style = MaterialTheme.typography.labelSmall,
          color = TextSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
      )
      Box(
          modifier = Modifier
              .size(32.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(data.accent.copy(alpha = 0.16f)),
          contentAlignment = Alignment.Center
      ) {
        Icon(
            imageVector = data.icon,
            contentDescription = data.title,
            tint = data.accent,
            modifier = Modifier.size(18.dp)
        )
      }
    }
    Spacer(Modifier.height(10.dp))
    Text(
        text = data.value,
        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
        color = TextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
    Spacer(Modifier.height(4.dp))
    Text(
        text = data.footnote,
        style = MaterialTheme.typography.bodySmall,
        color = TextMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
  }
}

@Composable
private fun QuickActionChip(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
  Row(
      modifier = Modifier
          .height(48.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(accent.copy(alpha = 0.14f))
          .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
          .clickable(onClick = onClick)
          .padding(horizontal = 16.dp)
          .testTag(testTag),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
    Text(label, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
  }
}

@Composable
private fun RecentChangeRow(change: RecentChange) {
  val accent = when {
    change.action.contains("DELETE") -> CrimsonGlow
    change.action.contains("PUBLISH") -> EmeraldGlow
    change.action.contains("PRICE") -> ElectricBlue
    change.action.contains("FEATURE") -> AmberGlow
    else -> NeonPurpleSoft
  }
  val timeText = if (change.timestamp > 0L) {
    SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(change.timestamp))
  } else "Just now"

  GlassCard(
      contentPadding = PaddingValues(14.dp),
      accentBrush = Brush.linearGradient(listOf(accent.copy(alpha = 0.35f), GlassBorderSubtle.copy(alpha = 0.4f)))
  ) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Box(
          modifier = Modifier
              .size(10.dp)
              .clip(CircleShape)
              .background(accent)
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
            text = "${change.action.replace('_', ' ')} • ${change.target}",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (change.details.isNotBlank()) {
          Text(
              text = change.details,
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
          )
        }
      }
      Text(
          text = timeText,
          style = MaterialTheme.typography.labelSmall,
          color = TextMuted
      )
    }
  }
}

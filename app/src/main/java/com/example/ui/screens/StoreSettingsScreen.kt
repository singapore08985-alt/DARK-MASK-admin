package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.darkmask.core.StoreApp
import com.darkmask.core.StoreSettings
import com.darkmask.core.StoreStatus
import com.darkmask.core.StoreValidators
import com.example.R
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonBadge
import com.example.ui.components.NeonGradientButton
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun StoreSettingsScreen(
    settings: StoreSettings,
    publishedApps: List<StoreApp>,
    onSaveSettings: (StoreSettings) -> Unit,
    onToggleFeatured: (StoreApp, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onOpenCategories: (() -> Unit)? = null,
    paymentEnabled: Boolean = true,
    paymentUpiId: String = "",
    pendingPaymentsCount: Int = 0,
    onOpenPayments: (() -> Unit)? = null
) {
  var storeName by remember { mutableStateOf(settings.storeName) }
  var storeLogoUrl by remember { mutableStateOf(settings.storeLogoUrl) }
  var homeBannerUrl by remember { mutableStateOf(settings.homeBannerUrl) }
  var announcement by remember { mutableStateOf(settings.announcementMessage) }
  var description by remember { mutableStateOf(settings.storeDescription) }
  var maintenanceMode by remember { mutableStateOf(settings.maintenanceMode) }
  var storeOpen by remember { mutableStateOf(settings.storeOpen) }
  var downloadsEnabled by remember { mutableStateOf(settings.downloadsEnabled) }
  var validationError by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(settings.updatedAt) {
    storeName = settings.storeName
    storeLogoUrl = settings.storeLogoUrl
    homeBannerUrl = settings.homeBannerUrl
    announcement = settings.announcementMessage
    description = settings.storeDescription
    maintenanceMode = settings.maintenanceMode
    storeOpen = settings.storeOpen
    downloadsEnabled = settings.downloadsEnabled
  }

  val previewStatus = when {
    maintenanceMode -> StoreStatus.MAINTENANCE
    !storeOpen -> StoreStatus.CLOSED
    else -> StoreStatus.OPEN
  }
  val previewColor = when (previewStatus) {
    StoreStatus.OPEN -> EmeraldGlow
    StoreStatus.CLOSED -> CrimsonGlow
    StoreStatus.MAINTENANCE -> AmberGlow
  }

  LazyColumn(
      modifier = modifier
          .fillMaxSize()
          .testTag("store_settings_screen"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    item {
      Box(
          modifier = Modifier
              .fillMaxWidth()
              .height(152.dp)
              .clip(RoundedCornerShape(22.dp))
              .border(
                  1.dp,
                  Brush.linearGradient(listOf(NeonPurple, ElectricBlue)),
                  RoundedCornerShape(22.dp)
              )
      ) {
        if (homeBannerUrl.isNotBlank() && StoreValidators.isValidRequiredHttpsUrl(homeBannerUrl)) {
          AsyncImage(
              model = homeBannerUrl,
              contentDescription = "Store home banner preview",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize()
          )
        } else {
          Image(
              painter = painterResource(id = R.drawable.img_store_banner),
              contentDescription = "Default store banner",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize()
          )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianVoid.copy(alpha = 0.55f))
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
          NeonBadge(text = "Live Preview • ${previewStatus.label}", color = previewColor, dot = true)
          Column {
            Text(
                text = storeName.ifBlank { "Infotech Success App Store" },
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            if (announcement.isNotBlank()) {
              Text(
                  text = announcement,
                  style = MaterialTheme.typography.bodySmall,
                  color = ElectricBlue,
                  maxLines = 1
              )
            }
          }
        }
      }
    }

    if (onOpenPayments != null) {
      item {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("open_payment_management_card"),
            accentBrush = Brush.linearGradient(listOf(NeonPurple, ElectricBlue)),
            contentPadding = PaddingValues(16.dp),
            onClick = onOpenPayments
        ) {
          Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
          ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
              Icon(
                  imageVector = Icons.Rounded.QrCode2,
                  contentDescription = "Payment Management",
                  tint = ElectricBlue,
                  modifier = Modifier.size(28.dp)
              )
              Column {
                Text("Payment Management", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                    text = "${if (paymentEnabled) "UPI ON" else "UPI OFF"} • ${paymentUpiId.ifBlank { "Set UPI ID" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
              }
            }
            NeonBadge(
                text = if (pendingPaymentsCount > 0) "$pendingPaymentsCount Pending" else "Manage",
                color = if (pendingPaymentsCount > 0) AmberGlow else EmeraldGlow,
                dot = pendingPaymentsCount > 0
            )
          }
        }
      }
    }

    item {
      GlassCard(contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text("Branding & Announcements", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
          OutlinedTextField(
              value = storeName,
              onValueChange = { storeName = it; validationError = null },
              label = { Text("Store Name") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("store_name_input")
          )
          OutlinedTextField(
              value = storeLogoUrl,
              onValueChange = { storeLogoUrl = it; validationError = null },
              label = { Text("Store Logo URL (https://)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("store_logo_url_input")
          )
          OutlinedTextField(
              value = homeBannerUrl,
              onValueChange = { homeBannerUrl = it; validationError = null },
              label = { Text("Home Banner URL (https://)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("store_banner_url_input")
          )
          OutlinedTextField(
              value = announcement,
              onValueChange = { announcement = it },
              label = { Text("Announcement Message") },
              minLines = 2,
              modifier = Modifier.fillMaxWidth().testTag("store_announcement_input")
          )
          OutlinedTextField(
              value = description,
              onValueChange = { description = it },
              label = { Text("Store Description") },
              minLines = 2,
              modifier = Modifier.fillMaxWidth().testTag("store_description_input")
          )
        }
      }
    }

    item {
      GlassCard(contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Operational Controls", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
          ToggleRow("Store Open (Visible to public)", storeOpen) { storeOpen = it }
          ToggleRow("Maintenance Mode", maintenanceMode) { maintenanceMode = it }
          ToggleRow("Global APK Download Availability", downloadsEnabled) { downloadsEnabled = it }
        }
      }
    }

    if (!validationError.isNullOrBlank()) {
      item {
        Text(validationError!!, style = MaterialTheme.typography.bodySmall, color = CrimsonGlow)
      }
    }

    item {
      NeonGradientButton(
          text = "Save & Sync Store Settings",
          icon = Icons.Rounded.Save,
          onClick = {
            if (storeName.trim().length < 2) {
              validationError = "Store name must be at least 2 characters."
            } else if (!StoreValidators.isValidOptionalHttpsUrl(storeLogoUrl)) {
              validationError = "Store logo URL must be a valid https:// link."
            } else if (!StoreValidators.isValidOptionalHttpsUrl(homeBannerUrl)) {
              validationError = "Home banner URL must be a valid https:// link."
            } else {
              onSaveSettings(
                  StoreSettings(
                      storeName = storeName.trim(),
                      storeLogoUrl = storeLogoUrl.trim(),
                      homeBannerUrl = homeBannerUrl.trim(),
                      announcementMessage = announcement.trim(),
                      maintenanceMode = maintenanceMode,
                      storeOpen = storeOpen,
                      downloadsEnabled = downloadsEnabled,
                      storeDescription = description.trim()
                  )
              )
            }
          },
          modifier = Modifier
              .fillMaxWidth()
              .testTag("save_store_settings_button")
      )
    }

    if (onOpenCategories != null) {
      item {
        OutlinedButton(
            onClick = onOpenCategories,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("open_categories_button")
        ) {
          Icon(
              imageVector = Icons.Rounded.Category,
              contentDescription = null,
              tint = ElectricBlue,
              modifier = Modifier.size(18.dp)
          )
          Spacer(Modifier.size(8.dp))
          Text("Manage App Categories", color = TextPrimary)
        }
      }
    }

    item {
      Text("Featured Apps Quick Control", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
    }

    if (publishedApps.isEmpty()) {
      item {
        GlassCard(contentPadding = PaddingValues(16.dp)) {
          Text(
              text = "Publish apps first to pin them in the Featured carousel of the public App Store.",
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary
          )
        }
      }
    } else {
      items(publishedApps, key = { it.id }) { app ->
        GlassCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
          Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
          ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
              Icon(
                  imageVector = Icons.Rounded.Star,
                  contentDescription = null,
                  tint = if (app.featured) AmberGlow else TextSecondary,
                  modifier = Modifier.size(20.dp)
              )
              Text(
                  text = app.name,
                  style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                  color = TextPrimary
              )
            }
            Switch(
                checked = app.featured,
                onCheckedChange = { onToggleFeatured(app, it) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = TextPrimary,
                    checkedTrackColor = NeonPurple
                )
            )
          }
        }
      }
    }

    item { Spacer(Modifier.height(72.dp)) }
  }
}

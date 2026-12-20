package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.darkmask.core.AiBrandingConfig
import com.darkmask.core.AiUpdateConfig
import com.darkmask.core.DarkMaskConstants
import com.darkmask.core.StoreValidators
import com.example.ui.AiControlFeedback
import com.example.ui.AiControlSection
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonBadge
import com.example.ui.components.NeonGradientButton
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonPurpleSoft
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
internal fun SectionFeedbackBanner(
    message: String?,
    isError: Boolean,
    modifier: Modifier = Modifier
) {
  if (message.isNullOrBlank()) return
  val accent = if (isError) CrimsonGlow else EmeraldGlow
  Row(
      modifier = modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .background(accent.copy(alpha = 0.12f))
          .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
          .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Icon(
        imageVector = if (isError) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
        contentDescription = null,
        tint = accent,
        modifier = Modifier.size(18.dp)
    )
    Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        color = if (isError) CrimsonGlow else EmeraldGlow
    )
  }
}

@Composable
internal fun AiBrandingCard(
    branding: AiBrandingConfig,
    isSaving: Boolean,
    feedback: AiControlFeedback,
    onSaveBranding: (AiBrandingConfig) -> Unit
) {
  var appName by remember { mutableStateOf(branding.appName) }
  var tagline by remember { mutableStateOf(branding.tagline) }
  var logoUrl by remember { mutableStateOf(branding.logoUrl) }
  var iconUrl by remember { mutableStateOf(branding.iconUrl) }
  var validationError by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(branding.updatedAt, branding.appName, branding.tagline, branding.logoUrl, branding.iconUrl) {
    appName = branding.appName
    tagline = branding.tagline
    logoUrl = branding.logoUrl
    iconUrl = branding.iconUrl
  }

  val previewUrl = logoUrl.takeIf { StoreValidators.isValidRequiredHttpsUrl(it) }
      ?: iconUrl.takeIf { StoreValidators.isValidRequiredHttpsUrl(it) }

  GlassCard(
      modifier = Modifier
          .fillMaxWidth()
          .testTag("ai_branding_card"),
      accentBrush = Brush.linearGradient(
          listOf(ElectricBlue.copy(alpha = 0.55f), NeonPurple.copy(alpha = 0.35f))
      ),
      contentPadding = PaddingValues(18.dp)
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
          Box(
              modifier = Modifier
                  .size(40.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(ElectricBlue.copy(alpha = 0.16f)),
              contentAlignment = Alignment.Center
          ) {
            Icon(
                imageVector = Icons.Rounded.Palette,
                contentDescription = "AI Branding",
                tint = ElectricBlue,
                modifier = Modifier.size(22.dp)
            )
          }
          Column {
            Text(
                text = "AI Branding",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
            Text(
                text = "systemConfig/branding",
                style = MaterialTheme.typography.labelSmall,
                color = ElectricBlueSoft
            )
          }
        }
        NeonBadge(text = "Live", color = ElectricBlue, dot = true)
      }

      // Live Identity Preview
      Row(
          modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(ObsidianSurface.copy(alpha = 0.72f))
              .border(1.dp, GlassBorderSubtle.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
              .padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(NeonPurple.copy(alpha = 0.35f), ElectricBlue.copy(alpha = 0.35f))))
                .border(1.dp, ElectricBlue.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
          if (previewUrl != null) {
            AsyncImage(
                model = previewUrl,
                contentDescription = "Main AI logo preview",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
          } else {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = "Default AI emblem",
                tint = TextPrimary,
                modifier = Modifier.size(26.dp)
            )
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
              text = appName.ifBlank { DarkMaskConstants.DEFAULT_AI_NAME },
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = TextPrimary
          )
          Text(
              text = tagline.ifBlank { DarkMaskConstants.DEFAULT_AI_TAGLINE },
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary
          )
        }
      }

      OutlinedTextField(
          value = appName,
          onValueChange = { appName = it; validationError = null },
          label = { Text("Main AI Name") },
          singleLine = true,
          modifier = Modifier
              .fillMaxWidth()
              .testTag("ai_branding_name_input")
      )
      OutlinedTextField(
          value = tagline,
          onValueChange = { tagline = it },
          label = { Text("Tagline") },
          singleLine = true,
          modifier = Modifier
              .fillMaxWidth()
              .testTag("ai_branding_tagline_input")
      )
      OutlinedTextField(
          value = logoUrl,
          onValueChange = { logoUrl = it; validationError = null },
          label = { Text("Logo URL (https://)") },
          singleLine = true,
          modifier = Modifier
              .fillMaxWidth()
              .testTag("ai_branding_logo_input")
      )
      OutlinedTextField(
          value = iconUrl,
          onValueChange = { iconUrl = it; validationError = null },
          label = { Text("Icon URL (https://)") },
          singleLine = true,
          modifier = Modifier
              .fillMaxWidth()
              .testTag("ai_branding_icon_input")
      )

      val activeMessage = validationError
          ?: feedback.takeIf { it.section == AiControlSection.BRANDING }?.message
      val activeIsError = validationError != null ||
          (feedback.section == AiControlSection.BRANDING && feedback.isError)
      SectionFeedbackBanner(message = activeMessage, isError = activeIsError)

      if (isSaving) {
        SavingIndicatorRow("Syncing branding to Firebase…")
      } else {
        NeonGradientButton(
            text = "Save Branding Settings",
            icon = Icons.Rounded.Save,
            onClick = {
              val candidate = AiBrandingConfig(
                  appName = appName.trim(),
                  tagline = tagline.trim(),
                  logoUrl = logoUrl.trim(),
                  iconUrl = iconUrl.trim()
              )
              val err = StoreValidators.validateAiBranding(candidate)
              if (err != null) {
                validationError = err
              } else {
                validationError = null
                onSaveBranding(candidate)
              }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("save_ai_branding_button")
        )
      }
    }
  }
}

@Composable
internal fun AiUpdateCard(
    update: AiUpdateConfig,
    isSaving: Boolean,
    feedback: AiControlFeedback,
    onSaveUpdate: (AiUpdateConfig) -> Unit
) {
  var latestVersion by remember { mutableStateOf(update.latestVersion) }
  var title by remember { mutableStateOf(update.title) }
  var description by remember { mutableStateOf(update.description) }
  var releaseNotes by remember { mutableStateOf(update.releaseNotes) }
  var apkDownloadUrl by remember { mutableStateOf(update.apkDownloadUrl) }
  var notifyEnabled by remember { mutableStateOf(update.notifyEnabled) }
  var forceUpdate by remember { mutableStateOf(update.forceUpdate) }
  var validationError by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(
      update.updatedAt,
      update.latestVersion,
      update.title,
      update.description,
      update.releaseNotes,
      update.apkDownloadUrl,
      update.notifyEnabled,
      update.forceUpdate
  ) {
    latestVersion = update.latestVersion
    title = update.title
    description = update.description
    releaseNotes = update.releaseNotes
    apkDownloadUrl = update.apkDownloadUrl
    notifyEnabled = update.notifyEnabled
    forceUpdate = update.forceUpdate
  }

  val badgeColor = when {
    forceUpdate -> CrimsonGlow
    notifyEnabled -> AmberGlow
    else -> TextMuted
  }
  val badgeLabel = when {
    forceUpdate -> "Force On"
    notifyEnabled -> "Notify On"
    else -> "Standby"
  }

  GlassCard(
      modifier = Modifier
          .fillMaxWidth()
          .testTag("ai_update_card"),
      accentBrush = Brush.linearGradient(
          listOf(
              if (forceUpdate) CrimsonGlow.copy(alpha = 0.65f) else NeonPurple.copy(alpha = 0.55f),
              ElectricBlue.copy(alpha = 0.4f)
          )
      ),
      contentPadding = PaddingValues(18.dp)
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
          Box(
              modifier = Modifier
                  .size(40.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(NeonPurple.copy(alpha = 0.18f)),
              contentAlignment = Alignment.Center
          ) {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = "AI Updates",
                tint = NeonPurpleSoft,
                modifier = Modifier.size(22.dp)
            )
          }
          Column {
            Text(
                text = "AI Update Manager",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
            Text(
                text = "systemConfig/update",
                style = MaterialTheme.typography.labelSmall,
                color = ElectricBlueSoft
            )
          }
        }
        NeonBadge(text = badgeLabel, color = badgeColor, dot = forceUpdate || notifyEnabled)
      }

      OutlinedTextField(
          value = latestVersion,
          onValueChange = { latestVersion = it; validationError = null },
          label = { Text("Latest Version (e.g., 2.4.0)") },
          singleLine = true,
          modifier = Modifier
              .fillMaxWidth()
              .testTag("ai_update_version_input")
      )
      OutlinedTextField(
          value = title,
          onValueChange = { title = it; validationError = null },
          label = { Text("Update Title") },
          singleLine = true,
          modifier = Modifier
              .fillMaxWidth()
              .testTag("ai_update_title_input")
      )
      OutlinedTextField(
          value = description,
          onValueChange = { description = it },
          label = { Text("Update Description") },
          minLines = 2,
          modifier = Modifier
              .fillMaxWidth()
              .testTag("ai_update_description_input")
      )
      OutlinedTextField(
          value = releaseNotes,
          onValueChange = { releaseNotes = it },
          label = { Text("Release Notes") },
          minLines = 3,
          modifier = Modifier
              .fillMaxWidth()
              .testTag("ai_update_notes_input")
      )
      OutlinedTextField(
          value = apkDownloadUrl,
          onValueChange = { apkDownloadUrl = it; validationError = null },
          label = { Text("APK Download URL (https://)") },
          singleLine = true,
          modifier = Modifier
              .fillMaxWidth()
              .testTag("ai_update_apk_url_input")
      )

      ToggleRow(
          label = "Enable Update Notifications",
          checked = notifyEnabled,
          onCheckedChange = { notifyEnabled = it; validationError = null }
      )

      ToggleRow(
          label = "Force Update Required",
          checked = forceUpdate,
          onCheckedChange = {
            forceUpdate = it
            if (it) notifyEnabled = true
            validationError = null
          }
      )

      if (forceUpdate) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(CrimsonGlow.copy(alpha = 0.12f))
                .border(1.dp, CrimsonGlow.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
              imageVector = Icons.Rounded.WarningAmber,
              contentDescription = null,
              tint = CrimsonGlow,
              modifier = Modifier.size(18.dp)
          )
          Text(
              text = "Force Update blocks older Main AI builds until users install the new APK URL.",
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary
          )
        }
      }

      val activeMessage = validationError
          ?: feedback.takeIf { it.section == AiControlSection.UPDATE }?.message
      val activeIsError = validationError != null ||
          (feedback.section == AiControlSection.UPDATE && feedback.isError)
      SectionFeedbackBanner(message = activeMessage, isError = activeIsError)

      if (isSaving) {
        SavingIndicatorRow("Syncing update settings to Firebase…")
      } else {
        NeonGradientButton(
            text = "Save Update Settings",
            icon = Icons.Rounded.Save,
            onClick = {
              val candidate = AiUpdateConfig(
                  latestVersion = latestVersion.trim(),
                  title = title.trim(),
                  description = description.trim(),
                  releaseNotes = releaseNotes.trim(),
                  apkDownloadUrl = apkDownloadUrl.trim(),
                  notifyEnabled = notifyEnabled,
                  forceUpdate = forceUpdate
              )
              val err = StoreValidators.validateAiUpdate(candidate)
              if (err != null) {
                validationError = err
              } else {
                validationError = null
                onSaveUpdate(candidate)
              }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("save_ai_update_button")
        )
      }
    }
  }
}

@Composable
internal fun SavingIndicatorRow(label: String) {
  Row(
      modifier = Modifier
          .fillMaxWidth()
          .height(52.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(ObsidianSurface.copy(alpha = 0.85f))
          .border(1.dp, ElectricBlue.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically
  ) {
    CircularProgressIndicator(
        color = ElectricBlue,
        strokeWidth = 2.5.dp,
        modifier = Modifier.size(20.dp)
    )
    Spacer(Modifier.width(10.dp))
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = ElectricBlueSoft
    )
  }
}

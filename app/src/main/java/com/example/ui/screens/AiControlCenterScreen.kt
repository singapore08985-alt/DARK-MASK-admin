package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.darkmask.core.AiBrandingConfig
import com.darkmask.core.AiMaintenanceConfig
import com.darkmask.core.AiUpdateConfig
import com.darkmask.core.DarkMaskConstants
import com.darkmask.core.MainAiSystemConfig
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
import com.example.ui.theme.GlassCardBase
import com.example.ui.theme.GlassCardElevated
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AiControlCenterScreen(
    systemConfig: MainAiSystemConfig,
    isSynced: Boolean,
    syncError: String?,
    busySection: AiControlSection?,
    feedback: AiControlFeedback,
    onRefresh: () -> Unit,
    onSaveMaintenance: (AiMaintenanceConfig) -> Unit,
    onSaveBranding: (AiBrandingConfig) -> Unit,
    onSaveUpdate: (AiUpdateConfig) -> Unit,
    modifier: Modifier = Modifier
) {
  val maintenanceLive = systemConfig.maintenance
  val liveColor = if (maintenanceLive.enabled) AmberGlow else EmeraldGlow
  val syncBadgeColor = when {
    !syncError.isNullOrBlank() -> CrimsonGlow
    isSynced -> EmeraldGlow
    else -> ElectricBlueSoft
  }
  val syncBadgeText = when {
    !syncError.isNullOrBlank() -> "Sync Alert"
    isSynced -> "Live Synced"
    else -> "Connecting"
  }

  Box(
      modifier = modifier.fillMaxSize(),
      contentAlignment = Alignment.TopCenter
  ) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp)
            .testTag("ai_control_center_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      // Hero Status Header
      item {
        GlassCard(
            accentBrush = Brush.linearGradient(
                listOf(
                    if (maintenanceLive.enabled) AmberGlow.copy(alpha = 0.8f) else NeonPurple.copy(alpha = 0.7f),
                    ElectricBlue.copy(alpha = 0.65f)
                )
            ),
            contentPadding = PaddingValues(18.dp)
        ) {
          Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
          ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              NeonBadge(text = syncBadgeText, color = syncBadgeColor, dot = true)
              NeonBadge(
                  text = if (maintenanceLive.enabled) "AI Maintenance" else "AI Operational",
                  color = liveColor,
                  dot = true,
                  modifier = Modifier.testTag("ai_live_status_badge")
              )
            }
            if (busySection == AiControlSection.REFRESH) {
              Box(
                  modifier = Modifier.size(48.dp),
                  contentAlignment = Alignment.Center
              ) {
                CircularProgressIndicator(
                    color = ElectricBlue,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(22.dp)
                )
              }
            } else {
              IconButton(
                  onClick = onRefresh,
                  modifier = Modifier.testTag("ai_control_refresh_button")
              ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Refresh systemConfig from Firebase",
                    tint = ElectricBlueSoft
                )
              }
            }
          }

          Spacer(Modifier.height(10.dp))
          Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = NeonPurple,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                  text = "MAIN AI CONTROL CENTER",
                  style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                  color = TextPrimary
              )
              Text(
                  text = "Live Firebase control • ${DarkMaskConstants.FIREBASE_PROJECT_ID} /systemConfig",
                  style = MaterialTheme.typography.bodySmall,
                  color = TextSecondary
              )
            }
          }

          val lastUpdated = listOf(
              maintenanceLive.updatedAt,
              systemConfig.branding.updatedAt,
              systemConfig.update.updatedAt
          ).maxOrNull() ?: 0L
          if (lastUpdated > 0L) {
            val formatted = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(lastUpdated))
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Last Firebase update: $formatted",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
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
                text = "Firebase /systemConfig Sync Error",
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

      if (feedback.section == AiControlSection.REFRESH && !feedback.message.isNullOrBlank()) {
        item {
          SectionFeedbackBanner(message = feedback.message, isError = feedback.isError)
        }
      }

      // 1. Full AI Maintenance Control
      item {
        AiMaintenanceCard(
            maintenance = maintenanceLive,
            isSaving = busySection == AiControlSection.MAINTENANCE,
            feedback = feedback,
            onSaveMaintenance = onSaveMaintenance
        )
      }

      // 2. AI Branding Management
      item {
        AiBrandingCard(
            branding = systemConfig.branding,
            isSaving = busySection == AiControlSection.BRANDING,
            feedback = feedback,
            onSaveBranding = onSaveBranding
        )
      }

      // 3. AI Update Management
      item {
        AiUpdateCard(
            update = systemConfig.update,
            isSaving = busySection == AiControlSection.UPDATE,
            feedback = feedback,
            onSaveUpdate = onSaveUpdate
        )
      }

      // Security Footer
      item {
        GlassCard(
            contentPadding = PaddingValues(14.dp),
            accentBrush = Brush.linearGradient(listOf(EmeraldGlow.copy(alpha = 0.4f), ElectricBlue.copy(alpha = 0.25f)))
        ) {
          Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = "Protected by owner authentication",
                tint = EmeraldGlow,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "Owner-only writes enforced by Firebase Auth & Realtime Database Rules. Targeted field updates preserve all unrelated database nodes.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
          }
        }
      }

      item { Spacer(Modifier.height(72.dp)) }
    }
  }
}

@Composable
private fun AiMaintenanceCard(
    maintenance: AiMaintenanceConfig,
    isSaving: Boolean,
    feedback: AiControlFeedback,
    onSaveMaintenance: (AiMaintenanceConfig) -> Unit
) {
  var enabled by remember { mutableStateOf(maintenance.enabled) }
  var title by remember { mutableStateOf(maintenance.title) }
  var description by remember { mutableStateOf(maintenance.description) }
  var estimatedReopenAt by remember { mutableStateOf(maintenance.estimatedReopenAt) }
  var statusLabel by remember { mutableStateOf(maintenance.statusLabel) }
  var validationError by remember { mutableStateOf<String?>(null) }
  var showEnableConfirmDialog by remember { mutableStateOf(false) }
  var pendingSaveEnable by remember { mutableStateOf(false) }

  LaunchedEffect(
      maintenance.updatedAt,
      maintenance.enabled,
      maintenance.title,
      maintenance.description,
      maintenance.estimatedReopenAt,
      maintenance.statusLabel
  ) {
    enabled = maintenance.enabled
    title = maintenance.title
    description = maintenance.description
    estimatedReopenAt = maintenance.estimatedReopenAt
    statusLabel = maintenance.statusLabel
  }

  val borderColor = if (enabled) AmberGlow else EmeraldGlow

  GlassCard(
      modifier = Modifier
          .fillMaxWidth()
          .testTag("ai_maintenance_card"),
      accentBrush = Brush.linearGradient(
          listOf(borderColor.copy(alpha = 0.72f), NeonPurple.copy(alpha = 0.35f))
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
                  .background(borderColor.copy(alpha = 0.16f)),
              contentAlignment = Alignment.Center
          ) {
            Icon(
                imageVector = Icons.Rounded.PowerSettingsNew,
                contentDescription = "Full AI Maintenance Control",
                tint = borderColor,
                modifier = Modifier.size(22.dp)
            )
          }
          Column {
            Text(
                text = "Full AI Maintenance",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
            Text(
                text = "systemConfig/maintenance",
                style = MaterialTheme.typography.labelSmall,
                color = ElectricBlueSoft
            )
          }
        }
        NeonBadge(
            text = if (enabled) "ON" else "OFF",
            color = borderColor,
            dot = true
        )
      }

      // Prominent ON/OFF Control Row
      Row(
          modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(
                  if (enabled) AmberGlow.copy(alpha = 0.12f) else GlassCardBase.copy(alpha = 0.7f)
              )
              .border(1.dp, borderColor.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
              .clickable(enabled = !isSaving) {
                if (!enabled) {
                  pendingSaveEnable = false
                  showEnableConfirmDialog = true
                } else {
                  enabled = false
                  if (statusLabel == "Under Maintenance") statusLabel = "Operational"
                }
              }
              .padding(horizontal = 14.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
          Text(
              text = if (enabled) "Maintenance Mode ACTIVE" else "Main AI Running Normally",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
              color = if (enabled) AmberGlow else TextPrimary
          )
          Text(
              text = "Affects the entire DARK MASK AI app (not just App Store).",
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary
          )
        }
        Switch(
            checked = enabled,
            enabled = !isSaving,
            onCheckedChange = { wantOn ->
              if (wantOn) {
                pendingSaveEnable = false
                showEnableConfirmDialog = true
              } else {
                enabled = false
                if (statusLabel == "Under Maintenance") statusLabel = "Operational"
              }
            },
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianVoid,
                checkedTrackColor = AmberGlow,
                uncheckedThumbColor = TextPrimary,
                uncheckedTrackColor = EmeraldGlow.copy(alpha = 0.45f)
            ),
            modifier = Modifier.testTag("ai_maintenance_switch")
        )
      }

      OutlinedTextField(
          value = title,
          onValueChange = { title = it; validationError = null },
          label = { Text("Maintenance Title") },
          singleLine = true,
          modifier = Modifier
              .fillMaxWidth()
              .testTag("ai_maintenance_title_input")
      )
      OutlinedTextField(
          value = description,
          onValueChange = { description = it; validationError = null },
          label = { Text("Description shown to users") },
          minLines = 2,
          modifier = Modifier
              .fillMaxWidth()
              .testTag("ai_maintenance_description_input")
      )
      OutlinedTextField(
          value = estimatedReopenAt,
          onValueChange = { estimatedReopenAt = it },
          label = { Text("Estimated Reopen Time (e.g., 20 Dec, 6:00 PM IST)") },
          singleLine = true,
          modifier = Modifier
              .fillMaxWidth()
              .testTag("ai_maintenance_reopen_input")
      )
      OutlinedTextField(
          value = statusLabel,
          onValueChange = { statusLabel = it; validationError = null },
          label = { Text("Status Label (e.g., Under Maintenance / Operational)") },
          singleLine = true,
          modifier = Modifier
              .fillMaxWidth()
              .testTag("ai_maintenance_status_label_input")
      )

      val activeMessage = validationError
          ?: feedback.takeIf { it.section == AiControlSection.MAINTENANCE }?.message
      val activeIsError = validationError != null ||
          (feedback.section == AiControlSection.MAINTENANCE && feedback.isError)
      SectionFeedbackBanner(message = activeMessage, isError = activeIsError)

      if (isSaving) {
        SavingIndicatorRow("Syncing maintenance to Firebase…")
      } else {
        NeonGradientButton(
            text = "Save Maintenance Settings",
            icon = Icons.Rounded.Save,
            onClick = {
              val candidate = AiMaintenanceConfig(
                  enabled = enabled,
                  title = title.trim(),
                  description = description.trim(),
                  estimatedReopenAt = estimatedReopenAt.trim(),
                  statusLabel = statusLabel.trim().ifBlank {
                    if (enabled) "Under Maintenance" else "Operational"
                  }
              )
              val err = StoreValidators.validateAiMaintenance(candidate)
              if (err != null) {
                validationError = err
              } else if (enabled && !maintenance.enabled) {
                pendingSaveEnable = true
                showEnableConfirmDialog = true
              } else {
                validationError = null
                onSaveMaintenance(candidate)
              }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("save_ai_maintenance_button")
        )
      }
    }
  }

  if (showEnableConfirmDialog) {
    AlertDialog(
        onDismissRequest = { showEnableConfirmDialog = false },
        containerColor = GlassCardElevated,
        icon = {
          Icon(
              imageVector = Icons.Rounded.WarningAmber,
              contentDescription = null,
              tint = AmberGlow,
              modifier = Modifier.size(30.dp)
          )
        },
        title = {
          Text(
              text = "Enable Full AI Maintenance?",
              style = MaterialTheme.typography.titleLarge,
              color = TextPrimary
          )
        },
        text = {
          Text(
              text = "This will put the ENTIRE DARK MASK AI application into maintenance mode immediately for all users via Firebase (systemConfig/maintenance). Continue?",
              style = MaterialTheme.typography.bodyMedium,
              color = TextSecondary
          )
        },
        confirmButton = {
          Button(
              onClick = {
                showEnableConfirmDialog = false
                enabled = true
                val resolvedLabel = if (statusLabel.isBlank() || statusLabel == "Operational") {
                  "Under Maintenance"
                } else {
                  statusLabel.trim()
                }
                val resolvedDesc = description.trim().ifBlank {
                  "DARK MASK AI is undergoing scheduled maintenance. Please check back shortly."
                }
                statusLabel = resolvedLabel
                description = resolvedDesc
                val candidate = AiMaintenanceConfig(
                    enabled = true,
                    title = title.trim().ifBlank { "Scheduled Maintenance" },
                    description = resolvedDesc,
                    estimatedReopenAt = estimatedReopenAt.trim(),
                    statusLabel = resolvedLabel
                )
                val err = StoreValidators.validateAiMaintenance(candidate)
                if (err != null) {
                  validationError = err
                } else {
                  validationError = null
                  if (pendingSaveEnable || !maintenance.enabled) {
                    onSaveMaintenance(candidate)
                  }
                }
              },
              colors = ButtonDefaults.buttonColors(
                  containerColor = AmberGlow,
                  contentColor = ObsidianVoid
              ),
              modifier = Modifier.testTag("confirm_enable_maintenance_button")
          ) {
            Text("Enable Now", fontWeight = FontWeight.Bold)
          }
        },
        dismissButton = {
          TextButton(
              onClick = { showEnableConfirmDialog = false },
              modifier = Modifier.testTag("cancel_enable_maintenance_button")
          ) {
            Text("Cancel", color = TextSecondary)
          }
        },
        modifier = Modifier.testTag("maintenance_confirm_dialog")
    )
  }
}

package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PublishedWithChanges
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.darkmask.core.AiUpdateConfig
import com.darkmask.core.DarkMaskConstants
import com.darkmask.core.MainAiUpdateBehavior
import com.darkmask.core.StoreValidators
import com.example.data.ApkInspector
import com.example.data.InspectedApkInfo
import com.example.data.UpdateVerificationReport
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
import com.example.ui.theme.GlassCardBase
import com.example.ui.theme.GlassCardElevated
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonPurpleSoft
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MainAiUpdateScreen(
    update: AiUpdateConfig,
    isSynced: Boolean,
    syncError: String?,
    busySection: AiControlSection?,
    feedback: AiControlFeedback,
    inspectedApk: InspectedApkInfo?,
    apkInspectProgress: Float?,
    apkInspectError: String?,
    isVerifying: Boolean,
    verification: UpdateVerificationReport?,
    onBack: () -> Unit,
    onSaveUpdate: (AiUpdateConfig) -> Unit,
    onPublishUpdate: (AiUpdateConfig) -> Unit,
    onDisableUpdate: (AiUpdateConfig) -> Unit,
    onInspectApk: (android.content.Context, Uri) -> Unit,
    onClearInspectedApk: () -> Unit,
    onTestConfig: (AiUpdateConfig, Int) -> Unit,
    modifier: Modifier = Modifier
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val apkPickerLauncher = rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) {
      onInspectApk(context, uri)
    }
  }

  var enabled by remember { mutableStateOf(update.enabled) }
  var forceUpdate by remember { mutableStateOf(update.forceUpdate) }
  var latestVersion by remember { mutableStateOf(update.latestVersion) }
  var latestVersionCodeText by remember {
    mutableStateOf(if (update.latestVersionCode > 0) update.latestVersionCode.toString() else "")
  }
  var updateTitle by remember { mutableStateOf(update.updateTitle) }
  var updateDescription by remember { mutableStateOf(update.updateDescription) }
  var releaseNotes by remember { mutableStateOf(update.releaseNotes) }
  var apkDownloadUrl by remember { mutableStateOf(update.apkDownloadUrl) }
  var testInstalledVersionText by remember { mutableStateOf("1") }
  var localError by remember { mutableStateOf<String?>(null) }
  var showForcePublishDialog by remember { mutableStateOf(false) }

  LaunchedEffect(
      update.updatedAt,
      update.enabled,
      update.forceUpdate,
      update.latestVersion,
      update.latestVersionCode,
      update.updateTitle,
      update.updateDescription,
      update.releaseNotes,
      update.apkDownloadUrl
  ) {
    enabled = update.enabled
    forceUpdate = update.forceUpdate
    latestVersion = update.latestVersion
    latestVersionCodeText = if (update.latestVersionCode > 0) update.latestVersionCode.toString() else ""
    updateTitle = update.updateTitle
    updateDescription = update.updateDescription
    releaseNotes = update.releaseNotes
    apkDownloadUrl = update.apkDownloadUrl
  }

  // When a valid Main AI APK is inspected, copy its version info (never auto-fill URL)
  LaunchedEffect(inspectedApk?.sha256) {
    if (inspectedApk != null && inspectedApk.isAcceptedForMainAi) {
      if (inspectedApk.versionName.isNotBlank()) latestVersion = inspectedApk.versionName
      if (inspectedApk.versionCode > 0) latestVersionCodeText = inspectedApk.versionCode.toString()
      localError = null
    }
  }

  fun buildCandidate(forceEnabled: Boolean = enabled): AiUpdateConfig {
    val activeApk = inspectedApk?.takeIf { it.isAcceptedForMainAi }
    return AiUpdateConfig(
        enabled = forceEnabled,
        forceUpdate = forceUpdate,
        latestVersion = latestVersion.trim(),
        latestVersionCode = latestVersionCodeText.trim().toIntOrNull() ?: 0,
        updateTitle = updateTitle.trim(),
        updateDescription = updateDescription.trim(),
        releaseNotes = releaseNotes.trim(),
        apkDownloadUrl = apkDownloadUrl.trim(),
        publishedAt = update.publishedAt,
        apkFileName = activeApk?.fileName ?: update.apkFileName,
        apkFileSizeBytes = activeApk?.fileSizeBytes ?: update.apkFileSizeBytes,
        apkPackageName = activeApk?.packageName ?: update.apkPackageName,
        apkSha256 = activeApk?.sha256 ?: update.apkSha256
    )
  }

  val isBusy = busySection == AiControlSection.UPDATE ||
      busySection == AiControlSection.PUBLISH_UPDATE ||
      busySection == AiControlSection.DISABLE_UPDATE

  val updateSectionFeedback = feedback.takeIf {
    it.section == AiControlSection.UPDATE ||
        it.section == AiControlSection.PUBLISH_UPDATE ||
        it.section == AiControlSection.DISABLE_UPDATE ||
        it.section == AiControlSection.TEST_UPDATE
  }

  Box(
      modifier = modifier.fillMaxSize(),
      contentAlignment = Alignment.TopCenter
  ) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp)
            .testTag("main_ai_update_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      // Header Bar
      item {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          IconButton(
              onClick = onBack,
              modifier = Modifier.testTag("update_manager_back_button")
          ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back to Main AI Control Center",
                tint = TextPrimary
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "MAIN AI UPDATE MANAGEMENT",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${DarkMaskConstants.FIREBASE_PROJECT_ID} • systemConfig/update",
                style = MaterialTheme.typography.labelSmall,
                color = ElectricBlueSoft
            )
          }
        }
      }

      // Live Update Status Dashboard
      item {
        UpdateStatusDashboardCard(
            published = update,
            isSynced = isSynced,
            syncError = syncError
        )
      }

      // Main 8 Update Controls
      item {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            accentBrush = Brush.linearGradient(
                listOf(
                    if (forceUpdate) CrimsonGlow.copy(alpha = 0.7f) else NeonPurple.copy(alpha = 0.55f),
                    ElectricBlue.copy(alpha = 0.45f)
                )
            ),
            contentPadding = PaddingValues(18.dp)
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Icon(
                  imageVector = Icons.Rounded.SystemUpdate,
                  contentDescription = null,
                  tint = NeonPurpleSoft,
                  modifier = Modifier.size(22.dp)
              )
              Text(
                  text = "Release & Force Update Controls",
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = TextPrimary
              )
            }

            // 1. Enable Update
            UpdateToggleRow(
                title = "Enable Update",
                subtitle = "Master switch for Main AI update prompts & notifications.",
                checked = enabled,
                activeColor = EmeraldGlow,
                enabled = !isBusy,
                testTag = "ai_update_enabled_switch",
                onCheckedChange = { wantOn ->
                  enabled = wantOn
                  if (!wantOn) forceUpdate = false
                  localError = null
                }
            )

            // 2. Force Update
            UpdateToggleRow(
                title = "Force Update",
                subtitle = if (forceUpdate) {
                  "Mandatory — blocks older Main AI builds until updated."
                } else {
                  "Optional — users may dismiss and update later."
                },
                checked = forceUpdate,
                activeColor = CrimsonGlow,
                enabled = !isBusy,
                testTag = "ai_update_force_switch",
                onCheckedChange = { wantForce ->
                  forceUpdate = wantForce
                  if (wantForce) enabled = true
                  localError = null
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
                    text = "Mandatory mode locks users below versionCode ${latestVersionCodeText.ifBlank { "?" }} until they install the Main AI APK URL.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
              }
            }

            // 3 & 4. Version Name + Numeric Version Code
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              OutlinedTextField(
                  value = latestVersion,
                  onValueChange = { latestVersion = it; localError = null },
                  label = { Text("Latest Version") },
                  placeholder = { Text("2.4.0") },
                  singleLine = true,
                  modifier = Modifier
                      .weight(1.1f)
                      .testTag("ai_update_version_input")
              )
              OutlinedTextField(
                  value = latestVersionCodeText,
                  onValueChange = { raw ->
                    latestVersionCodeText = raw.filter { it.isDigit() }.take(9)
                    localError = null
                  },
                  label = { Text("Version Code") },
                  placeholder = { Text("12") },
                  singleLine = true,
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                  modifier = Modifier
                      .weight(0.9f)
                      .testTag("ai_update_version_code_input")
              )
            }

            // 5. Update Title
            OutlinedTextField(
                value = updateTitle,
                onValueChange = { updateTitle = it; localError = null },
                label = { Text("Update Title") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_update_title_input")
            )

            // 6. Update Description
            OutlinedTextField(
                value = updateDescription,
                onValueChange = { updateDescription = it; localError = null },
                label = { Text("Update Description") },
                minLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_update_description_input")
            )

            // 7. Release Notes
            OutlinedTextField(
                value = releaseNotes,
                onValueChange = { releaseNotes = it; localError = null },
                label = { Text("Release Notes") },
                minLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_update_notes_input")
            )

            // 8. Main AI APK Download URL
            OutlinedTextField(
                value = apkDownloadUrl,
                onValueChange = { apkDownloadUrl = it; localError = null },
                label = { Text("Main AI APK Download URL (https://)") },
                placeholder = { Text("https://github.com/.../dark-mask-ai.apk") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_update_apk_url_input")
            )
            Text(
                text = "Must be a direct https:// link to the Main DARK MASK AI APK — never Admin or App Store APKs.",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
          }
        }
      }

      // Spark-Free Local APK Inspector Card
      item {
        MainAiApkManagerCard(
            storedUpdate = update,
            inspectedApk = inspectedApk,
            inspectProgress = apkInspectProgress,
            inspectError = apkInspectError,
            onSelectApkClick = {
              apkPickerLauncher.launch(arrayOf("application/vnd.android.package-archive"))
            },
            onClearInspected = onClearInspectedApk
        )
      }

      // Feedback Banner
      val shownMessage = localError ?: updateSectionFeedback?.message
      val shownError = localError != null || (updateSectionFeedback?.isError == true)
      if (!shownMessage.isNullOrBlank()) {
        item {
          SectionFeedbackBanner(message = shownMessage, isError = shownError)
        }
      }

      // Action Buttons (4 Required Controls)
      item {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(16.dp)
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (isBusy) {
              val label = when (busySection) {
                AiControlSection.PUBLISH_UPDATE -> "Publishing update live to Firebase…"
                AiControlSection.DISABLE_UPDATE -> "Disabling updates in Firebase…"
                else -> "Saving update settings to Firebase…"
              }
              SavingIndicatorRow(label)
            } else {
              // PUBLISH UPDATE
              NeonGradientButton(
                  text = "PUBLISH UPDATE",
                  icon = Icons.Rounded.PublishedWithChanges,
                  onClick = {
                    val candidate = buildCandidate(forceEnabled = true)
                    val err = StoreValidators.validateAiUpdate(candidate, forPublish = true)
                    if (err != null) {
                      localError = err
                    } else {
                      localError = null
                      if (candidate.forceUpdate) {
                        showForcePublishDialog = true
                      } else {
                        enabled = true
                        onPublishUpdate(candidate)
                      }
                    }
                  },
                  modifier = Modifier
                      .fillMaxWidth()
                      .testTag("publish_ai_update_button")
              )

              // SAVE UPDATE SETTINGS
              OutlinedButton(
                  onClick = {
                    val candidate = buildCandidate(forceEnabled = enabled)
                    val err = StoreValidators.validateAiUpdate(candidate, forPublish = false)
                    if (err != null) {
                      localError = err
                    } else {
                      localError = null
                      onSaveUpdate(candidate)
                    }
                  },
                  modifier = Modifier
                      .fillMaxWidth()
                      .height(48.dp)
                      .testTag("save_ai_update_button")
              ) {
                Icon(Icons.Rounded.Save, contentDescription = null, tint = ElectricBlueSoft, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("SAVE UPDATE SETTINGS", color = TextPrimary, fontWeight = FontWeight.SemiBold)
              }

              // DISABLE UPDATE
              OutlinedButton(
                  onClick = {
                    localError = null
                    enabled = false
                    forceUpdate = false
                    onDisableUpdate(buildCandidate(forceEnabled = false))
                  },
                  modifier = Modifier
                      .fillMaxWidth()
                      .height(48.dp)
                      .testTag("disable_ai_update_button")
              ) {
                Icon(Icons.Rounded.Block, contentDescription = null, tint = AmberGlow, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("DISABLE UPDATE", color = AmberGlow, fontWeight = FontWeight.SemiBold)
              }
            }
          }
        }
      }

      // Test Update Configuration Card
      item {
        UpdateTestPanelCard(
            testInstalledVersionText = testInstalledVersionText,
            onTestInstalledVersionChange = { raw ->
              testInstalledVersionText = raw.filter { it.isDigit() }.take(9)
            },
            isVerifying = isVerifying,
            verification = verification,
            onTestClick = {
              val installed = testInstalledVersionText.toIntOrNull()?.coerceAtLeast(0) ?: 1
              localError = null
              onTestConfig(buildCandidate(forceEnabled = enabled), installed)
            }
        )
      }

      item { Spacer(Modifier.height(72.dp)) }
    }
  }

  if (showForcePublishDialog) {
    AlertDialog(
        onDismissRequest = { showForcePublishDialog = false },
        containerColor = GlassCardElevated,
        icon = {
          Icon(
              imageVector = Icons.Rounded.WarningAmber,
              contentDescription = null,
              tint = CrimsonGlow,
              modifier = Modifier.size(30.dp)
          )
        },
        title = {
          Text(
              text = "Publish Mandatory Force Update?",
              style = MaterialTheme.typography.titleLarge,
              color = TextPrimary
          )
        },
        text = {
          Text(
              text = "Publishing v${latestVersion.trim()} (code ${latestVersionCodeText.trim()}) with Force Update ON will block older Main DARK MASK AI builds until users update. Confirm the APK URL is valid and points to Main AI.",
              style = MaterialTheme.typography.bodyMedium,
              color = TextSecondary
          )
        },
        confirmButton = {
          Button(
              onClick = {
                showForcePublishDialog = false
                enabled = true
                onPublishUpdate(buildCandidate(forceEnabled = true))
              },
              colors = ButtonDefaults.buttonColors(
                  containerColor = CrimsonGlow,
                  contentColor = TextPrimary
              ),
              modifier = Modifier.testTag("confirm_publish_force_update_button")
          ) {
            Text("Publish Now", fontWeight = FontWeight.Bold)
          }
        },
        dismissButton = {
          TextButton(
              onClick = { showForcePublishDialog = false },
              modifier = Modifier.testTag("cancel_publish_force_update_button")
          ) {
            Text("Cancel", color = TextSecondary)
          }
        },
        modifier = Modifier.testTag("force_update_confirm_dialog")
    )
  }
}

@Composable
private fun UpdateStatusDashboardCard(
    published: AiUpdateConfig,
    isSynced: Boolean,
    syncError: String?
) {
  val modeBadgeText = when {
    !published.enabled -> "Disabled"
    published.forceUpdate -> "Force ON"
    else -> "Optional ON"
  }
  val modeColor = when {
    !published.enabled -> TextMuted
    published.forceUpdate -> CrimsonGlow
    else -> AmberGlow
  }
  val publishedTimeLabel = if (published.publishedAt > 0L) {
    SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(published.publishedAt))
  } else {
    "Not published yet"
  }

  GlassCard(
      modifier = Modifier
          .fillMaxWidth()
          .testTag("update_status_dashboard_card"),
      accentBrush = Brush.linearGradient(listOf(modeColor.copy(alpha = 0.7f), ElectricBlue.copy(alpha = 0.45f))),
      contentPadding = PaddingValues(16.dp)
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
            text = "LIVE STATUS DASHBOARD",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = ElectricBlueSoft
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          NeonBadge(
              text = when {
                !syncError.isNullOrBlank() -> "Offline / Error"
                isSynced -> "Live"
                else -> "Syncing"
              },
              color = when {
                !syncError.isNullOrBlank() -> CrimsonGlow
                isSynced -> EmeraldGlow
                else -> ElectricBlueSoft
              },
              dot = true
          )
          NeonBadge(text = modeBadgeText, color = modeColor, dot = published.enabled)
        }
      }

      Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        StatusMetricTile(
            label = "Published Version",
            value = published.latestVersion.ifBlank { "—" },
            modifier = Modifier.weight(1f)
        )
        StatusMetricTile(
            label = "Version Code",
            value = if (published.latestVersionCode > 0) published.latestVersionCode.toString() else "—",
            modifier = Modifier.weight(1f)
        )
      }

      Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        StatusMetricTile(
            label = "Update Prompts",
            value = if (published.enabled) "ENABLED" else "DISABLED",
            valueColor = if (published.enabled) EmeraldGlow else TextMuted,
            modifier = Modifier.weight(1f)
        )
        StatusMetricTile(
            label = "Force Update",
            value = if (published.forceUpdate) "ON (BLOCKING)" else "OFF",
            valueColor = if (published.forceUpdate) CrimsonGlow else TextSecondary,
            modifier = Modifier.weight(1f)
        )
      }

      StatusMetaLine(
          label = "APK Verification",
          value = when {
            published.isApkMetadataVerified -> "SHA-256 Verified (${published.apkPackageName})"
            published.apkDownloadUrl.isNotBlank() -> "External URL set (local APK not inspected)"
            else -> "No APK URL configured"
          }
      )
      StatusMetaLine(
          label = "Download URL",
          value = published.apkDownloadUrl.ifBlank { "None" }
      )
      StatusMetaLine(
          label = "Last Published",
          value = publishedTimeLabel
      )

      if (!syncError.isNullOrBlank()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(CrimsonGlow.copy(alpha = 0.12f))
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = CrimsonGlow, modifier = Modifier.size(18.dp))
          Text(syncError, style = MaterialTheme.typography.bodySmall, color = CrimsonGlow)
        }
      }
    }
  }
}

@Composable
private fun StatusMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: androidx.compose.ui.graphics.Color = TextPrimary
) {
  Column(
      modifier = modifier
          .clip(RoundedCornerShape(12.dp))
          .background(ObsidianSurface.copy(alpha = 0.72f))
          .border(1.dp, GlassBorderSubtle.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
          .padding(10.dp)
  ) {
    Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
    Spacer(Modifier.height(2.dp))
    Text(
        text = value,
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
        color = valueColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
  }
}

@Composable
private fun StatusMetaLine(label: String, value: String) {
  Column {
    Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
    Text(
        text = value,
        style = MaterialTheme.typography.bodySmall,
        color = TextSecondary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
  }
}

@Composable
private fun UpdateToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    activeColor: androidx.compose.ui.graphics.Color,
    enabled: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
  Row(
      modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(if (checked) activeColor.copy(alpha = 0.1f) else GlassCardBase.copy(alpha = 0.65f))
          .border(1.dp, if (checked) activeColor.copy(alpha = 0.45f) else GlassBorderSubtle.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
          .padding(horizontal = 14.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = TextPrimary)
      Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
    Switch(
        checked = checked,
        enabled = enabled,
        onCheckedChange = onCheckedChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = ObsidianVoid,
            checkedTrackColor = activeColor,
            uncheckedThumbColor = TextPrimary,
            uncheckedTrackColor = GlassBorderSubtle
        ),
        modifier = Modifier.testTag(testTag)
    )
  }
}

@Composable
private fun MainAiApkManagerCard(
    storedUpdate: AiUpdateConfig,
    inspectedApk: InspectedApkInfo?,
    inspectProgress: Float?,
    inspectError: String?,
    onSelectApkClick: () -> Unit,
    onClearInspected: () -> Unit
) {
  GlassCard(
      modifier = Modifier
          .fillMaxWidth()
          .testTag("main_ai_apk_manager_card"),
      accentBrush = Brush.linearGradient(listOf(ElectricBlue.copy(alpha = 0.5f), NeonPurple.copy(alpha = 0.35f))),
      contentPadding = PaddingValues(16.dp)
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
            text = "Main AI APK Inspector",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = TextPrimary
        )
        NeonBadge(text = "Spark Free", color = ElectricBlueSoft)
      }

      Row(
          modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(ElectricBlue.copy(alpha = 0.08f))
              .border(1.dp, ElectricBlue.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
              .padding(10.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.Top
      ) {
        Icon(Icons.Rounded.Info, contentDescription = null, tint = ElectricBlueSoft, modifier = Modifier.size(18.dp))
        Text(
            text = "Firebase Spark Free does not include Firebase Storage uploads. Use this inspector to verify your local Main AI .apk (blocks Admin/Store APKs & computes SHA-256), then upload the APK to GitHub Releases or your HTTPS host and paste the direct URL above.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
      }

      OutlinedButton(
          onClick = onSelectApkClick,
          enabled = inspectProgress == null,
          modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("select_main_ai_apk_button")
      ) {
        Icon(Icons.Rounded.FileOpen, contentDescription = null, tint = NeonPurpleSoft, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Select Local Main AI .apk", color = TextPrimary)
      }

      if (inspectProgress != null) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          LinearProgressIndicator(
              progress = { inspectProgress.coerceIn(0f, 1f) },
              color = ElectricBlue,
              trackColor = ObsidianSurface,
              modifier = Modifier.fillMaxWidth()
          )
          Text(
              text = "Inspecting APK & computing SHA-256… ${(inspectProgress * 100).toInt()}%",
              style = MaterialTheme.typography.labelSmall,
              color = ElectricBlueSoft
          )
        }
      }

      if (!inspectError.isNullOrBlank()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(CrimsonGlow.copy(alpha = 0.14f))
                .border(1.dp, CrimsonGlow.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = CrimsonGlow, modifier = Modifier.size(18.dp))
          Text(inspectError, style = MaterialTheme.typography.bodySmall, color = CrimsonGlow)
        }
      }

      val showFileName = inspectedApk?.fileName ?: storedUpdate.apkFileName
      val showPkg = inspectedApk?.packageName ?: storedUpdate.apkPackageName
      val showSize = inspectedApk?.formattedSize ?: ApkInspector.formatBytes(storedUpdate.apkFileSizeBytes)
      val showSha = inspectedApk?.sha256 ?: storedUpdate.apkSha256
      val showVer = inspectedApk?.let { "${it.versionName} (${it.versionCode})" }
          ?: if (storedUpdate.apkPackageName.isNotBlank()) "${storedUpdate.latestVersion} (${storedUpdate.latestVersionCode})" else ""

      if (showPkg.isNotBlank() || showFileName.isNotBlank()) {
        val rejected = inspectedApk?.rejectionReason != null
        val accent = if (rejected) CrimsonGlow else EmeraldGlow
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.08f))
                .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
          ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Icon(
                  imageVector = if (rejected) Icons.Rounded.ErrorOutline else Icons.Rounded.Verified,
                  contentDescription = null,
                  tint = accent,
                  modifier = Modifier.size(18.dp)
              )
              Text(
                  text = if (rejected) "APK REJECTED" else "VERIFIED METADATA",
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                  color = accent
              )
            }
            if (inspectedApk != null) {
              IconButton(
                  onClick = onClearInspected,
                  modifier = Modifier.testTag("clear_inspected_apk_button")
              ) {
                Icon(Icons.Rounded.Close, contentDescription = "Clear inspected APK", tint = TextSecondary)
              }
            }
          }
          if (showFileName.isNotBlank()) StatusMetaLine("File", showFileName)
          if (showPkg.isNotBlank()) StatusMetaLine("Package", showPkg)
          if (showVer.isNotBlank()) StatusMetaLine("Version", showVer)
          if (showSize != "0 B") StatusMetaLine("Size", showSize)
          if (showSha.isNotBlank()) {
            Text(
                text = "SHA-256: ${showSha.take(24)}…${showSha.takeLast(12)}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = TextMuted
            )
          }
        }
      }
    }
  }
}

@Composable
private fun UpdateTestPanelCard(
    testInstalledVersionText: String,
    onTestInstalledVersionChange: (String) -> Unit,
    isVerifying: Boolean,
    verification: UpdateVerificationReport?,
    onTestClick: () -> Unit
) {
  GlassCard(
      modifier = Modifier
          .fillMaxWidth()
          .testTag("update_test_panel_card"),
      accentBrush = Brush.linearGradient(listOf(NeonPurple.copy(alpha = 0.4f), ElectricBlue.copy(alpha = 0.4f))),
      contentPadding = PaddingValues(16.dp)
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Icon(Icons.Rounded.Science, contentDescription = null, tint = ElectricBlueSoft, modifier = Modifier.size(20.dp))
        Text(
            text = "Dry-Run & URL Reachability Test",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = TextPrimary
        )
      }

      OutlinedTextField(
          value = testInstalledVersionText,
          onValueChange = onTestInstalledVersionChange,
          label = { Text("Simulated Main AI installed versionCode") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier
              .fillMaxWidth()
              .testTag("ai_update_test_version_input")
      )

      if (isVerifying) {
        SavingIndicatorRow("Probing APK URL & evaluating update behavior…")
      } else {
        OutlinedButton(
            onClick = onTestClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("test_ai_update_button")
        ) {
          Icon(Icons.Rounded.Science, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text("TEST UPDATE CONFIGURATION", color = ElectricBlueSoft, fontWeight = FontWeight.SemiBold)
        }
      }

      if (verification != null) {
        val behaviorColor = when (verification.expectedBehavior) {
          MainAiUpdateBehavior.MANDATORY_UPDATE -> CrimsonGlow
          MainAiUpdateBehavior.OPTIONAL_UPDATE -> AmberGlow
          MainAiUpdateBehavior.UP_TO_DATE -> EmeraldGlow
          MainAiUpdateBehavior.DISABLED -> TextMuted
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ObsidianSurface.copy(alpha = 0.85f))
                .border(1.dp, behaviorColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
                text = "Expected Behavior",
                style = MaterialTheme.typography.labelMedium,
                color = TextMuted
            )
            NeonBadge(text = verification.expectedBehavior.label, color = behaviorColor, dot = true)
          }
          Text(
              text = verification.behaviorSummary,
              style = MaterialTheme.typography.bodySmall,
              color = TextPrimary
          )
          if (verification.validationError != null) {
            Text(
                text = "Validation: ${verification.validationError}",
                style = MaterialTheme.typography.bodySmall,
                color = CrimsonGlow
            )
          }
          if (verification.urlChecked) {
            val statusColor = if (verification.urlReachable == true) EmeraldGlow else CrimsonGlow
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Icon(
                  imageVector = if (verification.urlReachable == true) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                  contentDescription = null,
                  tint = statusColor,
                  modifier = Modifier.size(16.dp)
              )
              Text(
                  text = buildString {
                    append("HTTP ")
                    append(verification.httpStatusCode?.toString() ?: "ERR")
                    verification.contentType?.let { append(" • $it") }
                    verification.contentLengthBytes?.let { append(" • ${ApkInspector.formatBytes(it)}") }
                  },
                  style = MaterialTheme.typography.labelSmall,
                  color = statusColor
              )
            }
          }
          verification.warningMessage?.let { warn ->
            Text(
                text = warn,
                style = MaterialTheme.typography.bodySmall,
                color = AmberGlow
            )
          }
          verification.networkError?.let { netErr ->
            Text(
                text = netErr,
                style = MaterialTheme.typography.bodySmall,
                color = CrimsonGlow
            )
          }
        }
      }
    }
  }
}

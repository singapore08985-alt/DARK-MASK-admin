package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.darkmask.core.DarkMaskConstants
import com.darkmask.core.PaymentRequest
import com.darkmask.core.PaymentSettings
import com.darkmask.core.PaymentStatus
import com.darkmask.core.StoreValidators
import com.example.R
import com.example.data.ImageDataUriHelper
import com.example.ui.components.EmptyGlassState
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonBadge
import com.example.ui.components.NeonGradientButton
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GlassCardElevated
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonPurpleSoft
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PaymentManagementScreen(
    settings: PaymentSettings,
    requests: List<PaymentRequest>,
    onBack: () -> Unit,
    onSaveSettings: (PaymentSettings) -> Unit,
    onApproveRequest: (PaymentRequest) -> Unit,
    onRejectRequest: (PaymentRequest, String) -> Unit,
    onRevokeAccess: (PaymentRequest) -> Unit,
    modifier: Modifier = Modifier,
    initialTab: Int = 0,
    syncError: String? = null,
    isSynced: Boolean = false,
    onTabSelected: (Int) -> Unit = {}
) {
  BackHandler(onBack = onBack)

  var activeTab by remember { mutableIntStateOf(initialTab) }
  LaunchedEffect(initialTab) {
    activeTab = initialTab
  }
  val pendingCount = remember(requests) { requests.count { it.effectiveStatus() == PaymentStatus.PENDING } }

  Column(
      modifier = modifier
          .fillMaxSize()
          .testTag("payment_management_screen")
  ) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
      IconButton(
          onClick = onBack,
          modifier = Modifier.testTag("payment_back_button")
      ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back to Store Settings",
            tint = TextPrimary
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
            text = "PAYMENT MANAGEMENT",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = TextPrimary
        )
        Text(
            text = "${DarkMaskConstants.FIREBASE_PROJECT_ID} • UPI & Purchase Verification (INR ₹)",
            style = MaterialTheme.typography.labelSmall,
            color = ElectricBlueSoft
        )
      }
      NeonBadge(
          text = if (settings.enabled) "ON" else "OFF",
          color = if (settings.enabled) EmeraldGlow else CrimsonGlow,
          dot = true
      )
      Spacer(Modifier.width(8.dp))
    }

    TabRow(
        selectedTabIndex = activeTab,
        containerColor = ObsidianSurface.copy(alpha = 0.8f),
        contentColor = ElectricBlue
    ) {
      Tab(
          selected = activeTab == 0,
          onClick = {
            activeTab = 0
            onTabSelected(0)
          },
          text = { Text("Payment Settings") },
          modifier = Modifier.testTag("tab_payment_settings")
      )
      Tab(
          selected = activeTab == 1,
          onClick = {
            activeTab = 1
            onTabSelected(1)
          },
          text = { Text(if (pendingCount > 0) "Requests ($pendingCount)" else "Payment Requests") },
          modifier = Modifier.testTag("tab_payment_requests")
      )
    }

    if (activeTab == 0) {
      PaymentSettingsTab(
          settings = settings,
          onSaveSettings = onSaveSettings
      )
    } else {
      PaymentRequestsTab(
          requests = requests,
          syncError = syncError,
          isSynced = isSynced,
          onApprove = onApproveRequest,
          onReject = onRejectRequest,
          onRevoke = onRevokeAccess
      )
    }
  }
}

@Composable
private fun PaymentSettingsTab(
    settings: PaymentSettings,
    onSaveSettings: (PaymentSettings) -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var enabled by remember { mutableStateOf(settings.enabled) }
  var qrImageUrl by remember { mutableStateOf(settings.qrImageUrl) }
  var upiId by remember { mutableStateOf(settings.upiId.ifBlank { DarkMaskConstants.DEFAULT_UPI_ID }) }
  var holderName by remember { mutableStateOf(settings.accountHolderName) }
  var instructions by remember { mutableStateOf(settings.instructions) }
  var isEncodingQr by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(settings.updatedAt) {
    enabled = settings.enabled
    qrImageUrl = settings.qrImageUrl
    upiId = settings.upiId.ifBlank { DarkMaskConstants.DEFAULT_UPI_ID }
    holderName = settings.accountHolderName
    instructions = settings.instructions
  }

  val qrPicker = rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      scope.launch {
        isEncodingQr = true
        errorText = null
        ImageDataUriHelper.encodeUriToDataUri(context, uri, maxDimensionPx = 560)
            .onSuccess { dataUri -> qrImageUrl = dataUri }
            .onFailure { ex -> errorText = ex.message ?: "Unable to process QR image." }
        isEncodingQr = false
      }
    }
  }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      item {
        GlassCard(
            accentBrush = Brush.linearGradient(listOf(NeonPurple.copy(alpha = 0.6f), ElectricBlue.copy(alpha = 0.5f))),
            contentPadding = PaddingValues(16.dp)
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = ElectricBlueSoft)
                Text("UPI Payment QR & Config", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
              }
              NeonBadge(text = "INR ₹", color = ElectricBlue)
            }

            ToggleRow("Payment System Enabled", enabled) { enabled = it }

            // Live QR Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(ObsidianSurface)
                    .border(1.dp, GlassBorderSubtle, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
              SmartPaymentImage(
                  imageRef = qrImageUrl,
                  contentDescription = "Payment QR code preview",
                  fallbackResId = R.drawable.img_payment_qr_default,
                  modifier = Modifier
                      .size(196.dp)
                      .clip(RoundedCornerShape(12.dp))
              )
            }

            Text(
                text = if (qrImageUrl.isBlank()) {
                  "Showing default uploaded FamX QR code. Upload a new QR or paste an https:// link to override live."
                } else if (qrImageUrl.startsWith("data:image/")) {
                  "Uploaded QR image encoded for Realtime Database (Spark Free — no Firebase Storage needed)."
                } else {
                  "Using direct HTTPS QR code URL."
                },
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              OutlinedButton(
                  onClick = {
                    qrPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                  },
                  enabled = !isEncodingQr,
                  modifier = Modifier
                      .weight(1f)
                      .height(48.dp)
                      .testTag("upload_qr_image_button")
              ) {
                Icon(Icons.Rounded.Upload, contentDescription = null, tint = ElectricBlueSoft, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isEncodingQr) "Processing…" else "Upload QR Image", color = TextPrimary)
              }
              if (qrImageUrl.isNotBlank()) {
                OutlinedButton(
                    onClick = { qrImageUrl = "" },
                    modifier = Modifier.height(48.dp)
                ) {
                  Text("Use Default", color = TextSecondary)
                }
              }
            }

            OutlinedTextField(
                value = if (qrImageUrl.startsWith("data:image/")) "" else qrImageUrl,
                onValueChange = { qrImageUrl = it; errorText = null },
                label = { Text("Payment QR Code Image URL (https://)") },
                placeholder = {
                  Text(
                      if (qrImageUrl.startsWith("data:image/")) "Uploaded image active (paste URL to replace)"
                      else "https://example.com/upi-qr.png"
                  )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payment_qr_url_input")
            )

            OutlinedTextField(
                value = upiId,
                onValueChange = { upiId = it; errorText = null },
                label = { Text("UPI ID") },
                placeholder = { Text(DarkMaskConstants.DEFAULT_UPI_ID) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payment_upi_id_input")
            )

            OutlinedTextField(
                value = holderName,
                onValueChange = { holderName = it },
                label = { Text("Account Holder Name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payment_holder_name_input")
            )

            OutlinedTextField(
                value = instructions,
                onValueChange = { instructions = it },
                label = { Text("Payment Instructions") },
                minLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payment_instructions_input")
            )

            if (!errorText.isNullOrBlank()) {
              Text(errorText!!, style = MaterialTheme.typography.bodySmall, color = CrimsonGlow)
            }

            NeonGradientButton(
                text = "Save Payment Settings",
                icon = Icons.Rounded.Save,
                onClick = {
                  val candidate = PaymentSettings(
                      enabled = enabled,
                      qrImageUrl = qrImageUrl.trim(),
                      upiId = upiId.trim(),
                      accountHolderName = holderName.trim(),
                      instructions = instructions.trim()
                  )
                  val err = StoreValidators.validatePaymentSettings(candidate)
                  if (err != null) {
                    errorText = err
                  } else {
                    errorText = null
                    onSaveSettings(candidate)
                  }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_payment_settings_button")
            )
          }
        }
      }

      item { Spacer(Modifier.height(72.dp)) }
    }
  }
}

private enum class RequestFilter(val label: String, val status: PaymentStatus?) {
  ALL("All", null),
  PENDING("Pending", PaymentStatus.PENDING),
  APPROVED("Approved", PaymentStatus.APPROVED),
  REJECTED("Rejected", PaymentStatus.REJECTED),
  REVOKED("Revoked", PaymentStatus.REVOKED)
}

@Composable
private fun PaymentRequestsTab(
    requests: List<PaymentRequest>,
    syncError: String?,
    isSynced: Boolean,
    onApprove: (PaymentRequest) -> Unit,
    onReject: (PaymentRequest, String) -> Unit,
    onRevoke: (PaymentRequest) -> Unit
) {
  var filter by remember { mutableStateOf(RequestFilter.ALL) }
  var previewScreenshot by remember { mutableStateOf<PaymentRequest?>(null) }
  var pendingReject by remember { mutableStateOf<PaymentRequest?>(null) }
  var rejectReason by remember { mutableStateOf("") }
  var pendingApprove by remember { mutableStateOf<PaymentRequest?>(null) }
  var pendingRevoke by remember { mutableStateOf<PaymentRequest?>(null) }

  val filtered = remember(requests, filter) {
    val now = System.currentTimeMillis()
    requests.filter { req ->
      val eff = req.effectiveStatus(now)
      when (filter) {
        RequestFilter.ALL -> true
        RequestFilter.APPROVED -> eff == PaymentStatus.APPROVED || eff == PaymentStatus.ACTIVE
        RequestFilter.REVOKED -> eff == PaymentStatus.REVOKED || eff == PaymentStatus.EXPIRED
        else -> eff == filter.status
      }
    }
  }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp)
            .testTag("payment_requests_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      if (!syncError.isNullOrBlank()) {
        item {
          GlassCard(
              accentBrush = Brush.linearGradient(listOf(CrimsonGlow, AmberGlow)),
              contentPadding = PaddingValues(14.dp),
              modifier = Modifier.testTag("payment_requests_sync_error")
          ) {
            Text("Realtime Sync Error (/paymentRequests)", style = MaterialTheme.typography.labelLarge, color = CrimsonGlow)
            Spacer(Modifier.height(4.dp))
            Text(syncError, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
          }
        }
      } else if (isSynced) {
        item {
          Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            NeonBadge(text = "LIVE /paymentRequests", color = EmeraldGlow, dot = true)
            Text(
                text = "${requests.size} total • ${requests.count { it.effectiveStatus() == PaymentStatus.PENDING }} pending",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
          }
        }
      }
      item {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(RequestFilter.entries) { item ->
            FilterChip(
                selected = filter == item,
                onClick = { filter = item },
                label = { Text(item.label) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = NeonPurple.copy(alpha = 0.25f),
                    selectedLabelColor = TextPrimary,
                    labelColor = TextSecondary
                ),
                modifier = Modifier.testTag("payment_filter_${item.name.lowercase()}")
            )
          }
        }
      }

      if (filtered.isEmpty()) {
        item {
          EmptyGlassState(
              icon = Icons.Rounded.ReceiptLong,
              title = "No payment requests",
              subtitle = "Submitted UPI purchase requests from Infotech Success App Store will appear here live."
          )
        }
      } else {
        items(filtered, key = { it.id }) { req ->
          PaymentRequestCard(
              request = req,
              onViewScreenshot = { previewScreenshot = req },
              onApproveClick = { pendingApprove = req },
              onRejectClick = {
                rejectReason = ""
                pendingReject = req
              },
              onRevokeClick = { pendingRevoke = req }
          )
        }
      }

      item { Spacer(Modifier.height(72.dp)) }
    }
  }

  // Full-Screen Screenshot Preview Dialog
  previewScreenshot?.let { req ->
    val utrText = req.utrNumber.ifBlank { "Not provided" }
    Dialog(
        onDismissRequest = { previewScreenshot = null },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
      Column(
          modifier = Modifier
              .fillMaxSize()
              .background(ObsidianVoid.copy(alpha = 0.96f))
              .padding(16.dp)
              .testTag("screenshot_fullscreen_dialog"),
          verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "UTR: $utrText",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                ),
                color = TextPrimary
            )
            Text(
                text = "${req.appName.ifBlank { req.appId }} • App ID: ${req.appId} • ${StoreValidators.formatInr(req.amount)}",
                style = MaterialTheme.typography.bodySmall,
                color = ElectricBlueSoft,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
          }
          IconButton(
              onClick = { previewScreenshot = null },
              modifier = Modifier.testTag("close_screenshot_dialog_button")
          ) {
            Icon(Icons.Rounded.Close, contentDescription = "Close screenshot", tint = TextPrimary)
          }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(ObsidianSurface)
                .border(1.dp, GlassBorderSubtle, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
          SmartPaymentImage(
              imageRef = req.screenshotDataUrl,
              contentDescription = "Payment screenshot for UTR $utrText",
              missingLabel = "Proof not uploaded",
              modifier = Modifier
                  .fillMaxSize()
                  .padding(8.dp)
          )
        }
        Text(
            text = "User UID: ${req.userId} • Status: ${req.effectiveStatus().label}",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
        Button(
            onClick = { previewScreenshot = null },
            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = ObsidianVoid),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
          Text("Close Full Screen", fontWeight = FontWeight.Bold)
        }
      }
    }
  }

  // Approve Dialog
  pendingApprove?.let { req ->
    AlertDialog(
        onDismissRequest = { pendingApprove = null },
        containerColor = GlassCardElevated,
        title = { Text("Approve Payment?", color = TextPrimary) },
        text = {
          Text(
              "Approve ${StoreValidators.formatInr(req.amount)} for ${req.appName.ifBlank { req.appId }} (App ID: ${req.appId})? This verifies /protectedDownloads/${req.appId}, atomically marks /paymentRequests/${req.id} as approved with server timestamp, and unlocks permanent access in /userPurchases/${req.userId}/${req.appId}.",
              color = TextSecondary
          )
        },
        confirmButton = {
          Button(
              onClick = {
                onApprove(req)
                pendingApprove = null
              },
              colors = ButtonDefaults.buttonColors(containerColor = EmeraldGlow, contentColor = ObsidianVoid),
              modifier = Modifier.testTag("confirm_approve_payment")
          ) {
            Text("Approve & Unlock", fontWeight = FontWeight.Bold)
          }
        },
        dismissButton = {
          TextButton(onClick = { pendingApprove = null }) { Text("Cancel", color = TextSecondary) }
        }
    )
  }

  // Reject Dialog
  pendingReject?.let { req ->
    AlertDialog(
        onDismissRequest = { pendingReject = null },
        containerColor = GlassCardElevated,
        title = { Text("Reject Payment?", color = TextPrimary) },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "UTR ${req.utrNumber.ifBlank { "Not provided" }} • ${req.appName.ifBlank { req.appId }}",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            OutlinedTextField(
                value = rejectReason,
                onValueChange = { rejectReason = it },
                label = { Text("Rejection reason (shown to user)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
          }
        },
        confirmButton = {
          Button(
              onClick = {
                onReject(req, rejectReason)
                pendingReject = null
              },
              colors = ButtonDefaults.buttonColors(containerColor = CrimsonGlow, contentColor = TextPrimary),
              modifier = Modifier.testTag("confirm_reject_payment")
          ) {
            Text("Reject", fontWeight = FontWeight.Bold)
          }
        },
        dismissButton = {
          TextButton(onClick = { pendingReject = null }) { Text("Cancel", color = TextSecondary) }
        }
    )
  }

  // Revoke Access Dialog
  pendingRevoke?.let { req ->
    AlertDialog(
        onDismissRequest = { pendingRevoke = null },
        containerColor = GlassCardElevated,
        title = { Text("Revoke Access Immediately?", color = TextPrimary) },
        text = {
          Text(
              "This marks ${req.appName} access for user ${req.userId.take(12)} as Expired and blocks future protected APK downloads on the Firebase server.",
              color = TextSecondary
          )
        },
        confirmButton = {
          Button(
              onClick = {
                onRevoke(req)
                pendingRevoke = null
              },
              colors = ButtonDefaults.buttonColors(containerColor = AmberGlow, contentColor = ObsidianVoid),
              modifier = Modifier.testTag("confirm_revoke_access")
          ) {
            Text("Revoke Access", fontWeight = FontWeight.Bold)
          }
        },
        dismissButton = {
          TextButton(onClick = { pendingRevoke = null }) { Text("Cancel", color = TextSecondary) }
        }
    )
  }
}

@Composable
private fun PaymentRequestCard(
    request: PaymentRequest,
    onViewScreenshot: () -> Unit,
    onApproveClick: () -> Unit,
    onRejectClick: () -> Unit,
    onRevokeClick: () -> Unit
) {
  val status = request.effectiveStatus()
  val badgeColor = when (status) {
    PaymentStatus.PENDING -> AmberGlow
    PaymentStatus.APPROVED, PaymentStatus.ACTIVE -> EmeraldGlow
    PaymentStatus.REJECTED -> CrimsonGlow
    PaymentStatus.EXPIRED, PaymentStatus.REVOKED -> TextMuted
  }
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }

  GlassCard(
      modifier = Modifier
          .fillMaxWidth()
          .testTag("payment_request_${request.id}"),
      accentBrush = Brush.linearGradient(listOf(badgeColor.copy(alpha = 0.55f), GlassBorderSubtle)),
      contentPadding = PaddingValues(14.dp)
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
              text = request.appName.ifBlank { request.appId },
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = TextPrimary
          )
          val planSummary = if (request.planLabel.isNotBlank()) {
            "${request.planLabel} (${request.durationDays}d) • "
          } else ""
          Text(
              text = "$planSummary${StoreValidators.formatInr(request.amount)}",
              style = MaterialTheme.typography.bodySmall,
              color = ElectricBlueSoft
          )
          Text(
              text = "App ID: ${request.appId.ifBlank { "—" }}",
              style = MaterialTheme.typography.labelSmall,
              color = TextMuted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
          )
        }
        NeonBadge(text = status.label, color = badgeColor, dot = true)
      }

      Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically
      ) {
        Box(
            modifier = Modifier
                .width(88.dp)
                .height(76.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(ObsidianSurface)
                .border(1.dp, GlassBorderSubtle, RoundedCornerShape(10.dp))
                .clickable(onClick = onViewScreenshot),
            contentAlignment = Alignment.Center
        ) {
          SmartPaymentImage(
              imageRef = request.screenshotDataUrl,
              contentDescription = "Payment screenshot thumbnail",
              missingLabel = "Proof not uploaded",
              compact = true,
              modifier = Modifier.fillMaxSize()
          )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
              text = "UTR: ${request.utrNumber.ifBlank { "Not provided" }}",
              style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold),
              color = if (request.utrNumber.isNotBlank()) TextPrimary else AmberGlow
          )
          Text(
              text = "Amount: ${StoreValidators.formatInr(request.amount)}",
              style = MaterialTheme.typography.labelSmall,
              color = TextSecondary
          )
          if (request.userEmail.isNotBlank()) {
            Text(
                text = "User: ${request.userEmail}",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
          }
          Text(
              text = "UID: ${request.userId.ifBlank { "—" }}",
              style = MaterialTheme.typography.labelSmall,
              color = TextMuted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
          )
          if (request.requestedAt > 0L) {
            Text(
                text = "Requested: ${dateFmt.format(Date(request.requestedAt))}",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
          }
          if (request.activationAt > 0L) {
            Text(
                text = if (request.expiresAt == 0L) {
                  "Activated: ${dateFmt.format(Date(request.activationAt))} (Permanent)"
                } else {
                  "Activated: ${dateFmt.format(Date(request.activationAt))}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (status == PaymentStatus.APPROVED || status == PaymentStatus.ACTIVE) EmeraldGlow else TextMuted
            )
          }
          if (request.expiresAt > 0L) {
            Text(
                text = "Expires: ${dateFmt.format(Date(request.expiresAt))}",
                style = MaterialTheme.typography.labelSmall,
                color = if (status == PaymentStatus.APPROVED) EmeraldGlow else AmberGlow
            )
          }
        }
      }

      if (request.rejectionReason.isNotBlank() && status == PaymentStatus.REJECTED) {
        Text(
            text = "Reason: ${request.rejectionReason}",
            style = MaterialTheme.typography.bodySmall,
            color = CrimsonGlow
        )
      }

      // Action buttons
      Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedButton(
            onClick = onViewScreenshot,
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("view_screenshot_${request.id}")
        ) {
          Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp), tint = ElectricBlueSoft)
          Spacer(Modifier.width(4.dp))
          Text("Screenshot", maxLines = 1, color = TextPrimary, style = MaterialTheme.typography.labelMedium)
        }
        if (status == PaymentStatus.PENDING || status == PaymentStatus.REJECTED) {
          Button(
              onClick = onApproveClick,
              colors = ButtonDefaults.buttonColors(containerColor = EmeraldGlow, contentColor = ObsidianVoid),
              modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("approve_payment_${request.id}")
          ) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Approve", maxLines = 1, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          }
        }
      }

      Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        if (status == PaymentStatus.PENDING) {
          OutlinedButton(
              onClick = onRejectClick,
              modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("reject_payment_${request.id}")
          ) {
            Text("Reject Payment", color = CrimsonGlow, style = MaterialTheme.typography.labelMedium)
          }
        }
        if (status == PaymentStatus.APPROVED || status == PaymentStatus.ACTIVE) {
          OutlinedButton(
              onClick = onRevokeClick,
              modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("revoke_access_${request.id}")
          ) {
            Icon(Icons.Rounded.Block, contentDescription = null, tint = AmberGlow, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Revoke Access", color = AmberGlow, style = MaterialTheme.typography.labelMedium)
          }
        }
      }
    }
  }
}

@Composable
internal fun SmartPaymentImage(
    imageRef: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    fallbackResId: Int? = null,
    missingLabel: String? = null,
    compact: Boolean = false
) {
  val trimmed = imageRef.trim()
  val decodedBitmap = remember(trimmed) {
    if (trimmed.startsWith("data:image/", ignoreCase = true)) {
      ImageDataUriHelper.decodeDataUriToBitmap(trimmed)
    } else null
  }
  when {
    decodedBitmap != null -> {
      Image(
          bitmap = decodedBitmap.asImageBitmap(),
          contentDescription = contentDescription,
          contentScale = ContentScale.Fit,
          modifier = modifier
      )
    }
    trimmed.startsWith("https://", ignoreCase = true) -> {
      var loadFailed by remember(trimmed) { mutableStateOf(false) }
      if (loadFailed && missingLabel != null) {
        MissingProofPlaceholder(label = missingLabel, compact = compact, modifier = modifier)
      } else {
        AsyncImage(
            model = trimmed,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            onError = { loadFailed = true },
            modifier = modifier
        )
      }
    }
    fallbackResId != null -> {
      Image(
          painter = painterResource(id = fallbackResId),
          contentDescription = contentDescription,
          contentScale = ContentScale.Fit,
          modifier = modifier
      )
    }
    missingLabel != null -> {
      MissingProofPlaceholder(label = missingLabel, compact = compact, modifier = modifier)
    }
    else -> {
      Icon(Icons.Rounded.Image, contentDescription = contentDescription, tint = TextMuted)
    }
  }
}

@Composable
private fun MissingProofPlaceholder(
    label: String,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
  Column(
      modifier = modifier.padding(if (compact) 4.dp else 16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center
  ) {
    Icon(
        imageVector = Icons.Rounded.Image,
        contentDescription = label,
        tint = TextMuted,
        modifier = Modifier.size(if (compact) 18.dp else 36.dp)
    )
    Spacer(Modifier.height(if (compact) 2.dp else 8.dp))
    Text(
        text = label,
        style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium,
        color = TextMuted,
        textAlign = TextAlign.Center,
        maxLines = 3
    )
  }
}

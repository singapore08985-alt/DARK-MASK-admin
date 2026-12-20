package com.darkmask.store

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.darkmask.core.PaymentRequest
import com.darkmask.core.PaymentStatus
import com.darkmask.core.StoreApp
import com.darkmask.core.StoreValidators
import com.darkmask.core.SubscriptionPlan
import com.darkmask.core.UserPurchase
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaidAppPurchaseSheet(
    app: StoreApp,
    state: PublicStoreUiState,
    onDismiss: () -> Unit,
    onOpenAccount: () -> Unit,
    onSubmitPayment: (StoreApp, SubscriptionPlan, String, String, () -> Unit) -> Unit,
    onProtectedDownload: (StoreApp) -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val accessState = state.accessStateFor(app)
  val purchase = state.purchaseFor(app.id)
  val latestReq = state.latestRequestFor(app.id)

  val availablePlans = remember(app.id, app.subscriptionPlans, app.price, app.discountPrice) {
    val active = app.subscriptionPlans.filter { it.enabled && it.effectivePrice > 0.0 }
    if (active.isNotEmpty()) {
      active
    } else if (app.effectivePrice > 0.0) {
      listOf(
          SubscriptionPlan(
              id = "plan_default_30",
              label = "Standard Access",
              durationDays = 30,
              price = if (app.price > 0.0) app.price else app.effectivePrice,
              discountPrice = if (app.hasDiscount) app.discountPrice else 0.0,
              enabled = true
          )
      )
    } else {
      emptyList()
    }
  }

  var showPurchaseForm by remember(app.id, accessState) {
    mutableStateOf(accessState == PaidAppAccessState.BUY_NOW)
  }
  var selectedPlanId by remember(app.id, availablePlans) {
    mutableStateOf(availablePlans.firstOrNull()?.id.orEmpty())
  }
  var utrInput by remember(app.id) { mutableStateOf("") }
  var screenshotValue by remember(app.id) { mutableStateOf("") }
  var screenshotUrlMode by remember(app.id) { mutableStateOf(false) }
  var encodingImage by remember { mutableStateOf(false) }
  var localError by remember { mutableStateOf<String?>(null) }

  val photoPicker = rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      encodingImage = true
      localError = null
      scope.launch {
        StoreImageHelper.encodeUriToDataUri(context, uri).fold(
            onSuccess = { dataUri ->
              screenshotValue = dataUri
              screenshotUrlMode = false
              encodingImage = false
              Toast.makeText(context, "Payment screenshot attached.", Toast.LENGTH_SHORT).show()
            },
            onFailure = { ex ->
              encodingImage = false
              localError = ex.localizedMessage ?: "Failed to attach screenshot."
            }
        )
      }
    }
  }

  val selectedPlan = availablePlans.firstOrNull { it.id == selectedPlanId } ?: availablePlans.firstOrNull()

  ModalBottomSheet(
      onDismissRequest = onDismiss,
      containerColor = StoreSurface
  ) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      // Header
      Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(StoreCard)
                .border(1.dp, StoreBorder, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
          if (app.logoUrl.isNotBlank() && StoreValidators.isValidRequiredHttpsUrl(app.logoUrl)) {
            AsyncImage(
                model = app.logoUrl,
                contentDescription = "${app.name} logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
          } else {
            Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = StoreBlue, modifier = Modifier.size(26.dp))
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(app.name, style = MaterialTheme.typography.headlineMedium, color = StoreText)
          Text(
              "${app.category} • Version ${app.version} • INR",
              style = MaterialTheme.typography.labelSmall,
              color = StoreBlue
          )
        }
      }

      if (app.description.isNotBlank()) {
        Text(app.description, style = MaterialTheme.typography.bodyMedium, color = StoreTextMuted)
      }

      // 1) Active / Verified Purchase Card
      if (accessState == PaidAppAccessState.ACTIVE && purchase != null) {
        StatusCard(
            accent = StoreEmerald,
            icon = Icons.Rounded.Verified,
            title = "Payment Verified – Permanent Access",
            body = "Your payment has been verified by the admin. Your protected APK download is now unlocked."
        ) {
          DetailRow("Access Type", if (purchase.isPermanent) "Permanent Access" else "${purchase.planLabel} (${purchase.durationDays} days)")
          DetailRow("Activated", formatDate(purchase.activationAt))
          if (!purchase.isPermanent && purchase.expiresAt > 0L) {
            DetailRow("Expires", formatDate(purchase.expiresAt))
          }
          Spacer(Modifier.height(6.dp))
          val busy = state.downloadBusyAppId == app.id
          Button(
              onClick = { onProtectedDownload(app) },
              enabled = !busy && state.settings.downloadsEnabled && app.downloadEnabled,
              colors = ButtonDefaults.buttonColors(containerColor = StoreEmerald, contentColor = StoreBg),
              modifier = Modifier
                  .fillMaxWidth()
                  .height(50.dp)
                  .testTag("verified_download_button")
          ) {
            if (busy) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), color = StoreBg, strokeWidth = 2.dp)
              Spacer(Modifier.width(8.dp))
              Text("Verifying Access...", fontWeight = FontWeight.Bold)
            } else {
              Icon(Icons.Rounded.CloudDownload, contentDescription = null)
              Spacer(Modifier.width(8.dp))
              Text(
                  if (state.settings.downloadsEnabled && app.downloadEnabled) "Download APK" else "Downloads Paused",
                  fontWeight = FontWeight.Bold
              )
            }
          }
        }
        return@Column
      }

      // 2) Pending Payment Card
      if (accessState == PaidAppAccessState.PENDING && latestReq != null) {
        StatusCard(
            accent = StoreAmber,
            icon = Icons.Rounded.HourglassTop,
            title = "Payment Pending",
            body = "Your payment proof is submitted and awaiting admin verification. Download unlocks automatically after approval."
        ) {
          DetailRow("Plan", "${latestReq.planLabel} (${latestReq.durationDays} days)")
          DetailRow("Amount", StoreValidators.formatInr(latestReq.amountInr))
          DetailRow("UTR / Txn ID", latestReq.utr)
          DetailRow("Submitted", formatDate(latestReq.requestedAt))
        }
        return@Column
      }

      // 3) Expired Card
      if (accessState == PaidAppAccessState.EXPIRED && purchase != null && !showPurchaseForm) {
        StatusCard(
            accent = StoreCrimson,
            icon = Icons.Rounded.Lock,
            title = "Subscription Expired",
            body = "Your previous plan expired on ${formatDate(purchase.expiresAt)}. Downloads are locked until you renew."
        ) {
          DetailRow("Previous Plan", purchase.planLabel)
          Spacer(Modifier.height(6.dp))
          Button(
              onClick = { showPurchaseForm = true },
              enabled = app.purchaseAvailable && state.paymentSettings.enabled,
              colors = ButtonDefaults.buttonColors(containerColor = StorePurple),
              modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("renew_plan_button")
          ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
                if (app.purchaseAvailable && state.paymentSettings.enabled) "Renew Plan" else "Renewals Paused",
                fontWeight = FontWeight.Bold
            )
          }
        }
        return@Column
      }

      // 4) Rejected Card
      if (accessState == PaidAppAccessState.REJECTED && latestReq != null && !showPurchaseForm) {
        StatusCard(
            accent = StoreCrimson,
            icon = Icons.Rounded.ErrorOutline,
            title = "Payment Rejected",
            body = latestReq.rejectionReason.ifBlank {
              "Your previous payment proof could not be verified. You can submit a new screenshot and UTR below."
            }
        ) {
          DetailRow("Previous UTR", latestReq.utr)
          DetailRow("Amount", StoreValidators.formatInr(latestReq.amountInr))
          Spacer(Modifier.height(6.dp))
          Button(
              onClick = { showPurchaseForm = true },
              enabled = app.purchaseAvailable && state.paymentSettings.enabled,
              colors = ButtonDefaults.buttonColors(containerColor = StorePurple),
              modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("resubmit_payment_button")
          ) {
            Text("Resubmit Payment", fontWeight = FontWeight.Bold)
          }
        }
        return@Column
      }

      // 5) Paused notice
      if (!app.purchaseAvailable || !state.paymentSettings.enabled) {
        StatusCard(
            accent = StoreAmber,
            icon = Icons.Rounded.Lock,
            title = "Purchases Temporarily Paused",
            body = if (!state.paymentSettings.enabled) {
              "The UPI payment system is currently disabled by the admin. Please try again later."
            } else {
              "Purchases for this app are currently paused by the admin."
            }
        ) {}
        return@Column
      }

      // 6) Sign-in gate for paid purchase submission
      if (!state.isAuthConfigured) {
        StatusCard(
            accent = StoreAmber,
            icon = Icons.Rounded.Lock,
            title = "Buyer Account Setup Required",
            body = "This Store build does not yet include publicstore/google-services.json. Once registered under com.aistudio.darkmask.store in Firebase Console, buyers can sign in, submit UPI payments, and unlock server-verified downloads."
        ) {}
        return@Column
      }

      if (!state.isSignedIn) {
        StatusCard(
            accent = StoreBlue,
            icon = Icons.Rounded.AccountCircle,
            title = "Sign In to Purchase",
            body = "Create or sign in to a buyer account so your payment approval and protected APK download remain linked to your account."
        ) {
          Button(
              onClick = onOpenAccount,
              colors = ButtonDefaults.buttonColors(containerColor = StorePurple),
              modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("purchase_sign_in_prompt_button")
          ) {
            Text("Sign In / Create Account", fontWeight = FontWeight.Bold)
          }
        }
        return@Column
      }

      // Step 1: Plan Selector
      Text("1. Select Subscription Plan (INR)", style = MaterialTheme.typography.titleMedium, color = StoreText)
      if (availablePlans.isEmpty()) {
        Text("No active INR plans configured for this app yet.", color = StoreAmber, style = MaterialTheme.typography.bodyMedium)
        return@Column
      }
      availablePlans.forEach { plan ->
        val selected = plan.id == selectedPlan?.id
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(if (selected) StorePurple.copy(alpha = 0.16f) else StoreCard)
                .border(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) StorePurple else StoreBorder,
                    shape = RoundedCornerShape(14.dp)
                )
                .clickable { selectedPlanId = plan.id }
                .padding(14.dp)
                .testTag("select_plan_${plan.id}"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(plan.label, style = MaterialTheme.typography.titleMedium, color = StoreText)
            Text("${plan.durationDays} day(s) access", style = MaterialTheme.typography.labelSmall, color = StoreTextMuted)
          }
          Column(horizontalAlignment = Alignment.End) {
            Text(
                StoreValidators.formatInr(plan.effectivePrice),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = StoreBlue
            )
            if (plan.hasDiscount) {
              Text(
                  StoreValidators.formatInr(plan.price),
                  style = MaterialTheme.typography.labelSmall.copy(textDecoration = TextDecoration.LineThrough),
                  color = StoreTextMuted
              )
            }
          }
        }
      }

      if (selectedPlan == null) return@Column

      // Step 2: UPI QR & Payment Instructions
      Spacer(Modifier.height(4.dp))
      Text("2. Pay ${StoreValidators.formatInr(selectedPlan.effectivePrice)} via UPI", style = MaterialTheme.typography.titleMedium, color = StoreText)
      Column(
          modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(16.dp))
              .background(StoreCard)
              .border(1.dp, StoreBorder, RoundedCornerShape(16.dp))
              .padding(14.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        SmartStoreQrImage(
            ref = state.paymentSettings.qrImageUrl,
            modifier = Modifier
                .size(210.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White)
                .padding(6.dp)
        )
        val upiId = state.paymentSettings.upiId.ifBlank { "" }
        if (upiId.isNotBlank()) {
          Row(
              modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(10.dp))
                  .background(StoreSurface)
                  .padding(horizontal = 12.dp, vertical = 6.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("UPI ID", style = MaterialTheme.typography.labelSmall, color = StoreTextMuted)
              Text(upiId, style = MaterialTheme.typography.titleMedium, color = StoreBlue, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(
                onClick = {
                  val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                  cb?.setPrimaryClip(ClipData.newPlainText("UPI ID", upiId))
                  Toast.makeText(context, "UPI ID copied", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.testTag("copy_upi_button")
            ) {
              Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy UPI ID", tint = StoreBlue)
            }
          }
        }
        if (state.paymentSettings.accountHolderName.isNotBlank()) {
          DetailRow("Account Holder", state.paymentSettings.accountHolderName)
        }
        DetailRow("Exact Amount", StoreValidators.formatInr(selectedPlan.effectivePrice))
        if (state.paymentSettings.instructions.isNotBlank()) {
          Text(
              state.paymentSettings.instructions,
              style = MaterialTheme.typography.bodyMedium,
              color = StoreTextMuted
          )
        }
      }

      // Step 3: Upload Screenshot + Enter UTR
      Spacer(Modifier.height(4.dp))
      Text("3. Submit Payment Proof", style = MaterialTheme.typography.titleMedium, color = StoreText)

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = {
              photoPicker.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            enabled = !encodingImage && !state.paymentBusy,
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("upload_screenshot_button")
        ) {
          if (encodingImage) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = StoreBlue)
          } else {
            Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
          }
          Spacer(Modifier.width(6.dp))
          Text(if (encodingImage) "Processing..." else "Upload Screenshot", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        TextButton(
            onClick = { screenshotUrlMode = !screenshotUrlMode },
            modifier = Modifier.height(48.dp)
        ) {
          Text(if (screenshotUrlMode) "Hide URL" else "Use URL", color = StoreBlue)
        }
      }

      if (screenshotUrlMode) {
        OutlinedTextField(
            value = if (screenshotValue.startsWith("data:image/")) "" else screenshotValue,
            onValueChange = { screenshotValue = it },
            label = { Text("HTTPS Screenshot URL") },
            placeholder = { Text("https://...") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("screenshot_url_input")
        )
      }

      if (screenshotValue.isNotBlank() && StoreValidators.isValidImageRef(screenshotValue)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(StoreCard)
                .border(1.dp, StoreEmerald.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StoreEmerald, modifier = Modifier.size(16.dp))
            Text("Screenshot attached", style = MaterialTheme.typography.labelLarge, color = StoreEmerald)
          }
          SmartProofPreview(
              ref = screenshotValue,
              modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(max = 160.dp)
                  .clip(RoundedCornerShape(8.dp))
          )
        }
      }

      OutlinedTextField(
          value = utrInput,
          onValueChange = { utrInput = it; localError = null },
          label = { Text("UTR / Transaction ID") },
          placeholder = { Text("Enter 12-digit UPI UTR") },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
              .fillMaxWidth()
              .testTag("utr_input")
      )

      localError?.let { err ->
        Text(err, style = MaterialTheme.typography.bodyMedium, color = StoreCrimson)
      }

      Button(
          onClick = {
            val validationError = StoreValidators.validatePaymentSubmission(
                appId = app.id,
                planId = selectedPlan.id,
                amountInr = selectedPlan.effectivePrice,
                durationDays = selectedPlan.durationDays,
                utr = utrInput,
                screenshotUrl = screenshotValue
            )
            if (validationError != null) {
              localError = validationError
              return@Button
            }
            localError = null
            onSubmitPayment(app, selectedPlan, utrInput.trim(), screenshotValue.trim()) {
              showPurchaseForm = false
              utrInput = ""
            }
          },
          enabled = !state.paymentBusy && !encodingImage,
          colors = ButtonDefaults.buttonColors(containerColor = StorePurple),
          modifier = Modifier
              .fillMaxWidth()
              .height(50.dp)
              .testTag("submit_payment_button")
      ) {
        if (state.paymentBusy) {
          CircularProgressIndicator(modifier = Modifier.size(18.dp), color = StoreText, strokeWidth = 2.dp)
          Spacer(Modifier.width(8.dp))
          Text("Submitting...")
        } else {
          Text("Submit Payment", fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuyerAccountSheet(
    state: PublicStoreUiState,
    onDismiss: () -> Unit,
    onSignIn: (String, String, () -> Unit) -> Unit,
    onSignUp: (String, String, () -> Unit) -> Unit,
    onSignOut: () -> Unit,
    onOpenApp: (StoreApp) -> Unit
) {
  var email by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var tabIndex by remember { mutableIntStateOf(0) }

  ModalBottomSheet(
      onDismissRequest = onDismiss,
      containerColor = StoreSurface
  ) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      if (!state.isAuthConfigured) {
        Icon(Icons.Rounded.Lock, contentDescription = null, tint = StoreAmber, modifier = Modifier.size(36.dp))
        Text("Buyer Auth Not Configured", style = MaterialTheme.typography.headlineMedium, color = StoreText)
        Text(
            "Free apps can be downloaded right now without login. To enable buyer accounts, paid UPI submissions, and server-verified downloads, register com.aistudio.darkmask.store in Firebase project dark-mask-ai-r and place publicstore/google-services.json.",
            style = MaterialTheme.typography.bodyMedium,
            color = StoreTextMuted
        )
        return@Column
      }

      if (!state.isSignedIn) {
        Text("Buyer Account", style = MaterialTheme.typography.headlineMedium, color = StoreText)
        Text(
            "Sign in with email & password to purchase paid apps and track verification status.",
            style = MaterialTheme.typography.bodyMedium,
            color = StoreTextMuted
        )
        TabRow(selectedTabIndex = tabIndex, containerColor = StoreCard, contentColor = StoreBlue) {
          Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Sign In") })
          Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Create Account") })
        }
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("buyer_email_input")
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password (min 6 chars)") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("buyer_password_input")
        )
        Button(
            onClick = {
              if (tabIndex == 0) {
                onSignIn(email, password) { }
              } else {
                onSignUp(email, password) { }
              }
            },
            enabled = !state.authBusy,
            colors = ButtonDefaults.buttonColors(containerColor = StorePurple),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("buyer_auth_submit_button")
        ) {
          if (state.authBusy) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = StoreText, strokeWidth = 2.dp)
          } else {
            Text(if (tabIndex == 0) "Sign In" else "Create Account", fontWeight = FontWeight.Bold)
          }
        }
      } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("My Account", style = MaterialTheme.typography.headlineMedium, color = StoreText)
            Text(state.currentUserEmail.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = StoreBlue)
            Text("UID: ${state.currentUserUid.orEmpty()}", style = MaterialTheme.typography.labelSmall, color = StoreTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
          IconButton(onClick = onSignOut, modifier = Modifier.testTag("buyer_sign_out_button")) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Sign out", tint = StoreCrimson)
          }
        }

        Text("My Purchases", style = MaterialTheme.typography.titleMedium, color = StoreText)
        if (state.userPurchases.isEmpty()) {
          Text("No verified paid apps yet.", style = MaterialTheme.typography.bodyMedium, color = StoreTextMuted)
        } else {
          state.userPurchases.values.sortedByDescending { it.updatedAt }.forEach { purchase: UserPurchase ->
            val active = purchase.isAccessActive()
            val accent = if (active) StoreEmerald else StoreCrimson
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StoreCard)
                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .clickable {
                      state.publishedApps.firstOrNull { it.id == purchase.appId }?.let { onOpenApp(it) }
                    }
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(purchase.appName.ifBlank { purchase.appId }, style = MaterialTheme.typography.titleMedium, color = StoreText)
                Text(
                    text = when {
                      active && purchase.isPermanent -> "PERMANENT"
                      active -> "VERIFIED"
                      purchase.isRevoked() -> "REVOKED"
                      else -> "EXPIRED"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
              }
              Text(
                  text = when {
                    active && purchase.isPermanent -> "Payment Verified – Permanent Access"
                    purchase.isRevoked() -> "Access revoked by admin"
                    else -> "${purchase.planLabel} • Expires ${formatDate(purchase.expiresAt)}"
                  },
                  style = MaterialTheme.typography.bodyMedium,
                  color = StoreTextMuted
              )
            }
          }
        }

        Text("Payment History", style = MaterialTheme.typography.titleMedium, color = StoreText)
        if (state.userRequests.isEmpty()) {
          Text("No payment requests submitted yet.", style = MaterialTheme.typography.bodyMedium, color = StoreTextMuted)
        } else {
          state.userRequests.take(10).forEach { req: PaymentRequest ->
            val eff = req.effectiveStatus()
            val color = when (eff) {
              PaymentStatus.APPROVED, PaymentStatus.ACTIVE -> StoreEmerald
              PaymentStatus.PENDING -> StoreAmber
              PaymentStatus.REJECTED, PaymentStatus.EXPIRED, PaymentStatus.REVOKED -> StoreCrimson
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StoreCard)
                    .border(1.dp, StoreBorder, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(req.appName.ifBlank { req.appId }, style = MaterialTheme.typography.titleMedium, color = StoreText)
                Text(eff.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = color)
              }
              Text(
                  "${req.planLabel} • ${StoreValidators.formatInr(req.amountInr)} • UTR: ${req.utr}",
                  style = MaterialTheme.typography.bodyMedium,
                  color = StoreTextMuted
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SmartStoreQrImage(ref: String, modifier: Modifier = Modifier) {
  val trimmed = ref.trim()
  when {
    trimmed.startsWith("data:image/", ignoreCase = true) -> {
      val bmp = remember(trimmed) { StoreImageHelper.decodeDataUriToBitmap(trimmed) }
      if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = "UPI Payment QR Code",
            contentScale = ContentScale.Fit,
            modifier = modifier
        )
      } else {
        Image(
            painter = painterResource(id = R.drawable.img_payment_qr_default),
            contentDescription = "Default UPI Payment QR Code",
            contentScale = ContentScale.Fit,
            modifier = modifier
        )
      }
    }
    trimmed.startsWith("https://", ignoreCase = true) && StoreValidators.isValidRequiredHttpsUrl(trimmed) -> {
      AsyncImage(
          model = trimmed,
          contentDescription = "UPI Payment QR Code",
          contentScale = ContentScale.Fit,
          modifier = modifier
      )
    }
    else -> {
      Image(
          painter = painterResource(id = R.drawable.img_payment_qr_default),
          contentDescription = "Default UPI Payment QR Code",
          contentScale = ContentScale.Fit,
          modifier = modifier
      )
    }
  }
}

@Composable
private fun SmartProofPreview(ref: String, modifier: Modifier = Modifier) {
  val trimmed = ref.trim()
  if (trimmed.startsWith("data:image/", ignoreCase = true)) {
    val bmp = remember(trimmed) { StoreImageHelper.decodeDataUriToBitmap(trimmed) }
    if (bmp != null) {
      Image(
          bitmap = bmp.asImageBitmap(),
          contentDescription = "Selected payment screenshot",
          contentScale = ContentScale.Fit,
          modifier = modifier
      )
    }
  } else if (StoreValidators.isValidRequiredHttpsUrl(trimmed)) {
    AsyncImage(
        model = trimmed,
        contentDescription = "Payment screenshot preview",
        contentScale = ContentScale.Fit,
        modifier = modifier
    )
  }
}

@Composable
private fun StatusCard(
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String,
    content: @Composable () -> Unit
) {
  Column(
      modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .background(accent.copy(alpha = 0.11f))
          .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
          .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
      Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = accent)
    }
    Text(body, style = MaterialTheme.typography.bodyMedium, color = StoreTextMuted)
    content()
  }
}

@Composable
private fun DetailRow(label: String, value: String) {
  Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
  ) {
    Text(label, style = MaterialTheme.typography.labelSmall, color = StoreTextMuted)
    Text(value, style = MaterialTheme.typography.labelLarge, color = StoreText)
  }
}

private fun formatDate(epochMs: Long): String {
  if (epochMs <= 0L) return "—"
  return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.forLanguageTag("en-IN")).format(Date(epochMs))
}

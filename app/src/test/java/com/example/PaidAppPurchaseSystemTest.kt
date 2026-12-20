package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.darkmask.core.DarkMaskConstants
import com.darkmask.core.PaymentRequest
import com.darkmask.core.PaymentSettings
import com.darkmask.core.PaymentStatus
import com.darkmask.core.StoreApp
import com.darkmask.core.StoreValidators
import com.darkmask.core.SubscriptionPlan
import com.darkmask.core.UserPurchase
import com.example.data.AdminAuthClient
import com.example.data.AdminDatabaseClient
import com.example.data.AdminDatabaseSnapshot
import com.example.data.AdminRepository
import com.example.data.AuthResult
import com.example.ui.screens.PaymentManagementScreen
import com.example.ui.theme.DarkMaskAdminTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PaidAppPurchaseSystemTest {

  @get:Rule
  val composeRule = createComposeRule()

  private class FakeAuth(var uid: String?) : AdminAuthClient {
    override val isConfigured: Boolean = true
    override fun currentUserUid(): String? = uid
    override fun currentUserEmail(): String? = if (uid != null) "owner@darkmask.ai" else null
    override suspend fun signInWithEmailPassword(email: String, password: String): AuthResult =
        AuthResult.Error("unused")
    override fun signOut() { uid = null }
  }

  private class RecordingDb : AdminDatabaseClient {
    override val isConfigured: Boolean = true
    val updatesLog = mutableListOf<Map<String, Any?>>()
    override fun observeSnapshot(): Flow<Result<AdminDatabaseSnapshot>> = emptyFlow()
    override suspend fun applyMultiPathUpdate(updates: Map<String, Any?>): Result<Unit> {
      updatesLog.add(updates)
      return Result.success(Unit)
    }
  }

  @Test
  fun `unauthorized uid is rejected for all payment and access mutations`() = runTest {
    val db = RecordingDb()
    val repo = AdminRepository(FakeAuth("not-the-owner-uid"), db) { 1_700_000_000_000L }
    val sampleReq = PaymentRequest(
        id = "req_1",
        userId = "buyer_1",
        appId = "paid_app",
        appName = "Pro Tool",
        planId = "plan_30",
        planLabel = "30 Days",
        durationDays = 30,
        amountInr = 399.0,
        utr = "123456789012",
        screenshotUrl = "https://example.com/proof.jpg"
    )

    assertTrue(repo.savePaymentSettings(PaymentSettings()).isFailure)
    assertTrue(repo.approvePayment(sampleReq).isFailure)
    assertTrue(repo.rejectPayment(sampleReq, "Invalid UTR").isFailure)
    assertTrue(repo.revokeAccess(sampleReq).isFailure)
    assertTrue(db.updatesLog.isEmpty())
  }

  @Test
  fun `free app publishes download url publicly while paid app stores url only in protectedDownloads`() = runTest {
    val db = RecordingDb()
    val repo = AdminRepository(FakeAuth(DarkMaskConstants.AUTHORIZED_ADMIN_UID), db) { 1_700_000_000_000L }

    val freeApp = StoreApp(
        id = "free_1",
        name = "Free Utility",
        version = "1.0.0",
        category = "Tools",
        isPaid = false,
        apkDownloadUrl = "https://example.com/free.apk"
    )
    assertTrue(repo.publishApp(freeApp).isSuccess)
    val freeUpdate = db.updatesLog.last()
    val freePublicMap = freeUpdate["${DarkMaskConstants.NODE_PUBLISHED_APPS}/free_1"] as Map<*, *>
    assertEquals("https://example.com/free.apk", freePublicMap["apkDownloadUrl"])
    assertNull(freeUpdate["${DarkMaskConstants.NODE_PROTECTED_DOWNLOADS}/free_1"])

    val paidApp = StoreApp(
        id = "paid_1",
        name = "Pro Suite",
        version = "2.0.0",
        category = "AI Apps",
        isPaid = true,
        price = 499.0,
        discountPrice = 399.0,
        purchaseAvailable = true,
        apkDownloadUrl = "https://example.com/secret-pro.apk",
        subscriptionPlans = StoreValidators.presetPlans()
    )
    assertTrue(repo.publishApp(paidApp).isSuccess)
    val paidUpdate = db.updatesLog.last()
    val paidPublicMap = paidUpdate["${DarkMaskConstants.NODE_PUBLISHED_APPS}/paid_1"] as Map<*, *>
    assertEquals("", paidPublicMap["apkDownloadUrl"])
    assertEquals("", paidPublicMap["downloadUrl"])
    assertEquals(true, paidPublicMap["hasProtectedDownload"])
    val protectedNode = paidUpdate["${DarkMaskConstants.NODE_PROTECTED_DOWNLOADS}/paid_1"] as Map<*, *>
    assertEquals("https://example.com/secret-pro.apk", protectedNode["apkDownloadUrl"])
  }

  @Test
  fun `payment submission validator blocks unsafe image refs and invalid utr or amounts`() {
    assertNull(
        StoreValidators.validatePaymentSubmission(
            appId = "a1",
            planId = "p1",
            amountInr = 149.0,
            durationDays = 7,
            utr = "UTR456789012",
            screenshotUrl = "https://example.com/screen.png"
        )
    )
    assertNull(
        StoreValidators.validatePaymentSubmission(
            appId = "a1",
            planId = "p1",
            amountInr = 149.0,
            durationDays = 7,
            utr = "123456789012",
            screenshotUrl = "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/"
        )
    )
    assertNotNull(
        StoreValidators.validatePaymentSubmission("a1", "p1", 149.0, 7, "123456", "javascript:alert(1)")
    )
    assertNotNull(
        StoreValidators.validatePaymentSubmission("a1", "p1", 149.0, 7, "123456", "http://example.com/insecure.jpg")
    )
    assertNotNull(
        StoreValidators.validatePaymentSubmission("a1", "p1", 149.0, 7, "123456", "data:image/svg+xml;base64,PHN2Zz4=")
    )
    val hugeDataUri = "data:image/jpeg;base64," + "A".repeat(StoreValidators.MAX_DATA_IMAGE_CHARS + 10)
    assertNotNull(
        StoreValidators.validatePaymentSubmission("a1", "p1", 149.0, 7, "123456", hugeDataUri)
    )
    assertNotNull(
        StoreValidators.validatePaymentSubmission("a1", "p1", 149.0, 7, "12", "https://example.com/s.jpg")
    )
    assertNotNull(
        StoreValidators.validatePaymentSubmission("a1", "p1", 0.0, 7, "123456", "https://example.com/s.jpg")
    )
    assertNotNull(
        StoreValidators.validatePaymentSubmission("a1", "p1", 149.0, 0, "123456", "https://example.com/s.jpg")
    )
  }

  @Test
  fun `approve reject and revoke update paymentRequests userPaymentRequests and userPurchases atomically`() = runTest {
    val fixedNow = 1_700_000_000_000L
    val db = RecordingDb()
    val repo = AdminRepository(FakeAuth(DarkMaskConstants.AUTHORIZED_ADMIN_UID), db) { fixedNow }
    val pending = PaymentRequest(
        id = "req_99",
        userId = "buyer_uid_42",
        userEmail = "buyer@example.com",
        appId = "paid_pro",
        appName = "Dark Pro",
        planId = "plan_7_days",
        planLabel = "7 Days Pro",
        durationDays = 7,
        amountInr = 149.0,
        utr = "612345678901",
        screenshotUrl = "https://example.com/receipt.jpg",
        status = PaymentStatus.PENDING,
        requestedAt = fixedNow - 60_000L
    )

    // Approve
    val approved = repo.approvePayment(pending).getOrThrow()
    val expectedExpiry = fixedNow + 7L * DarkMaskConstants.MS_PER_DAY
    assertEquals(PaymentStatus.APPROVED, approved.status)
    assertEquals(fixedNow, approved.activatedAt)
    assertEquals(expectedExpiry, approved.expiresAt)
    val approveUpdate = db.updatesLog.last()
    val purchaseMap = approveUpdate["${DarkMaskConstants.NODE_USER_PURCHASES}/buyer_uid_42/paid_pro"] as Map<*, *>
    val purchase = UserPurchase.fromMap("paid_pro", purchaseMap)
    assertTrue(purchase.isAccessActive(fixedNow + 1000L))
    assertFalse(purchase.isAccessActive(expectedExpiry))
    assertTrue(purchase.isExpired(expectedExpiry))
    assertTrue(approveUpdate.containsKey("${DarkMaskConstants.NODE_PAYMENT_REQUESTS}/req_99"))
    assertTrue(approveUpdate.containsKey("${DarkMaskConstants.NODE_USER_PAYMENT_REQUESTS}/buyer_uid_42/req_99"))

    // Reject does NOT unlock userPurchases
    val rejected = repo.rejectPayment(pending, "UTR not matched in bank statement").getOrThrow()
    assertEquals(PaymentStatus.REJECTED, rejected.status)
    assertEquals("UTR not matched in bank statement", rejected.rejectionReason)
    val rejectUpdate = db.updatesLog.last()
    assertFalse(rejectUpdate.containsKey("${DarkMaskConstants.NODE_USER_PURCHASES}/buyer_uid_42/paid_pro"))

    // Revoke expires access immediately
    val revoked = repo.revokeAccess(approved).getOrThrow()
    assertEquals(PaymentStatus.EXPIRED, revoked.status)
    assertEquals(fixedNow, revoked.expiresAt)
    val revokeUpdate = db.updatesLog.last()
    val revokedPurchaseMap = revokeUpdate["${DarkMaskConstants.NODE_USER_PURCHASES}/buyer_uid_42/paid_pro"] as Map<*, *>
    val revokedPurchase = UserPurchase.fromMap("paid_pro", revokedPurchaseMap)
    assertFalse(revokedPurchase.isAccessActive(fixedNow))
    assertTrue(revokedPurchase.isExpired(fixedNow))
  }

  @Test
  fun `database rules protect paid apk urls enforce server time expiry and block self approval`() {
    val rulesFile = listOf(File("../database.rules.json"), File("database.rules.json"))
        .firstOrNull { it.exists() }
    assertNotNull("database.rules.json must exist at repository root", rulesFile)
    val rules = JSONObject(rulesFile!!.readText()).getJSONObject("rules")

    // Existing nodes preserved
    assertTrue(rules.has("publishedApps"))
    assertTrue(rules.has("featuredApps"))
    assertTrue(rules.has("categories"))
    assertTrue(rules.has("storeSettings"))
    assertTrue(rules.has("draftApps"))
    assertTrue(rules.has("recentChanges"))
    assertTrue(rules.has("systemConfig"))

    // Paid APK URL blocked in publishedApps
    val publishedValidate = rules.getJSONObject("publishedApps")
        .getJSONObject("\$appId").getString(".validate")
    assertTrue(publishedValidate.contains("isPaid"))
    assertTrue(publishedValidate.contains("apkDownloadUrl"))
    assertTrue(publishedValidate.contains("downloadUrl"))

    // protectedDownloads requires owner or approved purchase with expiresAt > now
    val protectedRead = rules.getJSONObject("protectedDownloads")
        .getJSONObject("\$appId").getString(".read")
    assertTrue(protectedRead.contains("userPurchases/"))
    assertTrue(protectedRead.contains("status').val() === 'approved'"))
    assertTrue(protectedRead.contains("expiresAt').val() > now"))

    // userPurchases writes restricted strictly to owner UID
    val purchasesWrite = rules.getJSONObject("userPurchases")
        .getJSONObject("\$uid").getString(".write")
    assertEquals("auth != null && auth.uid === '${DarkMaskConstants.AUTHORIZED_ADMIN_UID}'", purchasesWrite)

    // paymentRequests blocks buyer self-approval (status forced to pending, activatedAt/expiresAt == 0)
    val reqWrite = rules.getJSONObject("paymentRequests")
        .getJSONObject("\$requestId").getString(".write")
    assertTrue(reqWrite.contains("status').val() === 'pending'"))
    assertTrue(reqWrite.contains("expiresAt').val() === 0"))
  }

  @Test
  fun `payment management screen renders settings and verification actions`() {
    val sampleSettings = PaymentSettings(
        enabled = true,
        upiId = DarkMaskConstants.DEFAULT_UPI_ID,
        accountHolderName = "DARK MASK AI"
    )
    val pendingRequest = PaymentRequest(
        id = "req_ui_1",
        userId = "buyer_9876",
        appId = "app_pro",
        appName = "DARK MASK PRO",
        planId = "plan_30",
        planLabel = "30 Days",
        durationDays = 30,
        amountInr = 399.0,
        utr = "998877665544",
        screenshotUrl = "https://example.com/shot.jpg",
        status = PaymentStatus.PENDING,
        requestedAt = 1_700_000_000_000L
    )

    composeRule.setContent {
      DarkMaskAdminTheme {
        PaymentManagementScreen(
            settings = sampleSettings,
            requests = listOf(pendingRequest),
            onBack = {},
            onSaveSettings = {},
            onApproveRequest = {},
            onRejectRequest = { _, _ -> },
            onRevokeAccess = {},
            initialTab = 0
        )
      }
    }

    composeRule.onNodeWithTag("payment_management_screen").assertIsDisplayed()
    composeRule.onNodeWithTag("payment_upi_id_input").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithText("sk-sefajultulla@fam").assertIsDisplayed()
    composeRule.onNodeWithTag("save_payment_settings_button").performScrollTo().assertIsDisplayed()

    // Switch to Payment Requests tab
    composeRule.onNodeWithTag("tab_payment_requests").performClick()
    composeRule.onNodeWithText("DARK MASK PRO").assertIsDisplayed()
    composeRule.onNodeWithText("998877665544", substring = true).performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("approve_payment_req_ui_1").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("reject_payment_req_ui_1").performScrollTo().assertIsDisplayed()
  }
}

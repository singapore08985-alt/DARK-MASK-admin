package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.darkmask.core.DarkMaskConstants
import com.darkmask.core.PaymentRequest
import com.darkmask.core.PaymentStatus
import com.darkmask.core.RtdbJsonParser
import com.darkmask.core.StoreApp
import com.darkmask.core.StoreCategory
import com.darkmask.core.SubscriptionPlan
import com.example.data.AdminAuthClient
import com.example.data.AdminDatabaseClient
import com.example.data.AdminDatabaseSnapshot
import com.example.data.AdminRepository
import com.example.data.AuthResult
import com.example.data.DashboardMetrics
import com.example.ui.screens.AppEditorBottomSheet
import com.example.ui.screens.DashboardScreen
import com.example.ui.theme.DarkMaskAdminTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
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

private class EditSyncFakeAuth : AdminAuthClient {
  override var isConfigured: Boolean = true
  var uid: String? = DarkMaskConstants.AUTHORIZED_ADMIN_UID
  var email: String? = "owner@darkmask.ai"

  override fun currentUserUid(): String? = uid
  override fun currentUserEmail(): String? = email

  override suspend fun signInWithEmailPassword(email: String, password: String): AuthResult =
      AuthResult.Authorized(uid.orEmpty(), email)

  override fun signOut() {
    uid = null
    email = null
  }
}

private class EditSyncFakeDb : AdminDatabaseClient {
  override val isConfigured: Boolean = true
  val appliedUpdates = mutableListOf<Map<String, Any?>>()
  val protectedUrls = mutableMapOf<String, String>()
  val snapshotFlow = MutableStateFlow(AdminDatabaseSnapshot())

  override fun observeSnapshot(): Flow<Result<AdminDatabaseSnapshot>> =
      snapshotFlow.map { Result.success(it) }

  override suspend fun applyMultiPathUpdate(updates: Map<String, Any?>): Result<Unit> {
    appliedUpdates.add(updates)
    updates.forEach { (path, value) ->
      if (path.startsWith("protectedDownloads/")) {
        val parts = path.split("/")
        val appId = parts.getOrNull(1)
        if (!appId.isNullOrBlank()) {
          if (parts.size == 2 && value is Map<*, *>) {
            val url = (value["apkDownloadUrl"] as? String)?.ifBlank { value["downloadUrl"] as? String }.orEmpty()
            if (url.isNotBlank()) protectedUrls[appId] = url
          } else if (parts.size == 3 && (parts[2] == "apkDownloadUrl" || parts[2] == "downloadUrl") && value is String && value.isNotBlank()) {
            protectedUrls[appId] = value
          }
        }
      }
    }
    return Result.success(Unit)
  }

  override suspend fun fetchProtectedDownloadUrl(appId: String): Result<String?> =
      Result.success(protectedUrls[appId])
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppEditPublishSyncTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `edit and publish ff_panel_1155 preserves id, keeps public url empty, and writes dual protected urls`() = runTest {
    val auth = EditSyncFakeAuth()
    val db = EditSyncFakeDb()
    val repo = AdminRepository(auth, db) { 1_750_000_000_000L }

    val existing = StoreApp(
        id = "ff_panel_1155",
        name = "FF Panel Pro",
        version = "1.2.0",
        category = "Tools",
        description = "Updated VIP panel build",
        apkDownloadUrl = "https://cdn.darkmask.ai/releases/ff-panel-1155.apk",
        isPaid = true,
        purchaseAvailable = true,
        currency = "INR",
        price = 499.0,
        discountPrice = 299.0,
        featured = true,
        downloadEnabled = true,
        publishStatus = DarkMaskConstants.PUBLISH_STATUS_DRAFT,
        createdAt = 1_700_000_000_123L,
        subscriptionPlans = listOf(
            SubscriptionPlan("plan_1_day", "1 Day", 1, 29.0, 19.0, true),
            SubscriptionPlan("plan_7_days", "7 Days", 7, 149.0, 99.0, true),
            SubscriptionPlan("plan_30_days", "30 Days", 30, 499.0, 299.0, true)
        )
    )

    val pubResult = repo.publishApp(existing)
    assertTrue("Publish must succeed: ${pubResult.exceptionOrNull()?.message}", pubResult.isSuccess)
    val published = pubResult.getOrThrow()
    assertEquals("ff_panel_1155", published.id)
    assertEquals(1_700_000_000_123L, published.createdAt)

    val update = db.appliedUpdates.last()
    val publicMap = update["publishedApps/ff_panel_1155"] as Map<*, *>
    assertEquals("FF Panel Pro", publicMap["name"])
    assertEquals("", publicMap["apkDownloadUrl"])
    assertEquals("", publicMap["downloadUrl"])
    assertEquals(true, publicMap["hasProtectedDownload"])
    assertEquals(true, publicMap["featured"])
    assertEquals(true, publicMap["downloadEnabled"])
    assertNull(update["draftApps/ff_panel_1155"])
    assertTrue(update.containsKey("draftApps/ff_panel_1155"))
    assertNotNull(update["featuredApps/ff_panel_1155"])

    val protectedMap = update["protectedDownloads/ff_panel_1155"] as Map<*, *>
    assertEquals("https://cdn.darkmask.ai/releases/ff-panel-1155.apk", protectedMap["apkDownloadUrl"])
    assertEquals("https://cdn.darkmask.ai/releases/ff-panel-1155.apk", protectedMap["downloadUrl"])

    // Verify public store JSON parser reads the exact published payload accurately
    val publicJson = JSONObject().put("ff_panel_1155", JSONObject(publicMap)).toString()
    val parsedApps = RtdbJsonParser.parseAppsMap(publicJson)
    assertEquals(1, parsedApps.size)
    val storeApp = parsedApps.first()
    assertEquals("ff_panel_1155", storeApp.id)
    assertEquals("FF Panel Pro", storeApp.name)
    assertTrue(storeApp.isPaid)
    assertTrue(storeApp.featured)
    assertEquals(299.0, storeApp.discountPrice, 0.001)
    assertEquals("", storeApp.apkDownloadUrl)
    assertEquals(3, storeApp.subscriptionPlans.size)

    // Verify payment request -> admin approve -> active purchase unlock for approved user only
    val req = PaymentRequest(
        id = "req_ff_1",
        userId = "buyer_uid_42",
        appId = "ff_panel_1155",
        appName = "FF Panel Pro",
        planId = "plan_30_days",
        planLabel = "30 Days",
        durationDays = 30,
        amountInr = 299.0,
        utr = "412345678901",
        screenshotUrl = "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQ==",
        status = PaymentStatus.PENDING
    )
    val approveRes = repo.approvePayment(req)
    assertTrue(approveRes.isSuccess)
    val approveUpdate = db.appliedUpdates.last()
    assertEquals("approved", approveUpdate["paymentRequests/req_ff_1/status"])
    assertEquals(DarkMaskConstants.AUTHORIZED_ADMIN_UID, approveUpdate["paymentRequests/req_ff_1/reviewedByUid"])
    assertEquals("active", approveUpdate["userPurchases/buyer_uid_42/ff_panel_1155/status"])
    assertEquals(false, approveUpdate["userPurchases/buyer_uid_42/ff_panel_1155/revoked"])
    assertEquals("permanent", approveUpdate["userPurchases/buyer_uid_42/ff_panel_1155/accessType"])
  }

  @Test
  fun `saveProtectedDownloadUrl validates https and writes leaf flags without wiping app`() = runTest {
    val auth = EditSyncFakeAuth()
    val db = EditSyncFakeDb()
    val repo = AdminRepository(auth, db) { 1_750_000_000_000L }

    // Reject insecure HTTP
    assertTrue(repo.saveProtectedDownloadUrl("ff_panel_1155", "http://bad.example.com/app.apk", isPublished = true).isFailure)

    // Reject unauthorized UID
    auth.uid = "intruder_uid"
    assertTrue(repo.saveProtectedDownloadUrl("ff_panel_1155", "https://cdn.darkmask.ai/ff.apk", isPublished = true).isFailure)

    // Accept authorized HTTPS update
    auth.uid = DarkMaskConstants.AUTHORIZED_ADMIN_UID
    val ok = repo.saveProtectedDownloadUrl("ff_panel_1155", "https://cdn.darkmask.ai/ff-new.apk", isPublished = true)
    assertTrue(ok.isSuccess)
    val update = db.appliedUpdates.last()
    assertEquals("https://cdn.darkmask.ai/ff-new.apk", update["protectedDownloads/ff_panel_1155/apkDownloadUrl"])
    assertEquals("https://cdn.darkmask.ai/ff-new.apk", update["protectedDownloads/ff_panel_1155/downloadUrl"])
    assertEquals(true, update["publishedApps/ff_panel_1155/hasProtectedDownload"])
    assertFalse("Must not overwrite full published app node", update.containsKey("publishedApps/ff_panel_1155"))
  }

  @Test
  fun `toggleFeatured and toggleDownloads emit leaf-level updates only`() = runTest {
    val auth = EditSyncFakeAuth()
    val db = EditSyncFakeDb()
    val repo = AdminRepository(auth, db) { 1_750_000_000_000L }

    val app = StoreApp(
        id = "ff_panel_1155",
        name = "FF Panel Pro",
        version = "1.2.0",
        category = "Tools",
        isPaid = true,
        publishStatus = DarkMaskConstants.PUBLISH_STATUS_PUBLISHED,
        featured = false,
        downloadEnabled = true
    )

    assertTrue(repo.toggleFeatured(app, true).isSuccess)
    val featUpdate = db.appliedUpdates.last()
    assertEquals(true, featUpdate["publishedApps/ff_panel_1155/featured"])
    assertNotNull(featUpdate["featuredApps/ff_panel_1155"])
    assertFalse(featUpdate.containsKey("publishedApps/ff_panel_1155"))

    assertTrue(repo.toggleDownloads(app, false).isSuccess)
    val dlUpdate = db.appliedUpdates.last()
    assertEquals(false, dlUpdate["publishedApps/ff_panel_1155/downloadEnabled"])
    assertFalse(dlUpdate.containsKey("publishedApps/ff_panel_1155"))
  }

  @Test
  fun `StoreApp toMap sanitizes invalid and duplicate subscription plan keys`() {
    val app = StoreApp(
        id = "ff_panel_1155",
        name = "FF Panel Pro",
        subscriptionPlans = listOf(
            SubscriptionPlan(id = "bad.key/one$", label = "1 Day", durationDays = 1, price = 20.0, enabled = true),
            SubscriptionPlan(id = "bad.key/one$", label = "1 Day Dup", durationDays = 1, price = 25.0, enabled = true),
            SubscriptionPlan(id = "   ", label = "7 Days", durationDays = 7, price = 99.0, enabled = true)
        )
    )
    val serialized = app.toMap()
    val plansMap = serialized["subscriptionPlans"] as Map<*, *>
    assertEquals(3, plansMap.size)
    plansMap.keys.forEach { rawKey ->
      val key = rawKey.toString()
      assertTrue("Key must be non-blank", key.isNotBlank())
      assertFalse("Key must not contain .", key.contains('.'))
      assertFalse("Key must not contain $", key.contains('$'))
      assertFalse("Key must not contain #", key.contains('#'))
      assertFalse("Key must not contain [", key.contains('['))
      assertFalse("Key must not contain ]", key.contains(']'))
      assertFalse("Key must not contain /", key.contains('/'))
    }
  }

  @Test
  fun `app editor sheet supports plan presets, custom plan, toggle, delete, protected url save and publish`() {
    var savedProtectedUrl: String? = null
    var publishedApp: StoreApp? = null

    val initial = StoreApp(
        id = "ff_panel_1155",
        name = "FF Panel Pro",
        version = "1.2.0",
        category = "Tools",
        isPaid = true,
        price = 499.0,
        discountPrice = 299.0,
        publishStatus = DarkMaskConstants.PUBLISH_STATUS_PUBLISHED,
        apkDownloadUrl = "https://cdn.darkmask.ai/ff-1155.apk"
    )

    composeTestRule.setContent {
      DarkMaskAdminTheme {
        AppEditorBottomSheet(
            initialApp = initial,
            categories = listOf(StoreCategory(id = "tools", name = "Tools", enabled = true)),
            protectedDownloadUrl = "https://cdn.darkmask.ai/ff-1155.apk",
            onDismiss = {},
            onSaveDraft = {},
            onPublish = { publishedApp = it },
            onSaveProtectedUrl = { _, url, _, onSaved ->
              savedProtectedUrl = url
              onSaved(url)
            }
        )
      }
    }

    composeTestRule.onNodeWithTag("editor_app_id_label").assertIsDisplayed()
    composeTestRule.onNodeWithTag("editor_save_protected_url_button").performScrollTo().performClick()
    assertEquals("https://cdn.darkmask.ai/ff-1155.apk", savedProtectedUrl)

    // Add preset plans
    composeTestRule.onNodeWithTag("editor_add_plan_1_day").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("editor_add_plan_7_days").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("editor_add_plan_30_days").performScrollTo().performClick()

    // Toggle and delete 1-day plan
    composeTestRule.onNodeWithTag("editor_plan_toggle_plan_1_day").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("editor_plan_delete_plan_1_day").performScrollTo().performClick()

    // Add custom plan
    composeTestRule.onNodeWithTag("editor_custom_plan_label").performScrollTo().performTextClearance()
    composeTestRule.onNodeWithTag("editor_custom_plan_label").performTextInput("90 Days VIP")
    composeTestRule.onNodeWithTag("editor_custom_plan_days").performScrollTo().performTextClearance()
    composeTestRule.onNodeWithTag("editor_custom_plan_days").performTextInput("90")
    composeTestRule.onNodeWithTag("editor_custom_plan_price").performScrollTo().performTextClearance()
    composeTestRule.onNodeWithTag("editor_custom_plan_price").performTextInput("999")
    composeTestRule.onNodeWithTag("editor_custom_plan_offer").performScrollTo().performTextClearance()
    composeTestRule.onNodeWithTag("editor_custom_plan_offer").performTextInput("699")
    composeTestRule.onNodeWithTag("editor_add_custom_plan").performScrollTo().performClick()

    // Publish and verify ID and plans preserved
    composeTestRule.onNodeWithTag("editor_publish_button").performScrollTo().performClick()
    val publishedResult = publishedApp
    assertNotNull(publishedResult)
    assertEquals("ff_panel_1155", publishedResult!!.id)
    assertEquals(3, publishedResult.subscriptionPlans.size) // 7d + 30d + 90d custom
    assertTrue(publishedResult.subscriptionPlans.any { it.label == "90 Days VIP" && it.durationDays == 90 })
  }

  @Test
  fun `dashboard displays recentChangesError warning banner clearly`() {
    composeTestRule.setContent {
      DarkMaskAdminTheme {
        DashboardScreen(
            storeName = "Infotech Success App Store",
            adminEmail = "owner@darkmask.ai",
            metrics = DashboardMetrics(totalApps = 1, publishedApps = 1),
            recentChanges = emptyList(),
            syncError = null,
            recentChangesError = "Permission denied on /recentChanges for UID N5ey5hz8abSKpLmhqGWFAeTwika2",
            isWideScreen = false,
            onRetrySync = {},
            onNavigate = {},
            onNewApp = {}
        )
      }
    }
    composeTestRule.onNodeWithTag("dashboard_screen").performScrollToNode(hasTestTag("recent_changes_error_card"))
    composeTestRule.onNodeWithTag("recent_changes_error_card").assertIsDisplayed()
    composeTestRule.onNodeWithText("/recentChanges Sync Warning").assertIsDisplayed()
  }
}

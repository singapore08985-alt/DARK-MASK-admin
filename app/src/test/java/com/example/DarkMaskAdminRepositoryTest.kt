package com.example

import com.darkmask.core.DarkMaskConstants
import com.darkmask.core.StoreApp
import com.darkmask.core.StoreCategory
import com.darkmask.core.StoreSettings
import com.darkmask.core.StoreStatus
import com.darkmask.core.StoreValidators
import com.darkmask.core.SubscriptionPlan
import com.example.data.AdminAuthClient
import com.example.data.AdminDatabaseClient
import com.example.data.AdminDatabaseSnapshot
import com.example.data.AdminRepository
import com.example.data.AuthResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private class FakeAuthClient : AdminAuthClient {
  override var isConfigured: Boolean = true
  var uid: String? = null
  var email: String? = null
  var signOutCalled: Int = 0

  override fun currentUserUid(): String? = uid
  override fun currentUserEmail(): String? = email

  override suspend fun signInWithEmailPassword(email: String, password: String): AuthResult {
    return if (email == "owner@darkmask.ai") {
      uid = DarkMaskConstants.AUTHORIZED_ADMIN_UID
      this.email = email
      AuthResult.Authorized(uid!!, email)
    } else {
      uid = null
      this.email = null
      signOutCalled++
      AuthResult.AccessDenied(email, "unauthorized_uid_999")
    }
  }

  override fun signOut() {
    uid = null
    email = null
    signOutCalled++
  }
}

private class FakeDatabaseClient : AdminDatabaseClient {
  override val isConfigured: Boolean = true
  val appliedUpdates = mutableListOf<Map<String, Any?>>()
  val snapshotFlow = MutableStateFlow(AdminDatabaseSnapshot())
  var failWithPermissionDenied = false

  override fun observeSnapshot(): Flow<Result<AdminDatabaseSnapshot>> =
      snapshotFlow.map { Result.success(it) }

  override suspend fun applyMultiPathUpdate(updates: Map<String, Any?>): Result<Unit> {
    if (failWithPermissionDenied) {
      return Result.failure(IllegalStateException("Permission denied by Firebase Security Rules."))
    }
    appliedUpdates.add(updates)
    return Result.success(Unit)
  }
}

class DarkMaskAdminRepositoryTest {

  private fun createRepo(): Triple<AdminRepository, FakeAuthClient, FakeDatabaseClient> {
    val auth = FakeAuthClient()
    val db = FakeDatabaseClient()
    val repo = AdminRepository(auth, db) { 1_700_000_000_000L }
    return Triple(repo, auth, db)
  }

  @Test
  fun `authorized admin login succeeds`() = runTest {
    val (repo, auth, _) = createRepo()
    val result = repo.signIn("owner@darkmask.ai", "securepass")
    assertTrue(result is AuthResult.Authorized)
    assertEquals(DarkMaskConstants.AUTHORIZED_ADMIN_UID, auth.uid)
  }

  @Test
  fun `unauthorized login is rejected and signed out`() = runTest {
    val (repo, auth, _) = createRepo()
    val result = repo.signIn("intruder@example.com", "password")
    assertTrue(result is AuthResult.AccessDenied)
    assertNull(auth.uid)
    assertTrue(auth.signOutCalled >= 1)
  }

  @Test
  fun `category creation edit and delete write strictly to categories path`() = runTest {
    val (repo, auth, db) = createRepo()
    auth.uid = DarkMaskConstants.AUTHORIZED_ADMIN_UID

    val created = repo.saveCategory(StoreCategory(name = "AI Tools", icon = "ai", enabled = true))
    assertTrue(created.isSuccess)
    val cat = created.getOrThrow()
    assertTrue(db.appliedUpdates.last().containsKey("categories/${cat.id}"))

    val deleted = repo.deleteCategory(cat)
    assertTrue(deleted.isSuccess)
    assertNull(db.appliedUpdates.last()["categories/${cat.id}"])
  }

  @Test
  fun `save draft keeps app isolated from published and featured nodes`() = runTest {
    val (repo, auth, db) = createRepo()
    auth.uid = DarkMaskConstants.AUTHORIZED_ADMIN_UID

    val app = StoreApp(
        id = "mask_vpn",
        name = "Mask VPN",
        version = "1.0.0",
        category = "Security"
    )
    val res = repo.saveDraftApp(app)
    assertTrue(res.isSuccess)
    val update = db.appliedUpdates.last()
    assertNotNull(update["draftApps/mask_vpn"])
    assertTrue(update.containsKey("publishedApps/mask_vpn") && update["publishedApps/mask_vpn"] == null)
    assertTrue(update.containsKey("featuredApps/mask_vpn") && update["featuredApps/mask_vpn"] == null)
  }

  @Test
  fun `publish app moves draft to published and updates featured node`() = runTest {
    val (repo, auth, db) = createRepo()
    auth.uid = DarkMaskConstants.AUTHORIZED_ADMIN_UID

    val app = StoreApp(
        id = "mask_ai_pro",
        name = "Mask AI Pro",
        version = "2.0.0",
        category = "AI",
        apkDownloadUrl = "https://cdn.darkmask.ai/releases/mask-ai-pro.apk",
        featured = true
    )
    val res = repo.publishApp(app)
    assertTrue(res.isSuccess)
    val update = db.appliedUpdates.last()
    assertNotNull(update["publishedApps/mask_ai_pro"])
    assertNotNull(update["featuredApps/mask_ai_pro"])
    assertTrue(update.containsKey("draftApps/mask_ai_pro") && update["draftApps/mask_ai_pro"] == null)
  }

  @Test
  fun `publish fails on invalid non-https apk download url`() = runTest {
    val (repo, auth, _) = createRepo()
    auth.uid = DarkMaskConstants.AUTHORIZED_ADMIN_UID

    val badApp = StoreApp(
        id = "bad_app",
        name = "Bad App",
        version = "1.0.0",
        category = "Tools",
        apkDownloadUrl = "http://insecure.example.com/app.apk"
    )
    val res = repo.publishApp(badApp)
    assertTrue(res.isFailure)
  }

  @Test
  fun `cannot feature an unpublished draft app`() = runTest {
    val (repo, auth, _) = createRepo()
    auth.uid = DarkMaskConstants.AUTHORIZED_ADMIN_UID

    val draft = StoreApp(id = "draft_1", name = "Draft App", version = "1.0", category = "Tools", publishStatus = "draft")
    assertTrue(repo.toggleFeatured(draft, true).isFailure)
  }

  @Test
  fun `edit price supports INR discounts and 1 7 30 custom duration plans`() = runTest {
    val (repo, auth, db) = createRepo()
    auth.uid = DarkMaskConstants.AUTHORIZED_ADMIN_UID

    val liveApp = StoreApp(
        id = "pro_suite",
        name = "Pro Suite",
        version = "3.0.0",
        category = "Productivity",
        apkDownloadUrl = "https://cdn.darkmask.ai/pro-suite.apk",
        publishStatus = DarkMaskConstants.PUBLISH_STATUS_PUBLISHED,
        featured = true
    )
    val plans = StoreValidators.presetPlans(day1Price = 19.0, day7Price = 99.0, day30Price = 299.0) +
        SubscriptionPlan("plan_90d", "90 Days VIP", 90, 799.0, 599.0, true)

    val result = repo.updatePricing(
        app = liveApp,
        isPaid = true,
        price = 499.0,
        discountPrice = 349.0,
        purchaseAvailable = true,
        plans = plans
    )
    assertTrue(result.isSuccess)
    val updated = result.getOrThrow()
    assertEquals("INR", updated.currency)
    assertEquals(349.0, updated.effectivePrice, 0.001)
    assertEquals(30, updated.discountPercent)
    assertEquals(4, updated.subscriptionPlans.size)
    assertEquals("₹349", StoreValidators.formatInr(updated.effectivePrice))
    assertNotNull(db.appliedUpdates.last()["publishedApps/pro_suite"])
    assertNotNull(db.appliedUpdates.last()["featuredApps/pro_suite"])
  }

  @Test
  fun `delete app removes entry from draft published and featured`() = runTest {
    val (repo, auth, db) = createRepo()
    auth.uid = DarkMaskConstants.AUTHORIZED_ADMIN_UID

    val app = StoreApp(id = "to_delete", name = "Old App", version = "1.0", category = "Tools")
    assertTrue(repo.deleteApp(app).isSuccess)
    val update = db.appliedUpdates.last()
    assertTrue(update.containsKey("draftApps/to_delete") && update["draftApps/to_delete"] == null)
    assertTrue(update.containsKey("publishedApps/to_delete") && update["publishedApps/to_delete"] == null)
    assertTrue(update.containsKey("featuredApps/to_delete") && update["featuredApps/to_delete"] == null)
  }

  @Test
  fun `unauthorized write attempts are blocked even before database call`() = runTest {
    val (repo, auth, db) = createRepo()
    auth.uid = "not_the_owner"
    val res = repo.saveCategory(StoreCategory(name = "Hack", icon = "apps", enabled = true))
    assertTrue(res.isFailure)
    assertTrue(db.appliedUpdates.isEmpty())
  }

  @Test
  fun `dashboard metrics and store status compute accurately`() {
    val snapshot = AdminDatabaseSnapshot(
        draftApps = listOf(StoreApp(id = "d1", name = "Draft 1")),
        publishedApps = listOf(
            StoreApp(id = "p1", name = "Pub 1", publishStatus = "published", featured = true),
            StoreApp(id = "p2", name = "Pub 2", publishStatus = "published", featured = false)
        ),
        categories = listOf(
            StoreCategory(id = "c1", name = "AI", enabled = true),
            StoreCategory(id = "c2", name = "Hidden", enabled = false)
        ),
        storeSettings = StoreSettings(maintenanceMode = true, storeOpen = true)
    )
    val metrics = AdminRepository.computeMetrics(snapshot)
    assertEquals(3, metrics.totalApps)
    assertEquals(2, metrics.publishedApps)
    assertEquals(1, metrics.draftApps)
    assertEquals(2, metrics.totalCategories)
    assertEquals(1, metrics.enabledCategories)
    assertEquals(1, metrics.featuredApps)
    assertEquals(StoreStatus.MAINTENANCE, metrics.storeStatus)
  }

  @Test
  fun `firebase database rules enforce owner uid writes and private drafts`() {
    val rulesFile = listOf(File("../database.rules.json"), File("database.rules.json"))
        .firstOrNull { it.exists() }
    assertNotNull("database.rules.json must exist at repository root", rulesFile)
    val raw = rulesFile!!.readText()
    assertTrue(raw.contains(DarkMaskConstants.AUTHORIZED_ADMIN_UID))
    assertTrue(raw.contains("\"draftApps\""))
    assertTrue(raw.contains("\"publishedApps\""))
    assertFalse("Root must never be publicly writable", raw.contains("\".write\": true"))
    val rootHeader = raw.lines().take(6).joinToString("\n")
    assertTrue("Root .read must be false", rootHeader.contains("\".read\": false"))
    assertTrue("Root .write must be false", rootHeader.contains("\".write\": false"))
    assertTrue(raw.contains("\"draftApps\": {\n      \".read\": \"auth != null && auth.uid === '${DarkMaskConstants.AUTHORIZED_ADMIN_UID}'\""))
  }

  @Test
  fun `apk url validator rejects dangerous schemes`() {
    assertTrue(StoreValidators.isValidRequiredHttpsUrl("https://cdn.example.com/app.apk"))
    assertFalse(StoreValidators.isValidRequiredHttpsUrl("http://cdn.example.com/app.apk"))
    assertFalse(StoreValidators.isValidRequiredHttpsUrl("javascript:alert(1)"))
    assertFalse(StoreValidators.isValidRequiredHttpsUrl("data:text/html,<script>"))
    assertFalse(StoreValidators.isValidRequiredHttpsUrl("file:///sdcard/app.apk"))
  }

  @Test
  fun `sksefa app publish price edit and public sync preserve existing live fields`() = runTest {
    val (repo, auth, db) = createRepo()
    auth.uid = DarkMaskConstants.AUTHORIZED_ADMIN_UID

    val sksefa = StoreApp(
        id = "app-mxuv5yos-tgn4e7",
        name = "Sksefa",
        logoUrl = "https://i.ibb.co/ymSW2w5C/file-00000000683c820baa440762e5eb2a59.png",
        description = "Welcome to Sksefa!",
        shortDescription = "Sksefa is a simple and easy-to-use Android utility app.",
        version = "1.0.0",
        category = "Tools",
        apkDownloadUrl = "https://www.mediafire.com/file/8lmvencb9g0ds1u/DARK-MYRAA-ANDROID-APK+(1)+(6).zip/file",
        developerName = "Infotech Success",
        featured = true,
        rating = 4.5,
        ratingCount = 1,
        screenshots = listOf("https://i.ibb.co/wXSgvRX/Screenshot-20261219-231905.jpg")
    )

    val pubRes = repo.publishApp(sksefa)
    assertTrue(pubRes.isSuccess)
    val publishedUpdate = db.appliedUpdates.last()
    val publishedPayload = publishedUpdate["publishedApps/app-mxuv5yos-tgn4e7"] as Map<*, *>
    assertEquals("Sksefa", publishedPayload["title"])
    assertEquals("Sksefa", publishedPayload["name"])
    assertEquals(true, publishedPayload["published"])
    assertEquals(DarkMaskConstants.AUTHORIZED_ADMIN_UID, publishedPayload["updatedByUid"])
    assertNotNull(publishedUpdate["featuredApps/app-mxuv5yos-tgn4e7"])

    val pricedRes = repo.updatePricing(
        app = pubRes.getOrThrow(),
        isPaid = true,
        price = 199.0,
        discountPrice = 99.0,
        purchaseAvailable = true,
        plans = StoreValidators.presetPlans(day1Price = 19.0, day7Price = 69.0, day30Price = 199.0)
    )
    assertTrue(pricedRes.isSuccess)
    val pricedUpdate = db.appliedUpdates.last()
    val syncedPayload = pricedUpdate["publishedApps/app-mxuv5yos-tgn4e7"] as Map<*, *>
    assertEquals(199.0, syncedPayload["price"])
    assertEquals(99.0, syncedPayload["discountPrice"])
    assertEquals("INR", syncedPayload["currency"])
    assertEquals("Infotech Success", syncedPayload["developerName"])
    assertNotNull(pricedUpdate["featuredApps/app-mxuv5yos-tgn4e7"])
  }
}

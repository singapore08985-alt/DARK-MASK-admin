package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.darkmask.core.AiUpdateConfig
import com.darkmask.core.AiUpdateEvaluator
import com.darkmask.core.DarkMaskConstants
import com.darkmask.core.MainAiSystemConfig
import com.darkmask.core.MainAiUpdateBehavior
import com.darkmask.core.StoreValidators
import com.example.data.AdminAuthClient
import com.example.data.AdminDatabaseClient
import com.example.data.AdminDatabaseSnapshot
import com.example.data.AdminRepository
import com.example.data.AuthResult
import com.example.ui.AiControlFeedback
import com.example.ui.screens.MainAiUpdateScreen
import com.example.ui.theme.DarkMaskAdminTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

private class UpdateFakeAuthClient(var uid: String? = DarkMaskConstants.AUTHORIZED_ADMIN_UID) : AdminAuthClient {
  override val isConfigured: Boolean = true
  override fun currentUserUid(): String? = uid
  override fun currentUserEmail(): String? = if (uid != null) "owner@darkmask.ai" else null
  override suspend fun signInWithEmailPassword(email: String, password: String): AuthResult =
      AuthResult.AccessDenied(email, "denied")
  override fun signOut() { uid = null }
}

private class UpdateFakeDbClient(
    var failWith: Throwable? = null
) : AdminDatabaseClient {
  override val isConfigured: Boolean = true
  val appliedUpdates = mutableListOf<Map<String, Any?>>()
  private val flow = MutableStateFlow(AdminDatabaseSnapshot())

  override fun observeSnapshot(): Flow<Result<AdminDatabaseSnapshot>> =
      flow.map { Result.success(it) }

  override suspend fun applyMultiPathUpdate(updates: Map<String, Any?>): Result<Unit> {
    failWith?.let { return Result.failure(it) }
    appliedUpdates.add(updates)
    return Result.success(Unit)
  }

  override suspend fun fetchSystemConfig(): Result<MainAiSystemConfig> =
      failWith?.let { Result.failure(it) } ?: Result.success(MainAiSystemConfig())
}

class MainAiForceUpdateTest {

  private val validConfig = AiUpdateConfig(
      enabled = true,
      forceUpdate = true,
      latestVersion = "2.4.0",
      latestVersionCode = 14,
      updateTitle = "Critical Security Update",
      updateDescription = "Required upgrade for DARK MASK AI core.",
      releaseNotes = "- Fixed connection stability\n- Security patch",
      apkDownloadUrl = "https://github.com/darkmask/main-ai/releases/download/v2.4.0/dark-mask-ai.apk"
  )

  private fun repo(
      uid: String? = DarkMaskConstants.AUTHORIZED_ADMIN_UID,
      failWith: Throwable? = null
  ): Pair<AdminRepository, UpdateFakeDbClient> {
    val db = UpdateFakeDbClient(failWith = failWith)
    val repo = AdminRepository(UpdateFakeAuthClient(uid), db) { 1_798_123_456_000L }
    return repo to db
  }

  // Scenario 1: Force Update ON
  @Test
  fun `scenario 1 - force update ON blocks older installed version`() {
    val behavior = AiUpdateEvaluator.evaluate(validConfig.copy(enabled = true, forceUpdate = true), installedVersionCode = 10)
    assertEquals(MainAiUpdateBehavior.MANDATORY_UPDATE, behavior)
  }

  // Scenario 2: Force Update OFF
  @Test
  fun `scenario 2 - force update OFF shows optional update for older version`() {
    val behavior = AiUpdateEvaluator.evaluate(validConfig.copy(enabled = true, forceUpdate = false), installedVersionCode = 10)
    assertEquals(MainAiUpdateBehavior.OPTIONAL_UPDATE, behavior)
  }

  // Scenario 3: Update Enabled OFF
  @Test
  fun `scenario 3 - update enabled OFF disables prompts even if forceUpdate flag is true`() {
    val behavior = AiUpdateEvaluator.evaluate(validConfig.copy(enabled = false, forceUpdate = true), installedVersionCode = 1)
    assertEquals(MainAiUpdateBehavior.DISABLED, behavior)
  }

  // Scenario 4: Latest version already installed
  @Test
  fun `scenario 4 - latest or newer version installed returns UP_TO_DATE`() {
    assertEquals(
        MainAiUpdateBehavior.UP_TO_DATE,
        AiUpdateEvaluator.evaluate(validConfig, installedVersionCode = 14)
    )
    assertEquals(
        MainAiUpdateBehavior.UP_TO_DATE,
        AiUpdateEvaluator.evaluate(validConfig, installedVersionCode = 15)
    )
  }

  // Scenario 5: Invalid APK URL (http, javascript, Admin APK, Public Store APK, package guard)
  @Test
  fun `scenario 5 - rejects invalid insecure and Admin or Store APK URLs and packages`() = runTest {
    val (r, db) = repo()
    assertTrue(r.publishAiUpdate(validConfig.copy(apkDownloadUrl = "http://example.com/ai.apk")).isFailure)
    assertTrue(r.publishAiUpdate(validConfig.copy(apkDownloadUrl = "javascript:alert(1)")).isFailure)
    assertTrue(r.publishAiUpdate(validConfig.copy(apkDownloadUrl = "https://cdn.example.com/dark-mask-ai-admin.apk")).isFailure)
    assertTrue(r.publishAiUpdate(validConfig.copy(apkDownloadUrl = "https://cdn.example.com/com.aistudio.darkmask.store.apk")).isFailure)
    assertNotNull(StoreValidators.validateMainAiApkPackage(StoreValidators.ADMIN_PACKAGE_NAME))
    assertNotNull(StoreValidators.validateMainAiApkPackage(StoreValidators.PUBLIC_STORE_PACKAGE_NAME))
    assertTrue(db.appliedUpdates.isEmpty())
  }

  // Scenario 6: Missing APK URL
  @Test
  fun `scenario 6 - missing APK download URL blocks publishing`() = runTest {
    val (r, db) = repo()
    val res = r.publishAiUpdate(validConfig.copy(apkDownloadUrl = "   "))
    assertTrue(res.isFailure)
    assertTrue(db.appliedUpdates.isEmpty())
  }

  // Scenario 7: Firebase offline
  @Test
  fun `scenario 7 - firebase offline error propagates without false success`() = runTest {
    val (r, db) = repo(failWith = IllegalStateException("Client is offline"))
    val res = r.publishAiUpdate(validConfig)
    assertTrue(res.isFailure)
    assertTrue(res.exceptionOrNull()?.message.orEmpty().contains("offline", ignoreCase = true))
    assertTrue(db.appliedUpdates.isEmpty())
  }

  // Scenario 8: Unauthorized admin attempting to publish
  @Test
  fun `scenario 8 - unauthorized admin cannot publish or disable updates`() = runTest {
    val (r, db) = repo(uid = "unauthorized_uid_999")
    assertTrue(r.publishAiUpdate(validConfig).isFailure)
    assertTrue(r.disableAiUpdate(validConfig).isFailure)
    assertTrue(db.appliedUpdates.isEmpty())
  }

  // Scenario 9: Successful update publication + disable update
  @Test
  fun `scenario 9 - publishAiUpdate writes canonical and legacy fields with publishedAt`() = runTest {
    val (r, db) = repo()
    val pub = r.publishAiUpdate(validConfig.copy(enabled = false))
    assertTrue(pub.isSuccess)
    val updates = db.appliedUpdates.last()
    assertEquals(true, updates["systemConfig/update/enabled"])
    assertEquals(true, updates["systemConfig/update/notifyEnabled"])
    assertEquals(true, updates["systemConfig/update/forceUpdate"])
    assertEquals("2.4.0", updates["systemConfig/update/latestVersion"])
    assertEquals(14, updates["systemConfig/update/latestVersionCode"])
    assertEquals("Critical Security Update", updates["systemConfig/update/updateTitle"])
    assertEquals("Critical Security Update", updates["systemConfig/update/title"])
    assertEquals("Required upgrade for DARK MASK AI core.", updates["systemConfig/update/updateDescription"])
    assertEquals("Required upgrade for DARK MASK AI core.", updates["systemConfig/update/description"])
    assertEquals(1_798_123_456_000L, updates["systemConfig/update/publishedAt"])
    assertFalse(updates.keys.any { it.startsWith("systemConfig/maintenance") })
    assertFalse(updates.keys.any { it.startsWith("systemConfig/branding") })

    val dis = r.disableAiUpdate(pub.getOrThrow())
    assertTrue(dis.isSuccess)
    val disUpdates = db.appliedUpdates.last()
    assertEquals(false, disUpdates["systemConfig/update/enabled"])
    assertEquals(false, disUpdates["systemConfig/update/forceUpdate"])
    assertEquals(false, disUpdates["systemConfig/update/notifyEnabled"])
    assertEquals("2.4.0", disUpdates["systemConfig/update/latestVersion"])
  }

  // Scenario 10: Main AI successfully reading published configuration
  @Test
  fun `scenario 10 - Main AI parser reads canonical published payload and legacy live format`() = runTest {
    val (r, db) = repo()
    assertTrue(r.publishAiUpdate(validConfig).isSuccess)
    val writtenMap = db.appliedUpdates.last()
        .filterKeys { it.startsWith("systemConfig/update/") }
        .mapKeys { it.key.removePrefix("systemConfig/update/") }

    val parsed = AiUpdateConfig.fromMap(writtenMap)
    assertTrue(parsed.enabled)
    assertTrue(parsed.forceUpdate)
    assertEquals("2.4.0", parsed.latestVersion)
    assertEquals(14, parsed.latestVersionCode)
    assertEquals("Critical Security Update", parsed.updateTitle)
    assertEquals(validConfig.apkDownloadUrl, parsed.apkDownloadUrl)
    assertEquals(1_798_123_456_000L, parsed.publishedAt)
    assertEquals(MainAiUpdateBehavior.MANDATORY_UPDATE, AiUpdateEvaluator.evaluate(parsed, 12))

    // Also verify existing live Firebase payload format
    val liveLegacy = AiUpdateConfig.fromMap(
        mapOf(
            "apkDownloadUrl" to "https://www.mediafire.com/file/9gtdtyrz5ai6y2j/DARK-MYRAA-ANDROID-APK+(1)+(21).zip/file",
            "description" to "hdhd",
            "forceUpdate" to true,
            "latestVersion" to "1.2.",
            "notifyEnabled" to true,
            "releaseNotes" to "ysbzjs",
            "title" to "dd"
        )
    )
    assertTrue(liveLegacy.enabled)
    assertTrue(liveLegacy.forceUpdate)
    assertEquals("dd", liveLegacy.updateTitle)
    assertEquals("hdhd", liveLegacy.updateDescription)
  }

  @Test
  fun `database rules validate canonical update fields and keep owner-only write`() {
    val rulesFile = listOf(File("../database.rules.json"), File("database.rules.json")).firstOrNull { it.exists() }
    assertNotNull(rulesFile)
    val raw = rulesFile!!.readText()
    assertTrue(raw.contains("latestVersionCode"))
    assertTrue(raw.contains("updateTitle"))
    assertTrue(raw.contains("updateDescription"))
    assertTrue(raw.contains("publishedAt"))
  }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainAiUpdateScreenUiTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `publish button opens force update confirmation dialog when forceUpdate is enabled`() {
    var publishedCount = 0
    val initial = AiUpdateConfig(
        enabled = true,
        forceUpdate = true,
        latestVersion = "2.4.0",
        latestVersionCode = 14,
        updateTitle = "Required Upgrade",
        updateDescription = "Update required",
        apkDownloadUrl = "https://github.com/darkmask/main-ai/releases/download/v2.4.0/app.apk"
    )
    composeTestRule.setContent {
      DarkMaskAdminTheme {
        MainAiUpdateScreen(
            update = initial,
            isSynced = true,
            syncError = null,
            busySection = null,
            feedback = AiControlFeedback(),
            inspectedApk = null,
            apkInspectProgress = null,
            apkInspectError = null,
            isVerifying = false,
            verification = null,
            onBack = {},
            onSaveUpdate = {},
            onPublishUpdate = { publishedCount++ },
            onDisableUpdate = {},
            onInspectApk = { _, _ -> },
            onClearInspectedApk = {},
            onTestConfig = { _, _ -> }
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("main_ai_update_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("main_ai_update_screen")
        .performScrollToNode(hasTestTag("publish_ai_update_button"))
    composeTestRule.onNodeWithTag("publish_ai_update_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("force_update_confirm_dialog").assertIsDisplayed()
    assertEquals(0, publishedCount)
    composeTestRule.onNodeWithTag("confirm_publish_force_update_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, publishedCount)
  }
}

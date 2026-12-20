package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.darkmask.core.AiBrandingConfig
import com.darkmask.core.AiMaintenanceConfig
import com.darkmask.core.AiUpdateConfig
import com.darkmask.core.DarkMaskConstants
import com.darkmask.core.MainAiSystemConfig
import com.example.data.AdminAuthClient
import com.example.data.AdminDatabaseClient
import com.example.data.AdminDatabaseSnapshot
import com.example.data.AdminRepository
import com.example.data.AuthResult
import com.example.ui.AiControlFeedback
import com.example.ui.screens.AiControlCenterScreen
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

private class AiFakeAuthClient(var uid: String? = null) : AdminAuthClient {
  override val isConfigured: Boolean = true
  override fun currentUserUid(): String? = uid
  override fun currentUserEmail(): String? = if (uid != null) "owner@darkmask.ai" else null
  override suspend fun signInWithEmailPassword(email: String, password: String): AuthResult =
      AuthResult.AccessDenied(email, "denied")
  override fun signOut() { uid = null }
}

private class AiFakeDatabaseClient : AdminDatabaseClient {
  override val isConfigured: Boolean = true
  val appliedUpdates = mutableListOf<Map<String, Any?>>()
  var remoteConfig = MainAiSystemConfig()
  private val flow = MutableStateFlow(AdminDatabaseSnapshot())

  override fun observeSnapshot(): Flow<Result<AdminDatabaseSnapshot>> =
      flow.map { Result.success(it) }

  override suspend fun applyMultiPathUpdate(updates: Map<String, Any?>): Result<Unit> {
    appliedUpdates.add(updates)
    return Result.success(Unit)
  }

  override suspend fun fetchSystemConfig(): Result<MainAiSystemConfig> =
      Result.success(remoteConfig)
}

class MainAiControlCenterTest {

  private fun createRepo(uid: String? = DarkMaskConstants.AUTHORIZED_ADMIN_UID): Triple<AdminRepository, AiFakeAuthClient, AiFakeDatabaseClient> {
    val auth = AiFakeAuthClient(uid)
    val db = AiFakeDatabaseClient()
    return Triple(AdminRepository(auth, db) { 1_798_000_000_000L }, auth, db)
  }

  @Test
  fun `maintenance update writes targeted systemConfig maintenance fields without touching sibling nodes`() = runTest {
    val (repo, _, db) = createRepo()
    val res = repo.saveAiMaintenance(
        AiMaintenanceConfig(
            enabled = true,
            title = "Core AI Upgrade",
            description = "Upgrading model routing servers.",
            estimatedReopenAt = "20 Dec, 6:00 PM IST",
            statusLabel = "Under Maintenance"
        )
    )
    assertTrue(res.isSuccess)
    val update = db.appliedUpdates.last()
    assertEquals(true, update["systemConfig/maintenance/enabled"])
    assertEquals("Core AI Upgrade", update["systemConfig/maintenance/title"])
    assertEquals("Upgrading model routing servers.", update["systemConfig/maintenance/description"])
    assertEquals("20 Dec, 6:00 PM IST", update["systemConfig/maintenance/estimatedReopenAt"])
    assertEquals("Under Maintenance", update["systemConfig/maintenance/statusLabel"])
    assertEquals(DarkMaskConstants.AUTHORIZED_ADMIN_UID, update["systemConfig/maintenance/updatedByUid"])
    // Must NEVER overwrite branding, update, or root systemConfig
    assertFalse(update.containsKey("systemConfig"))
    assertFalse(update.keys.any { it.startsWith("systemConfig/branding") })
    assertFalse(update.keys.any { it.startsWith("systemConfig/update") })
  }

  @Test
  fun `branding update enforces https urls and writes targeted branding paths`() = runTest {
    val (repo, _, db) = createRepo()
    val bad = repo.saveAiBranding(
        AiBrandingConfig(appName = "DARK MASK AI", logoUrl = "http://insecure.example.com/logo.png")
    )
    assertTrue(bad.isFailure)
    assertTrue(db.appliedUpdates.isEmpty())

    val good = repo.saveAiBranding(
        AiBrandingConfig(
            appName = "DARK MASK AI Pro",
            tagline = "Next-Gen Cyber AI",
            logoUrl = "https://cdn.example.com/logo.png",
            iconUrl = "https://cdn.example.com/icon.png"
        )
    )
    assertTrue(good.isSuccess)
    val update = db.appliedUpdates.last()
    assertEquals("DARK MASK AI Pro", update["systemConfig/branding/appName"])
    assertEquals("Next-Gen Cyber AI", update["systemConfig/branding/tagline"])
    assertEquals("https://cdn.example.com/logo.png", update["systemConfig/branding/logoUrl"])
    assertEquals("https://cdn.example.com/icon.png", update["systemConfig/branding/iconUrl"])
    assertFalse(update.keys.any { it.startsWith("systemConfig/maintenance") })
  }

  @Test
  fun `update manager requires https apk url when notify or force update enabled`() = runTest {
    val (repo, _, db) = createRepo()
    val invalid = repo.saveAiUpdate(
        AiUpdateConfig(
            enabled = true,
            forceUpdate = true,
            latestVersion = "2.5.0",
            latestVersionCode = 12,
            updateTitle = "Major Update",
            apkDownloadUrl = "javascript:alert(1)"
        )
    )
    assertTrue(invalid.isFailure)
    assertTrue(db.appliedUpdates.isEmpty())

    val valid = repo.saveAiUpdate(
        AiUpdateConfig(
            enabled = true,
            forceUpdate = true,
            latestVersion = "2.5.0",
            latestVersionCode = 12,
            updateTitle = "Major Update",
            updateDescription = "Performance boost",
            releaseNotes = "- Faster responses\n- Bug fixes",
            apkDownloadUrl = "https://cdn.example.com/darkmask-2.5.0.apk"
        )
    )
    assertTrue(valid.isSuccess)
    val update = db.appliedUpdates.last()
    assertEquals("2.5.0", update["systemConfig/update/latestVersion"])
    assertEquals(12, update["systemConfig/update/latestVersionCode"])
    assertEquals(true, update["systemConfig/update/enabled"])
    assertEquals(true, update["systemConfig/update/notifyEnabled"])
    assertEquals(true, update["systemConfig/update/forceUpdate"])
    assertEquals("https://cdn.example.com/darkmask-2.5.0.apk", update["systemConfig/update/apkDownloadUrl"])
  }

  @Test
  fun `unauthorized uid cannot modify or refresh systemConfig`() = runTest {
    val (repo, _, db) = createRepo(uid = "intruder_uid_123")
    assertTrue(repo.saveAiMaintenance(AiMaintenanceConfig(enabled = true, description = "hack")).isFailure)
    assertTrue(repo.saveAiBranding(AiBrandingConfig(appName = "Hacked")).isFailure)
    assertTrue(repo.saveAiUpdate(AiUpdateConfig(latestVersion = "9.9.9")).isFailure)
    assertTrue(repo.refreshSystemConfig().isFailure)
    assertTrue(db.appliedUpdates.isEmpty())
  }

  @Test
  fun `main ai systemConfig parser supports alternate live keys cleanly`() {
    val parsed = MainAiSystemConfig.fromMap(
        mapOf(
            "maintenance" to mapOf(
                "enabled" to true,
                "title" to "Downtime",
                "description" to "Back soon",
                "estimatedReopenAt" to 1798003600000L,
                "statusLabel" to "Maintenance"
            ),
            "branding" to mapOf(
                "name" to "DARK MASK AI",
                "subtitle" to "Live Tagline",
                "logoUrl" to "https://cdn.example.com/logo.png"
            ),
            "update" to mapOf(
                "version" to "3.0.0",
                "updateTitle" to "New Release",
                "downloadUrl" to "https://cdn.example.com/app.apk",
                "notificationsEnabled" to true,
                "forceUpdate" to false
            )
        )
    )
    assertTrue(parsed.maintenance.enabled)
    assertEquals("1798003600000", parsed.maintenance.estimatedReopenAt)
    assertEquals("DARK MASK AI", parsed.branding.appName)
    assertEquals("Live Tagline", parsed.branding.tagline)
    assertEquals("3.0.0", parsed.update.latestVersion)
    assertEquals("New Release", parsed.update.title)
    assertEquals("https://cdn.example.com/app.apk", parsed.update.apkDownloadUrl)
    assertTrue(parsed.update.notifyEnabled)
    assertFalse(parsed.update.forceUpdate)
  }

  @Test
  fun `database rules protect systemConfig with owner-only write and preserve root lockdown`() {
    val rulesFile = listOf(File("../database.rules.json"), File("database.rules.json"))
        .firstOrNull { it.exists() }
    assertNotNull(rulesFile)
    val raw = rulesFile!!.readText()
    assertTrue(raw.contains("\"systemConfig\""))
    assertTrue(raw.contains("\"maintenance\""))
    assertTrue(raw.contains("\"branding\""))
    assertTrue(raw.contains("\"update\""))
    val rootHeader = raw.lines().take(6).joinToString("\n")
    assertTrue(rootHeader.contains("\".read\": false"))
    assertTrue(rootHeader.contains("\".write\": false"))
    val sysIdx = raw.indexOf("\"systemConfig\"")
    val sysBlock = raw.substring(sysIdx)
    assertTrue(sysBlock.contains("\".write\": \"auth != null && auth.uid === '${DarkMaskConstants.AUTHORIZED_ADMIN_UID}'\""))
  }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainAiControlCenterUiTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `enabling full ai maintenance switch shows confirmation dialog before saving`() {
    var savedCount = 0
    composeTestRule.setContent {
      DarkMaskAdminTheme {
        AiControlCenterScreen(
            systemConfig = MainAiSystemConfig(),
            isSynced = true,
            syncError = null,
            busySection = null,
            feedback = AiControlFeedback(),
            onRefresh = {},
            onSaveMaintenance = { savedCount++ },
            onSaveBranding = {},
            onOpenUpdateManager = {}
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("ai_control_center_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("ai_maintenance_switch").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("maintenance_confirm_dialog").assertIsDisplayed()
    assertEquals("Must NOT write maintenance before user confirms!", 0, savedCount)
    composeTestRule.onNodeWithTag("confirm_enable_maintenance_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, savedCount)
  }
}

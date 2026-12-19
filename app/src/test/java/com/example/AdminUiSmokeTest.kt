package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import com.example.ui.AdminSessionState
import com.example.ui.screens.AdminAuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.data.DashboardMetrics
import com.example.ui.theme.DarkMaskAdminTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdminUiSmokeTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `login screen renders email password and sign in controls`() {
    composeTestRule.setContent {
      DarkMaskAdminTheme {
        AdminAuthScreen(
            session = AdminSessionState.SignedOut,
            isFirebaseConfigured = true,
            authError = null,
            onSignIn = { _, _ -> },
            onDismissAccessDenied = {}
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_email_input").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_password_input").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("login_button").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `access denied screen displays rejection state`() {
    composeTestRule.setContent {
      DarkMaskAdminTheme {
        AdminAuthScreen(
            session = AdminSessionState.AccessDenied("intruder@example.com", "bad_uid"),
            isFirebaseConfigured = true,
            authError = null,
            onSignIn = { _, _ -> },
            onDismissAccessDenied = {}
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("access_denied_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("access_denied_back_button").assertIsDisplayed()
  }

  @Test
  fun `dashboard screen renders metrics and quick actions`() {
    composeTestRule.setContent {
      DarkMaskAdminTheme {
        DashboardScreen(
            storeName = "Infotech Success App Store",
            adminEmail = "owner@darkmask.ai",
            metrics = DashboardMetrics(
                totalApps = 5,
                publishedApps = 3,
                draftApps = 2,
                totalCategories = 4,
                enabledCategories = 3,
                featuredApps = 1
            ),
            recentChanges = emptyList(),
            syncError = null,
            isWideScreen = false,
            onRetrySync = {},
            onNavigate = {},
            onNewApp = {}
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("dashboard_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dashboard_refresh_button").assertIsDisplayed()
  }
}

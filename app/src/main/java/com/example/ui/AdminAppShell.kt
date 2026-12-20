package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CurrencyRupee
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.darkmask.core.StoreValidators
import com.example.notifications.PaymentNotificationHelper
import com.example.ui.theme.AmberGlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darkmask.core.StoreApp
import com.example.R
import com.example.ui.components.CyberAtmosphereBackground
import com.example.ui.screens.AdminAuthScreen
import com.example.ui.screens.AiControlCenterScreen
import com.example.ui.screens.AppEditorBottomSheet
import com.example.ui.screens.AppsScreen
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.DashboardScreen
import com.darkmask.core.PaymentStatus
import com.example.ui.screens.MainAiUpdateScreen
import com.example.ui.screens.PaymentManagementScreen
import com.example.ui.screens.PricingScreen
import com.example.ui.screens.StoreSettingsScreen
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GlassCardElevated
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun DarkMaskAdminApp(viewModel: AdminViewModel) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()

  when (val session = state.session) {
    is AdminSessionState.Authorized -> {
      AuthorizedAdminShell(
          state = state,
          adminEmail = session.email,
          viewModel = viewModel
      )
    }
    else -> {
      AdminAuthScreen(
          session = session,
          isFirebaseConfigured = state.isFirebaseConfigured,
          firebaseConfigError = state.firebaseConfigError,
          authError = state.authError,
          onSignIn = viewModel::signIn,
          onDismissAccessDenied = viewModel::dismissAccessDenied
      )
    }
  }
}

@Composable
private fun AuthorizedAdminShell(
    state: AdminUiState,
    adminEmail: String,
    viewModel: AdminViewModel
) {
  val snackbarHostState = remember { SnackbarHostState() }
  val context = LocalContext.current
  var showAppEditor by remember { mutableStateOf(false) }
  var appBeingEdited by remember { mutableStateOf<StoreApp?>(null) }

  val notifPermLauncher = rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestPermission()
  ) { /* Optional system notification permission handled gracefully */ }

  LaunchedEffect(Unit) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted = ContextCompat.checkSelfPermission(
          context,
          Manifest.permission.POST_NOTIFICATIONS
      ) == PackageManager.PERMISSION_GRANTED
      if (!granted) {
        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    }
  }

  LaunchedEffect(state.newPaymentAlert?.id) {
    val alert = state.newPaymentAlert ?: return@LaunchedEffect
    PaymentNotificationHelper.notifyNewPaymentRequest(context, alert)
  }

  LaunchedEffect(state.snackbarMessage) {
    val msg = state.snackbarMessage
    if (!msg.isNullOrBlank()) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearSnackbar()
    }
  }

  val allApps = remember(state.snapshot.publishedApps, state.snapshot.draftApps) {
    (state.snapshot.draftApps + state.snapshot.publishedApps)
        .associateBy { it.id }
        .values
        .sortedByDescending { it.updatedAt }
  }
  val pendingPaymentsCount = remember(state.snapshot.paymentRequests) {
    state.snapshot.paymentRequests.count { it.effectiveStatus() == PaymentStatus.PENDING }
  }

  CyberAtmosphereBackground {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val isWide = maxWidth >= 600.dp

      Scaffold(
          containerColor = Color.Transparent,
          contentWindowInsets = WindowInsets.safeDrawing,
          snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
              Snackbar(
                  snackbarData = data,
                  containerColor = GlassCardElevated,
                  contentColor = TextPrimary,
                  shape = RoundedCornerShape(14.dp)
              )
            }
          },
          floatingActionButton = {
            if (state.activeTab == AdminDestination.DASHBOARD || state.activeTab == AdminDestination.APPS) {
              FloatingActionButton(
                  onClick = {
                    viewModel.clearAppEditorError()
                    appBeingEdited = null
                    showAppEditor = true
                  },
                  containerColor = NeonPurple,
                  contentColor = TextPrimary,
                  modifier = Modifier.testTag("fab_add_app")
              ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add new app")
              }
            }
          },
          bottomBar = {
            if (!isWide) {
              val compactTabs = listOf(
                  AdminDestination.DASHBOARD,
                  AdminDestination.AI_CONTROL,
                  AdminDestination.APPS,
                  AdminDestination.PRICING,
                  AdminDestination.STORE
              )
              NavigationBar(
                  containerColor = ObsidianSurface.copy(alpha = 0.94f),
                  tonalElevation = 0.dp
              ) {
                compactTabs.forEach { dest ->
                  val selected = state.activeTab == dest ||
                      (dest == AdminDestination.STORE && state.activeTab == AdminDestination.CATEGORIES)
                  NavigationBarItem(
                      selected = selected,
                      onClick = { viewModel.selectTab(dest) },
                      icon = {
                        Icon(
                            imageVector = dest.icon(selected),
                            contentDescription = dest.label
                        )
                      },
                      label = {
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                      },
                      colors = NavigationBarItemDefaults.colors(
                          selectedIconColor = ElectricBlue,
                          selectedTextColor = TextPrimary,
                          indicatorColor = NeonPurple.copy(alpha = 0.25f),
                          unselectedIconColor = TextMuted,
                          unselectedTextColor = TextMuted
                      ),
                      modifier = Modifier.testTag("nav_${dest.route}")
                  )
                }
              }
            }
          }
      ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
          if (isWide) {
            NavigationRail(
                containerColor = ObsidianSurface.copy(alpha = 0.9f),
                modifier = Modifier
                    .fillMaxHeight()
                    .border(1.dp, GlassBorderSubtle.copy(alpha = 0.4f))
            ) {
              Spacer(Modifier.weight(0.2f))
              AdminDestination.entries.forEach { dest ->
                val selected = state.activeTab == dest
                NavigationRailItem(
                    selected = selected,
                    onClick = { viewModel.selectTab(dest) },
                    icon = { Icon(dest.icon(selected), contentDescription = dest.label) },
                    label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = ElectricBlue,
                        selectedTextColor = TextPrimary,
                        indicatorColor = NeonPurple.copy(alpha = 0.25f),
                        unselectedIconColor = TextMuted,
                        unselectedTextColor = TextMuted
                    )
                )
              }
              Spacer(Modifier.weight(1f))
            }
          }

          Column(modifier = Modifier.fillMaxSize()) {
            // Top Brand Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSurface.copy(alpha = 0.7f))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Brush.linearGradient(listOf(NeonPurple, ElectricBlue)))
                )
                Spacer(Modifier.width(10.dp))
                Column {
                  Text(
                      text = stringResource(R.string.admin_brand_title),
                      style = MaterialTheme.typography.titleMedium,
                      color = TextPrimary
                  )
                  Text(
                      text = state.activeTab.label.uppercase(),
                      style = MaterialTheme.typography.labelSmall,
                      color = ElectricBlueSoft
                  )
                }
              }

              Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = viewModel::openPaymentRequests,
                    modifier = Modifier.testTag("topbar_payment_requests_button")
                ) {
                  BadgedBox(
                      badge = {
                        if (state.unreadPaymentRequestsCount > 0) {
                          Badge(
                              containerColor = AmberGlow,
                              contentColor = ObsidianSurface,
                              modifier = Modifier.testTag("topbar_payment_unread_badge")
                          ) {
                            Text(
                                text = if (state.unreadPaymentRequestsCount > 99) "99+" else state.unreadPaymentRequestsCount.toString(),
                                style = MaterialTheme.typography.labelSmall
                            )
                          }
                        }
                      }
                  ) {
                    Icon(
                        imageVector = Icons.Rounded.ReceiptLong,
                        contentDescription = "Payment Requests",
                        tint = if (state.unreadPaymentRequestsCount > 0) AmberGlow else ElectricBlueSoft
                    )
                  }
                }
                IconButton(
                    onClick = viewModel::signOut,
                    modifier = Modifier.testTag("sign_out_button")
                ) {
                  Icon(
                      imageVector = Icons.AutoMirrored.Rounded.Logout,
                      contentDescription = stringResource(R.string.sign_out_button),
                      tint = TextSecondary
                  )
                }
              }
            }

            state.newPaymentAlert?.let { alert ->
              Row(
                  modifier = Modifier
                      .fillMaxWidth()
                      .background(AmberGlow.copy(alpha = 0.16f))
                      .border(0.5.dp, AmberGlow.copy(alpha = 0.45f))
                      .padding(horizontal = 14.dp, vertical = 6.dp)
                      .testTag("new_payment_alert_banner"),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                  Icon(
                      imageVector = Icons.Rounded.NotificationsActive,
                      contentDescription = null,
                      tint = AmberGlow,
                      modifier = Modifier.size(18.dp)
                  )
                  Text(
                      text = "New payment: ${alert.appName.ifBlank { alert.appId }} • ${StoreValidators.formatInr(alert.amountInr)}",
                      style = MaterialTheme.typography.labelLarge,
                      color = TextPrimary,
                      maxLines = 1
                  )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                  TextButton(onClick = viewModel::openPaymentRequests) {
                    Text("View", color = AmberGlow)
                  }
                  TextButton(onClick = viewModel::dismissNewPaymentAlert) {
                    Text("Hide", color = TextSecondary)
                  }
                }
              }
            }

            if (state.isBusy || state.isLoadingData) {
              LinearProgressIndicator(
                  modifier = Modifier.fillMaxWidth(),
                  color = ElectricBlue,
                  trackColor = ObsidianSurface
              )
            }

            AnimatedContent(
                targetState = state.activeTab,
                label = "admin_tab_switch",
                modifier = Modifier.weight(1f)
            ) { tab ->
              when (tab) {
                AdminDestination.DASHBOARD -> DashboardScreen(
                    storeName = state.snapshot.storeSettings.storeName,
                    adminEmail = adminEmail,
                    metrics = state.metrics,
                    recentChanges = state.snapshot.recentChanges,
                    recentChangesError = state.snapshot.recentChangesError,
                    syncError = state.syncError ?: state.snapshot.protectedDownloadsError,
                    aiMaintenanceEnabled = state.snapshot.systemConfig.maintenance.enabled,
                    aiConfigSynced = state.snapshot.systemConfigSynced,
                    pendingPaymentsCount = pendingPaymentsCount,
                    unreadPaymentsCount = state.unreadPaymentRequestsCount,
                    isWideScreen = isWide,
                    onRetrySync = viewModel::retrySync,
                    onNavigate = viewModel::selectTab,
                    onOpenPaymentRequests = viewModel::openPaymentRequests,
                    onNewApp = {
                      viewModel.clearAppEditorError()
                      appBeingEdited = null
                      showAppEditor = true
                    }
                )
                AdminDestination.AI_CONTROL -> {
                  if (state.showUpdateManager) {
                    MainAiUpdateScreen(
                        update = state.snapshot.systemConfig.update,
                        isSynced = state.snapshot.systemConfigSynced,
                        syncError = state.snapshot.systemConfigError,
                        busySection = state.busyAiSection,
                        feedback = state.aiFeedback,
                        inspectedApk = state.inspectedApk,
                        apkInspectProgress = state.apkInspectProgress,
                        apkInspectError = state.apkInspectError,
                        isVerifying = state.isVerifyingUpdate,
                        verification = state.updateVerification,
                        onBack = viewModel::closeUpdateManager,
                        onSaveUpdate = viewModel::saveAiUpdate,
                        onPublishUpdate = viewModel::publishAiUpdate,
                        onDisableUpdate = viewModel::disableAiUpdate,
                        onInspectApk = viewModel::inspectMainAiApk,
                        onClearInspectedApk = viewModel::clearInspectedApk,
                        onTestConfig = viewModel::verifyAiUpdateConfig
                    )
                  } else {
                    AiControlCenterScreen(
                        systemConfig = state.snapshot.systemConfig,
                        isSynced = state.snapshot.systemConfigSynced,
                        syncError = state.snapshot.systemConfigError,
                        busySection = state.busyAiSection,
                        feedback = state.aiFeedback,
                        onRefresh = viewModel::refreshSystemConfig,
                        onSaveMaintenance = viewModel::saveAiMaintenance,
                        onSaveBranding = viewModel::saveAiBranding,
                        onOpenUpdateManager = viewModel::openUpdateManager
                    )
                  }
                }
                AdminDestination.APPS -> AppsScreen(
                    publishedApps = state.snapshot.publishedApps,
                    draftApps = state.snapshot.draftApps,
                    categories = state.snapshot.categories,
                    protectedDownloadsError = state.snapshot.protectedDownloadsError,
                    onEditApp = { app ->
                      viewModel.clearAppEditorError()
                      val hydrated = if (app.isPaid && app.apkDownloadUrl.isBlank()) {
                        val protectedUrl = state.snapshot.protectedDownloadUrls[app.id].orEmpty()
                        if (protectedUrl.isNotBlank()) app.copy(apkDownloadUrl = protectedUrl, hasProtectedDownload = true) else app
                      } else app
                      appBeingEdited = hydrated
                      showAppEditor = true
                    },
                    onCreateApp = {
                      viewModel.clearAppEditorError()
                      appBeingEdited = null
                      showAppEditor = true
                    },
                    onPublish = { viewModel.publishApp(it) },
                    onUnpublish = viewModel::unpublishApp,
                    onToggleFeatured = viewModel::toggleFeatured,
                    onToggleDownloads = viewModel::toggleDownloads,
                    onDelete = viewModel::deleteApp
                )
                AdminDestination.PRICING -> PricingScreen(
                    apps = allApps,
                    isSaving = state.isBusy,
                    externalError = state.pricingEditorError,
                    onClearError = viewModel::clearPricingEditorError,
                    onUpdatePricing = { app, isPaid, price, discount, available, plans, onDone ->
                      viewModel.updatePricing(app, isPaid, price, discount, available, plans, onDone)
                    }
                )
                AdminDestination.CATEGORIES -> CategoriesScreen(
                    categories = state.snapshot.categories,
                    onSaveCategory = { viewModel.saveCategory(it) },
                    onToggleCategory = viewModel::toggleCategory,
                    onDeleteCategory = viewModel::deleteCategory
                )
                AdminDestination.STORE -> {
                  if (state.showPaymentManager) {
                    PaymentManagementScreen(
                        settings = state.snapshot.paymentSettings,
                        requests = state.snapshot.paymentRequests,
                        onBack = viewModel::closePaymentManager,
                        onSaveSettings = viewModel::savePaymentSettings,
                        onApproveRequest = viewModel::approvePayment,
                        onRejectRequest = viewModel::rejectPayment,
                        onRevokeAccess = viewModel::revokeAccess,
                        initialTab = state.paymentManagerInitialTab,
                        syncError = state.snapshot.paymentRequestsError,
                        isSynced = state.snapshot.paymentRequestsSynced,
                        onTabSelected = { tab ->
                          if (tab == 1) viewModel.markPaymentRequestsRead()
                        }
                    )
                  } else {
                    StoreSettingsScreen(
                        settings = state.snapshot.storeSettings,
                        publishedApps = state.snapshot.publishedApps,
                        onSaveSettings = viewModel::saveStoreSettings,
                        onToggleFeatured = viewModel::toggleFeatured,
                        onOpenCategories = { viewModel.selectTab(AdminDestination.CATEGORIES) },
                        paymentEnabled = state.snapshot.paymentSettings.enabled,
                        paymentUpiId = state.snapshot.paymentSettings.upiId,
                        pendingPaymentsCount = pendingPaymentsCount,
                        onOpenPayments = { viewModel.openPaymentManager(0) }
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showAppEditor) {
    val activeProtectedUrl = appBeingEdited?.id?.let { state.snapshot.protectedDownloadUrls[it] }.orEmpty()
    AppEditorBottomSheet(
        initialApp = appBeingEdited,
        categories = state.snapshot.categories,
        protectedDownloadUrl = activeProtectedUrl,
        isSaving = state.isBusy,
        externalError = state.appEditorError,
        onClearExternalError = viewModel::clearAppEditorError,
        onSaveProtectedUrl = { appId, url, isPublished, onSaved ->
          viewModel.saveProtectedDownloadUrl(appId, url, isPublished, onSaved)
        },
        onDismiss = {
          viewModel.clearAppEditorError()
          showAppEditor = false
        },
        onSaveDraft = { app ->
          viewModel.saveDraftApp(app) { showAppEditor = false }
        },
        onPublish = { app ->
          viewModel.publishApp(app) { showAppEditor = false }
        }
    )
  }
}

private fun AdminDestination.icon(selected: Boolean): ImageVector = when (this) {
  AdminDestination.DASHBOARD -> if (selected) Icons.Rounded.Dashboard else Icons.Outlined.Dashboard
  AdminDestination.AI_CONTROL -> if (selected) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome
  AdminDestination.APPS -> if (selected) Icons.Rounded.Apps else Icons.Outlined.Apps
  AdminDestination.PRICING -> if (selected) Icons.Rounded.CurrencyRupee else Icons.Outlined.CurrencyRupee
  AdminDestination.CATEGORIES -> if (selected) Icons.Rounded.Category else Icons.Outlined.Category
  AdminDestination.STORE -> if (selected) Icons.Rounded.Storefront else Icons.Outlined.Storefront
}

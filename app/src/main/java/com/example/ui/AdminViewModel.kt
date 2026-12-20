package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.darkmask.core.AiBrandingConfig
import com.darkmask.core.AiMaintenanceConfig
import com.darkmask.core.AiUpdateConfig
import com.darkmask.core.PaymentRequest
import com.darkmask.core.PaymentSettings
import com.darkmask.core.PaymentStatus
import com.darkmask.core.StoreApp
import com.darkmask.core.StoreCategory
import com.darkmask.core.StoreSettings
import com.darkmask.core.StoreValidators
import com.darkmask.core.SubscriptionPlan
import android.content.Context
import android.net.Uri
import com.example.data.AdminDatabaseSnapshot
import com.example.data.AdminRepository
import com.example.data.ApkInspector
import com.example.data.AuthResult
import com.example.data.DashboardMetrics
import com.example.data.InspectedApkInfo
import com.example.data.UpdateConfigVerifier
import com.example.data.UpdateVerificationReport
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AdminDestination(val route: String, val label: String) {
  DASHBOARD("dashboard", "Dashboard"),
  AI_CONTROL("ai_control", "AI Control"),
  APPS("apps", "Apps"),
  PRICING("pricing", "Pricing"),
  CATEGORIES("categories", "Categories"),
  STORE("store", "Store")
}

sealed interface AdminSessionState {
  data object SignedOut : AdminSessionState
  data object Authenticating : AdminSessionState
  data class AccessDenied(val email: String, val uid: String) : AdminSessionState
  data class Authorized(val email: String, val uid: String) : AdminSessionState
}

enum class AiControlSection {
  MAINTENANCE,
  BRANDING,
  UPDATE,
  PUBLISH_UPDATE,
  DISABLE_UPDATE,
  TEST_UPDATE,
  REFRESH
}

data class AiControlFeedback(
    val section: AiControlSection? = null,
    val message: String? = null,
    val isError: Boolean = false
)

data class AdminUiState(
    val session: AdminSessionState = AdminSessionState.SignedOut,
    val isFirebaseConfigured: Boolean = true,
    val firebaseConfigError: String? = null,
    val authError: String? = null,
    val snapshot: AdminDatabaseSnapshot = AdminDatabaseSnapshot(),
    val metrics: DashboardMetrics = DashboardMetrics(),
    val isLoadingData: Boolean = false,
    val isBusy: Boolean = false,
    val busyAiSection: AiControlSection? = null,
    val aiFeedback: AiControlFeedback = AiControlFeedback(),
    val showUpdateManager: Boolean = false,
    val showPaymentManager: Boolean = false,
    val paymentManagerInitialTab: Int = 0,
    val unreadPaymentRequestsCount: Int = 0,
    val newPaymentAlert: PaymentRequest? = null,
    val inspectedApk: InspectedApkInfo? = null,
    val apkInspectProgress: Float? = null,
    val apkInspectError: String? = null,
    val isVerifyingUpdate: Boolean = false,
    val updateVerification: UpdateVerificationReport? = null,
    val syncError: String? = null,
    val appEditorError: String? = null,
    val pricingEditorError: String? = null,
    val snackbarMessage: String? = null,
    val activeTab: AdminDestination = AdminDestination.DASHBOARD
)

class AdminViewModel(
    private val repository: AdminRepository,
    private val updateVerifier: UpdateConfigVerifier = UpdateConfigVerifier()
) : ViewModel() {

  private val _uiState = MutableStateFlow(
      AdminUiState(
          isFirebaseConfigured = repository.isFirebaseConfigured,
          firebaseConfigError = repository.firebaseConfigError
      )
  )
  val uiState: StateFlow<AdminUiState> = _uiState.asStateFlow()

  private var syncJob: Job? = null
  private var initializedPaymentRequests = false
  private var knownPendingRequestIds: Set<String> = emptySet()
  private var unreadPaymentRequestIds: Set<String> = emptySet()

  init {
    val existing = repository.getAuthorizedSession()
    if (existing != null) {
      _uiState.update {
        it.copy(
            session = AdminSessionState.Authorized(existing.email, existing.uid),
            isFirebaseConfigured = repository.isFirebaseConfigured,
            firebaseConfigError = repository.firebaseConfigError
        )
      }
      startRealtimeSync()
    }
  }

  fun signIn(email: String, password: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(session = AdminSessionState.Authenticating, authError = null) }
      when (val result = repository.signIn(email, password)) {
        is AuthResult.Authorized -> {
          _uiState.update {
            it.copy(
                session = AdminSessionState.Authorized(result.email, result.uid),
                authError = null,
                isFirebaseConfigured = true
            )
          }
          startRealtimeSync()
        }
        is AuthResult.AccessDenied -> {
          _uiState.update {
            it.copy(
                session = AdminSessionState.AccessDenied(result.email, result.uid),
                authError = null
            )
          }
        }
        is AuthResult.Error -> {
          _uiState.update {
            it.copy(session = AdminSessionState.SignedOut, authError = result.message)
          }
        }
        AuthResult.NotConfigured -> {
          _uiState.update {
            it.copy(
                session = AdminSessionState.SignedOut,
                isFirebaseConfigured = false,
                firebaseConfigError = repository.firebaseConfigError,
                authError = repository.firebaseConfigError
                    ?: "Firebase config missing. Add app/google-services.json for dark-mask-ai-r."
            )
          }
        }
      }
    }
  }

  fun dismissAccessDenied() {
    _uiState.update { it.copy(session = AdminSessionState.SignedOut, authError = null) }
  }

  fun signOut() {
    syncJob?.cancel()
    syncJob = null
    initializedPaymentRequests = false
    knownPendingRequestIds = emptySet()
    unreadPaymentRequestIds = emptySet()
    repository.signOut()
    _uiState.update {
      AdminUiState(
          session = AdminSessionState.SignedOut,
          isFirebaseConfigured = repository.isFirebaseConfigured,
          firebaseConfigError = repository.firebaseConfigError
      )
    }
  }

  fun selectTab(tab: AdminDestination) {
    _uiState.update { it.copy(activeTab = tab, showUpdateManager = false, showPaymentManager = false) }
  }

  fun openUpdateManager() {
    _uiState.update { it.copy(activeTab = AdminDestination.AI_CONTROL, showUpdateManager = true, showPaymentManager = false) }
  }

  fun closeUpdateManager() {
    _uiState.update { it.copy(showUpdateManager = false) }
  }

  fun openPaymentManager(initialTab: Int = 0) {
    if (initialTab == 1) {
      unreadPaymentRequestIds = emptySet()
    }
    _uiState.update {
      it.copy(
          activeTab = AdminDestination.STORE,
          showPaymentManager = true,
          paymentManagerInitialTab = initialTab,
          showUpdateManager = false,
          unreadPaymentRequestsCount = if (initialTab == 1) 0 else it.unreadPaymentRequestsCount,
          newPaymentAlert = if (initialTab == 1) null else it.newPaymentAlert
      )
    }
  }

  fun openPaymentRequests() {
    openPaymentManager(initialTab = 1)
  }

  fun markPaymentRequestsRead() {
    unreadPaymentRequestIds = emptySet()
    _uiState.update { it.copy(unreadPaymentRequestsCount = 0, newPaymentAlert = null) }
  }

  fun dismissNewPaymentAlert() {
    _uiState.update { it.copy(newPaymentAlert = null) }
  }

  fun closePaymentManager() {
    _uiState.update { it.copy(showPaymentManager = false) }
  }

  fun clearSnackbar() {
    _uiState.update { it.copy(snackbarMessage = null) }
  }

  fun clearAppEditorError() {
    _uiState.update { it.copy(appEditorError = null) }
  }

  fun clearPricingEditorError() {
    _uiState.update { it.copy(pricingEditorError = null) }
  }

  fun retrySync() {
    if (_uiState.value.session is AdminSessionState.Authorized) {
      startRealtimeSync()
    }
  }

  private fun startRealtimeSync() {
    syncJob?.cancel()
    _uiState.update { it.copy(isLoadingData = true, syncError = null) }
    syncJob = viewModelScope.launch {
      repository.observeDatabase().collect { result ->
        result.fold(
            onSuccess = { snap ->
              val currentPending = snap.paymentRequests.filter {
                it.effectiveStatus() == PaymentStatus.PENDING && it.id.isNotBlank()
              }
              val currentPendingIds = currentPending.map { it.id }.toSet()
              val viewingRequests = _uiState.value.showPaymentManager &&
                  _uiState.value.paymentManagerInitialTab == 1
              var newlyArrived: PaymentRequest? = null

              if (snap.paymentRequestsSynced) {
                if (!initializedPaymentRequests) {
                  initializedPaymentRequests = true
                  knownPendingRequestIds = currentPendingIds
                  unreadPaymentRequestIds = if (viewingRequests) emptySet() else currentPendingIds
                } else {
                  val arrivedIds = currentPendingIds - knownPendingRequestIds
                  knownPendingRequestIds = currentPendingIds
                  if (arrivedIds.isNotEmpty() && !viewingRequests) {
                    unreadPaymentRequestIds = (unreadPaymentRequestIds intersect currentPendingIds) + arrivedIds
                    newlyArrived = currentPending
                        .filter { it.id in arrivedIds }
                        .maxByOrNull { it.requestedAt }
                  } else {
                    unreadPaymentRequestIds = if (viewingRequests) {
                      emptySet()
                    } else {
                      unreadPaymentRequestIds intersect currentPendingIds
                    }
                  }
                }
              }

              val alertMsg = newlyArrived?.let {
                "New payment request: ${it.appName.ifBlank { it.appId }} (${StoreValidators.formatInr(it.amountInr)})"
              }

              _uiState.update { current ->
                current.copy(
                    snapshot = snap,
                    metrics = AdminRepository.computeMetrics(snap),
                    isLoadingData = false,
                    syncError = null,
                    unreadPaymentRequestsCount = unreadPaymentRequestIds.size,
                    newPaymentAlert = newlyArrived ?: current.newPaymentAlert,
                    snackbarMessage = alertMsg ?: current.snackbarMessage
                )
              }
            },
            onFailure = { error ->
              _uiState.update {
                it.copy(
                    isLoadingData = false,
                    syncError = error.message ?: "Unable to sync with Firebase Realtime Database."
                )
              }
            }
        )
      }
    }
  }

  fun saveDraftApp(app: StoreApp, onDone: () -> Unit = {}) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, appEditorError = null) }
      repository.saveDraftApp(app).fold(
          onSuccess = { saved ->
            _uiState.update {
              it.copy(
                  isBusy = false,
                  appEditorError = null,
                  snackbarMessage = "Draft '${saved.name}' saved (ID: ${saved.id})"
              )
            }
            onDone()
          },
          onFailure = { error ->
            val msg = error.message ?: "Failed to save draft to Firebase."
            _uiState.update { it.copy(isBusy = false, appEditorError = msg, snackbarMessage = msg) }
          }
      )
    }
  }

  fun publishApp(app: StoreApp, onDone: () -> Unit = {}) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, appEditorError = null) }
      repository.publishApp(app).fold(
          onSuccess = { saved ->
            _uiState.update {
              it.copy(
                  isBusy = false,
                  appEditorError = null,
                  snackbarMessage = "Published '${saved.name}' (ID: ${saved.id}) to App Store!"
              )
            }
            onDone()
          },
          onFailure = { error ->
            val msg = error.message ?: "Failed to publish app to Firebase."
            _uiState.update { it.copy(isBusy = false, appEditorError = msg, snackbarMessage = msg) }
          }
      )
    }
  }

  fun saveProtectedDownloadUrl(
      appId: String,
      rawUrl: String,
      isPublished: Boolean,
      onDone: (String) -> Unit = {}
  ) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, appEditorError = null) }
      repository.saveProtectedDownloadUrl(appId, rawUrl, isPublished).fold(
          onSuccess = { savedUrl ->
            _uiState.update { current ->
              current.copy(
                  isBusy = false,
                  appEditorError = null,
                  snapshot = current.snapshot.copy(
                      protectedDownloadUrls = current.snapshot.protectedDownloadUrls + (appId to savedUrl)
                  ),
                  snackbarMessage = "Saved protected APK URL at /protectedDownloads/$appId"
              )
            }
            onDone(savedUrl)
          },
          onFailure = { error ->
            val msg = error.message ?: "Failed to save protected APK URL."
            _uiState.update { it.copy(isBusy = false, appEditorError = msg, snackbarMessage = msg) }
          }
      )
    }
  }

  fun unpublishApp(app: StoreApp) = runAction("Moved '${app.name}' to private drafts") {
    repository.unpublishApp(app)
  }

  fun deleteApp(app: StoreApp) = runAction("App '${app.name}' deleted") {
    repository.deleteApp(app)
  }

  fun toggleFeatured(app: StoreApp, featured: Boolean) = runAction(
      if (featured) "Added '${app.name}' to Featured apps" else "Removed '${app.name}' from Featured apps"
  ) {
    repository.toggleFeatured(app, featured)
  }

  fun toggleDownloads(app: StoreApp, enabled: Boolean) = runAction(
      if (enabled) "Downloads enabled for '${app.name}'" else "Downloads disabled for '${app.name}'"
  ) {
    repository.toggleDownloads(app, enabled)
  }

  fun updatePricing(
      app: StoreApp,
      isPaid: Boolean,
      price: Double,
      discountPrice: Double,
      purchaseAvailable: Boolean,
      plans: List<SubscriptionPlan>,
      onDone: () -> Unit = {}
  ) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true, pricingEditorError = null) }
      repository.updatePricing(app, isPaid, price, discountPrice, purchaseAvailable, plans).fold(
          onSuccess = { saved ->
            _uiState.update {
              it.copy(
                  isBusy = false,
                  pricingEditorError = null,
                  snackbarMessage = "Pricing updated live for '${saved.name}'!"
              )
            }
            onDone()
          },
          onFailure = { error ->
            val msg = error.message ?: "Failed to update pricing in Firebase."
            _uiState.update { it.copy(isBusy = false, pricingEditorError = msg, snackbarMessage = msg) }
          }
      )
    }
  }

  fun saveCategory(category: StoreCategory, onDone: () -> Unit = {}) = runAction("Category saved") {
    repository.saveCategory(category).also { if (it.isSuccess) onDone() }
  }

  fun toggleCategory(category: StoreCategory, enabled: Boolean) = runAction(
      if (enabled) "Category enabled" else "Category disabled"
  ) {
    repository.toggleCategory(category, enabled)
  }

  fun deleteCategory(category: StoreCategory) = runAction("Category deleted") {
    repository.deleteCategory(category)
  }

  fun saveStoreSettings(settings: StoreSettings) = runAction("Store settings synced live") {
    repository.saveStoreSettings(settings)
  }

  fun savePaymentSettings(settings: PaymentSettings) = runAction("Payment settings synced live") {
    repository.savePaymentSettings(settings)
  }

  fun approvePayment(request: PaymentRequest) = runAction("Payment approved & access unlocked") {
    repository.approvePayment(request)
  }

  fun rejectPayment(request: PaymentRequest, reason: String) = runAction("Payment rejected") {
    repository.rejectPayment(request, reason)
  }

  fun revokeAccess(request: PaymentRequest) = runAction("Subscription access revoked") {
    repository.revokeAccess(request)
  }

  fun clearAiFeedback() {
    _uiState.update { it.copy(aiFeedback = AiControlFeedback()) }
  }

  fun refreshSystemConfig() {
    viewModelScope.launch {
      _uiState.update {
        it.copy(
            busyAiSection = AiControlSection.REFRESH,
            aiFeedback = AiControlFeedback()
        )
      }
      repository.refreshSystemConfig().fold(
          onSuccess = { fresh ->
            _uiState.update { state ->
              state.copy(
                  busyAiSection = null,
                  snapshot = state.snapshot.copy(
                      systemConfig = fresh,
                      systemConfigSynced = true,
                      systemConfigError = null
                  ),
                  aiFeedback = AiControlFeedback(
                      section = AiControlSection.REFRESH,
                      message = "Live /systemConfig refreshed from Firebase.",
                      isError = false
                  ),
                  snackbarMessage = "Main AI settings refreshed"
              )
            }
          },
          onFailure = { error ->
            val msg = error.message ?: "Failed to refresh /systemConfig."
            _uiState.update { state ->
              state.copy(
                  busyAiSection = null,
                  snapshot = state.snapshot.copy(
                      systemConfigSynced = false,
                      systemConfigError = msg
                  ),
                  aiFeedback = AiControlFeedback(
                      section = AiControlSection.REFRESH,
                      message = msg,
                      isError = true
                  ),
                  snackbarMessage = msg
              )
            }
          }
      )
    }
  }

  fun saveAiMaintenance(config: AiMaintenanceConfig) = runAiAction(
      section = AiControlSection.MAINTENANCE,
      successMessage = if (config.enabled) {
        "Full AI maintenance ENABLED live in Firebase."
      } else {
        "Main AI maintenance settings saved (Operational)."
      },
      block = { repository.saveAiMaintenance(config) },
      onSuccessApply = { saved, snap ->
        snap.copy(
            systemConfig = snap.systemConfig.copy(maintenance = saved),
            systemConfigSynced = true,
            systemConfigError = null
        )
      }
  )

  fun saveAiBranding(config: AiBrandingConfig) = runAiAction(
      section = AiControlSection.BRANDING,
      successMessage = "Main AI branding synced live to Firebase.",
      block = { repository.saveAiBranding(config) },
      onSuccessApply = { saved, snap ->
        snap.copy(
            systemConfig = snap.systemConfig.copy(branding = saved),
            systemConfigSynced = true,
            systemConfigError = null
        )
      }
  )

  fun saveAiUpdate(config: AiUpdateConfig) = runAiAction(
      section = AiControlSection.UPDATE,
      successMessage = "Main AI update settings saved to Firebase.",
      block = { repository.saveAiUpdate(config) },
      onSuccessApply = { saved, snap ->
        snap.copy(
            systemConfig = snap.systemConfig.copy(update = saved),
            systemConfigSynced = true,
            systemConfigError = null
        )
      }
  )

  fun publishAiUpdate(config: AiUpdateConfig) = runAiAction(
      section = AiControlSection.PUBLISH_UPDATE,
      successMessage = if (config.forceUpdate) {
        "Published v${config.latestVersion} (FORCE UPDATE live on Firebase)."
      } else {
        "Published v${config.latestVersion} (Optional update live on Firebase)."
      },
      block = { repository.publishAiUpdate(config) },
      onSuccessApply = { saved, snap ->
        snap.copy(
            systemConfig = snap.systemConfig.copy(update = saved),
            systemConfigSynced = true,
            systemConfigError = null
        )
      }
  )

  fun disableAiUpdate(currentConfig: AiUpdateConfig) = runAiAction(
      section = AiControlSection.DISABLE_UPDATE,
      successMessage = "Main AI update prompts disabled live on Firebase.",
      block = { repository.disableAiUpdate(currentConfig) },
      onSuccessApply = { saved, snap ->
        snap.copy(
            systemConfig = snap.systemConfig.copy(update = saved),
            systemConfigSynced = true,
            systemConfigError = null
        )
      }
  )

  fun inspectMainAiApk(context: Context, uri: Uri) {
    viewModelScope.launch {
      _uiState.update {
        it.copy(
            apkInspectProgress = 0.05f,
            apkInspectError = null,
            inspectedApk = null
        )
      }
      val result = ApkInspector.inspectUri(context.applicationContext, uri) { fraction ->
        _uiState.update { it.copy(apkInspectProgress = fraction) }
      }
      result.fold(
          onSuccess = { info ->
            _uiState.update {
              it.copy(
                  apkInspectProgress = null,
                  inspectedApk = info,
                  apkInspectError = info.rejectionReason,
                  snackbarMessage = info.rejectionReason
                      ?: "Inspected ${info.packageName} v${info.versionName} (${info.versionCode})"
              )
            }
          },
          onFailure = { err ->
            val msg = err.message ?: "Unable to inspect selected APK."
            _uiState.update {
              it.copy(
                  apkInspectProgress = null,
                  inspectedApk = null,
                  apkInspectError = msg,
                  snackbarMessage = msg
              )
            }
          }
      )
    }
  }

  fun clearInspectedApk() {
    _uiState.update {
      it.copy(inspectedApk = null, apkInspectProgress = null, apkInspectError = null)
    }
  }

  fun verifyAiUpdateConfig(config: AiUpdateConfig, installedVersionCode: Int) {
    viewModelScope.launch {
      _uiState.update {
        it.copy(
            isVerifyingUpdate = true,
            busyAiSection = AiControlSection.TEST_UPDATE,
            updateVerification = null
        )
      }
      val report = updateVerifier.verify(config, installedVersionCode)
      val feedbackMsg = when {
        !report.configValid -> report.validationError ?: "Update configuration is invalid."
        report.networkError != null -> report.networkError
        report.warningMessage != null -> report.warningMessage
        else -> "Configuration verified — ${report.expectedBehavior.label}."
      }
      _uiState.update {
        it.copy(
            isVerifyingUpdate = false,
            busyAiSection = null,
            updateVerification = report,
            aiFeedback = AiControlFeedback(
                section = AiControlSection.TEST_UPDATE,
                message = feedbackMsg,
                isError = !report.configValid || report.networkError != null
            )
        )
      }
    }
  }

  private fun <T> runAiAction(
      section: AiControlSection,
      successMessage: String,
      block: suspend () -> Result<T>,
      onSuccessApply: (T, AdminDatabaseSnapshot) -> AdminDatabaseSnapshot
  ) {
    viewModelScope.launch {
      _uiState.update {
        it.copy(
            isBusy = true,
            busyAiSection = section,
            aiFeedback = AiControlFeedback()
        )
      }
      val result = block()
      result.fold(
          onSuccess = { saved ->
            _uiState.update { state ->
              state.copy(
                  isBusy = false,
                  busyAiSection = null,
                  snapshot = onSuccessApply(saved, state.snapshot),
                  aiFeedback = AiControlFeedback(
                      section = section,
                      message = successMessage,
                      isError = false
                  ),
                  snackbarMessage = successMessage
              )
            }
          },
          onFailure = { error ->
            val msg = error.message ?: "Failed to update /systemConfig in Firebase."
            _uiState.update { state ->
              state.copy(
                  isBusy = false,
                  busyAiSection = null,
                  aiFeedback = AiControlFeedback(
                      section = section,
                      message = msg,
                      isError = true
                  ),
                  snackbarMessage = msg
              )
            }
          }
      )
    }
  }

  private fun <T> runAction(successMessage: String, block: suspend () -> Result<T>) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val result = block()
      result.fold(
          onSuccess = {
            _uiState.update { it.copy(isBusy = false, snackbarMessage = successMessage) }
          },
          onFailure = { error ->
            _uiState.update {
              it.copy(
                  isBusy = false,
                  snackbarMessage = error.message ?: "Action failed. Check Firebase rules and connection."
              )
            }
          }
      )
    }
  }

  class Factory(private val repository: AdminRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(AdminViewModel::class.java)) {
        return AdminViewModel(repository) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}

package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.darkmask.core.StoreApp
import com.darkmask.core.StoreCategory
import com.darkmask.core.StoreSettings
import com.darkmask.core.SubscriptionPlan
import com.example.data.AdminDatabaseSnapshot
import com.example.data.AdminRepository
import com.example.data.AuthResult
import com.example.data.DashboardMetrics
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AdminDestination(val route: String, val label: String) {
  DASHBOARD("dashboard", "Dashboard"),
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

data class AdminUiState(
    val session: AdminSessionState = AdminSessionState.SignedOut,
    val isFirebaseConfigured: Boolean = true,
    val firebaseConfigError: String? = null,
    val authError: String? = null,
    val snapshot: AdminDatabaseSnapshot = AdminDatabaseSnapshot(),
    val metrics: DashboardMetrics = DashboardMetrics(),
    val isLoadingData: Boolean = false,
    val isBusy: Boolean = false,
    val syncError: String? = null,
    val snackbarMessage: String? = null,
    val activeTab: AdminDestination = AdminDestination.DASHBOARD
)

class AdminViewModel(
    private val repository: AdminRepository
) : ViewModel() {

  private val _uiState = MutableStateFlow(
      AdminUiState(
          isFirebaseConfigured = repository.isFirebaseConfigured,
          firebaseConfigError = repository.firebaseConfigError
      )
  )
  val uiState: StateFlow<AdminUiState> = _uiState.asStateFlow()

  private var syncJob: Job? = null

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
    _uiState.update { it.copy(activeTab = tab) }
  }

  fun clearSnackbar() {
    _uiState.update { it.copy(snackbarMessage = null) }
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
              _uiState.update {
                it.copy(
                    snapshot = snap,
                    metrics = AdminRepository.computeMetrics(snap),
                    isLoadingData = false,
                    syncError = null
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

  fun saveDraftApp(app: StoreApp, onDone: () -> Unit = {}) = runAction("Draft saved securely") {
    repository.saveDraftApp(app).also { if (it.isSuccess) onDone() }
  }

  fun publishApp(app: StoreApp, onDone: () -> Unit = {}) = runAction("Published to App Store") {
    repository.publishApp(app).also { if (it.isSuccess) onDone() }
  }

  fun unpublishApp(app: StoreApp) = runAction("Moved to private drafts") {
    repository.unpublishApp(app)
  }

  fun deleteApp(app: StoreApp) = runAction("App deleted") {
    repository.deleteApp(app)
  }

  fun toggleFeatured(app: StoreApp, featured: Boolean) = runAction(
      if (featured) "Added to Featured apps" else "Removed from Featured apps"
  ) {
    repository.toggleFeatured(app, featured)
  }

  fun toggleDownloads(app: StoreApp, enabled: Boolean) = runAction(
      if (enabled) "Downloads enabled" else "Downloads disabled"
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
  ) = runAction("INR pricing updated live") {
    repository.updatePricing(app, isPaid, price, discountPrice, purchaseAvailable, plans)
        .also { if (it.isSuccess) onDone() }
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

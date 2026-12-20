package com.darkmask.store

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.darkmask.core.PaymentRequest
import com.darkmask.core.PaymentSettings
import com.darkmask.core.PaymentStatus
import com.darkmask.core.StoreApp
import com.darkmask.core.StoreCategory
import com.darkmask.core.StoreSettings
import com.darkmask.core.SubscriptionPlan
import com.darkmask.core.UserPurchase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PaidAppAccessState {
  FREE,
  ACTIVE,
  PENDING,
  REJECTED,
  EXPIRED,
  PAUSED,
  BUY_NOW
}

data class PublicStoreUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val publishedApps: List<StoreApp> = emptyList(),
    val featuredApps: List<StoreApp> = emptyList(),
    val categories: List<StoreCategory> = emptyList(),
    val settings: StoreSettings = StoreSettings(),
    val paymentSettings: PaymentSettings = PaymentSettings(),
    val userPurchases: Map<String, UserPurchase> = emptyMap(),
    val userRequests: List<PaymentRequest> = emptyList(),
    val currentUserUid: String? = null,
    val currentUserEmail: String? = null,
    val isAuthConfigured: Boolean = false,
    val selectedCategory: String = "All",
    val searchQuery: String = "",
    val isRealtime: Boolean = false,
    val authBusy: Boolean = false,
    val paymentBusy: Boolean = false,
    val downloadBusyAppId: String? = null,
    val statusBanner: String? = null,
    val statusIsError: Boolean = false
) {
  val isSignedIn: Boolean get() = !currentUserUid.isNullOrBlank()

  val filteredApps: List<StoreApp>
    get() = publishedApps.filter { app ->
      val matchCat = selectedCategory == "All" ||
          app.category.equals(selectedCategory, ignoreCase = true)
      val q = searchQuery.trim().lowercase()
      val matchQuery = q.isEmpty() ||
          app.name.lowercase().contains(q) ||
          app.description.lowercase().contains(q) ||
          app.category.lowercase().contains(q)
      matchCat && matchQuery
    }

  fun purchaseFor(appId: String): UserPurchase? = userPurchases[appId]

  fun latestRequestFor(appId: String): PaymentRequest? =
      userRequests.filter { it.appId == appId }.maxByOrNull { it.requestedAt }

  fun accessStateFor(app: StoreApp, nowMs: Long = System.currentTimeMillis()): PaidAppAccessState {
    if (!app.isPaid) return PaidAppAccessState.FREE
    val purchase = purchaseFor(app.id)
    if (purchase?.isAccessActive(nowMs) == true) return PaidAppAccessState.ACTIVE
    val latestReq = latestRequestFor(app.id)
    if (latestReq?.effectiveStatus(nowMs) == PaymentStatus.PENDING) return PaidAppAccessState.PENDING
    if (purchase?.isRevoked() == true || purchase?.isExpired(nowMs) == true) return PaidAppAccessState.EXPIRED
    if (latestReq?.effectiveStatus(nowMs) == PaymentStatus.REJECTED) return PaidAppAccessState.REJECTED
    if (!app.purchaseAvailable || !paymentSettings.enabled) return PaidAppAccessState.PAUSED
    return PaidAppAccessState.BUY_NOW
  }
}

class PublicStoreViewModel(
    private val repository: PublicStoreRepository = PublicStoreRepository()
) : ViewModel() {

  private val _uiState = MutableStateFlow(PublicStoreUiState())
  val uiState: StateFlow<PublicStoreUiState> = _uiState.asStateFlow()

  private var syncJob: Job? = null
  private var lastKnownActiveAppIds: Set<String> = emptySet()
  private var lastObservedUid: String? = null

  init {
    refresh()
  }

  fun refresh() {
    syncJob?.cancel()
    _uiState.update { it.copy(isLoading = true, error = null) }
    syncJob = viewModelScope.launch {
      repository.observeStore().collect { result ->
        result.fold(
            onSuccess = { payload ->
              val now = System.currentTimeMillis()
              val activeNow = payload.userPurchases.filterValues { it.isAccessActive(now) }.keys
              var approvalNotice: String? = null
              if (payload.currentUserUid != null && payload.currentUserUid == lastObservedUid) {
                val newlyApproved = activeNow - lastKnownActiveAppIds
                if (newlyApproved.isNotEmpty()) {
                  val names = newlyApproved.mapNotNull { id ->
                    payload.userPurchases[id]?.appName?.takeIf { it.isNotBlank() }
                        ?: payload.publishedApps.firstOrNull { it.id == id }?.name
                  }
                  if (names.isNotEmpty()) {
                    approvalNotice = "Payment Verified – Permanent Access for ${names.joinToString(", ")}! Download unlocked."
                  }
                }
              }
              lastObservedUid = payload.currentUserUid
              lastKnownActiveAppIds = activeNow

              _uiState.update { current ->
                current.copy(
                    isLoading = false,
                    error = null,
                    publishedApps = payload.publishedApps,
                    featuredApps = payload.featuredApps,
                    categories = payload.categories,
                    settings = payload.settings,
                    paymentSettings = payload.paymentSettings,
                    userPurchases = payload.userPurchases,
                    userRequests = payload.userRequests,
                    currentUserUid = payload.currentUserUid,
                    currentUserEmail = payload.currentUserEmail,
                    isAuthConfigured = payload.isAuthConfigured,
                    isRealtime = payload.realtimeConnected,
                    statusBanner = approvalNotice ?: current.statusBanner,
                    statusIsError = if (approvalNotice != null) false else current.statusIsError
                )
              }
            },
            onFailure = { ex ->
              _uiState.update {
                it.copy(
                    isLoading = false,
                    error = ex.localizedMessage ?: "Unable to connect to store."
                )
              }
            }
        )
      }
    }
  }

  fun selectCategory(category: String) {
    _uiState.update { it.copy(selectedCategory = category) }
  }

  fun updateSearch(query: String) {
    _uiState.update { it.copy(searchQuery = query) }
  }

  fun clearBanner() {
    _uiState.update { it.copy(statusBanner = null, statusIsError = false) }
  }

  fun signInBuyer(email: String, password: String, onDone: (Boolean) -> Unit = {}) {
    viewModelScope.launch {
      _uiState.update { it.copy(authBusy = true, statusBanner = null, statusIsError = false) }
      repository.signInBuyer(email, password).fold(
          onSuccess = {
            _uiState.update {
              it.copy(
                  authBusy = false,
                  statusBanner = "Signed in as ${email.trim()}.",
                  statusIsError = false
              )
            }
            onDone(true)
          },
          onFailure = { ex ->
            _uiState.update {
              it.copy(
                  authBusy = false,
                  statusBanner = ex.localizedMessage ?: "Sign-in failed.",
                  statusIsError = true
              )
            }
            onDone(false)
          }
      )
    }
  }

  fun signUpBuyer(email: String, password: String, onDone: (Boolean) -> Unit = {}) {
    viewModelScope.launch {
      _uiState.update { it.copy(authBusy = true, statusBanner = null, statusIsError = false) }
      repository.signUpBuyer(email, password).fold(
          onSuccess = {
            _uiState.update {
              it.copy(
                  authBusy = false,
                  statusBanner = "Account created! You can now submit payments.",
                  statusIsError = false
              )
            }
            onDone(true)
          },
          onFailure = { ex ->
            _uiState.update {
              it.copy(
                  authBusy = false,
                  statusBanner = ex.localizedMessage ?: "Account creation failed.",
                  statusIsError = true
              )
            }
            onDone(false)
          }
      )
    }
  }

  fun signOutBuyer() {
    repository.signOutBuyer()
    lastKnownActiveAppIds = emptySet()
    lastObservedUid = null
    _uiState.update {
      it.copy(
          currentUserUid = null,
          currentUserEmail = null,
          userPurchases = emptyMap(),
          userRequests = emptyList(),
          statusBanner = "Signed out.",
          statusIsError = false
      )
    }
  }

  fun submitPayment(
      app: StoreApp,
      plan: SubscriptionPlan,
      utr: String,
      screenshotUrl: String,
      onResult: (Result<PaymentRequest>) -> Unit = {}
  ) {
    viewModelScope.launch {
      _uiState.update { it.copy(paymentBusy = true, statusBanner = null, statusIsError = false) }
      val result = repository.submitPaymentRequest(app, plan, utr, screenshotUrl)
      result.fold(
          onSuccess = { req ->
            _uiState.update { current ->
              current.copy(
                  paymentBusy = false,
                  userRequests = (listOf(req) + current.userRequests.filterNot { it.id == req.id })
                      .sortedByDescending { it.requestedAt },
                  statusBanner = "Payment submitted! Status: Pending admin verification.",
                  statusIsError = false
              )
            }
          },
          onFailure = { ex ->
            _uiState.update {
              it.copy(
                  paymentBusy = false,
                  statusBanner = ex.localizedMessage ?: "Unable to submit payment.",
                  statusIsError = true
              )
            }
          }
      )
      onResult(result)
    }
  }

  fun requestProtectedDownload(app: StoreApp, onUrlReady: (String) -> Unit) {
    viewModelScope.launch {
      _uiState.update { it.copy(downloadBusyAppId = app.id, statusBanner = null, statusIsError = false) }
      repository.fetchProtectedDownloadUrl(app.id).fold(
          onSuccess = { url ->
            _uiState.update { it.copy(downloadBusyAppId = null) }
            onUrlReady(url)
          },
          onFailure = { ex ->
            _uiState.update {
              it.copy(
                  downloadBusyAppId = null,
                  statusBanner = ex.localizedMessage ?: "Unable to verify paid download access.",
                  statusIsError = true
              )
            }
          }
      )
    }
  }

  class Factory(private val repository: PublicStoreRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return PublicStoreViewModel(repository) as T
    }
  }
}

package com.example.data

import com.darkmask.core.MainAiSystemConfig
import com.darkmask.core.PaymentRequest
import com.darkmask.core.PaymentSettings
import com.darkmask.core.RecentChange
import com.darkmask.core.StoreApp
import com.darkmask.core.StoreCategory
import com.darkmask.core.StoreSettings
import kotlinx.coroutines.flow.Flow

sealed interface AuthResult {
  data class Authorized(val uid: String, val email: String) : AuthResult
  data class AccessDenied(val email: String, val uid: String) : AuthResult
  data class Error(val message: String) : AuthResult
  data object NotConfigured : AuthResult
}

data class AdminDatabaseSnapshot(
    val draftApps: List<StoreApp> = emptyList(),
    val publishedApps: List<StoreApp> = emptyList(),
    val featuredIds: Set<String> = emptySet(),
    val categories: List<StoreCategory> = emptyList(),
    val storeSettings: StoreSettings = StoreSettings(),
    val paymentSettings: PaymentSettings = PaymentSettings(),
    val paymentRequests: List<PaymentRequest> = emptyList(),
    val paymentRequestsSynced: Boolean = false,
    val paymentRequestsError: String? = null,
    val protectedDownloadUrls: Map<String, String> = emptyMap(),
    val protectedDownloadsError: String? = null,
    val systemConfig: MainAiSystemConfig = MainAiSystemConfig(),
    val systemConfigSynced: Boolean = false,
    val systemConfigError: String? = null,
    val recentChanges: List<RecentChange> = emptyList(),
    val recentChangesError: String? = null
)

interface AdminAuthClient {
  val isConfigured: Boolean
  val configurationError: String? get() = null
  fun currentUserUid(): String?
  fun currentUserEmail(): String?
  suspend fun signInWithEmailPassword(email: String, password: String): AuthResult
  fun signOut()
}

interface AdminDatabaseClient {
  val isConfigured: Boolean
  val configurationError: String? get() = null
  fun observeSnapshot(): Flow<Result<AdminDatabaseSnapshot>>
  suspend fun applyMultiPathUpdate(updates: Map<String, Any?>): Result<Unit>
  suspend fun fetchSystemConfig(): Result<MainAiSystemConfig> =
      Result.success(MainAiSystemConfig())
  fun serverTimestampValue(): Any = System.currentTimeMillis()
  suspend fun fetchProtectedDownloadUrl(appId: String): Result<String?> =
      Result.success(null)
}

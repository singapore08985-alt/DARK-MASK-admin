package com.example.data

import com.darkmask.core.AiBrandingConfig
import com.darkmask.core.AiMaintenanceConfig
import com.darkmask.core.AiUpdateConfig
import com.darkmask.core.DarkMaskConstants
import com.darkmask.core.MainAiSystemConfig
import com.darkmask.core.PaymentRequest
import com.darkmask.core.PaymentSettings
import com.darkmask.core.PaymentStatus
import com.darkmask.core.RecentChange
import com.darkmask.core.StoreApp
import com.darkmask.core.StoreCategory
import com.darkmask.core.StoreSettings
import com.darkmask.core.StoreStatus
import com.darkmask.core.StoreValidators
import com.darkmask.core.SubscriptionPlan
import com.darkmask.core.UserPurchase
import kotlinx.coroutines.flow.Flow
import java.util.UUID

data class DashboardMetrics(
    val totalApps: Int = 0,
    val publishedApps: Int = 0,
    val draftApps: Int = 0,
    val totalCategories: Int = 0,
    val enabledCategories: Int = 0,
    val featuredApps: Int = 0,
    val storeStatus: StoreStatus = StoreStatus.OPEN
)

class AdminRepository(
    private val authClient: AdminAuthClient,
    private val dbClient: AdminDatabaseClient,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {

  val isFirebaseConfigured: Boolean
    get() = authClient.isConfigured && dbClient.isConfigured

  val firebaseConfigError: String?
    get() = if (isFirebaseConfigured) null else authClient.configurationError ?: dbClient.configurationError

  fun getAuthorizedSession(): AuthResult.Authorized? {
    val uid = authClient.currentUserUid() ?: return null
    return if (StoreValidators.isAuthorizedAdmin(uid)) {
      AuthResult.Authorized(uid = uid, email = authClient.currentUserEmail().orEmpty())
    } else {
      authClient.signOut()
      null
    }
  }

  suspend fun signIn(email: String, password: String): AuthResult {
    if (email.isBlank() || password.isBlank()) {
      return AuthResult.Error("Please enter both admin email and password.")
    }
    return authClient.signInWithEmailPassword(email, password)
  }

  fun signOut() {
    authClient.signOut()
  }

  fun observeDatabase(): Flow<Result<AdminDatabaseSnapshot>> = dbClient.observeSnapshot()

  private fun requireOwnerUid(): Result<String> {
    val uid = authClient.currentUserUid()?.trim()
    return when {
      uid.isNullOrBlank() -> Result.failure(
          SecurityException("Admin login required. Sign in with the authorized owner account (${DarkMaskConstants.AUTHORIZED_ADMIN_UID}).")
      )
      !StoreValidators.isAuthorizedAdmin(uid) -> Result.failure(
          SecurityException("Access Denied: signed-in UID ($uid) does not match authorized admin UID (${DarkMaskConstants.AUTHORIZED_ADMIN_UID}). Please sign out and log in with the owner account.")
      )
      else -> Result.success(uid)
    }
  }

  private fun changeEntry(action: String, target: String, details: String, actorUid: String): Pair<String, Map<String, Any>> {
    val now = clock()
    val suffix = UUID.randomUUID().toString().replace("-", "").take(6)
    val id = "chg_${now}_$suffix"
    val change = RecentChange(
        id = id,
        action = action,
        target = target,
        details = details,
        timestamp = now,
        actorUid = actorUid
    )
    return "${DarkMaskConstants.NODE_RECENT_CHANGES}/$id" to change.toMap()
  }

  suspend fun saveDraftApp(rawApp: StoreApp): Result<StoreApp> {
    val uid = requireOwnerUid().getOrElse { return Result.failure(it) }
    val appId = rawApp.id.trim().ifBlank { StoreValidators.sanitizeFirebaseKey(rawApp.name) + "_" + (clock() % 10000) }
    val hydratedUrl = if (rawApp.isPaid && rawApp.apkDownloadUrl.isBlank()) {
      dbClient.fetchProtectedDownloadUrl(appId).getOrNull().orEmpty()
    } else {
      rawApp.apkDownloadUrl
    }
    val now = clock()
    val app = rawApp.copy(
        id = appId,
        apkDownloadUrl = hydratedUrl.trim(),
        publishStatus = DarkMaskConstants.PUBLISH_STATUS_DRAFT,
        currency = DarkMaskConstants.CURRENCY_CODE,
        createdAt = if (rawApp.createdAt > 0L) rawApp.createdAt else now,
        updatedAt = now,
        updatedByUid = uid
    )
    val validationError = StoreValidators.validateAppForSave(app, requireDownloadUrl = false)
    if (validationError != null) return Result.failure(IllegalArgumentException(validationError))

    val updates = linkedMapOf<String, Any?>(
        "${DarkMaskConstants.NODE_DRAFT_APPS}/$appId" to app.toMap(includeDownloadUrlInPublic = true),
        "${DarkMaskConstants.NODE_PUBLISHED_APPS}/$appId" to null,
        "${DarkMaskConstants.NODE_FEATURED_APPS}/$appId" to null,
        "${DarkMaskConstants.NODE_PROTECTED_DOWNLOADS}/$appId" to null
    )
    val (changePath, changeMap) = changeEntry("SAVE_DRAFT", app.name, "Saved draft v${app.version} (ID: $appId)", uid)
    updates[changePath] = changeMap

    return dbClient.applyMultiPathUpdate(updates).map { app }
  }

  suspend fun publishApp(rawApp: StoreApp): Result<StoreApp> {
    val uid = requireOwnerUid().getOrElse { return Result.failure(it) }
    val appId = rawApp.id.trim().ifBlank { StoreValidators.sanitizeFirebaseKey(rawApp.name) + "_" + (clock() % 10000) }
    val hydratedUrl = if (rawApp.isPaid && rawApp.apkDownloadUrl.isBlank()) {
      dbClient.fetchProtectedDownloadUrl(appId).getOrNull().orEmpty()
    } else {
      rawApp.apkDownloadUrl
    }
    val now = clock()
    val app = rawApp.copy(
        id = appId,
        apkDownloadUrl = hydratedUrl.trim(),
        publishStatus = DarkMaskConstants.PUBLISH_STATUS_PUBLISHED,
        currency = DarkMaskConstants.CURRENCY_CODE,
        hasProtectedDownload = rawApp.isPaid && hydratedUrl.isNotBlank(),
        createdAt = if (rawApp.createdAt > 0L) rawApp.createdAt else now,
        updatedAt = now,
        updatedByUid = uid
    )
    val validationError = StoreValidators.validateAppForSave(app, requireDownloadUrl = true)
    if (validationError != null) return Result.failure(IllegalArgumentException(validationError))

    val publicMap = app.toMap(includeDownloadUrlInPublic = !app.isPaid)
    val updates = linkedMapOf<String, Any?>(
        "${DarkMaskConstants.NODE_PUBLISHED_APPS}/$appId" to publicMap,
        "${DarkMaskConstants.NODE_DRAFT_APPS}/$appId" to null,
        "${DarkMaskConstants.NODE_FEATURED_APPS}/$appId" to if (app.featured) publicMap else null,
        "${DarkMaskConstants.NODE_PROTECTED_DOWNLOADS}/$appId" to if (app.isPaid) {
          mapOf(
              "apkDownloadUrl" to app.apkDownloadUrl.trim(),
              "downloadUrl" to app.apkDownloadUrl.trim(),
              "updatedAt" to app.updatedAt,
              "updatedByUid" to uid
          )
        } else {
          null
        }
    )
    val (changePath, changeMap) = changeEntry(
        "PUBLISH_APP",
        app.name,
        "Published v${app.version} (ID: $appId, ${if (app.isPaid) StoreValidators.formatInr(app.effectivePrice) else "Free"})",
        uid
    )
    updates[changePath] = changeMap

    return dbClient.applyMultiPathUpdate(updates).map { app }
  }

  suspend fun saveProtectedDownloadUrl(
      appId: String,
      rawUrl: String,
      isPublished: Boolean
  ): Result<String> {
    val uid = requireOwnerUid().getOrElse { return Result.failure(it) }
    val cleanId = appId.trim()
    val cleanUrl = rawUrl.trim()
    if (cleanId.isBlank()) {
      return Result.failure(IllegalArgumentException("Save the app first before updating its protected URL."))
    }
    if (!StoreValidators.isValidRequiredHttpsUrl(cleanUrl)) {
      return Result.failure(IllegalArgumentException("Protected APK URL must be a valid https:// link."))
    }
    val now = clock()
    val serverTs = dbClient.serverTimestampValue()
    val protectedPath = "${DarkMaskConstants.NODE_PROTECTED_DOWNLOADS}/$cleanId"
    val appNode = if (isPublished) DarkMaskConstants.NODE_PUBLISHED_APPS else DarkMaskConstants.NODE_DRAFT_APPS
    val updates = linkedMapOf<String, Any?>(
        "$protectedPath/apkDownloadUrl" to cleanUrl,
        "$protectedPath/downloadUrl" to cleanUrl,
        "$protectedPath/updatedAt" to serverTs,
        "$protectedPath/updatedByUid" to uid,
        "$appNode/$cleanId/hasProtectedDownload" to true,
        "$appNode/$cleanId/updatedAt" to now,
        "$appNode/$cleanId/updatedByUid" to uid
    )
    if (!isPublished) {
      updates["$appNode/$cleanId/apkDownloadUrl"] = cleanUrl
      updates["$appNode/$cleanId/downloadUrl"] = cleanUrl
    }
    val (changePath, changeMap) = changeEntry(
        "PROTECTED_URL_UPDATE",
        cleanId,
        "Updated protected APK URL at /protectedDownloads/$cleanId",
        uid
    )
    updates[changePath] = changeMap
    return dbClient.applyMultiPathUpdate(updates).map { cleanUrl }
  }

  suspend fun unpublishApp(app: StoreApp): Result<StoreApp> {
    val uid = requireOwnerUid().getOrElse { return Result.failure(it) }
    val hydratedUrl = if (app.isPaid && app.apkDownloadUrl.isBlank()) {
      dbClient.fetchProtectedDownloadUrl(app.id).getOrNull().orEmpty()
    } else {
      app.apkDownloadUrl
    }
    val now = clock()
    val draft = app.copy(
        apkDownloadUrl = hydratedUrl.trim(),
        publishStatus = DarkMaskConstants.PUBLISH_STATUS_DRAFT,
        featured = false,
        updatedAt = now,
        updatedByUid = uid
    )
    val updates = linkedMapOf<String, Any?>(
        "${DarkMaskConstants.NODE_DRAFT_APPS}/${app.id}" to draft.toMap(includeDownloadUrlInPublic = true),
        "${DarkMaskConstants.NODE_PUBLISHED_APPS}/${app.id}" to null,
        "${DarkMaskConstants.NODE_FEATURED_APPS}/${app.id}" to null,
        "${DarkMaskConstants.NODE_PROTECTED_DOWNLOADS}/${app.id}" to null
    )
    val (changePath, changeMap) = changeEntry("UNPUBLISH_APP", app.name, "Moved back to private drafts", uid)
    updates[changePath] = changeMap

    return dbClient.applyMultiPathUpdate(updates).map { draft }
  }

  suspend fun deleteApp(app: StoreApp): Result<Unit> {
    val uid = requireOwnerUid().getOrElse { return Result.failure(it) }
    val updates = linkedMapOf<String, Any?>(
        "${DarkMaskConstants.NODE_DRAFT_APPS}/${app.id}" to null,
        "${DarkMaskConstants.NODE_PUBLISHED_APPS}/${app.id}" to null,
        "${DarkMaskConstants.NODE_FEATURED_APPS}/${app.id}" to null,
        "${DarkMaskConstants.NODE_PROTECTED_DOWNLOADS}/${app.id}" to null
    )
    val (changePath, changeMap) = changeEntry("DELETE_APP", app.name, "Removed from store & drafts", uid)
    updates[changePath] = changeMap

    return dbClient.applyMultiPathUpdate(updates)
  }

  suspend fun toggleFeatured(app: StoreApp, featured: Boolean): Result<StoreApp> {
    val uid = requireOwnerUid().getOrElse { return Result.failure(it) }
    if (featured && !app.isPublished) {
      return Result.failure(IllegalArgumentException("Publish the app before featuring it."))
    }
    val now = clock()
    val updated = app.copy(featured = featured, updatedAt = now, updatedByUid = uid)
    val node = if (updated.isPublished) DarkMaskConstants.NODE_PUBLISHED_APPS else DarkMaskConstants.NODE_DRAFT_APPS
    val updates = linkedMapOf<String, Any?>(
        "$node/${updated.id}/featured" to featured,
        "$node/${updated.id}/updatedAt" to now,
        "$node/${updated.id}/updatedByUid" to uid,
        "${DarkMaskConstants.NODE_FEATURED_APPS}/${updated.id}" to if (featured && updated.isPublished) {
          updated.toMap(includeDownloadUrlInPublic = !updated.isPaid)
        } else {
          null
        }
    )
    val (changePath, changeMap) = changeEntry(
        if (featured) "FEATURE_APP" else "UNFEATURE_APP",
        updated.name,
        if (featured) "Highlighted in Featured row" else "Removed from Featured row",
        uid
    )
    updates[changePath] = changeMap

    return dbClient.applyMultiPathUpdate(updates).map { updated }
  }

  suspend fun toggleDownloads(app: StoreApp, enabled: Boolean): Result<StoreApp> {
    val uid = requireOwnerUid().getOrElse { return Result.failure(it) }
    val now = clock()
    val updated = app.copy(downloadEnabled = enabled, updatedAt = now, updatedByUid = uid)
    val node = if (updated.isPublished) DarkMaskConstants.NODE_PUBLISHED_APPS else DarkMaskConstants.NODE_DRAFT_APPS
    val updates = linkedMapOf<String, Any?>(
        "$node/${updated.id}/downloadEnabled" to enabled,
        "$node/${updated.id}/updatedAt" to now,
        "$node/${updated.id}/updatedByUid" to uid
    )
    if (updated.isPublished && updated.featured) {
      updates["${DarkMaskConstants.NODE_FEATURED_APPS}/${updated.id}/downloadEnabled"] = enabled
      updates["${DarkMaskConstants.NODE_FEATURED_APPS}/${updated.id}/updatedAt"] = now
    }
    val (changePath, changeMap) = changeEntry(
        "TOGGLE_DOWNLOAD",
        updated.name,
        if (enabled) "Downloads enabled" else "Downloads paused",
        uid
    )
    updates[changePath] = changeMap

    return dbClient.applyMultiPathUpdate(updates).map { updated }
  }

  suspend fun updatePricing(
      app: StoreApp,
      isPaid: Boolean,
      price: Double,
      discountPrice: Double,
      purchaseAvailable: Boolean,
      plans: List<SubscriptionPlan>
  ): Result<StoreApp> {
    val uid = requireOwnerUid().getOrElse { return Result.failure(it) }
    val hydratedUrl = if (app.isPublished && isPaid && app.apkDownloadUrl.isBlank()) {
      dbClient.fetchProtectedDownloadUrl(app.id).getOrNull().orEmpty()
    } else {
      app.apkDownloadUrl
    }
    val now = clock()
    val updated = app.copy(
        apkDownloadUrl = hydratedUrl.trim(),
        isPaid = isPaid,
        price = if (isPaid) price.coerceAtLeast(0.0) else 0.0,
        discountPrice = if (isPaid) discountPrice.coerceAtLeast(0.0) else 0.0,
        purchaseAvailable = purchaseAvailable,
        currency = DarkMaskConstants.CURRENCY_CODE,
        subscriptionPlans = if (isPaid) plans else emptyList(),
        hasProtectedDownload = isPaid && hydratedUrl.isNotBlank(),
        createdAt = if (app.createdAt > 0L) app.createdAt else now,
        updatedAt = now,
        updatedByUid = uid
    )
    val validationError = StoreValidators.validateAppForSave(
        updated,
        requireDownloadUrl = updated.isPublished
    )
    if (validationError != null) return Result.failure(IllegalArgumentException(validationError))

    val node = if (updated.isPublished) DarkMaskConstants.NODE_PUBLISHED_APPS else DarkMaskConstants.NODE_DRAFT_APPS
    val hideUrl = updated.isPublished && updated.isPaid
    val appMap = updated.toMap(includeDownloadUrlInPublic = !hideUrl)
    val updates = linkedMapOf<String, Any?>(
        "$node/${updated.id}" to appMap
    )
    if (updated.isPublished && updated.featured) {
      updates["${DarkMaskConstants.NODE_FEATURED_APPS}/${updated.id}"] = appMap
    }
    if (updated.isPublished) {
      updates["${DarkMaskConstants.NODE_PROTECTED_DOWNLOADS}/${updated.id}"] = if (updated.isPaid) {
        mapOf(
            "apkDownloadUrl" to updated.apkDownloadUrl.trim(),
            "downloadUrl" to updated.apkDownloadUrl.trim(),
            "updatedAt" to updated.updatedAt,
            "updatedByUid" to uid
        )
      } else {
        null
      }
    }
    val summary = if (!isPaid) "Set to Free"
    else "INR ${StoreValidators.formatInr(updated.effectivePrice)} (${plans.count { it.enabled }} plans)"
    val (changePath, changeMap) = changeEntry("UPDATE_PRICE", updated.name, summary, uid)
    updates[changePath] = changeMap

    return dbClient.applyMultiPathUpdate(updates).map { updated }
  }

  suspend fun saveCategory(rawCategory: StoreCategory): Result<StoreCategory> {
    val uid = requireOwnerUid().getOrElse { return Result.failure(it) }
    val name = rawCategory.name.trim()
    if (name.length < 2) {
      return Result.failure(IllegalArgumentException("Category name must be at least 2 characters."))
    }
    val id = rawCategory.id.ifBlank { StoreValidators.sanitizeFirebaseKey(name) }
    val category = rawCategory.copy(
        id = id,
        name = name,
        icon = rawCategory.icon.ifBlank { "apps" },
        updatedAt = clock()
    )
    val updates = linkedMapOf<String, Any?>(
        "${DarkMaskConstants.NODE_CATEGORIES}/$id" to category.toMap()
    )
    val (changePath, changeMap) = changeEntry("SAVE_CATEGORY", category.name, "Icon: ${category.icon}", uid)
    updates[changePath] = changeMap

    return dbClient.applyMultiPathUpdate(updates).map { category }
  }

  suspend fun toggleCategory(category: StoreCategory, enabled: Boolean): Result<StoreCategory> {
    return saveCategory(category.copy(enabled = enabled))
  }

  suspend fun deleteCategory(category: StoreCategory): Result<Unit> {
    val uid = requireOwnerUid().getOrElse { return Result.failure(it) }
    val updates = linkedMapOf<String, Any?>(
        "${DarkMaskConstants.NODE_CATEGORIES}/${category.id}" to null
    )
    val (changePath, changeMap) = changeEntry("DELETE_CATEGORY", category.name, "Category removed", uid)
    updates[changePath] = changeMap

    return dbClient.applyMultiPathUpdate(updates)
  }

  suspend fun saveStoreSettings(settings: StoreSettings): Result<StoreSettings> {
    val uid = requireOwnerUid().getOrElse { return Result.failure(it) }
    if (settings.storeName.trim().length < 2) {
      return Result.failure(IllegalArgumentException("Store name must be at least 2 characters."))
    }
    if (!StoreValidators.isValidOptionalHttpsUrl(settings.storeLogoUrl)) {
      return Result.failure(IllegalArgumentException("Store logo URL must be a valid https:// link."))
    }
    if (!StoreValidators.isValidOptionalHttpsUrl(settings.homeBannerUrl)) {
      return Result.failure(IllegalArgumentException("Home banner URL must be a valid https:// link."))
    }
    val normalized = settings.copy(updatedAt = clock())
    val updates = linkedMapOf<String, Any?>(
        DarkMaskConstants.NODE_STORE_SETTINGS to normalized.toMap()
    )
    val (changePath, changeMap) = changeEntry(
        "UPDATE_STORE",
        normalized.storeName,
        "Status: ${normalized.status.label}",
        uid
    )
    updates[changePath] = changeMap

    return dbClient.applyMultiPathUpdate(updates).map { normalized }
  }

  suspend fun savePaymentSettings(rawSettings: PaymentSettings): Result<PaymentSettings> {
    val uid = requireOwnerUid().getOrElse { return Result.failure(it) }
    val normalized = rawSettings.copy(
        qrImageUrl = rawSettings.qrImageUrl.trim(),
        upiId = rawSettings.upiId.trim(),
        accountHolderName = rawSettings.accountHolderName.trim(),
        instructions = rawSettings.instructions.trim(),
        currency = DarkMaskConstants.CURRENCY_CODE,
        updatedAt = clock(),
        updatedByUid = uid
    )
    val err = StoreValidators.validatePaymentSettings(normalized)
    if (err != null) return Result.failure(IllegalArgumentException(err))

    val updates = linkedMapOf<String, Any?>(
        DarkMaskConstants.NODE_PAYMENT_SETTINGS to normalized.toMap()
    )
    val (changePath, changeMap) = changeEntry(
        "PAYMENT_SETTINGS",
        "UPI Payments",
        if (normalized.enabled) "Enabled (${normalized.upiId})" else "Disabled",
        uid
    )
    updates[changePath] = changeMap
    return dbClient.applyMultiPathUpdate(updates).map { normalized }
  }

  suspend fun approvePayment(request: PaymentRequest): Result<PaymentRequest> {
    val uid = requireOwnerUid().getOrElse { return Result.failure(it) }
    if (request.id.isBlank() || request.userId.isBlank() || request.appId.isBlank()) {
      return Result.failure(IllegalArgumentException("Invalid payment request record (missing requestId, userId, or appId)."))
    }
    val protectedUrl = dbClient.fetchProtectedDownloadUrl(request.appId)
        .getOrElse { ex ->
          return Result.failure(
              IllegalStateException("Cannot verify protected APK at /protectedDownloads/${request.appId}: ${ex.message}")
          )
        }
    if (protectedUrl.isNullOrBlank() || !StoreValidators.isValidRequiredHttpsUrl(protectedUrl)) {
      return Result.failure(
          IllegalStateException(
              "Cannot approve: protected APK download URL is missing or invalid at /protectedDownloads/${request.appId}. Edit and publish this paid app with a valid https:// APK URL first."
          )
      )
    }

    val now = clock()
    val serverTs = dbClient.serverTimestampValue()
    val reqPath = "${DarkMaskConstants.NODE_PAYMENT_REQUESTS}/${request.id}"
    val userReqPath = "${DarkMaskConstants.NODE_USER_PAYMENT_REQUESTS}/${request.userId}/${request.id}"
    val purchasePath = "${DarkMaskConstants.NODE_USER_PURCHASES}/${request.userId}/${request.appId}"

    val updates = linkedMapOf<String, Any?>(
        // Atomic leaf updates preserve untouched fields (utrNumber, screenshotDataUrl, amount, etc.)
        "$reqPath/status" to PaymentStatus.APPROVED.key,
        "$reqPath/reviewedByUid" to uid,
        "$reqPath/reviewedAt" to serverTs,
        "$reqPath/activationAt" to serverTs,
        "$reqPath/activatedAt" to serverTs,
        "$reqPath/rejectionReason" to "",
        "$reqPath/revokedAt" to 0L,
        "$userReqPath/status" to PaymentStatus.APPROVED.key,
        "$userReqPath/reviewedByUid" to uid,
        "$userReqPath/reviewedAt" to serverTs,
        "$userReqPath/activationAt" to serverTs,
        "$userReqPath/activatedAt" to serverTs,
        "$userReqPath/rejectionReason" to "",
        "$userReqPath/revokedAt" to 0L,
        "$purchasePath/appId" to request.appId,
        "$purchasePath/appName" to request.appName.ifBlank { request.appId },
        "$purchasePath/requestId" to request.id,
        "$purchasePath/status" to PaymentStatus.ACTIVE.key,
        "$purchasePath/revoked" to false,
        "$purchasePath/accessType" to UserPurchase.ACCESS_TYPE_PERMANENT,
        "$purchasePath/activationAt" to serverTs,
        "$purchasePath/activatedAt" to serverTs,
        "$purchasePath/expiresAt" to 0L,
        "$purchasePath/updatedAt" to serverTs,
        "$purchasePath/approvedByUid" to uid
    )
    if (request.planId.isNotBlank()) updates["$purchasePath/planId"] = request.planId
    if (request.planLabel.isNotBlank()) updates["$purchasePath/planLabel"] = request.planLabel
    if (request.amount > 0.0) {
      updates["$purchasePath/amountInr"] = request.amount
      updates["$purchasePath/currency"] = DarkMaskConstants.CURRENCY_CODE
    }
    if (request.durationDays > 0) updates["$purchasePath/durationDays"] = request.durationDays

    val approved = request.copy(
        status = PaymentStatus.APPROVED,
        reviewedAt = now,
        reviewedByUid = uid,
        rejectionReason = "",
        activatedAt = now,
        expiresAt = 0L,
        revokedAt = 0L
    )
    val (changePath, changeMap) = changeEntry(
        "APPROVE_PAYMENT",
        approved.appName.ifBlank { approved.appId },
        "Approved ${StoreValidators.formatInr(approved.amount)} (Permanent) for ${approved.userId.take(8)}",
        uid
    )
    updates[changePath] = changeMap
    return dbClient.applyMultiPathUpdate(updates).map { approved }
  }

  suspend fun rejectPayment(request: PaymentRequest, reason: String = ""): Result<PaymentRequest> {
    val uid = requireOwnerUid().getOrElse { return Result.failure(it) }
    if (request.id.isBlank() || request.userId.isBlank()) {
      return Result.failure(IllegalArgumentException("Invalid payment request record (missing requestId or userId)."))
    }
    val now = clock()
    val serverTs = dbClient.serverTimestampValue()
    val cleanReason = reason.trim().ifBlank { "Payment could not be verified. Please check UTR and screenshot." }
    val reqPath = "${DarkMaskConstants.NODE_PAYMENT_REQUESTS}/${request.id}"
    val userReqPath = "${DarkMaskConstants.NODE_USER_PAYMENT_REQUESTS}/${request.userId}/${request.id}"

    val updates = linkedMapOf<String, Any?>(
        "$reqPath/status" to PaymentStatus.REJECTED.key,
        "$reqPath/reviewedByUid" to uid,
        "$reqPath/reviewedAt" to serverTs,
        "$reqPath/rejectionReason" to cleanReason,
        "$reqPath/activationAt" to 0L,
        "$reqPath/activatedAt" to 0L,
        "$reqPath/expiresAt" to 0L,
        "$userReqPath/status" to PaymentStatus.REJECTED.key,
        "$userReqPath/reviewedByUid" to uid,
        "$userReqPath/reviewedAt" to serverTs,
        "$userReqPath/rejectionReason" to cleanReason,
        "$userReqPath/activationAt" to 0L,
        "$userReqPath/activatedAt" to 0L,
        "$userReqPath/expiresAt" to 0L
    )
    val rejected = request.copy(
        status = PaymentStatus.REJECTED,
        reviewedAt = now,
        reviewedByUid = uid,
        rejectionReason = cleanReason,
        activatedAt = 0L,
        expiresAt = 0L
    )
    val (changePath, changeMap) = changeEntry(
        "REJECT_PAYMENT",
        rejected.appName.ifBlank { rejected.appId },
        "Rejected UTR ${rejected.utrNumber.ifBlank { "N/A" }}",
        uid
    )
    updates[changePath] = changeMap
    return dbClient.applyMultiPathUpdate(updates).map { rejected }
  }

  suspend fun revokeAccess(request: PaymentRequest): Result<PaymentRequest> {
    val uid = requireOwnerUid().getOrElse { return Result.failure(it) }
    if (request.id.isBlank() || request.userId.isBlank() || request.appId.isBlank()) {
      return Result.failure(IllegalArgumentException("Invalid payment request record (missing requestId, userId, or appId)."))
    }
    val now = clock()
    val serverTs = dbClient.serverTimestampValue()
    val reqPath = "${DarkMaskConstants.NODE_PAYMENT_REQUESTS}/${request.id}"
    val userReqPath = "${DarkMaskConstants.NODE_USER_PAYMENT_REQUESTS}/${request.userId}/${request.id}"
    val purchasePath = "${DarkMaskConstants.NODE_USER_PURCHASES}/${request.userId}/${request.appId}"

    val updates = linkedMapOf<String, Any?>(
        "$reqPath/status" to PaymentStatus.REVOKED.key,
        "$reqPath/reviewedByUid" to uid,
        "$reqPath/reviewedAt" to serverTs,
        "$reqPath/revokedAt" to serverTs,
        "$userReqPath/status" to PaymentStatus.REVOKED.key,
        "$userReqPath/reviewedByUid" to uid,
        "$userReqPath/reviewedAt" to serverTs,
        "$userReqPath/revokedAt" to serverTs,
        "$purchasePath/appId" to request.appId,
        "$purchasePath/status" to PaymentStatus.REVOKED.key,
        "$purchasePath/revoked" to true,
        "$purchasePath/expiresAt" to serverTs,
        "$purchasePath/updatedAt" to serverTs,
        "$purchasePath/approvedByUid" to uid
    )
    val revoked = request.copy(
        status = PaymentStatus.REVOKED,
        reviewedAt = now,
        reviewedByUid = uid,
        revokedAt = now
    )
    val (changePath, changeMap) = changeEntry(
        "REVOKE_ACCESS",
        revoked.appName.ifBlank { revoked.appId },
        "Access revoked for ${revoked.userId.take(8)}",
        uid
    )
    updates[changePath] = changeMap
    return dbClient.applyMultiPathUpdate(updates).map { revoked }
  }

  suspend fun refreshSystemConfig(): Result<MainAiSystemConfig> {
    requireOwnerUid().getOrElse { return Result.failure(it) }
    return dbClient.fetchSystemConfig()
  }

  suspend fun saveAiMaintenance(rawConfig: AiMaintenanceConfig): Result<AiMaintenanceConfig> {
    val uid = requireOwnerUid().getOrElse { return Result.failure(it) }
    val normalized = rawConfig.copy(
        title = rawConfig.title.trim(),
        description = rawConfig.description.trim(),
        estimatedReopenAt = rawConfig.estimatedReopenAt.trim(),
        statusLabel = rawConfig.statusLabel.trim().ifBlank {
          if (rawConfig.enabled) "Under Maintenance" else "Operational"
        },
        updatedAt = clock(),
        updatedByUid = uid
    )
    val error = StoreValidators.validateAiMaintenance(normalized)
    if (error != null) return Result.failure(IllegalArgumentException(error))

    val updates = linkedMapOf<String, Any?>()
    updates.putAll(normalized.toFieldUpdates())
    val (changePath, changeMap) = changeEntry(
        if (normalized.enabled) "AI_MAINTENANCE_ON" else "AI_MAINTENANCE_OFF",
        DarkMaskConstants.DEFAULT_AI_NAME,
        if (normalized.enabled) "Full AI maintenance ENABLED (${normalized.statusLabel})" else "Full AI operational",
        uid
    )
    updates[changePath] = changeMap
    return dbClient.applyMultiPathUpdate(updates).map { normalized }
  }

  suspend fun saveAiBranding(rawConfig: AiBrandingConfig): Result<AiBrandingConfig> {
    val uid = requireOwnerUid().getOrElse { return Result.failure(it) }
    val normalized = rawConfig.copy(
        appName = rawConfig.appName.trim(),
        tagline = rawConfig.tagline.trim(),
        logoUrl = rawConfig.logoUrl.trim(),
        iconUrl = rawConfig.iconUrl.trim(),
        updatedAt = clock(),
        updatedByUid = uid
    )
    val error = StoreValidators.validateAiBranding(normalized)
    if (error != null) return Result.failure(IllegalArgumentException(error))

    val updates = linkedMapOf<String, Any?>()
    updates.putAll(normalized.toFieldUpdates())
    val (changePath, changeMap) = changeEntry(
        "AI_BRANDING_UPDATE",
        normalized.appName,
        "Updated main AI branding",
        uid
    )
    updates[changePath] = changeMap
    return dbClient.applyMultiPathUpdate(updates).map { normalized }
  }

  suspend fun saveAiUpdate(rawConfig: AiUpdateConfig): Result<AiUpdateConfig> {
    val uid = requireOwnerUid().getOrElse { return Result.failure(it) }
    val normalized = normalizeAiUpdate(rawConfig, uid, publishedAtOverride = rawConfig.publishedAt)
    val error = StoreValidators.validateAiUpdate(normalized, forPublish = false)
    if (error != null) return Result.failure(IllegalArgumentException(error))

    val updates = linkedMapOf<String, Any?>()
    updates.putAll(normalized.toFieldUpdates())
    val detail = buildString {
      append("v${normalized.latestVersion.ifBlank { "—" }}")
      if (normalized.latestVersionCode > 0) append(" (${normalized.latestVersionCode})")
      if (normalized.forceUpdate) append(" • FORCE")
      else if (normalized.enabled) append(" • ENABLED")
      else append(" • DISABLED")
    }
    val (changePath, changeMap) = changeEntry(
        "AI_UPDATE_CONFIG",
        DarkMaskConstants.DEFAULT_AI_NAME,
        detail,
        uid
    )
    updates[changePath] = changeMap
    return dbClient.applyMultiPathUpdate(updates).map { normalized }
  }

  suspend fun publishAiUpdate(rawConfig: AiUpdateConfig): Result<AiUpdateConfig> {
    val uid = requireOwnerUid().getOrElse { return Result.failure(it) }
    val now = clock()
    val normalized = normalizeAiUpdate(
        rawConfig.copy(enabled = true),
        uid,
        publishedAtOverride = now
    )
    val error = StoreValidators.validateAiUpdate(normalized, forPublish = true)
    if (error != null) return Result.failure(IllegalArgumentException(error))

    val updates = linkedMapOf<String, Any?>()
    updates.putAll(normalized.toFieldUpdates())
    val mode = if (normalized.forceUpdate) "FORCE UPDATE" else "OPTIONAL UPDATE"
    val (changePath, changeMap) = changeEntry(
        "AI_UPDATE_PUBLISH",
        DarkMaskConstants.DEFAULT_AI_NAME,
        "Published v${normalized.latestVersion} (${normalized.latestVersionCode}) • $mode",
        uid
    )
    updates[changePath] = changeMap
    return dbClient.applyMultiPathUpdate(updates).map { normalized }
  }

  suspend fun disableAiUpdate(currentConfig: AiUpdateConfig): Result<AiUpdateConfig> {
    val uid = requireOwnerUid().getOrElse { return Result.failure(it) }
    val normalized = currentConfig.copy(
        enabled = false,
        forceUpdate = false,
        updatedAt = clock(),
        updatedByUid = uid
    )
    val updates = linkedMapOf<String, Any?>()
    updates.putAll(normalized.toFieldUpdates())
    val (changePath, changeMap) = changeEntry(
        "AI_UPDATE_DISABLE",
        DarkMaskConstants.DEFAULT_AI_NAME,
        "Disabled update prompts (v${normalized.latestVersion.ifBlank { "—" }})",
        uid
    )
    updates[changePath] = changeMap
    return dbClient.applyMultiPathUpdate(updates).map { normalized }
  }

  private fun normalizeAiUpdate(
      rawConfig: AiUpdateConfig,
      uid: String,
      publishedAtOverride: Long
  ): AiUpdateConfig = rawConfig.copy(
      latestVersion = rawConfig.latestVersion.trim(),
      latestVersionCode = rawConfig.latestVersionCode.coerceAtLeast(0),
      updateTitle = rawConfig.updateTitle.trim(),
      updateDescription = rawConfig.updateDescription.trim(),
      releaseNotes = rawConfig.releaseNotes.trim(),
      apkDownloadUrl = rawConfig.apkDownloadUrl.trim(),
      publishedAt = publishedAtOverride.coerceAtLeast(0L),
      apkFileName = rawConfig.apkFileName.trim(),
      apkFileSizeBytes = rawConfig.apkFileSizeBytes.coerceAtLeast(0L),
      apkPackageName = rawConfig.apkPackageName.trim(),
      apkSha256 = rawConfig.apkSha256.trim(),
      updatedAt = clock(),
      updatedByUid = uid
  )

  companion object {
    fun computeMetrics(snapshot: AdminDatabaseSnapshot): DashboardMetrics {
      val featuredCount = snapshot.publishedApps.count { it.featured || snapshot.featuredIds.contains(it.id) }
      return DashboardMetrics(
          totalApps = snapshot.publishedApps.size + snapshot.draftApps.size,
          publishedApps = snapshot.publishedApps.size,
          draftApps = snapshot.draftApps.size,
          totalCategories = snapshot.categories.size,
          enabledCategories = snapshot.categories.count { it.enabled },
          featuredApps = featuredCount,
          storeStatus = snapshot.storeSettings.status
      )
    }
  }
}

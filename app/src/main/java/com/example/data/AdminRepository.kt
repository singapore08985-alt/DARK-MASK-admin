package com.example.data

import com.darkmask.core.AiBrandingConfig
import com.darkmask.core.AiMaintenanceConfig
import com.darkmask.core.AiUpdateConfig
import com.darkmask.core.DarkMaskConstants
import com.darkmask.core.MainAiSystemConfig
import com.darkmask.core.RecentChange
import com.darkmask.core.StoreApp
import com.darkmask.core.StoreCategory
import com.darkmask.core.StoreSettings
import com.darkmask.core.StoreStatus
import com.darkmask.core.StoreValidators
import com.darkmask.core.SubscriptionPlan
import kotlinx.coroutines.flow.Flow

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
    val uid = authClient.currentUserUid()
    return if (StoreValidators.isAuthorizedAdmin(uid)) {
      Result.success(uid!!)
    } else {
      Result.failure(SecurityException("Access Denied: authorized owner session required."))
    }
  }

  private fun changeEntry(action: String, target: String, details: String, actorUid: String): Pair<String, Map<String, Any>> {
    val now = clock()
    val id = "chg_$now"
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
    val appId = rawApp.id.ifBlank { StoreValidators.sanitizeFirebaseKey(rawApp.name) + "_" + (clock() % 10000) }
    val app = rawApp.copy(
        id = appId,
        publishStatus = DarkMaskConstants.PUBLISH_STATUS_DRAFT,
        currency = DarkMaskConstants.CURRENCY_CODE,
        updatedAt = clock(),
        updatedByUid = uid
    )
    val validationError = StoreValidators.validateAppForSave(app, requireDownloadUrl = false)
    if (validationError != null) return Result.failure(IllegalArgumentException(validationError))

    val updates = linkedMapOf<String, Any?>(
        "${DarkMaskConstants.NODE_DRAFT_APPS}/$appId" to app.toMap(),
        "${DarkMaskConstants.NODE_PUBLISHED_APPS}/$appId" to null,
        "${DarkMaskConstants.NODE_FEATURED_APPS}/$appId" to null
    )
    val (changePath, changeMap) = changeEntry("SAVE_DRAFT", app.name, "Saved draft v${app.version}", uid)
    updates[changePath] = changeMap

    return dbClient.applyMultiPathUpdate(updates).map { app }
  }

  suspend fun publishApp(rawApp: StoreApp): Result<StoreApp> {
    val uid = requireOwnerUid().getOrElse { return Result.failure(it) }
    val appId = rawApp.id.ifBlank { StoreValidators.sanitizeFirebaseKey(rawApp.name) + "_" + (clock() % 10000) }
    val app = rawApp.copy(
        id = appId,
        publishStatus = DarkMaskConstants.PUBLISH_STATUS_PUBLISHED,
        currency = DarkMaskConstants.CURRENCY_CODE,
        updatedAt = clock(),
        updatedByUid = uid
    )
    val validationError = StoreValidators.validateAppForSave(app, requireDownloadUrl = true)
    if (validationError != null) return Result.failure(IllegalArgumentException(validationError))

    val updates = linkedMapOf<String, Any?>(
        "${DarkMaskConstants.NODE_PUBLISHED_APPS}/$appId" to app.toMap(),
        "${DarkMaskConstants.NODE_DRAFT_APPS}/$appId" to null,
        "${DarkMaskConstants.NODE_FEATURED_APPS}/$appId" to if (app.featured) app.toMap() else null
    )
    val (changePath, changeMap) = changeEntry(
        "PUBLISH_APP",
        app.name,
        "Published v${app.version} (${if (app.isPaid) StoreValidators.formatInr(app.effectivePrice) else "Free"})",
        uid
    )
    updates[changePath] = changeMap

    return dbClient.applyMultiPathUpdate(updates).map { app }
  }

  suspend fun unpublishApp(app: StoreApp): Result<StoreApp> {
    val uid = requireOwnerUid().getOrElse { return Result.failure(it) }
    val draft = app.copy(
        publishStatus = DarkMaskConstants.PUBLISH_STATUS_DRAFT,
        featured = false,
        updatedAt = clock()
    )
    val updates = linkedMapOf<String, Any?>(
        "${DarkMaskConstants.NODE_DRAFT_APPS}/${app.id}" to draft.toMap(),
        "${DarkMaskConstants.NODE_PUBLISHED_APPS}/${app.id}" to null,
        "${DarkMaskConstants.NODE_FEATURED_APPS}/${app.id}" to null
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
        "${DarkMaskConstants.NODE_FEATURED_APPS}/${app.id}" to null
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
    val updated = app.copy(featured = featured, updatedAt = clock())
    val node = if (updated.isPublished) DarkMaskConstants.NODE_PUBLISHED_APPS else DarkMaskConstants.NODE_DRAFT_APPS
    val updates = linkedMapOf<String, Any?>(
        "$node/${updated.id}" to updated.toMap(),
        "${DarkMaskConstants.NODE_FEATURED_APPS}/${updated.id}" to if (featured && updated.isPublished) updated.toMap() else null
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
    val updated = app.copy(downloadEnabled = enabled, updatedAt = clock())
    val node = if (updated.isPublished) DarkMaskConstants.NODE_PUBLISHED_APPS else DarkMaskConstants.NODE_DRAFT_APPS
    val updates = linkedMapOf<String, Any?>(
        "$node/${updated.id}" to updated.toMap()
    )
    if (updated.isPublished && updated.featured) {
      updates["${DarkMaskConstants.NODE_FEATURED_APPS}/${updated.id}"] = updated.toMap()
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
    val updated = app.copy(
        isPaid = isPaid,
        price = if (isPaid) price.coerceAtLeast(0.0) else 0.0,
        discountPrice = if (isPaid) discountPrice.coerceAtLeast(0.0) else 0.0,
        purchaseAvailable = purchaseAvailable,
        currency = DarkMaskConstants.CURRENCY_CODE,
        subscriptionPlans = plans,
        updatedAt = clock()
    )
    val validationError = StoreValidators.validateAppForSave(
        updated,
        requireDownloadUrl = updated.isPublished
    )
    if (validationError != null) return Result.failure(IllegalArgumentException(validationError))

    val node = if (updated.isPublished) DarkMaskConstants.NODE_PUBLISHED_APPS else DarkMaskConstants.NODE_DRAFT_APPS
    val updates = linkedMapOf<String, Any?>(
        "$node/${updated.id}" to updated.toMap()
    )
    if (updated.isPublished && updated.featured) {
      updates["${DarkMaskConstants.NODE_FEATURED_APPS}/${updated.id}"] = updated.toMap()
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

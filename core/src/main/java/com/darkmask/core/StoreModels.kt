package com.darkmask.core

enum class StoreStatus(val label: String) {
  OPEN("Open"),
  CLOSED("Closed"),
  MAINTENANCE("Maintenance")
}

data class SubscriptionPlan(
    val id: String = "",
    val label: String = "",
    val durationDays: Int = 30,
    val price: Double = 0.0,
    val discountPrice: Double = 0.0,
    val enabled: Boolean = true
) {
  val effectivePrice: Double
    get() = if (discountPrice in 0.01..price && price > 0.0) discountPrice else price

  val hasDiscount: Boolean
    get() = price > 0.0 && discountPrice > 0.0 && discountPrice < price

  val discountPercent: Int
    get() = StoreValidators.calculateDiscountPercent(price, discountPrice)

  fun toMap(): Map<String, Any> = mapOf(
      "id" to id,
      "label" to label,
      "durationDays" to durationDays,
      "price" to price,
      "discountPrice" to discountPrice,
      "enabled" to enabled
  )

  companion object {
    fun fromMap(fallbackId: String, map: Map<*, *>): SubscriptionPlan {
      return SubscriptionPlan(
          id = (map["id"] as? String)?.takeIf { it.isNotBlank() } ?: fallbackId,
          label = (map["label"] as? String).orEmpty(),
          durationDays = map["durationDays"].toSafeInt(30).coerceAtLeast(1),
          price = map["price"].toSafeDouble(0.0).coerceAtLeast(0.0),
          discountPrice = map["discountPrice"].toSafeDouble(0.0).coerceAtLeast(0.0),
          enabled = map["enabled"] as? Boolean ?: true
      )
    }
  }
}

data class StoreApp(
    val id: String = "",
    val name: String = "",
    val logoUrl: String = "",
    val description: String = "",
    val version: String = "1.0.0",
    val category: String = "",
    val price: Double = 0.0,
    val discountPrice: Double = 0.0,
    val apkDownloadUrl: String = "",
    val isPaid: Boolean = false,
    val featured: Boolean = false,
    val publishStatus: String = DarkMaskConstants.PUBLISH_STATUS_DRAFT,
    val downloadEnabled: Boolean = true,
    val purchaseAvailable: Boolean = true,
    val currency: String = DarkMaskConstants.CURRENCY_CODE,
    val subscriptionPlans: List<SubscriptionPlan> = emptyList(),
    val updatedAt: Long = 0L
) {
  val isPublished: Boolean
    get() = publishStatus == DarkMaskConstants.PUBLISH_STATUS_PUBLISHED

  val effectivePrice: Double
    get() = if (!isPaid) 0.0
    else if (discountPrice > 0.0 && discountPrice < price) discountPrice
    else price

  val hasDiscount: Boolean
    get() = isPaid && price > 0.0 && discountPrice > 0.0 && discountPrice < price

  val discountPercent: Int
    get() = if (isPaid) StoreValidators.calculateDiscountPercent(price, discountPrice) else 0

  fun toMap(): Map<String, Any> = mapOf(
      "id" to id,
      "name" to name.trim(),
      "logoUrl" to logoUrl.trim(),
      "description" to description.trim(),
      "version" to version.trim().ifBlank { "1.0.0" },
      "category" to category.trim(),
      "price" to if (isPaid) price.coerceAtLeast(0.0) else 0.0,
      "discountPrice" to if (isPaid) discountPrice.coerceAtLeast(0.0) else 0.0,
      "apkDownloadUrl" to apkDownloadUrl.trim(),
      "isPaid" to isPaid,
      "featured" to featured,
      "publishStatus" to publishStatus,
      "downloadEnabled" to downloadEnabled,
      "purchaseAvailable" to purchaseAvailable,
      "currency" to DarkMaskConstants.CURRENCY_CODE,
      "subscriptionPlans" to subscriptionPlans.associate { it.id to it.toMap() },
      "updatedAt" to updatedAt
  )

  companion object {
    fun fromMap(fallbackId: String, map: Map<*, *>): StoreApp {
      val plansRaw = map["subscriptionPlans"]
      val parsedPlans = when (plansRaw) {
        is Map<*, *> -> plansRaw.entries.mapNotNull { (k, v) ->
          (v as? Map<*, *>)?.let { SubscriptionPlan.fromMap(k?.toString().orEmpty(), it) }
        }.sortedBy { it.durationDays }
        is List<*> -> plansRaw.mapIndexedNotNull { index, v ->
          (v as? Map<*, *>)?.let { SubscriptionPlan.fromMap("plan_$index", it) }
        }.sortedBy { it.durationDays }
        else -> emptyList()
      }
      return StoreApp(
          id = (map["id"] as? String)?.takeIf { it.isNotBlank() } ?: fallbackId,
          name = (map["name"] as? String).orEmpty(),
          logoUrl = (map["logoUrl"] as? String).orEmpty(),
          description = (map["description"] as? String).orEmpty(),
          version = (map["version"] as? String)?.takeIf { it.isNotBlank() } ?: "1.0.0",
          category = (map["category"] as? String).orEmpty(),
          price = map["price"].toSafeDouble(0.0).coerceAtLeast(0.0),
          discountPrice = map["discountPrice"].toSafeDouble(0.0).coerceAtLeast(0.0),
          apkDownloadUrl = (map["apkDownloadUrl"] as? String).orEmpty(),
          isPaid = map["isPaid"] as? Boolean ?: false,
          featured = map["featured"] as? Boolean ?: false,
          publishStatus = (map["publishStatus"] as? String)?.takeIf { it.isNotBlank() }
              ?: DarkMaskConstants.PUBLISH_STATUS_DRAFT,
          downloadEnabled = map["downloadEnabled"] as? Boolean ?: true,
          purchaseAvailable = map["purchaseAvailable"] as? Boolean ?: true,
          currency = (map["currency"] as? String)?.takeIf { it.isNotBlank() }
              ?: DarkMaskConstants.CURRENCY_CODE,
          subscriptionPlans = parsedPlans,
          updatedAt = map["updatedAt"].toSafeLong(0L)
      )
    }
  }
}

data class StoreCategory(
    val id: String = "",
    val name: String = "",
    val icon: String = "apps",
    val enabled: Boolean = true,
    val updatedAt: Long = 0L
) {
  fun toMap(): Map<String, Any> = mapOf(
      "id" to id,
      "name" to name.trim(),
      "icon" to icon.trim().ifBlank { "apps" },
      "enabled" to enabled,
      "updatedAt" to updatedAt
  )

  companion object {
    fun fromMap(fallbackId: String, map: Map<*, *>): StoreCategory {
      return StoreCategory(
          id = (map["id"] as? String)?.takeIf { it.isNotBlank() } ?: fallbackId,
          name = (map["name"] as? String).orEmpty(),
          icon = (map["icon"] as? String)?.takeIf { it.isNotBlank() } ?: "apps",
          enabled = map["enabled"] as? Boolean ?: true,
          updatedAt = map["updatedAt"].toSafeLong(0L)
      )
    }
  }
}

data class StoreSettings(
    val storeName: String = DarkMaskConstants.DEFAULT_STORE_NAME,
    val storeLogoUrl: String = "",
    val homeBannerUrl: String = "",
    val announcementMessage: String = "",
    val maintenanceMode: Boolean = false,
    val storeOpen: Boolean = true,
    val downloadsEnabled: Boolean = true,
    val storeDescription: String = DarkMaskConstants.DEFAULT_STORE_DESCRIPTION,
    val updatedAt: Long = 0L
) {
  val status: StoreStatus
    get() = when {
      maintenanceMode -> StoreStatus.MAINTENANCE
      !storeOpen -> StoreStatus.CLOSED
      else -> StoreStatus.OPEN
    }

  fun toMap(): Map<String, Any> = mapOf(
      "storeName" to storeName.trim().ifBlank { DarkMaskConstants.DEFAULT_STORE_NAME },
      "storeLogoUrl" to storeLogoUrl.trim(),
      "homeBannerUrl" to homeBannerUrl.trim(),
      "announcementMessage" to announcementMessage.trim(),
      "maintenanceMode" to maintenanceMode,
      "storeOpen" to storeOpen,
      "downloadsEnabled" to downloadsEnabled,
      "storeDescription" to storeDescription.trim(),
      "updatedAt" to updatedAt
  )

  companion object {
    fun fromMap(map: Map<*, *>): StoreSettings {
      return StoreSettings(
          storeName = (map["storeName"] as? String)?.takeIf { it.isNotBlank() }
              ?: DarkMaskConstants.DEFAULT_STORE_NAME,
          storeLogoUrl = (map["storeLogoUrl"] as? String).orEmpty(),
          homeBannerUrl = (map["homeBannerUrl"] as? String).orEmpty(),
          announcementMessage = (map["announcementMessage"] as? String).orEmpty(),
          maintenanceMode = map["maintenanceMode"] as? Boolean ?: false,
          storeOpen = map["storeOpen"] as? Boolean ?: true,
          downloadsEnabled = map["downloadsEnabled"] as? Boolean ?: true,
          storeDescription = (map["storeDescription"] as? String)
              ?: DarkMaskConstants.DEFAULT_STORE_DESCRIPTION,
          updatedAt = map["updatedAt"].toSafeLong(0L)
      )
    }
  }
}

data class RecentChange(
    val id: String = "",
    val action: String = "",
    val target: String = "",
    val details: String = "",
    val timestamp: Long = 0L,
    val actorUid: String = ""
) {
  fun toMap(): Map<String, Any> = mapOf(
      "id" to id,
      "action" to action,
      "target" to target,
      "details" to details,
      "timestamp" to timestamp,
      "actorUid" to actorUid
  )

  companion object {
    fun fromMap(fallbackId: String, map: Map<*, *>): RecentChange {
      return RecentChange(
          id = (map["id"] as? String)?.takeIf { it.isNotBlank() } ?: fallbackId,
          action = (map["action"] as? String).orEmpty(),
          target = (map["target"] as? String).orEmpty(),
          details = (map["details"] as? String).orEmpty(),
          timestamp = map["timestamp"].toSafeLong(0L),
          actorUid = (map["actorUid"] as? String).orEmpty()
      )
    }
  }
}

private fun Any?.toSafeDouble(default: Double): Double = when (this) {
  is Number -> this.toDouble()
  is String -> this.toDoubleOrNull() ?: default
  else -> default
}

private fun Any?.toSafeInt(default: Int): Int = when (this) {
  is Number -> this.toInt()
  is String -> this.toIntOrNull() ?: default
  else -> default
}

private fun Any?.toSafeLong(default: Long): Long = when (this) {
  is Number -> this.toLong()
  is String -> this.toLongOrNull() ?: default
  else -> default
}

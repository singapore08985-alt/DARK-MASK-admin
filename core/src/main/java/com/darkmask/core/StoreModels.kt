package com.darkmask.core

import java.util.Locale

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
    val shortDescription: String = "",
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
    val developerName: String = "Infotech Success",
    val fileSize: String = "—",
    val rating: Double = 0.0,
    val ratingCount: Int = 0,
    val downloads: Int = 0,
    val screenshots: List<String> = emptyList(),
    val updateNotes: String = "",
    val hasProtectedDownload: Boolean = false,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val updatedByUid: String = ""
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

  /**
   * Writes dual-schema fields so updates from the Admin APK work seamlessly in both
   * the existing Infotech Success App Store web/app schema (`title`, `iconUrl`,
   * `downloadUrl`, `fullDescription`, `published`) and the Admin APK schema.
   */
  fun toMap(includeDownloadUrlInPublic: Boolean = true): Map<String, Any> {
    val cleanName = name.trim()
    val cleanLogo = logoUrl.trim()
    val cleanDesc = description.trim()
    val cleanShort = shortDescription.trim().ifBlank { cleanDesc.take(120) }
    val cleanUrl = if (includeDownloadUrlInPublic) apkDownloadUrl.trim() else ""
    val protectedFlag = hasProtectedDownload || (isPaid && apkDownloadUrl.trim().isNotEmpty())
    val cleanVersion = version.trim().ifBlank { "1.0.0" }
    val cleanCat = category.trim()
    val cleanPrice = if (isPaid) price.coerceAtLeast(0.0) else 0.0
    val cleanDiscount = if (isPaid) discountPrice.coerceAtLeast(0.0) else 0.0
    val effectiveCreatedAt = if (createdAt > 0L) createdAt else updatedAt

    val safePlansMap = linkedMapOf<String, Map<String, Any>>()
    subscriptionPlans.forEachIndexed { index, plan ->
      val baseKey = StoreValidators.sanitizeFirebaseKey(
          plan.id.ifBlank { "plan_${plan.durationDays}d_${index + 1}" }
      )
      var key = baseKey
      var suffix = 2
      while (safePlansMap.containsKey(key)) {
        key = "${baseKey}_$suffix"
        suffix++
      }
      safePlansMap[key] = plan.copy(id = key).toMap()
    }

    return linkedMapOf(
        // Admin APK schema fields
        "id" to id,
        "name" to cleanName,
        "logoUrl" to cleanLogo,
        "description" to cleanDesc,
        "version" to cleanVersion,
        "category" to cleanCat,
        "price" to cleanPrice,
        "discountPrice" to cleanDiscount,
        "apkDownloadUrl" to cleanUrl,
        "hasProtectedDownload" to protectedFlag,
        "isPaid" to isPaid,
        "featured" to featured,
        "publishStatus" to publishStatus,
        "downloadEnabled" to downloadEnabled,
        "purchaseAvailable" to purchaseAvailable,
        "currency" to DarkMaskConstants.CURRENCY_CODE,
        "subscriptionPlans" to safePlansMap,
        // Existing Infotech Success App Store live database schema fields
        "title" to cleanName,
        "iconUrl" to cleanLogo,
        "downloadUrl" to cleanUrl,
        "shortDescription" to cleanShort,
        "fullDescription" to cleanDesc,
        "published" to isPublished,
        "developerName" to developerName.ifBlank { "Infotech Success" },
        "fileSize" to fileSize.ifBlank { "—" },
        "rating" to rating,
        "ratingCount" to ratingCount,
        "downloads" to downloads,
        "screenshots" to screenshots,
        "updateNotes" to updateNotes,
        "createdAt" to effectiveCreatedAt,
        "updatedAt" to updatedAt,
        "updatedByUid" to updatedByUid.ifBlank { DarkMaskConstants.AUTHORIZED_ADMIN_UID }
    )
  }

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

      val resolvedName = firstNonBlank(map["name"], map["title"])
      val resolvedLogo = firstNonBlank(map["logoUrl"], map["iconUrl"])
      val resolvedUrl = firstNonBlank(map["apkDownloadUrl"], map["downloadUrl"])
      val resolvedShort = (map["shortDescription"] as? String).orEmpty()
      val resolvedDesc = firstNonBlank(map["description"], map["fullDescription"], resolvedShort)

      val rawPrice = map["price"]
      val numericPrice = parsePriceValue(rawPrice)
      val numericDiscount = parsePriceValue(map["discountPrice"])
      val resolvedIsPaid = when (val paidFlag = map["isPaid"]) {
        is Boolean -> paidFlag
        else -> numericPrice > 0.0 ||
            (rawPrice is String && rawPrice.isNotBlank() && !rawPrice.equals("Free", ignoreCase = true))
      }

      val resolvedPublishStatus = when (val statusStr = map["publishStatus"] as? String) {
        DarkMaskConstants.PUBLISH_STATUS_PUBLISHED,
        DarkMaskConstants.PUBLISH_STATUS_DRAFT -> statusStr
        else -> if (map["published"] as? Boolean == true) {
          DarkMaskConstants.PUBLISH_STATUS_PUBLISHED
        } else {
          DarkMaskConstants.PUBLISH_STATUS_DRAFT
        }
      }

      val parsedScreenshots = when (val raw = map["screenshots"]) {
        is List<*> -> raw.mapNotNull { it?.toString()?.takeIf { s -> s.isNotBlank() } }
        is Map<*, *> -> raw.values.mapNotNull { it?.toString()?.takeIf { s -> s.isNotBlank() } }
        else -> emptyList()
      }

      return StoreApp(
          id = (map["id"] as? String)?.takeIf { it.isNotBlank() } ?: fallbackId,
          name = resolvedName,
          logoUrl = resolvedLogo,
          description = resolvedDesc,
          shortDescription = resolvedShort,
          version = (map["version"] as? String)?.takeIf { it.isNotBlank() } ?: "1.0.0",
          category = (map["category"] as? String).orEmpty(),
          price = numericPrice.coerceAtLeast(0.0),
          discountPrice = numericDiscount.coerceAtLeast(0.0),
          apkDownloadUrl = resolvedUrl,
          isPaid = resolvedIsPaid,
          featured = map["featured"] as? Boolean ?: false,
          publishStatus = resolvedPublishStatus,
          downloadEnabled = map["downloadEnabled"] as? Boolean ?: true,
          purchaseAvailable = map["purchaseAvailable"] as? Boolean ?: true,
          currency = (map["currency"] as? String)?.takeIf { it.isNotBlank() }
              ?: DarkMaskConstants.CURRENCY_CODE,
          subscriptionPlans = parsedPlans,
          developerName = (map["developerName"] as? String)?.takeIf { it.isNotBlank() }
              ?: "Infotech Success",
          fileSize = (map["fileSize"] as? String)?.takeIf { it.isNotBlank() } ?: "—",
          rating = map["rating"].toSafeDouble(0.0),
          ratingCount = map["ratingCount"].toSafeInt(0),
          downloads = map["downloads"].toSafeInt(0),
          screenshots = parsedScreenshots,
          updateNotes = (map["updateNotes"] as? String).orEmpty(),
          hasProtectedDownload = map["hasProtectedDownload"] as? Boolean ?: false,
          createdAt = map["createdAt"].toSafeLong(0L),
          updatedAt = map["updatedAt"].toSafeLong(0L),
          updatedByUid = (map["updatedByUid"] as? String).orEmpty()
      )
    }

    private fun firstNonBlank(vararg values: Any?): String {
      return values.firstNotNullOfOrNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }.orEmpty()
    }

    private fun parsePriceValue(raw: Any?): Double = when (raw) {
      is Number -> raw.toDouble()
      is String -> {
        val cleaned = raw.trim()
        if (cleaned.isEmpty() || cleaned.equals("free", ignoreCase = true)) {
          0.0
        } else {
          cleaned.replace("₹", "").replace(",", "").replace("INR", "", ignoreCase = true)
              .trim().toDoubleOrNull() ?: 0.0
        }
      }
      else -> 0.0
    }
  }
}

data class StoreCategory(
    val id: String = "",
    val name: String = "",
    val slug: String = "",
    val icon: String = "apps",
    val enabled: Boolean = true,
    val isDefault: Boolean = false,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
  fun toMap(): Map<String, Any> {
    val cleanName = name.trim()
    val resolvedSlug = slug.ifBlank {
      cleanName.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "-").trim('-')
    }
    return mapOf(
        "id" to id,
        "name" to cleanName,
        "slug" to resolvedSlug,
        "icon" to icon.trim().ifBlank { "apps" },
        "enabled" to enabled,
        "isDefault" to isDefault,
        "createdAt" to if (createdAt > 0L) createdAt else updatedAt,
        "updatedAt" to updatedAt
    )
  }

  companion object {
    fun fromMap(fallbackId: String, map: Map<*, *>): StoreCategory {
      val name = (map["name"] as? String).orEmpty()
      val slug = (map["slug"] as? String).orEmpty()
      val explicitIcon = (map["icon"] as? String)?.takeIf { it.isNotBlank() }
      val inferredIcon = explicitIcon ?: inferIconFromKey(slug.ifBlank { name })
      return StoreCategory(
          id = (map["id"] as? String)?.takeIf { it.isNotBlank() } ?: fallbackId,
          name = name,
          slug = slug,
          icon = inferredIcon,
          enabled = map["enabled"] as? Boolean ?: true,
          isDefault = map["isDefault"] as? Boolean ?: false,
          createdAt = map["createdAt"].toSafeLong(0L),
          updatedAt = map["updatedAt"].toSafeLong(0L)
      )
    }

    private fun inferIconFromKey(raw: String): String {
      val lower = raw.lowercase(Locale.US)
      return when {
        lower.contains("ai") -> "ai"
        lower.contains("vpn") || lower.contains("sec") -> "security"
        lower.contains("gam") -> "games"
        lower.contains("tool") -> "tools"
        lower.contains("util") -> "utilities"
        lower.contains("media") || lower.contains("video") -> "media"
        lower.contains("edu") -> "education"
        lower.contains("fin") -> "finance"
        lower.contains("code") || lower.contains("dev") -> "code"
        else -> "apps"
      }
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

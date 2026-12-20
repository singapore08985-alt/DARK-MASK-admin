package com.darkmask.core

import java.net.URI
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

object StoreValidators {

  val CATEGORY_ICON_KEYS: List<Pair<String, String>> = listOf(
      "apps" to "Apps",
      "ai" to "AI",
      "tools" to "Tools",
      "security" to "Security",
      "productivity" to "Productivity",
      "games" to "Games",
      "media" to "Media",
      "education" to "Education",
      "cloud" to "Cloud",
      "code" to "Code",
      "finance" to "Finance",
      "utilities" to "Utilities"
  )

  fun isValidOptionalHttpsUrl(rawUrl: String): Boolean {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return true
    return isValidRequiredHttpsUrl(trimmed)
  }

  fun isValidRequiredHttpsUrl(rawUrl: String): Boolean {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return false
    if (!trimmed.startsWith("https://", ignoreCase = true)) return false
    return runCatching {
      val uri = URI(trimmed)
      val host = uri.host
      uri.scheme.equals("https", ignoreCase = true) && !host.isNullOrBlank() && host.contains('.')
    }.getOrDefault(false)
  }

  fun calculateDiscountPercent(originalPrice: Double, discountPrice: Double): Int {
    if (originalPrice <= 0.0 || discountPrice <= 0.0 || discountPrice >= originalPrice) return 0
    return (((originalPrice - discountPrice) / originalPrice) * 100.0).roundToInt().coerceIn(1, 99)
  }

  fun formatInr(amount: Double): String {
    if (amount <= 0.0) return "Free"
    val locale = Locale.forLanguageTag("en-IN")
    val formatter = NumberFormat.getNumberInstance(locale)
    val isWhole = amount % 1.0 == 0.0
    formatter.minimumFractionDigits = if (isWhole) 0 else 2
    formatter.maximumFractionDigits = if (isWhole) 0 else 2
    return "${DarkMaskConstants.CURRENCY_SYMBOL}${formatter.format(amount)}"
  }

  fun sanitizeFirebaseKey(raw: String): String {
    val cleaned = raw.trim().lowercase(Locale.US)
        .replace(Regex("[.$#\\[\\]/\\s]+"), "_")
        .replace(Regex("[^a-z0-9_-]"), "")
        .trim('_', '-')
    return cleaned.take(48).ifBlank { "item_${System.currentTimeMillis()}" }
  }

  fun validateAppForSave(app: StoreApp, requireDownloadUrl: Boolean): String? {
    if (app.name.trim().length < 2) return "App name must be at least 2 characters."
    if (app.version.trim().isEmpty()) return "Version is required (e.g., 1.0.0)."
    if (app.category.trim().isEmpty()) return "Select or enter a category."
    if (!isValidOptionalHttpsUrl(app.logoUrl)) {
      return "Logo URL must be a valid https:// link."
    }
    if (requireDownloadUrl && !isValidRequiredHttpsUrl(app.apkDownloadUrl)) {
      return "Published apps require a valid https:// APK download URL."
    }
    if (!requireDownloadUrl && !isValidOptionalHttpsUrl(app.apkDownloadUrl)) {
      return "APK download URL must start with https://."
    }
    if (app.isPaid) {
      if (app.price < 0.0) return "Price cannot be negative."
      if (app.discountPrice < 0.0) return "Discount price cannot be negative."
      if (app.discountPrice > 0.0 && app.price > 0.0 && app.discountPrice >= app.price) {
        return "Discount price must be less than original price."
      }
      if (app.price == 0.0 && app.subscriptionPlans.none { it.enabled && it.effectivePrice > 0.0 }) {
        return "Paid apps need a base price or at least one active INR plan."
      }
    }
    return null
  }

  fun isAuthorizedAdmin(uid: String?): Boolean {
    return !uid.isNullOrBlank() && uid == DarkMaskConstants.AUTHORIZED_ADMIN_UID
  }

  fun validateAiMaintenance(config: AiMaintenanceConfig): String? {
    if (config.title.trim().length < 2) {
      return "Maintenance title must be at least 2 characters."
    }
    if (config.statusLabel.trim().length < 2) {
      return "Status label must be at least 2 characters."
    }
    if (config.enabled && config.description.trim().isEmpty()) {
      return "Add a brief maintenance description for users before enabling."
    }
    return null
  }

  fun validateAiBranding(config: AiBrandingConfig): String? {
    if (config.appName.trim().length < 2) {
      return "Main AI name must be at least 2 characters."
    }
    if (!isValidOptionalHttpsUrl(config.logoUrl)) {
      return "Logo URL must be a valid https:// link."
    }
    if (!isValidOptionalHttpsUrl(config.iconUrl)) {
      return "Icon URL must be a valid https:// link."
    }
    return null
  }

  fun validateAiUpdate(config: AiUpdateConfig): String? {
    if ((config.notifyEnabled || config.forceUpdate) && config.latestVersion.trim().isEmpty()) {
      return "Latest version is required when update notifications or force update are enabled."
    }
    if ((config.notifyEnabled || config.forceUpdate) && config.title.trim().length < 2) {
      return "Update title is required when update notifications or force update are enabled."
    }
    if ((config.notifyEnabled || config.forceUpdate) && !isValidRequiredHttpsUrl(config.apkDownloadUrl)) {
      return "A valid https:// APK download URL is required when update notifications or force update are enabled."
    }
    if (!config.notifyEnabled && !config.forceUpdate && !isValidOptionalHttpsUrl(config.apkDownloadUrl)) {
      return "APK download URL must start with https://."
    }
    return null
  }

  fun presetPlans(
      day1Price: Double = 29.0,
      day7Price: Double = 149.0,
      day30Price: Double = 399.0
  ): List<SubscriptionPlan> = listOf(
      SubscriptionPlan(
          id = "plan_1_day",
          label = "1 Day Pass",
          durationDays = 1,
          price = day1Price,
          discountPrice = 0.0,
          enabled = true
      ),
      SubscriptionPlan(
          id = "plan_7_days",
          label = "7 Days Pro",
          durationDays = 7,
          price = day7Price,
          discountPrice = 0.0,
          enabled = true
      ),
      SubscriptionPlan(
          id = "plan_30_days",
          label = "30 Days Unlimited",
          durationDays = 30,
          price = day30Price,
          discountPrice = 0.0,
          enabled = true
      )
  )
}

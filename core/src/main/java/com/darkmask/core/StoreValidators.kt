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

  const val ADMIN_PACKAGE_NAME = "com.aistudio.darkmask.admwxq"
  const val PUBLIC_STORE_PACKAGE_NAME = "com.aistudio.darkmask.store"

  private val FORBIDDEN_UPDATE_URL_MARKERS = listOf(
      "com.aistudio.darkmask.admwxq",
      "com.aistudio.darkmask.store",
      "dark-mask-ai-admin",
      "darkmask-admin",
      "darkmask_admin",
      "dark-mask-ai-public-store",
      "publicstore-debug",
      "appstore-debug"
  )

  fun validateMainAiApkPackage(packageName: String?): String? {
    val clean = packageName?.trim().orEmpty()
    if (clean.isEmpty()) {
      return "Unable to read package name from the selected APK."
    }
    if (clean == ADMIN_PACKAGE_NAME) {
      return "Rejected: This is the Admin Panel APK ($ADMIN_PACKAGE_NAME), not the Main DARK MASK AI APK."
    }
    if (clean == PUBLIC_STORE_PACKAGE_NAME) {
      return "Rejected: This is the Infotech Success App Store APK ($PUBLIC_STORE_PACKAGE_NAME), not the Main DARK MASK AI APK."
    }
    return null
  }

  fun isForbiddenMainAiUrl(rawUrl: String): Boolean {
    val lower = rawUrl.trim().lowercase(Locale.US)
    return FORBIDDEN_UPDATE_URL_MARKERS.any { lower.contains(it) }
  }

  fun validateAiUpdate(config: AiUpdateConfig, forPublish: Boolean = false): String? {
    val requireLiveFields = forPublish || config.enabled || config.forceUpdate
    if (requireLiveFields && config.latestVersion.trim().isEmpty()) {
      return "Latest version name is required (e.g., 2.4.0)."
    }
    if (requireLiveFields && config.latestVersionCode <= 0) {
      return "Latest version code must be a positive number (e.g., 12)."
    }
    if (config.latestVersionCode < 0) {
      return "Latest version code cannot be negative."
    }
    if (requireLiveFields && config.updateTitle.trim().length < 2) {
      return "Update title must be at least 2 characters."
    }
    if (requireLiveFields && config.apkDownloadUrl.trim().isEmpty()) {
      return "Main AI APK download URL is required before enabling or publishing."
    }
    if (requireLiveFields && !isValidRequiredHttpsUrl(config.apkDownloadUrl)) {
      return "APK download URL must be a valid https:// link."
    }
    if (!requireLiveFields && !isValidOptionalHttpsUrl(config.apkDownloadUrl)) {
      return "APK download URL must start with https://."
    }
    if (config.apkDownloadUrl.isNotBlank() && isForbiddenMainAiUrl(config.apkDownloadUrl)) {
      return "Rejected: APK URL appears to reference the Admin or App Store APK. Use the actual Main AI APK URL."
    }
    if (config.apkPackageName.isNotBlank()) {
      validateMainAiApkPackage(config.apkPackageName)?.let { return it }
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

  private val UPI_ID_REGEX = Regex("^[a-zA-Z0-9._-]{2,64}@[a-zA-Z]{2,32}$")
  private val SAFE_DATA_IMAGE_REGEX = Regex("^data:image/(jpeg|jpg|png|webp);base64,[A-Za-z0-9+/=\\r\\n]+$")
  private val UTR_REGEX = Regex("^[A-Za-z0-9\\-_]{6,40}$")
  const val MAX_DATA_IMAGE_CHARS = 350_000

  fun isValidImageRef(rawUrl: String): Boolean {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return false
    if (trimmed.startsWith("https://", ignoreCase = true)) {
      return isValidRequiredHttpsUrl(trimmed)
    }
    if (trimmed.startsWith("data:image/", ignoreCase = true)) {
      return trimmed.length <= MAX_DATA_IMAGE_CHARS && SAFE_DATA_IMAGE_REGEX.matches(trimmed)
    }
    return false
  }

  fun isValidOptionalImageRef(rawUrl: String): Boolean {
    val trimmed = rawUrl.trim()
    return trimmed.isEmpty() || isValidImageRef(trimmed)
  }

  fun isValidUpiId(rawUpi: String): Boolean {
    val trimmed = rawUpi.trim()
    return trimmed.isNotEmpty() && UPI_ID_REGEX.matches(trimmed)
  }

  fun validatePaymentSettings(settings: PaymentSettings): String? {
    if (settings.enabled && settings.upiId.trim().isEmpty()) {
      return "Enter your UPI ID (e.g., sk-sefajultulla@fam) before enabling payments."
    }
    if (settings.upiId.isNotBlank() && !isValidUpiId(settings.upiId)) {
      return "Enter a valid UPI ID (example: name@bank or name@fam)."
    }
    if (!isValidOptionalImageRef(settings.qrImageUrl)) {
      return "QR code must be a valid https:// image URL or an uploaded JPEG/PNG/WebP image under 250 KB."
    }
    return null
  }

  fun validatePaymentSubmission(
      appId: String,
      planId: String,
      amountInr: Double,
      durationDays: Int,
      utr: String,
      screenshotUrl: String
  ): String? {
    if (appId.isBlank() || planId.isBlank()) {
      return "Select an app and subscription plan."
    }
    if (amountInr <= 0.0) {
      return "Payment amount must be greater than ₹0."
    }
    if (durationDays <= 0) {
      return "Selected plan duration must be at least 1 day."
    }
    val cleanUtr = utr.trim()
    if (!UTR_REGEX.matches(cleanUtr)) {
      return "Enter a valid UTR / Transaction ID (6–40 letters or digits)."
    }
    if (!isValidImageRef(screenshotUrl)) {
      return "Upload a payment screenshot (JPEG/PNG) or enter a valid https:// screenshot URL."
    }
    return null
  }
}

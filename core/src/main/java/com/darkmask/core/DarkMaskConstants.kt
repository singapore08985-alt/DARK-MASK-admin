package com.darkmask.core

object DarkMaskConstants {
  const val FIREBASE_PROJECT_ID = "dark-mask-ai-r"
  const val FIREBASE_DATABASE_URL = "https://dark-mask-ai-r-default-rtdb.firebaseio.com/"

  // Client-side UI gate only; true write/draft enforcement is in database.rules.json
  const val AUTHORIZED_ADMIN_UID = "N5ey5hz8abSKpLmhqGWFAeTwika2"

  const val NODE_DRAFT_APPS = "draftApps"
  const val NODE_PUBLISHED_APPS = "publishedApps"
  const val NODE_CATEGORIES = "categories"
  const val NODE_STORE_SETTINGS = "storeSettings"
  const val NODE_FEATURED_APPS = "featuredApps"
  const val NODE_RECENT_CHANGES = "recentChanges"
  const val NODE_SYSTEM_CONFIG = "systemConfig"
  const val SUBNODE_MAINTENANCE = "maintenance"
  const val SUBNODE_BRANDING = "branding"
  const val SUBNODE_UPDATE = "update"

  const val NODE_PAYMENT_SETTINGS = "paymentSettings"
  const val NODE_PAYMENT_REQUESTS = "paymentRequests"
  const val NODE_USER_PAYMENT_REQUESTS = "userPaymentRequests"
  const val NODE_USER_PURCHASES = "userPurchases"
  const val NODE_PROTECTED_DOWNLOADS = "protectedDownloads"

  const val CURRENCY_CODE = "INR"
  const val CURRENCY_SYMBOL = "₹"
  const val DEFAULT_UPI_ID = "sk-sefajultulla@fam"
  const val MS_PER_DAY = 86_400_000L

  const val PUBLISH_STATUS_DRAFT = "draft"
  const val PUBLISH_STATUS_PUBLISHED = "published"

  const val DEFAULT_STORE_NAME = "Infotech Success App Store"
  const val DEFAULT_STORE_DESCRIPTION =
      "Official DARK MASK AI distribution hub for verified Android apps and digital tools."
  const val DEFAULT_AI_NAME = "DARK MASK AI"
  const val DEFAULT_AI_TAGLINE = "Intelligent Assistant & Cyber Workspace"
}

package com.darkmask.core

/**
 * Models mirroring the existing DARK MASK AI `systemConfig` structure in
 * Firebase Realtime Database (`dark-mask-ai-r`).
 *
 * Uses targeted field-level updates via [toFieldUpdates] so saving one section
 * never overwrites unrelated keys maintained by the main DARK MASK AI app.
 */
data class AiMaintenanceConfig(
    val enabled: Boolean = false,
    val title: String = "Scheduled Maintenance",
    val description: String = "",
    val estimatedReopenAt: String = "",
    val statusLabel: String = "Operational",
    val updatedAt: Long = 0L,
    val updatedByUid: String = ""
) {
  fun toFieldUpdates(prefix: String = "${DarkMaskConstants.NODE_SYSTEM_CONFIG}/${DarkMaskConstants.SUBNODE_MAINTENANCE}"): Map<String, Any> = linkedMapOf(
      "$prefix/enabled" to enabled,
      "$prefix/title" to title.trim(),
      "$prefix/description" to description.trim(),
      "$prefix/estimatedReopenAt" to estimatedReopenAt.trim(),
      "$prefix/statusLabel" to statusLabel.trim().ifBlank {
        if (enabled) "Under Maintenance" else "Operational"
      },
      "$prefix/updatedAt" to updatedAt,
      "$prefix/updatedByUid" to updatedByUid.ifBlank { DarkMaskConstants.AUTHORIZED_ADMIN_UID }
  )

  fun toMap(): Map<String, Any> = linkedMapOf(
      "enabled" to enabled,
      "title" to title.trim(),
      "description" to description.trim(),
      "estimatedReopenAt" to estimatedReopenAt.trim(),
      "statusLabel" to statusLabel.trim().ifBlank {
        if (enabled) "Under Maintenance" else "Operational"
      },
      "updatedAt" to updatedAt,
      "updatedByUid" to updatedByUid.ifBlank { DarkMaskConstants.AUTHORIZED_ADMIN_UID }
  )

  companion object {
    fun fromMap(map: Map<*, *>?): AiMaintenanceConfig {
      if (map == null) return AiMaintenanceConfig()
      val enabled = map["enabled"] as? Boolean ?: false
      val rawReopen = map["estimatedReopenAt"]
      val reopenStr = when (rawReopen) {
        is String -> rawReopen
        is Number -> rawReopen.toLong().takeIf { it > 0L }?.toString().orEmpty()
        else -> ""
      }
      return AiMaintenanceConfig(
          enabled = enabled,
          title = (map["title"] as? String)?.trim().orEmpty().ifBlank { "Scheduled Maintenance" },
          description = (map["description"] as? String)?.trim().orEmpty(),
          estimatedReopenAt = reopenStr.trim(),
          statusLabel = (map["statusLabel"] as? String)?.trim().orEmpty().ifBlank {
            if (enabled) "Under Maintenance" else "Operational"
          },
          updatedAt = map["updatedAt"].asSafeLong(),
          updatedByUid = (map["updatedByUid"] as? String).orEmpty()
      )
    }
  }
}

data class AiBrandingConfig(
    val appName: String = DarkMaskConstants.DEFAULT_AI_NAME,
    val tagline: String = DarkMaskConstants.DEFAULT_AI_TAGLINE,
    val logoUrl: String = "",
    val iconUrl: String = "",
    val updatedAt: Long = 0L,
    val updatedByUid: String = ""
) {
  fun toFieldUpdates(prefix: String = "${DarkMaskConstants.NODE_SYSTEM_CONFIG}/${DarkMaskConstants.SUBNODE_BRANDING}"): Map<String, Any> = linkedMapOf(
      "$prefix/appName" to appName.trim().ifBlank { DarkMaskConstants.DEFAULT_AI_NAME },
      "$prefix/tagline" to tagline.trim(),
      "$prefix/logoUrl" to logoUrl.trim(),
      "$prefix/iconUrl" to iconUrl.trim(),
      "$prefix/updatedAt" to updatedAt,
      "$prefix/updatedByUid" to updatedByUid.ifBlank { DarkMaskConstants.AUTHORIZED_ADMIN_UID }
  )

  fun toMap(): Map<String, Any> = linkedMapOf(
      "appName" to appName.trim().ifBlank { DarkMaskConstants.DEFAULT_AI_NAME },
      "tagline" to tagline.trim(),
      "logoUrl" to logoUrl.trim(),
      "iconUrl" to iconUrl.trim(),
      "updatedAt" to updatedAt,
      "updatedByUid" to updatedByUid.ifBlank { DarkMaskConstants.AUTHORIZED_ADMIN_UID }
  )

  companion object {
    fun fromMap(map: Map<*, *>?): AiBrandingConfig {
      if (map == null) return AiBrandingConfig()
      val resolvedName = firstNonBlankString(map["appName"], map["name"], map["title"])
          .ifBlank { DarkMaskConstants.DEFAULT_AI_NAME }
      val resolvedTagline = firstNonBlankString(map["tagline"], map["subtitle"])
      return AiBrandingConfig(
          appName = resolvedName,
          tagline = resolvedTagline,
          logoUrl = (map["logoUrl"] as? String)?.trim().orEmpty(),
          iconUrl = (map["iconUrl"] as? String)?.trim().orEmpty(),
          updatedAt = map["updatedAt"].asSafeLong(),
          updatedByUid = (map["updatedByUid"] as? String).orEmpty()
      )
    }
  }
}

data class AiUpdateConfig(
    val latestVersion: String = "",
    val title: String = "",
    val description: String = "",
    val releaseNotes: String = "",
    val apkDownloadUrl: String = "",
    val notifyEnabled: Boolean = false,
    val forceUpdate: Boolean = false,
    val updatedAt: Long = 0L,
    val updatedByUid: String = ""
) {
  fun toFieldUpdates(prefix: String = "${DarkMaskConstants.NODE_SYSTEM_CONFIG}/${DarkMaskConstants.SUBNODE_UPDATE}"): Map<String, Any> = linkedMapOf(
      "$prefix/latestVersion" to latestVersion.trim(),
      "$prefix/title" to title.trim(),
      "$prefix/description" to description.trim(),
      "$prefix/releaseNotes" to releaseNotes.trim(),
      "$prefix/apkDownloadUrl" to apkDownloadUrl.trim(),
      "$prefix/notifyEnabled" to notifyEnabled,
      "$prefix/forceUpdate" to forceUpdate,
      "$prefix/updatedAt" to updatedAt,
      "$prefix/updatedByUid" to updatedByUid.ifBlank { DarkMaskConstants.AUTHORIZED_ADMIN_UID }
  )

  fun toMap(): Map<String, Any> = linkedMapOf(
      "latestVersion" to latestVersion.trim(),
      "title" to title.trim(),
      "description" to description.trim(),
      "releaseNotes" to releaseNotes.trim(),
      "apkDownloadUrl" to apkDownloadUrl.trim(),
      "notifyEnabled" to notifyEnabled,
      "forceUpdate" to forceUpdate,
      "updatedAt" to updatedAt,
      "updatedByUid" to updatedByUid.ifBlank { DarkMaskConstants.AUTHORIZED_ADMIN_UID }
  )

  companion object {
    fun fromMap(map: Map<*, *>?): AiUpdateConfig {
      if (map == null) return AiUpdateConfig()
      val notify = (map["notifyEnabled"] as? Boolean)
          ?: (map["notificationsEnabled"] as? Boolean)
          ?: (map["enabled"] as? Boolean)
          ?: false
      return AiUpdateConfig(
          latestVersion = firstNonBlankString(map["latestVersion"], map["version"]),
          title = firstNonBlankString(map["title"], map["updateTitle"]),
          description = (map["description"] as? String)?.trim().orEmpty(),
          releaseNotes = (map["releaseNotes"] as? String)?.trim().orEmpty(),
          apkDownloadUrl = firstNonBlankString(map["apkDownloadUrl"], map["downloadUrl"]),
          notifyEnabled = notify,
          forceUpdate = map["forceUpdate"] as? Boolean ?: false,
          updatedAt = map["updatedAt"].asSafeLong(),
          updatedByUid = (map["updatedByUid"] as? String).orEmpty()
      )
    }
  }
}

data class MainAiSystemConfig(
    val maintenance: AiMaintenanceConfig = AiMaintenanceConfig(),
    val branding: AiBrandingConfig = AiBrandingConfig(),
    val update: AiUpdateConfig = AiUpdateConfig()
) {
  companion object {
    fun fromMap(map: Map<*, *>?): MainAiSystemConfig {
      if (map == null) return MainAiSystemConfig()
      return MainAiSystemConfig(
          maintenance = AiMaintenanceConfig.fromMap(map[DarkMaskConstants.SUBNODE_MAINTENANCE] as? Map<*, *>),
          branding = AiBrandingConfig.fromMap(map[DarkMaskConstants.SUBNODE_BRANDING] as? Map<*, *>),
          update = AiUpdateConfig.fromMap(map[DarkMaskConstants.SUBNODE_UPDATE] as? Map<*, *>)
      )
    }
  }
}

private fun firstNonBlankString(vararg values: Any?): String {
  return values.firstNotNullOfOrNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }.orEmpty()
}

private fun Any?.asSafeLong(default: Long = 0L): Long = when (this) {
  is Number -> this.toLong()
  is String -> this.toLongOrNull() ?: default
  else -> default
}

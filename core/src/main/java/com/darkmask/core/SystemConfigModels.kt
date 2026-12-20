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

enum class MainAiUpdateBehavior(val label: String) {
  DISABLED("Disabled"),
  UP_TO_DATE("Up to Date"),
  OPTIONAL_UPDATE("Optional Update"),
  MANDATORY_UPDATE("Mandatory Update")
}

object AiUpdateEvaluator {
  /**
   * Determines exactly how the Main DARK MASK AI app must behave for a given
   * [installedVersionCode] under the published [config].
   */
  fun evaluate(config: AiUpdateConfig, installedVersionCode: Int): MainAiUpdateBehavior {
    if (!config.enabled) return MainAiUpdateBehavior.DISABLED
    if (config.latestVersionCode > 0 && installedVersionCode >= config.latestVersionCode) {
      return MainAiUpdateBehavior.UP_TO_DATE
    }
    return if (config.forceUpdate) {
      MainAiUpdateBehavior.MANDATORY_UPDATE
    } else {
      MainAiUpdateBehavior.OPTIONAL_UPDATE
    }
  }
}

data class AiUpdateConfig(
    val enabled: Boolean = false,
    val forceUpdate: Boolean = false,
    val latestVersion: String = "",
    val latestVersionCode: Int = 0,
    val updateTitle: String = "",
    val updateDescription: String = "",
    val releaseNotes: String = "",
    val apkDownloadUrl: String = "",
    val publishedAt: Long = 0L,
    val apkFileName: String = "",
    val apkFileSizeBytes: Long = 0L,
    val apkPackageName: String = "",
    val apkSha256: String = "",
    val updatedAt: Long = 0L,
    val updatedByUid: String = ""
) {
  /** Backward-compatible aliases for older callers/UI bindings. */
  val notifyEnabled: Boolean get() = enabled
  val title: String get() = updateTitle
  val description: String get() = updateDescription

  val isApkMetadataVerified: Boolean
    get() = apkFileName.isNotBlank() && apkPackageName.isNotBlank() && apkSha256.isNotBlank()

  fun toFieldUpdates(
      prefix: String = "${DarkMaskConstants.NODE_SYSTEM_CONFIG}/${DarkMaskConstants.SUBNODE_UPDATE}"
  ): Map<String, Any> = linkedMapOf(
      // Canonical required Force Update fields
      "$prefix/enabled" to enabled,
      "$prefix/forceUpdate" to forceUpdate,
      "$prefix/latestVersion" to latestVersion.trim(),
      "$prefix/latestVersionCode" to latestVersionCode.coerceAtLeast(0),
      "$prefix/updateTitle" to updateTitle.trim(),
      "$prefix/updateDescription" to updateDescription.trim(),
      "$prefix/releaseNotes" to releaseNotes.trim(),
      "$prefix/apkDownloadUrl" to apkDownloadUrl.trim(),
      // Legacy aliases kept synced for existing Main AI compatibility
      "$prefix/notifyEnabled" to enabled,
      "$prefix/title" to updateTitle.trim(),
      "$prefix/description" to updateDescription.trim(),
      // Metadata
      "$prefix/publishedAt" to publishedAt,
      "$prefix/apkFileName" to apkFileName.trim(),
      "$prefix/apkFileSizeBytes" to apkFileSizeBytes.coerceAtLeast(0L),
      "$prefix/apkPackageName" to apkPackageName.trim(),
      "$prefix/apkSha256" to apkSha256.trim(),
      "$prefix/updatedAt" to updatedAt,
      "$prefix/updatedByUid" to updatedByUid.ifBlank { DarkMaskConstants.AUTHORIZED_ADMIN_UID }
  )

  fun toMap(): Map<String, Any> = linkedMapOf(
      "enabled" to enabled,
      "forceUpdate" to forceUpdate,
      "latestVersion" to latestVersion.trim(),
      "latestVersionCode" to latestVersionCode.coerceAtLeast(0),
      "updateTitle" to updateTitle.trim(),
      "updateDescription" to updateDescription.trim(),
      "releaseNotes" to releaseNotes.trim(),
      "apkDownloadUrl" to apkDownloadUrl.trim(),
      "notifyEnabled" to enabled,
      "title" to updateTitle.trim(),
      "description" to updateDescription.trim(),
      "publishedAt" to publishedAt,
      "apkFileName" to apkFileName.trim(),
      "apkFileSizeBytes" to apkFileSizeBytes.coerceAtLeast(0L),
      "apkPackageName" to apkPackageName.trim(),
      "apkSha256" to apkSha256.trim(),
      "updatedAt" to updatedAt,
      "updatedByUid" to updatedByUid.ifBlank { DarkMaskConstants.AUTHORIZED_ADMIN_UID }
  )

  companion object {
    fun fromMap(map: Map<*, *>?): AiUpdateConfig {
      if (map == null) return AiUpdateConfig()
      val resolvedEnabled = (map["enabled"] as? Boolean)
          ?: (map["notifyEnabled"] as? Boolean)
          ?: (map["notificationsEnabled"] as? Boolean)
          ?: false
      return AiUpdateConfig(
          enabled = resolvedEnabled,
          forceUpdate = map["forceUpdate"] as? Boolean ?: false,
          latestVersion = firstNonBlankString(map["latestVersion"], map["version"]),
          latestVersionCode = map["latestVersionCode"].asSafeInt(
              fallback = map["versionCode"].asSafeInt(0)
          ).coerceAtLeast(0),
          updateTitle = firstNonBlankString(map["updateTitle"], map["title"]),
          updateDescription = firstNonBlankString(map["updateDescription"], map["description"]),
          releaseNotes = (map["releaseNotes"] as? String)?.trim().orEmpty(),
          apkDownloadUrl = firstNonBlankString(map["apkDownloadUrl"], map["downloadUrl"]),
          publishedAt = map["publishedAt"].asSafeLong(0L),
          apkFileName = (map["apkFileName"] as? String)?.trim().orEmpty(),
          apkFileSizeBytes = map["apkFileSizeBytes"].asSafeLong(0L).coerceAtLeast(0L),
          apkPackageName = (map["apkPackageName"] as? String)?.trim().orEmpty(),
          apkSha256 = (map["apkSha256"] as? String)?.trim().orEmpty(),
          updatedAt = map["updatedAt"].asSafeLong(0L),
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

private fun Any?.asSafeInt(fallback: Int = 0): Int = when (this) {
  is Number -> this.toInt()
  is String -> this.trim().toIntOrNull() ?: fallback
  else -> fallback
}

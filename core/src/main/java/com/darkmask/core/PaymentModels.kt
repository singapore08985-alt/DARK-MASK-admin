package com.darkmask.core

import java.util.Locale

enum class PaymentStatus(val key: String, val label: String) {
  PENDING("pending", "Pending"),
  APPROVED("approved", "Approved"),
  REJECTED("rejected", "Rejected"),
  EXPIRED("expired", "Expired");

  companion object {
    fun fromKey(raw: String?): PaymentStatus {
      val clean = raw?.trim()?.lowercase(Locale.US).orEmpty()
      return entries.firstOrNull { it.key == clean } ?: PENDING
    }
  }
}

data class PaymentSettings(
    val enabled: Boolean = true,
    val qrImageUrl: String = "",
    val upiId: String = DarkMaskConstants.DEFAULT_UPI_ID,
    val accountHolderName: String = "",
    val instructions: String = "Scan the UPI QR code or pay using the UPI ID above. Enter the exact INR amount, take a screenshot of the successful payment, and submit the UTR / Transaction ID below.",
    val currency: String = DarkMaskConstants.CURRENCY_CODE,
    val updatedAt: Long = 0L,
    val updatedByUid: String = ""
) {
  fun toMap(): Map<String, Any> = linkedMapOf(
      "enabled" to enabled,
      "qrImageUrl" to qrImageUrl.trim(),
      "upiId" to upiId.trim(),
      "accountHolderName" to accountHolderName.trim(),
      "instructions" to instructions.trim(),
      "currency" to DarkMaskConstants.CURRENCY_CODE,
      "updatedAt" to updatedAt,
      "updatedByUid" to updatedByUid.ifBlank { DarkMaskConstants.AUTHORIZED_ADMIN_UID }
  )

  companion object {
    fun fromMap(map: Map<*, *>?): PaymentSettings {
      if (map == null) return PaymentSettings()
      return PaymentSettings(
          enabled = map["enabled"] as? Boolean ?: true,
          qrImageUrl = (map["qrImageUrl"] as? String)?.trim().orEmpty(),
          upiId = (map["upiId"] as? String)?.trim().orEmpty(),
          accountHolderName = (map["accountHolderName"] as? String)?.trim().orEmpty(),
          instructions = (map["instructions"] as? String)?.trim().orEmpty(),
          currency = DarkMaskConstants.CURRENCY_CODE,
          updatedAt = map["updatedAt"].asLong(0L),
          updatedByUid = (map["updatedByUid"] as? String).orEmpty()
      )
    }
  }
}

data class PaymentRequest(
    val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val appId: String = "",
    val appName: String = "",
    val planId: String = "",
    val planLabel: String = "",
    val durationDays: Int = 30,
    val amountInr: Double = 0.0,
    val screenshotUrl: String = "",
    val utr: String = "",
    val status: PaymentStatus = PaymentStatus.PENDING,
    val requestedAt: Long = 0L,
    val reviewedAt: Long = 0L,
    val reviewedByUid: String = "",
    val rejectionReason: String = "",
    val activatedAt: Long = 0L,
    val expiresAt: Long = 0L,
    val revokedAt: Long = 0L
) {
  fun effectiveStatus(nowMs: Long = System.currentTimeMillis()): PaymentStatus {
    return if (status == PaymentStatus.APPROVED && expiresAt > 0L && expiresAt <= nowMs) {
      PaymentStatus.EXPIRED
    } else {
      status
    }
  }

  /** Payload safe for an authenticated buyer creating or resubmitting a pending request. */
  fun toUserSubmissionMap(): Map<String, Any> = linkedMapOf(
      "id" to id,
      "userId" to userId,
      "userEmail" to userEmail.trim(),
      "appId" to appId,
      "appName" to appName.trim(),
      "planId" to planId,
      "planLabel" to planLabel.trim(),
      "durationDays" to durationDays.coerceAtLeast(1),
      "amountInr" to amountInr,
      "screenshotUrl" to screenshotUrl.trim(),
      "utr" to utr.trim(),
      "status" to PaymentStatus.PENDING.key,
      "currency" to DarkMaskConstants.CURRENCY_CODE,
      "requestedAt" to requestedAt,
      "reviewedAt" to 0L,
      "reviewedByUid" to "",
      "rejectionReason" to "",
      "activatedAt" to 0L,
      "expiresAt" to 0L,
      "revokedAt" to 0L
  )

  fun toMap(): Map<String, Any> = linkedMapOf(
      "id" to id,
      "userId" to userId,
      "userEmail" to userEmail.trim(),
      "appId" to appId,
      "appName" to appName.trim(),
      "planId" to planId,
      "planLabel" to planLabel.trim(),
      "durationDays" to durationDays.coerceAtLeast(1),
      "amountInr" to amountInr,
      "screenshotUrl" to screenshotUrl.trim(),
      "utr" to utr.trim(),
      "status" to status.key,
      "currency" to DarkMaskConstants.CURRENCY_CODE,
      "requestedAt" to requestedAt,
      "reviewedAt" to reviewedAt,
      "reviewedByUid" to reviewedByUid,
      "rejectionReason" to rejectionReason.trim(),
      "activatedAt" to activatedAt,
      "expiresAt" to expiresAt,
      "revokedAt" to revokedAt
  )

  companion object {
    fun fromMap(fallbackId: String, map: Map<*, *>): PaymentRequest {
      return PaymentRequest(
          id = (map["id"] as? String)?.takeIf { it.isNotBlank() } ?: fallbackId,
          userId = (map["userId"] as? String).orEmpty(),
          userEmail = (map["userEmail"] as? String).orEmpty(),
          appId = (map["appId"] as? String).orEmpty(),
          appName = (map["appName"] as? String).orEmpty(),
          planId = (map["planId"] as? String).orEmpty(),
          planLabel = (map["planLabel"] as? String).orEmpty(),
          durationDays = map["durationDays"].asInt(30).coerceAtLeast(1),
          amountInr = map["amountInr"].asDouble(0.0).coerceAtLeast(0.0),
          screenshotUrl = (map["screenshotUrl"] as? String).orEmpty(),
          utr = (map["utr"] as? String).orEmpty(),
          status = PaymentStatus.fromKey(map["status"] as? String),
          requestedAt = map["requestedAt"].asLong(0L),
          reviewedAt = map["reviewedAt"].asLong(0L),
          reviewedByUid = (map["reviewedByUid"] as? String).orEmpty(),
          rejectionReason = (map["rejectionReason"] as? String).orEmpty(),
          activatedAt = map["activatedAt"].asLong(0L),
          expiresAt = map["expiresAt"].asLong(0L),
          revokedAt = map["revokedAt"].asLong(0L)
      )
    }
  }
}

data class UserPurchase(
    val appId: String = "",
    val appName: String = "",
    val planId: String = "",
    val planLabel: String = "",
    val durationDays: Int = 30,
    val amountInr: Double = 0.0,
    val requestId: String = "",
    val status: PaymentStatus = PaymentStatus.PENDING,
    val activatedAt: Long = 0L,
    val expiresAt: Long = 0L,
    val updatedAt: Long = 0L,
    val approvedByUid: String = ""
) {
  fun isAccessActive(nowMs: Long = System.currentTimeMillis()): Boolean {
    return status == PaymentStatus.APPROVED && expiresAt > nowMs
  }

  fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean {
    return status == PaymentStatus.EXPIRED ||
        (status == PaymentStatus.APPROVED && expiresAt > 0L && expiresAt <= nowMs)
  }

  fun toMap(): Map<String, Any> = linkedMapOf(
      "appId" to appId,
      "appName" to appName.trim(),
      "planId" to planId,
      "planLabel" to planLabel.trim(),
      "durationDays" to durationDays.coerceAtLeast(1),
      "amountInr" to amountInr,
      "currency" to DarkMaskConstants.CURRENCY_CODE,
      "requestId" to requestId,
      "status" to status.key,
      "activatedAt" to activatedAt,
      "expiresAt" to expiresAt,
      "updatedAt" to updatedAt,
      "approvedByUid" to approvedByUid
  )

  companion object {
    fun fromMap(fallbackAppId: String, map: Map<*, *>): UserPurchase {
      return UserPurchase(
          appId = (map["appId"] as? String)?.takeIf { it.isNotBlank() } ?: fallbackAppId,
          appName = (map["appName"] as? String).orEmpty(),
          planId = (map["planId"] as? String).orEmpty(),
          planLabel = (map["planLabel"] as? String).orEmpty(),
          durationDays = map["durationDays"].asInt(30).coerceAtLeast(1),
          amountInr = map["amountInr"].asDouble(0.0).coerceAtLeast(0.0),
          requestId = (map["requestId"] as? String).orEmpty(),
          status = PaymentStatus.fromKey(map["status"] as? String),
          activatedAt = map["activatedAt"].asLong(0L),
          expiresAt = map["expiresAt"].asLong(0L),
          updatedAt = map["updatedAt"].asLong(0L),
          approvedByUid = (map["approvedByUid"] as? String).orEmpty()
      )
    }
  }
}

private fun Any?.asDouble(default: Double): Double = when (this) {
  is Number -> this.toDouble()
  is String -> this.toDoubleOrNull() ?: default
  else -> default
}

private fun Any?.asInt(default: Int): Int = when (this) {
  is Number -> this.toInt()
  is String -> this.toIntOrNull() ?: default
  else -> default
}

private fun Any?.asLong(default: Long): Long = when (this) {
  is Number -> this.toLong()
  is String -> this.toLongOrNull() ?: default
  else -> default
}

package com.darkmask.core

import java.util.Locale

enum class PaymentStatus(val key: String, val label: String) {
  PENDING("pending", "Pending"),
  APPROVED("approved", "Approved"),
  ACTIVE("active", "Active"),
  REJECTED("rejected", "Rejected"),
  EXPIRED("expired", "Expired"),
  REVOKED("revoked", "Revoked");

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
  /** Canonical alias matching /paymentRequests/{requestId}/activationAt. */
  val activationAt: Long get() = activatedAt

  /** Canonical alias matching /paymentRequests/{requestId}/screenshotDataUrl. */
  val screenshotDataUrl: String get() = screenshotUrl

  /** Canonical alias matching /paymentRequests/{requestId}/utrNumber. */
  val utrNumber: String get() = utr

  /** Canonical alias matching /paymentRequests/{requestId}/amount. */
  val amount: Double get() = amountInr

  fun effectiveStatus(nowMs: Long = System.currentTimeMillis()): PaymentStatus {
    return if (status == PaymentStatus.APPROVED && expiresAt > 0L && expiresAt <= nowMs) {
      PaymentStatus.EXPIRED
    } else {
      status
    }
  }

  /**
   * Payload safe for an authenticated buyer creating or resubmitting a pending request.
   * Writes BOTH canonical (screenshotDataUrl, utrNumber, amount) and legacy (screenshotUrl,
   * utr, amountInr) keys so Admin Panel and Store stay 100% synchronized.
   */
  fun toUserSubmissionMap(): Map<String, Any> = linkedMapOf(
      "id" to id,
      "userId" to userId,
      "userEmail" to userEmail.trim(),
      "appId" to appId,
      "appName" to appName.trim(),
      "planId" to planId,
      "planLabel" to planLabel.trim(),
      "durationDays" to durationDays.coerceAtLeast(1),
      "amount" to amountInr,
      "amountInr" to amountInr,
      "screenshotDataUrl" to screenshotUrl.trim(),
      "screenshotUrl" to screenshotUrl.trim(),
      "utrNumber" to utr.trim(),
      "utr" to utr.trim(),
      "status" to PaymentStatus.PENDING.key,
      "currency" to DarkMaskConstants.CURRENCY_CODE,
      "requestedAt" to requestedAt,
      "createdAt" to requestedAt,
      "reviewedAt" to 0L,
      "reviewedByUid" to "",
      "rejectionReason" to "",
      "activationAt" to 0L,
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
      "amount" to amountInr,
      "amountInr" to amountInr,
      "screenshotDataUrl" to screenshotUrl.trim(),
      "screenshotUrl" to screenshotUrl.trim(),
      "utrNumber" to utr.trim(),
      "utr" to utr.trim(),
      "status" to status.key,
      "currency" to DarkMaskConstants.CURRENCY_CODE,
      "requestedAt" to requestedAt,
      "createdAt" to requestedAt,
      "reviewedAt" to reviewedAt,
      "reviewedByUid" to reviewedByUid,
      "rejectionReason" to rejectionReason.trim(),
      "activationAt" to activatedAt,
      "activatedAt" to activatedAt,
      "expiresAt" to expiresAt,
      "revokedAt" to revokedAt
  )

  companion object {
    private fun firstNonBlank(map: Map<*, *>, vararg keys: String): String {
      for (key in keys) {
        val raw = map[key]
        val text = when (raw) {
          is String -> raw.trim()
          is Number -> raw.toString().trim()
          else -> ""
        }
        if (text.isNotEmpty() && !text.equals("null", ignoreCase = true)) return text
      }
      return ""
    }

    fun fromMap(fallbackId: String, map: Map<*, *>): PaymentRequest {
      val activationTs = map["activationAt"].asLong(0L)
          .takeIf { it > 0L } ?: map["activatedAt"].asLong(0L)
      val requestedTs = map["requestedAt"].asLong(0L)
          .takeIf { it > 0L }
          ?: map["createdAt"].asLong(0L).takeIf { it > 0L }
          ?: map["timestamp"].asLong(0L)
      val parsedAmount = map["amountInr"].asDouble(0.0).takeIf { it > 0.0 }
          ?: map["amount"].asDouble(0.0).takeIf { it > 0.0 }
          ?: map["price"].asDouble(0.0).coerceAtLeast(0.0)
      val parsedScreenshot = firstNonBlank(
          map,
          "screenshotDataUrl",
          "screenshotUrl",
          "paymentScreenshot",
          "screenshot",
          "proofDataUrl",
          "proofUrl",
          "receiptUrl"
      )
      val parsedUtr = firstNonBlank(
          map,
          "utrNumber",
          "utr",
          "transactionId",
          "txnId",
          "referenceId",
          "paymentRef"
      )
      val parsedUserId = firstNonBlank(map, "userId", "uid", "buyerUid", "userUid")
      val parsedAppName = firstNonBlank(map, "appName", "appTitle", "title")
      val parsedUserEmail = firstNonBlank(map, "userEmail", "email")

      return PaymentRequest(
          id = firstNonBlank(map, "id").ifBlank { fallbackId },
          userId = parsedUserId,
          userEmail = parsedUserEmail,
          appId = firstNonBlank(map, "appId"),
          appName = parsedAppName,
          planId = firstNonBlank(map, "planId"),
          planLabel = firstNonBlank(map, "planLabel"),
          durationDays = map["durationDays"].asInt(30).coerceAtLeast(1),
          amountInr = parsedAmount,
          screenshotUrl = parsedScreenshot,
          utr = parsedUtr,
          status = PaymentStatus.fromKey(map["status"] as? String),
          requestedAt = requestedTs,
          reviewedAt = map["reviewedAt"].asLong(0L),
          reviewedByUid = (map["reviewedByUid"] as? String).orEmpty(),
          rejectionReason = (map["rejectionReason"] as? String).orEmpty(),
          activatedAt = activationTs,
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
    val revoked: Boolean = false,
    val accessType: String = ACCESS_TYPE_PERMANENT,
    val activatedAt: Long = 0L,
    val expiresAt: Long = 0L,
    val updatedAt: Long = 0L,
    val approvedByUid: String = ""
) {
  val activationAt: Long get() = activatedAt

  val isPermanent: Boolean
    get() = accessType.equals(ACCESS_TYPE_PERMANENT, ignoreCase = true)

  fun isAccessActive(nowMs: Long = System.currentTimeMillis()): Boolean {
    if (revoked) return false
    return when (status) {
      PaymentStatus.ACTIVE -> isPermanent || expiresAt == 0L || expiresAt > nowMs
      PaymentStatus.APPROVED -> isPermanent || expiresAt > nowMs
      PaymentStatus.PENDING, PaymentStatus.REJECTED, PaymentStatus.EXPIRED, PaymentStatus.REVOKED -> false
    }
  }

  fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean {
    if (revoked || status == PaymentStatus.REVOKED) return false
    return status == PaymentStatus.EXPIRED ||
        (!isPermanent && (status == PaymentStatus.APPROVED || status == PaymentStatus.ACTIVE) &&
            expiresAt > 0L && expiresAt <= nowMs)
  }

  fun isRevoked(): Boolean = revoked || status == PaymentStatus.REVOKED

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
      "revoked" to revoked,
      "accessType" to accessType.ifBlank { ACCESS_TYPE_PERMANENT },
      "activationAt" to activatedAt,
      "activatedAt" to activatedAt,
      "expiresAt" to expiresAt,
      "updatedAt" to updatedAt,
      "approvedByUid" to approvedByUid
  )

  companion object {
    const val ACCESS_TYPE_PERMANENT = "permanent"
    const val ACCESS_TYPE_SUBSCRIPTION = "subscription"

    fun fromMap(fallbackAppId: String, map: Map<*, *>): UserPurchase {
      val parsedStatus = PaymentStatus.fromKey(map["status"] as? String)
      val expiresTs = map["expiresAt"].asLong(0L)
      val rawAccessType = (map["accessType"] as? String)?.trim().orEmpty()
      val inferredAccessType = when {
        rawAccessType.isNotBlank() -> rawAccessType
        expiresTs > 0L && parsedStatus == PaymentStatus.APPROVED -> ACCESS_TYPE_SUBSCRIPTION
        else -> ACCESS_TYPE_PERMANENT
      }
      val activationTs = map["activationAt"].asLong(0L)
          .takeIf { it > 0L } ?: map["activatedAt"].asLong(0L)
      return UserPurchase(
          appId = (map["appId"] as? String)?.takeIf { it.isNotBlank() } ?: fallbackAppId,
          appName = (map["appName"] as? String).orEmpty(),
          planId = (map["planId"] as? String).orEmpty(),
          planLabel = (map["planLabel"] as? String).orEmpty(),
          durationDays = map["durationDays"].asInt(30).coerceAtLeast(1),
          amountInr = map["amountInr"].asDouble(0.0).coerceAtLeast(0.0),
          requestId = (map["requestId"] as? String).orEmpty(),
          status = parsedStatus,
          revoked = map["revoked"] as? Boolean ?: (parsedStatus == PaymentStatus.REVOKED),
          accessType = inferredAccessType,
          activatedAt = activationTs,
          expiresAt = expiresTs,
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

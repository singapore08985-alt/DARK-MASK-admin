package com.darkmask.core

import org.json.JSONArray
import org.json.JSONObject

object RtdbJsonParser {

  fun parseMap(rawJson: String?): Map<String, Any?> {
    if (rawJson.isNullOrBlank() || rawJson.trim() == "null") return emptyMap()
    val jsonObject = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyMap()
    return jsonObject.toKotlinMap()
  }

  fun parseAppsMap(rawJson: String?): List<StoreApp> {
    return parseMap(rawJson).entries.mapNotNull { (key, value) ->
      (value as? Map<*, *>)?.let { StoreApp.fromMap(key, it) }
    }
  }

  fun parseCategoriesMap(rawJson: String?): List<StoreCategory> {
    return parseMap(rawJson).entries.mapNotNull { (key, value) ->
      (value as? Map<*, *>)?.let { StoreCategory.fromMap(key, it) }
    }.sortedBy { it.name.lowercase() }
  }

  fun parseStoreSettings(rawJson: String?): StoreSettings {
    val map = parseMap(rawJson)
    return if (map.isEmpty()) StoreSettings() else StoreSettings.fromMap(map)
  }

  fun parseRecentChangesMap(rawJson: String?): List<RecentChange> {
    return parseMap(rawJson).entries.mapNotNull { (key, value) ->
      (value as? Map<*, *>)?.let { RecentChange.fromMap(key, it) }
    }.sortedByDescending { it.timestamp }
  }

  fun parsePaymentSettings(rawJson: String?): PaymentSettings {
    val map = parseMap(rawJson)
    return if (map.isEmpty()) PaymentSettings() else PaymentSettings.fromMap(map)
  }

  fun parsePaymentRequestsMap(rawJson: String?): List<PaymentRequest> {
    return parseMap(rawJson).entries.mapNotNull { (key, value) ->
      (value as? Map<*, *>)?.let { PaymentRequest.fromMap(key, it) }
    }.sortedByDescending { it.requestedAt }
  }

  fun parseUserPurchasesMap(rawJson: String?): Map<String, UserPurchase> {
    val result = linkedMapOf<String, UserPurchase>()
    parseMap(rawJson).forEach { (key, value) ->
      (value as? Map<*, *>)?.let { result[key] = UserPurchase.fromMap(key, it) }
    }
    return result
  }

  private fun JSONObject.toKotlinMap(): Map<String, Any?> {
    val result = linkedMapOf<String, Any?>()
    val keysIterator = keys()
    while (keysIterator.hasNext()) {
      val key = keysIterator.next()
      val value = opt(key)
      result[key] = value.toKotlinValue()
    }
    return result
  }

  private fun JSONArray.toKotlinList(): List<Any?> {
    val result = ArrayList<Any?>(length())
    for (i in 0 until length()) {
      result.add(opt(i).toKotlinValue())
    }
    return result
  }

  private fun Any?.toKotlinValue(): Any? = when (this) {
    null, JSONObject.NULL -> null
    is JSONObject -> this.toKotlinMap()
    is JSONArray -> this.toKotlinList()
    else -> this
  }
}

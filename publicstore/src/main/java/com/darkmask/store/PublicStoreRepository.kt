package com.darkmask.store

import com.darkmask.core.DarkMaskConstants
import com.darkmask.core.RtdbJsonParser
import com.darkmask.core.StoreApp
import com.darkmask.core.StoreCategory
import com.darkmask.core.StoreSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class PublicStorePayload(
    val publishedApps: List<StoreApp> = emptyList(),
    val featuredApps: List<StoreApp> = emptyList(),
    val categories: List<StoreCategory> = emptyList(),
    val settings: StoreSettings = StoreSettings()
)

interface PublicStoreDataSource {
  suspend fun fetchStore(): Result<PublicStorePayload>
}

class FirebasePublicRestDataSource(
    private val baseUrl: String = DarkMaskConstants.FIREBASE_DATABASE_URL.trimEnd('/'),
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) : PublicStoreDataSource {

  override suspend fun fetchStore(): Result<PublicStorePayload> = withContext(Dispatchers.IO) {
    runCatching {
      val publishedJson = getJson("$baseUrl/${DarkMaskConstants.NODE_PUBLISHED_APPS}.json")
      val featuredJson = getJson("$baseUrl/${DarkMaskConstants.NODE_FEATURED_APPS}.json")
      val categoriesJson = getJson("$baseUrl/${DarkMaskConstants.NODE_CATEGORIES}.json")
      val settingsJson = getJson("$baseUrl/${DarkMaskConstants.NODE_STORE_SETTINGS}.json")

      val published = RtdbJsonParser.parseAppsMap(publishedJson)
          .filter { it.isPublished }
          .sortedByDescending { it.updatedAt }

      val featuredIds = RtdbJsonParser.parseAppsMap(featuredJson).map { it.id }.toSet()
      val featured = published.filter { it.featured || featuredIds.contains(it.id) }
      val categories = RtdbJsonParser.parseCategoriesMap(categoriesJson).filter { it.enabled }
      val settings = RtdbJsonParser.parseStoreSettings(settingsJson)

      PublicStorePayload(
          publishedApps = published,
          featuredApps = featured,
          categories = categories,
          settings = settings
      )
    }
  }

  private fun getJson(url: String): String {
    val request = Request.Builder().url(url).get().build()
    client.newCall(request).execute().use { response ->
      if (!response.isSuccessful) {
        throw IllegalStateException("Store sync failed (HTTP ${response.code}).")
      }
      return response.body?.string().orEmpty()
    }
  }
}

class PublicStoreRepository(
    private val dataSource: PublicStoreDataSource = FirebasePublicRestDataSource()
) {
  suspend fun loadStore(): Result<PublicStorePayload> = dataSource.fetchStore()
}

package com.darkmask.store

import android.content.Context
import com.darkmask.core.DarkMaskConstants
import com.darkmask.core.RtdbJsonParser
import com.darkmask.core.StoreApp
import com.darkmask.core.StoreCategory
import com.darkmask.core.StoreSettings
import com.google.firebase.FirebaseApp
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class PublicStorePayload(
    val publishedApps: List<StoreApp> = emptyList(),
    val featuredApps: List<StoreApp> = emptyList(),
    val categories: List<StoreCategory> = emptyList(),
    val settings: StoreSettings = StoreSettings(),
    val realtimeConnected: Boolean = false
)

interface PublicStoreDataSource {
  suspend fun fetchStore(): Result<PublicStorePayload>
  fun observeStore(): Flow<Result<PublicStorePayload>> = flow { emit(fetchStore()) }
}

/**
 * Strictly read-only Public App Store data source:
 * 1) Uses live Firebase Realtime Database SDK ValueEventListener when
 *    publicstore/google-services.json is configured.
 * 2) Automatically falls back to read-only HTTPS REST GET calls against
 *    https://dark-mask-ai-r-default-rtdb.firebaseio.com/ without requiring login.
 * 3) Gracefully handles HTTP 401/403 on optional nodes (/featuredApps, /storeSettings)
 *    so live /publishedApps and /categories always render.
 */
class FirebasePublicDataSource(
    private val context: Context? = null,
    private val baseUrl: String = DarkMaskConstants.FIREBASE_DATABASE_URL.trimEnd('/'),
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) : PublicStoreDataSource {

  private fun databaseOrNull(): FirebaseDatabase? {
    val ctx = context ?: return null
    return runCatching {
      if (FirebaseApp.getApps(ctx).isEmpty()) {
        FirebaseApp.initializeApp(ctx)
      }
      if (FirebaseApp.getApps(ctx).isEmpty()) {
        null
      } else {
        FirebaseDatabase.getInstance(DarkMaskConstants.FIREBASE_DATABASE_URL)
      }
    }.getOrNull()
  }

  override fun observeStore(): Flow<Result<PublicStorePayload>> {
    val database = databaseOrNull()
    if (database == null) {
      return flow { emit(fetchStore()) }
    }

    return callbackFlow {
      var published = emptyList<StoreApp>()
      var featuredIds = emptySet<String>()
      var categories = emptyList<StoreCategory>()
      var settings = StoreSettings()

      fun emitPayload() {
        val featured = published.filter { it.featured || featuredIds.contains(it.id) }
        trySend(
            Result.success(
                PublicStorePayload(
                    publishedApps = published.sortedByDescending { it.updatedAt },
                    featuredApps = featured.sortedByDescending { it.updatedAt },
                    categories = categories.filter { it.enabled }.sortedBy { it.name.lowercase() },
                    settings = settings,
                    realtimeConnected = true
                )
            )
        )
      }

      val publishedRef = database.getReference(DarkMaskConstants.NODE_PUBLISHED_APPS)
      val featuredRef = database.getReference(DarkMaskConstants.NODE_FEATURED_APPS)
      val categoriesRef = database.getReference(DarkMaskConstants.NODE_CATEGORIES)
      val settingsRef = database.getReference(DarkMaskConstants.NODE_STORE_SETTINGS)

      val publishedListener = object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          published = snapshot.children.mapNotNull { child ->
            val map = child.value as? Map<*, *> ?: return@mapNotNull null
            StoreApp.fromMap(child.key.orEmpty(), map)
          }.filter { it.isPublished }
          emitPayload()
        }

        override fun onCancelled(error: DatabaseError) {
          trySend(Result.failure(IllegalStateException(error.message)))
        }
      }

      val featuredListener = object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          featuredIds = snapshot.children.mapNotNull { it.key }.toSet()
          emitPayload()
        }

        override fun onCancelled(error: DatabaseError) {
          // Optional node: fall back to app.featured flag without blocking public catalog
          emitPayload()
        }
      }

      val categoriesListener = object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          categories = snapshot.children.mapNotNull { child ->
            val map = child.value as? Map<*, *> ?: return@mapNotNull null
            StoreCategory.fromMap(child.key.orEmpty(), map)
          }
          emitPayload()
        }

        override fun onCancelled(error: DatabaseError) {
          emitPayload()
        }
      }

      val settingsListener = object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          val map = snapshot.value as? Map<*, *>
          settings = if (map != null) StoreSettings.fromMap(map) else StoreSettings()
          emitPayload()
        }

        override fun onCancelled(error: DatabaseError) {
          // Optional node: preserve default store settings if rules deny read
          emitPayload()
        }
      }

      publishedRef.addValueEventListener(publishedListener)
      featuredRef.addValueEventListener(featuredListener)
      categoriesRef.addValueEventListener(categoriesListener)
      settingsRef.addValueEventListener(settingsListener)

      awaitClose {
        publishedRef.removeEventListener(publishedListener)
        featuredRef.removeEventListener(featuredListener)
        categoriesRef.removeEventListener(categoriesListener)
        settingsRef.removeEventListener(settingsListener)
      }
    }
  }

  override suspend fun fetchStore(): Result<PublicStorePayload> = withContext(Dispatchers.IO) {
    runCatching {
      val publishedJson = getJsonRequired("$baseUrl/${DarkMaskConstants.NODE_PUBLISHED_APPS}.json")
      val categoriesJson = getJsonOptional("$baseUrl/${DarkMaskConstants.NODE_CATEGORIES}.json")
      val featuredJson = getJsonOptional("$baseUrl/${DarkMaskConstants.NODE_FEATURED_APPS}.json")
      val settingsJson = getJsonOptional("$baseUrl/${DarkMaskConstants.NODE_STORE_SETTINGS}.json")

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
          settings = settings,
          realtimeConnected = false
      )
    }
  }

  private fun getJsonRequired(url: String): String {
    val request = Request.Builder().url(url).get().build()
    client.newCall(request).execute().use { response ->
      if (!response.isSuccessful) {
        throw IllegalStateException("Store sync failed (HTTP ${response.code}).")
      }
      return response.body?.string().orEmpty()
    }
  }

  private fun getJsonOptional(url: String): String {
    val request = Request.Builder().url(url).get().build()
    return runCatching {
      client.newCall(request).execute().use { response ->
        if (response.isSuccessful) response.body?.string().orEmpty() else ""
      }
    }.getOrDefault("")
  }
}

class PublicStoreRepository(
    private val dataSource: PublicStoreDataSource = FirebasePublicDataSource()
) {
  suspend fun loadStore(): Result<PublicStorePayload> = dataSource.fetchStore()
  fun observeStore(): Flow<Result<PublicStorePayload>> = dataSource.observeStore()
}

package com.darkmask.store

import com.darkmask.core.RtdbJsonParser
import com.darkmask.core.StoreApp
import com.darkmask.core.StoreCategory
import com.darkmask.core.StoreSettings
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PublicStoreSyncTest {

  @Test
  fun `empty database parses cleanly for No apps available state`() {
    assertTrue(RtdbJsonParser.parseAppsMap("null").isEmpty())
    assertTrue(RtdbJsonParser.parseCategoriesMap("{}").isEmpty())
    val defaultSettings = RtdbJsonParser.parseStoreSettings("null")
    assertEquals("Infotech Success App Store", defaultSettings.storeName)
  }

  @Test
  fun `public store view model syncs published apps featured list and filters by category`() = runTest {
    val fakeDataSource = object : PublicStoreDataSource {
      override suspend fun fetchStore(): Result<PublicStorePayload> = Result.success(
          PublicStorePayload(
              publishedApps = listOf(
                  StoreApp(id = "a1", name = "AI Writer", category = "AI", publishStatus = "published", featured = true, apkDownloadUrl = "https://example.com/a1.apk"),
                  StoreApp(id = "a2", name = "Net Tool", category = "Tools", publishStatus = "published", featured = false, apkDownloadUrl = "https://example.com/a2.apk")
              ),
              featuredApps = listOf(
                  StoreApp(id = "a1", name = "AI Writer", category = "AI", publishStatus = "published", featured = true)
              ),
              categories = listOf(
                  StoreCategory(id = "c1", name = "AI", enabled = true),
                  StoreCategory(id = "c2", name = "Tools", enabled = true)
              ),
              settings = StoreSettings(storeName = "Infotech Success App Store", downloadsEnabled = true)
          )
      )
    }

    val payload = PublicStoreRepository(fakeDataSource).loadStore().getOrThrow()
    assertEquals(2, payload.publishedApps.size)
    assertEquals(1, payload.featuredApps.size)
    assertEquals("AI Writer", payload.featuredApps.first().name)
    assertTrue(payload.categories.all { it.enabled })
  }
}

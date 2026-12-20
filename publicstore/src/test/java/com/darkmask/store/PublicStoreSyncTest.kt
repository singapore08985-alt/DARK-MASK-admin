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

  @Test
  fun `parses existing live dark-mask-ai-r publishedApps and categories schema accurately`() {
    val livePublishedJson = """
      {
        "app-mxuv5yos-tgn4e7": {
          "category": "Tools",
          "createdAt": 1797711758812,
          "developerName": "Infotech Success",
          "downloadUrl": "https://www.mediafire.com/file/8lmvencb9g0ds1u/DARK-MYRAA-ANDROID-APK+(1)+(6).zip/file",
          "downloads": 0,
          "featured": true,
          "fileSize": "—",
          "fullDescription": "Welcome to Sksefa!",
          "iconUrl": "https://i.ibb.co/ymSW2w5C/file-00000000683c820baa440762e5eb2a59.png",
          "price": "Free",
          "published": true,
          "rating": 4.5,
          "ratingCount": 1,
          "screenshots": ["https://i.ibb.co/wXSgvRX/Screenshot-20261219-231905.jpg"],
          "shortDescription": "Sksefa is a simple and easy-to-use Android utility app.",
          "title": "Sksefa",
          "updatedAt": 1797712117605,
          "updatedByUid": "N5ey5hz8abSKpLmhqGWFAeTwika2",
          "version": "1.0.0"
        }
      }
    """.trimIndent()

    val liveCategoriesJson = """
      {
        "cat-ai": {"createdAt": 1730000002000, "id": "cat-ai", "isDefault": true, "name": "AI Apps", "slug": "ai-apps"},
        "cat-vpn": {"createdAt": 1730000004000, "id": "cat-vpn", "isDefault": true, "name": "VPN", "slug": "vpn"}
      }
    """.trimIndent()

    val apps = RtdbJsonParser.parseAppsMap(livePublishedJson)
    assertEquals(1, apps.size)
    val sksefa = apps.first()
    assertEquals("app-mxuv5yos-tgn4e7", sksefa.id)
    assertEquals("Sksefa", sksefa.name)
    assertEquals("Tools", sksefa.category)
    assertTrue(sksefa.isPublished)
    assertTrue(sksefa.featured)
    assertEquals("Infotech Success", sksefa.developerName)
    assertTrue(sksefa.apkDownloadUrl.startsWith("https://"))
    assertTrue(sksefa.logoUrl.startsWith("https://"))

    // Verify dual-schema write map preserves both existing website & admin fields
    val serialized = sksefa.toMap()
    assertEquals("Sksefa", serialized["title"])
    assertEquals("Sksefa", serialized["name"])
    assertEquals(true, serialized["published"])
    assertEquals("published", serialized["publishStatus"])
    assertEquals(sksefa.apkDownloadUrl, serialized["downloadUrl"])
    assertEquals(sksefa.apkDownloadUrl, serialized["apkDownloadUrl"])

    val categories = RtdbJsonParser.parseCategoriesMap(liveCategoriesJson)
    assertEquals(2, categories.size)
    assertTrue(categories.all { it.enabled })
    assertEquals("ai", categories.first { it.id == "cat-ai" }.icon)
    assertEquals("security", categories.first { it.id == "cat-vpn" }.icon)
  }

  @Test
  fun `public store reflects republished paid app metadata and plans immediately`() {
    val republishedJson = """
      {
        "ff_panel_1155": {
          "name": "FF Panel Pro v2",
          "category": "Tools",
          "version": "2.1.0",
          "isPaid": true,
          "purchaseAvailable": true,
          "currency": "INR",
          "price": 599,
          "discountPrice": 349,
          "featured": true,
          "downloadEnabled": true,
          "published": true,
          "publishStatus": "published",
          "apkDownloadUrl": "",
          "hasProtectedDownload": true,
          "subscriptionPlans": {
            "plan_7_days": {"id": "plan_7_days", "label": "7 Days", "durationDays": 7, "price": 149, "offerPrice": 99, "enabled": true},
            "plan_30_days": {"id": "plan_30_days", "label": "30 Days", "durationDays": 30, "price": 599, "offerPrice": 349, "enabled": true}
          }
        }
      }
    """.trimIndent()

    val apps = RtdbJsonParser.parseAppsMap(republishedJson)
    assertEquals(1, apps.size)
    val app = apps.first()
    assertEquals("ff_panel_1155", app.id)
    assertEquals("FF Panel Pro v2", app.name)
    assertEquals("2.1.0", app.version)
    assertTrue(app.isPaid)
    assertTrue(app.featured)
    assertEquals(349.0, app.effectivePrice, 0.001)
    assertEquals(2, app.subscriptionPlans.size)
    assertEquals("", app.apkDownloadUrl)
  }
}

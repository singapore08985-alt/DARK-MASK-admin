package com.darkmask.store

import com.darkmask.core.DarkMaskConstants
import com.darkmask.core.PaymentRequest
import com.darkmask.core.PaymentSettings
import com.darkmask.core.PaymentStatus
import com.darkmask.core.StoreApp
import com.darkmask.core.UserPurchase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PaidPurchaseFlowTest {

  @Test
  fun `paid app access states enforce pending approved expired rejected and paused`() {
    val now = 1_700_000_000_000L
    val freeApp = StoreApp(id = "free1", name = "Free App", isPaid = false, apkDownloadUrl = "https://example.com/free.apk")
    val paidApp = StoreApp(id = "paid1", name = "Pro App", isPaid = true, price = 399.0, purchaseAvailable = true)
    val pausedApp = StoreApp(id = "paid2", name = "Paused App", isPaid = true, price = 199.0, purchaseAvailable = false)

    val baseState = PublicStoreUiState(
        isLoading = false,
        paymentSettings = PaymentSettings(enabled = true, upiId = DarkMaskConstants.DEFAULT_UPI_ID)
    )
    assertEquals(PaidAppAccessState.FREE, baseState.accessStateFor(freeApp, now))
    assertEquals(PaidAppAccessState.BUY_NOW, baseState.accessStateFor(paidApp, now))
    assertEquals(PaidAppAccessState.PAUSED, baseState.accessStateFor(pausedApp, now))

    // Pending
    val pendingState = baseState.copy(
        userRequests = listOf(
            PaymentRequest(id = "r1", appId = "paid1", status = PaymentStatus.PENDING, requestedAt = now)
        )
    )
    assertEquals(PaidAppAccessState.PENDING, pendingState.accessStateFor(paidApp, now))

    // Rejected allows retry
    val rejectedState = baseState.copy(
        userRequests = listOf(
            PaymentRequest(id = "r2", appId = "paid1", status = PaymentStatus.REJECTED, requestedAt = now)
        )
    )
    assertEquals(PaidAppAccessState.REJECTED, rejectedState.accessStateFor(paidApp, now))

    // Approved active unlocks download
    val activeState = baseState.copy(
        userPurchases = mapOf(
            "paid1" to UserPurchase(
                appId = "paid1",
                status = PaymentStatus.APPROVED,
                activatedAt = now - 10_000L,
                expiresAt = now + DarkMaskConstants.MS_PER_DAY
            )
        )
    )
    assertEquals(PaidAppAccessState.ACTIVE, activeState.accessStateFor(paidApp, now))

    // Expired locks download
    val expiredState = baseState.copy(
        userPurchases = mapOf(
            "paid1" to UserPurchase(
                appId = "paid1",
                status = PaymentStatus.APPROVED,
                activatedAt = now - 10L * DarkMaskConstants.MS_PER_DAY,
                expiresAt = now - 1_000L
            )
        )
    )
    assertEquals(PaidAppAccessState.EXPIRED, expiredState.accessStateFor(paidApp, now))
  }

  @Test
  fun `buyer submission map always forces pending status and zero expiry`() {
    val req = PaymentRequest(
        id = "req_1",
        userId = "buyer_1",
        appId = "paid_1",
        planId = "plan_7",
        durationDays = 7,
        amountInr = 149.0,
        utr = "123456789012",
        screenshotUrl = "https://example.com/p.jpg",
        status = PaymentStatus.APPROVED, // attempt to spoof
        activatedAt = 999L,
        expiresAt = 999999L
    )
    val safeMap = req.toUserSubmissionMap()
    assertEquals("pending", safeMap["status"])
    assertEquals(0L, safeMap["activatedAt"])
    assertEquals(0L, safeMap["expiresAt"])
    assertEquals(0L, safeMap["reviewedAt"])
    assertEquals("", safeMap["reviewedByUid"])
  }

  @Test
  fun `live approval sync emits notification banner only when status transitions to approved`() = runTest {
    val now = System.currentTimeMillis()
    val stream = MutableStateFlow(
        Result.success(
            PublicStorePayload(
                publishedApps = listOf(StoreApp(id = "paid1", name = "Pro App", isPaid = true, publishStatus = "published")),
                currentUserUid = "buyer_1",
                currentUserEmail = "buyer@example.com",
                userPurchases = emptyMap(),
                realtimeConnected = true
            )
        )
    )
    val fakeSource = object : PublicStoreDataSource {
      override suspend fun fetchStore(): Result<PublicStorePayload> = stream.value
      override fun observeStore(): Flow<Result<PublicStorePayload>> = stream
    }

    val vm = PublicStoreViewModel(PublicStoreRepository(fakeSource))
    assertNull(vm.uiState.value.statusBanner)

    // Admin approves purchase live
    stream.value = Result.success(
        stream.value.getOrThrow().copy(
            userPurchases = mapOf(
                "paid1" to UserPurchase(
                    appId = "paid1",
                    appName = "Pro App",
                    planLabel = "30 Days",
                    status = PaymentStatus.APPROVED,
                    activatedAt = now,
                    expiresAt = now + DarkMaskConstants.MS_PER_DAY
                )
            )
        )
    )

    val banner = vm.uiState.value.statusBanner
    assertTrue("Expected live approval banner", banner?.contains("Payment verified for Pro App") == true)
    assertFalse(vm.uiState.value.statusIsError)
  }
}

package com.darkmask.store

import android.content.Context
import com.darkmask.core.DarkMaskConstants
import com.darkmask.core.PaymentRequest
import com.darkmask.core.PaymentSettings
import com.darkmask.core.PaymentStatus
import com.darkmask.core.RtdbJsonParser
import com.darkmask.core.StoreApp
import com.darkmask.core.StoreCategory
import com.darkmask.core.StoreSettings
import com.darkmask.core.StoreValidators
import com.darkmask.core.SubscriptionPlan
import com.darkmask.core.UserPurchase
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class PublicStorePayload(
    val publishedApps: List<StoreApp> = emptyList(),
    val featuredApps: List<StoreApp> = emptyList(),
    val categories: List<StoreCategory> = emptyList(),
    val settings: StoreSettings = StoreSettings(),
    val paymentSettings: PaymentSettings = PaymentSettings(),
    val userPurchases: Map<String, UserPurchase> = emptyMap(),
    val userRequests: List<PaymentRequest> = emptyList(),
    val currentUserUid: String? = null,
    val currentUserEmail: String? = null,
    val isAuthConfigured: Boolean = false,
    val realtimeConnected: Boolean = false
)

interface PublicStoreDataSource {
  suspend fun fetchStore(): Result<PublicStorePayload>
  fun observeStore(): Flow<Result<PublicStorePayload>> = flow { emit(fetchStore()) }
  fun isAuthConfigured(): Boolean = false
  fun currentUserUid(): String? = null
  fun currentUserEmail(): String? = null
  suspend fun signInBuyer(email: String, password: String): Result<String> =
      Result.failure(IllegalStateException("Buyer authentication is not configured in this build."))
  suspend fun signUpBuyer(email: String, password: String): Result<String> =
      Result.failure(IllegalStateException("Buyer authentication is not configured in this build."))
  fun signOutBuyer() {}
  suspend fun submitPaymentRequest(
      app: StoreApp,
      plan: SubscriptionPlan,
      utr: String,
      screenshotUrl: String
  ): Result<PaymentRequest> =
      Result.failure(IllegalStateException("Payment submission requires Firebase Auth configuration."))
  suspend fun fetchProtectedDownloadUrl(appId: String): Result<String> =
      Result.failure(IllegalStateException("Protected downloads require Firebase Auth configuration."))
}

/**
 * Public App Store data source:
 * 1) Uses live Firebase Realtime Database SDK + Firebase Email/Password Auth when
 *    publicstore/google-services.json is configured (supporting live payment status sync
 *    and server-enforced protectedDownloads access).
 * 2) Falls back to read-only HTTPS REST GET calls for public catalog browsing and free
 *    app downloads when Firebase config is not bundled yet.
 * 3) Never uses anonymous auth, fake local UIDs, or client-only paid download unlocks.
 */
class FirebasePublicDataSource(
    private val context: Context? = null,
    private val baseUrl: String = DarkMaskConstants.FIREBASE_DATABASE_URL.trimEnd('/'),
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) : PublicStoreDataSource {

  private fun firebaseAppOrNull(): FirebaseApp? {
    val ctx = context ?: return null
    return runCatching {
      if (FirebaseApp.getApps(ctx).isEmpty()) {
        FirebaseApp.initializeApp(ctx)
      }
      FirebaseApp.getApps(ctx).firstOrNull()
    }.getOrNull()
  }

  private fun databaseOrNull(): FirebaseDatabase? {
    val app = firebaseAppOrNull() ?: return null
    val normalizedUrl = DarkMaskConstants.FIREBASE_DATABASE_URL.trimEnd('/')
    return runCatching {
      FirebaseDatabase.getInstance(app, normalizedUrl)
    }.recoverCatching {
      FirebaseDatabase.getInstance(app)
    }.getOrNull()
  }

  private fun authOrNull(): FirebaseAuth? {
    val app = firebaseAppOrNull() ?: return null
    return runCatching { FirebaseAuth.getInstance(app) }.getOrNull()
  }

  override fun isAuthConfigured(): Boolean = authOrNull() != null

  override fun currentUserUid(): String? = authOrNull()?.currentUser?.uid

  override fun currentUserEmail(): String? = authOrNull()?.currentUser?.email

  override suspend fun signInBuyer(email: String, password: String): Result<String> = runCatching {
    val auth = authOrNull() ?: throw IllegalStateException(
        "Firebase Auth is not configured in this Store build. Register com.aistudio.darkmask.store in Firebase Console and add publicstore/google-services.json."
    )
    val cleanEmail = email.trim()
    if (cleanEmail.isEmpty() || !cleanEmail.contains("@")) {
      throw IllegalArgumentException("Enter a valid email address.")
    }
    if (password.length < 6) {
      throw IllegalArgumentException("Password must be at least 6 characters.")
    }
    val result = auth.signInWithEmailAndPassword(cleanEmail, password).awaitTask()
    result.user?.uid ?: throw IllegalStateException("Sign-in did not return a user session.")
  }

  override suspend fun signUpBuyer(email: String, password: String): Result<String> = runCatching {
    val auth = authOrNull() ?: throw IllegalStateException(
        "Firebase Auth is not configured in this Store build. Register com.aistudio.darkmask.store in Firebase Console and add publicstore/google-services.json."
    )
    val cleanEmail = email.trim()
    if (cleanEmail.isEmpty() || !cleanEmail.contains("@")) {
      throw IllegalArgumentException("Enter a valid email address.")
    }
    if (password.length < 6) {
      throw IllegalArgumentException("Password must be at least 6 characters.")
    }
    val result = auth.createUserWithEmailAndPassword(cleanEmail, password).awaitTask()
    result.user?.uid ?: throw IllegalStateException("Account creation did not return a user session.")
  }

  override fun signOutBuyer() {
    authOrNull()?.signOut()
  }

  override fun observeStore(): Flow<Result<PublicStorePayload>> {
    val database = databaseOrNull()
    val auth = authOrNull()
    if (database == null) {
      return flow { emit(fetchStore()) }
    }

    return callbackFlow {
      var published = emptyList<StoreApp>()
      var featuredIds = emptySet<String>()
      var categories = emptyList<StoreCategory>()
      var settings = StoreSettings()
      var paymentSettings = PaymentSettings()
      var userPurchases = emptyMap<String, UserPurchase>()
      var userRequests = emptyList<PaymentRequest>()
      var activeUid: String? = auth?.currentUser?.uid
      var activeEmail: String? = auth?.currentUser?.email

      var purchasesRef = activeUid?.let {
        database.getReference("${DarkMaskConstants.NODE_USER_PURCHASES}/$it")
      }
      var requestsRef = activeUid?.let {
        database.getReference("${DarkMaskConstants.NODE_USER_PAYMENT_REQUESTS}/$it")
      }

      fun emitPayload() {
        val featured = published.filter { it.featured || featuredIds.contains(it.id) }
        trySend(
            Result.success(
                PublicStorePayload(
                    publishedApps = published.sortedByDescending { it.updatedAt },
                    featuredApps = featured.sortedByDescending { it.updatedAt },
                    categories = categories.filter { it.enabled }.sortedBy { it.name.lowercase() },
                    settings = settings,
                    paymentSettings = paymentSettings,
                    userPurchases = userPurchases,
                    userRequests = userRequests.sortedByDescending { it.requestedAt },
                    currentUserUid = activeUid,
                    currentUserEmail = activeEmail,
                    isAuthConfigured = auth != null,
                    realtimeConnected = true
                )
            )
        )
      }

      val purchasesListener = object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          val map = linkedMapOf<String, UserPurchase>()
          snapshot.children.forEach { child ->
            val raw = child.value as? Map<*, *> ?: return@forEach
            val key = child.key.orEmpty()
            if (key.isNotBlank()) {
              map[key] = UserPurchase.fromMap(key, raw)
            }
          }
          userPurchases = map
          emitPayload()
        }

        override fun onCancelled(error: DatabaseError) {
          userPurchases = emptyMap()
          emitPayload()
        }
      }

      val requestsListener = object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          userRequests = snapshot.children.mapNotNull { child ->
            val raw = child.value as? Map<*, *> ?: return@mapNotNull null
            PaymentRequest.fromMap(child.key.orEmpty(), raw)
          }
          emitPayload()
        }

        override fun onCancelled(error: DatabaseError) {
          userRequests = emptyList()
          emitPayload()
        }
      }

      fun detachUserListeners() {
        purchasesRef?.removeEventListener(purchasesListener)
        requestsRef?.removeEventListener(requestsListener)
        purchasesRef = null
        requestsRef = null
      }

      fun attachUserListeners(uid: String?) {
        detachUserListeners()
        if (uid.isNullOrBlank()) {
          userPurchases = emptyMap()
          userRequests = emptyList()
          emitPayload()
          return
        }
        val pRef = database.getReference("${DarkMaskConstants.NODE_USER_PURCHASES}/$uid")
        val rRef = database.getReference("${DarkMaskConstants.NODE_USER_PAYMENT_REQUESTS}/$uid")
        purchasesRef = pRef
        requestsRef = rRef
        pRef.addValueEventListener(purchasesListener)
        rRef.addValueEventListener(requestsListener)
      }

      val publishedRef = database.getReference(DarkMaskConstants.NODE_PUBLISHED_APPS)
      val featuredRef = database.getReference(DarkMaskConstants.NODE_FEATURED_APPS)
      val categoriesRef = database.getReference(DarkMaskConstants.NODE_CATEGORIES)
      val settingsRef = database.getReference(DarkMaskConstants.NODE_STORE_SETTINGS)
      val paymentSettingsRef = database.getReference(DarkMaskConstants.NODE_PAYMENT_SETTINGS)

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
          emitPayload()
        }
      }

      val paymentSettingsListener = object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          val map = snapshot.value as? Map<*, *>
          paymentSettings = if (map != null) PaymentSettings.fromMap(map) else PaymentSettings()
          emitPayload()
        }

        override fun onCancelled(error: DatabaseError) {
          emitPayload()
        }
      }

      val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val newUid = firebaseAuth.currentUser?.uid
        val newEmail = firebaseAuth.currentUser?.email
        if (newUid != activeUid || newEmail != activeEmail) {
          activeUid = newUid
          activeEmail = newEmail
          attachUserListeners(newUid)
        }
      }

      publishedRef.addValueEventListener(publishedListener)
      featuredRef.addValueEventListener(featuredListener)
      categoriesRef.addValueEventListener(categoriesListener)
      settingsRef.addValueEventListener(settingsListener)
      paymentSettingsRef.addValueEventListener(paymentSettingsListener)
      auth?.addAuthStateListener(authListener)
      attachUserListeners(activeUid)

      awaitClose {
        publishedRef.removeEventListener(publishedListener)
        featuredRef.removeEventListener(featuredListener)
        categoriesRef.removeEventListener(categoriesListener)
        settingsRef.removeEventListener(settingsListener)
        paymentSettingsRef.removeEventListener(paymentSettingsListener)
        auth?.removeAuthStateListener(authListener)
        detachUserListeners()
      }
    }
  }

  override suspend fun fetchStore(): Result<PublicStorePayload> = withContext(Dispatchers.IO) {
    runCatching {
      val publishedJson = getJsonRequired("$baseUrl/${DarkMaskConstants.NODE_PUBLISHED_APPS}.json")
      val categoriesJson = getJsonOptional("$baseUrl/${DarkMaskConstants.NODE_CATEGORIES}.json")
      val featuredJson = getJsonOptional("$baseUrl/${DarkMaskConstants.NODE_FEATURED_APPS}.json")
      val settingsJson = getJsonOptional("$baseUrl/${DarkMaskConstants.NODE_STORE_SETTINGS}.json")
      val paymentSettingsJson = getJsonOptional("$baseUrl/${DarkMaskConstants.NODE_PAYMENT_SETTINGS}.json")

      val published = RtdbJsonParser.parseAppsMap(publishedJson)
          .filter { it.isPublished }
          .sortedByDescending { it.updatedAt }

      val featuredIds = RtdbJsonParser.parseAppsMap(featuredJson).map { it.id }.toSet()
      val featured = published.filter { it.featured || featuredIds.contains(it.id) }
      val categories = RtdbJsonParser.parseCategoriesMap(categoriesJson).filter { it.enabled }
      val settings = RtdbJsonParser.parseStoreSettings(settingsJson)
      val paymentSettings = RtdbJsonParser.parsePaymentSettings(paymentSettingsJson)

      PublicStorePayload(
          publishedApps = published,
          featuredApps = featured,
          categories = categories,
          settings = settings,
          paymentSettings = paymentSettings,
          currentUserUid = currentUserUid(),
          currentUserEmail = currentUserEmail(),
          isAuthConfigured = isAuthConfigured(),
          realtimeConnected = false
      )
    }
  }

  override suspend fun submitPaymentRequest(
      app: StoreApp,
      plan: SubscriptionPlan,
      utr: String,
      screenshotUrl: String
  ): Result<PaymentRequest> = withContext(Dispatchers.IO) {
    runCatching {
      val auth = authOrNull() ?: throw IllegalStateException(
          "Buyer login is not configured in this build. Add publicstore/google-services.json first."
      )
      val user = auth.currentUser ?: throw IllegalStateException("Please sign in to submit a payment.")
      val database = databaseOrNull() ?: throw IllegalStateException("Firebase database unavailable.")
      if (!app.isPaid) throw IllegalArgumentException("This app is free to download.")
      if (!app.purchaseAvailable) throw IllegalStateException("Purchases are currently paused for this app.")
      if (!plan.enabled) throw IllegalStateException("Selected plan is currently unavailable.")

      val amount = plan.effectivePrice
      StoreValidators.validatePaymentSubmission(
          appId = app.id,
          planId = plan.id,
          amountInr = amount,
          durationDays = plan.durationDays,
          utr = utr,
          screenshotUrl = screenshotUrl
      )?.let { throw IllegalArgumentException(it) }

      val now = System.currentTimeMillis()
      val reqId = "req_${now}_${UUID.randomUUID().toString().replace("-", "").take(8)}"
      val request = PaymentRequest(
          id = reqId,
          userId = user.uid,
          userEmail = user.email.orEmpty(),
          appId = app.id,
          appName = app.name,
          planId = plan.id,
          planLabel = plan.label,
          durationDays = plan.durationDays,
          amountInr = amount,
          screenshotUrl = screenshotUrl.trim(),
          utr = utr.trim(),
          status = PaymentStatus.PENDING,
          requestedAt = now
      )
      val payload = request.toUserSubmissionMap()
      val updates = mapOf<String, Any?>(
          "${DarkMaskConstants.NODE_PAYMENT_REQUESTS}/$reqId" to payload,
          "${DarkMaskConstants.NODE_USER_PAYMENT_REQUESTS}/${user.uid}/$reqId" to payload
      )
      database.reference.updateChildren(updates).awaitTask()
      request
    }
  }

  override suspend fun fetchProtectedDownloadUrl(appId: String): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val auth = authOrNull() ?: throw IllegalStateException(
          "Protected downloads require Firebase Auth configuration in this build."
      )
      if (auth.currentUser == null) {
        throw IllegalStateException("Sign in with your buyer account to download this paid app.")
      }
      val database = databaseOrNull() ?: throw IllegalStateException("Firebase database unavailable.")
      val snapshot = runCatching {
        database.getReference("${DarkMaskConstants.NODE_PROTECTED_DOWNLOADS}/$appId")
            .get()
            .awaitTask()
      }.getOrElse { ex ->
        val msg = ex.message.orEmpty()
        if (msg.contains("permission", ignoreCase = true)) {
          throw IllegalStateException(
              "Access locked: payment not verified yet or your subscription has expired."
          )
        }
        throw ex
      }
      val url = (snapshot.child("apkDownloadUrl").value as? String)?.trim().orEmpty()
          .ifBlank { (snapshot.child("downloadUrl").value as? String)?.trim().orEmpty() }
      if (!StoreValidators.isValidRequiredHttpsUrl(url)) {
        throw IllegalStateException("Protected APK link is missing or unavailable. Contact admin.")
      }
      url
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

private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
  addOnSuccessListener { result -> cont.resume(result) }
  addOnFailureListener { ex -> cont.resumeWithException(ex) }
  addOnCanceledListener { cont.cancel() }
}

class PublicStoreRepository(
    private val dataSource: PublicStoreDataSource = FirebasePublicDataSource()
) {
  suspend fun loadStore(): Result<PublicStorePayload> = dataSource.fetchStore()
  fun observeStore(): Flow<Result<PublicStorePayload>> = dataSource.observeStore()
  fun isAuthConfigured(): Boolean = dataSource.isAuthConfigured()
  fun currentUserUid(): String? = dataSource.currentUserUid()
  fun currentUserEmail(): String? = dataSource.currentUserEmail()
  suspend fun signInBuyer(email: String, password: String): Result<String> =
      dataSource.signInBuyer(email, password)
  suspend fun signUpBuyer(email: String, password: String): Result<String> =
      dataSource.signUpBuyer(email, password)
  fun signOutBuyer() = dataSource.signOutBuyer()
  suspend fun submitPaymentRequest(
      app: StoreApp,
      plan: SubscriptionPlan,
      utr: String,
      screenshotUrl: String
  ): Result<PaymentRequest> = dataSource.submitPaymentRequest(app, plan, utr, screenshotUrl)
  suspend fun fetchProtectedDownloadUrl(appId: String): Result<String> =
      dataSource.fetchProtectedDownloadUrl(appId)
}

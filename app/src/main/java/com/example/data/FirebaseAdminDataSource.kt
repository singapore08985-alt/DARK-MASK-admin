package com.example.data

import android.content.Context
import android.util.Log
import com.darkmask.core.DarkMaskConstants
import com.darkmask.core.MainAiSystemConfig
import com.darkmask.core.PaymentRequest
import com.darkmask.core.PaymentSettings
import com.darkmask.core.RecentChange
import com.darkmask.core.StoreApp
import com.darkmask.core.StoreCategory
import com.darkmask.core.StoreSettings
import com.darkmask.core.StoreValidators
import com.example.BuildConfig
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

private const val TAG = "DarkMaskFirebase"

/**
 * Ensures FirebaseApp is initialized using the generated google-services.json
 * resources, with explicit fallbacks using both FirebaseOptions.fromResource
 * and direct compile-time R.string IDs so initialization succeeds reliably
 * even if FirebaseInitProvider or StringResourceValueReader fails on a device.
 */
object DarkMaskFirebaseInitializer {

  @Volatile
  var lastInitError: String? = null
    private set

  private fun safeString(context: Context, resId: Int): String? {
    if (resId == 0) return null
    return try {
      context.resources.getString(resId).takeIf { it.isNotBlank() }
    } catch (_: Throwable) {
      null
    }
  }

  private fun lookupStringByName(context: Context, appContext: Context, name: String): String? {
    val candidates = linkedSetOf(
        appContext.packageName,
        context.packageName,
        BuildConfig.APPLICATION_ID,
        R::class.java.`package`?.name.orEmpty()
    ).filter { it.isNotBlank() }
    for (pkg in candidates) {
      val id = appContext.resources.getIdentifier(name, "string", pkg)
      if (id != 0) {
        safeString(appContext, id)?.let { return it }
      }
    }
    return null
  }

  /**
   * Builds [FirebaseOptions] directly from the generated google-services.json
   * Android resources without depending solely on Play Services' dynamic
   * StringResourceValueReader lookup.
   */
  fun readFirebaseOptionsFromResources(context: Context): FirebaseOptions? {
    val appContext = context.applicationContext ?: context
    FirebaseOptions.fromResource(appContext)?.let { return it }
    if (context !== appContext) {
      FirebaseOptions.fromResource(context)?.let { return it }
    }

    val appId = safeString(appContext, R.string.google_app_id)
        ?: lookupStringByName(context, appContext, "google_app_id")
    val apiKey = safeString(appContext, R.string.google_api_key)
        ?: lookupStringByName(context, appContext, "google_api_key")
    val projectId = safeString(appContext, R.string.project_id)
        ?: lookupStringByName(context, appContext, "project_id")
    val databaseUrl = safeString(appContext, R.string.firebase_database_url)
        ?: lookupStringByName(context, appContext, "firebase_database_url")
    val gcmSenderId = safeString(appContext, R.string.gcm_defaultSenderId)
        ?: lookupStringByName(context, appContext, "gcm_defaultSenderId")
    val storageBucket = safeString(appContext, R.string.google_storage_bucket)
        ?: lookupStringByName(context, appContext, "google_storage_bucket")

    if (appId.isNullOrBlank() || apiKey.isNullOrBlank() || projectId.isNullOrBlank()) {
      return null
    }

    val builder = FirebaseOptions.Builder()
        .setApplicationId(appId)
        .setApiKey(apiKey)
        .setProjectId(projectId)
    if (!databaseUrl.isNullOrBlank()) builder.setDatabaseUrl(databaseUrl)
    if (!gcmSenderId.isNullOrBlank()) builder.setGcmSenderId(gcmSenderId)
    if (!storageBucket.isNullOrBlank()) builder.setStorageBucket(storageBucket)
    return builder.build()
  }

  fun ensureInitialized(context: Context): FirebaseApp? {
    val appContext = context.applicationContext ?: context
    return try {
      val existing = FirebaseApp.getApps(appContext).firstOrNull()
      if (existing != null) {
        lastInitError = null
        return existing
      }

      val defaultInit = FirebaseApp.initializeApp(appContext)
      if (defaultInit != null) {
        lastInitError = null
        return defaultInit
      }

      // Direct R.string + multi-package fallback backed by app/google-services.json
      val options = readFirebaseOptionsFromResources(context)
      if (options != null) {
        val fromOptions = FirebaseApp.initializeApp(appContext, options)
        lastInitError = null
        return fromOptions
      }

      lastInitError = "google-services.json resources (google_app_id / project_id / google_api_key) not found in package ${appContext.packageName} (appId=${BuildConfig.APPLICATION_ID})."
      Log.e(TAG, lastInitError!!)
      null
    } catch (t: Throwable) {
      lastInitError = "${t.javaClass.simpleName}: ${t.localizedMessage ?: "Firebase init error"}"
      Log.e(TAG, "Failed to initialize FirebaseApp", t)
      null
    }
  }
}

class FirebaseAdminAuthClient(private val context: Context) : AdminAuthClient {

  @Volatile
  private var lastAuthError: String? = null

  private fun authOrNull(): FirebaseAuth? {
    val app = DarkMaskFirebaseInitializer.ensureInitialized(context) ?: run {
      lastAuthError = DarkMaskFirebaseInitializer.lastInitError
      return null
    }
    return try {
      val auth = FirebaseAuth.getInstance(app)
      lastAuthError = null
      auth
    } catch (t: Throwable) {
      lastAuthError = "FirebaseAuth init error: ${t.javaClass.simpleName}: ${t.localizedMessage}"
      Log.e(TAG, lastAuthError!!, t)
      null
    }
  }

  override val isConfigured: Boolean
    get() = authOrNull() != null

  override val configurationError: String?
    get() {
      authOrNull()
      return lastAuthError ?: DarkMaskFirebaseInitializer.lastInitError
    }

  override fun currentUserUid(): String? = authOrNull()?.currentUser?.uid

  override fun currentUserEmail(): String? = authOrNull()?.currentUser?.email

  override suspend fun signInWithEmailPassword(email: String, password: String): AuthResult {
    val auth = authOrNull() ?: return AuthResult.NotConfigured
    return suspendCancellableCoroutine { continuation ->
      auth.signInWithEmailAndPassword(email.trim(), password)
          .addOnCompleteListener { task ->
            if (!continuation.isActive) return@addOnCompleteListener
            if (task.isSuccessful) {
              val user = auth.currentUser
              val uid = user?.uid.orEmpty()
              val userEmail = user?.email.orEmpty().ifBlank { email.trim() }
              if (StoreValidators.isAuthorizedAdmin(uid)) {
                continuation.resume(AuthResult.Authorized(uid = uid, email = userEmail))
              } else {
                // Immediately revoke unauthorized session
                auth.signOut()
                continuation.resume(AuthResult.AccessDenied(email = userEmail, uid = uid))
              }
            } else {
              val message = when (val ex = task.exception) {
                is FirebaseAuthInvalidUserException -> "No admin account found for this email."
                is FirebaseAuthInvalidCredentialsException -> "Invalid email or password."
                else -> ex?.localizedMessage ?: "Authentication failed. Please try again."
              }
              continuation.resume(AuthResult.Error(message))
            }
          }
    }
  }

  override fun signOut() {
    authOrNull()?.signOut()
  }
}

class FirebaseAdminDatabaseClient(private val context: Context) : AdminDatabaseClient {

  @Volatile
  private var lastDbError: String? = null

  private fun databaseOrNull(): FirebaseDatabase? {
    val app = DarkMaskFirebaseInitializer.ensureInitialized(context) ?: run {
      lastDbError = DarkMaskFirebaseInitializer.lastInitError
      return null
    }
    val url = app.options.databaseUrl?.takeIf { it.isNotBlank() }
        ?: DarkMaskConstants.FIREBASE_DATABASE_URL.trimEnd('/')
    return try {
      val db = FirebaseDatabase.getInstance(app, url)
      lastDbError = null
      db
    } catch (t: Throwable) {
      Log.e(TAG, "FirebaseDatabase.getInstance($url) failed", t)
      try {
        val dbFallback = FirebaseDatabase.getInstance(app)
        lastDbError = null
        dbFallback
      } catch (t2: Throwable) {
        lastDbError = "FirebaseDatabase init error: ${t2.javaClass.simpleName}: ${t2.localizedMessage}"
        Log.e(TAG, lastDbError!!, t2)
        null
      }
    }
  }

  private fun configuredProjectMismatch(): String? {
    val app = DarkMaskFirebaseInitializer.ensureInitialized(context) ?: return null
    val actualId = app.options.projectId
    return if (!actualId.isNullOrBlank() && actualId != DarkMaskConstants.FIREBASE_PROJECT_ID) {
      "google-services.json points to '$actualId' instead of '${DarkMaskConstants.FIREBASE_PROJECT_ID}'."
    } else {
      null
    }
  }

  override val isConfigured: Boolean
    get() = databaseOrNull() != null && configuredProjectMismatch() == null

  override val configurationError: String?
    get() {
      configuredProjectMismatch()?.let { return it }
      databaseOrNull()
      return lastDbError ?: DarkMaskFirebaseInitializer.lastInitError
    }

  override fun observeSnapshot(): Flow<Result<AdminDatabaseSnapshot>> {
    configuredProjectMismatch()?.let { mismatch ->
      return flowOf(Result.failure(IllegalStateException(mismatch)))
    }
    val database = databaseOrNull()
        ?: return flowOf(
            Result.failure(
                IllegalStateException(
                    DarkMaskFirebaseInitializer.lastInitError
                        ?: "Missing app/google-services.json for project ${DarkMaskConstants.FIREBASE_PROJECT_ID} (package: com.aistudio.darkmask.admwxq)."
                )
            )
        )

    return callbackFlow {
      var drafts = emptyList<StoreApp>()
      var published = emptyList<StoreApp>()
      var featured = emptySet<String>()
      var categories = emptyList<StoreCategory>()
      var settings = StoreSettings()
      var paymentSettings = PaymentSettings()
      var paymentRequests = emptyList<PaymentRequest>()
      var paymentRequestsSynced = false
      var paymentRequestsError: String? = null
      var protectedUrls = emptyMap<String, String>()
      var protectedDownloadsError: String? = null
      var systemConfig = MainAiSystemConfig()
      var systemConfigSynced = false
      var systemConfigError: String? = null
      var changes = emptyList<RecentChange>()
      var recentChangesError: String? = null

      fun hydrateProtectedUrl(app: StoreApp): StoreApp {
        val protectedUrl = protectedUrls[app.id].orEmpty()
        return if (app.isPaid && app.apkDownloadUrl.isBlank() && protectedUrl.isNotBlank()) {
          app.copy(apkDownloadUrl = protectedUrl, hasProtectedDownload = true)
        } else if (app.isPaid && protectedUrl.isNotBlank() && !app.hasProtectedDownload) {
          app.copy(hasProtectedDownload = true)
        } else {
          app
        }
      }

      fun emitSnapshot() {
        val mergedPublished = published.map(::hydrateProtectedUrl)
        val mergedDrafts = drafts.map(::hydrateProtectedUrl)
        trySend(
            Result.success(
                AdminDatabaseSnapshot(
                    draftApps = mergedDrafts.sortedByDescending { it.updatedAt },
                    publishedApps = mergedPublished.sortedByDescending { it.updatedAt },
                    featuredIds = featured,
                    categories = categories.sortedBy { it.name.lowercase() },
                    storeSettings = settings,
                    paymentSettings = paymentSettings,
                    paymentRequests = paymentRequests.sortedByDescending { it.requestedAt },
                    paymentRequestsSynced = paymentRequestsSynced,
                    paymentRequestsError = paymentRequestsError,
                    protectedDownloadUrls = protectedUrls,
                    protectedDownloadsError = protectedDownloadsError,
                    systemConfig = systemConfig,
                    systemConfigSynced = systemConfigSynced,
                    systemConfigError = systemConfigError,
                    recentChanges = changes.sortedByDescending { it.timestamp }.take(40),
                    recentChangesError = recentChangesError
                )
            )
        )
      }

      fun makeListener(nodeName: String, onData: (DataSnapshot) -> Unit) = object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          onData(snapshot)
          emitSnapshot()
        }

        override fun onCancelled(error: DatabaseError) {
          val msg = if (error.code == DatabaseError.PERMISSION_DENIED) {
            "Permission denied on /$nodeName. Deploy database.rules.json in Firebase Console → Realtime Database → Rules."
          } else {
            "/$nodeName: ${error.message.ifBlank { "Realtime Database sync error." }}"
          }
          trySend(Result.failure(IllegalStateException(msg)))
        }
      }

      val draftRef = database.getReference(DarkMaskConstants.NODE_DRAFT_APPS)
      val publishedRef = database.getReference(DarkMaskConstants.NODE_PUBLISHED_APPS)
      val featuredRef = database.getReference(DarkMaskConstants.NODE_FEATURED_APPS)
      val categoriesRef = database.getReference(DarkMaskConstants.NODE_CATEGORIES)
      val settingsRef = database.getReference(DarkMaskConstants.NODE_STORE_SETTINGS)
      val paymentSettingsRef = database.getReference(DarkMaskConstants.NODE_PAYMENT_SETTINGS)
      val paymentRequestsRef = database.getReference(DarkMaskConstants.NODE_PAYMENT_REQUESTS)
      val protectedRef = database.getReference(DarkMaskConstants.NODE_PROTECTED_DOWNLOADS)
      val systemConfigRef = database.getReference(DarkMaskConstants.NODE_SYSTEM_CONFIG)
      val changesRef = database.getReference(DarkMaskConstants.NODE_RECENT_CHANGES)

      val draftListener = makeListener(DarkMaskConstants.NODE_DRAFT_APPS) { snap ->
        drafts = snap.children.mapNotNull { child ->
          val map = child.value as? Map<*, *> ?: return@mapNotNull null
          StoreApp.fromMap(child.key.orEmpty(), map)
        }
      }
      val publishedListener = makeListener(DarkMaskConstants.NODE_PUBLISHED_APPS) { snap ->
        published = snap.children.mapNotNull { child ->
          val map = child.value as? Map<*, *> ?: return@mapNotNull null
          StoreApp.fromMap(child.key.orEmpty(), map)
        }
      }
      val featuredListener = makeListener(DarkMaskConstants.NODE_FEATURED_APPS) { snap ->
        featured = snap.children.mapNotNull { it.key }.toSet()
      }
      val categoriesListener = makeListener(DarkMaskConstants.NODE_CATEGORIES) { snap ->
        categories = snap.children.mapNotNull { child ->
          val map = child.value as? Map<*, *> ?: return@mapNotNull null
          StoreCategory.fromMap(child.key.orEmpty(), map)
        }
      }
      val settingsListener = makeListener(DarkMaskConstants.NODE_STORE_SETTINGS) { snap ->
        val map = snap.value as? Map<*, *>
        settings = if (map != null) StoreSettings.fromMap(map) else StoreSettings()
      }
      val systemConfigListener = object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          systemConfig = MainAiSystemConfig.fromMap(snapshot.value as? Map<*, *>)
          systemConfigSynced = true
          systemConfigError = null
          emitSnapshot()
        }

        override fun onCancelled(error: DatabaseError) {
          systemConfigSynced = false
          systemConfigError = if (error.code == DatabaseError.PERMISSION_DENIED) {
            "Permission denied on /systemConfig. Publish the updated database.rules.json in Firebase Console → Realtime Database → Rules."
          } else {
            "/systemConfig: ${error.message.ifBlank { "Realtime Database sync error." }}"
          }
          emitSnapshot()
        }
      }
      val paymentSettingsListener = object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          val map = snapshot.value as? Map<*, *>
          paymentSettings = if (map != null) PaymentSettings.fromMap(map) else PaymentSettings()
          emitSnapshot()
        }

        override fun onCancelled(error: DatabaseError) {
          emitSnapshot()
        }
      }
      val paymentRequestsListener = object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          paymentRequests = snapshot.children.mapNotNull { child ->
            val map = child.value as? Map<*, *> ?: return@mapNotNull null
            PaymentRequest.fromMap(child.key.orEmpty(), map)
          }
          paymentRequestsSynced = true
          paymentRequestsError = null
          emitSnapshot()
        }

        override fun onCancelled(error: DatabaseError) {
          paymentRequestsSynced = false
          paymentRequestsError = if (error.code == DatabaseError.PERMISSION_DENIED) {
            "Permission denied on /paymentRequests. Publish updated database.rules.json in Firebase Console → Realtime Database → Rules."
          } else {
            "/paymentRequests: ${error.message.ifBlank { "Realtime Database sync error." }}"
          }
          Log.e(TAG, paymentRequestsError!!)
          emitSnapshot()
        }
      }
      val protectedListener = object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          val map = linkedMapOf<String, String>()
          snapshot.children.forEach { child ->
            val url = (child.child("apkDownloadUrl").value as? String)?.trim().orEmpty()
                .ifBlank { (child.child("downloadUrl").value as? String)?.trim().orEmpty() }
            val key = child.key.orEmpty()
            if (key.isNotBlank() && url.isNotBlank()) map[key] = url
          }
          protectedUrls = map
          protectedDownloadsError = null
          emitSnapshot()
        }

        override fun onCancelled(error: DatabaseError) {
          protectedDownloadsError = if (error.code == DatabaseError.PERMISSION_DENIED) {
            "Permission denied on /protectedDownloads. Deploy updated database.rules.json in Firebase Console."
          } else {
            "/protectedDownloads: ${error.message.ifBlank { "Sync error" }}"
          }
          Log.e(TAG, protectedDownloadsError!!)
          emitSnapshot()
        }
      }
      val changesListener = object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          changes = snapshot.children.mapNotNull { child ->
            val map = child.value as? Map<*, *> ?: return@mapNotNull null
            RecentChange.fromMap(child.key.orEmpty(), map)
          }
          recentChangesError = null
          emitSnapshot()
        }

        override fun onCancelled(error: DatabaseError) {
          recentChangesError = if (error.code == DatabaseError.PERMISSION_DENIED) {
            "Permission denied on /recentChanges. Deploy updated database.rules.json in Firebase Console → Realtime Database → Rules."
          } else {
            "/recentChanges: ${error.message.ifBlank { "Sync error" }}"
          }
          Log.e(TAG, recentChangesError!!)
          emitSnapshot()
        }
      }

      draftRef.addValueEventListener(draftListener)
      publishedRef.addValueEventListener(publishedListener)
      featuredRef.addValueEventListener(featuredListener)
      categoriesRef.addValueEventListener(categoriesListener)
      settingsRef.addValueEventListener(settingsListener)
      paymentSettingsRef.addValueEventListener(paymentSettingsListener)
      paymentRequestsRef.addValueEventListener(paymentRequestsListener)
      protectedRef.addValueEventListener(protectedListener)
      systemConfigRef.addValueEventListener(systemConfigListener)
      changesRef.addValueEventListener(changesListener)

      awaitClose {
        draftRef.removeEventListener(draftListener)
        publishedRef.removeEventListener(publishedListener)
        featuredRef.removeEventListener(featuredListener)
        categoriesRef.removeEventListener(categoriesListener)
        settingsRef.removeEventListener(settingsListener)
        paymentSettingsRef.removeEventListener(paymentSettingsListener)
        paymentRequestsRef.removeEventListener(paymentRequestsListener)
        protectedRef.removeEventListener(protectedListener)
        systemConfigRef.removeEventListener(systemConfigListener)
        changesRef.removeEventListener(changesListener)
      }
    }
  }

  override suspend fun applyMultiPathUpdate(updates: Map<String, Any?>): Result<Unit> {
    val database = databaseOrNull()
        ?: return Result.failure(
            IllegalStateException(
                DarkMaskFirebaseInitializer.lastInitError
                    ?: "Firebase is not configured. Add app/google-services.json for ${DarkMaskConstants.FIREBASE_PROJECT_ID}."
            )
        )
    return suspendCancellableCoroutine { continuation ->
      database.reference.updateChildren(updates)
          .addOnCompleteListener { task ->
            if (!continuation.isActive) return@addOnCompleteListener
            if (task.isSuccessful) {
              continuation.resume(Result.success(Unit))
            } else {
              val ex = task.exception
              val message = if (ex?.message?.contains("Permission denied", ignoreCase = true) == true) {
                val signedInUid = runCatching {
                  DarkMaskFirebaseInitializer.ensureInitialized(context)?.let { FirebaseAuth.getInstance(it).currentUser?.uid }
                }.getOrNull()
                val topPaths = updates.keys
                    .map { "/" + it.substringBefore("/") }
                    .distinct()
                    .joinToString(", ")
                val uidNote = if (signedInUid.isNullOrBlank()) {
                  "No signed-in Firebase Auth user detected."
                } else if (signedInUid != DarkMaskConstants.AUTHORIZED_ADMIN_UID) {
                  "Signed-in UID ($signedInUid) does not match authorized owner UID (${DarkMaskConstants.AUTHORIZED_ADMIN_UID})."
                } else {
                  "Signed-in UID matches owner; publish updated database.rules.json in Firebase Console (paths: $topPaths)."
                }
                "Permission denied by Firebase Security Rules. $uidNote"
              } else {
                ex?.localizedMessage ?: "Failed to update Firebase Realtime Database."
              }
              Log.e(TAG, "applyMultiPathUpdate failed: ${ex?.message ?: message}")
              continuation.resume(Result.failure(IllegalStateException(message)))
            }
          }
    }
  }

  override fun serverTimestampValue(): Any = ServerValue.TIMESTAMP

  override suspend fun fetchProtectedDownloadUrl(appId: String): Result<String?> {
    val cleanAppId = appId.trim()
    if (cleanAppId.isBlank()) {
      return Result.failure(IllegalArgumentException("App ID is blank."))
    }
    val database = databaseOrNull()
        ?: return Result.failure(
            IllegalStateException(
                DarkMaskFirebaseInitializer.lastInitError
                    ?: "Firebase is not configured for ${DarkMaskConstants.FIREBASE_PROJECT_ID}."
            )
        )
    return suspendCancellableCoroutine { continuation ->
      database.getReference(DarkMaskConstants.NODE_PROTECTED_DOWNLOADS).child(cleanAppId).get()
          .addOnCompleteListener { task ->
            if (!continuation.isActive) return@addOnCompleteListener
            if (task.isSuccessful) {
              val snap = task.result
              val url = (snap?.child("apkDownloadUrl")?.value as? String)?.trim().orEmpty()
                  .ifBlank { (snap?.child("downloadUrl")?.value as? String)?.trim().orEmpty() }
                  .ifBlank { null }
              continuation.resume(Result.success(url))
            } else {
              val ex = task.exception
              val message = if (ex?.message?.contains("Permission denied", ignoreCase = true) == true) {
                "Permission denied reading /protectedDownloads/$cleanAppId. Confirm owner UID login and published database.rules.json."
              } else {
                ex?.localizedMessage ?: "Failed to verify /protectedDownloads/$cleanAppId."
              }
              continuation.resume(Result.failure(IllegalStateException(message)))
            }
          }
    }
  }

  override suspend fun fetchSystemConfig(): Result<MainAiSystemConfig> {
    val database = databaseOrNull()
        ?: return Result.failure(
            IllegalStateException(
                DarkMaskFirebaseInitializer.lastInitError
                    ?: "Firebase is not configured for ${DarkMaskConstants.FIREBASE_PROJECT_ID}."
            )
        )
    return suspendCancellableCoroutine { continuation ->
      database.getReference(DarkMaskConstants.NODE_SYSTEM_CONFIG).get()
          .addOnCompleteListener { task ->
            if (!continuation.isActive) return@addOnCompleteListener
            if (task.isSuccessful) {
              val map = task.result?.value as? Map<*, *>
              continuation.resume(Result.success(MainAiSystemConfig.fromMap(map)))
            } else {
              val ex = task.exception
              val message = if (ex?.message?.contains("Permission denied", ignoreCase = true) == true) {
                "Permission denied on /systemConfig. Publish the updated database.rules.json in Firebase Console."
              } else {
                ex?.localizedMessage ?: "Failed to refresh /systemConfig from Firebase."
              }
              continuation.resume(Result.failure(IllegalStateException(message)))
            }
          }
    }
  }
}

package com.example.data

import android.content.Context
import com.darkmask.core.DarkMaskConstants
import com.darkmask.core.RecentChange
import com.darkmask.core.StoreApp
import com.darkmask.core.StoreCategory
import com.darkmask.core.StoreSettings
import com.darkmask.core.StoreValidators
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class FirebaseAdminAuthClient(private val context: Context) : AdminAuthClient {

  private fun authOrNull(): FirebaseAuth? {
    return runCatching {
      if (FirebaseApp.getApps(context).isEmpty()) {
        FirebaseApp.initializeApp(context)
      }
      if (FirebaseApp.getApps(context).isEmpty()) null else FirebaseAuth.getInstance()
    }.getOrNull()
  }

  override val isConfigured: Boolean
    get() = authOrNull() != null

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

  private fun databaseOrNull(): FirebaseDatabase? {
    return runCatching {
      if (FirebaseApp.getApps(context).isEmpty()) {
        FirebaseApp.initializeApp(context)
      }
      if (FirebaseApp.getApps(context).isEmpty()) {
        null
      } else {
        FirebaseDatabase.getInstance(DarkMaskConstants.FIREBASE_DATABASE_URL)
      }
    }.getOrNull()
  }

  private fun configuredProjectMismatch(): String? {
    return runCatching {
      val app = FirebaseApp.getApps(context).firstOrNull() ?: return null
      val actualId = app.options.projectId
      if (!actualId.isNullOrBlank() && actualId != DarkMaskConstants.FIREBASE_PROJECT_ID) {
        "google-services.json points to '$actualId' instead of '${DarkMaskConstants.FIREBASE_PROJECT_ID}'."
      } else {
        null
      }
    }.getOrNull()
  }

  override val isConfigured: Boolean
    get() = databaseOrNull() != null && configuredProjectMismatch() == null

  override fun observeSnapshot(): Flow<Result<AdminDatabaseSnapshot>> {
    configuredProjectMismatch()?.let { mismatch ->
      return flowOf(Result.failure(IllegalStateException(mismatch)))
    }
    val database = databaseOrNull()
        ?: return flowOf(
            Result.failure(
                IllegalStateException(
                    "Missing app/google-services.json for project ${DarkMaskConstants.FIREBASE_PROJECT_ID} (package: com.aistudio.darkmask.admwxq)."
                )
            )
        )

    return callbackFlow {
      var drafts = emptyList<StoreApp>()
      var published = emptyList<StoreApp>()
      var featured = emptySet<String>()
      var categories = emptyList<StoreCategory>()
      var settings = StoreSettings()
      var changes = emptyList<RecentChange>()

      fun emitSnapshot() {
        trySend(
            Result.success(
                AdminDatabaseSnapshot(
                    draftApps = drafts.sortedByDescending { it.updatedAt },
                    publishedApps = published.sortedByDescending { it.updatedAt },
                    featuredIds = featured,
                    categories = categories.sortedBy { it.name.lowercase() },
                    storeSettings = settings,
                    recentChanges = changes.sortedByDescending { it.timestamp }.take(40)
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
      val changesListener = makeListener(DarkMaskConstants.NODE_RECENT_CHANGES) { snap ->
        changes = snap.children.mapNotNull { child ->
          val map = child.value as? Map<*, *> ?: return@mapNotNull null
          RecentChange.fromMap(child.key.orEmpty(), map)
        }
      }

      draftRef.addValueEventListener(draftListener)
      publishedRef.addValueEventListener(publishedListener)
      featuredRef.addValueEventListener(featuredListener)
      categoriesRef.addValueEventListener(categoriesListener)
      settingsRef.addValueEventListener(settingsListener)
      changesRef.addValueEventListener(changesListener)

      awaitClose {
        draftRef.removeEventListener(draftListener)
        publishedRef.removeEventListener(publishedListener)
        featuredRef.removeEventListener(featuredListener)
        categoriesRef.removeEventListener(categoriesListener)
        settingsRef.removeEventListener(settingsListener)
        changesRef.removeEventListener(changesListener)
      }
    }
  }

  override suspend fun applyMultiPathUpdate(updates: Map<String, Any?>): Result<Unit> {
    val database = databaseOrNull()
        ?: return Result.failure(
            IllegalStateException(
                "Firebase is not configured. Add app/google-services.json for ${DarkMaskConstants.FIREBASE_PROJECT_ID}."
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
                "Permission denied by Firebase Security Rules. Only the authorized owner UID can modify data."
              } else {
                ex?.localizedMessage ?: "Failed to update Firebase Realtime Database."
              }
              continuation.resume(Result.failure(IllegalStateException(message)))
            }
          }
    }
  }
}

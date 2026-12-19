package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.darkmask.core.DarkMaskConstants
import com.example.data.FirebaseAdminAuthClient
import com.example.data.FirebaseAdminDatabaseClient
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FirebaseInitDiagnosticTest {

  @Test
  fun `verify google-services resources and Firebase initialization`() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    val resIdProject = context.resources.getIdentifier("project_id", "string", context.packageName)
    val resIdUrl = context.resources.getIdentifier("firebase_database_url", "string", context.packageName)
    val resIdAppId = context.resources.getIdentifier("google_app_id", "string", context.packageName)
    assertTrue("project_id resource missing", resIdProject != 0)
    assertTrue("firebase_database_url resource missing", resIdUrl != 0)
    assertTrue("google_app_id resource missing", resIdAppId != 0)

    val projectId = context.getString(resIdProject)
    val dbUrl = context.getString(resIdUrl)
    val appId = context.getString(resIdAppId)
    println("PKG=${context.packageName} PROJECT=$projectId URL=$dbUrl APP_ID=$appId")

    assertEquals("com.aistudio.darkmask.admwxq", context.packageName)
    assertEquals(DarkMaskConstants.FIREBASE_PROJECT_ID, projectId)
    assertTrue(dbUrl.startsWith("https://dark-mask-ai-r-default-rtdb.firebaseio.com"))

    val app = if (FirebaseApp.getApps(context).isEmpty()) {
      FirebaseApp.initializeApp(context)
    } else {
      FirebaseApp.getInstance()
    }
    assertNotNull("FirebaseApp.initializeApp returned null!", app)
    assertEquals(DarkMaskConstants.FIREBASE_PROJECT_ID, app!!.options.projectId)

    val auth = FirebaseAuth.getInstance(app)
    assertNotNull("FirebaseAuth.getInstance returned null", auth)

    val db = FirebaseDatabase.getInstance(app, DarkMaskConstants.FIREBASE_DATABASE_URL)
    assertNotNull("FirebaseDatabase.getInstance returned null", db)

    val authClient = FirebaseAdminAuthClient(context)
    val dbClient = FirebaseAdminDatabaseClient(context)
    assertTrue("FirebaseAdminAuthClient.isConfigured was FALSE!", authClient.isConfigured)
    assertTrue("FirebaseAdminDatabaseClient.isConfigured was FALSE!", dbClient.isConfigured)
  }
}

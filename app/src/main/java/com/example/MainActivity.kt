package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.example.data.AdminRepository
import com.example.data.DarkMaskFirebaseInitializer
import com.example.data.FirebaseAdminAuthClient
import com.example.data.FirebaseAdminDatabaseClient
import com.example.ui.AdminViewModel
import com.example.ui.DarkMaskAdminApp
import com.example.ui.theme.DarkMaskAdminTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
        statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
    )

    DarkMaskFirebaseInitializer.ensureInitialized(applicationContext)

    val repository = AdminRepository(
        authClient = FirebaseAdminAuthClient(applicationContext),
        dbClient = FirebaseAdminDatabaseClient(applicationContext)
    )
    val viewModel = ViewModelProvider(
        this,
        AdminViewModel.Factory(repository)
    )[AdminViewModel::class.java]

    setContent {
      DarkMaskAdminTheme {
        DarkMaskAdminApp(viewModel = viewModel)
      }
    }
  }
}

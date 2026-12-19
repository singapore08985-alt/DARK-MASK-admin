package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.darkmask.core.DarkMaskConstants
import com.example.BuildConfig
import com.example.R
import com.example.ui.AdminSessionState
import com.example.ui.components.CyberAtmosphereBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonBadge
import com.example.ui.components.NeonGradientButton
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AdminAuthScreen(
    session: AdminSessionState,
    isFirebaseConfigured: Boolean,
    authError: String?,
    onSignIn: (String, String) -> Unit,
    onDismissAccessDenied: () -> Unit,
    firebaseConfigError: String? = null
) {
  CyberAtmosphereBackground {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
      Column(
          modifier = Modifier
              .fillMaxWidth()
              .widthIn(max = 440.dp),
          horizontalAlignment = Alignment.CenterHorizontally
      ) {
        AnimatedContent(
            targetState = session is AdminSessionState.AccessDenied,
            label = "auth_state_switch"
        ) { isDenied ->
          if (isDenied && session is AdminSessionState.AccessDenied) {
            AccessDeniedCard(
                email = session.email,
                uid = session.uid,
                onBackToLogin = onDismissAccessDenied
            )
          } else {
            LoginPortalCard(
                isAuthenticating = session is AdminSessionState.Authenticating,
                isFirebaseConfigured = isFirebaseConfigured,
                firebaseConfigError = firebaseConfigError,
                authError = authError,
                onSignIn = onSignIn
            )
          }
        }
      }
    }
  }
}

@Composable
private fun LoginPortalCard(
    isAuthenticating: Boolean,
    isFirebaseConfigured: Boolean,
    firebaseConfigError: String?,
    authError: String?,
    onSignIn: (String, String) -> Unit
) {
  var email by rememberSaveable { mutableStateOf("") }
  var password by rememberSaveable { mutableStateOf("") }
  var passwordVisible by remember { mutableStateOf(false) }

  Column(
      modifier = Modifier.fillMaxWidth(),
      horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Box(
        modifier = Modifier
            .size(92.dp)
            .clip(RoundedCornerShape(24.dp))
            .border(
                width = 1.5.dp,
                brush = Brush.linearGradient(listOf(NeonPurple, ElectricBlue)),
                shape = RoundedCornerShape(24.dp)
            )
    ) {
      Image(
          painter = painterResource(id = R.drawable.img_admin_icon),
          contentDescription = "DARK MASK AI emblem",
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize()
      )
    }

    Spacer(Modifier.height(16.dp))
    NeonBadge(text = "Owner Control Plane", color = ElectricBlue, dot = true)
    Spacer(Modifier.height(10.dp))
    Text(
        text = stringResource(R.string.admin_brand_title),
        style = MaterialTheme.typography.displaySmall,
        color = TextPrimary,
        textAlign = TextAlign.Center
    )
    Text(
        text = stringResource(R.string.admin_brand_subtitle),
        style = MaterialTheme.typography.labelMedium,
        color = ElectricBlueSoft,
        textAlign = TextAlign.Center
    )

    Spacer(Modifier.height(22.dp))

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(22.dp)
    ) {
      Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Icon(
            imageVector = Icons.Rounded.Security,
            contentDescription = null,
            tint = NeonPurple,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = stringResource(R.string.login_title),
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary
        )
      }
      Spacer(Modifier.height(4.dp))
      Text(
          text = stringResource(R.string.login_subtitle),
          style = MaterialTheme.typography.bodySmall,
          color = TextSecondary
      )

      if (!isFirebaseConfigured) {
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(AmberGlow.copy(alpha = 0.12f))
                .border(1.dp, AmberGlow.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
          Icon(
              imageVector = Icons.Rounded.Info,
              contentDescription = "Configuration notice",
              tint = AmberGlow,
              modifier = Modifier.size(18.dp)
          )
          Column {
            Text(
                text = "Firebase Config Required",
                style = MaterialTheme.typography.labelLarge,
                color = AmberGlow
            )
            Text(
                text = firebaseConfigError?.takeIf { it.isNotBlank() }
                    ?: "Download google-services.json from Firebase Console (${DarkMaskConstants.FIREBASE_PROJECT_ID}) for package com.aistudio.darkmask.admwxq and upload it to app/google-services.json.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
          }
        }
      } else {
        Spacer(Modifier.height(14.dp))
        NeonBadge(
            text = "Firebase Connected • ${DarkMaskConstants.FIREBASE_PROJECT_ID}",
            color = EmeraldGlow,
            dot = true,
            modifier = Modifier.testTag("firebase_connected_badge")
        )
      }

      Spacer(Modifier.height(18.dp))

      val fieldColors = OutlinedTextFieldDefaults.colors(
          focusedBorderColor = ElectricBlue,
          unfocusedBorderColor = GlassBorderSubtle,
          focusedContainerColor = ObsidianSurface.copy(alpha = 0.7f),
          unfocusedContainerColor = ObsidianSurface.copy(alpha = 0.5f),
          focusedTextColor = TextPrimary,
          unfocusedTextColor = TextPrimary,
          focusedLabelColor = ElectricBlueSoft,
          unfocusedLabelColor = TextMuted,
          cursorColor = ElectricBlue
      )

      OutlinedTextField(
          value = email,
          onValueChange = { email = it },
          label = { Text(stringResource(R.string.email_label)) },
          leadingIcon = {
            Icon(Icons.Rounded.Email, contentDescription = null, tint = ElectricBlueSoft)
          },
          singleLine = true,
          keyboardOptions = KeyboardOptions(
              keyboardType = KeyboardType.Email,
              imeAction = ImeAction.Next
          ),
          colors = fieldColors,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
              .fillMaxWidth()
              .testTag("admin_email_input")
      )

      Spacer(Modifier.height(12.dp))

      OutlinedTextField(
          value = password,
          onValueChange = { password = it },
          label = { Text(stringResource(R.string.password_label)) },
          leadingIcon = {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = NeonPurple)
          },
          trailingIcon = {
            IconButton(
                onClick = { passwordVisible = !passwordVisible },
                modifier = Modifier.testTag("toggle_password_visibility")
            ) {
              Icon(
                  imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                  contentDescription = if (passwordVisible) "Hide password" else "Show password",
                  tint = TextSecondary
              )
            }
          },
          visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
          singleLine = true,
          keyboardOptions = KeyboardOptions(
              keyboardType = KeyboardType.Password,
              imeAction = ImeAction.Done
          ),
          keyboardActions = KeyboardActions(
              onDone = {
                if (!isAuthenticating) onSignIn(email, password)
              }
          ),
          colors = fieldColors,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
              .fillMaxWidth()
              .testTag("admin_password_input")
      )

      if (!authError.isNullOrBlank()) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = authError,
            style = MaterialTheme.typography.bodySmall,
            color = CrimsonGlow,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(CrimsonGlow.copy(alpha = 0.12f))
                .border(1.dp, CrimsonGlow.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                .padding(10.dp)
                .testTag("auth_error_banner")
        )
      }

      Spacer(Modifier.height(18.dp))

      if (isAuthenticating) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            contentAlignment = Alignment.Center
        ) {
          CircularProgressIndicator(
              color = ElectricBlue,
              strokeWidth = 3.dp,
              modifier = Modifier.size(28.dp)
          )
        }
      } else {
        NeonGradientButton(
            text = stringResource(R.string.sign_in_button),
            icon = Icons.Rounded.VpnKey,
            onClick = { onSignIn(email, password) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("login_button")
        )
      }

      Spacer(Modifier.height(14.dp))
      Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
            text = "RTDB: ${DarkMaskConstants.FIREBASE_PROJECT_ID}",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
        Text(
            text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) • SPARK",
            style = MaterialTheme.typography.labelSmall,
            color = ElectricBlueSoft
        )
      }
    }

    Spacer(Modifier.height(14.dp))
    Text(
        text = "Secured by Firebase Auth & Realtime Database Rules\nNo public registration • No guest access",
        style = MaterialTheme.typography.bodySmall,
        color = TextMuted,
        textAlign = TextAlign.Center
    )
  }
}

@Composable
private fun AccessDeniedCard(
    email: String,
    uid: String,
    onBackToLogin: () -> Unit
) {
  GlassCard(
      modifier = Modifier
          .fillMaxWidth()
          .testTag("access_denied_screen"),
      accentBrush = Brush.linearGradient(
          listOf(CrimsonGlow.copy(alpha = 0.7f), Color.White.copy(alpha = 0.08f))
      ),
      contentPadding = PaddingValues(24.dp)
  ) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Box(
          modifier = Modifier
              .size(68.dp)
              .clip(CircleShape)
              .background(CrimsonGlow.copy(alpha = 0.16f))
              .border(1.5.dp, CrimsonGlow, CircleShape),
          contentAlignment = Alignment.Center
      ) {
        Icon(
            imageVector = Icons.Rounded.Block,
            contentDescription = "Access Denied",
            tint = CrimsonGlow,
            modifier = Modifier.size(34.dp)
        )
      }
      Spacer(Modifier.height(16.dp))
      Text(
          text = stringResource(R.string.access_denied_title),
          style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
          color = CrimsonGlow
      )
      Spacer(Modifier.height(8.dp))
      Text(
          text = stringResource(R.string.access_denied_message),
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
          textAlign = TextAlign.Center
      )
      Spacer(Modifier.height(14.dp))
      Column(
          modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(ObsidianSurface.copy(alpha = 0.8f))
              .border(1.dp, GlassBorderSubtle, RoundedCornerShape(12.dp))
              .padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        Text("Rejected Account: $email", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
        Text("UID: ${uid.ifBlank { "unknown" }}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Text("Session status: Automatically signed out", style = MaterialTheme.typography.labelSmall, color = CrimsonGlow)
      }
      Spacer(Modifier.height(18.dp))
      OutlinedButton(
          onClick = onBackToLogin,
          modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("access_denied_back_button")
      ) {
        Text("Return to Login", color = TextPrimary)
      }
    }
  }
}

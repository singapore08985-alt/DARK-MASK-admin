package com.darkmask.store

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.darkmask.core.StoreApp
import com.darkmask.core.StoreStatus
import com.darkmask.core.StoreValidators

class StoreMainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
        statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
    )
    val vm = ViewModelProvider(
        this,
        PublicStoreViewModel.Factory(PublicStoreRepository(FirebasePublicDataSource(applicationContext)))
    )[PublicStoreViewModel::class.java]

    setContent {
      DarkMaskStoreTheme {
        PublicStoreScreen(viewModel = vm)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PublicStoreScreen(viewModel: PublicStoreViewModel) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  var selectedApp by remember { mutableStateOf<StoreApp?>(null) }
  var showAccountSheet by remember { mutableStateOf(false) }

  fun openHttpsUrl(url: String) {
    if (!StoreValidators.isValidRequiredHttpsUrl(url)) {
      Toast.makeText(context, "Invalid APK download link.", Toast.LENGTH_SHORT).show()
      return
    }
    runCatching {
      val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url.trim()))
      context.startActivity(intent)
    }.onFailure {
      Toast.makeText(context, "Unable to open APK link on this device.", Toast.LENGTH_SHORT).show()
    }
  }

  fun handlePrimaryAction(app: StoreApp) {
    if (!app.isPaid) {
      if (!state.settings.downloadsEnabled || !app.downloadEnabled) {
        Toast.makeText(context, "Downloads are currently disabled for this app.", Toast.LENGTH_SHORT).show()
        return
      }
      openHttpsUrl(app.apkDownloadUrl)
      return
    }
    when (state.accessStateFor(app)) {
      PaidAppAccessState.ACTIVE -> {
        if (!state.settings.downloadsEnabled || !app.downloadEnabled) {
          Toast.makeText(context, "Downloads are currently disabled for this app.", Toast.LENGTH_SHORT).show()
          return
        }
        viewModel.requestProtectedDownload(app) { verifiedUrl ->
          openHttpsUrl(verifiedUrl)
        }
      }
      else -> {
        selectedApp = app
      }
    }
  }

  Scaffold(
      containerColor = StoreBg,
      contentWindowInsets = WindowInsets.safeDrawing
  ) { innerPadding ->
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
    ) {
      // Public Header (ZERO admin controls)
      Row(
          modifier = Modifier
              .fillMaxWidth()
              .background(StoreSurface)
              .padding(horizontal = 16.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
          if (state.settings.storeLogoUrl.isNotBlank() && StoreValidators.isValidRequiredHttpsUrl(state.settings.storeLogoUrl)) {
            AsyncImage(
                model = state.settings.storeLogoUrl,
                contentDescription = "Store logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
          } else {
            Image(
                painter = painterResource(id = R.drawable.img_store_icon),
                contentDescription = "Store emblem",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
          }
          Column {
            Text(
                text = state.settings.storeName,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = StoreText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (state.isSignedIn) "SIGNED IN • LIVE STORE" else "PUBLIC APP STORE",
                style = MaterialTheme.typography.labelSmall,
                color = if (state.isSignedIn) StoreEmerald else StoreBlue
            )
          }
        }
        IconButton(
            onClick = { showAccountSheet = true },
            modifier = Modifier.testTag("store_account_button")
        ) {
          Icon(
              Icons.Rounded.AccountCircle,
              contentDescription = if (state.isSignedIn) "My account and purchases" else "Sign in",
              tint = if (state.isSignedIn) StoreEmerald else StoreText
          )
        }
        IconButton(onClick = viewModel::refresh, modifier = Modifier.testTag("store_refresh_button")) {
          Icon(Icons.Rounded.Refresh, contentDescription = "Refresh store", tint = StoreBlue)
        }
      }

      if (state.isLoading) {
        LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth(),
            color = StoreBlue,
            trackColor = StoreSurface
        )
      }

      state.statusBanner?.let { message ->
        val accent = if (state.statusIsError) StoreCrimson else StoreEmerald
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(accent.copy(alpha = 0.14f))
                .border(0.5.dp, accent.copy(alpha = 0.4f))
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("store_status_banner"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
              text = message,
              style = MaterialTheme.typography.bodyMedium,
              color = accent,
              modifier = Modifier.weight(1f)
          )
          IconButton(onClick = viewModel::clearBanner) {
            Icon(Icons.Rounded.Close, contentDescription = "Dismiss message", tint = accent, modifier = Modifier.size(18.dp))
          }
        }
      }

      if (state.settings.status == StoreStatus.MAINTENANCE) {
        StoreStatusScreen(
            icon = Icons.Rounded.Construction,
            title = "Under Maintenance",
            message = state.settings.announcementMessage.ifBlank {
              "Infotech Success App Store is currently undergoing scheduled maintenance. Please check back shortly."
            },
            accent = StoreAmber
        )
        return@Column
      }

      if (state.settings.status == StoreStatus.CLOSED) {
        StoreStatusScreen(
            icon = Icons.Rounded.Lock,
            title = "Store Temporarily Closed",
            message = state.settings.announcementMessage.ifBlank {
              "The store is temporarily closed by the administrator."
            },
            accent = StoreCrimson
        )
        return@Column
      }

      LazyColumn(
          modifier = Modifier
              .fillMaxSize()
              .testTag("public_store_list"),
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        // Hero Banner
        item {
          Box(
              modifier = Modifier
                  .fillMaxWidth()
                  .height(150.dp)
                  .clip(RoundedCornerShape(22.dp))
                  .border(1.dp, Brush.linearGradient(listOf(StorePurple, StoreBlue)), RoundedCornerShape(22.dp))
          ) {
            if (state.settings.homeBannerUrl.isNotBlank() && StoreValidators.isValidRequiredHttpsUrl(state.settings.homeBannerUrl)) {
              AsyncImage(
                  model = state.settings.homeBannerUrl,
                  contentDescription = "Store banner",
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize()
              )
            } else {
              Image(
                  painter = painterResource(id = R.drawable.img_store_banner),
                  contentDescription = "Store banner",
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize()
              )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(StoreBg.copy(alpha = 0.55f))
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.Bottom
            ) {
              Text(state.settings.storeName, style = MaterialTheme.typography.headlineMedium, color = StoreText)
              if (state.settings.storeDescription.isNotBlank()) {
                Text(
                    text = state.settings.storeDescription,
                    style = MaterialTheme.typography.bodyMedium,
                    color = StoreTextMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
              }
            }
          }
        }

        if (state.settings.announcementMessage.isNotBlank()) {
          item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(StorePurple.copy(alpha = 0.16f))
                    .border(1.dp, StorePurple.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Icon(Icons.Rounded.Campaign, contentDescription = null, tint = StoreBlue)
              Text(state.settings.announcementMessage, style = MaterialTheme.typography.bodyMedium, color = StoreText)
            }
          }
        }

        // Featured Carousel
        if (state.featuredApps.isNotEmpty()) {
          item {
            Text("Featured Apps", style = MaterialTheme.typography.titleLarge, color = StoreText)
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              items(state.featuredApps, key = { it.id }) { app ->
                val access = state.accessStateFor(app)
                FeaturedAppCard(
                    app = app,
                    accessState = access,
                    downloadsAllowed = state.settings.downloadsEnabled && app.downloadEnabled,
                    onClick = { selectedApp = app },
                    onPrimaryAction = { handlePrimaryAction(app) }
                )
              }
            }
          }
        }

        // Search
        item {
          OutlinedTextField(
              value = state.searchQuery,
              onValueChange = viewModel::updateSearch,
              placeholder = { Text("Search apps...") },
              leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = StoreBlue) },
              singleLine = true,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().testTag("store_search_input")
          )
        }

        // Category filter chips
        if (state.categories.isNotEmpty()) {
          item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              item {
                FilterChip(
                    selected = state.selectedCategory == "All",
                    onClick = { viewModel.selectCategory("All") },
                    label = { Text("All") }
                )
              }
              items(state.categories, key = { it.id }) { cat ->
                FilterChip(
                    selected = state.selectedCategory.equals(cat.name, ignoreCase = true),
                    onClick = { viewModel.selectCategory(cat.name) },
                    label = { Text(cat.name) }
                )
              }
            }
          }
        }

        if (!state.error.isNullOrBlank()) {
          item {
            Text(
                text = state.error!!,
                style = MaterialTheme.typography.bodyMedium,
                color = StoreCrimson
            )
          }
        }

        val apps = state.filteredApps
        if (!state.isLoading && apps.isEmpty()) {
          item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(StoreCard)
                    .border(1.dp, StoreBorder, RoundedCornerShape(20.dp))
                    .padding(32.dp)
                    .testTag("empty_store_state"),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
              Icon(Icons.Rounded.Apps, contentDescription = null, tint = StoreBlue, modifier = Modifier.size(44.dp))
              Spacer(Modifier.height(10.dp))
              Text(
                  text = stringResource(R.string.store_empty_message),
                  style = MaterialTheme.typography.titleLarge,
                  color = StoreText
              )
              Spacer(Modifier.height(4.dp))
              Text(
                  text = stringResource(R.string.store_empty_hint),
                  style = MaterialTheme.typography.bodyMedium,
                  color = StoreTextMuted
              )
            }
          }
        } else {
          items(apps, key = { it.id }) { app ->
            val access = state.accessStateFor(app)
            PublicAppRowCard(
                app = app,
                accessState = access,
                downloadsAllowed = state.settings.downloadsEnabled && app.downloadEnabled,
                onClick = { selectedApp = app },
                onPrimaryAction = { handlePrimaryAction(app) }
            )
          }
        }
      }
    }
  }

  val liveSelectedApp = selectedApp?.let { sel ->
    state.publishedApps.firstOrNull { it.id == sel.id } ?: sel
  }
  liveSelectedApp?.let { app ->
    if (app.isPaid) {
      PaidAppPurchaseSheet(
          app = app,
          state = state,
          onDismiss = { selectedApp = null },
          onOpenAccount = { showAccountSheet = true },
          onSubmitPayment = { targetApp, plan, utr, screenshot, onDone ->
            viewModel.submitPayment(targetApp, plan, utr, screenshot) { res ->
              if (res.isSuccess) onDone()
            }
          },
          onProtectedDownload = { targetApp ->
            viewModel.requestProtectedDownload(targetApp) { verifiedUrl ->
              openHttpsUrl(verifiedUrl)
            }
          }
      )
    } else {
      ModalBottomSheet(
          onDismissRequest = { selectedApp = null },
          containerColor = StoreSurface
      ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            AppLogoBox(app)
            Column(modifier = Modifier.weight(1f)) {
              Text(app.name, style = MaterialTheme.typography.headlineMedium, color = StoreText)
              val meta = buildList {
                add(app.category)
                add("Version ${app.version}")
                if (app.fileSize.isNotBlank() && app.fileSize != "—") add(app.fileSize)
                add("Free")
              }.joinToString(" • ")
              Text(meta, style = MaterialTheme.typography.labelSmall, color = StoreEmerald)
            }
          }
          if (app.description.isNotBlank()) {
            Text(app.description, style = MaterialTheme.typography.bodyMedium, color = StoreTextMuted)
          }
          if (app.updateNotes.isNotBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StoreCard)
                    .border(1.dp, StoreBorder, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Text("What's New", style = MaterialTheme.typography.labelLarge, color = StoreBlue)
              Text(app.updateNotes, style = MaterialTheme.typography.bodySmall, color = StoreTextMuted)
            }
          }
          val downloadsAllowed = state.settings.downloadsEnabled && app.downloadEnabled
          val hasValidUrl = StoreValidators.isValidRequiredHttpsUrl(app.apkDownloadUrl)
          val canDownload = downloadsAllowed && hasValidUrl
          val buttonLabel = when {
            !downloadsAllowed -> "Downloads Paused"
            !hasValidUrl -> "APK Link Unavailable"
            else -> "Download APK"
          }
          Button(
              onClick = { handlePrimaryAction(app) },
              enabled = canDownload,
              colors = ButtonDefaults.buttonColors(containerColor = StorePurple),
              modifier = Modifier
                  .fillMaxWidth()
                  .height(50.dp)
                  .testTag("modal_download_apk_button")
          ) {
            Icon(Icons.Rounded.CloudDownload, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(buttonLabel)
          }
        }
      }
    }
  }

  if (showAccountSheet) {
    BuyerAccountSheet(
        state = state,
        onDismiss = { showAccountSheet = false },
        onSignIn = { email, password, onDone ->
          viewModel.signInBuyer(email, password) { ok ->
            if (ok) {
              showAccountSheet = false
              onDone()
            }
          }
        },
        onSignUp = { email, password, onDone ->
          viewModel.signUpBuyer(email, password) { ok ->
            if (ok) {
              showAccountSheet = false
              onDone()
            }
          }
        },
        onSignOut = viewModel::signOutBuyer,
        onOpenApp = { app ->
          showAccountSheet = false
          selectedApp = app
        }
    )
  }
}

@Composable
private fun FeaturedAppCard(
    app: StoreApp,
    accessState: PaidAppAccessState,
    downloadsAllowed: Boolean,
    onClick: () -> Unit,
    onPrimaryAction: () -> Unit
) {
  val (label, bg, fg, enabled) = actionButtonStyle(app, accessState, downloadsAllowed)
  Column(
      modifier = Modifier
          .width(230.dp)
          .clip(RoundedCornerShape(18.dp))
          .background(StoreCard)
          .border(1.dp, Brush.linearGradient(listOf(StorePurple, StoreBlue)), RoundedCornerShape(18.dp))
          .clickable(onClick = onClick)
          .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      AppLogoBox(app)
      Column(modifier = Modifier.weight(1f)) {
        Text(app.name, style = MaterialTheme.typography.titleMedium, color = StoreText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          Icon(Icons.Rounded.Star, contentDescription = null, tint = StoreAmber, modifier = Modifier.size(14.dp))
          Text("Featured", style = MaterialTheme.typography.labelSmall, color = StoreAmber)
        }
      }
    }
    PriceLine(app, accessState)
    Button(
        onClick = onPrimaryAction,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = bg, contentColor = fg),
        modifier = Modifier.fillMaxWidth().height(48.dp)
    ) {
      Text(label, fontWeight = FontWeight.Bold)
    }
  }
}

@Composable
private fun PublicAppRowCard(
    app: StoreApp,
    accessState: PaidAppAccessState,
    downloadsAllowed: Boolean,
    onClick: () -> Unit,
    onPrimaryAction: () -> Unit
) {
  val (label, bg, fg, enabled) = actionButtonStyle(app, accessState, downloadsAllowed)
  val icon = when (accessState) {
    PaidAppAccessState.FREE, PaidAppAccessState.ACTIVE -> Icons.Rounded.CloudDownload
    PaidAppAccessState.PENDING -> Icons.Rounded.HourglassTop
    PaidAppAccessState.EXPIRED, PaidAppAccessState.REJECTED -> Icons.Rounded.Refresh
    PaidAppAccessState.PAUSED -> Icons.Rounded.Lock
    PaidAppAccessState.BUY_NOW -> Icons.Rounded.ShoppingBag
  }
  Row(
      modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(18.dp))
          .background(StoreCard)
          .border(1.dp, StoreBorder, RoundedCornerShape(18.dp))
          .clickable(onClick = onClick)
          .padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    AppLogoBox(app)
    Column(modifier = Modifier.weight(1f)) {
      Text(app.name, style = MaterialTheme.typography.titleMedium, color = StoreText, maxLines = 1, overflow = TextOverflow.Ellipsis)
      Text("${app.category} • v${app.version}", style = MaterialTheme.typography.labelSmall, color = StoreTextMuted)
      Spacer(Modifier.height(4.dp))
      PriceLine(app, accessState)
    }
    Button(
        onClick = onPrimaryAction,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = bg, contentColor = fg),
        modifier = Modifier.height(48.dp).testTag("action_app_${app.id}"),
        contentPadding = PaddingValues(horizontal = 12.dp)
    ) {
      Icon(icon, contentDescription = "$label ${app.name}", modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(4.dp))
      Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
  }
}

private data class ActionStyle(val label: String, val bg: Color, val fg: Color, val enabled: Boolean)

private fun actionButtonStyle(
    app: StoreApp,
    accessState: PaidAppAccessState,
    downloadsAllowed: Boolean
): ActionStyle = when (accessState) {
  PaidAppAccessState.FREE -> {
    val hasValidUrl = StoreValidators.isValidRequiredHttpsUrl(app.apkDownloadUrl)
    ActionStyle(
        label = when {
          !downloadsAllowed -> "Paused"
          !hasValidUrl -> "Unavailable"
          else -> "Download"
        },
        bg = if (downloadsAllowed && hasValidUrl) StorePurple else StoreBorder,
        fg = if (downloadsAllowed && hasValidUrl) StoreText else StoreTextMuted,
        enabled = downloadsAllowed && hasValidUrl
    )
  }
  PaidAppAccessState.ACTIVE -> ActionStyle(
      label = if (downloadsAllowed) "Download" else "Paused",
      bg = if (downloadsAllowed) StoreEmerald else StoreBorder,
      fg = if (downloadsAllowed) StoreBg else StoreTextMuted,
      enabled = downloadsAllowed
  )
  PaidAppAccessState.PENDING -> ActionStyle(
      label = "Pending",
      bg = StoreAmber.copy(alpha = 0.25f),
      fg = StoreAmber,
      enabled = true
  )
  PaidAppAccessState.EXPIRED -> ActionStyle(
      label = "Renew",
      bg = StoreCrimson,
      fg = StoreText,
      enabled = true
  )
  PaidAppAccessState.REJECTED -> ActionStyle(
      label = "Retry",
      bg = StoreCrimson,
      fg = StoreText,
      enabled = true
  )
  PaidAppAccessState.PAUSED -> ActionStyle(
      label = "Paused",
      bg = StoreBorder,
      fg = StoreTextMuted,
      enabled = true
  )
  PaidAppAccessState.BUY_NOW -> ActionStyle(
      label = "Buy Now",
      bg = StoreBlue,
      fg = StoreBg,
      enabled = true
  )
}

@Composable
private fun AppLogoBox(app: StoreApp) {
  Box(
      modifier = Modifier
          .size(52.dp)
          .clip(RoundedCornerShape(13.dp))
          .background(StoreSurface)
          .border(1.dp, StoreBorder, RoundedCornerShape(13.dp)),
      contentAlignment = Alignment.Center
  ) {
    if (app.logoUrl.isNotBlank() && StoreValidators.isValidRequiredHttpsUrl(app.logoUrl)) {
      AsyncImage(
          model = app.logoUrl,
          contentDescription = "${app.name} logo",
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize()
      )
    } else {
      Icon(Icons.Rounded.Apps, contentDescription = null, tint = StoreBlue, modifier = Modifier.size(26.dp))
    }
  }
}

@Composable
private fun PriceLine(app: StoreApp, accessState: PaidAppAccessState) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    if (!app.isPaid) {
      Text("Free", style = MaterialTheme.typography.labelLarge, color = StoreEmerald)
    } else if (accessState == PaidAppAccessState.ACTIVE) {
      Icon(Icons.Rounded.Verified, contentDescription = null, tint = StoreEmerald, modifier = Modifier.size(14.dp))
      Text("Payment Verified – Permanent Access", style = MaterialTheme.typography.labelSmall, color = StoreEmerald, maxLines = 1, overflow = TextOverflow.Ellipsis)
    } else if (accessState == PaidAppAccessState.PENDING) {
      Text("Payment Pending", style = MaterialTheme.typography.labelLarge, color = StoreAmber)
    } else if (accessState == PaidAppAccessState.EXPIRED) {
      Text("Expired", style = MaterialTheme.typography.labelLarge, color = StoreCrimson)
    } else {
      Text(StoreValidators.formatInr(app.effectivePrice), style = MaterialTheme.typography.labelLarge, color = StoreBlue)
      if (app.hasDiscount) {
        Text(
            text = StoreValidators.formatInr(app.price),
            style = MaterialTheme.typography.labelSmall.copy(textDecoration = TextDecoration.LineThrough),
            color = StoreTextMuted
        )
        Text("${app.discountPercent}% OFF", style = MaterialTheme.typography.labelSmall, color = StoreAmber)
      }
    }
  }
}

@Composable
private fun StoreStatusScreen(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    message: String,
    accent: Color
) {
  Column(
      modifier = Modifier
          .fillMaxSize()
          .padding(32.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center
  ) {
    Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(58.dp))
    Spacer(Modifier.height(14.dp))
    Text(title, style = MaterialTheme.typography.headlineMedium, color = accent)
    Spacer(Modifier.height(8.dp))
    Text(message, style = MaterialTheme.typography.bodyMedium, color = StoreTextMuted)
  }
}

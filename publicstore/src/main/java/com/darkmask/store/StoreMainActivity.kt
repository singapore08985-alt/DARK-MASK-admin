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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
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
import com.darkmask.core.SubscriptionPlan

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

  fun launchApkDownload(app: StoreApp) {
    if (!state.settings.downloadsEnabled || !app.downloadEnabled) {
      Toast.makeText(context, "Downloads are currently disabled for this app.", Toast.LENGTH_SHORT).show()
      return
    }
    if (!StoreValidators.isValidRequiredHttpsUrl(app.apkDownloadUrl)) {
      Toast.makeText(context, "Invalid APK download link.", Toast.LENGTH_SHORT).show()
      return
    }
    runCatching {
      val intent = Intent(Intent.ACTION_VIEW, Uri.parse(app.apkDownloadUrl.trim()))
      context.startActivity(intent)
    }.onFailure {
      Toast.makeText(context, "Unable to open APK link on this device.", Toast.LENGTH_SHORT).show()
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
              .padding(horizontal = 16.dp, vertical = 12.dp),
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
                text = "PUBLIC APP STORE",
                style = MaterialTheme.typography.labelSmall,
                color = StoreBlue
            )
          }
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
                FeaturedAppCard(
                    app = app,
                    downloadsAllowed = state.settings.downloadsEnabled && app.downloadEnabled,
                    onClick = { selectedApp = app },
                    onDownload = { launchApkDownload(app) }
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
            PublicAppRowCard(
                app = app,
                downloadsAllowed = state.settings.downloadsEnabled && app.downloadEnabled,
                onClick = { selectedApp = app },
                onDownload = { launchApkDownload(app) }
            )
          }
        }
      }
    }
  }

  selectedApp?.let { app ->
    ModalBottomSheet(
        onDismissRequest = { selectedApp = null },
        containerColor = StoreSurface
    ) {
      Column(
          modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 20.dp)
              .padding(bottom = 28.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Text(app.name, style = MaterialTheme.typography.headlineMedium, color = StoreText)
        Text("${app.category} • Version ${app.version}", style = MaterialTheme.typography.labelSmall, color = StoreBlue)
        if (app.description.isNotBlank()) {
          Text(app.description, style = MaterialTheme.typography.bodyMedium, color = StoreTextMuted)
        }
        if (app.isPaid && app.subscriptionPlans.any { it.enabled }) {
          Text("Available Plans (INR)", style = MaterialTheme.typography.titleMedium, color = StoreText)
          app.subscriptionPlans.filter { it.enabled }.forEach { plan: SubscriptionPlan ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StoreCard)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Text("${plan.label} (${plan.durationDays}d)", color = StoreText)
              Text(StoreValidators.formatInr(plan.effectivePrice), color = StoreBlue, fontWeight = FontWeight.Bold)
            }
          }
        }
        val canDownload = state.settings.downloadsEnabled && app.downloadEnabled &&
            StoreValidators.isValidRequiredHttpsUrl(app.apkDownloadUrl)
        Button(
            onClick = { launchApkDownload(app) },
            enabled = canDownload,
            colors = ButtonDefaults.buttonColors(containerColor = StorePurple),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("modal_download_apk_button")
        ) {
          Icon(Icons.Rounded.CloudDownload, contentDescription = null)
          Spacer(Modifier.width(8.dp))
          Text(if (canDownload) "Download APK" else "Downloads Paused")
        }
      }
    }
  }
}

@Composable
private fun FeaturedAppCard(
    app: StoreApp,
    downloadsAllowed: Boolean,
    onClick: () -> Unit,
    onDownload: () -> Unit
) {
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
    PriceLine(app)
    Button(
        onClick = onDownload,
        enabled = downloadsAllowed && StoreValidators.isValidRequiredHttpsUrl(app.apkDownloadUrl),
        colors = ButtonDefaults.buttonColors(containerColor = StoreBlue, contentColor = StoreBg),
        modifier = Modifier.fillMaxWidth().height(48.dp)
    ) {
      Text("Download", fontWeight = FontWeight.Bold)
    }
  }
}

@Composable
private fun PublicAppRowCard(
    app: StoreApp,
    downloadsAllowed: Boolean,
    onClick: () -> Unit,
    onDownload: () -> Unit
) {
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
      PriceLine(app)
    }
    Button(
        onClick = onDownload,
        enabled = downloadsAllowed && StoreValidators.isValidRequiredHttpsUrl(app.apkDownloadUrl),
        colors = ButtonDefaults.buttonColors(containerColor = StorePurple),
        modifier = Modifier.height(48.dp).testTag("download_apk_${app.id}")
    ) {
      Icon(Icons.Rounded.CloudDownload, contentDescription = "Download ${app.name}", modifier = Modifier.size(18.dp))
    }
  }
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
private fun PriceLine(app: StoreApp) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    if (!app.isPaid) {
      Text("Free", style = MaterialTheme.typography.labelLarge, color = StoreEmerald)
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

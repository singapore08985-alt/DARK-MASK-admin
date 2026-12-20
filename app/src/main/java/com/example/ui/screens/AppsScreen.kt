package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Unpublished
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.darkmask.core.StoreApp
import com.darkmask.core.StoreCategory
import com.darkmask.core.StoreValidators
import com.darkmask.core.SubscriptionPlan
import androidx.compose.runtime.mutableStateListOf
import com.example.R
import com.example.ui.components.EmptyGlassState
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonBadge
import com.example.ui.components.NeonGradientButton
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GlassCardBase
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonPurpleSoft
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

enum class AppFilter(val label: String) {
  ALL("All"),
  PUBLISHED("Published"),
  DRAFTS("Drafts"),
  FEATURED("Featured")
}

@Composable
fun AppsScreen(
    publishedApps: List<StoreApp>,
    draftApps: List<StoreApp>,
    categories: List<StoreCategory>,
    onEditApp: (StoreApp) -> Unit,
    onCreateApp: () -> Unit,
    onPublish: (StoreApp) -> Unit,
    onUnpublish: (StoreApp) -> Unit,
    onToggleFeatured: (StoreApp, Boolean) -> Unit,
    onToggleDownloads: (StoreApp, Boolean) -> Unit,
    onDelete: (StoreApp) -> Unit,
    modifier: Modifier = Modifier
) {
  var searchQuery by remember { mutableStateOf("") }
  var filter by remember { mutableStateOf(AppFilter.ALL) }
  var appPendingDelete by remember { mutableStateOf<StoreApp?>(null) }

  val allApps = remember(publishedApps, draftApps) {
    (publishedApps + draftApps).sortedByDescending { it.updatedAt }
  }

  val filteredApps = remember(allApps, searchQuery, filter) {
    allApps.filter { app ->
      val matchesFilter = when (filter) {
        AppFilter.ALL -> true
        AppFilter.PUBLISHED -> app.isPublished
        AppFilter.DRAFTS -> !app.isPublished
        AppFilter.FEATURED -> app.featured
      }
      val q = searchQuery.trim().lowercase()
      val matchesQuery = q.isEmpty() ||
          app.name.lowercase().contains(q) ||
          app.category.lowercase().contains(q) ||
          app.description.lowercase().contains(q)
      matchesFilter && matchesQuery
    }
  }

  LazyColumn(
      modifier = modifier
          .fillMaxSize()
          .testTag("apps_screen"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    item {
      OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text("Search apps, categories, descriptions...") },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = ElectricBlueSoft) },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = ElectricBlue,
              unfocusedBorderColor = GlassBorderSubtle,
              focusedContainerColor = ObsidianSurface.copy(alpha = 0.8f),
              unfocusedContainerColor = ObsidianSurface.copy(alpha = 0.6f),
              focusedTextColor = TextPrimary,
              unfocusedTextColor = TextPrimary
          ),
          modifier = Modifier
              .fillMaxWidth()
              .testTag("apps_search_input")
      )
    }

    item {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(AppFilter.entries) { itemFilter ->
          val selected = filter == itemFilter
          FilterChip(
              selected = selected,
              onClick = { filter = itemFilter },
              label = { Text(itemFilter.label) },
              colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = NeonPurple.copy(alpha = 0.25f),
                  selectedLabelColor = TextPrimary,
                  labelColor = TextSecondary
              ),
              modifier = Modifier.testTag("filter_${itemFilter.name.lowercase()}")
          )
        }
      }
    }

    if (filteredApps.isEmpty()) {
      item {
        EmptyGlassState(
            icon = Icons.Rounded.Apps,
            title = stringResource(R.string.empty_apps_title),
            subtitle = stringResource(R.string.empty_apps_hint),
            actionLabel = "Add New App",
            onAction = onCreateApp
        )
      }
    } else {
      items(filteredApps, key = { "${it.publishStatus}_${it.id}" }) { app ->
        AdminAppCard(
            app = app,
            onEdit = { onEditApp(app) },
            onPublishToggle = {
              if (app.isPublished) onUnpublish(app) else onPublish(app)
            },
            onFeatureToggle = { onToggleFeatured(app, !app.featured) },
            onDownloadToggle = { onToggleDownloads(app, !app.downloadEnabled) },
            onDelete = { appPendingDelete = app }
        )
      }
    }

    item { Spacer(Modifier.height(80.dp)) }
  }

  appPendingDelete?.let { target ->
    AlertDialog(
        onDismissRequest = { appPendingDelete = null },
        containerColor = GlassCardBase,
        title = { Text("Delete ${target.name}?", color = TextPrimary) },
        text = {
          Text(
              "This removes the app from drafts, published apps, and featured highlights in Firebase Realtime Database.",
              color = TextSecondary
          )
        },
        confirmButton = {
          TextButton(
              onClick = {
                onDelete(target)
                appPendingDelete = null
              },
              colors = ButtonDefaults.textButtonColors(contentColor = CrimsonGlow),
              modifier = Modifier.testTag("confirm_delete_app")
          ) {
            Text("Delete Permanently")
          }
        },
        dismissButton = {
          TextButton(onClick = { appPendingDelete = null }) {
            Text("Cancel", color = TextSecondary)
          }
        }
    )
  }
}

@Composable
private fun AdminAppCard(
    app: StoreApp,
    onEdit: () -> Unit,
    onPublishToggle: () -> Unit,
    onFeatureToggle: () -> Unit,
    onDownloadToggle: () -> Unit,
    onDelete: () -> Unit
) {
  GlassCard(
      modifier = Modifier
          .fillMaxWidth()
          .testTag("app_card_${app.id}"),
      contentPadding = PaddingValues(14.dp)
  ) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Box(
          modifier = Modifier
              .size(56.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(ObsidianSurface)
              .border(1.dp, GlassBorderSubtle, RoundedCornerShape(14.dp)),
          contentAlignment = Alignment.Center
      ) {
        if (app.logoUrl.isNotBlank()) {
          AsyncImage(
              model = app.logoUrl,
              contentDescription = "${app.name} logo",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize()
          )
        } else {
          Icon(
              imageVector = Icons.Rounded.Apps,
              contentDescription = "${app.name} placeholder logo",
              tint = ElectricBlueSoft,
              modifier = Modifier.size(28.dp)
          )
        }
      }

      Column(modifier = Modifier.weight(1f)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Text(
              text = app.name,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = TextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false)
          )
          if (app.featured) {
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = "Featured",
                tint = AmberGlow,
                modifier = Modifier.size(16.dp)
            )
          }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = "${app.category.ifBlank { "Uncategorized" }} • v${app.version}",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
        Spacer(Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          NeonBadge(
              text = if (app.isPublished) "Published" else "Draft",
              color = if (app.isPublished) EmeraldGlow else NeonPurpleSoft,
              dot = true
          )
          if (app.isPaid) {
            if (app.hasDiscount) {
              Text(
                  text = StoreValidators.formatInr(app.price),
                  style = MaterialTheme.typography.labelSmall.copy(textDecoration = TextDecoration.LineThrough),
                  color = TextMuted
              )
            }
            Text(
                text = StoreValidators.formatInr(app.effectivePrice),
                style = MaterialTheme.typography.labelMedium,
                color = ElectricBlueSoft
            )
          } else {
            NeonBadge(text = "Free", color = ElectricBlue)
          }
        }
      }
    }

    if (app.description.isNotBlank()) {
      Spacer(Modifier.height(10.dp))
      Text(
          text = app.description,
          style = MaterialTheme.typography.bodySmall,
          color = TextSecondary,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
      )
    }

    Spacer(Modifier.height(10.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_app_${app.id}")) {
          Icon(Icons.Rounded.Edit, contentDescription = "Edit app", tint = ElectricBlueSoft)
        }
        IconButton(onClick = onFeatureToggle, modifier = Modifier.testTag("feature_app_${app.id}")) {
          Icon(
              imageVector = if (app.featured) Icons.Rounded.Star else Icons.Rounded.StarBorder,
              contentDescription = if (app.featured) "Remove featured status" else "Feature app",
              tint = if (app.featured) AmberGlow else TextSecondary
          )
        }
        IconButton(onClick = onDownloadToggle, modifier = Modifier.testTag("download_toggle_${app.id}")) {
          Icon(
              imageVector = Icons.Rounded.CloudDownload,
              contentDescription = if (app.downloadEnabled) "Disable downloads" else "Enable downloads",
              tint = if (app.downloadEnabled) EmeraldGlow else CrimsonGlow
          )
        }
        IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_app_${app.id}")) {
          Icon(Icons.Rounded.Delete, contentDescription = "Delete app", tint = CrimsonGlow)
        }
      }

      OutlinedButton(
          onClick = onPublishToggle,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
              .height(48.dp)
              .testTag("publish_toggle_${app.id}")
      ) {
        Icon(
            imageVector = if (app.isPublished) Icons.Rounded.Unpublished else Icons.Rounded.Public,
            contentDescription = null,
            tint = if (app.isPublished) AmberGlow else EmeraldGlow,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = if (app.isPublished) "Unpublish" else "Publish",
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppEditorBottomSheet(
    initialApp: StoreApp?,
    categories: List<StoreCategory>,
    onDismiss: () -> Unit,
    onSaveDraft: (StoreApp) -> Unit,
    onPublish: (StoreApp) -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var name by remember { mutableStateOf(initialApp?.name.orEmpty()) }
  var logoUrl by remember { mutableStateOf(initialApp?.logoUrl.orEmpty()) }
  var description by remember { mutableStateOf(initialApp?.description.orEmpty()) }
  var version by remember { mutableStateOf(initialApp?.version ?: "1.0.0") }
  var category by remember {
    mutableStateOf(initialApp?.category?.ifBlank { categories.firstOrNull()?.name.orEmpty() }.orEmpty())
  }
  var apkUrl by remember { mutableStateOf(initialApp?.apkDownloadUrl.orEmpty()) }
  var isPaid by remember { mutableStateOf(initialApp?.isPaid ?: false) }
  var purchaseAvailable by remember { mutableStateOf(initialApp?.purchaseAvailable ?: true) }
  var priceText by remember { mutableStateOf(initialApp?.price?.takeIf { it > 0 }?.toString().orEmpty()) }
  var discountText by remember { mutableStateOf(initialApp?.discountPrice?.takeIf { it > 0 }?.toString().orEmpty()) }
  val plans = remember {
    mutableStateListOf<SubscriptionPlan>().apply {
      addAll(initialApp?.subscriptionPlans.orEmpty())
    }
  }
  var customLabel by remember { mutableStateOf("") }
  var customDays by remember { mutableStateOf("") }
  var customPrice by remember { mutableStateOf("") }
  var customOffer by remember { mutableStateOf("") }
  var featured by remember { mutableStateOf(initialApp?.featured ?: false) }
  var downloadEnabled by remember { mutableStateOf(initialApp?.downloadEnabled ?: true) }
  var errorText by remember { mutableStateOf<String?>(null) }

  fun buildCandidate(): StoreApp {
    val parsedPrice = priceText.toDoubleOrNull() ?: 0.0
    val parsedDiscount = discountText.toDoubleOrNull() ?: 0.0
    return (initialApp ?: StoreApp()).copy(
        name = name.trim(),
        logoUrl = logoUrl.trim(),
        description = description.trim(),
        version = version.trim(),
        category = category.trim(),
        apkDownloadUrl = apkUrl.trim(),
        isPaid = isPaid,
        purchaseAvailable = purchaseAvailable,
        price = if (isPaid) parsedPrice else 0.0,
        discountPrice = if (isPaid) parsedDiscount else 0.0,
        subscriptionPlans = if (isPaid) plans.toList() else emptyList(),
        featured = featured,
        downloadEnabled = downloadEnabled
    )
  }

  ModalBottomSheet(
      onDismissRequest = onDismiss,
      sheetState = sheetState,
      containerColor = ObsidianSurface
  ) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Text(
          text = if (initialApp == null) "Add New App" else "Edit ${initialApp.name}",
          style = MaterialTheme.typography.headlineMedium,
          color = TextPrimary
      )

      if (logoUrl.isNotBlank() && StoreValidators.isValidRequiredHttpsUrl(logoUrl)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          AsyncImage(
              model = logoUrl,
              contentDescription = "App logo preview",
              contentScale = ContentScale.Crop,
              modifier = Modifier
                  .size(56.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .border(1.dp, ElectricBlue, RoundedCornerShape(14.dp))
          )
          Text("Live logo preview", style = MaterialTheme.typography.labelSmall, color = ElectricBlueSoft)
        }
      }

      OutlinedTextField(
          value = name,
          onValueChange = { name = it; errorText = null },
          label = { Text("App Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("editor_app_name")
      )
      OutlinedTextField(
          value = logoUrl,
          onValueChange = { logoUrl = it; errorText = null },
          label = { Text("App Logo URL (https://)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("editor_logo_url")
      )
      OutlinedTextField(
          value = version,
          onValueChange = { version = it; errorText = null },
          label = { Text("Version (e.g. 2.1.0)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("editor_version")
      )
      OutlinedTextField(
          value = category,
          onValueChange = { category = it; errorText = null },
          label = { Text("Category") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("editor_category")
      )
      if (categories.isNotEmpty()) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(categories) { cat ->
            FilterChip(
                selected = category.equals(cat.name, ignoreCase = true),
                onClick = { category = cat.name },
                label = { Text(cat.name) }
            )
          }
        }
      }
      OutlinedTextField(
          value = description,
          onValueChange = { description = it },
          label = { Text("App Description") },
          minLines = 3,
          maxLines = 5,
          modifier = Modifier.fillMaxWidth().testTag("editor_description")
      )
      OutlinedTextField(
          value = apkUrl,
          onValueChange = { apkUrl = it; errorText = null },
          label = { Text("APK Download URL (https://)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("editor_apk_url")
      )

      ToggleRow("Paid App (INR ₹)", isPaid) { isPaid = it }
      if (isPaid) {
        Text(
            text = "Protected: Paid APK URLs are stored privately in protectedDownloads/ and never exposed publicly until payment is approved.",
            style = MaterialTheme.typography.labelSmall,
            color = EmeraldGlow
        )
        ToggleRow("Purchase Availability", purchaseAvailable) { purchaseAvailable = it }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
              value = priceText,
              onValueChange = { priceText = it; errorText = null },
              label = { Text("Original Price (₹)") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.weight(1f).testTag("editor_price")
          )
          OutlinedTextField(
              value = discountText,
              onValueChange = { discountText = it; errorText = null },
              label = { Text("Discount Price (₹)") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.weight(1f).testTag("editor_discount_price")
          )
        }

        Text("Subscription Duration Plans (INR ₹)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          item {
            FilterChip(
                selected = false,
                onClick = {
                  if (plans.none { it.durationDays == 1 }) {
                    plans.add(SubscriptionPlan("plan_1d_${System.currentTimeMillis() % 1000}", "1 Day Pass", 1, 29.0, 0.0, true))
                  }
                },
                label = { Text("+ 1 Day") }
            )
          }
          item {
            FilterChip(
                selected = false,
                onClick = {
                  if (plans.none { it.durationDays == 7 }) {
                    plans.add(SubscriptionPlan("plan_7d_${System.currentTimeMillis() % 1000}", "7 Days Pro", 7, 149.0, 0.0, true))
                  }
                },
                label = { Text("+ 7 Days") }
            )
          }
          item {
            FilterChip(
                selected = false,
                onClick = {
                  if (plans.none { it.durationDays == 30 }) {
                    plans.add(SubscriptionPlan("plan_30d_${System.currentTimeMillis() % 1000}", "30 Days Unlimited", 30, 399.0, 0.0, true))
                  }
                },
                label = { Text("+ 30 Days") }
            )
          }
        }
        plans.forEachIndexed { idx, plan ->
          Row(
              modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .background(GlassCardBase)
                  .border(1.dp, GlassBorderSubtle, RoundedCornerShape(12.dp))
                  .padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("${plan.label} (${plan.durationDays}d)", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
              Text(
                  text = StoreValidators.formatInr(plan.effectivePrice) +
                      if (plan.hasDiscount) " (was ${StoreValidators.formatInr(plan.price)})" else "",
                  style = MaterialTheme.typography.labelSmall,
                  color = ElectricBlueSoft
              )
            }
            Switch(checked = plan.enabled, onCheckedChange = { plans[idx] = plan.copy(enabled = it) })
            IconButton(onClick = { plans.removeAt(idx) }) {
              Icon(Icons.Rounded.Delete, contentDescription = "Remove plan", tint = CrimsonGlow)
            }
          }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(GlassCardBase.copy(alpha = 0.55f))
                .border(1.dp, NeonPurple.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text("Add Custom Plan", style = MaterialTheme.typography.labelLarge, color = NeonPurpleSoft)
          OutlinedTextField(
              value = customLabel,
              onValueChange = { customLabel = it },
              label = { Text("Custom Plan Label") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("editor_custom_plan_label")
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = customDays,
                onValueChange = { customDays = it.filter { ch -> ch.isDigit() } },
                label = { Text("Days") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f).testTag("editor_custom_plan_days")
            )
            OutlinedTextField(
                value = customPrice,
                onValueChange = { customPrice = it },
                label = { Text("Price ₹") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f).testTag("editor_custom_plan_price")
            )
            OutlinedTextField(
                value = customOffer,
                onValueChange = { customOffer = it },
                label = { Text("Offer ₹") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f).testTag("editor_custom_plan_offer")
            )
          }
          OutlinedButton(
              onClick = {
                val days = customDays.toIntOrNull()
                val p = customPrice.toDoubleOrNull()
                val d = customOffer.toDoubleOrNull() ?: 0.0
                if (customLabel.isBlank() || days == null || days <= 0 || p == null || p <= 0.0) {
                  errorText = "Enter valid plan label, duration days (>0), and INR price (>0)."
                } else {
                  plans.add(
                      SubscriptionPlan(
                          id = "plan_${days}d_${System.currentTimeMillis() % 10000}",
                          label = customLabel.trim(),
                          durationDays = days,
                          price = p,
                          discountPrice = if (d in 0.01..(p - 0.01)) d else 0.0,
                          enabled = true
                      )
                  )
                  customLabel = ""
                  customDays = ""
                  customPrice = ""
                  customOffer = ""
                  errorText = null
                }
              },
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("editor_add_custom_plan")
          ) {
            Text("+ Add Plan", color = ElectricBlueSoft)
          }
        }
      }

      ToggleRow("Featured App (Highlight at top)", featured) { featured = it }
      ToggleRow("Enable APK Downloads", downloadEnabled) { downloadEnabled = it }

      if (!errorText.isNullOrBlank()) {
        Text(
            text = errorText!!,
            style = MaterialTheme.typography.bodySmall,
            color = CrimsonGlow
        )
      }

      Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        OutlinedButton(
            onClick = {
              val candidate = buildCandidate()
              val err = StoreValidators.validateAppForSave(candidate, requireDownloadUrl = false)
              if (err != null) errorText = err else onSaveDraft(candidate)
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .weight(1f)
                .height(52.dp)
                .testTag("editor_save_draft_button")
        ) {
          Text("Save Draft", color = TextPrimary)
        }
        NeonGradientButton(
            text = "Publish App",
            icon = Icons.Rounded.Public,
            onClick = {
              val candidate = buildCandidate()
              val err = StoreValidators.validateAppForSave(candidate, requireDownloadUrl = true)
              if (err != null) errorText = err else onPublish(candidate)
            },
            modifier = Modifier
                .weight(1f)
                .testTag("editor_publish_button")
        )
      }
    }
  }
}

@Composable
fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
  Row(
      modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .background(GlassCardBase.copy(alpha = 0.65f))
          .clickable { onCheckedChange(!checked) }
          .padding(horizontal = 14.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
  ) {
    Text(label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = TextPrimary,
            checkedTrackColor = NeonPurple
        )
    )
  }
}

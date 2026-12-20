package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.LaunchedEffect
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
    modifier: Modifier = Modifier,
    protectedDownloadsError: String? = null
) {
  var searchQuery by remember { mutableStateOf("") }
  var filter by remember { mutableStateOf(AppFilter.ALL) }
  var appPendingDelete by remember { mutableStateOf<StoreApp?>(null) }

  val allApps = remember(publishedApps, draftApps) {
    (draftApps + publishedApps)
        .associateBy { it.id }
        .values
        .sortedByDescending { it.updatedAt }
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
    if (!protectedDownloadsError.isNullOrBlank()) {
      item {
        GlassCard(
            accentBrush = androidx.compose.ui.graphics.Brush.linearGradient(listOf(CrimsonGlow, AmberGlow)),
            contentPadding = PaddingValues(12.dp),
            modifier = Modifier.testTag("protected_downloads_error_card")
        ) {
          Text("Protected Downloads Sync Alert", style = MaterialTheme.typography.labelLarge, color = CrimsonGlow)
          Spacer(Modifier.height(2.dp))
          Text(protectedDownloadsError, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
      }
    }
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppEditorBottomSheet(
    initialApp: StoreApp?,
    categories: List<StoreCategory>,
    onDismiss: () -> Unit,
    onSaveDraft: (StoreApp) -> Unit,
    onPublish: (StoreApp) -> Unit,
    protectedDownloadUrl: String = "",
    isSaving: Boolean = false,
    externalError: String? = null,
    onClearExternalError: () -> Unit = {},
    onSaveProtectedUrl: ((appId: String, url: String, isPublished: Boolean, onSaved: (String) -> Unit) -> Unit)? = null
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val editorKey = initialApp?.id ?: "__new__"
  var name by remember(editorKey) { mutableStateOf(initialApp?.name.orEmpty()) }
  var logoUrl by remember(editorKey) { mutableStateOf(initialApp?.logoUrl.orEmpty()) }
  var description by remember(editorKey) { mutableStateOf(initialApp?.description.orEmpty()) }
  var version by remember(editorKey) { mutableStateOf(initialApp?.version ?: "1.0.0") }
  var category by remember(editorKey) {
    mutableStateOf(initialApp?.category?.ifBlank { categories.firstOrNull()?.name.orEmpty() }.orEmpty())
  }
  var apkUrl by remember(editorKey) {
    mutableStateOf(initialApp?.apkDownloadUrl?.ifBlank { protectedDownloadUrl }.orEmpty())
  }
  LaunchedEffect(editorKey, protectedDownloadUrl) {
    if (apkUrl.isBlank() && protectedDownloadUrl.isNotBlank()) {
      apkUrl = protectedDownloadUrl
    }
  }
  var isPaid by remember(editorKey) { mutableStateOf(initialApp?.isPaid ?: false) }
  var purchaseAvailable by remember(editorKey) { mutableStateOf(initialApp?.purchaseAvailable ?: true) }
  var priceText by remember(editorKey) { mutableStateOf(initialApp?.price?.takeIf { it > 0 }?.let { formatEditableAmount(it) }.orEmpty()) }
  var discountText by remember(editorKey) { mutableStateOf(initialApp?.discountPrice?.takeIf { it > 0 }?.let { formatEditableAmount(it) }.orEmpty()) }
  val plans = remember(editorKey) {
    mutableStateListOf<SubscriptionPlan>().apply {
      addAll(initialApp?.subscriptionPlans.orEmpty())
    }
  }
  var customLabel by remember(editorKey) { mutableStateOf("") }
  var customDays by remember(editorKey) { mutableStateOf("") }
  var customPrice by remember(editorKey) { mutableStateOf("") }
  var customOffer by remember(editorKey) { mutableStateOf("") }
  var featured by remember(editorKey) { mutableStateOf(initialApp?.featured ?: false) }
  var downloadEnabled by remember(editorKey) { mutableStateOf(initialApp?.downloadEnabled ?: true) }
  var errorText by remember(editorKey) { mutableStateOf<String?>(null) }
  var statusInfoText by remember(editorKey) { mutableStateOf<String?>(null) }

  fun buildValidatedCandidate(): Pair<StoreApp?, String?> {
    val parsedPrice = parseEditableInr(priceText)
    val parsedDiscount = parseEditableInr(discountText)
    if (isPaid && priceText.isNotBlank() && parsedPrice == null) {
      return null to "Original price must be a valid number in INR."
    }
    if (isPaid && discountText.isNotBlank() && parsedDiscount == null) {
      return null to "Discount price must be a valid number in INR."
    }
    val candidate = (initialApp ?: StoreApp()).copy(
        name = name.trim(),
        logoUrl = logoUrl.trim(),
        description = description.trim(),
        version = version.trim(),
        category = category.trim(),
        apkDownloadUrl = apkUrl.trim(),
        isPaid = isPaid,
        purchaseAvailable = purchaseAvailable,
        price = if (isPaid) (parsedPrice ?: 0.0) else 0.0,
        discountPrice = if (isPaid) (parsedDiscount ?: 0.0) else 0.0,
        subscriptionPlans = if (isPaid) plans.toList() else emptyList(),
        featured = featured,
        downloadEnabled = downloadEnabled
    )
    return candidate to null
  }

  fun addOrEnablePresetPlan(days: Int, label: String, defaultPrice: Double, defaultId: String) {
    val existingIndex = plans.indexOfFirst { it.durationDays == days }
    if (existingIndex >= 0) {
      val existing = plans[existingIndex]
      if (!existing.enabled) {
        plans[existingIndex] = existing.copy(enabled = true)
        statusInfoText = "Re-enabled existing $days-day plan."
        errorText = null
      } else {
        statusInfoText = "$days-day plan is already added."
      }
      return
    }
    plans.add(
        SubscriptionPlan(
            id = defaultId,
            label = label,
            durationDays = days,
            price = defaultPrice,
            discountPrice = 0.0,
            enabled = true
        )
    )
    statusInfoText = "Added $label (₹${defaultPrice.toInt()})."
    errorText = null
  }

  ModalBottomSheet(
      onDismissRequest = { if (!isSaving) onDismiss() },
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
      if (initialApp != null && initialApp.id.isNotBlank()) {
        Text(
            text = "App ID: ${initialApp.id} • ${if (initialApp.isPublished) "Published" else "Draft"} (same ID preserved on save)",
            style = MaterialTheme.typography.labelSmall,
            color = ElectricBlueSoft,
            modifier = Modifier.testTag("editor_app_id_label")
        )
      }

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
          onValueChange = { apkUrl = it; errorText = null; statusInfoText = null; onClearExternalError() },
          label = { Text(if (isPaid) "Protected APK Download URL (https://)" else "APK Download URL (https://)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("editor_apk_url")
      )

      ToggleRow("Paid App (INR ₹)", isPaid) { isPaid = it; onClearExternalError() }
      if (isPaid) {
        val protectedPathLabel = initialApp?.id?.takeIf { it.isNotBlank() }?.let { "/protectedDownloads/$it" }
            ?: "/protectedDownloads/<app_id>"
        Text(
            text = "Protected: Stored privately at $protectedPathLabel and never exposed publicly until payment is approved.",
            style = MaterialTheme.typography.labelSmall,
            color = EmeraldGlow
        )
        if (initialApp != null && initialApp.id.isNotBlank() && onSaveProtectedUrl != null) {
          OutlinedButton(
              onClick = {
                val trimmedUrl = apkUrl.trim()
                if (!StoreValidators.isValidRequiredHttpsUrl(trimmedUrl)) {
                  errorText = "Enter a valid https:// APK download URL before saving."
                } else {
                  errorText = null
                  statusInfoText = null
                  onClearExternalError()
                  onSaveProtectedUrl(initialApp.id, trimmedUrl, initialApp.isPublished) { savedUrl ->
                    apkUrl = savedUrl
                    statusInfoText = "Saved protected URL at /protectedDownloads/${initialApp.id}."
                  }
                }
              },
              enabled = !isSaving,
              modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("editor_save_protected_url_button")
          ) {
            Text(
                text = if (isSaving) "Saving Protected URL..." else "Save Protected URL (${initialApp.id})",
                color = ElectricBlueSoft,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
          }
        }
        ToggleRow("Purchase Availability", purchaseAvailable) { purchaseAvailable = it }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
              value = priceText,
              onValueChange = { priceText = it; errorText = null; onClearExternalError() },
              label = { Text("Original Price (₹)") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.weight(1f).testTag("editor_price")
          )
          OutlinedTextField(
              value = discountText,
              onValueChange = { discountText = it; errorText = null; onClearExternalError() },
              label = { Text("Discount Price (₹)") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.weight(1f).testTag("editor_discount_price")
          )
        }

        Text("Subscription Duration Plans (INR ₹)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          FilterChip(
              selected = plans.any { it.durationDays == 1 && it.enabled },
              onClick = { addOrEnablePresetPlan(1, "1 Day Pass", 29.0, "plan_1_day") },
              label = { Text("+ 1 Day") },
              modifier = Modifier.testTag("editor_add_plan_1_day")
          )
          FilterChip(
              selected = plans.any { it.durationDays == 7 && it.enabled },
              onClick = { addOrEnablePresetPlan(7, "7 Days Pro", 149.0, "plan_7_days") },
              label = { Text("+ 7 Days") },
              modifier = Modifier.testTag("editor_add_plan_7_days")
          )
          FilterChip(
              selected = plans.any { it.durationDays == 30 && it.enabled },
              onClick = { addOrEnablePresetPlan(30, "30 Days Unlimited", 399.0, "plan_30_days") },
              label = { Text("+ 30 Days") },
              modifier = Modifier.testTag("editor_add_plan_30_days")
          )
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
            Switch(
                checked = plan.enabled,
                onCheckedChange = { plans[idx] = plan.copy(enabled = it) },
                modifier = Modifier.testTag("editor_plan_toggle_${plan.id}")
            )
            IconButton(
                onClick = { plans.removeAt(idx); statusInfoText = "Removed ${plan.label}." },
                modifier = Modifier.testTag("editor_plan_delete_${plan.id}")
            ) {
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
                val p = parseEditableInr(customPrice)
                val d = if (customOffer.isBlank()) 0.0 else parseEditableInr(customOffer)
                when {
                  customLabel.isBlank() || days == null || days <= 0 || p == null || p <= 0.0 -> {
                    errorText = "Enter valid plan label, duration days (>0), and INR price (>0)."
                  }
                  d == null || d < 0.0 -> {
                    errorText = "Offer price must be a valid number in INR."
                  }
                  d > 0.0 && d >= p -> {
                    errorText = "Offer price must be less than plan price."
                  }
                  else -> {
                    val baseId = StoreValidators.sanitizeFirebaseKey("plan_${days}d_${customLabel.trim()}")
                    var uniqueId = baseId
                    var counter = 2
                    while (plans.any { it.id == uniqueId }) {
                      uniqueId = "${baseId}_$counter"
                      counter++
                    }
                    plans.add(
                        SubscriptionPlan(
                            id = uniqueId,
                            label = customLabel.trim(),
                            durationDays = days,
                            price = p,
                            discountPrice = d,
                            enabled = true
                        )
                    )
                    statusInfoText = "Added custom plan '${customLabel.trim()}'."
                    customLabel = ""
                    customDays = ""
                    customPrice = ""
                    customOffer = ""
                    errorText = null
                  }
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

      val displayError = errorText ?: externalError
      if (!displayError.isNullOrBlank()) {
        Text(
            text = displayError,
            style = MaterialTheme.typography.bodySmall,
            color = CrimsonGlow,
            modifier = Modifier.testTag("editor_error_text")
        )
      } else if (!statusInfoText.isNullOrBlank()) {
        Text(
            text = statusInfoText!!,
            style = MaterialTheme.typography.bodySmall,
            color = EmeraldGlow
        )
      }

      Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        OutlinedButton(
            onClick = {
              val (candidate, parseErr) = buildValidatedCandidate()
              if (parseErr != null || candidate == null) {
                errorText = parseErr
                return@OutlinedButton
              }
              val err = StoreValidators.validateAppForSave(candidate, requireDownloadUrl = false)
              if (err != null) {
                errorText = err
              } else {
                errorText = null
                onClearExternalError()
                onSaveDraft(candidate)
              }
            },
            enabled = !isSaving,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .weight(1f)
                .height(52.dp)
                .testTag("editor_save_draft_button")
        ) {
          Text(if (isSaving) "Saving..." else "Save Draft", color = TextPrimary)
        }
        NeonGradientButton(
            text = if (isSaving) "Publishing..." else "Publish App",
            icon = Icons.Rounded.Public,
            enabled = !isSaving,
            onClick = {
              val (candidate, parseErr) = buildValidatedCandidate()
              if (parseErr != null || candidate == null) {
                errorText = parseErr
                return@NeonGradientButton
              }
              val err = StoreValidators.validateAppForSave(candidate, requireDownloadUrl = true)
              if (err != null) {
                errorText = err
              } else {
                errorText = null
                onClearExternalError()
                onPublish(candidate)
              }
            },
            modifier = Modifier
                .weight(1f)
                .testTag("editor_publish_button")
        )
      }
    }
  }
}

private fun parseEditableInr(raw: String): Double? {
  val cleaned = raw.replace("₹", "").replace(",", "").trim()
  if (cleaned.isEmpty()) return null
  return cleaned.toDoubleOrNull()
}

private fun formatEditableAmount(amount: Double): String {
  return if (amount % 1.0 == 0.0) amount.toLong().toString() else amount.toString()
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

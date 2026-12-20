package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.darkmask.core.StoreApp
import com.darkmask.core.StoreValidators
import com.darkmask.core.SubscriptionPlan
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

@Composable
fun PricingScreen(
    apps: List<StoreApp>,
    onUpdatePricing: (
        app: StoreApp,
        isPaid: Boolean,
        price: Double,
        discountPrice: Double,
        purchaseAvailable: Boolean,
        plans: List<SubscriptionPlan>,
        onDone: () -> Unit
    ) -> Unit,
    modifier: Modifier = Modifier,
    isSaving: Boolean = false,
    externalError: String? = null,
    onClearError: () -> Unit = {}
) {
  var editingApp by remember { mutableStateOf<StoreApp?>(null) }

  LazyColumn(
      modifier = modifier
          .fillMaxSize()
          .testTag("pricing_screen"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    item {
      GlassCard(
          accentBrush = Brush.linearGradient(listOf(ElectricBlue, NeonPurple)),
          contentPadding = PaddingValues(16.dp)
      ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "INR Pricing Command Center",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
            Text(
                text = "Manage ₹ pricing, discounts, 1/7/30-day & custom duration plans. Updates sync live to the public store.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
          }
          NeonBadge(text = "INR ₹", color = ElectricBlue)
        }
      }
    }

    if (apps.isEmpty()) {
      item {
        EmptyGlassState(
            icon = Icons.Rounded.CurrencyRupee,
            title = "No apps to price yet",
            subtitle = "Create a draft or publish an app first, then configure INR pricing and duration plans."
        )
      }
    } else {
      items(apps, key = { "${it.publishStatus}_${it.id}" }) { app ->
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pricing_card_${app.id}"),
            contentPadding = PaddingValues(15.dp),
            onClick = { editingApp = app }
        ) {
          Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Text(
                    text = app.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
                NeonBadge(
                    text = if (app.isPublished) "Live" else "Draft",
                    color = if (app.isPublished) EmeraldGlow else NeonPurpleSoft
                )
              }
              Spacer(Modifier.height(6.dp))
              Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                if (!app.isPaid) {
                  Text(
                      text = "Free",
                      style = MaterialTheme.typography.headlineSmall,
                      color = EmeraldGlow
                  )
                } else {
                  Text(
                      text = StoreValidators.formatInr(app.effectivePrice),
                      style = MaterialTheme.typography.headlineSmall,
                      color = ElectricBlueSoft
                  )
                  if (app.hasDiscount) {
                    Text(
                        text = StoreValidators.formatInr(app.price),
                        style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.LineThrough),
                        color = TextMuted
                    )
                    NeonBadge(text = "${app.discountPercent}% OFF", color = AmberGlow)
                  }
                }
              }
              Spacer(Modifier.height(4.dp))
              Text(
                  text = "${app.subscriptionPlans.count { it.enabled }} active plans • Purchase ${if (app.purchaseAvailable) "Enabled" else "Paused"}",
                  style = MaterialTheme.typography.bodySmall,
                  color = if (app.purchaseAvailable) TextSecondary else CrimsonGlow
              )
            }
            IconButton(
                onClick = { editingApp = app },
                modifier = Modifier.testTag("edit_price_${app.id}")
            ) {
              Icon(Icons.Rounded.Edit, contentDescription = "Edit pricing", tint = ElectricBlueSoft)
            }
          }
        }
      }
    }

    item { Spacer(Modifier.height(72.dp)) }
  }

  editingApp?.let { target ->
    PricingEditorSheet(
        app = target,
        isSaving = isSaving,
        externalError = externalError,
        onClearExternalError = onClearError,
        onDismiss = {
          onClearError()
          editingApp = null
        },
        onSave = { isPaid, price, discount, purchaseAvailable, plans ->
          onUpdatePricing(target, isPaid, price, discount, purchaseAvailable, plans) {
            editingApp = null
          }
        }
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PricingEditorSheet(
    app: StoreApp,
    isSaving: Boolean,
    externalError: String?,
    onClearExternalError: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (Boolean, Double, Double, Boolean, List<SubscriptionPlan>) -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var isPaid by remember(app.id) { mutableStateOf(app.isPaid) }
  var priceText by remember(app.id) { mutableStateOf(app.price.takeIf { it > 0 }?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() }.orEmpty()) }
  var discountText by remember(app.id) { mutableStateOf(app.discountPrice.takeIf { it > 0 }?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() }.orEmpty()) }
  var purchaseAvailable by remember(app.id) { mutableStateOf(app.purchaseAvailable) }
  val plans = remember(app.id) { mutableStateListOf<SubscriptionPlan>().apply { addAll(app.subscriptionPlans) } }

  var customLabel by remember(app.id) { mutableStateOf("") }
  var customDays by remember(app.id) { mutableStateOf("") }
  var customPrice by remember(app.id) { mutableStateOf("") }
  var customDiscount by remember(app.id) { mutableStateOf("") }
  var errorText by remember(app.id) { mutableStateOf<String?>(null) }
  var statusInfo by remember(app.id) { mutableStateOf<String?>(null) }

  fun addOrEnablePreset(days: Int, label: String, price: Double, defaultId: String) {
    val idx = plans.indexOfFirst { it.durationDays == days }
    if (idx >= 0) {
      if (!plans[idx].enabled) {
        plans[idx] = plans[idx].copy(enabled = true)
        statusInfo = "Re-enabled existing $days-day plan."
      } else {
        statusInfo = "$days-day plan is already added."
      }
      errorText = null
      return
    }
    plans.add(SubscriptionPlan(defaultId, label, days, price, 0.0, true))
    statusInfo = "Added $label (₹${price.toInt()})."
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
          text = "Pricing • ${app.name}",
          style = MaterialTheme.typography.headlineMedium,
          color = TextPrimary
      )
      Text(
          text = "Currency locked to INR (₹). All updates reflect immediately in the App Store.",
          style = MaterialTheme.typography.bodySmall,
          color = TextSecondary
      )

      ToggleRow("Paid App", isPaid) { isPaid = it }
      ToggleRow("Purchase Availability", purchaseAvailable) { purchaseAvailable = it }

      if (isPaid) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
              value = priceText,
              onValueChange = { priceText = it; errorText = null },
              label = { Text("Original Price (₹)") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.weight(1f).testTag("pricing_base_input")
          )
          OutlinedTextField(
              value = discountText,
              onValueChange = { discountText = it; errorText = null },
              label = { Text("Discount Price (₹)") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.weight(1f).testTag("pricing_discount_input")
          )
        }

        Text("Subscription Duration Plans", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          item {
            AssistChip(
                onClick = { addOrEnablePreset(1, "1 Day Pass", 29.0, "plan_1_day") },
                label = { Text("+ 1 Day") },
                leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("add_plan_1_day")
            )
          }
          item {
            AssistChip(
                onClick = { addOrEnablePreset(7, "7 Days Pro", 149.0, "plan_7_days") },
                label = { Text("+ 7 Days") },
                leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("add_plan_7_days")
            )
          }
          item {
            AssistChip(
                onClick = { addOrEnablePreset(30, "30 Days Unlimited", 399.0, "plan_30_days") },
                label = { Text("+ 30 Days") },
                leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("add_plan_30_days")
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
                  .padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                  text = "${plan.label} (${plan.durationDays}d)",
                  style = MaterialTheme.typography.titleSmall,
                  color = TextPrimary
              )
              Text(
                  text = "${StoreValidators.formatInr(plan.effectivePrice)}" +
                      if (plan.hasDiscount) " (was ${StoreValidators.formatInr(plan.price)})" else "",
                  style = MaterialTheme.typography.labelSmall,
                  color = ElectricBlueSoft
              )
            }
            Switch(
                checked = plan.enabled,
                onCheckedChange = { plans[idx] = plan.copy(enabled = it) }
            )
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
          Text("Add Custom Duration Plan", style = MaterialTheme.typography.labelLarge, color = NeonPurpleSoft)
          OutlinedTextField(
              value = customLabel,
              onValueChange = { customLabel = it },
              label = { Text("Plan Label (e.g., 90 Days VIP)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = customDays,
                onValueChange = { customDays = it },
                label = { Text("Days") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = customPrice,
                onValueChange = { customPrice = it },
                label = { Text("Price ₹") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = customDiscount,
                onValueChange = { customDiscount = it },
                label = { Text("Offer ₹") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
          }
          AssistChip(
              onClick = {
                val days = customDays.toIntOrNull()
                val p = customPrice.replace("₹", "").replace(",", "").trim().toDoubleOrNull()
                val d = if (customDiscount.isBlank()) 0.0 else customDiscount.replace("₹", "").replace(",", "").trim().toDoubleOrNull()
                when {
                  customLabel.isBlank() || days == null || days <= 0 || p == null || p <= 0.0 -> {
                    errorText = "Enter valid plan label, days (>0), and INR price (>0)."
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
                    statusInfo = "Added custom plan '${customLabel.trim()}'."
                    customLabel = ""
                    customDays = ""
                    customPrice = ""
                    customDiscount = ""
                    errorText = null
                  }
                }
              },
              label = { Text("Add Custom Plan") },
              leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
              modifier = Modifier.testTag("add_custom_plan_chip")
          )
        }
      }

      val displayError = errorText ?: externalError
      if (!displayError.isNullOrBlank()) {
        Text(displayError, style = MaterialTheme.typography.bodySmall, color = CrimsonGlow)
      } else if (!statusInfo.isNullOrBlank()) {
        Text(statusInfo!!, style = MaterialTheme.typography.bodySmall, color = EmeraldGlow)
      }

      NeonGradientButton(
          text = if (isSaving) "Saving..." else "Save INR Pricing",
          icon = Icons.Rounded.Save,
          enabled = !isSaving,
          onClick = {
            val basePrice = if (priceText.isBlank()) 0.0 else priceText.replace("₹", "").replace(",", "").trim().toDoubleOrNull()
            val discPrice = if (discountText.isBlank()) 0.0 else discountText.replace("₹", "").replace(",", "").trim().toDoubleOrNull()
            when {
              isPaid && (basePrice == null || discPrice == null) -> {
                errorText = "Enter valid INR numbers for price and discount."
              }
              isPaid && (discPrice ?: 0.0) > 0.0 && (basePrice ?: 0.0) > 0.0 && (discPrice ?: 0.0) >= (basePrice ?: 0.0) -> {
                errorText = "Discount price must be less than original price."
              }
              else -> {
                errorText = null
                onClearExternalError()
                onSave(isPaid, basePrice ?: 0.0, discPrice ?: 0.0, purchaseAvailable, plans.toList())
              }
            }
          },
          modifier = Modifier
              .fillMaxWidth()
              .testTag("save_pricing_button")
      )
    }
  }
}

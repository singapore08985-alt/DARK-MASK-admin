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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.darkmask.core.StoreCategory
import com.darkmask.core.StoreValidators
import com.example.R
import com.example.ui.components.EmptyGlassState
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonBadge
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.categoryIconFor
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GlassCardBase
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun CategoriesScreen(
    categories: List<StoreCategory>,
    onSaveCategory: (StoreCategory) -> Unit,
    onToggleCategory: (StoreCategory, Boolean) -> Unit,
    onDeleteCategory: (StoreCategory) -> Unit,
    modifier: Modifier = Modifier
) {
  var editingCategory by remember { mutableStateOf<StoreCategory?>(null) }
  var showEditor by remember { mutableStateOf(false) }
  var pendingDelete by remember { mutableStateOf<StoreCategory?>(null) }

  LazyColumn(
      modifier = modifier
          .fillMaxSize()
          .testTag("categories_screen"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    item {
      Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
      ) {
        Column {
          Text("App Categories", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
          Text(
              text = "${categories.count { it.enabled }} enabled of ${categories.size} total",
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary
          )
        }
        NeonGradientButton(
            text = "New Category",
            icon = Icons.Rounded.Add,
            height = 48.dp,
            onClick = {
              editingCategory = null
              showEditor = true
            },
            modifier = Modifier.testTag("add_category_button")
        )
      }
    }

    if (categories.isEmpty()) {
      item {
        EmptyGlassState(
            icon = Icons.Rounded.Category,
            title = stringResource(R.string.empty_categories_title),
            subtitle = stringResource(R.string.empty_categories_hint),
            actionLabel = "Create First Category",
            onAction = {
              editingCategory = null
              showEditor = true
            }
        )
      }
    } else {
      items(categories, key = { it.id }) { category ->
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("category_card_${category.id}"),
            contentPadding = PaddingValues(14.dp)
        ) {
          Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (category.enabled) NeonPurple.copy(alpha = 0.2f) else GlassCardBase)
                    .border(
                        1.dp,
                        if (category.enabled) ElectricBlue.copy(alpha = 0.5f) else GlassBorderSubtle,
                        RoundedCornerShape(14.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
              Icon(
                  imageVector = categoryIconFor(category.icon),
                  contentDescription = category.icon,
                  tint = if (category.enabled) ElectricBlueSoft else TextMuted,
                  modifier = Modifier.size(24.dp)
              )
            }

            Column(modifier = Modifier.weight(1f)) {
              Text(
                  text = category.name,
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = TextPrimary
              )
              Spacer(Modifier.height(4.dp))
              Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                NeonBadge(
                    text = if (category.enabled) "Enabled" else "Hidden",
                    color = if (category.enabled) EmeraldGlow else TextMuted
                )
                Text(
                    text = "icon: ${category.icon}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
              }
            }

            Switch(
                checked = category.enabled,
                onCheckedChange = { onToggleCategory(category, it) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = TextPrimary,
                    checkedTrackColor = NeonPurple
                ),
                modifier = Modifier.testTag("toggle_category_${category.id}")
            )
          }
          Spacer(Modifier.height(6.dp))
          Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.End
          ) {
            IconButton(
                onClick = {
                  editingCategory = category
                  showEditor = true
                },
                modifier = Modifier.testTag("edit_category_${category.id}")
            ) {
              Icon(Icons.Rounded.Edit, contentDescription = "Edit category", tint = ElectricBlueSoft)
            }
            IconButton(
                onClick = { pendingDelete = category },
                modifier = Modifier.testTag("delete_category_${category.id}")
            ) {
              Icon(Icons.Rounded.Delete, contentDescription = "Delete category", tint = CrimsonGlow)
            }
          }
        }
      }
    }

    item { Spacer(Modifier.height(72.dp)) }
  }

  if (showEditor) {
    CategoryEditorDialog(
        initial = editingCategory,
        onDismiss = { showEditor = false },
        onSave = {
          onSaveCategory(it)
          showEditor = false
        }
    )
  }

  pendingDelete?.let { target ->
    AlertDialog(
        onDismissRequest = { pendingDelete = null },
        containerColor = GlassCardBase,
        title = { Text("Delete category ${target.name}?", color = TextPrimary) },
        text = { Text("Existing apps keep their text category name, while the category filter disappears from the store.", color = TextSecondary) },
        confirmButton = {
          TextButton(
              onClick = {
                onDeleteCategory(target)
                pendingDelete = null
              },
              colors = ButtonDefaults.textButtonColors(contentColor = CrimsonGlow)
          ) { Text("Delete") }
        },
        dismissButton = {
          TextButton(onClick = { pendingDelete = null }) { Text("Cancel", color = TextSecondary) }
        }
    )
  }
}

@Composable
private fun CategoryEditorDialog(
    initial: StoreCategory?,
    onDismiss: () -> Unit,
    onSave: (StoreCategory) -> Unit
) {
  var name by remember { mutableStateOf(initial?.name.orEmpty()) }
  var iconKey by remember { mutableStateOf(initial?.icon ?: "apps") }
  var enabled by remember { mutableStateOf(initial?.enabled ?: true) }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
      onDismissRequest = onDismiss,
      containerColor = GlassCardBase,
      title = { Text(if (initial == null) "Add Category" else "Edit Category", color = TextPrimary) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          OutlinedTextField(
              value = name,
              onValueChange = { name = it; error = null },
              label = { Text("Category Name") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("category_name_input")
          )
          Text("Choose Icon", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(StoreValidators.CATEGORY_ICON_KEYS) { (key, label) ->
              val selected = iconKey == key
              Column(
                  modifier = Modifier
                      .clip(RoundedCornerShape(12.dp))
                      .background(if (selected) NeonPurple.copy(alpha = 0.25f) else GlassCardBase)
                      .border(1.dp, if (selected) ElectricBlue else GlassBorderSubtle, RoundedCornerShape(12.dp))
                      .clickable { iconKey = key }
                      .padding(horizontal = 12.dp, vertical = 10.dp),
                  horizontalAlignment = Alignment.CenterHorizontally
              ) {
                Icon(
                    imageVector = categoryIconFor(key),
                    contentDescription = label,
                    tint = if (selected) ElectricBlueSoft else TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.height(4.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
              }
            }
          }
          ToggleRow("Enabled in Store", enabled) { enabled = it }
          if (!error.isNullOrBlank()) {
            Text(error!!, style = MaterialTheme.typography.bodySmall, color = CrimsonGlow)
          }
        }
      },
      confirmButton = {
        TextButton(
            onClick = {
              if (name.trim().length < 2) {
                error = "Enter at least 2 characters."
              } else {
                onSave((initial ?: StoreCategory()).copy(name = name.trim(), icon = iconKey, enabled = enabled))
              }
            },
            modifier = Modifier.testTag("save_category_button")
        ) { Text("Save", color = ElectricBlueSoft) }
      },
      dismissButton = {
        TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
      }
  )
}

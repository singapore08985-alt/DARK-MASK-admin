package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CyanAura
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.GlassCardBase
import com.example.ui.theme.GlassCardElevated
import com.example.ui.theme.IndigoAura
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonPurpleSoft
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun CyberAtmosphereBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
  Box(
      modifier = modifier
          .fillMaxSize()
          .background(ObsidianVoid)
          .drawBehind {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(NeonPurple.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(size.width * 0.12f, size.height * 0.08f),
                    radius = size.maxDimension * 0.55f
                ),
                radius = size.maxDimension * 0.55f,
                center = Offset(size.width * 0.12f, size.height * 0.08f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ElectricBlue.copy(alpha = 0.18f), Color.Transparent),
                    center = Offset(size.width * 0.92f, size.height * 0.88f),
                    radius = size.maxDimension * 0.50f
                ),
                radius = size.maxDimension * 0.50f,
                center = Offset(size.width * 0.92f, size.height * 0.88f)
            )
            val step = 42.dp.toPx()
            val gridColor = Color.White.copy(alpha = 0.025f)
            var x = 0f
            while (x < size.width) {
              drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
              x += step
            }
            var y = 0f
            while (y < size.height) {
              drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
              y += step
            }
          },
      content = content
  )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    accentBrush: Brush = Brush.linearGradient(
        colors = listOf(
            NeonPurple.copy(alpha = 0.36f),
            Color.White.copy(alpha = 0.08f),
            ElectricBlue.copy(alpha = 0.28f)
        )
    ),
    backgroundColor: Color = GlassCardBase.copy(alpha = 0.82f),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
  val clickableMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
  Column(
      modifier = modifier
          .clip(shape)
          .background(
              Brush.linearGradient(
                  colors = listOf(
                      backgroundColor,
                      GlassCardElevated.copy(alpha = 0.62f)
                  )
              )
          )
          .border(width = 1.dp, brush = accentBrush, shape = shape)
          .then(clickableMod)
          .padding(contentPadding),
      content = content
  )
}

@Composable
fun NeonBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    dot: Boolean = false
) {
  Row(
      modifier = modifier
          .clip(RoundedCornerShape(50))
          .background(color.copy(alpha = 0.14f))
          .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(50))
          .padding(horizontal = 10.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp)
  ) {
    if (dot) {
      Box(
          modifier = Modifier
              .size(6.dp)
              .clip(CircleShape)
              .background(color)
      )
    }
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
  }
}

@Composable
fun NeonGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = 52.dp
) {
  val brush = if (enabled) {
    Brush.horizontalGradient(listOf(NeonPurple, ElectricBlue))
  } else {
    Brush.horizontalGradient(listOf(TextMuted.copy(alpha = 0.4f), TextMuted.copy(alpha = 0.3f)))
  }
  Box(
      modifier = modifier
          .height(height)
          .clip(RoundedCornerShape(14.dp))
          .background(brush)
          .clickable(enabled = enabled, onClick = onClick)
          .padding(horizontal = 18.dp),
      contentAlignment = Alignment.Center
  ) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
      if (icon != null) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) TextPrimary else TextSecondary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
      }
      Text(
          text = text,
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = if (enabled) TextPrimary else TextSecondary,
          maxLines = 1
      )
    }
  }
}

@Composable
fun EmptyGlassState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
  GlassCard(
      modifier = modifier.fillMaxWidth(),
      accentBrush = Brush.linearGradient(listOf(IndigoAura, CyanAura)),
      contentPadding = PaddingValues(28.dp)
  ) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Box(
          modifier = Modifier
              .size(64.dp)
              .clip(CircleShape)
              .background(
                  Brush.linearGradient(
                      listOf(NeonPurple.copy(alpha = 0.22f), ElectricBlue.copy(alpha = 0.22f))
                  )
              )
              .border(1.dp, ElectricBlueSoft.copy(alpha = 0.4f), CircleShape),
          contentAlignment = Alignment.Center
      ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = ElectricBlueSoft,
            modifier = Modifier.size(30.dp)
        )
      }
      Spacer(Modifier.height(14.dp))
      Text(
          text = title,
          style = MaterialTheme.typography.titleLarge,
          color = TextPrimary
      )
      Spacer(Modifier.height(6.dp))
      Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary
      )
      if (actionLabel != null && onAction != null) {
        Spacer(Modifier.height(18.dp))
        NeonGradientButton(text = actionLabel, onClick = onAction)
      }
    }
  }
}

fun categoryIconFor(key: String): ImageVector = when (key.lowercase()) {
  "ai" -> Icons.Rounded.AutoAwesome
  "tools" -> Icons.Rounded.Build
  "security" -> Icons.Rounded.Security
  "productivity" -> Icons.Rounded.RocketLaunch
  "games" -> Icons.Rounded.SportsEsports
  "media" -> Icons.Rounded.PlayCircle
  "education" -> Icons.Rounded.School
  "cloud" -> Icons.Rounded.Cloud
  "code" -> Icons.Rounded.Code
  "finance" -> Icons.Rounded.CurrencyRupee
  "utilities" -> Icons.Rounded.Extension
  else -> Icons.Rounded.Apps
}

fun statusColor(isLive: Boolean): Color = if (isLive) EmeraldGlow else NeonPurpleSoft

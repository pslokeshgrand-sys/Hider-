package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.BitmapFactory
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.MediaItemEntity
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.MonoFontFamily

/**
 * Full-bleed atmospheric Liquid Glass wallpaper background using our generated
 * dark teal / icy white frosted glass backdrop art.
 */
@Composable
fun GlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalGlassPalette.current
    val backdropRes = if (glass.isDark) R.drawable.img_vault_backdrop_dark else R.drawable.img_vault_backdrop_light
    val previewPainter = if (LocalInspectionMode.current) painterResource(backdropRes) else null
    val fallbackBrush = if (glass.isDark) {
        Brush.verticalGradient(
            colors = listOf(Color(0xFF0A2E38), Color(0xFF0D3B46), Color(0xFF071C22))
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(Color(0xFFF3F8F9), Color(0xFFDDECEF), Color(0xFFEBF3F4))
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(fallbackBrush)
    ) {
        AsyncImage(
            model = backdropRes,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            glass.scrimOverlay.copy(alpha = glass.scrimOverlay.alpha * 0.7f),
                            glass.scrimOverlay,
                            glass.scrimOverlay.copy(alpha = glass.scrimOverlay.alpha * 1.15f)
                        )
                    )
                )
        )
        content()
    }
}

/**
 * Translucent iOS-inspired Liquid Glass surface card with specular white top-left border,
 * soft teal bottom-right refraction rim, and gentle layered frosting.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    elevated: Boolean = false,
    onClick: (() -> Unit)? = null,
    testTag: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val glass = LocalGlassPalette.current
    val shape = RoundedCornerShape(cornerRadius)
    val fillBrush = Brush.linearGradient(
        colors = listOf(
            if (elevated) glass.cardFillElevated else glass.cardFillTop,
            glass.cardFillBottom
        )
    )
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            glass.borderTopLeft,
            Color.White.copy(alpha = if (glass.isDark) 0.08f else 0.35f),
            glass.borderBottomRight
        )
    )

    val clickMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = ripple(color = glass.accentGlow.copy(alpha = 0.25f)),
            onClick = onClick
        )
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(shape)
            .background(fillBrush, shape)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .then(clickMod)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun GlassPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
    testTag: String? = null
) {
    val glass = LocalGlassPalette.current
    val shape = RoundedCornerShape(20.dp)
    val bgBrush = Brush.horizontalGradient(
        colors = if (enabled) {
            listOf(
                MaterialTheme.colorScheme.primary,
                if (glass.isDark) Color(0xFF28B9C2) else Color(0xFF147E8A)
            )
        } else {
            listOf(
                glass.chipFill,
                glass.chipFill
            )
        }
    )

    Box(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .height(52.dp)
            .clip(shape)
            .background(bgBrush, shape)
            .border(
                width = 1.dp,
                color = if (enabled) Color.White.copy(alpha = 0.42f) else glass.subtleDivider,
                shape = shape
            )
            .clickable(enabled = enabled && !loading, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.dp,
                color = if (enabled) MaterialTheme.colorScheme.onPrimary else glass.onGlassSecondary
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 20.dp)
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (enabled) MaterialTheme.colorScheme.onPrimary else glass.onGlassSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (enabled) MaterialTheme.colorScheme.onPrimary else glass.onGlassSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun GlassSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    tint: Color? = null,
    testTag: String? = null
) {
    val glass = LocalGlassPalette.current
    val shape = RoundedCornerShape(20.dp)
    val contentColor = tint ?: glass.onGlassPrimary

    Box(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .height(52.dp)
            .clip(shape)
            .background(glass.cardFillTop, shape)
            .border(1.dp, glass.borderTopLeft.copy(alpha = 0.35f), shape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) contentColor else glass.onGlassSecondary,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) contentColor else glass.onGlassSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun GlassCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    testTag: String? = null
) {
    val glass = LocalGlassPalette.current
    Box(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(glass.cardFillTop, CircleShape)
                .border(1.dp, glass.borderTopLeft.copy(alpha = 0.38f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint ?: glass.onGlassPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun GlassPillBadge(
    text: String,
    color: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.16f), CircleShape)
            .border(1.dp, color.copy(alpha = 0.35f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1
        )
    }
}

@Composable
fun GlassSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    val glass = LocalGlassPalette.current
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(shape)
            .background(glass.cardFillTop, shape)
            .border(1.dp, glass.borderTopLeft.copy(alpha = 0.35f), shape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = leadingIcon,
            contentDescription = null,
            tint = glass.onGlassSecondary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.onGlassSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = glass.onGlassPrimary),
                cursorBrush = SolidColor(glass.accentGlow),
                modifier = Modifier.fillMaxWidth()
            )
        }
        trailing?.invoke()
    }
}

@Composable
fun GlassToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    testTag: String? = null
) {
    val glass = LocalGlassPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(glass.chipFill),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = glass.accentGlow,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (enabled) glass.onGlassPrimary else glass.onGlassSecondary
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.onGlassSecondary
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor = glass.onGlassSecondary,
                uncheckedTrackColor = glass.chipFill
            )
        )
    }
}

@Composable
fun GlassNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
    trailing: @Composable (() -> Unit)? = null,
    tint: Color? = null,
    testTag: String? = null
) {
    val glass = LocalGlassPalette.current
    val iconColor = tint ?: glass.accentGlow
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconColor.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = tint ?: glass.onGlassPrimary
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.onGlassSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        trailing?.invoke()
    }
}

/**
 * Loads and decrypts a vault thumbnail strictly in memory — zero plaintext thumbnails on disk.
 */
@Composable
fun EncryptedThumbnailImage(
    item: MediaItemEntity,
    loader: suspend (MediaItemEntity) -> ByteArray?,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    var bitmapBytes by remember(item.id) { mutableStateOf<ByteArray?>(null) }

    LaunchedEffect(item.id) {
        bitmapBytes = loader(item)
    }

    val imageBitmap = remember(bitmapBytes) {
        bitmapBytes?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
        }
    }

    Box(
        modifier = modifier.background(glass.chipFill),
        contentAlignment = Alignment.Center
    ) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = item.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "Encrypted media",
                tint = glass.onGlassSecondary.copy(alpha = 0.6f),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/**
 * Floating iOS-inspired Liquid Glass bottom navigation bar respecting system navigation bar insets.
 */
enum class GlassTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Home", Icons.Filled.Home, Icons.Outlined.Home),
    VAULT("vault", "Vault", Icons.Filled.PhotoLibrary, Icons.Outlined.PhotoLibrary),
    BACKUP("backup", "Backup", Icons.Filled.CloudDone, Icons.Outlined.CloudUpload),
    PROFILE("profile", "Profile", Icons.Filled.Person, Icons.Outlined.Person)
}

@Composable
fun FloatingLiquidBottomBar(
    currentRoute: String,
    onSelectTab: (GlassTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    val pillShape = RoundedCornerShape(32.dp)
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            glass.borderTopLeft,
            Color.White.copy(alpha = if (glass.isDark) 0.10f else 0.45f),
            glass.borderBottomRight
        )
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .height(68.dp)
                .clip(pillShape)
                .background(glass.navBarFill, pillShape)
                .border(1.2.dp, borderBrush, pillShape)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassTab.entries.forEach { tab ->
                val selected = currentRoute == tab.route ||
                    (tab == GlassTab.VAULT && currentRoute.startsWith("album/"))
                val pillColor by animateColorAsState(
                    targetValue = if (selected) glass.navActivePill else Color.Transparent,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "nav_pill"
                )
                val iconTint by animateColorAsState(
                    targetValue = if (selected) glass.accentGlow else glass.onGlassSecondary,
                    label = "nav_tint"
                )
                val scale by animateFloatAsState(
                    targetValue = if (selected) 1.06f else 1f,
                    animationSpec = spring(dampingRatio = 0.6f),
                    label = "nav_scale"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("nav_${tab.route}")
                        .clip(RoundedCornerShape(24.dp))
                        .background(pillColor, RoundedCornerShape(24.dp))
                        .clickable { onSelectTab(tab) },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.scale(scale)
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                            tint = iconTint,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MaterialTheme.typography.labelMedium.fontFamily,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                fontSize = 11.sp
                            ),
                            color = iconTint,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Glassmorphic 6-digit PIN keypad with optional fingerprint button.
 */
@Composable
fun GlassPinPad(
    pinLength: Int,
    maxLength: Int = 6,
    showBiometric: Boolean = false,
    enabled: Boolean = true,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onBiometricClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    Column(
        modifier = modifier.widthIn(max = 310.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // 6 PIN dot indicators
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(maxLength) { index ->
                val filled = index < pinLength
                val dotColor by animateColorAsState(
                    targetValue = if (filled) glass.accentGlow else glass.onGlassSecondary.copy(alpha = 0.25f),
                    label = "pin_dot"
                )
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(if (filled) dotColor else Color.Transparent, CircleShape)
                        .border(1.5.dp, if (filled) dotColor else glass.borderTopLeft.copy(alpha = 0.55f), CircleShape)
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9")
        )
        rows.forEach { rowDigits ->
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                rowDigits.forEach { digit ->
                    PinKeyButton(
                        label = digit,
                        enabled = enabled,
                        onClick = { onDigit(digit) },
                        testTag = "pin_key_$digit"
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
            if (showBiometric) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .testTag("pin_key_biometric")
                        .clip(CircleShape)
                        .background(glass.accentGlow.copy(alpha = 0.14f), CircleShape)
                        .border(1.dp, glass.accentGlow.copy(alpha = 0.42f), CircleShape)
                        .clickable(enabled = enabled, onClick = onBiometricClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = "Unlock with biometric",
                        tint = glass.accentGlow,
                        modifier = Modifier.size(32.dp)
                    )
                }
            } else {
                Spacer(Modifier.size(72.dp))
            }

            PinKeyButton(
                label = "0",
                enabled = enabled,
                onClick = { onDigit("0") },
                testTag = "pin_key_0"
            )

            Box(
                modifier = Modifier
                    .size(72.dp)
                    .testTag("pin_key_backspace")
                    .clip(CircleShape)
                    .background(glass.chipFill, CircleShape)
                    .border(1.dp, glass.borderTopLeft.copy(alpha = 0.25f), CircleShape)
                    .clickable(enabled = enabled && pinLength > 0, onClick = onBackspace),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                    contentDescription = "Delete digit",
                    tint = glass.onGlassPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun PinKeyButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val glass = LocalGlassPalette.current
    Box(
        modifier = Modifier
            .size(72.dp)
            .testTag(testTag)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(listOf(glass.cardFillElevated, glass.cardFillBottom)),
                CircleShape
            )
            .border(1.dp, glass.borderTopLeft.copy(alpha = 0.45f), CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 26.sp,
            color = if (enabled) glass.onGlassPrimary else glass.onGlassSecondary
        )
    }
}

package com.spooferpro.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.spooferpro.ui.theme.LocalHapticsEnabled
import com.spooferpro.ui.theme.LocalIosFeelEnabled
import com.spooferpro.ui.theme.LocalReducedMotion
import com.spooferpro.ui.theme.LocalSpooferColors

enum class PillButtonStyle {
    PRIMARY,
    TINTED,
    SECONDARY,
    DESTRUCTIVE,
}

/**
 * Functional-layer Liquid Glass surface for floating navigation bars, search pills,
 * status chips, floating HUD docks, and modal sheet chrome.
 * Falls back to a clean elevated Material surface when iOS Feel is toggled off.
 */
@Composable
fun CupertinoLiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    tintColor: Color? = null,
    isClear: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalSpooferColors.current
    val iosFeel = LocalIosFeelEnabled.current

    if (!iosFeel) {
        Surface(
            modifier = modifier,
            shape = shape,
            color = tintColor ?: colors.cardElevated,
            border = BorderStroke(1.dp, colors.border),
            shadowElevation = 4.dp,
        ) {
            Box(content = content)
        }
        return
    }

    val baseBg =
        tintColor ?: when {
            isClear && colors.isDark -> colors.card.copy(alpha = 0.62f)
            isClear -> Color.White.copy(alpha = 0.70f)
            else -> colors.glassSurface
        }
    val topSpec =
        if (colors.isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.68f)
    val bottomSpec =
        if (colors.isDark) Color.Black.copy(alpha = 0.12f) else colors.bgSubtle.copy(alpha = 0.18f)
    val rimBrush =
        Brush.verticalGradient(
            listOf(
                colors.glassStrokeTop,
                colors.glassStrokeBottom,
            ),
        )

    Box(
        modifier =
            modifier
                .shadow(
                    elevation = if (colors.isDark) 18.dp else 12.dp,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.55f else 0.12f),
                    spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.55f else 0.12f),
                )
                .clip(shape)
                .background(baseBg)
                .background(Brush.verticalGradient(listOf(topSpec, bottomSpec)))
                .border(width = 0.85.dp, brush = rimBrush, shape = shape),
        content = content,
    )
}

@Composable
fun CupertinoSectionHeader(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSpooferColors.current
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = colors.textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
    )
}

@Composable
fun CupertinoSectionFooter(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSpooferColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = colors.textMuted,
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 8.dp),
    )
}

/**
 * Content-layer Apple grouped inset card with crisp hairline border and optional tactile spring press.
 */
@Composable
fun CupertinoGroupedCard(
    modifier: Modifier = Modifier,
    padding: Dp = 0.dp,
    subtle: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalSpooferColors.current
    val iosFeel = LocalIosFeelEnabled.current
    val reducedMotion = LocalReducedMotion.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null && !reducedMotion) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "groupedCardScale",
    )
    val shape = RoundedCornerShape(if (iosFeel) 16.dp else 12.dp)
    val containerColor = if (subtle) colors.bgSubtle else colors.card

    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .scale(scale)
                .clip(shape)
                .then(
                    if (onClick != null) {
                        Modifier.clickable(
                            interactionSource = interactionSource,
                            indication = null,
                        ) {
                            if (hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onClick()
                        }
                    } else {
                        Modifier
                    },
                ),
        shape = shape,
        color = containerColor,
        border = BorderStroke(if (iosFeel) 0.75.dp else 1.dp, colors.border),
        shadowElevation = if (iosFeel && !subtle && !colors.isDark) 1.dp else 0.dp,
    ) {
        Column(
            modifier = if (padding > 0.dp) Modifier.padding(padding) else Modifier,
            content = content,
        )
    }
}

@Composable
fun CupertinoDivider(
    modifier: Modifier = Modifier,
    startIndent: Dp = 54.dp,
) {
    val colors = LocalSpooferColors.current
    HorizontalDivider(
        modifier = modifier.padding(start = startIndent),
        thickness = 0.5.dp,
        color = colors.separator,
    )
}

/**
 * Authentic iOS UISwitch (51x31dp capsule, spring-gliding 27dp white thumb, Apple green track)
 * when iOS Feel is active, falling back to Material 3 Switch when disabled.
 */
@Composable
fun CupertinoSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = LocalSpooferColors.current
    val iosFeel = LocalIosFeelEnabled.current
    val reducedMotion = LocalReducedMotion.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current

    if (!iosFeel) {
        Switch(
            checked = checked,
            onCheckedChange = { next ->
                if (hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onCheckedChange(next)
            },
            enabled = enabled,
            colors =
                SwitchDefaults.colors(
                    checkedThumbColor = colors.onAccent,
                    checkedTrackColor = colors.accentFill,
                    uncheckedThumbColor = colors.textSecondary,
                    uncheckedTrackColor = colors.bgSubtle,
                ),
            modifier = modifier,
        )
        return
    }

    val trackColor by animateColorAsState(
        targetValue =
            when {
                !enabled && checked -> colors.switchTrackOn.copy(alpha = 0.45f)
                !enabled -> colors.switchTrackOff.copy(alpha = 0.45f)
                checked -> colors.switchTrackOn
                else -> colors.switchTrackOff
            },
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 180),
        label = "cupertinoSwitchTrack",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 0.dp,
        animationSpec =
            if (reducedMotion) {
                tween(0)
            } else {
                spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMedium)
            },
        label = "cupertinoSwitchThumb",
    )

    Box(
        modifier =
            modifier
                .size(width = 51.dp, height = 31.dp)
                .clip(CircleShape)
                .background(trackColor)
                .clickable(
                    enabled = enabled,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onCheckedChange(!checked)
                }
                .padding(2.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .offset(x = thumbOffset)
                    .size(27.dp)
                    .shadow(elevation = if (enabled) 3.dp else 0.dp, shape = CircleShape)
                    .clip(CircleShape)
                    .background(Color.White),
        )
    }
}

/**
 * Apple-style sliding pill segmented control (e.g. Appearance Light/System/Dark,
 * Transport mode, or Transit timing mode).
 */
@Composable
fun <T> CupertinoSegmentedControl(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    modifier: Modifier = Modifier,
) {
    if (options.isEmpty()) return
    val colors = LocalSpooferColors.current
    val iosFeel = LocalIosFeelEnabled.current
    val reducedMotion = LocalReducedMotion.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current

    val selectedIndex = options.indexOf(selected).coerceAtLeast(0)
    val trackShape = RoundedCornerShape(if (iosFeel) 11.dp else 10.dp)
    val thumbShape = RoundedCornerShape(if (iosFeel) 9.dp else 8.dp)

    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxWidth()
                .height(38.dp)
                .clip(trackShape)
                .background(colors.bgSubtle)
                .padding(3.dp),
    ) {
        val segmentWidth = maxWidth / options.size
        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIndex,
            animationSpec =
                if (reducedMotion) {
                    tween(0)
                } else {
                    spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)
                },
            label = "segmentedThumb",
        )

        Box(
            modifier =
                Modifier
                    .offset(x = indicatorOffset)
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .shadow(
                        elevation = if (iosFeel) 2.dp else 1.dp,
                        shape = thumbShape,
                        ambientColor = Color.Black.copy(alpha = 0.14f),
                        spotColor = Color.Black.copy(alpha = 0.14f),
                    )
                    .clip(thumbShape)
                    .background(colors.cardElevated),
        )

        Row(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(thumbShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                if (!isSelected) {
                                    if (hapticsEnabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onSelect(option)
                                }
                            },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label(option),
                        style =
                            MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                        color = if (isSelected) colors.textPrimary else colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun CupertinoToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    badgeColor: Color? = null,
    enabled: Boolean = true,
) {
    val colors = LocalSpooferColors.current
    val iosFeel = LocalIosFeelEnabled.current

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .clickable(enabled = enabled) { onCheckedChange(!checked) }
                .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            CupertinoSettingsIconBadge(
                icon = icon,
                badgeColor = badgeColor ?: colors.accent,
                iosFeel = iosFeel,
            )
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = if (enabled) colors.textPrimary else colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(1.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        CupertinoSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}

@Composable
fun CupertinoNavRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailingText: String? = null,
    icon: ImageVector? = null,
    badgeColor: Color? = null,
    showChevron: Boolean = true,
    isDestructive: Boolean = false,
) {
    val colors = LocalSpooferColors.current
    val iosFeel = LocalIosFeelEnabled.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .clickable {
                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onClick()
                }
                .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            CupertinoSettingsIconBadge(
                icon = icon,
                badgeColor = if (isDestructive) colors.negative else (badgeColor ?: colors.accent),
                iosFeel = iosFeel,
            )
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = if (isDestructive) colors.negative else colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(1.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!trailingText.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = trailingText,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (showChevron) {
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.textMuted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun CupertinoSettingsIconBadge(
    icon: ImageVector,
    badgeColor: Color,
    iosFeel: Boolean,
) {
    val colors = LocalSpooferColors.current
    Box(
        modifier =
            Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (iosFeel) badgeColor else colors.bgSubtle)
                .then(
                    if (!iosFeel) {
                        Modifier.border(0.75.dp, colors.border, RoundedCornerShape(8.dp))
                    } else {
                        Modifier
                    },
                ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (iosFeel) Color.White else badgeColor,
            modifier = Modifier.size(17.dp),
        )
    }
}

@Composable
fun CupertinoPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: PillButtonStyle = PillButtonStyle.PRIMARY,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    val colors = LocalSpooferColors.current
    val reducedMotion = LocalReducedMotion.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reducedMotion) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
        label = "pillBtnScale",
    )

    val containerColor =
        when (style) {
            PillButtonStyle.PRIMARY -> colors.accentFill
            PillButtonStyle.TINTED -> colors.accentSoft
            PillButtonStyle.SECONDARY -> colors.bgSubtle
            PillButtonStyle.DESTRUCTIVE -> colors.negativeSoft
        }
    val contentColor =
        when (style) {
            PillButtonStyle.PRIMARY -> colors.onAccent
            PillButtonStyle.TINTED -> colors.accent
            PillButtonStyle.SECONDARY -> colors.textPrimary
            PillButtonStyle.DESTRUCTIVE -> colors.negative
        }

    Button(
        onClick = {
            if (hapticsEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            onClick()
        },
        enabled = enabled,
        interactionSource = interactionSource,
        shape = CircleShape,
        colors =
            ButtonDefaults.buttonColors(
                containerColor = containerColor,
                contentColor = contentColor,
                disabledContainerColor = colors.bgSubtle,
                disabledContentColor = colors.textMuted,
            ),
        border =
            if (style == PillButtonStyle.SECONDARY) {
                BorderStroke(0.75.dp, colors.border)
            } else {
                null
            },
        contentPadding =
            if (compact) {
                PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            } else {
                PaddingValues(horizontal = 18.dp, vertical = 12.dp)
            },
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp),
        modifier =
            modifier
                .heightIn(min = if (compact) 40.dp else 46.dp)
                .scale(scale),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(if (compact) 16.dp else 18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun CupertinoIconOrb(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    tint: Color? = null,
    active: Boolean = false,
) {
    val colors = LocalSpooferColors.current
    val reducedMotion = LocalReducedMotion.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
        label = "orbScale",
    )

    CupertinoLiquidGlassSurface(
        modifier =
            modifier
                .size(size)
                .scale(scale)
                .clip(CircleShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                ) {
                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onClick()
                },
        shape = CircleShape,
        tintColor = if (active) colors.accentFill else null,
        isClear = !active,
    ) {
        Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint =
                    when {
                        active -> colors.onAccent
                        tint != null -> tint
                        else -> colors.textPrimary
                    },
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun CupertinoTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    backLabel: String = "Back",
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val colors = LocalSpooferColors.current
    val iosFeel = LocalIosFeelEnabled.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.navBg,
    ) {
        Column {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .heightIn(min = 52.dp)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier =
                        Modifier
                            .heightIn(min = 44.dp)
                            .clip(CircleShape)
                            .clickable {
                                if (hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onBack()
                            }
                            .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = backLabel,
                        tint = if (iosFeel) colors.accent else colors.textPrimary,
                        modifier = Modifier.size(26.dp),
                    )
                    if (iosFeel) {
                        Text(
                            text = backLabel,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.accent,
                        )
                    }
                }

                Column(
                    modifier =
                        Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp),
                    horizontalAlignment = if (iosFeel) Alignment.CenterHorizontally else Alignment.Start,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (trailing != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        content = trailing,
                    )
                } else if (iosFeel) {
                    Spacer(Modifier.width(64.dp))
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = colors.separator)
        }
    }
}

@Composable
fun CupertinoSheetGrabber(modifier: Modifier = Modifier) {
    val colors = LocalSpooferColors.current
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .size(width = 36.dp, height = 5.dp)
                    .clip(CircleShape)
                    .background(colors.textMuted.copy(alpha = 0.35f)),
        )
    }
}

@Composable
fun CupertinoFloatingBanner(
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    isError: Boolean = false,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = LocalSpooferColors.current
    val fg = if (isError) colors.negative else colors.textPrimary

    CupertinoLiquidGlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        tintColor = if (isError) colors.negativeSoft else null,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = fg,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.width(8.dp))
                CupertinoPillButton(
                    text = actionLabel,
                    onClick = onAction,
                    style = if (isError) PillButtonStyle.DESTRUCTIVE else PillButtonStyle.TINTED,
                    compact = true,
                )
            }
        }
    }
}

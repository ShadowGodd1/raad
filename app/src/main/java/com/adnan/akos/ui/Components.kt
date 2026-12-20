@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.adnan.akos.ui
import com.adnan.akos.core.*

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adnan.akos.R
import com.adnan.akos.core.D
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

val LocalSnack = staticCompositionLocalOf<(String) -> Unit> { {} }

/**
 * Raad custom icon set. These icons replace the generic Lucide glyphs for the brand mark, primary
 * navigation, prayer, journaling, goals, habits and security surfaces. Standard utility glyphs
 * (chevrons, plus, search, close and similar) still come from Lucide.
 */
private val AK_CUSTOM_ICONS: Map<String, Int> = mapOf(
    "house" to R.drawable.ak_ic_house,
    "notebook-pen" to R.drawable.ak_ic_notebook_pen,
    "sunrise" to R.drawable.ak_ic_sunrise,
    "sun" to R.drawable.ak_ic_sun,
    "sun-medium" to R.drawable.ak_ic_sun_medium,
    "sunset" to R.drawable.ak_ic_sunset,
    "moon" to R.drawable.ak_ic_moon,
    "list-checks" to R.drawable.ak_ic_list_checks,
    "trending-up" to R.drawable.ak_ic_trending_up,
    "layout-dashboard" to R.drawable.ak_ic_layout_dashboard,
    "target" to R.drawable.ak_ic_target,
    "repeat" to R.drawable.ak_ic_repeat,
    "flag" to R.drawable.ak_ic_flag,
    "flame" to R.drawable.ak_ic_flame,
    "feather" to R.drawable.ak_ic_feather,
    "sparkles" to R.drawable.ak_ic_sparkles,
    "folder" to R.drawable.ak_ic_folder,
    "trash-2" to R.drawable.ak_ic_trash_2,
    "archive" to R.drawable.ak_ic_archive,
    "archive-restore" to R.drawable.ak_ic_archive_restore,
    "calendar" to R.drawable.ak_ic_calendar_days,
    "calendar-days" to R.drawable.ak_ic_calendar_days,
    "settings" to R.drawable.ak_ic_settings,
    "bell" to R.drawable.ak_ic_bell,
    "shield" to R.drawable.ak_ic_shield_check,
    "shield-check" to R.drawable.ak_ic_shield_check,
    "lock" to R.drawable.ak_ic_lock_keyhole,
    "lock-keyhole" to R.drawable.ak_ic_lock_keyhole,
    "key-round" to R.drawable.ak_ic_key_round,
    "fingerprint" to R.drawable.ak_ic_fingerprint,
    "heart" to R.drawable.ak_ic_heart,
    "tag" to R.drawable.ak_ic_tag,
    "pin" to R.drawable.ak_ic_pin,
    "book-open" to R.drawable.ak_ic_book_open,
    "trophy" to R.drawable.ak_ic_trophy,
    "medal" to R.drawable.ak_ic_medal,
    "activity" to R.drawable.ak_ic_activity,
    "lightbulb" to R.drawable.ak_ic_lightbulb,
    "palette" to R.drawable.ak_ic_palette,
    "history" to R.drawable.ak_ic_history,
    "info" to R.drawable.ak_ic_info,
    "circle-help" to R.drawable.ak_ic_circle_help,
)

@Composable
fun AkIcon(name: String, contentDescription: String? = null, tint: Color = LocalAk.current.colors.text2, size: Dp = 22.dp, modifier: Modifier = Modifier) {
    val custom = AK_CUSTOM_ICONS[name]
    val painter = if (custom != null) painterResource(custom) else lucide(name)
    Icon(painter = painter, contentDescription = contentDescription?.let { loc(it) }, tint = tint, modifier = modifier.size(size))
}

@Composable
fun Wordmark(modifier: Modifier = Modifier, compact: Boolean = false) {
    val c = LocalAk.current.colors
    Row(modifier.semantics { contentDescription = "Raad" }, verticalAlignment = Alignment.CenterVertically) {
        Image(painter = painterResource(R.drawable.raad_mark), contentDescription = null, modifier = Modifier.size(if (compact) 24.dp else 30.dp))
        Spacer(Modifier.width(8.dp))
        Text("Raad", style = androidx.compose.material3.MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = if (compact) 18.sp else 21.sp), color = c.text)
    }
}

@Composable
fun AkTopBar(title: String, onBack: (() -> Unit)? = null, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    val c = LocalAk.current.colors
    Row(
        Modifier.fillMaxWidth().background(c.bg).statusBarsPadding().heightIn(min = 56.dp).padding(horizontal = if (onBack != null) 8.dp else 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            AkIconButton("arrow-left", "Back", onBack)
            Spacer(Modifier.width(2.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = androidx.compose.material3.MaterialTheme.typography.headlineSmall.copy(fontFamily = LoraFamily, fontWeight = FontWeight.Medium, fontSize = 22.sp), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
            if (subtitle != null) Text(subtitle, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

@Composable
fun AkScaffold(
    title: String, onBack: (() -> Unit)? = null, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {}, bottomBar: @Composable () -> Unit = {}, content: @Composable (PaddingValues) -> Unit,
) {
    val p = LocalAk.current
    Scaffold(
        containerColor = p.colors.bg, contentColor = p.colors.text, topBar = { AkTopBar(title, onBack, subtitle, actions) },
        floatingActionButton = floatingActionButton, bottomBar = bottomBar, contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { pad -> content(pad) }
}

@Composable
fun AkIconButton(icon: String, contentDescription: String, onClick: () -> Unit, tint: Color = LocalAk.current.colors.text, enabled: Boolean = true, filled: Boolean = false, iconSize: Dp = 22.dp, badge: Int = 0) {
    val c = LocalAk.current.colors
    val localizedDescription = loc(contentDescription)
    Box(
        Modifier.size(48.dp).clip(CircleShape).then(if (filled) Modifier.background(c.surface2) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).semantics { this.contentDescription = localizedDescription; role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        AkIcon(icon, null, if (enabled) tint else c.muted.copy(alpha = 0.5f), iconSize)
        if (badge > 0) Box(Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 6.dp).size(16.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
            Text(if (badge > 9) "9+" else badge.toString(), color = c.onAccent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun AkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, variant: String = "primary", icon: String? = null, enabled: Boolean = true, loading: Boolean = false, small: Boolean = false) {
    val c = LocalAk.current.colors
    val bg = when (variant) { "primary" -> c.accent; "secondary" -> c.surface; "destructive" -> c.error; else -> Color.Transparent }
    val fg = when (variant) { "primary" -> c.onAccent; "secondary" -> c.text; "destructive" -> if (LocalAk.current.isDark) Color(0xFF1A0A08) else Color.White; else -> c.accentText }
    val border = if (variant == "secondary") BorderStroke(1.dp, c.divider) else null
    Row(
        modifier.heightIn(min = if (small) 40.dp else 48.dp).clip(RoundedCornerShape(12.dp)).background(if (enabled) bg else bg.copy(alpha = 0.38f)).then(if (border != null) Modifier.border(border, RoundedCornerShape(12.dp)) else Modifier)
            .clickable(enabled = enabled && !loading, role = Role.Button, onClick = onClick).semantics { role = Role.Button; stateDescription = if (loading) "Loading" else "" }
            .padding(horizontal = if (small) 12.dp else 18.dp, vertical = if (small) 8.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) { AkIcon(icon, null, fg, if (small) 17.dp else 19.dp); Spacer(Modifier.width(8.dp)) }
        Text(text, color = if (enabled) fg else fg.copy(alpha = 0.65f), style = androidx.compose.material3.MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
fun AkCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, containerColor: Color = LocalAk.current.colors.surface, borderColor: Color = LocalAk.current.colors.divider, contentPadding: PaddingValues = PaddingValues(16.dp), content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier.clip(shape).background(containerColor).border(1.dp, borderColor, shape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier).padding(contentPadding),
        content = content,
    )
}

@Composable
fun AkTextField(
    value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier, label: String? = null, placeholder: String? = null,
    singleLine: Boolean = true, minLines: Int = 1, maxLines: Int = if (singleLine) 1 else 8, enabled: Boolean = true, isError: Boolean = false,
    supportingText: String? = null, keyboardType: KeyboardType = KeyboardType.Text, leadingIcon: String? = null, trailing: @Composable (() -> Unit)? = null, textStyle: TextStyle? = null, visualTransformation: androidx.compose.ui.text.input.VisualTransformation = androidx.compose.ui.text.input.VisualTransformation.None,
) {
    val c = LocalAk.current.colors
    OutlinedTextField(
        value = value, onValueChange = onValueChange, modifier = modifier.fillMaxWidth(), enabled = enabled, singleLine = singleLine, minLines = if (singleLine) 1 else minLines, maxLines = maxLines,
        label = label?.let { { Text(it, color = c.text2) } }, placeholder = placeholder?.let { { Text(it, color = c.muted) } }, isError = isError,
        supportingText = supportingText?.let { { Text(it, color = if (isError) c.error else c.text2, style = androidx.compose.material3.MaterialTheme.typography.bodySmall) } },
        leadingIcon = leadingIcon?.let { { AkIcon(it, null, c.text2, 20.dp) } }, trailingIcon = trailing,
        textStyle = textStyle ?: androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(color = c.text),
        shape = RoundedCornerShape(12.dp), keyboardOptions = KeyboardOptions(keyboardType = keyboardType), visualTransformation = visualTransformation,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = c.text, unfocusedTextColor = c.text, disabledTextColor = c.muted,
            focusedContainerColor = if (LocalAk.current.isDark) c.surface else c.surface, unfocusedContainerColor = c.surface, disabledContainerColor = c.surface2,
            cursorColor = c.accentGraphic, focusedBorderColor = c.accentGraphic, unfocusedBorderColor = c.divider, disabledBorderColor = c.divider.copy(alpha = 0.5f), errorBorderColor = c.error,
        ),
    )
}

@Composable
fun AkChip(text: String, selected: Boolean = false, onClick: (() -> Unit)? = null, icon: String? = null, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier.heightIn(min = 36.dp).clip(shape).background(if (selected) c.accentSoft else c.surface).border(1.dp, if (selected) c.accentGraphic else c.divider, shape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier).semantics { this.selected = selected }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { AkIcon(icon, null, if (selected) c.accentText else c.text2, 15.dp); Spacer(Modifier.width(5.dp)) }
        Text(text, style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = if (selected) c.accentText else c.text2, maxLines = 1)
    }
}

@Composable
fun AkTag(text: String, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    Text(text, modifier = modifier.clip(RoundedCornerShape(6.dp)).background(c.surface2).padding(horizontal = 7.dp, vertical = 3.dp), style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2, maxLines = 1)
}

@Composable
fun AkSwitchRow(title: String, subtitle: String? = null, checked: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, onCheckedChange: (Boolean) -> Unit) {
    AkSwitchRowCore(title, subtitle, checked, modifier, enabled, onCheckedChange)
}

@Composable
fun AkSwitchRow(title: String, subtitle: String? = null, checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    AkSwitchRowCore(title, subtitle, checked, modifier, enabled, onCheckedChange)
}

@Composable
private fun AkSwitchRowCore(title: String, subtitle: String?, checked: Boolean, modifier: Modifier, enabled: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val c = LocalAk.current.colors
    Row(modifier.fillMaxWidth().clickable(enabled = enabled, role = Role.Switch) { onCheckedChange(!checked) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = if (enabled) c.text else c.muted)
            if (subtitle != null) Text(subtitle, style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = c.text2, modifier = Modifier.padding(top = 2.dp))
        }
        Switch(checked = checked, onCheckedChange = if (enabled) onCheckedChange else null, colors = SwitchDefaults.colors(checkedThumbColor = c.onAccent, checkedTrackColor = c.accent, uncheckedThumbColor = c.text2, uncheckedTrackColor = c.surface2, uncheckedBorderColor = c.divider))
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, actionLabel: String? = null, onAction: (() -> Unit)? = null, icon: String? = null) {
    val c = LocalAk.current.colors
    Row(modifier.fillMaxWidth().semantics { heading() }, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { AkIcon(icon, null, c.accentGraphic, 19.dp); Spacer(Modifier.width(8.dp)) }
        Text(text, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = c.text, modifier = Modifier.weight(1f))
        if (actionLabel != null && onAction != null) Text(actionLabel, style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = c.accentText, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onAction).padding(horizontal = 8.dp, vertical = 6.dp))
    }
}

@Composable
fun LabelValue(label: String, value: String, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    Row(modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
        Text(label, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2, modifier = Modifier.width(128.dp))
        Text(value, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = c.text, modifier = Modifier.weight(1f))
    }
}

@Composable
fun AkDivider(modifier: Modifier = Modifier) = Box(modifier.fillMaxWidth().height(1.dp).background(LocalAk.current.colors.divider))

@Composable
fun EmptyState(icon: String, title: String, body: String, modifier: Modifier = Modifier, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    val c = LocalAk.current.colors
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(c.accentSoft), contentAlignment = Alignment.Center) { AkIcon(icon, null, c.accentText, 30.dp) }
        Spacer(Modifier.height(16.dp))
        Text(title, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = c.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(body, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 360.dp))
        if (actionLabel != null && onAction != null) { Spacer(Modifier.height(18.dp)); AkButton(actionLabel, onAction, icon = "plus") }
    }
}

@Composable
fun AkSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalAk.current
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // System Back closes the sheet directly. Relying on the sheet's own back handling could leave a stuck scrim.
    BackHandler(enabled = true) { onDismiss() }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = p.colors.surface, contentColor = p.colors.text, scrimColor = Color.Black.copy(alpha = 0.48f), shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp), dragHandle = { Box(Modifier.padding(top = 10.dp, bottom = 4.dp).size(width = 40.dp, height = 4.dp).clip(RoundedCornerShape(50)).background(p.colors.divider)) }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding().imePadding()) {
            Text(title, style = androidx.compose.material3.MaterialTheme.typography.headlineSmall, color = p.colors.text, modifier = Modifier.padding(bottom = 12.dp))
            content()
        }
    }
}

@Composable
fun ConfirmDialog(title: String, message: String, onConfirm: () -> Unit, onDismiss: () -> Unit, confirmLabel: String = "Confirm", dismissLabel: String = "Cancel", destructive: Boolean = false, requireTyped: String? = null) {
    val c = LocalAk.current.colors
    var typed by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.surface, titleContentColor = c.text, textContentColor = c.text2,
        shape = RoundedCornerShape(20.dp),
        title = { Text(title, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = c.text) },
        text = {
            Column {
                Text(message, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
                if (requireTyped != null) {
                    Spacer(Modifier.height(12.dp))
                    AkTextField(typed, { typed = it }, label = "Type $requireTyped to confirm", singleLine = true)
                }
            }
        },
        confirmButton = { AkButton(confirmLabel, onConfirm, variant = if (destructive) "destructive" else "primary", enabled = requireTyped == null || typed.trim() == requireTyped, small = true) },
        dismissButton = { AkButton(dismissLabel, onDismiss, variant = "tertiary", small = true) },
    )
}

/**
 * Segmented horizontal progress (Design System 2.0). Used for prayer completion and any small
 * fixed-count progress indicator. Each segment animates independently; ticks are neutral until reached.
 */
@Composable
fun AkSegmentedProgress(segments: Int, active: Float, modifier: Modifier = Modifier, color: Color = LocalAk.current.colors.accent, height: Dp = 7.dp) {
    val p = LocalAk.current; val c = p.colors
    val target = active.coerceIn(0f, segments.toFloat())
    val animated by animateFloatAsState(targetValue = target, animationSpec = if (p.reduceMotion) tween(0) else tween(420), label = "segments")
    val shown = if (p.reduceMotion) target else animated
    Row(modifier.fillMaxWidth().semantics { contentDescription = "${active.toInt()} of $segments" }, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        repeat(segments.coerceAtLeast(1)) { i ->
            val fraction = (shown - i).coerceIn(0f, 1f)
            Box(Modifier.weight(1f).height(height).clip(RoundedCornerShape(50)).background(c.divider)) {
                if (fraction > 0f) Box(Modifier.fillMaxWidth(fraction).height(height).clip(RoundedCornerShape(50)).background(color))
            }
        }
    }
}

/** Continuous horizontal progress bar for percentages and cumulative progress. Null renders an empty track. */
@Composable
fun AkLinearProgress(progress: Float?, modifier: Modifier = Modifier, color: Color = LocalAk.current.colors.accent, height: Dp = 6.dp, track: Color = LocalAk.current.colors.divider) {
    val p = LocalAk.current
    val target = (progress ?: 0f).coerceIn(0f, 1f)
    val animated by animateFloatAsState(targetValue = target, animationSpec = if (p.reduceMotion) tween(0) else tween(500), label = "linear")
    val shown = if (p.reduceMotion) target else animated
    Box(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(50)).background(track)) {
        if (progress != null && target > 0f) Box(Modifier.fillMaxWidth(shown.coerceAtLeast(0.03f)).height(height).clip(RoundedCornerShape(50)).background(color))
    }
}

/** Large numerical progress with supporting caption. Typography carries the hierarchy instead of a ring. */
@Composable
fun AkNumericProgress(value: String, label: String, caption: String? = null, modifier: Modifier = Modifier, color: Color = LocalAk.current.colors.text) {
    val c = LocalAk.current.colors
    Column(modifier) {
        Text(label, style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = c.text2)
        Spacer(Modifier.height(2.dp))
        Text(value, style = androidx.compose.material3.MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"), color = color)
        if (caption != null) Text(caption, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = c.text2)
    }
}

@Composable
fun AkHeatmap(counts: Map<String, Int>, modifier: Modifier = Modifier, weeks: Int = 18, selectedDate: String? = null, onDayClick: (String, Int) -> Unit = { _, _ -> }) {
    val p = LocalAk.current; val c = p.colors
    val today = LocalDate.now()
    val end = today
    val startMonday = end.minusDays((weeks - 1).toLong() * 7).let { d -> d.minusDays((d.dayOfWeek.value - 1).toLong()) }
    val selected = selectedDate
    Column(modifier) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            val cols = remember(weeks) { (0 until weeks).map { w -> (0 until 7).map { d -> startMonday.plusDays((w * 7 + d).toLong()) } } }
            cols.forEach { week ->
                val weekTotal = week.filter { !it.isAfter(today) }.sumOf { counts[it.toString()] ?: 0 }
                Column(Modifier.semantics { contentDescription = "Week of ${D.fmt(week.first().toString(), "d MMM")}: $weekTotal activities" }, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    week.forEach { date ->
                        val iso = date.toString(); val future = date.isAfter(today); val n = counts[iso] ?: 0; val level = if (future) 0 else if (n <= 0) 0 else if (n == 1) 1 else if (n <= 3) 2 else if (n <= 6) 3 else 4
                        val col = if (future) c.surface2.copy(alpha = 0.3f) else p.heat(level)
                        Box(
                            Modifier.size(13.dp).clip(RoundedCornerShape(3.dp)).background(col)
                                .then(if (selected == iso) Modifier.border(1.5.dp, c.text, RoundedCornerShape(3.dp)) else if (p.highContrast && !future) Modifier.border(1.dp, if (level == 0) c.divider else c.text2, RoundedCornerShape(3.dp)) else Modifier)
                                .then(if (!future) Modifier.clickable(role = Role.Button) { onDayClick(iso, n) } else Modifier)
                                .semantics { contentDescription = if (future) "Future date" else "${D.fmt(iso, "EEEE d MMMM")}: $n qualifying ${if (n == 1) "action" else "actions"}" },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (p.highContrast && level >= 3 && !future) Box(Modifier.size(4.dp).clip(CircleShape).background(c.surface))
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
            Text("Less", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2)
            Spacer(Modifier.width(6.dp))
            (0..4).forEach { l -> Box(Modifier.padding(horizontal = 1.5.dp).size(11.dp).clip(RoundedCornerShape(3.dp)).background(p.heat(l)).then(if (p.highContrast && l > 0) Modifier.border(1.dp, c.text2, RoundedCornerShape(3.dp)) else Modifier)) }
            Spacer(Modifier.width(6.dp))
            Text("More", style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = c.text2)
        }
    }
}

@Composable
fun AkBarChart(data: List<Pair<String, Float>>, modifier: Modifier = Modifier, color: Color = LocalAk.current.colors.accentGraphic) {
    val p = LocalAk.current; val c = p.colors
    if (data.isEmpty()) return
    val max = (data.maxOfOrNull { it.second } ?: 1f).coerceAtLeast(1f)
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(130.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            data.forEach { (_, value) ->
                val frac by animateFloatAsState(targetValue = (value / max).coerceIn(0f, 1f), animationSpec = if (p.reduceMotion) tween(0) else tween(500), label = "bar")
                Column(Modifier.weight(1f).fillMaxSize(), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (value >= 1000) "${(value / 1000).toInt()}k" else value.toInt().toString(), style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily, fontSize = 9.sp), color = c.text2, maxLines = 1)
                    Spacer(Modifier.height(3.dp))
                    Box(Modifier.fillMaxWidth().fillMaxHeight(frac.coerceAtLeast(0.015f)).clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)).background(color))
                }
            }
        }
        Spacer(Modifier.height(4.dp)); AkDivider()
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            data.forEach { (label, _) -> Text(label, modifier = Modifier.weight(1f), style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = c.text2, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}

/** Renders Raad's Markdown-like formatting (bold, italic, underline, headings, quote, code, lists). */
fun renderMarkdown(text: String, baseColor: Color, codeBg: Color, quoteColor: Color): AnnotatedString = buildAnnotatedString {
    val lines = text.replace("\r\n", "\n").split("\n")
    lines.forEachIndexed { idx, raw ->
        var line = raw
        when {
            line.startsWith("## ") -> { line = line.removePrefix("## "); pushStyle(SpanStyle(fontFamily = LoraFamily, fontWeight = FontWeight.SemiBold, fontSize = 21.sp, color = baseColor)); appendInline(line, baseColor, codeBg); pop(); append("\n"); return@forEachIndexed }
            line.startsWith("# ") -> { line = line.removePrefix("# "); pushStyle(SpanStyle(fontFamily = LoraFamily, fontWeight = FontWeight.SemiBold, fontSize = 25.sp, color = baseColor)); appendInline(line, baseColor, codeBg); pop(); append("\n"); return@forEachIndexed }
            line.startsWith("> ") -> { line = line.removePrefix("> "); pushStyle(SpanStyle(color = quoteColor, fontStyle = FontStyle.Italic)); append("▍ "); appendInline(line, quoteColor, codeBg); pop(); append("\n"); return@forEachIndexed }
            line.startsWith("- ") || line.startsWith("* ") -> { pushStyle(SpanStyle(color = quoteColor)); append("•  "); pop(); appendInline(line.drop(2), baseColor, codeBg); append("\n"); return@forEachIndexed }
            Regex("^\\d+\\. ").containsMatchIn(line) -> { val m = Regex("^(\\d+\\. )").find(line)!!; pushStyle(SpanStyle(color = quoteColor, fontWeight = FontWeight.SemiBold)); append(m.value); pop(); appendInline(line.removePrefix(m.value), baseColor, codeBg); append("\n"); return@forEachIndexed }
            else -> { appendInline(line, baseColor, codeBg); append("\n"); return@forEachIndexed }
        }
    }
}

private fun AnnotatedString.Builder.appendInline(line: String, base: Color, codeBg: Color) {
    var i = 0
    val markers = listOf("**" to SpanStyle(fontWeight = FontWeight.Bold), "*" to SpanStyle(fontStyle = FontStyle.Italic), "_" to SpanStyle(textDecoration = TextDecoration.Underline), "`" to SpanStyle(fontFamily = MonoFamily, background = codeBg))
    while (i < line.length) {
        var matched = false
        for ((m, st) in markers) {
            if (line.startsWith(m, i)) {
                val end = line.indexOf(m, i + m.length)
                if (end > i + m.length) { pushStyle(st); append(line.substring(i + m.length, end)); pop(); i = end + m.length; matched = true; break }
            }
        }
        if (!matched) { append(line[i]); i++ }
    }
}

@Composable
fun MarkdownText(text: String, modifier: Modifier = Modifier, color: Color = LocalAk.current.colors.text, style: TextStyle = androidx.compose.material3.MaterialTheme.typography.bodyLarge, selectable: Boolean = false) {
    val p = LocalAk.current
    val rendered = remember(text, color, p.isDark) { renderMarkdown(text, color, p.colors.surface2, p.colors.accentText) }
    if (selectable) androidx.compose.foundation.text.selection.SelectionContainer { Text(rendered, modifier = modifier, style = style, color = color) }
    else Text(rendered, modifier = modifier, style = style, color = color)
}

@Composable
fun ChipRow(items: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (key, label) -> AkChip(label, selected = key == selected, onClick = { onSelect(key) }) }
    }
}

@Composable
fun FlowChips(items: List<String>, modifier: Modifier = Modifier, onClick: ((String) -> Unit)? = null) {
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { t -> AkTag(t, modifier = if (onClick != null) Modifier.clickable { onClick(t) } else Modifier) }
    }
}

@Composable
fun UndoBar(message: String?, onUndo: () -> Unit, modifier: Modifier = Modifier) {
    if (message == null) return
    val c = LocalAk.current.colors
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.text).padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(message, color = c.bg, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text("Undo", color = c.accentOnInverse, style = androidx.compose.material3.MaterialTheme.typography.labelLarge, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onUndo).padding(horizontal = 12.dp, vertical = 10.dp))
    }
}

@Composable
fun ToastLine(message: String, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.text).padding(horizontal = 16.dp, vertical = 12.dp)) { Text(message, color = c.bg, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium) }
}

@Composable
fun RootSnackbar(host: SnackbarHostState, modifier: Modifier = Modifier) {
    val c = LocalAk.current.colors
    SnackbarHost(host, modifier) { data -> Box(Modifier.padding(12.dp).clip(RoundedCornerShape(12.dp)).background(c.text).padding(horizontal = 16.dp, vertical = 12.dp)) { Text(data.visuals.message, color = c.bg, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium) } }
}

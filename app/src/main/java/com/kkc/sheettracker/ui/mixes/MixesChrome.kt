package com.kkc.sheettracker.ui.mixes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kkc.sheettracker.ui.components.KKCPillStyle
import com.kkc.sheettracker.ui.components.LocalLowEndMode
import com.kkc.sheettracker.ui.components.kkcPillIndicator
import com.kkc.sheettracker.ui.components.rememberKKCPillStyle

/*
 * Mixes-screen pieces built on the app's sliding-pill styling (KKCSlidingPill.kt), so the screen follows
 * the active theme the same way the job detail action row and the sliders do. These exist because the
 * shared KKCPillActionRow can't anchor a dropdown per button or carry drag gestures.
 */

private val TrackShape = RoundedCornerShape(9.dp)
private val PillShape = RoundedCornerShape(6.dp)

/**
 * The pill track ([com.kkc.sheettracker.ui.components.KKCPillContainer] look) drawn without clipping its
 * content, so a material chip can be dragged out of it onto another machine.
 */
@Composable
internal fun MixesPillTrack(modifier: Modifier = Modifier, style: KKCPillStyle = rememberKKCPillStyle(),
    content: @Composable () -> Unit) {
    val shadows = !LocalLowEndMode.current.shadowsDisabled
    Box(modifier
        .then(if (shadows) Modifier.shadow(3.5.dp, TrackShape, clip = false) else Modifier)
        .background(style.container, TrackShape)
        .border(1.dp, style.containerBorder, TrackShape)
        .padding(4.dp)) { content() }
}

private val MenuButtonShape = RoundedCornerShape(22.dp)

/**
 * A quiet menu button for the material actions row: outlined, 44dp, label + dropdown arrow. The row's one
 * filled button is New mix; everything else opens a menu, so the row isn't a wall of equal yellow buttons.
 */
@Composable
internal fun MixesMenuButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    trailingIcon: ImageVector? = Icons.Default.ArrowDropDown, tonal: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    Row(modifier.height(44.dp).alpha(if (enabled) 1f else 0.45f).clip(MenuButtonShape)
        .then(if (tonal) Modifier.background(scheme.secondaryContainer, MenuButtonShape)
            else Modifier.background(scheme.surface, MenuButtonShape).border(1.dp, scheme.outline.copy(alpha = 0.55f), MenuButtonShape))
        .clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
        .padding(start = 14.dp, end = if (trailingIcon != null) 8.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        val content = if (tonal) scheme.onSecondaryContainer else scheme.onSurface
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = content, maxLines = 1)
        trailingIcon?.let { Icon(it, null, Modifier.size(20.dp), tint = content) }
    }
}

/** An always-filled pill, like the job detail action buttons; sits in a [MixesPillTrack]. */
@Composable
internal fun MixesPillButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null,
    enabled: Boolean = true, style: KKCPillStyle = rememberKKCPillStyle(), trailingIcon: ImageVector? = null) {
    Row(modifier.height(40.dp).alpha(if (enabled) 1f else 0.45f).kkcPillIndicator(style).clip(PillShape)
        .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        icon?.let { Icon(it, null, Modifier.size(20.dp), tint = style.selectedText) }
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = style.selectedText, maxLines = 1)
        trailingIcon?.let { Icon(it, null, Modifier.size(18.dp), tint = style.selectedText) }
    }
}

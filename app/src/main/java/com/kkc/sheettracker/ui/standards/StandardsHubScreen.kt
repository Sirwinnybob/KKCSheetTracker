package com.kkc.sheettracker.ui.standards

import com.kkc.sheettracker.ui.components.appNavSidePadding
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kkc.sheettracker.ui.components.KKCTopAppBar
import com.kkc.sheettracker.ui.components.LocalLowEndMode
import com.kkc.sheettracker.ui.components.icons.LibraryArchiveIcon
import com.kkc.sheettracker.ui.components.icons.LibraryDoorIcon
import com.kkc.sheettracker.ui.components.icons.LibraryMoldingIcon
import com.kkc.sheettracker.ui.components.icons.LibrarySafetyIcon
import com.kkc.sheettracker.ui.components.icons.LibraryStandardsIcon
import com.kkc.sheettracker.ui.effects.themeEffectsLedge

/**
 * Entries on the [StandardsHubScreen]. Molding Library, Safety / SDS, and Archive are live
 * destinations; Door Profiles and KKC Standards are placeholders reserved for future reference
 * libraries — they only appear in the one-line "Coming soon" note until those screens exist.
 */
enum class StandardsTile(
    val label: String,
    val icon: ImageVector,
    val enabled: Boolean,
    val description: String = ""
) {
    MOLDING("Molding Library", LibraryMoldingIcon, enabled = true, description = "Molding profiles"),
    DOOR_PROFILES("Door Profiles", LibraryDoorIcon, enabled = false),
    KKC_STANDARDS("KKC Standards", LibraryStandardsIcon, enabled = false),
    SAFETY("Safety / SDS", LibrarySafetyIcon, enabled = true, description = "Safety data sheets and safety documents"),
    ARCHIVE("Archive", LibraryArchiveIcon, enabled = true, description = "Archived jobs")
}

/** "Coming soon: Door Profiles · KKC Standards", or null when every entry is live. */
internal fun standardsComingSoonLine(tiles: List<StandardsTile> = StandardsTile.entries): String? =
    tiles.filterNot { it.enabled }.takeIf { it.isNotEmpty() }
        ?.joinToString(" · ", prefix = "Coming soon: ") { it.label }

/**
 * Library landing page (layout refresh): one row per usable section with a short description,
 * and the not-yet-built sections reduced to a single muted line instead of large dimmed tiles.
 * Purely navigational — no repository, no async data.
 *
 * The root paints `colorScheme.background` on purpose: the transparent bottom navbar's Haze source
 * needs it (see CLAUDE.md "Bottom navbar Haze: Standards / Library").
 */
@Composable
fun StandardsHubScreen(
    onBack: () -> Unit,
    onOpenMolding: () -> Unit,
    onOpenSafety: () -> Unit,
    onOpenArchive: () -> Unit,
    safetyNotificationCount: Int = 0
) {
    com.kkc.sheettracker.ui.components.AppHeaderColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        header = {
            KKCTopAppBar(
                title = { Text("Library") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) {

        val liveTiles = StandardsTile.entries.filter { it.enabled }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize().padding(end = appNavSidePadding())
        ) {
            items(liveTiles, key = { it.name }) { tile ->
                val onClick = when (tile) {
                    StandardsTile.MOLDING -> onOpenMolding
                    StandardsTile.SAFETY -> onOpenSafety
                    StandardsTile.ARCHIVE -> onOpenArchive
                    else -> ({})
                }
                StandardsRow(
                    tile = tile,
                    onClick = onClick,
                    notificationCount = if (tile == StandardsTile.SAFETY) safetyNotificationCount else 0
                )
            }
            standardsComingSoonLine()?.let { line ->
                item(key = "coming-soon") {
                    Text(
                        line,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StandardsRow(
    tile: StandardsTile,
    onClick: () -> Unit,
    notificationCount: Int
) {
    val shape = RoundedCornerShape(16.dp)
    val shadowsOff = LocalLowEndMode.current.shadowsDisabled
    Surface(
        shape = shape,
        // Opaque surface under the shadow (never a translucent fill: the shadow would bleed).
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (shadowsOff) 0.dp else 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (shadowsOff) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape) else Modifier)
            .themeEffectsLedge(shape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 96.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                val icon: @Composable () -> Unit = {
                    Icon(
                        imageVector = tile.icon,
                        contentDescription = null,
                        modifier = Modifier.size(28.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                if (notificationCount > 0) {
                    BadgedBox(badge = { Badge { Text(notificationCount.toString()) } }) { icon() }
                } else {
                    icon()
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tile.label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (tile.description.isNotBlank()) {
                    Text(
                        tile.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

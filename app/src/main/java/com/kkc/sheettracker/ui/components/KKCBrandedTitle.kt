package com.kkc.sheettracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import com.kkc.sheettracker.R
import com.kkc.sheettracker.ui.theme.KKCThemeHeaderTokens
import com.kkc.sheettracker.ui.theme.LocalKKCIsDarkTheme
import com.kkc.sheettracker.ui.theme.LocalKKCThemeTokens
import com.kkc.sheettracker.ui.theme.boldChipTextColor
import com.kkc.sheettracker.ui.theme.boldGradientBrush
import java.io.File

internal enum class BrandedTitleKind { LOGO, TEXT, DEFAULT }

/**
 * Which theme badge follows the KK logo. Priority when a theme sets both fields: an explicit
 * logo image wins over styled text; DEFAULT means the KK logo stands alone.
 */
internal fun resolveBrandedTitleKind(header: KKCThemeHeaderTokens): BrandedTitleKind = when {
    !header.badgeLogoPath.isNullOrBlank() -> BrandedTitleKind.LOGO
    !header.badgeText.isNullOrBlank() -> BrandedTitleKind.TEXT
    else -> BrandedTitleKind.DEFAULT
}

/**
 * Always shows the KK logo, tinted to contrast with the header, followed by the theme's badge
 * (logo image or styled text) when one is set. No mode name is appended. Intended for use by both the
 * Dashboard and Jobs screen top bars (wired in a later task) so the two don't duplicate this
 * priority logic. When the active theme's `boldMode` is on, styled text renders on a gradient
 * chip instead of plain colored text on the app bar background.
 */
@Composable
fun KKCBrandedTitle(modifier: Modifier = Modifier) {
    val kind = resolveBrandedTitleKind(LocalKKCThemeTokens.current.header)
    if (LocalKKCSideHeader.current) {
        // Landscape header strip (72dp): logo on top, the badge underneath turned 90 degrees so it
        // runs down the strip instead of widening it.
        Column(
            modifier = modifier.kkcTopBarItem("branded-title"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BrandedTitleParts(
                kind = kind,
                logoHeight = 28.dp,
                badgeHeight = 24.dp,
                gap = { Spacer(Modifier.height(8.dp)) },
                badgeModifier = Modifier.rotatedVertical()
            )
        }
        return
    }
    Row(modifier = modifier.kkcTopBarItem("branded-title"), verticalAlignment = Alignment.CenterVertically) {
        BrandedTitleParts(kind = kind, logoHeight = 34.dp, badgeHeight = 28.dp, gap = { Spacer(Modifier.width(12.dp)) })
    }
}

@Composable
private fun BrandedTitleParts(
    kind: BrandedTitleKind,
    logoHeight: androidx.compose.ui.unit.Dp,
    badgeHeight: androidx.compose.ui.unit.Dp,
    gap: @Composable () -> Unit,
    /** Applied to a text badge (the strip turns it 90 degrees); an image badge is capped to the strip instead. */
    badgeModifier: Modifier? = null
) {
    val tokens = LocalKKCThemeTokens.current
    val header = tokens.header
    val textBadgeModifier = badgeModifier ?: Modifier
    run {
        val surface = MaterialTheme.colorScheme.surface
        val headerColor = MaterialTheme.colorScheme.primary
            .copy(alpha = tokens.surface.headerTintAlpha)
            .compositeOver(surface)
        Icon(
            painter = painterResource(R.drawable.ic_kk_logo),
            contentDescription = "KKC",
            tint = defaultLogoTint(headerColor),
            modifier = Modifier.height(logoHeight).aspectRatio(91.74f / 56.63f)
        )
        if (kind != BrandedTitleKind.DEFAULT) gap()
        when (kind) {
            BrandedTitleKind.LOGO -> {
                val context = LocalContext.current
                val imageLoader = remember(context) {
                    ImageLoader.Builder(context).components { add(SvgDecoder.Factory()) }.build()
                }
                AsyncImage(
                    model = File(header.badgeLogoPath!!),
                    contentDescription = "Team logo",
                    imageLoader = imageLoader,
                    modifier = Modifier.height(badgeHeight).then(if (badgeModifier != null) Modifier.widthIn(max = 60.dp) else Modifier)
                )
            }
            BrandedTitleKind.TEXT -> {
                if (tokens.boldMode) {
                    val palette = tokens.palette(LocalKKCIsDarkTheme.current)
                    val textColor = boldChipTextColor(palette)
                    val shadowColor = if (textColor == Color.White) {
                        Color.Black.copy(alpha = 0.4f)
                    } else {
                        Color.White.copy(alpha = 0.4f)
                    }
                    Box(
                        modifier = textBadgeModifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(boldGradientBrush(palette))
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = header.badgeText!!.uppercase(),
                            color = textColor,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium.copy(
                                shadow = Shadow(
                                    color = shadowColor,
                                    offset = Offset(0f, 1f),
                                    blurRadius = 3f
                                )
                            )
                        )
                    }
                } else {
                    Text(
                        text = header.badgeText!!.uppercase(),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = textBadgeModifier
                    )
                }
            }
            BrandedTitleKind.DEFAULT -> Unit
        }
    }
}

/**
 * Black on light headers, white on dark ones. [headerColor] should be the header's base color
 * (see [headerGradientBrush]: surface washed toward primary) so the logo inverts with the theme.
 */
internal fun defaultLogoTint(headerColor: Color): Color =
    if (headerColor.luminance() > 0.4f) Color.Black else Color.White

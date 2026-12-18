package com.kkc.sheettracker.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.unit.sp
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.svg.SvgDecoder
import com.kkc.sheettracker.R
import com.kkc.sheettracker.ui.effects.ChristmasCountdownTag
import com.kkc.sheettracker.ui.effects.drawStillGuidingStar
import com.kkc.sheettracker.ui.effects.themeEffectsGuidingStarAnchor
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
        // Landscape header strip (72dp): the KK logo at the top with the team badge directly below,
        // reading normally (not turned), small, and capped to the strip's width. A text badge's
        // font shrinks to fit the strip (owner: read normally, smaller).
        Column(
            modifier = modifier.kkcTopBarItem("branded-title"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Silent Night: the guiding star shines above the logo at the top of the strip.
            GuidingStar(Modifier.padding(bottom = 10.dp))
            BrandedTitleParts(
                kind = kind,
                logoHeight = 30.dp,
                badgeHeight = 32.dp,
                gap = { Spacer(Modifier.height(6.dp)) },
                badgeModifier = Modifier.widthIn(max = SideStripItemWidth),
                compactText = true
            )
        }
        return
    }
    Row(modifier = modifier.kkcTopBarItem("branded-title"), verticalAlignment = Alignment.CenterVertically) {
        BrandedTitleParts(kind = kind, logoHeight = 34.dp, badgeHeight = 28.dp, gap = { Spacer(Modifier.width(12.dp)) })
        // Silent Night: the guiding star at the end of the badge, up toward the top of the bar.
        GuidingStar(Modifier.padding(start = 6.dp).offset(y = (-9).dp))
        // Christmas themes: "12 sleeps till Christmas" beside the badge (portrait only; the
        // landscape strip has no room). Draws nothing unless the theme asks and it's the season.
        ChristmasCountdownTag(Modifier.padding(start = 10.dp))
    }
}

/**
 * The theme's guiding star (Silent Night), when it has one: a small still star that the effects
 * overlay makes glow and twinkle while the animations run ([themeEffectsGuidingStarAnchor]).
 */
@Composable
private fun GuidingStar(modifier: Modifier = Modifier) {
    val star = LocalKKCThemeTokens.current.effects.guidingStar ?: return
    Canvas(modifier = modifier.size(14.dp).themeEffectsGuidingStarAnchor()) {
        drawStillGuidingStar(center, size.minDimension / 2f * star.scale.coerceAtMost(1f), star.color)
    }
}

@Composable
private fun BrandedTitleParts(
    kind: BrandedTitleKind,
    logoHeight: androidx.compose.ui.unit.Dp,
    badgeHeight: androidx.compose.ui.unit.Dp,
    gap: @Composable () -> Unit,
    /** Applied to the badge (the landscape strip caps it to the strip's width). */
    badgeModifier: Modifier? = null,
    /** Landscape strip: a small text badge, font shrunk to fit the strip ([stripBadgeFontSizeSp]). */
    compactText: Boolean = false
) {
    val tokens = LocalKKCThemeTokens.current
    val header = tokens.header
    val textBadgeModifier = badgeModifier ?: Modifier
    val badgeLabel = header.badgeText.orEmpty().uppercase()
    val badgeTextStyle = if (compactText) {
        MaterialTheme.typography.labelSmall.copy(
            fontSize = stripBadgeFontSizeSp(badgeLabel).sp,
            lineHeight = (stripBadgeFontSizeSp(badgeLabel) + 2f).sp
        )
    } else {
        MaterialTheme.typography.titleMedium
    }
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
                    // Landscape strip: [badgeModifier] caps the upright flag to the strip's width.
                    modifier = (badgeModifier ?: Modifier).height(badgeHeight)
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
                            .clip(RoundedCornerShape(if (compactText) 6.dp else 8.dp))
                            .background(boldGradientBrush(palette))
                            .padding(horizontal = if (compactText) 5.dp else 10.dp, vertical = if (compactText) 2.dp else 3.dp)
                    ) {
                        Text(
                            text = badgeLabel,
                            color = textColor,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            style = badgeTextStyle.copy(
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
                        text = badgeLabel,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        style = badgeTextStyle,
                        modifier = textBadgeModifier
                    )
                }
            }
            BrandedTitleKind.DEFAULT -> Unit
        }
    }
}

/**
 * Font size (sp) for a text badge in the landscape header strip: small, and smaller still for
 * long names so the badge reads normally within the strip's ~54dp of text width.
 */
internal fun stripBadgeFontSizeSp(label: String): Float {
    val chars = label.length.coerceAtLeast(1)
    // Bold caps run about 0.68em wide.
    return (54f / (chars * 0.68f)).coerceIn(7f, 11f)
}

/**
 * Black on light headers, white on dark ones. [headerColor] should be the header's base color
 * (see [headerGradientBrush]: surface washed toward primary) so the logo inverts with the theme.
 */
internal fun defaultLogoTint(headerColor: Color): Color =
    if (headerColor.luminance() > 0.4f) Color.Black else Color.White

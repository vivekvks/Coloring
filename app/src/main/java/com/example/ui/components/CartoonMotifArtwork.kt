package com.example.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.coloring.IllustrationCatalog
import com.example.coloring.IllustrationCatalogEntry
import com.example.coloring.toComposePath
import com.example.data.PageMotif
import com.example.ui.theme.WarmCocoa
import com.example.ui.theme.WhiteHighlight

@Composable
fun GalleryMotifArtwork(
    motif: PageMotif,
    title: String,
    accentColor: Color,
    boldOutlines: Boolean,
    modifier: Modifier = Modifier,
    contentDescription: String? = title
) {
    val catalogPreviewEntry: IllustrationCatalogEntry? = remember(motif) {
        IllustrationCatalog.findEntryByMotif(motif)
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        // Soft sunlit storybook backdrop & ground shadow inside card
        key(accentColor) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val centerOffset = Offset(size.width * 0.5f, size.height * 0.5f)
                        val haloRadius = size.minDimension * 0.48f
                        val haloBrush = Brush.radialGradient(
                            colors = listOf(
                                WhiteHighlight.copy(alpha = 0.92f),
                                accentColor.copy(alpha = 0.18f),
                                Color.Transparent
                            ),
                            center = centerOffset,
                            radius = haloRadius
                        )
                        val shadowCenter = Offset(centerOffset.x, size.height * 0.87f)
                        val shadowBrush = Brush.radialGradient(
                            colors = listOf(
                                WarmCocoa.copy(alpha = 0.18f),
                                Color.Transparent
                            ),
                            center = shadowCenter,
                            radius = size.width * 0.34f
                        )
                        val shadowTopLeft = Offset(centerOffset.x - size.width * 0.30f, size.height * 0.81f)
                        val shadowSize = Size(size.width * 0.60f, size.height * 0.12f)
                        onDrawBehind {
                            drawCircle(
                                brush = haloBrush,
                                radius = haloRadius,
                                center = centerOffset
                            )
                            drawOval(
                                brush = shadowBrush,
                                topLeft = shadowTopLeft,
                                size = shadowSize
                            )
                        }
                    }
            )
        }

        if (catalogPreviewEntry != null) {
            CatalogIllustrationArtwork(
                entry = catalogPreviewEntry,
                contentDescription = contentDescription,
                boldOutlines = boldOutlines,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp)
            )
        }
    }
}

@Composable
fun CatalogIllustrationArtwork(
    entry: IllustrationCatalogEntry,
    contentDescription: String? = entry.displayName,
    boldOutlines: Boolean = true,
    modifier: Modifier = Modifier
) {
    key(entry.id, boldOutlines) {
        Box(
            modifier = modifier
                .then(
                    if (contentDescription != null) {
                        Modifier.semantics { this.contentDescription = contentDescription }
                    } else {
                        Modifier
                    }
                )
                .drawWithCache {
                    val cached = prepareCatalogIllustrationPreview(entry, boldOutlines)
                    onDrawBehind {
                        drawCatalogIllustrationPreview(cached)
                    }
                }
        )
    }
}

private data class CachedCatalogPreviewDrawData(
    val coloredPaths: List<Pair<Color, Path>>,
    val lineColor: Color,
    val outlineStroke: Stroke,
    val decorPaths: List<Pair<Path, Stroke>>,
    val accents: List<Triple<Color, Float, Offset>>
)

private fun androidx.compose.ui.draw.CacheDrawScope.prepareCatalogIllustrationPreview(
    entry: IllustrationCatalogEntry,
    boldOutlines: Boolean
): CachedCatalogPreviewDrawData {
    val illustration = entry.illustration
    val w = size.width
    val h = size.height
    val minDim = size.minDimension
    val ordered = illustration.regions.sortedBy { it.zOrder }
    val coloredPaths = ordered.map { region ->
        val fillArgb = entry.previewColors[region.id] ?: region.defaultColorArgb
        Color(fillArgb) to region.geometry.toComposePath(w, h)
    }

    val scaleFactor = if (boldOutlines) 1.15f else 0.92f
    val outlineWidth = (illustration.outlineStrokeFraction * minDim * scaleFactor).coerceAtLeast(2.0f)
    val outlineStroke = Stroke(
        width = outlineWidth,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round
    )
    val decorPaths = illustration.decorativeOutlines.map { decor ->
        val decorWidth = (decor.strokeWidthFraction * minDim * scaleFactor).coerceAtLeast(1.6f)
        decor.toComposePath(w, h) to Stroke(
            width = decorWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    }
    val accents = illustration.fixedAccents.map { accent ->
        Triple(
            Color(accent.colorArgb),
            accent.radius * minDim,
            Offset(accent.cx * w, accent.cy * h)
        )
    }
    return CachedCatalogPreviewDrawData(
        coloredPaths = coloredPaths,
        lineColor = Color(0xFF1F1612),
        outlineStroke = outlineStroke,
        decorPaths = decorPaths,
        accents = accents
    )
}

private fun DrawScope.drawCatalogIllustrationPreview(cached: CachedCatalogPreviewDrawData) {
    // 1. Soft pastel storybook region fills
    for ((color, path) in cached.coloredPaths) {
        drawPath(path = path, color = color)
    }

    // 2. Crisp dark outlines matching studio line art
    for ((_, path) in cached.coloredPaths) {
        drawPath(path = path, color = cached.lineColor, style = cached.outlineStroke)
    }

    // 3. Decorative curves (smiles, ear arcs, toes, whiskers)
    for ((path, decorStroke) in cached.decorPaths) {
        drawPath(path = path, color = cached.lineColor, style = decorStroke)
    }

    // 4. Expressive eye pupils & catchlights
    for ((color, radius, centerOffset) in cached.accents) {
        drawCircle(color = color, radius = radius, center = centerOffset)
    }
}

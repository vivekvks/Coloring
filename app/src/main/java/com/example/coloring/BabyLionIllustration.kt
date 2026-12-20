package com.example.coloring

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * First test coloring illustration: Friendly Baby Lion ("animals_leo").
 * Built with 13 enclosed, non-leaking regions (tail, tail tuft, body, belly, paws,
 * ears, fluffy mane, face, muzzle, nose, and expressive eyes) plus bold black outlines.
 */
object BabyLionIllustration {

    const val ILLUSTRATION_ID = "animals_leo"

    val illustration: ColoringIllustration = ColoringIllustration(
        id = ILLUSTRATION_ID,
        title = "Leo the Lion Cub",
        outlineStrokeFraction = 0.011f,
        regions = listOf(
            // 1. Curved Tail Stem (back layer)
            ColoringRegion(
                id = "tail",
                displayName = "Tail",
                zOrder = 1,
                samplePoint = 0.735f to 0.685f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.615f to 0.745f,
                    segments = listOf(
                        CurveSegment.QuadTo(0.795f, 0.785f, 0.810f, 0.595f),
                        CurveSegment.LineTo(0.742f, 0.585f),
                        CurveSegment.QuadTo(0.720f, 0.700f, 0.610f, 0.665f)
                    )
                )
            ),
            // 2. Fluffy Tail Tuft
            ColoringRegion(
                id = "tail_tuft",
                displayName = "Tail Tuft",
                zOrder = 2,
                samplePoint = 0.80f to 0.53f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.775f to 0.605f,
                    segments = listOf(
                        CurveSegment.CubicTo(0.71f, 0.54f, 0.75f, 0.44f, 0.82f, 0.44f),
                        CurveSegment.CubicTo(0.87f, 0.49f, 0.86f, 0.58f, 0.775f, 0.605f)
                    )
                )
            ),
            // 3. Chubby Sitting Body
            ColoringRegion(
                id = "body",
                displayName = "Body",
                zOrder = 3,
                samplePoint = 0.360f to 0.68f,
                geometry = RegionGeometry.Oval(
                    left = 0.32f,
                    top = 0.51f,
                    right = 0.68f,
                    bottom = 0.85f
                )
            ),
            // 4. Soft Belly Patch inside Body
            ColoringRegion(
                id = "belly",
                displayName = "Belly",
                zOrder = 4,
                samplePoint = 0.50f to 0.70f,
                geometry = RegionGeometry.Oval(
                    left = 0.40f,
                    top = 0.59f,
                    right = 0.60f,
                    bottom = 0.82f
                )
            ),
            // 5. Left Ear (peeking top-left of mane)
            ColoringRegion(
                id = "ear_left",
                displayName = "Left Ear",
                zOrder = 5,
                samplePoint = 0.285f to 0.138f,
                geometry = RegionGeometry.Circle(
                    cx = 0.295f,
                    cy = 0.148f,
                    radius = 0.072f
                )
            ),
            // 6. Right Ear (peeking top-right of mane)
            ColoringRegion(
                id = "ear_right",
                displayName = "Right Ear",
                zOrder = 6,
                samplePoint = 0.715f to 0.138f,
                geometry = RegionGeometry.Circle(
                    cx = 0.705f,
                    cy = 0.148f,
                    radius = 0.072f
                )
            ),
            // 7. Big Fluffy 12-Scallop Lion Mane
            ColoringRegion(
                id = "mane",
                displayName = "Mane",
                zOrder = 7,
                samplePoint = 0.50f to 0.145f,
                geometry = RegionGeometry.ScallopedCircle(
                    cx = 0.50f,
                    cy = 0.35f,
                    innerRadius = 0.215f,
                    outerRadius = 0.295f,
                    scallops = 12
                )
            ),
            // 8. Rounded Baby Lion Face
            ColoringRegion(
                id = "face",
                displayName = "Face",
                zOrder = 8,
                samplePoint = 0.50f to 0.27f,
                geometry = RegionGeometry.Circle(
                    cx = 0.50f,
                    cy = 0.35f,
                    radius = 0.172f
                )
            ),
            // 9. Left Eye Ring
            ColoringRegion(
                id = "eye_left",
                displayName = "Left Eye",
                zOrder = 9,
                samplePoint = 0.435f to 0.32f,
                geometry = RegionGeometry.Oval(
                    left = 0.405f,
                    top = 0.285f,
                    right = 0.465f,
                    bottom = 0.355f
                )
            ),
            // 10. Right Eye Ring
            ColoringRegion(
                id = "eye_right",
                displayName = "Right Eye",
                zOrder = 10,
                samplePoint = 0.565f to 0.32f,
                geometry = RegionGeometry.Oval(
                    left = 0.535f,
                    top = 0.285f,
                    right = 0.595f,
                    bottom = 0.355f
                )
            ),
            // 11. Cute Lion Muzzle & Chin
            ColoringRegion(
                id = "muzzle",
                displayName = "Muzzle",
                zOrder = 11,
                samplePoint = 0.50f to 0.455f,
                geometry = RegionGeometry.Oval(
                    left = 0.425f,
                    top = 0.378f,
                    right = 0.575f,
                    bottom = 0.482f
                )
            ),
            // 12. Rounded Triangle Nose
            ColoringRegion(
                id = "nose",
                displayName = "Nose",
                zOrder = 12,
                samplePoint = 0.50f to 0.402f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.468f to 0.392f,
                    segments = listOf(
                        CurveSegment.QuadTo(0.50f, 0.378f, 0.532f, 0.392f),
                        CurveSegment.QuadTo(0.534f, 0.414f, 0.50f, 0.428f),
                        CurveSegment.QuadTo(0.466f, 0.414f, 0.468f, 0.392f)
                    )
                )
            ),
            // 13. Left Front Paw
            ColoringRegion(
                id = "paw_left",
                displayName = "Left Paw",
                zOrder = 13,
                samplePoint = 0.36f to 0.84f,
                geometry = RegionGeometry.Oval(
                    left = 0.28f,
                    top = 0.78f,
                    right = 0.445f,
                    bottom = 0.90f
                )
            ),
            // 14. Right Front Paw
            ColoringRegion(
                id = "paw_right",
                displayName = "Right Paw",
                zOrder = 14,
                samplePoint = 0.64f to 0.84f,
                geometry = RegionGeometry.Oval(
                    left = 0.555f,
                    top = 0.78f,
                    right = 0.72f,
                    bottom = 0.90f
                )
            )
        ),
        decorativeOutlines = listOf(
            // Cute Happy Smile under nose
            DecorativeStroke(
                start = 0.50f to 0.428f,
                segments = listOf(CurveSegment.LineTo(0.50f, 0.452f)),
                strokeWidthFraction = 0.008f
            ),
            DecorativeStroke(
                start = 0.462f to 0.448f,
                segments = listOf(CurveSegment.QuadTo(0.482f, 0.465f, 0.50f, 0.452f)),
                strokeWidthFraction = 0.008f
            ),
            DecorativeStroke(
                start = 0.50f to 0.452f,
                segments = listOf(CurveSegment.QuadTo(0.518f, 0.465f, 0.538f, 0.448f)),
                strokeWidthFraction = 0.008f
            ),
            // Whiskers (Left & Right)
            DecorativeStroke(
                start = 0.39f to 0.40f,
                segments = listOf(CurveSegment.QuadTo(0.42f, 0.405f, 0.445f, 0.412f)),
                strokeWidthFraction = 0.006f
            ),
            DecorativeStroke(
                start = 0.385f to 0.432f,
                segments = listOf(CurveSegment.QuadTo(0.415f, 0.430f, 0.445f, 0.428f)),
                strokeWidthFraction = 0.006f
            ),
            DecorativeStroke(
                start = 0.61f to 0.40f,
                segments = listOf(CurveSegment.QuadTo(0.58f, 0.405f, 0.555f, 0.412f)),
                strokeWidthFraction = 0.006f
            ),
            DecorativeStroke(
                start = 0.615f to 0.432f,
                segments = listOf(CurveSegment.QuadTo(0.585f, 0.430f, 0.555f, 0.428f)),
                strokeWidthFraction = 0.006f
            ),
            // Cute Eyebrows
            DecorativeStroke(
                start = 0.41f to 0.268f,
                segments = listOf(CurveSegment.QuadTo(0.435f, 0.252f, 0.462f, 0.265f)),
                strokeWidthFraction = 0.007f
            ),
            DecorativeStroke(
                start = 0.538f to 0.265f,
                segments = listOf(CurveSegment.QuadTo(0.565f, 0.252f, 0.59f, 0.268f)),
                strokeWidthFraction = 0.007f
            ),
            // Inner Ear Curves
            DecorativeStroke(
                start = 0.270f to 0.160f,
                segments = listOf(CurveSegment.QuadTo(0.288f, 0.122f, 0.318f, 0.142f)),
                strokeWidthFraction = 0.007f
            ),
            DecorativeStroke(
                start = 0.730f to 0.160f,
                segments = listOf(CurveSegment.QuadTo(0.712f, 0.122f, 0.682f, 0.142f)),
                strokeWidthFraction = 0.007f
            ),
            // Paw Toe Lines
            DecorativeStroke(
                start = 0.33f to 0.855f,
                segments = listOf(CurveSegment.LineTo(0.33f, 0.892f)),
                strokeWidthFraction = 0.007f
            ),
            DecorativeStroke(
                start = 0.39f to 0.855f,
                segments = listOf(CurveSegment.LineTo(0.39f, 0.892f)),
                strokeWidthFraction = 0.007f
            ),
            DecorativeStroke(
                start = 0.61f to 0.855f,
                segments = listOf(CurveSegment.LineTo(0.61f, 0.892f)),
                strokeWidthFraction = 0.007f
            ),
            DecorativeStroke(
                start = 0.67f to 0.855f,
                segments = listOf(CurveSegment.LineTo(0.67f, 0.892f)),
                strokeWidthFraction = 0.007f
            )
        ),
        fixedAccents = listOf(
            // Expressive dark pupils + crisp white catchlights
            FixedAccentShape(cx = 0.440f, cy = 0.322f, radius = 0.018f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.433f, cy = 0.314f, radius = 0.007f, colorArgb = Color.White.toArgb()),
            FixedAccentShape(cx = 0.560f, cy = 0.322f, radius = 0.018f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.553f, cy = 0.314f, radius = 0.007f, colorArgb = Color.White.toArgb())
        )
    )

    fun findById(id: String?): ColoringIllustration? {
        return if (id == ILLUSTRATION_ID) illustration else null
    }
}

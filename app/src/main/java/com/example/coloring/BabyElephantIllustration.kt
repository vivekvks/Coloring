package com.example.coloring

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * Playable coloring illustration: Baby Elephant ("animals_elephant").
 * Built with 13 enclosed, child-friendly regions (large ears, inner ears, head, eyes,
 * curved trunk, body, front legs, tail, and tail tuft) with clean non-overlapping seams.
 */
object BabyElephantIllustration {

    const val ILLUSTRATION_ID = "animals_elephant"

    val illustration: ColoringIllustration = ColoringIllustration(
        id = ILLUSTRATION_ID,
        title = "Baby Elephant",
        outlineStrokeFraction = 0.011f,
        regions = listOf(
            // 1. Curved Little Tail (starts cleanly at body right hip)
            ColoringRegion(
                id = "tail",
                displayName = "Tail",
                zOrder = 1,
                samplePoint = 0.765f to 0.640f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.680f to 0.685f,
                    segments = listOf(
                        CurveSegment.QuadTo(0.805f, 0.705f, 0.830f, 0.578f),
                        CurveSegment.LineTo(0.790f, 0.568f),
                        CurveSegment.QuadTo(0.765f, 0.645f, 0.688f, 0.630f),
                        CurveSegment.QuadTo(0.685f, 0.658f, 0.680f, 0.685f)
                    )
                )
            ),
            // 2. Fluffy Tail Tuft (sits neatly at tip of tail)
            ColoringRegion(
                id = "tail_tuft",
                displayName = "Tail Tuft",
                zOrder = 2,
                samplePoint = 0.815f to 0.532f,
                geometry = RegionGeometry.Circle(
                    cx = 0.815f,
                    cy = 0.532f,
                    radius = 0.045f
                )
            ),
            // 3. Large Left Floppy Ear (meets head border without crossing into eye or face)
            ColoringRegion(
                id = "ear_left",
                displayName = "Left Ear",
                zOrder = 3,
                samplePoint = 0.145f to 0.340f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.352f to 0.205f,
                    segments = listOf(
                        CurveSegment.CubicTo(0.220f, 0.145f, 0.105f, 0.225f, 0.110f, 0.345f),
                        CurveSegment.CubicTo(0.115f, 0.465f, 0.225f, 0.520f, 0.342f, 0.445f),
                        CurveSegment.CubicTo(0.305f, 0.385f, 0.305f, 0.270f, 0.352f, 0.205f)
                    )
                )
            ),
            // 4. Soft Inner Left Ear (centered strictly inside visible ear)
            ColoringRegion(
                id = "inner_ear_left",
                displayName = "Left Inner Ear",
                zOrder = 4,
                samplePoint = 0.220f to 0.340f,
                geometry = RegionGeometry.Oval(
                    left = 0.155f,
                    top = 0.245f,
                    right = 0.285f,
                    bottom = 0.435f
                )
            ),
            // 5. Large Right Floppy Ear (meets head border without crossing into eye or trunk)
            ColoringRegion(
                id = "ear_right",
                displayName = "Right Ear",
                zOrder = 5,
                samplePoint = 0.855f to 0.340f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.648f to 0.205f,
                    segments = listOf(
                        CurveSegment.CubicTo(0.780f, 0.145f, 0.895f, 0.225f, 0.890f, 0.345f),
                        CurveSegment.CubicTo(0.885f, 0.465f, 0.775f, 0.520f, 0.658f, 0.445f),
                        CurveSegment.CubicTo(0.695f, 0.385f, 0.695f, 0.270f, 0.648f, 0.205f)
                    )
                )
            ),
            // 6. Soft Inner Right Ear (centered strictly inside visible ear)
            ColoringRegion(
                id = "inner_ear_right",
                displayName = "Right Inner Ear",
                zOrder = 6,
                samplePoint = 0.780f to 0.340f,
                geometry = RegionGeometry.Oval(
                    left = 0.715f,
                    top = 0.245f,
                    right = 0.845f,
                    bottom = 0.435f
                )
            ),
            // 7. Chubby Elephant Body (wraps cleanly under head, around trunk curl, and above legs)
            ColoringRegion(
                id = "body",
                displayName = "Body",
                zOrder = 7,
                samplePoint = 0.430f to 0.650f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.345f to 0.452f,
                    segments = listOf(
                        CurveSegment.CubicTo(0.310f, 0.545f, 0.305f, 0.665f, 0.342f, 0.755f),
                        CurveSegment.QuadTo(0.415f, 0.700f, 0.480f, 0.815f),
                        CurveSegment.QuadTo(0.500f, 0.830f, 0.520f, 0.815f),
                        CurveSegment.QuadTo(0.585f, 0.700f, 0.658f, 0.755f),
                        CurveSegment.CubicTo(0.695f, 0.665f, 0.695f, 0.560f, 0.662f, 0.515f),
                        CurveSegment.QuadTo(0.640f, 0.585f, 0.575f, 0.600f),
                        CurveSegment.CubicTo(0.505f, 0.605f, 0.462f, 0.545f, 0.462f, 0.488f),
                        CurveSegment.QuadTo(0.400f, 0.482f, 0.345f, 0.452f)
                    )
                )
            ),
            // 8. Left Front Leg
            ColoringRegion(
                id = "leg_left",
                displayName = "Left Leg",
                zOrder = 8,
                samplePoint = 0.40f to 0.815f,
                geometry = RegionGeometry.Oval(
                    left = 0.32f,
                    top = 0.73f,
                    right = 0.48f,
                    bottom = 0.90f
                )
            ),
            // 9. Right Front Leg
            ColoringRegion(
                id = "leg_right",
                displayName = "Right Leg",
                zOrder = 9,
                samplePoint = 0.60f to 0.815f,
                geometry = RegionGeometry.Oval(
                    left = 0.52f,
                    top = 0.73f,
                    right = 0.68f,
                    bottom = 0.90f
                )
            ),
            // 10. Friendly Rounded Elephant Head (hugs trunk boundary with zero cross-trunk cut)
            ColoringRegion(
                id = "head",
                displayName = "Head",
                zOrder = 10,
                samplePoint = 0.50f to 0.230f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.462f to 0.488f,
                    segments = listOf(
                        CurveSegment.CubicTo(0.355f, 0.485f, 0.305f, 0.405f, 0.305f, 0.320f),
                        CurveSegment.CubicTo(0.305f, 0.215f, 0.390f, 0.145f, 0.500f, 0.145f),
                        CurveSegment.CubicTo(0.610f, 0.145f, 0.695f, 0.215f, 0.695f, 0.320f),
                        CurveSegment.CubicTo(0.695f, 0.405f, 0.645f, 0.485f, 0.542f, 0.488f),
                        CurveSegment.QuadTo(0.535f, 0.435f, 0.540f, 0.355f),
                        CurveSegment.QuadTo(0.500f, 0.342f, 0.460f, 0.355f),
                        CurveSegment.QuadTo(0.458f, 0.435f, 0.462f, 0.488f)
                    )
                )
            ),
            // 11. Left Expressive Eye
            ColoringRegion(
                id = "eye_left",
                displayName = "Left Eye",
                zOrder = 11,
                samplePoint = 0.405f to 0.300f,
                geometry = RegionGeometry.Circle(
                    cx = 0.405f,
                    cy = 0.300f,
                    radius = 0.036f
                )
            ),
            // 12. Right Expressive Eye
            ColoringRegion(
                id = "eye_right",
                displayName = "Right Eye",
                zOrder = 12,
                samplePoint = 0.595f to 0.300f,
                geometry = RegionGeometry.Circle(
                    cx = 0.595f,
                    cy = 0.300f,
                    radius = 0.036f
                )
            ),
            // 13. Playful Curved Elephant Trunk (clean unobstructed silhouette)
            ColoringRegion(
                id = "trunk",
                displayName = "Curved Trunk",
                zOrder = 13,
                samplePoint = 0.500f to 0.430f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.460f to 0.355f,
                    segments = listOf(
                        CurveSegment.CubicTo(0.455f, 0.520f, 0.520f, 0.620f, 0.625f, 0.590f),
                        CurveSegment.QuadTo(0.665f, 0.575f, 0.665f, 0.530f),
                        CurveSegment.QuadTo(0.665f, 0.490f, 0.625f, 0.495f),
                        CurveSegment.QuadTo(0.598f, 0.500f, 0.602f, 0.532f),
                        CurveSegment.CubicTo(0.572f, 0.555f, 0.532f, 0.495f, 0.540f, 0.355f),
                        CurveSegment.QuadTo(0.500f, 0.342f, 0.460f, 0.355f)
                    )
                )
            )
        ),
        decorativeOutlines = listOf(
            // Cute Happy Eyebrows
            DecorativeStroke(
                start = 0.372f to 0.248f,
                segments = listOf(CurveSegment.QuadTo(0.405f, 0.232f, 0.438f, 0.248f)),
                strokeWidthFraction = 0.007f
            ),
            DecorativeStroke(
                start = 0.562f to 0.248f,
                segments = listOf(CurveSegment.QuadTo(0.595f, 0.232f, 0.628f, 0.248f)),
                strokeWidthFraction = 0.007f
            ),
            // Friendly Smile Curve Peeking Left of Trunk
            DecorativeStroke(
                start = 0.382f to 0.412f,
                segments = listOf(CurveSegment.QuadTo(0.418f, 0.442f, 0.454f, 0.428f)),
                strokeWidthFraction = 0.007f
            ),
            // Subtle Trunk Crease Curves
            DecorativeStroke(
                start = 0.476f to 0.418f,
                segments = listOf(CurveSegment.QuadTo(0.500f, 0.426f, 0.522f, 0.418f)),
                strokeWidthFraction = 0.006f
            ),
            DecorativeStroke(
                start = 0.484f to 0.468f,
                segments = listOf(CurveSegment.QuadTo(0.510f, 0.478f, 0.534f, 0.465f)),
                strokeWidthFraction = 0.006f
            ),
            // Little Toe Lines on Front Legs
            DecorativeStroke(
                start = 0.370f to 0.858f,
                segments = listOf(CurveSegment.LineTo(0.370f, 0.888f)),
                strokeWidthFraction = 0.007f
            ),
            DecorativeStroke(
                start = 0.430f to 0.858f,
                segments = listOf(CurveSegment.LineTo(0.430f, 0.888f)),
                strokeWidthFraction = 0.007f
            ),
            DecorativeStroke(
                start = 0.570f to 0.858f,
                segments = listOf(CurveSegment.LineTo(0.570f, 0.888f)),
                strokeWidthFraction = 0.007f
            ),
            DecorativeStroke(
                start = 0.630f to 0.858f,
                segments = listOf(CurveSegment.LineTo(0.630f, 0.888f)),
                strokeWidthFraction = 0.007f
            )
        ),
        fixedAccents = listOf(
            // Expressive dark pupils + crisp white catchlights
            FixedAccentShape(cx = 0.410f, cy = 0.302f, radius = 0.018f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.403f, cy = 0.294f, radius = 0.007f, colorArgb = Color.White.toArgb()),
            FixedAccentShape(cx = 0.590f, cy = 0.302f, radius = 0.018f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.583f, cy = 0.294f, radius = 0.007f, colorArgb = Color.White.toArgb())
        )
    )
}

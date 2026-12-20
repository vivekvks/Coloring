package com.example.coloring

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * Playable coloring illustrations for Ocean World pages:
 * - Bubbly Baby Whale ("ocean_whale")
 * - Reef Sea Turtle ("ocean_turtle")
 * - Coral Starfish ("ocean_starfish")
 * - Giggling Octopus ("ocean_octopus")
 */
object BubblyWhaleIllustration {

    const val ILLUSTRATION_ID = "ocean_whale"

    val illustration: ColoringIllustration = ColoringIllustration(
        id = ILLUSTRATION_ID,
        title = "Bubbly Baby Whale",
        outlineStrokeFraction = 0.011f,
        regions = listOf(
            ColoringRegion(
                id = "spout_left",
                displayName = "Left Water Spout",
                zOrder = 1,
                samplePoint = 0.355f to 0.180f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.445f to 0.285f,
                    segments = listOf(
                        CurveSegment.CubicTo(0.415f, 0.125f, 0.295f, 0.085f, 0.285f, 0.175f),
                        CurveSegment.CubicTo(0.290f, 0.255f, 0.395f, 0.235f, 0.445f, 0.285f)
                    )
                )
            ),
            ColoringRegion(
                id = "spout_right",
                displayName = "Right Water Spout",
                zOrder = 1,
                samplePoint = 0.585f to 0.180f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.495f to 0.285f,
                    segments = listOf(
                        CurveSegment.CubicTo(0.525f, 0.125f, 0.645f, 0.085f, 0.655f, 0.175f),
                        CurveSegment.CubicTo(0.650f, 0.255f, 0.545f, 0.235f, 0.495f, 0.285f)
                    )
                )
            ),
            ColoringRegion(
                id = "bubble_1",
                displayName = "Bubble One",
                zOrder = 1,
                samplePoint = 0.175f to 0.235f,
                geometry = RegionGeometry.Circle(0.175f, 0.235f, 0.048f)
            ),
            ColoringRegion(
                id = "bubble_2",
                displayName = "Bubble Two",
                zOrder = 1,
                samplePoint = 0.815f to 0.255f,
                geometry = RegionGeometry.Circle(0.815f, 0.255f, 0.042f)
            ),
            ColoringRegion(
                id = "tail_fluke",
                displayName = "Tail Fluke",
                zOrder = 2,
                samplePoint = 0.835f to 0.525f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.695f to 0.530f,
                    segments = listOf(
                        CurveSegment.CubicTo(0.790f, 0.505f, 0.855f, 0.395f, 0.905f, 0.425f),
                        CurveSegment.QuadTo(0.865f, 0.525f, 0.905f, 0.625f),
                        CurveSegment.CubicTo(0.855f, 0.655f, 0.785f, 0.575f, 0.695f, 0.595f)
                    )
                )
            ),
            ColoringRegion(
                id = "body",
                displayName = "Whale Body",
                zOrder = 3,
                samplePoint = 0.490f to 0.390f,
                geometry = RegionGeometry.Oval(0.135f, 0.285f, 0.755f, 0.755f)
            ),
            ColoringRegion(
                id = "belly",
                displayName = "Belly",
                zOrder = 4,
                samplePoint = 0.365f to 0.675f,
                geometry = RegionGeometry.Oval(0.175f, 0.585f, 0.635f, 0.748f)
            ),
            ColoringRegion(
                id = "fin_front",
                displayName = "Side Fin",
                zOrder = 5,
                samplePoint = 0.535f to 0.745f,
                geometry = RegionGeometry.Oval(0.455f, 0.675f, 0.615f, 0.815f)
            ),
            ColoringRegion(
                id = "eye_left",
                displayName = "Left Eye",
                zOrder = 6,
                samplePoint = 0.255f to 0.465f,
                geometry = RegionGeometry.Circle(0.255f, 0.465f, 0.038f)
            ),
            ColoringRegion(
                id = "eye_right",
                displayName = "Right Eye",
                zOrder = 6,
                samplePoint = 0.385f to 0.465f,
                geometry = RegionGeometry.Circle(0.385f, 0.465f, 0.036f)
            )
        ),
        decorativeOutlines = listOf(
            DecorativeStroke(
                start = 0.230f to 0.560f,
                segments = listOf(CurveSegment.QuadTo(0.315f, 0.605f, 0.400f, 0.565f)),
                strokeWidthFraction = 0.008f
            ),
            DecorativeStroke(
                start = 0.280f to 0.650f,
                segments = listOf(CurveSegment.LineTo(0.280f, 0.720f)),
                strokeWidthFraction = 0.006f
            ),
            DecorativeStroke(
                start = 0.355f to 0.650f,
                segments = listOf(CurveSegment.LineTo(0.355f, 0.730f)),
                strokeWidthFraction = 0.006f
            )
        ),
        fixedAccents = listOf(
            FixedAccentShape(cx = 0.260f, cy = 0.466f, radius = 0.019f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.253f, cy = 0.458f, radius = 0.007f, colorArgb = Color.White.toArgb()),
            FixedAccentShape(cx = 0.390f, cy = 0.466f, radius = 0.018f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.383f, cy = 0.458f, radius = 0.007f, colorArgb = Color.White.toArgb())
        )
    )
}

object ReefTurtleIllustration {

    const val ILLUSTRATION_ID = "ocean_turtle"

    val illustration: ColoringIllustration = ColoringIllustration(
        id = ILLUSTRATION_ID,
        title = "Reef Sea Turtle",
        outlineStrokeFraction = 0.011f,
        regions = listOf(
            ColoringRegion(
                id = "flipper_top_left",
                displayName = "Top Left Flipper",
                zOrder = 1,
                samplePoint = 0.215f to 0.375f,
                geometry = RegionGeometry.Oval(0.125f, 0.295f, 0.365f, 0.455f)
            ),
            ColoringRegion(
                id = "flipper_top_right",
                displayName = "Top Right Flipper",
                zOrder = 1,
                samplePoint = 0.785f to 0.375f,
                geometry = RegionGeometry.Oval(0.635f, 0.295f, 0.875f, 0.455f)
            ),
            ColoringRegion(
                id = "flipper_bottom_left",
                displayName = "Bottom Left Flipper",
                zOrder = 1,
                samplePoint = 0.265f to 0.765f,
                geometry = RegionGeometry.Oval(0.180f, 0.680f, 0.375f, 0.845f)
            ),
            ColoringRegion(
                id = "flipper_bottom_right",
                displayName = "Bottom Right Flipper",
                zOrder = 1,
                samplePoint = 0.735f to 0.765f,
                geometry = RegionGeometry.Oval(0.625f, 0.680f, 0.820f, 0.845f)
            ),
            ColoringRegion(
                id = "tail",
                displayName = "Tail",
                zOrder = 1,
                samplePoint = 0.500f to 0.845f,
                geometry = RegionGeometry.Polygon(
                    listOf(0.455f to 0.780f, 0.500f to 0.905f, 0.545f to 0.780f)
                )
            ),
            ColoringRegion(
                id = "head",
                displayName = "Head",
                zOrder = 2,
                samplePoint = 0.500f to 0.240f,
                geometry = RegionGeometry.Circle(0.500f, 0.220f, 0.132f)
            ),
            ColoringRegion(
                id = "shell",
                displayName = "Shell",
                zOrder = 3,
                samplePoint = 0.320f to 0.555f,
                geometry = RegionGeometry.Oval(0.250f, 0.305f, 0.750f, 0.810f)
            ),
            ColoringRegion(
                id = "shell_center",
                displayName = "Center Scute",
                zOrder = 4,
                samplePoint = 0.500f to 0.555f,
                geometry = RegionGeometry.Polygon(
                    listOf(
                        0.500f to 0.435f,
                        0.595f to 0.495f,
                        0.595f to 0.615f,
                        0.500f to 0.675f,
                        0.405f to 0.615f,
                        0.405f to 0.495f
                    )
                )
            ),
            ColoringRegion(
                id = "shell_top",
                displayName = "Top Scute",
                zOrder = 4,
                samplePoint = 0.500f to 0.378f,
                geometry = RegionGeometry.Oval(0.415f, 0.338f, 0.585f, 0.418f)
            ),
            ColoringRegion(
                id = "shell_bottom",
                displayName = "Bottom Scute",
                zOrder = 4,
                samplePoint = 0.500f to 0.735f,
                geometry = RegionGeometry.Oval(0.415f, 0.695f, 0.585f, 0.775f)
            ),
            ColoringRegion(
                id = "eye_left",
                displayName = "Left Eye",
                zOrder = 5,
                samplePoint = 0.435f to 0.180f,
                geometry = RegionGeometry.Circle(0.435f, 0.180f, 0.035f)
            ),
            ColoringRegion(
                id = "eye_right",
                displayName = "Right Eye",
                zOrder = 5,
                samplePoint = 0.565f to 0.180f,
                geometry = RegionGeometry.Circle(0.565f, 0.180f, 0.035f)
            )
        ),
        decorativeOutlines = listOf(
            DecorativeStroke(
                start = 0.455f to 0.245f,
                segments = listOf(CurveSegment.QuadTo(0.500f, 0.275f, 0.545f, 0.245f)),
                strokeWidthFraction = 0.008f
            )
        ),
        fixedAccents = listOf(
            FixedAccentShape(cx = 0.440f, cy = 0.181f, radius = 0.017f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.433f, cy = 0.173f, radius = 0.006f, colorArgb = Color.White.toArgb()),
            FixedAccentShape(cx = 0.560f, cy = 0.181f, radius = 0.017f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.553f, cy = 0.173f, radius = 0.006f, colorArgb = Color.White.toArgb())
        )
    )
}

object CoralStarfishIllustration {

    const val ILLUSTRATION_ID = "ocean_starfish"

    val illustration: ColoringIllustration = ColoringIllustration(
        id = ILLUSTRATION_ID,
        title = "Coral Starfish",
        outlineStrokeFraction = 0.011f,
        regions = listOf(
            ColoringRegion(
                id = "bubble_1",
                displayName = "Top Left Bubble",
                zOrder = 1,
                samplePoint = 0.175f to 0.205f,
                geometry = RegionGeometry.Circle(0.175f, 0.205f, 0.052f)
            ),
            ColoringRegion(
                id = "bubble_2",
                displayName = "Top Right Bubble",
                zOrder = 1,
                samplePoint = 0.825f to 0.220f,
                geometry = RegionGeometry.Circle(0.825f, 0.220f, 0.044f)
            ),
            ColoringRegion(
                id = "bubble_3",
                displayName = "Lower Bubble",
                zOrder = 1,
                samplePoint = 0.840f to 0.785f,
                geometry = RegionGeometry.Circle(0.840f, 0.785f, 0.038f)
            ),
            ColoringRegion(
                id = "star_body",
                displayName = "Starfish Body",
                zOrder = 2,
                samplePoint = 0.500f to 0.255f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.500f to 0.135f,
                    segments = listOf(
                        CurveSegment.QuadTo(0.575f, 0.255f, 0.610f, 0.375f),
                        CurveSegment.QuadTo(0.755f, 0.380f, 0.875f, 0.415f),
                        CurveSegment.QuadTo(0.795f, 0.525f, 0.680f, 0.600f),
                        CurveSegment.QuadTo(0.725f, 0.745f, 0.740f, 0.865f),
                        CurveSegment.QuadTo(0.610f, 0.805f, 0.500f, 0.715f),
                        CurveSegment.QuadTo(0.390f, 0.805f, 0.260f, 0.865f),
                        CurveSegment.QuadTo(0.275f, 0.745f, 0.320f, 0.600f),
                        CurveSegment.QuadTo(0.205f, 0.525f, 0.125f, 0.415f),
                        CurveSegment.QuadTo(0.245f, 0.380f, 0.390f, 0.375f),
                        CurveSegment.QuadTo(0.425f, 0.255f, 0.500f, 0.135f)
                    )
                )
            ),
            ColoringRegion(
                id = "spot_left",
                displayName = "Left Arm Spot",
                zOrder = 3,
                samplePoint = 0.265f to 0.455f,
                geometry = RegionGeometry.Circle(0.265f, 0.455f, 0.036f)
            ),
            ColoringRegion(
                id = "spot_right",
                displayName = "Right Arm Spot",
                zOrder = 3,
                samplePoint = 0.735f to 0.455f,
                geometry = RegionGeometry.Circle(0.735f, 0.455f, 0.036f)
            ),
            ColoringRegion(
                id = "belly_patch",
                displayName = "Belly Patch",
                zOrder = 3,
                samplePoint = 0.500f to 0.630f,
                geometry = RegionGeometry.Oval(0.415f, 0.580f, 0.585f, 0.680f)
            ),
            ColoringRegion(
                id = "eye_left",
                displayName = "Left Eye",
                zOrder = 4,
                samplePoint = 0.425f to 0.460f,
                geometry = RegionGeometry.Circle(0.425f, 0.460f, 0.038f)
            ),
            ColoringRegion(
                id = "eye_right",
                displayName = "Right Eye",
                zOrder = 4,
                samplePoint = 0.575f to 0.460f,
                geometry = RegionGeometry.Circle(0.575f, 0.460f, 0.038f)
            )
        ),
        decorativeOutlines = listOf(
            DecorativeStroke(
                start = 0.445f to 0.525f,
                segments = listOf(CurveSegment.QuadTo(0.500f, 0.562f, 0.555f, 0.525f)),
                strokeWidthFraction = 0.008f
            )
        ),
        fixedAccents = listOf(
            FixedAccentShape(cx = 0.430f, cy = 0.461f, radius = 0.019f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.423f, cy = 0.453f, radius = 0.007f, colorArgb = Color.White.toArgb()),
            FixedAccentShape(cx = 0.570f, cy = 0.461f, radius = 0.019f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.563f, cy = 0.453f, radius = 0.007f, colorArgb = Color.White.toArgb())
        )
    )
}

object GigglingOctopusIllustration {

    const val ILLUSTRATION_ID = "ocean_octopus"

    val illustration: ColoringIllustration = ColoringIllustration(
        id = ILLUSTRATION_ID,
        title = "Giggling Octopus",
        outlineStrokeFraction = 0.011f,
        regions = listOf(
            ColoringRegion(
                id = "tentacle_1",
                displayName = "First Tentacle",
                zOrder = 1,
                samplePoint = 0.175f to 0.725f,
                geometry = RegionGeometry.Oval(0.110f, 0.565f, 0.240f, 0.855f)
            ),
            ColoringRegion(
                id = "tentacle_2",
                displayName = "Second Tentacle",
                zOrder = 1,
                samplePoint = 0.340f to 0.745f,
                geometry = RegionGeometry.Oval(0.275f, 0.585f, 0.405f, 0.875f)
            ),
            ColoringRegion(
                id = "tentacle_3",
                displayName = "Middle Tentacle",
                zOrder = 1,
                samplePoint = 0.500f to 0.755f,
                geometry = RegionGeometry.Oval(0.435f, 0.595f, 0.565f, 0.885f)
            ),
            ColoringRegion(
                id = "tentacle_4",
                displayName = "Fourth Tentacle",
                zOrder = 1,
                samplePoint = 0.660f to 0.745f,
                geometry = RegionGeometry.Oval(0.595f, 0.585f, 0.725f, 0.875f)
            ),
            ColoringRegion(
                id = "tentacle_5",
                displayName = "Fifth Tentacle",
                zOrder = 1,
                samplePoint = 0.825f to 0.725f,
                geometry = RegionGeometry.Oval(0.760f, 0.565f, 0.890f, 0.855f)
            ),
            ColoringRegion(
                id = "head",
                displayName = "Octopus Head",
                zOrder = 2,
                samplePoint = 0.500f to 0.345f,
                geometry = RegionGeometry.Oval(0.210f, 0.135f, 0.790f, 0.635f)
            ),
            ColoringRegion(
                id = "spot_left",
                displayName = "Left Spot",
                zOrder = 3,
                samplePoint = 0.320f to 0.255f,
                geometry = RegionGeometry.Circle(0.320f, 0.255f, 0.038f)
            ),
            ColoringRegion(
                id = "spot_top",
                displayName = "Top Spot",
                zOrder = 3,
                samplePoint = 0.500f to 0.205f,
                geometry = RegionGeometry.Circle(0.500f, 0.205f, 0.034f)
            ),
            ColoringRegion(
                id = "spot_right",
                displayName = "Right Spot",
                zOrder = 3,
                samplePoint = 0.680f to 0.255f,
                geometry = RegionGeometry.Circle(0.680f, 0.255f, 0.038f)
            ),
            ColoringRegion(
                id = "eye_left",
                displayName = "Left Eye",
                zOrder = 4,
                samplePoint = 0.395f to 0.395f,
                geometry = RegionGeometry.Circle(0.395f, 0.395f, 0.042f)
            ),
            ColoringRegion(
                id = "eye_right",
                displayName = "Right Eye",
                zOrder = 4,
                samplePoint = 0.605f to 0.395f,
                geometry = RegionGeometry.Circle(0.605f, 0.395f, 0.042f)
            )
        ),
        decorativeOutlines = listOf(
            DecorativeStroke(
                start = 0.435f to 0.485f,
                segments = listOf(CurveSegment.QuadTo(0.500f, 0.535f, 0.565f, 0.485f)),
                strokeWidthFraction = 0.008f
            )
        ),
        fixedAccents = listOf(
            FixedAccentShape(cx = 0.400f, cy = 0.396f, radius = 0.020f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.392f, cy = 0.388f, radius = 0.008f, colorArgb = Color.White.toArgb()),
            FixedAccentShape(cx = 0.600f, cy = 0.396f, radius = 0.020f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.592f, cy = 0.388f, radius = 0.008f, colorArgb = Color.White.toArgb())
        )
    )
}

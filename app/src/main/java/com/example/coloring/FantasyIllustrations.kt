package com.example.coloring

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * Playable coloring illustrations for Fantasy World pages:
 * - Starlight Unicorn ("fantasy_unicorn")
 * - Rainbow Cloud Castle ("fantasy_castle")
 * - Sweet Baby Dragon ("fantasy_dragon")
 * - Fairy Toadstool ("fantasy_mushroom")
 */
object StarlightUnicornIllustration {

    const val ILLUSTRATION_ID = "fantasy_unicorn"

    val illustration: ColoringIllustration = ColoringIllustration(
        id = ILLUSTRATION_ID,
        title = "Starlight Unicorn",
        outlineStrokeFraction = 0.011f,
        regions = listOf(
            ColoringRegion(
                id = "tail",
                displayName = "Flowing Tail",
                zOrder = 1,
                samplePoint = 0.215f to 0.665f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.335f to 0.625f,
                    segments = listOf(
                        CurveSegment.CubicTo(0.205f, 0.515f, 0.115f, 0.610f, 0.135f, 0.720f),
                        CurveSegment.CubicTo(0.155f, 0.795f, 0.260f, 0.795f, 0.335f, 0.745f)
                    )
                )
            ),
            ColoringRegion(
                id = "ear_left",
                displayName = "Left Ear",
                zOrder = 2,
                samplePoint = 0.345f to 0.175f,
                geometry = RegionGeometry.Polygon(
                    listOf(0.325f to 0.275f, 0.295f to 0.115f, 0.415f to 0.210f)
                )
            ),
            ColoringRegion(
                id = "ear_right",
                displayName = "Right Ear",
                zOrder = 2,
                samplePoint = 0.655f to 0.175f,
                geometry = RegionGeometry.Polygon(
                    listOf(0.675f to 0.275f, 0.705f to 0.115f, 0.585f to 0.210f)
                )
            ),
            ColoringRegion(
                id = "horn",
                displayName = "Magic Horn",
                zOrder = 3,
                samplePoint = 0.500f to 0.130f,
                geometry = RegionGeometry.Polygon(
                    listOf(0.455f to 0.215f, 0.500f to 0.065f, 0.545f to 0.215f)
                )
            ),
            ColoringRegion(
                id = "body",
                displayName = "Body",
                zOrder = 4,
                samplePoint = 0.365f to 0.665f,
                geometry = RegionGeometry.Oval(0.315f, 0.485f, 0.685f, 0.840f)
            ),
            ColoringRegion(
                id = "belly",
                displayName = "Belly",
                zOrder = 5,
                samplePoint = 0.500f to 0.675f,
                geometry = RegionGeometry.Oval(0.405f, 0.565f, 0.595f, 0.790f)
            ),
            ColoringRegion(
                id = "hoof_left",
                displayName = "Left Hoof",
                zOrder = 6,
                samplePoint = 0.365f to 0.835f,
                geometry = RegionGeometry.Oval(0.285f, 0.780f, 0.445f, 0.890f)
            ),
            ColoringRegion(
                id = "hoof_right",
                displayName = "Right Hoof",
                zOrder = 6,
                samplePoint = 0.635f to 0.835f,
                geometry = RegionGeometry.Oval(0.555f, 0.780f, 0.715f, 0.890f)
            ),
            ColoringRegion(
                id = "head",
                displayName = "Head",
                zOrder = 7,
                samplePoint = 0.365f to 0.340f,
                geometry = RegionGeometry.Oval(0.310f, 0.195f, 0.690f, 0.525f)
            ),
            ColoringRegion(
                id = "mane_tuft",
                displayName = "Rainbow Mane",
                zOrder = 8,
                samplePoint = 0.500f to 0.228f,
                geometry = RegionGeometry.Oval(0.415f, 0.185f, 0.585f, 0.275f)
            ),
            ColoringRegion(
                id = "muzzle",
                displayName = "Muzzle",
                zOrder = 9,
                samplePoint = 0.500f to 0.455f,
                geometry = RegionGeometry.Oval(0.395f, 0.395f, 0.605f, 0.518f)
            ),
            ColoringRegion(
                id = "eye_left",
                displayName = "Left Eye",
                zOrder = 10,
                samplePoint = 0.415f to 0.330f,
                geometry = RegionGeometry.Circle(0.415f, 0.330f, 0.038f)
            ),
            ColoringRegion(
                id = "eye_right",
                displayName = "Right Eye",
                zOrder = 10,
                samplePoint = 0.585f to 0.330f,
                geometry = RegionGeometry.Circle(0.585f, 0.330f, 0.038f)
            )
        ),
        decorativeOutlines = listOf(
            DecorativeStroke(
                start = 0.460f to 0.460f,
                segments = listOf(CurveSegment.QuadTo(0.500f, 0.492f, 0.540f, 0.460f)),
                strokeWidthFraction = 0.008f
            ),
            DecorativeStroke(
                start = 0.470f to 0.175f,
                segments = listOf(CurveSegment.LineTo(0.530f, 0.175f)),
                strokeWidthFraction = 0.006f
            ),
            DecorativeStroke(
                start = 0.480f to 0.135f,
                segments = listOf(CurveSegment.LineTo(0.520f, 0.135f)),
                strokeWidthFraction = 0.006f
            )
        ),
        fixedAccents = listOf(
            FixedAccentShape(cx = 0.420f, cy = 0.332f, radius = 0.018f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.413f, cy = 0.324f, radius = 0.007f, colorArgb = Color.White.toArgb()),
            FixedAccentShape(cx = 0.580f, cy = 0.332f, radius = 0.018f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.573f, cy = 0.324f, radius = 0.007f, colorArgb = Color.White.toArgb())
        )
    )
}

object RainbowCastleIllustration {

    const val ILLUSTRATION_ID = "fantasy_castle"

    val illustration: ColoringIllustration = ColoringIllustration(
        id = ILLUSTRATION_ID,
        title = "Rainbow Cloud Castle",
        outlineStrokeFraction = 0.011f,
        regions = listOf(
            // Continuous rainbow bands cleanly above castle center roof apex
            ColoringRegion(
                id = "rainbow_outer",
                displayName = "Outer Rainbow",
                zOrder = 1,
                samplePoint = 0.500f to 0.125f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.120f to 0.320f,
                    segments = listOf(
                        CurveSegment.QuadTo(0.500f, -0.140f, 0.880f, 0.320f),
                        CurveSegment.LineTo(0.815f, 0.345f),
                        CurveSegment.QuadTo(0.500f, -0.025f, 0.185f, 0.345f)
                    )
                )
            ),
            ColoringRegion(
                id = "rainbow_inner",
                displayName = "Inner Rainbow",
                zOrder = 1,
                samplePoint = 0.500f to 0.195f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.185f to 0.345f,
                    segments = listOf(
                        CurveSegment.QuadTo(0.500f, -0.025f, 0.815f, 0.345f),
                        CurveSegment.LineTo(0.750f, 0.370f),
                        CurveSegment.QuadTo(0.500f, 0.090f, 0.250f, 0.370f)
                    )
                )
            ),
            ColoringRegion(
                id = "tower_left",
                displayName = "Left Tower",
                zOrder = 2,
                samplePoint = 0.295f to 0.655f,
                geometry = RegionGeometry.Polygon(
                    listOf(0.220f to 0.455f, 0.370f to 0.455f, 0.370f to 0.775f, 0.220f to 0.775f)
                )
            ),
            ColoringRegion(
                id = "tower_right",
                displayName = "Right Tower",
                zOrder = 2,
                samplePoint = 0.705f to 0.655f,
                geometry = RegionGeometry.Polygon(
                    listOf(0.630f to 0.455f, 0.780f to 0.455f, 0.780f to 0.775f, 0.630f to 0.775f)
                )
            ),
            ColoringRegion(
                id = "keep_center",
                displayName = "Center Keep",
                zOrder = 2,
                samplePoint = 0.500f to 0.480f,
                geometry = RegionGeometry.Polygon(
                    listOf(0.370f to 0.395f, 0.630f to 0.395f, 0.630f to 0.775f, 0.370f to 0.775f)
                )
            ),
            ColoringRegion(
                id = "roof_left",
                displayName = "Left Spire",
                zOrder = 3,
                samplePoint = 0.295f to 0.395f,
                geometry = RegionGeometry.Polygon(
                    listOf(0.200f to 0.455f, 0.295f to 0.295f, 0.390f to 0.455f)
                )
            ),
            ColoringRegion(
                id = "roof_right",
                displayName = "Right Spire",
                zOrder = 3,
                samplePoint = 0.705f to 0.395f,
                geometry = RegionGeometry.Polygon(
                    listOf(0.610f to 0.455f, 0.705f to 0.295f, 0.800f to 0.455f)
                )
            ),
            ColoringRegion(
                id = "roof_center",
                displayName = "Center Spire",
                zOrder = 3,
                samplePoint = 0.500f to 0.345f,
                geometry = RegionGeometry.Polygon(
                    listOf(0.355f to 0.395f, 0.500f to 0.255f, 0.645f to 0.395f)
                )
            ),
            ColoringRegion(
                id = "window_left",
                displayName = "Left Window",
                zOrder = 4,
                samplePoint = 0.295f to 0.555f,
                geometry = RegionGeometry.Circle(0.295f, 0.555f, 0.036f)
            ),
            ColoringRegion(
                id = "window_right",
                displayName = "Right Window",
                zOrder = 4,
                samplePoint = 0.705f to 0.555f,
                geometry = RegionGeometry.Circle(0.705f, 0.555f, 0.036f)
            ),
            ColoringRegion(
                id = "door",
                displayName = "Castle Door",
                zOrder = 4,
                samplePoint = 0.500f to 0.670f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.430f to 0.775f,
                    segments = listOf(
                        CurveSegment.LineTo(0.430f, 0.630f),
                        CurveSegment.QuadTo(0.500f, 0.540f, 0.570f, 0.630f),
                        CurveSegment.LineTo(0.570f, 0.775f)
                    )
                )
            ),
            ColoringRegion(
                id = "cloud_base",
                displayName = "Fluffy Cloud",
                zOrder = 5,
                samplePoint = 0.500f to 0.820f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.145f to 0.875f,
                    segments = listOf(
                        CurveSegment.CubicTo(0.115f, 0.765f, 0.235f, 0.725f, 0.335f, 0.765f),
                        CurveSegment.QuadTo(0.500f, 0.715f, 0.665f, 0.765f),
                        CurveSegment.CubicTo(0.765f, 0.725f, 0.885f, 0.765f, 0.855f, 0.875f),
                        CurveSegment.QuadTo(0.500f, 0.905f, 0.145f, 0.875f)
                    )
                )
            )
        ),
        decorativeOutlines = listOf(
            DecorativeStroke(
                start = 0.500f to 0.610f,
                segments = listOf(CurveSegment.LineTo(0.500f, 0.755f)),
                strokeWidthFraction = 0.006f
            ),
            DecorativeStroke(
                start = 0.500f to 0.255f,
                segments = listOf(CurveSegment.LineTo(0.500f, 0.238f)),
                strokeWidthFraction = 0.006f
            )
        )
    )
}

object SweetDragonIllustration {

    const val ILLUSTRATION_ID = "fantasy_dragon"

    val illustration: ColoringIllustration = ColoringIllustration(
        id = ILLUSTRATION_ID,
        title = "Sweet Baby Dragon",
        outlineStrokeFraction = 0.011f,
        regions = listOf(
            ColoringRegion(
                id = "wing_left",
                displayName = "Left Wing",
                zOrder = 1,
                samplePoint = 0.215f to 0.450f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.355f to 0.520f,
                    segments = listOf(
                        CurveSegment.QuadTo(0.115f, 0.245f, 0.110f, 0.465f),
                        CurveSegment.QuadTo(0.145f, 0.605f, 0.345f, 0.615f)
                    )
                )
            ),
            ColoringRegion(
                id = "wing_right",
                displayName = "Right Wing",
                zOrder = 1,
                samplePoint = 0.785f to 0.450f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.645f to 0.520f,
                    segments = listOf(
                        CurveSegment.QuadTo(0.885f, 0.245f, 0.890f, 0.465f),
                        CurveSegment.QuadTo(0.855f, 0.605f, 0.655f, 0.615f)
                    )
                )
            ),
            ColoringRegion(
                id = "tail",
                displayName = "Tail",
                zOrder = 1,
                samplePoint = 0.775f to 0.695f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.645f to 0.755f,
                    segments = listOf(
                        CurveSegment.QuadTo(0.855f, 0.785f, 0.885f, 0.595f),
                        CurveSegment.QuadTo(0.795f, 0.635f, 0.645f, 0.670f)
                    )
                )
            ),
            ColoringRegion(
                id = "horn_left",
                displayName = "Left Horn",
                zOrder = 2,
                samplePoint = 0.345f to 0.175f,
                geometry = RegionGeometry.Polygon(
                    listOf(0.325f to 0.245f, 0.305f to 0.110f, 0.415f to 0.195f)
                )
            ),
            ColoringRegion(
                id = "horn_right",
                displayName = "Right Horn",
                zOrder = 2,
                samplePoint = 0.655f to 0.175f,
                geometry = RegionGeometry.Polygon(
                    listOf(0.675f to 0.245f, 0.695f to 0.110f, 0.585f to 0.195f)
                )
            ),
            ColoringRegion(
                id = "body",
                displayName = "Body",
                zOrder = 3,
                samplePoint = 0.365f to 0.665f,
                geometry = RegionGeometry.Oval(0.310f, 0.485f, 0.690f, 0.840f)
            ),
            ColoringRegion(
                id = "belly",
                displayName = "Belly",
                zOrder = 4,
                samplePoint = 0.500f to 0.675f,
                geometry = RegionGeometry.Oval(0.400f, 0.560f, 0.600f, 0.800f)
            ),
            ColoringRegion(
                id = "foot_left",
                displayName = "Left Foot",
                zOrder = 5,
                samplePoint = 0.365f to 0.835f,
                geometry = RegionGeometry.Oval(0.280f, 0.780f, 0.445f, 0.890f)
            ),
            ColoringRegion(
                id = "foot_right",
                displayName = "Right Foot",
                zOrder = 5,
                samplePoint = 0.635f to 0.835f,
                geometry = RegionGeometry.Oval(0.555f, 0.780f, 0.720f, 0.890f)
            ),
            ColoringRegion(
                id = "crest",
                displayName = "Head Crest",
                zOrder = 5,
                samplePoint = 0.500f to 0.135f,
                geometry = RegionGeometry.Polygon(
                    listOf(0.460f to 0.195f, 0.500f to 0.085f, 0.540f to 0.195f)
                )
            ),
            ColoringRegion(
                id = "head",
                displayName = "Head",
                zOrder = 6,
                samplePoint = 0.500f to 0.255f,
                geometry = RegionGeometry.Oval(0.300f, 0.175f, 0.700f, 0.520f)
            ),
            ColoringRegion(
                id = "snout",
                displayName = "Snout",
                zOrder = 7,
                samplePoint = 0.500f to 0.440f,
                geometry = RegionGeometry.Oval(0.385f, 0.375f, 0.615f, 0.500f)
            ),
            ColoringRegion(
                id = "eye_left",
                displayName = "Left Eye",
                zOrder = 8,
                samplePoint = 0.415f to 0.305f,
                geometry = RegionGeometry.Circle(0.415f, 0.305f, 0.038f)
            ),
            ColoringRegion(
                id = "eye_right",
                displayName = "Right Eye",
                zOrder = 8,
                samplePoint = 0.585f to 0.305f,
                geometry = RegionGeometry.Circle(0.585f, 0.305f, 0.038f)
            )
        ),
        decorativeOutlines = listOf(
            DecorativeStroke(
                start = 0.455f to 0.445f,
                segments = listOf(CurveSegment.QuadTo(0.500f, 0.478f, 0.545f, 0.445f)),
                strokeWidthFraction = 0.008f
            ),
            DecorativeStroke(
                start = 0.450f to 0.640f,
                segments = listOf(CurveSegment.QuadTo(0.500f, 0.655f, 0.550f, 0.640f)),
                strokeWidthFraction = 0.006f
            ),
            DecorativeStroke(
                start = 0.450f to 0.700f,
                segments = listOf(CurveSegment.QuadTo(0.500f, 0.715f, 0.550f, 0.700f)),
                strokeWidthFraction = 0.006f
            )
        ),
        fixedAccents = listOf(
            FixedAccentShape(cx = 0.420f, cy = 0.306f, radius = 0.018f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.413f, cy = 0.298f, radius = 0.007f, colorArgb = Color.White.toArgb()),
            FixedAccentShape(cx = 0.580f, cy = 0.306f, radius = 0.018f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.573f, cy = 0.298f, radius = 0.007f, colorArgb = Color.White.toArgb())
        )
    )
}

object FairyToadstoolIllustration {

    const val ILLUSTRATION_ID = "fantasy_mushroom"

    val illustration: ColoringIllustration = ColoringIllustration(
        id = ILLUSTRATION_ID,
        title = "Fairy Toadstool",
        outlineStrokeFraction = 0.011f,
        regions = listOf(
            ColoringRegion(
                id = "grass_left",
                displayName = "Left Grass Bush",
                zOrder = 1,
                samplePoint = 0.245f to 0.815f,
                geometry = RegionGeometry.Oval(0.145f, 0.750f, 0.375f, 0.880f)
            ),
            ColoringRegion(
                id = "grass_right",
                displayName = "Right Grass Bush",
                zOrder = 1,
                samplePoint = 0.755f to 0.815f,
                geometry = RegionGeometry.Oval(0.625f, 0.750f, 0.855f, 0.880f)
            ),
            ColoringRegion(
                id = "chimney",
                displayName = "Chimney",
                zOrder = 1,
                samplePoint = 0.715f to 0.195f,
                geometry = RegionGeometry.Polygon(
                    listOf(0.675f to 0.285f, 0.675f to 0.150f, 0.760f to 0.150f, 0.760f to 0.335f)
                )
            ),
            ColoringRegion(
                id = "stem",
                displayName = "Cottage Wall",
                zOrder = 2,
                samplePoint = 0.365f to 0.665f,
                geometry = RegionGeometry.Oval(0.295f, 0.445f, 0.705f, 0.865f)
            ),
            ColoringRegion(
                id = "door",
                displayName = "Fairy Door",
                zOrder = 3,
                samplePoint = 0.500f to 0.735f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.425f to 0.855f,
                    segments = listOf(
                        CurveSegment.LineTo(0.425f, 0.695f),
                        CurveSegment.QuadTo(0.500f, 0.615f, 0.575f, 0.695f),
                        CurveSegment.LineTo(0.575f, 0.855f)
                    )
                )
            ),
            ColoringRegion(
                id = "window",
                displayName = "Round Window",
                zOrder = 3,
                samplePoint = 0.500f to 0.545f,
                geometry = RegionGeometry.Circle(0.500f, 0.545f, 0.045f)
            ),
            ColoringRegion(
                id = "cap",
                displayName = "Mushroom Roof",
                zOrder = 4,
                samplePoint = 0.500f to 0.415f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.130f to 0.505f,
                    segments = listOf(
                        CurveSegment.CubicTo(0.145f, 0.155f, 0.855f, 0.155f, 0.870f, 0.505f),
                        CurveSegment.QuadTo(0.500f, 0.545f, 0.130f, 0.505f)
                    )
                )
            ),
            ColoringRegion(
                id = "spot_1",
                displayName = "Left Spot",
                zOrder = 5,
                samplePoint = 0.295f to 0.375f,
                geometry = RegionGeometry.Circle(0.295f, 0.375f, 0.062f)
            ),
            ColoringRegion(
                id = "spot_2",
                displayName = "Center Spot",
                zOrder = 5,
                samplePoint = 0.515f to 0.275f,
                geometry = RegionGeometry.Circle(0.515f, 0.275f, 0.068f)
            ),
            ColoringRegion(
                id = "spot_3",
                displayName = "Right Spot",
                zOrder = 5,
                samplePoint = 0.710f to 0.385f,
                geometry = RegionGeometry.Circle(0.710f, 0.385f, 0.056f)
            )
        ),
        decorativeOutlines = listOf(
            DecorativeStroke(
                start = 0.460f to 0.545f,
                segments = listOf(CurveSegment.LineTo(0.540f, 0.545f)),
                strokeWidthFraction = 0.006f
            ),
            DecorativeStroke(
                start = 0.500f to 0.505f,
                segments = listOf(CurveSegment.LineTo(0.500f, 0.585f)),
                strokeWidthFraction = 0.006f
            ),
            DecorativeStroke(
                start = 0.540f to 0.745f,
                segments = listOf(CurveSegment.LineTo(0.545f, 0.745f)),
                strokeWidthFraction = 0.012f
            )
        )
    )
}

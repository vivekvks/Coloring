package com.example.coloring

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * Playable coloring illustrations for the remaining Dinosaurs World pages:
 * - Happy Triceratops ("dino_trike")
 * - Tiny T-Rex Pal ("dino_trex")
 * - Spiky Stegosaurus ("dino_stego")
 * - Sky Pterodactyl ("dino_ptero")
 */
object HappyTriceratopsIllustration {

    const val ILLUSTRATION_ID = "dino_trike"

    val illustration: ColoringIllustration = ColoringIllustration(
        id = ILLUSTRATION_ID,
        title = "Happy Triceratops",
        outlineStrokeFraction = 0.011f,
        regions = listOf(
            ColoringRegion(
                id = "tail",
                displayName = "Tail",
                zOrder = 1,
                samplePoint = 0.165f to 0.585f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.275f to 0.535f,
                    segments = listOf(
                        CurveSegment.QuadTo(0.155f, 0.520f, 0.095f, 0.575f),
                        CurveSegment.QuadTo(0.145f, 0.655f, 0.275f, 0.650f)
                    )
                )
            ),
            ColoringRegion(
                id = "leg_back_left",
                displayName = "Back Left Leg",
                zOrder = 2,
                samplePoint = 0.275f to 0.770f,
                geometry = RegionGeometry.Oval(0.225f, 0.660f, 0.325f, 0.855f)
            ),
            ColoringRegion(
                id = "leg_back_right",
                displayName = "Back Right Leg",
                zOrder = 2,
                samplePoint = 0.545f to 0.770f,
                geometry = RegionGeometry.Oval(0.495f, 0.660f, 0.595f, 0.855f)
            ),
            ColoringRegion(
                id = "body",
                displayName = "Body",
                zOrder = 3,
                samplePoint = 0.380f to 0.520f,
                geometry = RegionGeometry.Oval(0.225f, 0.425f, 0.675f, 0.735f)
            ),
            ColoringRegion(
                id = "belly",
                displayName = "Belly",
                zOrder = 4,
                samplePoint = 0.450f to 0.655f,
                geometry = RegionGeometry.Oval(0.325f, 0.585f, 0.575f, 0.725f)
            ),
            ColoringRegion(
                id = "leg_front_left",
                displayName = "Front Left Leg",
                zOrder = 5,
                samplePoint = 0.380f to 0.785f,
                geometry = RegionGeometry.Oval(0.325f, 0.675f, 0.435f, 0.875f)
            ),
            ColoringRegion(
                id = "leg_front_right",
                displayName = "Front Right Leg",
                zOrder = 5,
                samplePoint = 0.635f to 0.785f,
                geometry = RegionGeometry.Oval(0.580f, 0.675f, 0.690f, 0.875f)
            ),
            ColoringRegion(
                id = "frill",
                displayName = "Head Frill",
                zOrder = 6,
                samplePoint = 0.560f to 0.250f,
                geometry = RegionGeometry.ScallopedCircle(
                    cx = 0.600f,
                    cy = 0.360f,
                    innerRadius = 0.145f,
                    outerRadius = 0.192f,
                    scallops = 10
                )
            ),
            ColoringRegion(
                id = "horn_top",
                displayName = "Brow Horn",
                zOrder = 7,
                samplePoint = 0.810f to 0.238f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.735f to 0.310f,
                    segments = listOf(
                        CurveSegment.QuadTo(0.815f, 0.185f, 0.870f, 0.155f),
                        CurveSegment.QuadTo(0.855f, 0.250f, 0.790f, 0.355f)
                    )
                )
            ),
            ColoringRegion(
                id = "horn_nose",
                displayName = "Nose Horn",
                zOrder = 7,
                samplePoint = 0.872f to 0.405f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.825f to 0.425f,
                    segments = listOf(
                        CurveSegment.QuadTo(0.880f, 0.355f, 0.915f, 0.365f),
                        CurveSegment.QuadTo(0.895f, 0.445f, 0.835f, 0.465f)
                    )
                )
            ),
            ColoringRegion(
                id = "head",
                displayName = "Head",
                zOrder = 8,
                samplePoint = 0.715f to 0.465f,
                geometry = RegionGeometry.Oval(0.560f, 0.295f, 0.865f, 0.565f)
            ),
            ColoringRegion(
                id = "eye_left",
                displayName = "Left Eye",
                zOrder = 9,
                samplePoint = 0.665f to 0.395f,
                geometry = RegionGeometry.Circle(0.665f, 0.395f, 0.036f)
            ),
            ColoringRegion(
                id = "eye_right",
                displayName = "Right Eye",
                zOrder = 9,
                samplePoint = 0.775f to 0.395f,
                geometry = RegionGeometry.Circle(0.775f, 0.395f, 0.034f)
            ),
            ColoringRegion(
                id = "spot_back",
                displayName = "Back Spot",
                zOrder = 4,
                samplePoint = 0.345f to 0.495f,
                geometry = RegionGeometry.Circle(0.345f, 0.495f, 0.036f)
            )
        ),
        decorativeOutlines = listOf(
            DecorativeStroke(
                start = 0.715f to 0.495f,
                segments = listOf(CurveSegment.QuadTo(0.775f, 0.525f, 0.835f, 0.490f)),
                strokeWidthFraction = 0.008f
            ),
            DecorativeStroke(
                start = 0.635f to 0.342f,
                segments = listOf(CurveSegment.QuadTo(0.665f, 0.326f, 0.695f, 0.342f)),
                strokeWidthFraction = 0.006f
            ),
            DecorativeStroke(
                start = 0.745f to 0.342f,
                segments = listOf(CurveSegment.QuadTo(0.775f, 0.326f, 0.805f, 0.342f)),
                strokeWidthFraction = 0.006f
            )
        ),
        fixedAccents = listOf(
            FixedAccentShape(cx = 0.672f, cy = 0.396f, radius = 0.018f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.665f, cy = 0.388f, radius = 0.007f, colorArgb = Color.White.toArgb()),
            FixedAccentShape(cx = 0.782f, cy = 0.396f, radius = 0.017f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.775f, cy = 0.388f, radius = 0.006f, colorArgb = Color.White.toArgb())
        )
    )
}

object TinyTRexIllustration {

    const val ILLUSTRATION_ID = "dino_trex"

    val illustration: ColoringIllustration = ColoringIllustration(
        id = ILLUSTRATION_ID,
        title = "Tiny T-Rex Pal",
        outlineStrokeFraction = 0.011f,
        regions = listOf(
            ColoringRegion(
                id = "tail",
                displayName = "Tail",
                zOrder = 1,
                samplePoint = 0.215f to 0.665f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.355f to 0.600f,
                    segments = listOf(
                        CurveSegment.CubicTo(0.240f, 0.640f, 0.145f, 0.575f, 0.105f, 0.535f),
                        CurveSegment.CubicTo(0.115f, 0.695f, 0.220f, 0.785f, 0.365f, 0.755f)
                    )
                )
            ),
            ColoringRegion(
                id = "leg_back",
                displayName = "Far Leg",
                zOrder = 2,
                samplePoint = 0.585f to 0.815f,
                geometry = RegionGeometry.Oval(0.520f, 0.715f, 0.650f, 0.885f)
            ),
            ColoringRegion(
                id = "arm_back",
                displayName = "Far Arm",
                zOrder = 2,
                samplePoint = 0.720f to 0.525f,
                geometry = RegionGeometry.Oval(0.640f, 0.488f, 0.780f, 0.565f)
            ),
            ColoringRegion(
                id = "body",
                displayName = "Body",
                zOrder = 3,
                samplePoint = 0.425f to 0.625f,
                geometry = RegionGeometry.Oval(0.305f, 0.385f, 0.680f, 0.805f)
            ),
            ColoringRegion(
                id = "belly",
                displayName = "Belly",
                zOrder = 4,
                samplePoint = 0.555f to 0.635f,
                geometry = RegionGeometry.Oval(0.455f, 0.495f, 0.655f, 0.765f)
            ),
            ColoringRegion(
                id = "spot_1",
                displayName = "Upper Spot",
                zOrder = 4,
                samplePoint = 0.375f to 0.545f,
                geometry = RegionGeometry.Circle(0.375f, 0.545f, 0.036f)
            ),
            ColoringRegion(
                id = "spot_2",
                displayName = "Lower Spot",
                zOrder = 4,
                samplePoint = 0.365f to 0.650f,
                geometry = RegionGeometry.Circle(0.365f, 0.650f, 0.032f)
            ),
            ColoringRegion(
                id = "leg_front",
                displayName = "Front Leg",
                zOrder = 5,
                samplePoint = 0.435f to 0.810f,
                geometry = RegionGeometry.Oval(0.360f, 0.715f, 0.510f, 0.895f)
            ),
            ColoringRegion(
                id = "arm_front",
                displayName = "Front Arm",
                zOrder = 5,
                samplePoint = 0.635f to 0.578f,
                geometry = RegionGeometry.Oval(0.560f, 0.540f, 0.710f, 0.618f)
            ),
            ColoringRegion(
                id = "head",
                displayName = "Head",
                zOrder = 6,
                samplePoint = 0.620f to 0.195f,
                geometry = RegionGeometry.Oval(0.405f, 0.135f, 0.845f, 0.445f)
            ),
            ColoringRegion(
                id = "eye_left",
                displayName = "Left Eye",
                zOrder = 7,
                samplePoint = 0.570f to 0.270f,
                geometry = RegionGeometry.Circle(0.570f, 0.270f, 0.038f)
            ),
            ColoringRegion(
                id = "eye_right",
                displayName = "Right Eye",
                zOrder = 7,
                samplePoint = 0.710f to 0.270f,
                geometry = RegionGeometry.Circle(0.710f, 0.270f, 0.036f)
            )
        ),
        decorativeOutlines = listOf(
            DecorativeStroke(
                start = 0.630f to 0.360f,
                segments = listOf(CurveSegment.QuadTo(0.720f, 0.398f, 0.805f, 0.348f)),
                strokeWidthFraction = 0.008f
            ),
            DecorativeStroke(
                start = 0.535f to 0.215f,
                segments = listOf(CurveSegment.QuadTo(0.570f, 0.198f, 0.605f, 0.215f)),
                strokeWidthFraction = 0.006f
            ),
            DecorativeStroke(
                start = 0.680f to 0.215f,
                segments = listOf(CurveSegment.QuadTo(0.710f, 0.198f, 0.742f, 0.215f)),
                strokeWidthFraction = 0.006f
            ),
            DecorativeStroke(
                start = 0.415f to 0.860f,
                segments = listOf(CurveSegment.LineTo(0.415f, 0.888f)),
                strokeWidthFraction = 0.007f
            ),
            DecorativeStroke(
                start = 0.460f to 0.860f,
                segments = listOf(CurveSegment.LineTo(0.460f, 0.888f)),
                strokeWidthFraction = 0.007f
            )
        ),
        fixedAccents = listOf(
            FixedAccentShape(cx = 0.578f, cy = 0.272f, radius = 0.019f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.570f, cy = 0.264f, radius = 0.007f, colorArgb = Color.White.toArgb()),
            FixedAccentShape(cx = 0.716f, cy = 0.272f, radius = 0.018f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.708f, cy = 0.264f, radius = 0.007f, colorArgb = Color.White.toArgb())
        )
    )
}

object SpikyStegosaurusIllustration {

    const val ILLUSTRATION_ID = "dino_stego"

    val illustration: ColoringIllustration = ColoringIllustration(
        id = ILLUSTRATION_ID,
        title = "Spiky Stegosaurus",
        outlineStrokeFraction = 0.011f,
        regions = listOf(
            ColoringRegion(
                id = "plate_1",
                displayName = "First Back Plate",
                zOrder = 1,
                samplePoint = 0.305f to 0.365f,
                geometry = RegionGeometry.Polygon(
                    listOf(0.245f to 0.440f, 0.305f to 0.275f, 0.365f to 0.440f)
                )
            ),
            ColoringRegion(
                id = "plate_2",
                displayName = "Second Back Plate",
                zOrder = 1,
                samplePoint = 0.435f to 0.295f,
                geometry = RegionGeometry.Polygon(
                    listOf(0.370f to 0.415f, 0.435f to 0.215f, 0.500f to 0.415f)
                )
            ),
            ColoringRegion(
                id = "plate_3",
                displayName = "Third Back Plate",
                zOrder = 1,
                samplePoint = 0.560f to 0.320f,
                geometry = RegionGeometry.Polygon(
                    listOf(0.498f to 0.425f, 0.560f to 0.235f, 0.622f to 0.425f)
                )
            ),
            ColoringRegion(
                id = "plate_4",
                displayName = "Fourth Back Plate",
                zOrder = 1,
                samplePoint = 0.665f to 0.410f,
                geometry = RegionGeometry.Polygon(
                    listOf(0.610f to 0.485f, 0.665f to 0.335f, 0.720f to 0.485f)
                )
            ),
            ColoringRegion(
                id = "tail",
                displayName = "Tail",
                zOrder = 2,
                samplePoint = 0.165f to 0.575f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.275f to 0.515f,
                    segments = listOf(
                        CurveSegment.QuadTo(0.155f, 0.525f, 0.095f, 0.575f),
                        CurveSegment.QuadTo(0.145f, 0.655f, 0.285f, 0.640f)
                    )
                )
            ),
            ColoringRegion(
                id = "leg_back_left",
                displayName = "Back Left Leg",
                zOrder = 2,
                samplePoint = 0.285f to 0.765f,
                geometry = RegionGeometry.Oval(0.235f, 0.655f, 0.335f, 0.850f)
            ),
            ColoringRegion(
                id = "leg_back_right",
                displayName = "Back Right Leg",
                zOrder = 2,
                samplePoint = 0.565f to 0.765f,
                geometry = RegionGeometry.Oval(0.515f, 0.655f, 0.615f, 0.850f)
            ),
            ColoringRegion(
                id = "body",
                displayName = "Body",
                zOrder = 3,
                samplePoint = 0.455f to 0.495f,
                geometry = RegionGeometry.Oval(0.215f, 0.385f, 0.695f, 0.735f)
            ),
            ColoringRegion(
                id = "belly",
                displayName = "Belly",
                zOrder = 4,
                samplePoint = 0.460f to 0.655f,
                geometry = RegionGeometry.Oval(0.325f, 0.585f, 0.595f, 0.725f)
            ),
            ColoringRegion(
                id = "leg_front_left",
                displayName = "Front Left Leg",
                zOrder = 5,
                samplePoint = 0.385f to 0.785f,
                geometry = RegionGeometry.Oval(0.330f, 0.675f, 0.440f, 0.875f)
            ),
            ColoringRegion(
                id = "leg_front_right",
                displayName = "Front Right Leg",
                zOrder = 5,
                samplePoint = 0.640f to 0.785f,
                geometry = RegionGeometry.Oval(0.585f, 0.675f, 0.695f, 0.875f)
            ),
            ColoringRegion(
                id = "head",
                displayName = "Head",
                zOrder = 6,
                samplePoint = 0.765f to 0.575f,
                geometry = RegionGeometry.Oval(0.640f, 0.415f, 0.895f, 0.650f)
            ),
            ColoringRegion(
                id = "eye_left",
                displayName = "Left Eye",
                zOrder = 7,
                samplePoint = 0.730f to 0.495f,
                geometry = RegionGeometry.Circle(0.730f, 0.495f, 0.034f)
            ),
            ColoringRegion(
                id = "eye_right",
                displayName = "Right Eye",
                zOrder = 7,
                samplePoint = 0.825f to 0.495f,
                geometry = RegionGeometry.Circle(0.825f, 0.495f, 0.032f)
            )
        ),
        decorativeOutlines = listOf(
            DecorativeStroke(
                start = 0.745f to 0.585f,
                segments = listOf(CurveSegment.QuadTo(0.805f, 0.615f, 0.865f, 0.580f)),
                strokeWidthFraction = 0.008f
            ),
            DecorativeStroke(
                start = 0.130f to 0.545f,
                segments = listOf(CurveSegment.LineTo(0.115f, 0.505f)),
                strokeWidthFraction = 0.007f
            ),
            DecorativeStroke(
                start = 0.165f to 0.540f,
                segments = listOf(CurveSegment.LineTo(0.155f, 0.495f)),
                strokeWidthFraction = 0.007f
            )
        ),
        fixedAccents = listOf(
            FixedAccentShape(cx = 0.736f, cy = 0.496f, radius = 0.017f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.729f, cy = 0.488f, radius = 0.006f, colorArgb = Color.White.toArgb()),
            FixedAccentShape(cx = 0.830f, cy = 0.496f, radius = 0.016f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.823f, cy = 0.488f, radius = 0.006f, colorArgb = Color.White.toArgb())
        )
    )
}

object SkyPterodactylIllustration {

    const val ILLUSTRATION_ID = "dino_ptero"

    val illustration: ColoringIllustration = ColoringIllustration(
        id = ILLUSTRATION_ID,
        title = "Sky Pterodactyl",
        outlineStrokeFraction = 0.011f,
        regions = listOf(
            ColoringRegion(
                id = "cloud_left",
                displayName = "Left Cloud",
                zOrder = 1,
                samplePoint = 0.195f to 0.790f,
                geometry = RegionGeometry.Oval(0.085f, 0.730f, 0.305f, 0.855f)
            ),
            ColoringRegion(
                id = "cloud_right",
                displayName = "Right Cloud",
                zOrder = 1,
                samplePoint = 0.805f to 0.790f,
                geometry = RegionGeometry.Oval(0.695f, 0.730f, 0.915f, 0.855f)
            ),
            ColoringRegion(
                id = "wing_left",
                displayName = "Left Wing",
                zOrder = 2,
                samplePoint = 0.235f to 0.405f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.420f to 0.465f,
                    segments = listOf(
                        CurveSegment.QuadTo(0.210f, 0.185f, 0.095f, 0.435f),
                        CurveSegment.QuadTo(0.245f, 0.575f, 0.425f, 0.585f)
                    )
                )
            ),
            ColoringRegion(
                id = "wing_right",
                displayName = "Right Wing",
                zOrder = 2,
                samplePoint = 0.765f to 0.405f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.580f to 0.465f,
                    segments = listOf(
                        CurveSegment.QuadTo(0.790f, 0.185f, 0.905f, 0.435f),
                        CurveSegment.QuadTo(0.755f, 0.575f, 0.575f, 0.585f)
                    )
                )
            ),
            ColoringRegion(
                id = "foot_left",
                displayName = "Left Foot",
                zOrder = 3,
                samplePoint = 0.435f to 0.765f,
                geometry = RegionGeometry.Oval(0.390f, 0.695f, 0.480f, 0.825f)
            ),
            ColoringRegion(
                id = "foot_right",
                displayName = "Right Foot",
                zOrder = 3,
                samplePoint = 0.565f to 0.765f,
                geometry = RegionGeometry.Oval(0.520f, 0.695f, 0.610f, 0.825f)
            ),
            ColoringRegion(
                id = "body",
                displayName = "Body",
                zOrder = 4,
                samplePoint = 0.500f to 0.610f,
                geometry = RegionGeometry.Oval(0.390f, 0.415f, 0.610f, 0.745f)
            ),
            ColoringRegion(
                id = "crest",
                displayName = "Head Crest",
                zOrder = 5,
                samplePoint = 0.500f to 0.175f,
                geometry = RegionGeometry.Polygon(
                    listOf(0.435f to 0.265f, 0.500f to 0.095f, 0.565f to 0.265f)
                )
            ),
            ColoringRegion(
                id = "head",
                displayName = "Head",
                zOrder = 6,
                samplePoint = 0.500f to 0.275f,
                geometry = RegionGeometry.Oval(0.380f, 0.220f, 0.620f, 0.460f)
            ),
            ColoringRegion(
                id = "eye_left",
                displayName = "Left Eye",
                zOrder = 7,
                samplePoint = 0.445f to 0.325f,
                geometry = RegionGeometry.Circle(0.445f, 0.325f, 0.035f)
            ),
            ColoringRegion(
                id = "eye_right",
                displayName = "Right Eye",
                zOrder = 7,
                samplePoint = 0.555f to 0.325f,
                geometry = RegionGeometry.Circle(0.555f, 0.325f, 0.035f)
            ),
            ColoringRegion(
                id = "beak",
                displayName = "Beak",
                zOrder = 8,
                samplePoint = 0.500f to 0.435f,
                geometry = RegionGeometry.Polygon(
                    listOf(0.438f to 0.385f, 0.500f to 0.530f, 0.562f to 0.385f)
                )
            )
        ),
        decorativeOutlines = listOf(
            DecorativeStroke(
                start = 0.468f to 0.425f,
                segments = listOf(CurveSegment.QuadTo(0.500f, 0.445f, 0.532f, 0.425f)),
                strokeWidthFraction = 0.007f
            )
        ),
        fixedAccents = listOf(
            FixedAccentShape(cx = 0.450f, cy = 0.326f, radius = 0.017f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.443f, cy = 0.318f, radius = 0.006f, colorArgb = Color.White.toArgb()),
            FixedAccentShape(cx = 0.550f, cy = 0.326f, radius = 0.017f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.543f, cy = 0.318f, radius = 0.006f, colorArgb = Color.White.toArgb())
        )
    )
}

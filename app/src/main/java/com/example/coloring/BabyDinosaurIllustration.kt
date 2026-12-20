package com.example.coloring

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * Playable coloring illustration: Baby Dinosaur ("dino_baby").
 * Built with 14 enclosed, child-friendly regions (4 back spikes, curved tail, rounded body,
 * belly patch, head, large expressive eyes, front/back arms, and legs) with clean non-overlapping seams.
 */
object BabyDinosaurIllustration {

    const val ILLUSTRATION_ID = "dino_baby"

    val illustration: ColoringIllustration = ColoringIllustration(
        id = ILLUSTRATION_ID,
        title = "Baby Dinosaur",
        outlineStrokeFraction = 0.011f,
        regions = listOf(
            // 1. Head Top Spike (attaches flush along top-left of head)
            ColoringRegion(
                id = "spike_1",
                displayName = "Top Spike",
                zOrder = 1,
                samplePoint = 0.515f to 0.175f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.585f to 0.182f,
                    segments = listOf(
                        CurveSegment.QuadTo(0.505f, 0.105f, 0.490f, 0.155f),
                        CurveSegment.QuadTo(0.475f, 0.200f, 0.518f, 0.240f),
                        CurveSegment.QuadTo(0.545f, 0.202f, 0.585f, 0.182f)
                    )
                )
            ),
            // 2. Neck Spike (attaches flush along upper back spine)
            ColoringRegion(
                id = "spike_2",
                displayName = "Neck Spike",
                zOrder = 2,
                samplePoint = 0.422f to 0.396f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.488f to 0.384f,
                    segments = listOf(
                        CurveSegment.QuadTo(0.395f, 0.355f, 0.392f, 0.395f),
                        CurveSegment.QuadTo(0.390f, 0.430f, 0.436f, 0.430f),
                        CurveSegment.QuadTo(0.460f, 0.405f, 0.488f, 0.384f)
                    )
                )
            ),
            // 3. Upper Back Spike (attaches flush along middle back spine)
            ColoringRegion(
                id = "spike_3",
                displayName = "Upper Back Spike",
                zOrder = 3,
                samplePoint = 0.340f to 0.485f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.408f to 0.459f,
                    segments = listOf(
                        CurveSegment.QuadTo(0.305f, 0.438f, 0.306f, 0.482f),
                        CurveSegment.QuadTo(0.308f, 0.522f, 0.358f, 0.525f),
                        CurveSegment.QuadTo(0.382f, 0.490f, 0.408f, 0.459f)
                    )
                )
            ),
            // 4. Lower Back Spike (attaches flush along lower back spine)
            ColoringRegion(
                id = "spike_4",
                displayName = "Lower Back Spike",
                zOrder = 4,
                samplePoint = 0.285f to 0.576f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.347f to 0.542f,
                    segments = listOf(
                        CurveSegment.QuadTo(0.248f, 0.530f, 0.252f, 0.576f),
                        CurveSegment.QuadTo(0.255f, 0.618f, 0.306f, 0.620f),
                        CurveSegment.QuadTo(0.324f, 0.578f, 0.347f, 0.542f)
                    )
                )
            ),
            // 5. Plump Curved Dino Tail (meets lower-left hip cleanly)
            ColoringRegion(
                id = "tail",
                displayName = "Tail",
                zOrder = 5,
                samplePoint = 0.195f to 0.680f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.295f to 0.655f,
                    segments = listOf(
                        CurveSegment.CubicTo(0.210f, 0.655f, 0.140f, 0.580f, 0.110f, 0.510f),
                        CurveSegment.QuadTo(0.080f, 0.520f, 0.100f, 0.570f),
                        CurveSegment.CubicTo(0.130f, 0.710f, 0.220f, 0.790f, 0.335f, 0.775f),
                        CurveSegment.QuadTo(0.295f, 0.720f, 0.295f, 0.655f)
                    )
                )
            ),
            // 6. Small Back Arm (emerges cleanly from upper chest)
            ColoringRegion(
                id = "arm_back",
                displayName = "Far Arm",
                zOrder = 5,
                samplePoint = 0.735f to 0.505f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.682f to 0.475f,
                    segments = listOf(
                        CurveSegment.QuadTo(0.768f, 0.468f, 0.778f, 0.505f),
                        CurveSegment.QuadTo(0.776f, 0.540f, 0.692f, 0.535f),
                        CurveSegment.QuadTo(0.688f, 0.502f, 0.682f, 0.475f)
                    )
                )
            ),
            // 7. Back Hind Leg (tucked cleanly below body & right of front leg)
            ColoringRegion(
                id = "leg_back",
                displayName = "Far Leg",
                zOrder = 5,
                samplePoint = 0.595f to 0.835f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.515f to 0.795f,
                    segments = listOf(
                        CurveSegment.QuadTo(0.585f, 0.785f, 0.650f, 0.755f),
                        CurveSegment.CubicTo(0.675f, 0.805f, 0.670f, 0.885f, 0.600f, 0.888f),
                        CurveSegment.QuadTo(0.530f, 0.888f, 0.515f, 0.835f),
                        CurveSegment.QuadTo(0.520f, 0.812f, 0.515f, 0.795f)
                    )
                )
            ),
            // 8. Cute Rounded Dino Body & Neck (wraps cleanly around head, arms, tail, and legs)
            ColoringRegion(
                id = "body",
                displayName = "Body",
                zOrder = 6,
                samplePoint = 0.395f to 0.600f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.515f to 0.355f,
                    segments = listOf(
                        CurveSegment.CubicTo(0.415f, 0.430f, 0.310f, 0.515f, 0.295f, 0.655f),
                        CurveSegment.QuadTo(0.295f, 0.720f, 0.335f, 0.775f),
                        CurveSegment.QuadTo(0.350f, 0.770f, 0.365f, 0.748f),
                        CurveSegment.QuadTo(0.440f, 0.655f, 0.515f, 0.795f),
                        CurveSegment.QuadTo(0.585f, 0.785f, 0.650f, 0.755f),
                        CurveSegment.CubicTo(0.680f, 0.700f, 0.688f, 0.640f, 0.675f, 0.600f),
                        CurveSegment.LineTo(0.605f, 0.600f),
                        CurveSegment.QuadTo(0.595f, 0.565f, 0.605f, 0.530f),
                        CurveSegment.LineTo(0.692f, 0.535f),
                        CurveSegment.QuadTo(0.690f, 0.475f, 0.655f, 0.438f),
                        CurveSegment.CubicTo(0.595f, 0.432f, 0.535f, 0.396f, 0.515f, 0.355f)
                    )
                )
            ),
            // 9. Soft Belly Patch (generous margin inside body, clear of arms and legs)
            ColoringRegion(
                id = "belly",
                displayName = "Belly",
                zOrder = 7,
                samplePoint = 0.548f to 0.615f,
                geometry = RegionGeometry.Oval(
                    left = 0.490f,
                    top = 0.480f,
                    right = 0.605f,
                    bottom = 0.745f
                )
            ),
            // 10. Friendly Rounded Dino Head
            ColoringRegion(
                id = "head",
                displayName = "Head",
                zOrder = 8,
                samplePoint = 0.610f to 0.220f,
                geometry = RegionGeometry.Oval(
                    left = 0.50f,
                    top = 0.16f,
                    right = 0.87f,
                    bottom = 0.44f
                )
            ),
            // 11. Small Front Arm (sits cleanly beside belly with zero cross outlines)
            ColoringRegion(
                id = "arm_front",
                displayName = "Front Arm",
                zOrder = 9,
                samplePoint = 0.655f to 0.565f,
                geometry = RegionGeometry.Oval(
                    left = 0.598f,
                    top = 0.525f,
                    right = 0.718f,
                    bottom = 0.602f
                )
            ),
            // 12. Plump Foreground Leg
            ColoringRegion(
                id = "leg_front",
                displayName = "Front Leg",
                zOrder = 9,
                samplePoint = 0.435f to 0.795f,
                geometry = RegionGeometry.Oval(
                    left = 0.355f,
                    top = 0.700f,
                    right = 0.515f,
                    bottom = 0.890f
                )
            ),
            // 13. Left Large Expressive Eye
            ColoringRegion(
                id = "eye_left",
                displayName = "Left Eye",
                zOrder = 10,
                samplePoint = 0.640f to 0.285f,
                geometry = RegionGeometry.Circle(
                    cx = 0.640f,
                    cy = 0.285f,
                    radius = 0.042f
                )
            ),
            // 14. Right Large Expressive Eye
            ColoringRegion(
                id = "eye_right",
                displayName = "Right Eye",
                zOrder = 11,
                samplePoint = 0.770f to 0.280f,
                geometry = RegionGeometry.Circle(
                    cx = 0.770f,
                    cy = 0.280f,
                    radius = 0.038f
                )
            )
        ),
        decorativeOutlines = listOf(
            // Happy Dino Smile
            DecorativeStroke(
                start = 0.715f to 0.365f,
                segments = listOf(CurveSegment.QuadTo(0.785f, 0.388f, 0.840f, 0.345f)),
                strokeWidthFraction = 0.008f
            ),
            // Cute Little Nostril
            DecorativeStroke(
                start = 0.828f to 0.280f,
                segments = listOf(CurveSegment.QuadTo(0.836f, 0.286f, 0.832f, 0.295f)),
                strokeWidthFraction = 0.007f
            ),
            // Friendly Eyebrows
            DecorativeStroke(
                start = 0.605f to 0.225f,
                segments = listOf(CurveSegment.QuadTo(0.640f, 0.208f, 0.675f, 0.225f)),
                strokeWidthFraction = 0.007f
            ),
            DecorativeStroke(
                start = 0.740f to 0.222f,
                segments = listOf(CurveSegment.QuadTo(0.770f, 0.208f, 0.798f, 0.224f)),
                strokeWidthFraction = 0.007f
            ),
            // Cute Belly Scale Curves (centered strictly inside belly)
            DecorativeStroke(
                start = 0.515f to 0.605f,
                segments = listOf(CurveSegment.QuadTo(0.548f, 0.620f, 0.580f, 0.605f)),
                strokeWidthFraction = 0.006f
            ),
            DecorativeStroke(
                start = 0.518f to 0.665f,
                segments = listOf(CurveSegment.QuadTo(0.548f, 0.680f, 0.578f, 0.665f)),
                strokeWidthFraction = 0.006f
            ),
            // Cute Dino Toe Lines
            DecorativeStroke(
                start = 0.410f to 0.850f,
                segments = listOf(CurveSegment.LineTo(0.410f, 0.880f)),
                strokeWidthFraction = 0.007f
            ),
            DecorativeStroke(
                start = 0.460f to 0.850f,
                segments = listOf(CurveSegment.LineTo(0.460f, 0.880f)),
                strokeWidthFraction = 0.007f
            ),
            DecorativeStroke(
                start = 0.575f to 0.852f,
                segments = listOf(CurveSegment.LineTo(0.575f, 0.880f)),
                strokeWidthFraction = 0.007f
            ),
            DecorativeStroke(
                start = 0.622f to 0.852f,
                segments = listOf(CurveSegment.LineTo(0.622f, 0.880f)),
                strokeWidthFraction = 0.007f
            )
        ),
        fixedAccents = listOf(
            // Expressive dark pupils + crisp white catchlights
            FixedAccentShape(cx = 0.648f, cy = 0.286f, radius = 0.020f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.639f, cy = 0.277f, radius = 0.008f, colorArgb = Color.White.toArgb()),
            FixedAccentShape(cx = 0.775f, cy = 0.282f, radius = 0.018f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.767f, cy = 0.274f, radius = 0.007f, colorArgb = Color.White.toArgb())
        )
    )
}

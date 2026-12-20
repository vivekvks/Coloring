package com.example.coloring

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * Playable coloring illustration: Baby Panda ("animals_panda").
 * Built with 14 enclosed, child-friendly regions (ears, face, eye patches, eyes, nose,
 * body, belly, arms, and sitting legs) meeting cleanly at shared seams with zero overlapping outline cuts.
 */
object BabyPandaIllustration {

    const val ILLUSTRATION_ID = "animals_panda"

    val illustration: ColoringIllustration = ColoringIllustration(
        id = ILLUSTRATION_ID,
        title = "Baby Panda",
        outlineStrokeFraction = 0.011f,
        regions = listOf(
            // 1. Left Round Panda Ear (seamless along upper-left head contour)
            ColoringRegion(
                id = "ear_left",
                displayName = "Left Ear",
                zOrder = 1,
                samplePoint = 0.245f to 0.165f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.340f to 0.182f,
                    segments = listOf(
                        CurveSegment.CubicTo(0.280f, 0.085f, 0.175f, 0.135f, 0.195f, 0.225f),
                        CurveSegment.QuadTo(0.215f, 0.280f, 0.283f, 0.262f),
                        CurveSegment.QuadTo(0.305f, 0.215f, 0.340f, 0.182f)
                    )
                )
            ),
            // 2. Right Round Panda Ear (seamless along upper-right head contour)
            ColoringRegion(
                id = "ear_right",
                displayName = "Right Ear",
                zOrder = 2,
                samplePoint = 0.755f to 0.165f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.660f to 0.182f,
                    segments = listOf(
                        CurveSegment.CubicTo(0.720f, 0.085f, 0.825f, 0.135f, 0.805f, 0.225f),
                        CurveSegment.QuadTo(0.785f, 0.280f, 0.717f, 0.262f),
                        CurveSegment.QuadTo(0.695f, 0.215f, 0.660f, 0.182f)
                    )
                )
            ),
            // 3. Chubby Sitting Body (cleanly tucked below chin, between arms, and above sitting legs)
            ColoringRegion(
                id = "body",
                displayName = "Body",
                zOrder = 3,
                samplePoint = 0.355f to 0.610f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.340f to 0.440f,
                    segments = listOf(
                        CurveSegment.QuadTo(0.500f, 0.550f, 0.660f, 0.440f),
                        CurveSegment.QuadTo(0.675f, 0.555f, 0.688f, 0.655f),
                        CurveSegment.QuadTo(0.715f, 0.690f, 0.715f, 0.735f),
                        CurveSegment.QuadTo(0.660f, 0.672f, 0.570f, 0.810f),
                        CurveSegment.QuadTo(0.500f, 0.840f, 0.430f, 0.810f),
                        CurveSegment.QuadTo(0.340f, 0.672f, 0.285f, 0.735f),
                        CurveSegment.QuadTo(0.285f, 0.690f, 0.312f, 0.655f),
                        CurveSegment.QuadTo(0.325f, 0.555f, 0.340f, 0.440f)
                    )
                )
            ),
            // 4. Soft Belly Patch (strictly inside body, clear of chin and legs)
            ColoringRegion(
                id = "belly",
                displayName = "Belly",
                zOrder = 4,
                samplePoint = 0.50f to 0.670f,
                geometry = RegionGeometry.Oval(
                    left = 0.390f,
                    top = 0.555f,
                    right = 0.610f,
                    bottom = 0.780f
                )
            ),
            // 5. Left Arm (meets shoulder and torso cleanly)
            ColoringRegion(
                id = "arm_left",
                displayName = "Left Arm",
                zOrder = 5,
                samplePoint = 0.265f to 0.565f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.340f to 0.440f,
                    segments = listOf(
                        CurveSegment.CubicTo(0.240f, 0.455f, 0.175f, 0.565f, 0.215f, 0.640f),
                        CurveSegment.QuadTo(0.255f, 0.695f, 0.312f, 0.655f),
                        CurveSegment.QuadTo(0.325f, 0.555f, 0.340f, 0.440f)
                    )
                )
            ),
            // 6. Right Arm (meets shoulder and torso cleanly)
            ColoringRegion(
                id = "arm_right",
                displayName = "Right Arm",
                zOrder = 6,
                samplePoint = 0.735f to 0.565f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.660f to 0.440f,
                    segments = listOf(
                        CurveSegment.CubicTo(0.760f, 0.455f, 0.825f, 0.565f, 0.785f, 0.640f),
                        CurveSegment.QuadTo(0.745f, 0.695f, 0.688f, 0.655f),
                        CurveSegment.QuadTo(0.675f, 0.555f, 0.660f, 0.440f)
                    )
                )
            ),
            // 7. Left Sitting Leg
            ColoringRegion(
                id = "leg_left",
                displayName = "Left Leg",
                zOrder = 7,
                samplePoint = 0.33f to 0.81f,
                geometry = RegionGeometry.Oval(
                    left = 0.23f,
                    top = 0.72f,
                    right = 0.43f,
                    bottom = 0.90f
                )
            ),
            // 8. Right Sitting Leg
            ColoringRegion(
                id = "leg_right",
                displayName = "Right Leg",
                zOrder = 8,
                samplePoint = 0.67f to 0.81f,
                geometry = RegionGeometry.Oval(
                    left = 0.57f,
                    top = 0.72f,
                    right = 0.77f,
                    bottom = 0.90f
                )
            ),
            // 9. Rounded Chubby Panda Face
            ColoringRegion(
                id = "face",
                displayName = "Face",
                zOrder = 9,
                samplePoint = 0.50f to 0.205f,
                geometry = RegionGeometry.Oval(
                    left = 0.275f,
                    top = 0.125f,
                    right = 0.725f,
                    bottom = 0.495f
                )
            ),
            // 10. Left Panda Eye Patch
            ColoringRegion(
                id = "eye_patch_left",
                displayName = "Left Eye Patch",
                zOrder = 10,
                samplePoint = 0.350f to 0.345f,
                geometry = RegionGeometry.Oval(
                    left = 0.315f,
                    top = 0.230f,
                    right = 0.460f,
                    bottom = 0.380f
                )
            ),
            // 11. Right Panda Eye Patch
            ColoringRegion(
                id = "eye_patch_right",
                displayName = "Right Eye Patch",
                zOrder = 11,
                samplePoint = 0.650f to 0.345f,
                geometry = RegionGeometry.Oval(
                    left = 0.540f,
                    top = 0.230f,
                    right = 0.685f,
                    bottom = 0.380f
                )
            ),
            // 12. Left Expressive Eye
            ColoringRegion(
                id = "eye_left",
                displayName = "Left Eye",
                zOrder = 12,
                samplePoint = 0.400f to 0.295f,
                geometry = RegionGeometry.Circle(
                    cx = 0.400f,
                    cy = 0.295f,
                    radius = 0.036f
                )
            ),
            // 13. Right Expressive Eye
            ColoringRegion(
                id = "eye_right",
                displayName = "Right Eye",
                zOrder = 13,
                samplePoint = 0.600f to 0.295f,
                geometry = RegionGeometry.Circle(
                    cx = 0.600f,
                    cy = 0.295f,
                    radius = 0.036f
                )
            ),
            // 14. Cute Button Nose
            ColoringRegion(
                id = "nose",
                displayName = "Nose",
                zOrder = 14,
                samplePoint = 0.50f to 0.393f,
                geometry = RegionGeometry.Oval(
                    left = 0.458f,
                    top = 0.368f,
                    right = 0.542f,
                    bottom = 0.418f
                )
            )
        ),
        decorativeOutlines = listOf(
            // Cute Happy Panda Smile under nose
            DecorativeStroke(
                start = 0.50f to 0.418f,
                segments = listOf(CurveSegment.LineTo(0.50f, 0.440f)),
                strokeWidthFraction = 0.008f
            ),
            DecorativeStroke(
                start = 0.456f to 0.436f,
                segments = listOf(CurveSegment.QuadTo(0.478f, 0.455f, 0.50f, 0.440f)),
                strokeWidthFraction = 0.008f
            ),
            DecorativeStroke(
                start = 0.50f to 0.440f,
                segments = listOf(CurveSegment.QuadTo(0.522f, 0.455f, 0.544f, 0.436f)),
                strokeWidthFraction = 0.008f
            ),
            // Cute Inner Ear Curves
            DecorativeStroke(
                start = 0.228f to 0.195f,
                segments = listOf(CurveSegment.QuadTo(0.248f, 0.140f, 0.295f, 0.160f)),
                strokeWidthFraction = 0.007f
            ),
            DecorativeStroke(
                start = 0.772f to 0.195f,
                segments = listOf(CurveSegment.QuadTo(0.752f, 0.140f, 0.705f, 0.160f)),
                strokeWidthFraction = 0.007f
            ),
            // Cute Eyebrows above Eye Patches
            DecorativeStroke(
                start = 0.355f to 0.212f,
                segments = listOf(CurveSegment.QuadTo(0.390f, 0.198f, 0.425f, 0.210f)),
                strokeWidthFraction = 0.006f
            ),
            DecorativeStroke(
                start = 0.575f to 0.210f,
                segments = listOf(CurveSegment.QuadTo(0.610f, 0.198f, 0.645f, 0.212f)),
                strokeWidthFraction = 0.006f
            ),
            // Foot Paw Pad Arcs
            DecorativeStroke(
                start = 0.290f to 0.845f,
                segments = listOf(CurveSegment.QuadTo(0.330f, 0.785f, 0.370f, 0.845f)),
                strokeWidthFraction = 0.007f
            ),
            DecorativeStroke(
                start = 0.630f to 0.845f,
                segments = listOf(CurveSegment.QuadTo(0.670f, 0.785f, 0.710f, 0.845f)),
                strokeWidthFraction = 0.007f
            )
        ),
        fixedAccents = listOf(
            // Expressive dark pupils + crisp white catchlights
            FixedAccentShape(cx = 0.405f, cy = 0.297f, radius = 0.018f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.398f, cy = 0.289f, radius = 0.007f, colorArgb = Color.White.toArgb()),
            FixedAccentShape(cx = 0.595f, cy = 0.297f, radius = 0.018f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.588f, cy = 0.289f, radius = 0.007f, colorArgb = Color.White.toArgb())
        )
    )
}

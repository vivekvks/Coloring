package com.example.coloring

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * Playable coloring illustrations for the remaining Animals World pages:
 * - Sleepy Koala ("animals_koala")
 * - Sunny Forest Fox ("animals_fox")
 */
object SleepyKoalaIllustration {

    const val ILLUSTRATION_ID = "animals_koala"

    val illustration: ColoringIllustration = ColoringIllustration(
        id = ILLUSTRATION_ID,
        title = "Sleepy Koala",
        outlineStrokeFraction = 0.011f,
        regions = listOf(
            // 1. Eucalyptus Branch (continuous below body so it is never split)
            ColoringRegion(
                id = "branch",
                displayName = "Branch",
                zOrder = 1,
                samplePoint = 0.500f to 0.830f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.100f to 0.805f,
                    segments = listOf(
                        CurveSegment.QuadTo(0.500f, 0.785f, 0.900f, 0.800f),
                        CurveSegment.LineTo(0.900f, 0.858f),
                        CurveSegment.QuadTo(0.500f, 0.842f, 0.100f, 0.862f)
                    )
                )
            ),
            // 2. Left Eucalyptus Leaf
            ColoringRegion(
                id = "leaf_left",
                displayName = "Left Leaf",
                zOrder = 2,
                samplePoint = 0.165f to 0.675f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.220f to 0.798f,
                    segments = listOf(
                        CurveSegment.CubicTo(0.115f, 0.745f, 0.095f, 0.620f, 0.165f, 0.575f),
                        CurveSegment.CubicTo(0.240f, 0.610f, 0.255f, 0.720f, 0.220f, 0.798f)
                    )
                )
            ),
            // 3. Right Eucalyptus Leaf
            ColoringRegion(
                id = "leaf_right",
                displayName = "Right Leaf",
                zOrder = 2,
                samplePoint = 0.835f to 0.665f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.780f to 0.795f,
                    segments = listOf(
                        CurveSegment.CubicTo(0.885f, 0.740f, 0.905f, 0.615f, 0.835f, 0.568f),
                        CurveSegment.CubicTo(0.760f, 0.605f, 0.745f, 0.715f, 0.780f, 0.795f)
                    )
                )
            ),
            // 4. Fluffy Left Ear
            ColoringRegion(
                id = "ear_left",
                displayName = "Left Ear",
                zOrder = 3,
                samplePoint = 0.158f to 0.230f,
                geometry = RegionGeometry.Circle(
                    cx = 0.235f,
                    cy = 0.265f,
                    radius = 0.118f
                )
            ),
            // 5. Inner Left Ear Tuft
            ColoringRegion(
                id = "inner_ear_left",
                displayName = "Left Inner Ear",
                zOrder = 4,
                samplePoint = 0.225f to 0.265f,
                geometry = RegionGeometry.Circle(
                    cx = 0.225f,
                    cy = 0.265f,
                    radius = 0.062f
                )
            ),
            // 6. Fluffy Right Ear
            ColoringRegion(
                id = "ear_right",
                displayName = "Right Ear",
                zOrder = 5,
                samplePoint = 0.842f to 0.230f,
                geometry = RegionGeometry.Circle(
                    cx = 0.765f,
                    cy = 0.265f,
                    radius = 0.118f
                )
            ),
            // 7. Inner Right Ear Tuft
            ColoringRegion(
                id = "inner_ear_right",
                displayName = "Right Inner Ear",
                zOrder = 6,
                samplePoint = 0.775f to 0.265f,
                geometry = RegionGeometry.Circle(
                    cx = 0.775f,
                    cy = 0.265f,
                    radius = 0.062f
                )
            ),
            // 8. Plump Koala Body
            ColoringRegion(
                id = "body",
                displayName = "Body",
                zOrder = 7,
                samplePoint = 0.360f to 0.610f,
                geometry = RegionGeometry.Oval(
                    left = 0.315f,
                    top = 0.475f,
                    right = 0.685f,
                    bottom = 0.798f
                )
            ),
            // 9. Cozy Cream Belly
            ColoringRegion(
                id = "belly",
                displayName = "Belly",
                zOrder = 8,
                samplePoint = 0.500f to 0.655f,
                geometry = RegionGeometry.Oval(
                    left = 0.405f,
                    top = 0.545f,
                    right = 0.595f,
                    bottom = 0.768f
                )
            ),
            // 10. Left Holding Paw
            ColoringRegion(
                id = "paw_left",
                displayName = "Left Paw",
                zOrder = 9,
                samplePoint = 0.345f to 0.765f,
                geometry = RegionGeometry.Oval(
                    left = 0.275f,
                    top = 0.720f,
                    right = 0.415f,
                    bottom = 0.812f
                )
            ),
            // 11. Right Holding Paw
            ColoringRegion(
                id = "paw_right",
                displayName = "Right Paw",
                zOrder = 9,
                samplePoint = 0.655f to 0.765f,
                geometry = RegionGeometry.Oval(
                    left = 0.585f,
                    top = 0.720f,
                    right = 0.725f,
                    bottom = 0.812f
                )
            ),
            // 12. Round Koala Head
            ColoringRegion(
                id = "head",
                displayName = "Head",
                zOrder = 10,
                samplePoint = 0.500f to 0.240f,
                geometry = RegionGeometry.Oval(
                    left = 0.290f,
                    top = 0.175f,
                    right = 0.710f,
                    bottom = 0.525f
                )
            ),
            // 13. Left Eye
            ColoringRegion(
                id = "eye_left",
                displayName = "Left Eye",
                zOrder = 11,
                samplePoint = 0.395f to 0.325f,
                geometry = RegionGeometry.Circle(
                    cx = 0.395f,
                    cy = 0.325f,
                    radius = 0.036f
                )
            ),
            // 14. Right Eye
            ColoringRegion(
                id = "eye_right",
                displayName = "Right Eye",
                zOrder = 11,
                samplePoint = 0.605f to 0.325f,
                geometry = RegionGeometry.Circle(
                    cx = 0.605f,
                    cy = 0.325f,
                    radius = 0.036f
                )
            ),
            // 15. Big Button Koala Nose
            ColoringRegion(
                id = "nose",
                displayName = "Nose",
                zOrder = 12,
                samplePoint = 0.500f to 0.382f,
                geometry = RegionGeometry.Oval(
                    left = 0.448f,
                    top = 0.318f,
                    right = 0.552f,
                    bottom = 0.446f
                )
            )
        ),
        decorativeOutlines = listOf(
            // Gentle smile below nose
            DecorativeStroke(
                start = 0.460f to 0.462f,
                segments = listOf(CurveSegment.QuadTo(0.500f, 0.492f, 0.540f, 0.462f)),
                strokeWidthFraction = 0.008f
            ),
            // Leaf center veins
            DecorativeStroke(
                start = 0.205f to 0.765f,
                segments = listOf(CurveSegment.QuadTo(0.170f, 0.680f, 0.165f, 0.600f)),
                strokeWidthFraction = 0.006f
            ),
            DecorativeStroke(
                start = 0.795f to 0.762f,
                segments = listOf(CurveSegment.QuadTo(0.830f, 0.675f, 0.835f, 0.595f)),
                strokeWidthFraction = 0.006f
            ),
            // Eyebrows
            DecorativeStroke(
                start = 0.365f to 0.275f,
                segments = listOf(CurveSegment.QuadTo(0.395f, 0.260f, 0.425f, 0.275f)),
                strokeWidthFraction = 0.007f
            ),
            DecorativeStroke(
                start = 0.575f to 0.275f,
                segments = listOf(CurveSegment.QuadTo(0.605f, 0.260f, 0.635f, 0.275f)),
                strokeWidthFraction = 0.007f
            )
        ),
        fixedAccents = listOf(
            FixedAccentShape(cx = 0.400f, cy = 0.326f, radius = 0.018f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.393f, cy = 0.318f, radius = 0.007f, colorArgb = Color.White.toArgb()),
            FixedAccentShape(cx = 0.600f, cy = 0.326f, radius = 0.018f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.593f, cy = 0.318f, radius = 0.007f, colorArgb = Color.White.toArgb())
        )
    )
}

object SunnyFoxIllustration {

    const val ILLUSTRATION_ID = "animals_fox"

    val illustration: ColoringIllustration = ColoringIllustration(
        id = ILLUSTRATION_ID,
        title = "Sunny Forest Fox",
        outlineStrokeFraction = 0.011f,
        regions = listOf(
            // 1. Bushy Curled Tail
            ColoringRegion(
                id = "tail",
                displayName = "Tail",
                zOrder = 1,
                samplePoint = 0.770f to 0.665f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.620f to 0.785f,
                    segments = listOf(
                        CurveSegment.CubicTo(0.840f, 0.830f, 0.920f, 0.660f, 0.865f, 0.475f),
                        CurveSegment.QuadTo(0.760f, 0.475f, 0.690f, 0.575f),
                        CurveSegment.QuadTo(0.630f, 0.650f, 0.600f, 0.680f)
                    )
                )
            ),
            // 2. Fluffy Cream Tail Tip
            ColoringRegion(
                id = "tail_tip",
                displayName = "Tail Tip",
                zOrder = 2,
                samplePoint = 0.820f to 0.460f,
                geometry = RegionGeometry.Circle(
                    cx = 0.820f,
                    cy = 0.460f,
                    radius = 0.072f
                )
            ),
            // 3. Left Pointed Ear
            ColoringRegion(
                id = "ear_left",
                displayName = "Left Ear",
                zOrder = 3,
                samplePoint = 0.242f to 0.132f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.260f to 0.280f,
                    segments = listOf(
                        CurveSegment.QuadTo(0.205f, 0.145f, 0.222f, 0.088f),
                        CurveSegment.QuadTo(0.320f, 0.115f, 0.415f, 0.205f),
                        CurveSegment.LineTo(0.260f, 0.280f)
                    )
                )
            ),
            // 4. Inner Left Ear
            ColoringRegion(
                id = "inner_ear_left",
                displayName = "Left Inner Ear",
                zOrder = 4,
                samplePoint = 0.285f to 0.195f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.275f to 0.248f,
                    segments = listOf(
                        CurveSegment.LineTo(0.258f, 0.155f),
                        CurveSegment.LineTo(0.360f, 0.205f),
                        CurveSegment.LineTo(0.275f, 0.248f)
                    )
                )
            ),
            // 5. Right Pointed Ear
            ColoringRegion(
                id = "ear_right",
                displayName = "Right Ear",
                zOrder = 5,
                samplePoint = 0.758f to 0.132f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.740f to 0.280f,
                    segments = listOf(
                        CurveSegment.QuadTo(0.795f, 0.145f, 0.778f, 0.088f),
                        CurveSegment.QuadTo(0.680f, 0.115f, 0.585f, 0.205f),
                        CurveSegment.LineTo(0.740f, 0.280f)
                    )
                )
            ),
            // 6. Inner Right Ear
            ColoringRegion(
                id = "inner_ear_right",
                displayName = "Right Inner Ear",
                zOrder = 6,
                samplePoint = 0.715f to 0.195f,
                geometry = RegionGeometry.ClosedCurve(
                    start = 0.725f to 0.248f,
                    segments = listOf(
                        CurveSegment.LineTo(0.742f, 0.155f),
                        CurveSegment.LineTo(0.640f, 0.205f),
                        CurveSegment.LineTo(0.725f, 0.248f)
                    )
                )
            ),
            // 7. Sitting Fox Body
            ColoringRegion(
                id = "body",
                displayName = "Body",
                zOrder = 7,
                samplePoint = 0.365f to 0.675f,
                geometry = RegionGeometry.Oval(
                    left = 0.315f,
                    top = 0.490f,
                    right = 0.665f,
                    bottom = 0.855f
                )
            ),
            // 8. Fluffy Cream Chest Patch
            ColoringRegion(
                id = "chest",
                displayName = "Chest Patch",
                zOrder = 8,
                samplePoint = 0.490f to 0.670f,
                geometry = RegionGeometry.Oval(
                    left = 0.405f,
                    top = 0.550f,
                    right = 0.575f,
                    bottom = 0.785f
                )
            ),
            // 9. Left Paw
            ColoringRegion(
                id = "paw_left",
                displayName = "Left Paw",
                zOrder = 9,
                samplePoint = 0.378f to 0.835f,
                geometry = RegionGeometry.Oval(
                    left = 0.310f,
                    top = 0.788f,
                    right = 0.445f,
                    bottom = 0.885f
                )
            ),
            // 10. Right Paw
            ColoringRegion(
                id = "paw_right",
                displayName = "Right Paw",
                zOrder = 9,
                samplePoint = 0.602f to 0.835f,
                geometry = RegionGeometry.Oval(
                    left = 0.535f,
                    top = 0.788f,
                    right = 0.670f,
                    bottom = 0.885f
                )
            ),
            // 11. Wide Fox Head
            ColoringRegion(
                id = "head",
                displayName = "Head",
                zOrder = 10,
                samplePoint = 0.500f to 0.275f,
                geometry = RegionGeometry.Oval(
                    left = 0.245f,
                    top = 0.195f,
                    right = 0.755f,
                    bottom = 0.540f
                )
            ),
            // 12. Left Cheek Patch
            ColoringRegion(
                id = "cheek_left",
                displayName = "Left Cheek",
                zOrder = 11,
                samplePoint = 0.365f to 0.448f,
                geometry = RegionGeometry.Oval(
                    left = 0.268f,
                    top = 0.368f,
                    right = 0.482f,
                    bottom = 0.522f
                )
            ),
            // 13. Right Cheek Patch
            ColoringRegion(
                id = "cheek_right",
                displayName = "Right Cheek",
                zOrder = 11,
                samplePoint = 0.635f to 0.448f,
                geometry = RegionGeometry.Oval(
                    left = 0.518f,
                    top = 0.368f,
                    right = 0.732f,
                    bottom = 0.522f
                )
            ),
            // 14. Left Eye
            ColoringRegion(
                id = "eye_left",
                displayName = "Left Eye",
                zOrder = 12,
                samplePoint = 0.390f to 0.318f,
                geometry = RegionGeometry.Circle(
                    cx = 0.390f,
                    cy = 0.318f,
                    radius = 0.036f
                )
            ),
            // 15. Right Eye
            ColoringRegion(
                id = "eye_right",
                displayName = "Right Eye",
                zOrder = 12,
                samplePoint = 0.610f to 0.318f,
                geometry = RegionGeometry.Circle(
                    cx = 0.610f,
                    cy = 0.318f,
                    radius = 0.036f
                )
            ),
            // 16. Button Fox Nose
            ColoringRegion(
                id = "nose",
                displayName = "Nose",
                zOrder = 13,
                samplePoint = 0.500f to 0.422f,
                geometry = RegionGeometry.Circle(
                    cx = 0.500f,
                    cy = 0.422f,
                    radius = 0.035f
                )
            )
        ),
        decorativeOutlines = listOf(
            DecorativeStroke(
                start = 0.460f to 0.475f,
                segments = listOf(CurveSegment.QuadTo(0.500f, 0.505f, 0.540f, 0.475f)),
                strokeWidthFraction = 0.008f
            ),
            DecorativeStroke(
                start = 0.360f to 0.268f,
                segments = listOf(CurveSegment.QuadTo(0.390f, 0.252f, 0.420f, 0.268f)),
                strokeWidthFraction = 0.007f
            ),
            DecorativeStroke(
                start = 0.580f to 0.268f,
                segments = listOf(CurveSegment.QuadTo(0.610f, 0.252f, 0.640f, 0.268f)),
                strokeWidthFraction = 0.007f
            ),
            DecorativeStroke(
                start = 0.355f to 0.855f,
                segments = listOf(CurveSegment.LineTo(0.355f, 0.880f)),
                strokeWidthFraction = 0.007f
            ),
            DecorativeStroke(
                start = 0.400f to 0.855f,
                segments = listOf(CurveSegment.LineTo(0.400f, 0.880f)),
                strokeWidthFraction = 0.007f
            ),
            DecorativeStroke(
                start = 0.580f to 0.855f,
                segments = listOf(CurveSegment.LineTo(0.580f, 0.880f)),
                strokeWidthFraction = 0.007f
            ),
            DecorativeStroke(
                start = 0.625f to 0.855f,
                segments = listOf(CurveSegment.LineTo(0.625f, 0.880f)),
                strokeWidthFraction = 0.007f
            )
        ),
        fixedAccents = listOf(
            FixedAccentShape(cx = 0.395f, cy = 0.320f, radius = 0.018f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.388f, cy = 0.312f, radius = 0.007f, colorArgb = Color.White.toArgb()),
            FixedAccentShape(cx = 0.605f, cy = 0.320f, radius = 0.018f, colorArgb = Color(0xFF2B1B17).toArgb()),
            FixedAccentShape(cx = 0.598f, cy = 0.312f, radius = 0.007f, colorArgb = Color.White.toArgb())
        )
    )
}

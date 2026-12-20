package com.example.coloring

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure Kotlin geometric description of an enclosed region in normalized [0f..1f] space.
 * Supports crisp resolution-independent Compose rendering and deterministic mask rasterization.
 */
sealed interface RegionGeometry {
    data class Circle(
        val cx: Float,
        val cy: Float,
        val radius: Float
    ) : RegionGeometry

    data class Oval(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float
    ) : RegionGeometry

    data class Polygon(
        val points: List<Pair<Float, Float>>
    ) : RegionGeometry

    data class ScallopedCircle(
        val cx: Float,
        val cy: Float,
        val innerRadius: Float,
        val outerRadius: Float,
        val scallops: Int
    ) : RegionGeometry

    data class ClosedCurve(
        val start: Pair<Float, Float>,
        val segments: List<CurveSegment>
    ) : RegionGeometry
}

@Immutable
sealed interface CurveSegment {
    @Immutable
    data class LineTo(val x: Float, val y: Float) : CurveSegment
    @Immutable
    data class QuadTo(val cx: Float, val cy: Float, val x: Float, val y: Float) : CurveSegment
    @Immutable
    data class CubicTo(
        val c1x: Float,
        val c1y: Float,
        val c2x: Float,
        val c2y: Float,
        val x: Float,
        val y: Float
    ) : CurveSegment
}

data class DecorativeStroke(
    val segments: List<CurveSegment>,
    val start: Pair<Float, Float>,
    val strokeWidthFraction: Float = 0.008f
)

data class ColoringRegion(
    val id: String,
    val displayName: String,
    val geometry: RegionGeometry,
    val zOrder: Int,
    val samplePoint: Pair<Float, Float>,
    val isFillable: Boolean = true,
    val defaultColorArgb: Int = Color.White.toArgb()
)

data class ColoringIllustration(
    val id: String,
    val title: String,
    val outlineStrokeFraction: Float = 0.011f,
    val regions: List<ColoringRegion>,
    val decorativeOutlines: List<DecorativeStroke> = emptyList(),
    val fixedAccents: List<FixedAccentShape> = emptyList()
) {
    val fillableRegions: List<ColoringRegion>
        get() = regions.filter { it.isFillable }
}

@Immutable
data class FixedAccentShape(
    val cx: Float,
    val cy: Float,
    val radius: Float,
    val colorArgb: Int
)

fun RegionGeometry.toComposePath(width: Float, height: Float): Path {
    val path = Path()
    when (this) {
        is RegionGeometry.Circle -> {
            val r = radius * minOf(width, height)
            val x = cx * width
            val y = cy * height
            path.addOval(Rect(x - r, y - r, x + r, y + r))
        }
        is RegionGeometry.Oval -> {
            path.addOval(Rect(left * width, top * height, right * width, bottom * height))
        }
        is RegionGeometry.Polygon -> {
            if (points.isNotEmpty()) {
                path.moveTo(points[0].first * width, points[0].second * height)
                for (i in 1 until points.size) {
                    path.lineTo(points[i].first * width, points[i].second * height)
                }
                path.close()
            }
        }
        is RegionGeometry.ScallopedCircle -> {
            val minDim = minOf(width, height)
            val centerX = cx * width
            val centerY = cy * height
            val rIn = innerRadius * minDim
            val rOut = outerRadius * minDim
            val steps = scallops.coerceAtLeast(4)
            val stepAngle = (2.0 * PI) / steps
            val firstAngle = -PI / 2.0
            path.moveTo(
                centerX + (rIn * cos(firstAngle)).toFloat(),
                centerY + (rIn * sin(firstAngle)).toFloat()
            )
            for (i in 0 until steps) {
                val a1 = firstAngle + i * stepAngle
                val aMid = a1 + stepAngle * 0.5
                val a2 = a1 + stepAngle
                val ctrlX = centerX + (rOut * cos(aMid)).toFloat()
                val ctrlY = centerY + (rOut * sin(aMid)).toFloat()
                val endX = centerX + (rIn * cos(a2)).toFloat()
                val endY = centerY + (rIn * sin(a2)).toFloat()
                path.quadraticTo(ctrlX, ctrlY, endX, endY)
            }
            path.close()
        }
        is RegionGeometry.ClosedCurve -> {
            path.moveTo(start.first * width, start.second * height)
            for (seg in segments) {
                when (seg) {
                    is CurveSegment.LineTo -> path.lineTo(seg.x * width, seg.y * height)
                    is CurveSegment.QuadTo -> path.quadraticTo(
                        seg.cx * width,
                        seg.cy * height,
                        seg.x * width,
                        seg.y * height
                    )
                    is CurveSegment.CubicTo -> path.cubicTo(
                        seg.c1x * width,
                        seg.c1y * height,
                        seg.c2x * width,
                        seg.c2y * height,
                        seg.x * width,
                        seg.y * height
                    )
                }
            }
            path.close()
        }
    }
    return path
}

fun DecorativeStroke.toComposePath(width: Float, height: Float): Path {
    val path = Path()
    path.moveTo(start.first * width, start.second * height)
    for (seg in segments) {
        when (seg) {
            is CurveSegment.LineTo -> path.lineTo(seg.x * width, seg.y * height)
            is CurveSegment.QuadTo -> path.quadraticTo(
                seg.cx * width,
                seg.cy * height,
                seg.x * width,
                seg.y * height
            )
            is CurveSegment.CubicTo -> path.cubicTo(
                seg.c1x * width,
                seg.c1y * height,
                seg.c2x * width,
                seg.c2y * height,
                seg.x * width,
                seg.y * height
            )
        }
    }
    return path
}

/**
 * Pre-sampled hit tester avoiding per-pixel allocations during RegionMask rasterization.
 */
fun interface RegionHitTester {
    fun contains(nx: Float, ny: Float): Boolean
}

fun RegionGeometry.toHitTester(): RegionHitTester {
    return when (this) {
        is RegionGeometry.Circle -> {
            val rSq = radius * radius
            RegionHitTester { nx, ny ->
                val dx = nx - cx
                val dy = ny - cy
                (dx * dx + dy * dy) <= rSq
            }
        }
        is RegionGeometry.Oval -> {
            val rx = (right - left) * 0.5f
            val ry = (bottom - top) * 0.5f
            if (rx <= 0f || ry <= 0f) {
                RegionHitTester { _, _ -> false }
            } else {
                val invRx = 1f / rx
                val invRy = 1f / ry
                val ecx = (left + right) * 0.5f
                val ecy = (top + bottom) * 0.5f
                RegionHitTester { nx, ny ->
                    val dx = (nx - ecx) * invRx
                    val dy = (ny - ecy) * invRy
                    (dx * dx + dy * dy) <= 1f
                }
            }
        }
        is RegionGeometry.Polygon -> {
            val xs = FloatArray(points.size) { points[it].first }
            val ys = FloatArray(points.size) { points[it].second }
            RegionHitTester { nx, ny -> pointInPolygonArrays(nx, ny, xs, ys) }
        }
        is RegionGeometry.ScallopedCircle -> {
            val (xs, ys) = sampleScallopedBoundaryArrays(cx, cy, innerRadius, outerRadius, scallops)
            RegionHitTester { nx, ny -> pointInPolygonArrays(nx, ny, xs, ys) }
        }
        is RegionGeometry.ClosedCurve -> {
            val (xs, ys) = sampleClosedCurveBoundaryArrays(start, segments)
            RegionHitTester { nx, ny -> pointInPolygonArrays(nx, ny, xs, ys) }
        }
    }
}

/**
 * Pure Kotlin point-in-geometry check matching the exact region geometries.
 */
fun RegionGeometry.containsNormalized(nx: Float, ny: Float): Boolean {
    return toHitTester().contains(nx, ny)
}

private fun sampleScallopedBoundaryArrays(
    cx: Float,
    cy: Float,
    innerRadius: Float,
    outerRadius: Float,
    scallops: Int
): Pair<FloatArray, FloatArray> {
    val steps = scallops.coerceAtLeast(4)
    val total = steps * 8
    val xs = FloatArray(total)
    val ys = FloatArray(total)
    val stepAngle = (2.0 * PI) / steps
    val firstAngle = -PI / 2.0
    var idx = 0
    for (i in 0 until steps) {
        val a1 = firstAngle + i * stepAngle
        val aMid = a1 + stepAngle * 0.5
        val a2 = a1 + stepAngle
        val x0 = cx + (innerRadius * cos(a1)).toFloat()
        val y0 = cy + (innerRadius * sin(a1)).toFloat()
        val ctrlX = cx + (outerRadius * cos(aMid)).toFloat()
        val ctrlY = cy + (outerRadius * sin(aMid)).toFloat()
        val x2 = cx + (innerRadius * cos(a2)).toFloat()
        val y2 = cy + (innerRadius * sin(a2)).toFloat()
        for (s in 0 until 8) {
            val t = s / 8f
            val inv = 1f - t
            xs[idx] = inv * inv * x0 + 2f * inv * t * ctrlX + t * t * x2
            ys[idx] = inv * inv * y0 + 2f * inv * t * ctrlY + t * t * y2
            idx++
        }
    }
    return xs to ys
}

private fun sampleClosedCurveBoundaryArrays(
    start: Pair<Float, Float>,
    segments: List<CurveSegment>
): Pair<FloatArray, FloatArray> {
    var pointCount = 1
    for (seg in segments) {
        pointCount += when (seg) {
            is CurveSegment.LineTo -> 1
            is CurveSegment.QuadTo -> 10
            is CurveSegment.CubicTo -> 12
        }
    }
    val xs = FloatArray(pointCount)
    val ys = FloatArray(pointCount)
    var curX = start.first
    var curY = start.second
    var idx = 0
    xs[idx] = curX
    ys[idx] = curY
    idx++
    for (seg in segments) {
        when (seg) {
            is CurveSegment.LineTo -> {
                curX = seg.x
                curY = seg.y
                xs[idx] = curX
                ys[idx] = curY
                idx++
            }
            is CurveSegment.QuadTo -> {
                for (s in 1..10) {
                    val t = s / 10f
                    val inv = 1f - t
                    xs[idx] = inv * inv * curX + 2f * inv * t * seg.cx + t * t * seg.x
                    ys[idx] = inv * inv * curY + 2f * inv * t * seg.cy + t * t * seg.y
                    idx++
                }
                curX = seg.x
                curY = seg.y
            }
            is CurveSegment.CubicTo -> {
                for (s in 1..12) {
                    val t = s / 12f
                    val inv = 1f - t
                    xs[idx] = inv * inv * inv * curX +
                        3f * inv * inv * t * seg.c1x +
                        3f * inv * t * t * seg.c2x +
                        t * t * t * seg.x
                    ys[idx] = inv * inv * inv * curY +
                        3f * inv * inv * t * seg.c1y +
                        3f * inv * t * t * seg.c2y +
                        t * t * t * seg.y
                    idx++
                }
                curX = seg.x
                curY = seg.y
            }
        }
    }
    return xs to ys
}

private fun pointInPolygonArrays(x: Float, y: Float, xs: FloatArray, ys: FloatArray): Boolean {
    val n = xs.size
    if (n < 3) return false
    var inside = false
    var j = n - 1
    for (i in 0 until n) {
        val xi = xs[i]
        val yi = ys[i]
        val xj = xs[j]
        val yj = ys[j]
        val intersects = ((yi > y) != (yj > y)) &&
            (x < (xj - xi) * (y - yi) / ((yj - yi).takeIf { it != 0f } ?: 1e-6f) + xi)
        if (intersects) inside = !inside
        j = i
    }
    return inside
}

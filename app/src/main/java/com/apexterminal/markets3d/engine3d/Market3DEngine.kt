package com.apexterminal.markets3d.engine3d

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    fun length(): Float = sqrt(x * x + y * y + z * z)
    fun normalized(): Vec3 {
        val len = length()
        return if (len > 1e-6f) Vec3(x / len, y / len, z / len) else Vec3(0f, 1f, 0f)
    }
    fun dot(o: Vec3): Float = x * o.x + y * o.y + z * o.z
    fun cross(o: Vec3): Vec3 = Vec3(
        y * o.z - z * o.y,
        z * o.x - x * o.z,
        x * o.y - y * o.x
    )
}

data class ProjectedPoint(
    val x: Float,
    val y: Float,
    val depth: Float,
    val scale: Float,
    val rotated: Vec3
) {
    val offset: Offset get() = Offset(x, y)
}

data class Camera3D(
    val yawRad: Float = 0.65f,
    val pitchRad: Float = 0.48f,
    val distance: Float = 6.2f,
    val fovScale: Float = 1.15f
) {
    private val cosY = cos(yawRad)
    private val sinY = sin(yawRad)
    private val cosP = cos(pitchRad)
    private val sinP = sin(pitchRad)

    fun rotate(v: Vec3): Vec3 {
        // Yaw around Y axis
        val x1 = v.x * cosY + v.z * sinY
        val z1 = -v.x * sinY + v.z * cosY
        // Pitch around X axis
        val y2 = v.y * cosP - z1 * sinP
        val z2 = v.y * sinP + z1 * cosP
        return Vec3(x1, y2, z2)
    }

    fun project(v: Vec3, width: Float, height: Float): ProjectedPoint {
        val r = rotate(v)
        val zCam = (distance - r.z).coerceAtLeast(0.6f)
        val minDim = min(width, height)
        val scale = (minDim * fovScale) / zCam
        val sx = width * 0.5f + r.x * scale
        val sy = height * 0.52f - r.y * scale
        return ProjectedPoint(sx, sy, r.z, scale, r)
    }
}

data class Quad3D(
    val vertices: List<Vec3>,
    val baseColor: Color,
    val strokeColor: Color? = null,
    val strokeWidth: Float = 1f,
    val tag: String? = null
)

data class HitTarget3D(
    val id: String,
    val center: Offset,
    val radius: Float,
    val depth: Float
)

/**
 * Hardware-accelerated 3D projection, lighting, and painter's-algorithm renderer
 * for interactive financial globes, volumetric stock skylines, 3D candlesticks,
 * and 3D Treasury yield surfaces.
 */
object Engine3D {

    private val lightDir = Vec3(0.45f, 0.85f, 0.55f).normalized()

    fun latLonToSphere(latDeg: Double, lonDeg: Double, radius: Float): Vec3 {
        val lat = (latDeg * PI / 180.0).toFloat()
        val lon = (lonDeg * PI / 180.0).toFloat()
        val cosLat = cos(lat)
        val x = radius * cosLat * sin(lon)
        val y = radius * sin(lat)
        val z = radius * cosLat * cos(lon)
        return Vec3(x, y, z)
    }

    fun shadeColor(base: Color, normal: Vec3, ambient: Float = 0.42f): Color {
        val intensity = (ambient + (1f - ambient) * max(0f, normal.normalized().dot(lightDir)))
            .coerceIn(0.22f, 1.25f)
        return Color(
            red = (base.red * intensity).coerceIn(0f, 1f),
            green = (base.green * intensity).coerceIn(0f, 1f),
            blue = (base.blue * intensity).coerceIn(0f, 1f),
            alpha = base.alpha
        )
    }

    /**
     * Generates the 6 outward-oriented quads of an axis-aligned 3D prism/tower.
     */
    fun buildPrismQuads(
        cx: Float,
        cz: Float,
        yBottom: Float,
        yTop: Float,
        halfW: Float,
        halfD: Float,
        color: Color,
        edgeColor: Color,
        tag: String? = null
    ): List<Quad3D> {
        val y0 = min(yBottom, yTop)
        val y1 = max(yBottom, yTop)
        val p000 = Vec3(cx - halfW, y0, cz - halfD)
        val p100 = Vec3(cx + halfW, y0, cz - halfD)
        val p101 = Vec3(cx + halfW, y0, cz + halfD)
        val p001 = Vec3(cx - halfW, y0, cz + halfD)

        val p010 = Vec3(cx - halfW, y1, cz - halfD)
        val p110 = Vec3(cx + halfW, y1, cz - halfD)
        val p111 = Vec3(cx + halfW, y1, cz + halfD)
        val p011 = Vec3(cx - halfW, y1, cz + halfD)

        val topAccent = Color(
            red = (color.red * 1.22f).coerceIn(0f, 1f),
            green = (color.green * 1.22f).coerceIn(0f, 1f),
            blue = (color.blue * 1.22f).coerceIn(0f, 1f),
            alpha = color.alpha
        )

        return listOf(
            // Top cap
            Quad3D(listOf(p010, p110, p111, p011), topAccent, edgeColor, 1.4f, tag),
            // Front (+Z)
            Quad3D(listOf(p001, p101, p111, p011), color, edgeColor.copy(alpha = 0.45f), 0.9f, tag),
            // Back (-Z)
            Quad3D(listOf(p100, p000, p010, p110), color, edgeColor.copy(alpha = 0.45f), 0.9f, tag),
            // Right (+X)
            Quad3D(listOf(p101, p100, p110, p111), color, edgeColor.copy(alpha = 0.45f), 0.9f, tag),
            // Left (-X)
            Quad3D(listOf(p000, p001, p011, p010), color, edgeColor.copy(alpha = 0.45f), 0.9f, tag)
        )
    }

    /**
     * Depth-sorts and draws a batch of 3D quads using camera-space painter's algorithm with directional shading.
     */
    fun DrawScope.renderSortedQuads(
        quads: List<Quad3D>,
        camera: Camera3D
    ) {
        data class ProjectedQuad(
            val points: List<ProjectedPoint>,
            val avgDepth: Float,
            val fill: Color,
            val stroke: Color?,
            val strokeWidth: Float
        )

        val projected = ArrayList<ProjectedQuad>(quads.size)
        for (q in quads) {
            if (q.vertices.size < 3) continue
            val pts = q.vertices.map { camera.project(it, size.width, size.height) }
            val r0 = pts[0].rotated
            val r1 = pts[1].rotated
            val r2 = pts[2].rotated
            val normal = (r1 - r0).cross(r2 - r0)
            // Compute average depth (smaller z = farther from camera in right-handed camera space)
            val avgZ = pts.sumOf { it.depth.toDouble() }.toFloat() / pts.size
            val lit = shadeColor(q.baseColor, Vec3(normal.x, kotlin.math.abs(normal.y) + 0.35f, kotlin.math.abs(normal.z) + 0.25f))
            projected.add(ProjectedQuad(pts, avgZ, lit, q.strokeColor, q.strokeWidth))
        }

        // Painter's algorithm: farthest first (lowest depth first)
        projected.sortBy { it.avgDepth }

        for (pq in projected) {
            val path = Path().apply {
                moveTo(pq.points[0].x, pq.points[0].y)
                for (i in 1 until pq.points.size) {
                    lineTo(pq.points[i].x, pq.points[i].y)
                }
                close()
            }
            drawPath(path, color = pq.fill)
            if (pq.stroke != null) {
                drawPath(path, color = pq.stroke, style = Stroke(width = pq.strokeWidth))
            }
        }
    }

    /**
     * Draws a glowing 3D perspective floor grid at y = floorY.
     */
    fun DrawScope.drawGridFloor3D(
        camera: Camera3D,
        halfExtentX: Float,
        halfExtentZ: Float,
        divisions: Int = 8,
        floorY: Float = -0.8f,
        lineColor: Color = Color(0xFF1A2D4A)
    ) {
        for (i in 0..divisions) {
            val t = -1f + 2f * i / divisions.toFloat()
            val x = t * halfExtentX
            val z = t * halfExtentZ
            val a1 = camera.project(Vec3(x, floorY, -halfExtentZ), size.width, size.height)
            val a2 = camera.project(Vec3(x, floorY, halfExtentZ), size.width, size.height)
            drawLine(lineColor, a1.offset, a2.offset, strokeWidth = 1.1f)

            val b1 = camera.project(Vec3(-halfExtentX, floorY, z), size.width, size.height)
            val b2 = camera.project(Vec3(halfExtentX, floorY, z), size.width, size.height)
            drawLine(lineColor, b1.offset, b2.offset, strokeWidth = 1.1f)
        }
    }
}

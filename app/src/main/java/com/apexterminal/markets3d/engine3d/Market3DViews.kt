package com.apexterminal.markets3d.engine3d

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apexterminal.markets3d.data.CandleBar
import com.apexterminal.markets3d.data.MarketQuote
import com.apexterminal.markets3d.data.MarketRegion
import com.apexterminal.markets3d.engine3d.Engine3D.drawGridFloor3D
import com.apexterminal.markets3d.engine3d.Engine3D.renderSortedQuads
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private val BullEmerald = Color(0xFF00E676)
private val BearCrimson = Color(0xFFFF3B5C)
private val TerminalAmber = Color(0xFFFF9F0A)
private val HoloCyan = Color(0xFF00E5FF)
private val SpaceBg = Color(0xFF04070D)

/**
 * 1) INTERACTIVE 3D GLOBAL MARKET GLOBE
 * Displays live Americas, Europe, and Asia-Pacific benchmark indices as glowing 3D spires
 * pinned to their real world exchange coordinates. Drag to orbit, pinch to zoom, tap any spire!
 */
@Composable
fun GlobalMarketGlobe3D(
    indices: List<MarketQuote>,
    modifier: Modifier = Modifier,
    height: Dp = 330.dp,
    onSelectIndex: (MarketQuote) -> Unit
) {
    var yaw by remember { mutableFloatStateOf(1.15f) } // Starts facing Americas/Atlantic
    var pitch by remember { mutableFloatStateOf(0.32f) }
    var distance by remember { mutableFloatStateOf(4.25f) }
    var autoOrbit by remember { mutableStateOf(true) }
    var hitTargets by remember { mutableStateOf<List<Pair<MarketQuote, HitTarget3D>>>(emptyList()) }

    val pulseTransition = rememberInfiniteTransition(label = "globePulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulseVal"
    )

    LaunchedEffect(autoOrbit) {
        while (autoOrbit) {
            delay(16L)
            yaw += 0.0055f
        }
    }

    val geoIndices = remember(indices) {
        indices.filter { !it.lat.isNaN() && !it.lon.isNaN() && it.hasLivePrice }
    }

    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 24f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setShadowLayer(4f, 0f, 1f, android.graphics.Color.BLACK)
        }
    }
    val subPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 20f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            setShadowLayer(3f, 0f, 1f, android.graphics.Color.BLACK)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF0C182D), SpaceBg),
                    radius = 900f
                )
            )
            .border(1.dp, Color(0xFF1D3354), RoundedCornerShape(16.dp))
    ) {
        // Quick 3D Camera Focus Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "3D GLOBAL EXCHANGE GLOBE",
                color = HoloCyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CameraPresetChip("AMER") { autoOrbit = false; yaw = 1.32f; pitch = 0.35f }
                CameraPresetChip("EU") { autoOrbit = false; yaw = -0.10f; pitch = 0.62f }
                CameraPresetChip("ASIA") { autoOrbit = false; yaw = -2.18f; pitch = 0.34f }
                CameraPresetChip(if (autoOrbit) "SPIN ON" else "SPIN OFF", active = autoOrbit) {
                    autoOrbit = !autoOrbit
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        autoOrbit = false
                        yaw += pan.x * 0.0085f
                        pitch = (pitch + pan.y * 0.0085f).coerceIn(-1.15f, 1.15f)
                        distance = (distance / zoom).coerceIn(2.7f, 6.5f)
                    }
                }
                .pointerInput(geoIndices) {
                    detectTapGestures { tapOffset ->
                        val hit = hitTargets
                            .filter { hypot(tapOffset.x - it.second.center.x, tapOffset.y - it.second.center.y) <= it.second.radius }
                            .maxByOrNull { it.second.depth }
                        if (hit != null) {
                            onSelectIndex(hit.first)
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val camera = Camera3D(yawRad = yaw, pitchRad = pitch, distance = distance, fovScale = 1.25f)
                val radius = 1.48f

                // Outer holographic atmosphere halo
                val centerProj = camera.project(Vec3(0f, 0f, 0f), size.width, size.height)
                val rimRadius = radius * centerProj.scale * 1.08f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x2800E5FF), Color(0x0D0B4F6C), Color.Transparent),
                        center = centerProj.offset,
                        radius = rimRadius * 1.25f
                    ),
                    radius = rimRadius * 1.25f,
                    center = centerProj.offset
                )
                drawCircle(
                    color = Color(0xFF0A1424),
                    radius = radius * centerProj.scale * 0.99f,
                    center = centerProj.offset
                )

                // Latitude parallels
                for (latDeg in listOf(-60.0, -30.0, 0.0, 30.0, 60.0)) {
                    val path = Path()
                    val isEq = latDeg == 0.0
                    var prevVisible = false
                    for (step in 0..72) {
                        val lonDeg = -180.0 + step * 5.0
                        val p = camera.project(Engine3D.latLonToSphere(latDeg, lonDeg, radius), size.width, size.height)
                        val visible = p.depth >= -0.15f
                        if (visible) {
                            if (!prevVisible) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                        }
                        prevVisible = visible
                    }
                    drawPath(
                        path = path,
                        color = if (isEq) HoloCyan.copy(alpha = 0.42f) else Color(0xFF1A365D).copy(alpha = 0.55f),
                        style = Stroke(width = if (isEq) 1.8f else 1.0f)
                    )
                }

                // Longitude meridians
                for (lonDeg in -180 until 180 step 20) {
                    val path = Path()
                    var prevVisible = false
                    for (step in 0..36) {
                        val latDeg = -90.0 + step * 5.0
                        val p = camera.project(Engine3D.latLonToSphere(latDeg, lonDeg.toDouble(), radius), size.width, size.height)
                        val visible = p.depth >= -0.12f
                        if (visible) {
                            if (!prevVisible) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                        }
                        prevVisible = visible
                    }
                    drawPath(
                        path = path,
                        color = Color(0xFF1A365D).copy(alpha = 0.45f),
                        style = Stroke(width = 1.0f)
                    )
                }

                // Outer sphere rim stroke
                drawCircle(
                    color = HoloCyan.copy(alpha = 0.45f),
                    radius = radius * centerProj.scale,
                    center = centerProj.offset,
                    style = Stroke(width = 2.0f)
                )

                // Render geo-pinned live market spires sorted back-to-front
                data class SpireDraw(
                    val quote: MarketQuote,
                    val base: ProjectedPoint,
                    val tip: ProjectedPoint,
                    val isFront: Boolean
                )

                val spires = geoIndices.map { q ->
                    val pct = if (q.changePercent.isNaN()) 0.0 else q.changePercent
                    val spireHeight = (0.14f + (abs(pct).toFloat() * 0.16f)).coerceIn(0.14f, 0.72f)
                    val baseVec = Engine3D.latLonToSphere(q.lat, q.lon, radius)
                    val tipVec = Engine3D.latLonToSphere(q.lat, q.lon, radius + spireHeight)
                    val baseP = camera.project(baseVec, size.width, size.height)
                    val tipP = camera.project(tipVec, size.width, size.height)
                    SpireDraw(q, baseP, tipP, baseP.depth > 0.08f)
                }.sortedBy { it.base.depth }

                val newHits = ArrayList<Pair<MarketQuote, HitTarget3D>>(spires.size)

                for (s in spires) {
                    val color = if (s.quote.isPositive) BullEmerald else BearCrimson
                    val alpha = if (s.isFront) 1f else 0.22f

                    // Glowing spire beam
                    drawLine(
                        color = color.copy(alpha = alpha * 0.35f),
                        start = s.base.offset,
                        end = s.tip.offset,
                        strokeWidth = if (s.isFront) 11f else 4f
                    )
                    drawLine(
                        color = color.copy(alpha = alpha),
                        start = s.base.offset,
                        end = s.tip.offset,
                        strokeWidth = if (s.isFront) 4.2f else 2f
                    )
                    // Base anchor ring & pulsing beacon tip
                    drawCircle(color.copy(alpha = alpha * 0.7f), radius = if (s.isFront) 5f else 2.5f, center = s.base.offset)
                    if (s.isFront) {
                        drawCircle(color.copy(alpha = 0.28f * pulse), radius = 14f * pulse + 4f, center = s.tip.offset)
                        drawCircle(Color.White, radius = 3.8f, center = s.tip.offset)

                        newHits.add(
                            s.quote to HitTarget3D(
                                id = s.quote.uniqueKey,
                                center = s.tip.offset,
                                radius = 44f,
                                depth = s.tip.depth
                            )
                        )

                        // Floating HUD callout text for prominent front spires
                        val pctStr = if (!s.quote.changePercent.isNaN()) {
                            String.format(Locale.US, "%+.2f%%", s.quote.changePercent)
                        } else ""
                        labelPaint.color = android.graphics.Color.WHITE
                        subPaint.color = if (s.quote.isPositive) 0xFF00E676.toInt() else 0xFFFF3B5C.toInt()
                        drawContext.canvas.nativeCanvas.drawText(
                            s.quote.symbol,
                            s.tip.x + 9f,
                            s.tip.y - 4f,
                            labelPaint
                        )
                        drawContext.canvas.nativeCanvas.drawText(
                            pctStr,
                            s.tip.x + 9f,
                            s.tip.y + 18f,
                            subPaint
                        )
                    }
                }
                hitTargets = newHits
            }

            // Bottom subtle instruction overlay
            Text(
                text = "Drag to orbit 360° • Pinch to zoom • Tap any glowing market spire",
                color = Color(0xFF7B93B4),
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
            )
        }
    }
}

/**
 * 2) INTERACTIVE 3D MARKET SKYLINE HEATMAP (CITYSCAPE)
 * Renders live stocks in the chosen region as a 3D volumetric skyscraper grid.
 * Tower height = live move intensity, green/red lighting = live % change, tap any skyscraper to inspect!
 */
@Composable
fun MarketSkyline3D(
    stocks: List<MarketQuote>,
    regionTitle: String,
    modifier: Modifier = Modifier,
    height: Dp = 320.dp,
    onSelectStock: (MarketQuote) -> Unit
) {
    var yaw by remember { mutableFloatStateOf(0.68f) }
    var pitch by remember { mutableFloatStateOf(0.54f) }
    var distance by remember { mutableFloatStateOf(6.6f) }
    var hitTargets by remember { mutableStateOf<List<Pair<MarketQuote, HitTarget3D>>>(emptyList()) }

    val displayStocks = remember(stocks) { stocks.filter { it.hasLivePrice }.take(20) }

    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 22f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            setShadowLayer(4f, 0f, 1f, android.graphics.Color.BLACK)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.verticalGradient(listOf(Color(0xFF0A1220), SpaceBg))
            )
            .border(1.dp, Color(0xFF1D3354), RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "3D VOLUMETRIC SKYLINE • $regionTitle",
                color = TerminalAmber,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            CameraPresetChip("RESET 3D") {
                yaw = 0.68f; pitch = 0.54f; distance = 6.6f
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        yaw += pan.x * 0.0085f
                        pitch = (pitch + pan.y * 0.007f).coerceIn(0.18f, 1.15f)
                        distance = (distance / zoom).coerceIn(3.8f, 10.5f)
                    }
                }
                .pointerInput(displayStocks) {
                    detectTapGestures { tapOffset ->
                        val hit = hitTargets
                            .filter { hypot(tapOffset.x - it.second.center.x, tapOffset.y - it.second.center.y) <= it.second.radius }
                            .maxByOrNull { it.second.depth }
                        if (hit != null) onSelectStock(hit.first)
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val camera = Camera3D(yawRad = yaw, pitchRad = pitch, distance = distance, fovScale = 1.25f)
                val floorY = -0.95f
                drawGridFloor3D(camera, halfExtentX = 2.65f, halfExtentZ = 2.15f, divisions = 8, floorY = floorY)

                if (displayStocks.isEmpty()) return@Canvas

                val cols = 5
                val rows = ((displayStocks.size + cols - 1) / cols).coerceAtLeast(1)
                val maxAbsPct = displayStocks.maxOfOrNull { abs(if (it.changePercent.isNaN()) 0.0 else it.changePercent) }
                    ?.coerceAtLeast(1.5) ?: 3.0

                val allQuads = ArrayList<Quad3D>(displayStocks.size * 5)
                val topLabels = ArrayList<Triple<MarketQuote, ProjectedPoint, String>>()
                val newHits = ArrayList<Pair<MarketQuote, HitTarget3D>>()

                displayStocks.forEachIndexed { idx, q ->
                    val r = idx / cols
                    val c = idx % cols
                    val x = -2.0f + c * (4.0f / (cols - 1).coerceAtLeast(1))
                    val z = -1.35f + r * (2.7f / (rows - 1).coerceAtLeast(1))
                    val pct = if (q.changePercent.isNaN()) 0.0 else q.changePercent
                    val normMag = (abs(pct) / maxAbsPct).toFloat().coerceIn(0.08f, 1.0f)
                    val towerH = 0.25f + normMag * 1.95f
                    val halfFoot = (0.32f - (idx * 0.005f)).coerceIn(0.20f, 0.32f)

                    val baseColor = if (q.isPositive) {
                        Color(0xFF00C864).copy(alpha = 0.90f)
                    } else {
                        Color(0xFFE63050).copy(alpha = 0.90f)
                    }
                    val edgeColor = if (q.isPositive) BullEmerald else BearCrimson

                    allQuads.addAll(
                        Engine3D.buildPrismQuads(
                            cx = x,
                            cz = z,
                            yBottom = floorY,
                            yTop = floorY + towerH,
                            halfW = halfFoot,
                            halfD = halfFoot,
                            color = baseColor,
                            edgeColor = edgeColor,
                            tag = q.uniqueKey
                        )
                    )
                    val topCenter = camera.project(Vec3(x, floorY + towerH + 0.12f, z), size.width, size.height)
                    val midCenter = camera.project(Vec3(x, floorY + towerH * 0.55f, z), size.width, size.height)
                    newHits.add(q to HitTarget3D(q.uniqueKey, midCenter.offset, 38f, midCenter.depth))
                    val pctText = String.format(Locale.US, "%+.1f%%", pct)
                    topLabels.add(Triple(q, topCenter, pctText))
                }

                renderSortedQuads(allQuads, camera)

                // Draw floating labels on top of rendered towers
                for ((q, pt, pctStr) in topLabels.sortedBy { it.second.depth }) {
                    labelPaint.color = android.graphics.Color.WHITE
                    drawContext.canvas.nativeCanvas.drawText(q.symbol, pt.x, pt.y - 6f, labelPaint)
                    labelPaint.color = if (q.isPositive) 0xFF00E676.toInt() else 0xFFFF3B5C.toInt()
                    drawContext.canvas.nativeCanvas.drawText(pctStr, pt.x, pt.y + 16f, labelPaint)
                }
                hitTargets = newHits
            }

            Text(
                text = "Height = Live Momentum • Drag to Orbit • Tap Any Tower for Terminal",
                color = Color(0xFF7B93B4),
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
            )
        }
    }
}

/**
 * 3) INTERACTIVE 3D TREASURY YIELD CURVE SURFACE
 * Renders live 1M -> 30Y US Treasury yields as a 3D glowing ribbon & pillar array
 * with automatic 2Y-10Y recession inversion detection!
 */
@Composable
fun YieldCurve3DSurface(
    yieldQuotes: List<MarketQuote>,
    modifier: Modifier = Modifier,
    height: Dp = 285.dp
) {
    var yaw by remember { mutableFloatStateOf(0.52f) }
    var pitch by remember { mutableFloatStateOf(0.42f) }
    var distance by remember { mutableFloatStateOf(5.8f) }

    val orderedTenors = remember(yieldQuotes) {
        val order = listOf("US1M", "US3M", "US6M", "US1Y", "US2Y", "US5Y", "US10Y", "US30Y")
        order.mapNotNull { sym -> yieldQuotes.find { it.symbol == sym && it.hasLivePrice } }
    }

    val y2 = orderedTenors.find { it.symbol == "US2Y" }?.price
    val y10 = orderedTenors.find { it.symbol == "US10Y" }?.price
    val spreadBps = if (y2 != null && y10 != null) ((y10 - y2) * 100.0) else null
    val isInverted = spreadBps != null && spreadBps < 0.0

    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 22f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            setShadowLayer(4f, 0f, 1f, android.graphics.Color.BLACK)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF0C1424), SpaceBg)))
            .border(1.dp, Color(0xFF1D3354), RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "3D US TREASURY YIELD CURVE",
                color = TerminalAmber,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            if (spreadBps != null) {
                val badgeColor = if (isInverted) BearCrimson else BullEmerald
                Text(
                    text = String.format(Locale.US, "2Y-10Y: %+.0f bps (%s)", spreadBps, if (isInverted) "INVERTED" else "NORMAL"),
                    color = badgeColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(badgeColor.copy(alpha = 0.14f))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        yaw += pan.x * 0.008f
                        pitch = (pitch + pan.y * 0.007f).coerceIn(0.15f, 1.15f)
                        distance = (distance / zoom).coerceIn(3.8f, 9.0f)
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val camera = Camera3D(yawRad = yaw, pitchRad = pitch, distance = distance, fovScale = 1.25f)
                val floorY = -0.85f
                drawGridFloor3D(camera, halfExtentX = 2.5f, halfExtentZ = 1.3f, divisions = 7, floorY = floorY)

                if (orderedTenors.size < 2) return@Canvas

                val minY = (orderedTenors.minOf { it.price } - 0.35).coerceAtLeast(0.0)
                val maxY = orderedTenors.maxOf { it.price } + 0.35
                val range = (maxY - minY).coerceAtLeast(0.5)

                val n = orderedTenors.size
                val ribbonDepth = 0.65f
                val frontPts = ArrayList<Vec3>(n)
                val backPts = ArrayList<Vec3>(n)

                for (i in 0 until n) {
                    val x = -2.1f + (4.2f * i / (n - 1))
                    val norm = ((orderedTenors[i].price - minY) / range).toFloat()
                    val y = floorY + 0.25f + norm * 1.65f
                    frontPts.add(Vec3(x, y, ribbonDepth))
                    backPts.add(Vec3(x, y, -ribbonDepth))
                }

                // Build 3D extruded ribbon quads + drop walls
                val quads = ArrayList<Quad3D>()
                val surfaceColor = if (isInverted) Color(0xCCFF3B5C) else Color(0xCCFF9F0A)
                val wallColor = if (isInverted) Color(0x44FF3B5C) else Color(0x4400E5FF)

                for (i in 0 until n - 1) {
                    // Top yield surface patch
                    quads.add(
                        Quad3D(
                            vertices = listOf(backPts[i], backPts[i + 1], frontPts[i + 1], frontPts[i]),
                            baseColor = surfaceColor,
                            strokeColor = Color(0xFFFFD166),
                            strokeWidth = 1.5f
                        )
                    )
                    // Translucent front drop curtain to floor
                    quads.add(
                        Quad3D(
                            vertices = listOf(
                                Vec3(frontPts[i].x, floorY, ribbonDepth),
                                Vec3(frontPts[i + 1].x, floorY, ribbonDepth),
                                frontPts[i + 1],
                                frontPts[i]
                            ),
                            baseColor = wallColor,
                            strokeColor = HoloCyan.copy(alpha = 0.35f),
                            strokeWidth = 0.8f
                        )
                    )
                }

                renderSortedQuads(quads, camera)

                // Draw glowing tenor beacons and live % labels
                for (i in 0 until n) {
                    val q = orderedTenors[i]
                    val topP = camera.project(frontPts[i], size.width, size.height)
                    val floorP = camera.project(Vec3(frontPts[i].x, floorY, ribbonDepth), size.width, size.height)
                    drawLine(HoloCyan.copy(alpha = 0.55f), floorP.offset, topP.offset, strokeWidth = 1.8f)
                    drawCircle(TerminalAmber, radius = 5.5f, center = topP.offset)
                    drawCircle(Color.White, radius = 2.4f, center = topP.offset)

                    labelPaint.color = 0xFFFFD166.toInt()
                    drawContext.canvas.nativeCanvas.drawText(
                        String.format(Locale.US, "%.2f%%", q.price),
                        topP.x,
                        topP.y - 14f,
                        labelPaint
                    )
                    labelPaint.color = 0xFF94A3B8.toInt()
                    drawContext.canvas.nativeCanvas.drawText(
                        q.symbol.removePrefix("US"),
                        floorP.x,
                        floorP.y + 24f,
                        labelPaint
                    )
                }
            }
        }
    }
}

/**
 * 4) INTERACTIVE 3D VOLUMETRIC CANDLESTICK & VOLUME TERRAIN
 * Renders live OHLCV bars as rotatable 3D candlesticks with 3D high/low wicks,
 * 3D translucent volume pillars, and a floating 3D SMA-20 rail.
 */
@Composable
fun CandlestickTerrain3D(
    bars: List<CandleBar>,
    sma20: List<Double?>,
    modifier: Modifier = Modifier,
    height: Dp = 270.dp
) {
    var yaw by remember { mutableFloatStateOf(0.45f) }
    var pitch by remember { mutableFloatStateOf(0.36f) }
    var distance by remember { mutableFloatStateOf(5.8f) }

    val slice = remember(bars) {
        if (bars.size <= 38) bars else bars.takeLast(38)
    }
    val smaSlice = remember(sma20, bars) {
        if (sma20.size <= 38) sma20 else sma20.takeLast(38)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF0A111E), SpaceBg)))
            .border(1.dp, Color(0xFF1D3354), RoundedCornerShape(14.dp))
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    yaw += pan.x * 0.0085f
                    pitch = (pitch + pan.y * 0.007f).coerceIn(0.08f, 1.1f)
                    distance = (distance / zoom).coerceIn(3.6f, 9.2f)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val camera = Camera3D(yawRad = yaw, pitchRad = pitch, distance = distance, fovScale = 1.25f)
            val floorY = -0.95f
            drawGridFloor3D(camera, halfExtentX = 2.65f, halfExtentZ = 1.1f, divisions = 8, floorY = floorY)

            if (slice.size < 2) return@Canvas

            val minPrice = slice.minOf { it.low }
            val maxPrice = slice.maxOf { it.high }
            val priceRange = (maxPrice - minPrice).coerceAtLeast(1e-6)
            val maxVol = slice.maxOf { it.volume }.coerceAtLeast(1.0)

            fun mapPriceY(p: Double): Float = floorY + 0.35f + (((p - minPrice) / priceRange).toFloat() * 1.65f)

            val quads = ArrayList<Quad3D>(slice.size * 10)
            val n = slice.size
            val stepX = 4.6f / n.coerceAtLeast(1)
            val halfW = (stepX * 0.34f).coerceIn(0.025f, 0.09f)

            for (i in 0 until n) {
                val b = slice[i]
                val x = -2.3f + i * stepX
                val isUp = b.close >= b.open
                val bodyColor = if (isUp) BullEmerald.copy(alpha = 0.92f) else BearCrimson.copy(alpha = 0.92f)
                val edgeColor = if (isUp) Color(0xFF69F0AE) else Color(0xFFFF8096)

                val yO = mapPriceY(b.open)
                val yC = mapPriceY(b.close)
                val bodyLow = min(yO, yC)
                val bodyHigh = max(yO, yC).coerceAtLeast(bodyLow + 0.025f)

                // 3D Candlestick Body Prism (front lane z = 0.15)
                quads.addAll(
                    Engine3D.buildPrismQuads(
                        cx = x,
                        cz = 0.15f,
                        yBottom = bodyLow,
                        yTop = bodyHigh,
                        halfW = halfW,
                        halfD = halfW * 1.25f,
                        color = bodyColor,
                        edgeColor = edgeColor
                    )
                )

                // 3D Volume Depth Pillar (back lane z = -0.55)
                if (b.volume > 0.0) {
                    val volH = ((b.volume / maxVol).toFloat() * 0.65f).coerceAtLeast(0.03f)
                    quads.addAll(
                        Engine3D.buildPrismQuads(
                            cx = x,
                            cz = -0.55f,
                            yBottom = floorY,
                            yTop = floorY + volH,
                            halfW = halfW * 0.85f,
                            halfD = halfW * 0.85f,
                            color = (if (isUp) HoloCyan else TerminalAmber).copy(alpha = 0.32f),
                            edgeColor = (if (isUp) HoloCyan else TerminalAmber).copy(alpha = 0.55f)
                        )
                    )
                }
            }

            // Draw high-low 3D wicks first behind or alongside candles
            for (i in 0 until n) {
                val b = slice[i]
                val x = -2.3f + i * stepX
                val isUp = b.close >= b.open
                val pLow = camera.project(Vec3(x, mapPriceY(b.low), 0.15f), size.width, size.height)
                val pHigh = camera.project(Vec3(x, mapPriceY(b.high), 0.15f), size.width, size.height)
                drawLine(
                    color = (if (isUp) BullEmerald else BearCrimson).copy(alpha = 0.85f),
                    start = pLow.offset,
                    end = pHigh.offset,
                    strokeWidth = 2.0f
                )
            }

            renderSortedQuads(quads, camera)

            // Draw floating 3D SMA-20 trend rail
            val smaPath = Path()
            var started = false
            for (i in smaSlice.indices) {
                val v = smaSlice[i] ?: continue
                if (i >= n) break
                val x = -2.3f + i * stepX
                val pt = camera.project(Vec3(x, mapPriceY(v), 0.38f), size.width, size.height)
                if (!started) {
                    smaPath.moveTo(pt.x, pt.y)
                    started = true
                } else {
                    smaPath.lineTo(pt.x, pt.y)
                }
            }
            if (started) {
                drawPath(smaPath, color = HoloCyan, style = Stroke(width = 3.0f))
            }
        }

        Text(
            text = "3D OHLCV TERRAIN • DRAG TO ORBIT • CYAN = SMA20 • REAR = VOLUME",
            color = Color(0xFF7B93B4),
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 6.dp)
        )
    }
}

@Composable
private fun CameraPresetChip(
    label: String,
    active: Boolean = false,
    onClick: () -> Unit
) {
    val borderColor = if (active) HoloCyan else Color(0xFF284266)
    val bgColor = if (active) HoloCyan.copy(alpha = 0.18f) else Color(0xFF0E1A2B)
    val textColor = if (active) HoloCyan else Color(0xFFCBD5E1)
    Text(
        text = label,
        color = textColor,
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.Monospace,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 3.dp)
    )
}

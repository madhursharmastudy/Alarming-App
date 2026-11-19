package com.example.challenge

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ChallengeType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.hypot
import kotlin.random.Random

/**
 * 3-Stage Pattern Lock Challenge:
 * - Low: 6 dots (2 cols x 3 rows), 4-dot pattern, 45s.
 * - Moderate: 9 dots (3 cols x 3 rows), 6-dot pattern, 60s.
 * - Difficult: 12 dots (3 cols x 4 rows), 8-dot pattern, 90s.
 * Reference pattern card remains ALWAYS visible at top.
 * Precise segment-based hit detection without false neighbor triggers.
 */
class PatternLockChallengeActivity : BaseChallengeActivity() {

    private val gridColsState = MutableStateFlow(2)
    val gridCols = gridColsState.asStateFlow()

    private val gridRowsState = MutableStateFlow(3)
    val gridRows = gridRowsState.asStateFlow()

    private val targetPatternState = MutableStateFlow<List<Int>>(emptyList())
    val targetPattern = targetPatternState.asStateFlow()

    private val userPatternState = MutableStateFlow<List<Int>>(emptyList())
    val userPattern = userPatternState.asStateFlow()

    private val roundState = MutableStateFlow(1)
    val round = roundState.asStateFlow()

    private val roundTotalState = MutableStateFlow(2)
    val roundTotal = roundTotalState.asStateFlow()

    private val reverseState = MutableStateFlow(false)
    val reverse = reverseState.asStateFlow()

    private var roundLengths: List<Int> = listOf(4, 5)
    private var roundReverse: List<Boolean> = listOf(false, true)

    override fun getChallengeType(): ChallengeType = ChallengeType.PATTERN_LOCK

    override fun getStageTimeLimit(stage: Int): Int = when (stage) {
        1 -> 45  // Low: 45s
        2 -> 60  // Moderate: 60s
        3 -> 90  // Difficult: 90s
        else -> 45
    }

    override fun onStageStarted(stage: Int) {
        setupPattern(stage)
    }

    override fun onResetToStage1() {
        setupPattern(1)
    }

    // Low: 2 rounds, Moderate: 3 rounds, Difficult: 3 rounds. Some rounds must be drawn BACKWARDS.
    private fun setupPattern(stage: Int) {
        when (stage) {
            1 -> {
                gridColsState.value = 2; gridRowsState.value = 3
                roundLengths = listOf(4, 5); roundReverse = listOf(false, true)
            }
            2 -> {
                gridColsState.value = 3; gridRowsState.value = 3
                roundLengths = listOf(5, 6, 7); roundReverse = listOf(false, true, false)
            }
            else -> {
                gridColsState.value = 3; gridRowsState.value = 4
                roundLengths = listOf(7, 8, 10); roundReverse = listOf(true, false, true)
            }
        }
        roundTotalState.value = roundLengths.size
        roundState.value = 1
        startRound()
    }

    private fun startRound() {
        val index = roundState.value - 1
        val total = roundLengths.size
        val pattern = generateValidPattern(gridColsState.value, gridRowsState.value, roundLengths[index])
        reverseState.value = roundReverse[index]
        targetPatternState.value = pattern
        userPatternState.value = emptyList()
        setFeedbackMessage(
            if (roundReverse[index]) {
                "Round ${index + 1}/$total: draw it BACKWARDS (from ${pattern.size} down to 1)"
            } else {
                "Round ${index + 1}/$total: start at dot 1 and follow the numbers to ${pattern.size}"
            }
        )
    }

    // Clean, easy to read patterns: every step goes to a neighbouring dot (up, down, left, right
    // or diagonal) and two diagonal lines never cross each other (no confusing "X" shapes).
    private fun hasEdge(pattern: List<Int>, p: Int, q: Int): Boolean {
        for (i in 0 until pattern.size - 1) {
            val a = pattern[i]
            val b = pattern[i + 1]
            if ((a == p && b == q) || (a == q && b == p)) return true
        }
        return false
    }

    private fun generateValidPattern(cols: Int, rows: Int, length: Int): List<Int> {
        val totalDots = cols * rows
        repeat(200) {
            val pattern = mutableListOf(Random.nextInt(totalDots))
            while (pattern.size < length) {
                val current = pattern.last()
                val cx = current % cols
                val cy = current / cols
                val candidates = mutableListOf<Int>()
                for (dy in -1..1) {
                    for (dx in -1..1) {
                        if (dx == 0 && dy == 0) continue
                        val nx = cx + dx
                        val ny = cy + dy
                        if (nx !in 0 until cols || ny !in 0 until rows) continue
                        val next = ny * cols + nx
                        if (next in pattern) continue
                        if (dx != 0 && dy != 0) {
                            // The other diagonal of the same little square must not be used already
                            val p = cy * cols + (cx + dx)
                            val q = (cy + dy) * cols + cx
                            if (hasEdge(pattern, p, q)) continue
                        }
                        candidates.add(next)
                    }
                }
                if (candidates.isEmpty()) break
                pattern.add(candidates.random())
            }
            if (pattern.size == length) return pattern
        }
        // Practically unreachable fallback: simple left-to-right, top-to-bottom order
        return (0 until length.coerceAtMost(totalDots)).toList()
    }

    fun onUserPatternUpdated(pattern: List<Int>) {
        userPatternState.value = pattern
    }

    fun onUserPatternCompleted(pattern: List<Int>) {
        val target = targetPatternState.value
        val expected = if (reverseState.value) target.reversed() else target
        if (pattern.isNotEmpty() && pattern == expected) {
            if (roundState.value < roundTotalState.value) {
                roundState.value = roundState.value + 1
                startRound()
            } else {
                setFeedbackMessage("All rounds done! Stage completed!", isSuccess = true)
                completeCurrentStage()
            }
        } else {
            // A wrong pattern sends you back to round 1 with a brand new pattern
            roundState.value = 1
            startRound()
            setFeedbackMessage("Wrong! Back to round 1 with a new pattern", isError = true)
        }
    }

    fun clearDrawnPattern() {
        userPatternState.value = emptyList()
    }

    @Composable
    override fun ChallengeContent(modifier: Modifier) {
        val cols by gridCols.collectAsState()
        val rows by gridRows.collectAsState()
        val target by targetPattern.collectAsState()
        val user by userPattern.collectAsState()
        val stage by currentStage.collectAsState()
        val roundNow by round.collectAsState()
        val roundsAll by roundTotal.collectAsState()
        val backwards by reverse.collectAsState()

        PatternLockScreen(
            cols = cols,
            rows = rows,
            targetPattern = target,
            userPattern = user,
            currentStage = stage,
            round = roundNow,
            totalRounds = roundsAll,
            reverse = backwards,
            onPatternUpdate = { onUserPatternUpdated(it) },
            onPatternComplete = { onUserPatternCompleted(it) },
            onClear = { clearDrawnPattern() },
            modifier = modifier
        )
    }
}

@Composable
fun PatternLockScreen(
    cols: Int,
    rows: Int,
    targetPattern: List<Int>,
    userPattern: List<Int>,
    currentStage: Int,
    round: Int = 1,
    totalRounds: Int = 1,
    reverse: Boolean = false,
    onPatternUpdate: (List<Int>) -> Unit,
    onPatternComplete: (List<Int>) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    var touchPoint by remember { mutableStateOf<Offset?>(null) }
    val activeDrawnPattern = remember { mutableStateListOf<Int>() }

    // The reference is only shown for a few seconds, then it is hidden: draw it from memory
    var referenceVisible by remember(targetPattern) { mutableStateOf(true) }
    LaunchedEffect(targetPattern) {
        referenceVisible = true
        kotlinx.coroutines.delay(if (currentStage == 1) 3000L else if (currentStage == 2) 2000L else 1500L)
        referenceVisible = false
    }

    LaunchedEffect(userPattern) {
        if (userPattern.isEmpty()) {
            activeDrawnPattern.clear()
            touchPoint = null
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val totalW = maxWidth
        val totalH = maxHeight

        val availableCanvasH = (totalH - 128.dp).coerceAtLeast(160.dp)
        val canvasW = (totalW - 16.dp).coerceIn(160.dp, 320.dp)
        val canvasH = availableCanvasH.coerceIn(160.dp, 340.dp)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Reference Card: ALWAYS visible at the top showing target pattern
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .testTag("pattern_reference_card"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ),
                border = CardDefaults.outlinedCardBorder().copy(
                    brush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TARGET PATTERN (${targetPattern.size} DOTS)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Round $round/$totalRounds · " + (if (referenceVisible) "MEMORIZE" else "HIDDEN") + (if (reverse) " · draw it BACKWARDS" else " · draw it forward"),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .background(
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                                RoundedCornerShape(16.dp)
                            )
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                                RoundedCornerShape(16.dp)
                            )
                            .padding(4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (referenceVisible) {
                            MiniPatternReferenceCanvas(
                                cols = cols,
                                rows = rows,
                                targetPattern = targetPattern,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = "?",
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Interactive Drawing Grid (weight 1f, strictly non-scrollable)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier
                        .size(width = canvasW, height = canvasH)
                        .testTag("pattern_lock_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    ),
                    border = CardDefaults.outlinedCardBorder().copy(
                        brush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        InteractivePatternGridCanvas(
                            cols = cols,
                            rows = rows,
                            targetPattern = targetPattern,
                            activePattern = activeDrawnPattern.toList(),
                            currentTouch = touchPoint,
                            onDotConnected = { dot ->
                                if (activeDrawnPattern.size < targetPattern.size && !activeDrawnPattern.contains(dot)) {
                                    activeDrawnPattern.add(dot)
                                    onPatternUpdate(activeDrawnPattern.toList())
                                }
                            },
                            onTouchPointUpdate = { pt ->
                                touchPoint = pt
                            },
                            onResetTouch = {
                                activeDrawnPattern.clear()
                                touchPoint = null
                            },
                            onTouchEnd = {
                                if (activeDrawnPattern.isNotEmpty()) {
                                    touchPoint = null
                                    onPatternComplete(activeDrawnPattern.toList())
                                }
                            }
                        )
                    }
                }
            }

            // Bottom Action Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Connected: ${activeDrawnPattern.size} / ${targetPattern.size} dots",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                OutlinedButton(
                    onClick = {
                        activeDrawnPattern.clear()
                        touchPoint = null
                        onClear()
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("clear_pattern_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Clear", modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = "Clear", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun MiniPatternReferenceCanvas(
    cols: Int,
    rows: Int,
    targetPattern: List<Int>,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val dotInactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)

    Canvas(modifier = modifier) {
        val totalDots = cols * rows
        val width = size.width
        val height = size.height

        val dotCenters = List(totalDots) { index ->
            val c = index % cols
            val r = index / cols
            Offset(
                x = width * (c + 0.5f) / cols.toFloat(),
                y = height * (r + 0.5f) / rows.toFloat()
            )
        }

        if (targetPattern.size > 1) {
            val path = Path().apply {
                val start = dotCenters[targetPattern.first()]
                moveTo(start.x, start.y)
                for (i in 1 until targetPattern.size) {
                    val p = dotCenters[targetPattern[i]]
                    lineTo(p.x, p.y)
                }
            }

            drawPath(
                path = path,
                color = primaryColor,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        val radius = 3.5.dp.toPx()
        for (i in 0 until totalDots) {
            val center = dotCenters[i]
            val isTarget = targetPattern.contains(i)
            drawCircle(
                color = if (isTarget) primaryColor else dotInactiveColor,
                radius = if (isTarget) radius * 1.3f else radius,
                center = center
            )
        }
    }
}

@Composable
fun InteractivePatternGridCanvas(
    cols: Int,
    rows: Int,
    targetPattern: List<Int>,
    activePattern: List<Int>,
    currentTouch: Offset?,
    onDotConnected: (Int) -> Unit,
    onTouchPointUpdate: (Offset?) -> Unit,
    onResetTouch: () -> Unit,
    onTouchEnd: () -> Unit
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val dotInactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    val guideColor = MaterialTheme.colorScheme.onSurfaceVariant
    val startColor = MaterialTheme.colorScheme.tertiary
    val textColor = MaterialTheme.colorScheme.onSurface
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val textMeasurer = rememberTextMeasurer()

    // The gesture block below is started only once per grid size, so it must read the
    // LATEST pattern/callbacks through these states (not the values from the first composition).
    val latestPattern by rememberUpdatedState(activePattern)
    val latestOnDotConnected by rememberUpdatedState(onDotConnected)
    val latestOnTouchPointUpdate by rememberUpdatedState(onTouchPointUpdate)
    val latestOnResetTouch by rememberUpdatedState(onResetTouch)
    val latestOnTouchEnd by rememberUpdatedState(onTouchEnd)

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(cols, rows) {
                val totalDots = cols * rows
                fun hitRadiusPx(): Float {
                    val spacing = minOf(size.width / cols.toFloat(), size.height / rows.toFloat())
                    return (spacing * 0.30f).coerceIn(20.dp.toPx(), 36.dp.toPx())
                }

                detectDragGestures(
                    onDragStart = { offset ->
                        latestOnResetTouch()
                        latestOnTouchPointUpdate(offset)
                        // Check if touched directly on any dot
                        val dotCenters = computeDotCenters(size.width.toFloat(), size.height.toFloat(), cols, rows)
                        for (i in 0 until totalDots) {
                            if (hypot(offset.x - dotCenters[i].x, offset.y - dotCenters[i].y) <= hitRadiusPx()) {
                                latestOnDotConnected(i)
                                break
                            }
                        }
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val currentPos = change.position
                        latestOnTouchPointUpdate(currentPos)

                        val dotCenters = computeDotCenters(size.width.toFloat(), size.height.toFloat(), cols, rows)
                        val lastDot = latestPattern.lastOrNull()

                        if (lastDot == null) {
                            for (i in 0 until totalDots) {
                                if (hypot(currentPos.x - dotCenters[i].x, currentPos.y - dotCenters[i].y) <= hitRadiusPx()) {
                                    latestOnDotConnected(i)
                                    break
                                }
                            }
                        } else {
                            val lastCenter = dotCenters[lastDot]
                            // Precise Segment-to-Dot detection: find all unvisited dots crossed by the segment
                            val candidates = mutableListOf<Pair<Int, Float>>()
                            for (i in 0 until totalDots) {
                                if (!latestPattern.contains(i)) {
                                    val (dist, t) = distAndTToSegment(dotCenters[i], lastCenter, currentPos)
                                    if (dist <= hitRadiusPx()) {
                                        candidates.add(Pair(i, t))
                                    }
                                }
                            }
                            // Add in the exact order they are intersected along the line segment
                            candidates.sortBy { it.second }
                            for (candidate in candidates) {
                                latestOnDotConnected(candidate.first)
                            }
                        }
                    },
                    onDragEnd = { latestOnTouchEnd() },
                    onDragCancel = { latestOnTouchEnd() }
                )
            }
    ) {
        val totalDots = cols * rows
        val dotCenters = computeDotCenters(size.width, size.height, cols, rows)

        // Guide: faint dashed path with arrows showing the direction to follow
        for (k in 0 until targetPattern.size - 1) {
            val from = dotCenters[targetPattern[k]]
            val to = dotCenters[targetPattern[k + 1]]
            drawLine(
                color = guideColor.copy(alpha = 0.45f),
                start = from,
                end = to,
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f), 0f)
            )
            val len = hypot(to.x - from.x, to.y - from.y)
            if (len > 0f) {
                val ux = (to.x - from.x) / len
                val uy = (to.y - from.y) / len
                val tip = Offset(to.x - ux * 24.dp.toPx(), to.y - uy * 24.dp.toPx())
                val wing = 7.dp.toPx()
                val back = Offset(tip.x - ux * wing * 1.6f, tip.y - uy * wing * 1.6f)
                val arrow = Path().apply {
                    moveTo(tip.x, tip.y)
                    lineTo(back.x - uy * wing, back.y + ux * wing)
                    lineTo(back.x + uy * wing, back.y - ux * wing)
                    close()
                }
                drawPath(path = arrow, color = guideColor.copy(alpha = 0.7f))
            }
        }

        // Draw connecting path
        if (activePattern.size > 1) {
            val path = Path().apply {
                val start = dotCenters[activePattern.first()]
                moveTo(start.x, start.y)
                for (i in 1 until activePattern.size) {
                    val p = dotCenters[activePattern[i]]
                    lineTo(p.x, p.y)
                }
                currentTouch?.let {
                    lineTo(it.x, it.y)
                }
            }

            drawPath(
                path = path,
                color = primaryColor,
                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        } else if (activePattern.size == 1 && currentTouch != null) {
            val start = dotCenters[activePattern.first()]
            drawLine(
                color = primaryColor,
                start = start,
                end = currentTouch,
                strokeWidth = 6.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Draw dots
        val baseRadius = 10.dp.toPx()
        val activeRadius = 14.dp.toPx()

        for (i in 0 until totalDots) {
            val center = dotCenters[i]
            val isDotInPattern = activePattern.contains(i)

            drawCircle(
                color = if (isDotInPattern) primaryColor.copy(alpha = 0.25f) else Color.Transparent,
                radius = if (isDotInPattern) activeRadius * 1.5f else baseRadius,
                center = center
            )

            drawCircle(
                color = if (isDotInPattern) primaryColor else dotInactiveColor,
                radius = if (isDotInPattern) activeRadius else baseRadius,
                center = center
            )
        }

        // Numbers 1..N on the dots to follow (dot 1 = start, highlighted)
        for (k in targetPattern.indices) {
            val center = dotCenters[targetPattern[k]]
            val connected = activePattern.contains(targetPattern[k])
            val ringRadius = 17.dp.toPx()
            if (connected) {
                drawCircle(color = primaryColor, radius = ringRadius, center = center)
            } else {
                drawCircle(
                    color = if (k == 0) startColor else guideColor.copy(alpha = 0.8f),
                    radius = ringRadius,
                    center = center,
                    style = Stroke(width = if (k == 0) 3.5.dp.toPx() else 2.dp.toPx())
                )
            }
            val layout = textMeasurer.measure(
                text = (k + 1).toString(),
                style = TextStyle(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (connected) onPrimaryColor else if (k == 0) startColor else textColor
                )
            )
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(center.x - layout.size.width / 2f, center.y - layout.size.height / 2f)
            )
        }
    }
}

private fun computeDotCenters(width: Float, height: Float, cols: Int, rows: Int): List<Offset> {
    val total = cols * rows
    return List(total) { index ->
        val c = index % cols
        val r = index / cols
        Offset(
            x = width * (c + 0.5f) / cols.toFloat(),
            y = height * (r + 0.5f) / rows.toFloat()
        )
    }
}

private fun distAndTToSegment(p: Offset, a: Offset, b: Offset): Pair<Float, Float> {
    val l2 = (b.x - a.x) * (b.x - a.x) + (b.y - a.y) * (b.y - a.y)
    if (l2 == 0f) return Pair(hypot(p.x - a.x, p.y - a.y), 0f)
    val t = (((p.x - a.x) * (b.x - a.x) + (p.y - a.y) * (b.y - a.y)) / l2).coerceIn(0f, 1f)
    val projX = a.x + t * (b.x - a.x)
    val projY = a.y + t * (b.y - a.y)
    return Pair(hypot(p.x - projX, p.y - projY), t)
}

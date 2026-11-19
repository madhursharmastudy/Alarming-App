package com.example.challenge

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ChallengeType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Mirror Pattern: the LEFT side shows lit cells (they stay visible, nothing to memorize).
 * A line in the middle is the mirror. Tap the mirror image of each lit cell on the RIGHT side.
 * Low: 3 cells, faint blue guide on the right. Moderate: 4 cells, no guide.
 * Difficult: 5 cells, mirrored AND flipped upside-down (top-left becomes bottom-right).
 * Order does not matter. A wrong tap clears your taps (and gives a new pattern in Moderate / Difficult).
 */
class MirrorPatternChallengeActivity : BaseChallengeActivity() {

    companion object {
        const val COLS = 6
        const val HALF = 3
    }

    private val rowsState = MutableStateFlow(3)
    val rows = rowsState.asStateFlow()

    private val patternState = MutableStateFlow<List<Int>>(emptyList())
    val pattern = patternState.asStateFlow()

    private val tappedState = MutableStateFlow<List<Int>>(emptyList())
    val tapped = tappedState.asStateFlow()

    private val modeState = MutableStateFlow(0)
    val mode = modeState.asStateFlow()

    private var expected: Set<Int> = emptySet()
    private var count = 3

    override fun getChallengeType(): ChallengeType = ChallengeType.MIRROR_PATTERN

    override fun getStageTimeLimit(stage: Int): Int = when (stage) {
        1 -> 50
        2 -> 70
        else -> 90
    }

    override fun onStageStarted(stage: Int) {
        setupStage(stage)
    }

    override fun onResetToStage1() {
        setupStage(1)
    }

    private fun setupStage(stage: Int) {
        when (stage) {
            1 -> {
                rowsState.value = 3; count = 3; modeState.value = 0
            }
            2 -> {
                rowsState.value = 4; count = 4; modeState.value = 1
            }
            else -> {
                rowsState.value = 4; count = 5; modeState.value = 2
            }
        }
        setFeedbackMessage(null)
        startRound()
    }

    private fun mirrorOf(index: Int): Int {
        val r = rowsState.value
        val row = index / COLS
        val col = index % COLS
        return if (modeState.value == 2) (r - 1 - row) * COLS + (COLS - 1 - col) else row * COLS + (COLS - 1 - col)
    }

    private fun startRound() {
        val leftCells = ArrayList<Int>()
        for (row in 0 until rowsState.value) {
            for (col in 0 until HALF) {
                leftCells.add(row * COLS + col)
            }
        }
        val chosen = leftCells.shuffled().take(count)
        expected = chosen.map { mirrorOf(it) }.toSet()
        tappedState.value = emptyList()
        patternState.value = chosen
    }

    fun onCellTapped(index: Int) {
        if (isCompletedState.value) return
        if (index % COLS < HALF) return
        val done = tappedState.value
        if (done.contains(index)) return

        if (expected.contains(index)) {
            val updated = done + index
            tappedState.value = updated
            if (updated.size == expected.size) {
                setFeedbackMessage("Mirror perfect!", isSuccess = true)
                completeCurrentStage()
            }
        } else {
            setFeedbackMessage("Not the mirror spot. Try again", isError = true)
            tappedState.value = emptyList()
            if (modeState.value >= 1) startRound()
        }
    }

    @Composable
    override fun ChallengeContent(modifier: Modifier) {
        val r by rows.collectAsState()
        val p by pattern.collectAsState()
        val t by tapped.collectAsState()
        val m by mode.collectAsState()
        MirrorPatternScreen(
            rows = r,
            pattern = p,
            tapped = t,
            expected = expected,
            mode = m,
            onCell = { onCellTapped(it) },
            modifier = modifier
        )
    }
}

@Composable
fun MirrorPatternScreen(
    rows: Int,
    pattern: List<Int>,
    tapped: List<Int>,
    expected: Set<Int>,
    mode: Int,
    onCell: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val cols = MirrorPatternChallengeActivity.COLS
    val half = MirrorPatternChallengeActivity.HALF

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        GameInfoPill(text = "Mirror taps:  ${tapped.size} / ${pattern.size}")
        Spacer(modifier = Modifier.height(10.dp))

        BoxWithConstraints(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.Center
        ) {
            val cell = minOf((maxWidth - 16.dp) / cols, (maxHeight - 16.dp) / rows).coerceAtMost(64.dp)

            Column {
                for (row in 0 until rows) {
                    if (mode == 2 && row == rows / 2) {
                        Box(
                            modifier = Modifier
                                .width(cell * cols + 8.dp)
                                .height(8.dp)
                                .background(Color(0x9912B5E5))
                        )
                    }
                    Row {
                        for (col in 0 until cols) {
                            if (col == half) {
                                Box(
                                    modifier = Modifier
                                        .width(8.dp)
                                        .height(cell)
                                        .background(Color(0x9912B5E5))
                                )
                            }
                            val index = row * cols + col
                            val isLeft = col < half
                            val lit = isLeft && pattern.contains(index)
                            val isTapped = !isLeft && tapped.contains(index)
                            val guide = !isLeft && mode == 0 && expected.contains(index) && !isTapped

                            Box(
                                modifier = Modifier
                                    .size(cell)
                                    .padding(3.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        when {
                                            lit -> Color(0xFF12B5E5)
                                            isTapped -> Color(0xFF3B82F6)
                                            guide -> Color(0x4012B5E5)
                                            else -> MaterialTheme.colorScheme.surfaceVariant
                                        }
                                    )
                                    .clickable { onCell(index) }
                                    .testTag("mirror_cell_$index")
                            )
                        }
                    }
                }
            }
        }

        GameHint(
            text = when (mode) {
                0 -> "The line in the middle is a mirror. Tap the mirror spots on the right: same row, opposite side. Faint blue shows the way."
                1 -> "The line is a mirror. Tap the mirror spots on the right: same row, opposite side of the line."
                else -> "Mirror it AND flip it upside-down: the top-left cell becomes the bottom-right cell."
            }
        )
        Spacer(modifier = Modifier.height(4.dp))
    }
}

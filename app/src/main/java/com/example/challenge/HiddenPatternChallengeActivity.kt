package com.example.challenge

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ChallengeType
import com.example.ui.theme.OceanBrush
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Hidden Pattern: numbered dots are shown for a few seconds, then they disappear and you tap the
 * dots from memory. The last stage asks for the REVERSE order.
 * Low: 2 rounds, Moderate: 3 rounds, Difficult: 3 rounds (some in reverse). Dots show for 3s / 2s / 1.5s.
 */
class HiddenPatternChallengeActivity : BaseChallengeActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private var token = 0

    private val colsState = MutableStateFlow(3)
    val cols = colsState.asStateFlow()

    private val rowsState = MutableStateFlow(3)
    val rows = rowsState.asStateFlow()

    private val patternState = MutableStateFlow<List<Int>>(emptyList())
    val pattern = patternState.asStateFlow()

    private val tappedState = MutableStateFlow<List<Int>>(emptyList())
    val tapped = tappedState.asStateFlow()

    private val phaseState = MutableStateFlow("show")
    val phase = phaseState.asStateFlow()

    private val reverseState = MutableStateFlow(false)
    val reverse = reverseState.asStateFlow()

    private val roundState = MutableStateFlow(1)
    val round = roundState.asStateFlow()

    private val totalRoundsState = MutableStateFlow(2)
    val totalRounds = totalRoundsState.asStateFlow()

    private var roundLengths: List<Int> = listOf(4, 5)
    private var roundReverse: List<Boolean> = listOf(false, true)
    private var showMs = 3000L

    override fun getChallengeType(): ChallengeType = ChallengeType.HIDDEN_PATTERN

    override fun getStageTimeLimit(stage: Int): Int = when (stage) {
        1 -> 60
        2 -> 100
        else -> 140
    }

    override fun onStageStarted(stage: Int) {
        setupStage(stage)
    }

    override fun onResetToStage1() {
        setupStage(1)
    }

    // Low: 2 rounds, Moderate: 3 rounds, Difficult: 3 rounds. Some rounds are in REVERSE order.
    private fun setupStage(stage: Int) {
        when (stage) {
            1 -> {
                colsState.value = 3; rowsState.value = 3
                roundLengths = listOf(4, 5); roundReverse = listOf(false, true); showMs = 3000L
            }
            2 -> {
                colsState.value = 3; rowsState.value = 4
                roundLengths = listOf(5, 6, 7); roundReverse = listOf(false, true, false); showMs = 2000L
            }
            else -> {
                colsState.value = 4; rowsState.value = 4
                roundLengths = listOf(7, 8, 9); roundReverse = listOf(true, false, true); showMs = 1500L
            }
        }
        totalRoundsState.value = roundLengths.size
        roundState.value = 1
        startRound()
    }

    private fun startRound() {
        token++
        val myToken = token
        val index = roundState.value - 1
        val total = colsState.value * rowsState.value
        reverseState.value = roundReverse[index]
        patternState.value = (0 until total).shuffled().take(roundLengths[index])
        tappedState.value = emptyList()
        phaseState.value = "show"
        handler.postDelayed({
            if (myToken == token) phaseState.value = "input"
        }, showMs)
    }

    fun onDotTapped(index: Int) {
        if (phaseState.value != "input" || isCompletedState.value) return
        val done = tappedState.value
        if (done.contains(index)) return

        val order = if (reverseState.value) patternState.value.reversed() else patternState.value
        if (done.size >= order.size) return

        if (order[done.size] == index) {
            val updated = done + index
            tappedState.value = updated
            if (updated.size == order.size) {
                if (roundState.value < totalRoundsState.value) {
                    roundState.value = roundState.value + 1
                    setFeedbackMessage("Round done! Next one", isSuccess = true)
                    startRound()
                } else {
                    phaseState.value = "done"
                    setFeedbackMessage("Perfect memory!", isSuccess = true)
                    completeCurrentStage()
                }
            }
        } else {
            roundState.value = 1
            setFeedbackMessage("Wrong dot! Back to round 1", isError = true)
            startRound()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    @Composable
    override fun ChallengeContent(modifier: Modifier) {
        val c by cols.collectAsState()
        val r by rows.collectAsState()
        val p by pattern.collectAsState()
        val t by tapped.collectAsState()
        val ph by phase.collectAsState()
        val rev by reverse.collectAsState()
        val rd by round.collectAsState()
        val rt by totalRounds.collectAsState()
        HiddenPatternScreen(
            cols = c,
            rows = r,
            pattern = p,
            tapped = t,
            phase = ph,
            reverse = rev,
            round = rd,
            totalRounds = rt,
            onDot = { onDotTapped(it) },
            modifier = modifier
        )
    }
}

@Composable
fun HiddenPatternScreen(
    cols: Int,
    rows: Int,
    pattern: List<Int>,
    tapped: List<Int>,
    phase: String,
    reverse: Boolean,
    round: Int,
    totalRounds: Int,
    onDot: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        GameInfoPill(
            text = "Round $round/$totalRounds  ·  " + (if (phase == "show") "Memorize the order" else "Tap from memory ${tapped.size}/${pattern.size}")
        )
        Spacer(modifier = Modifier.height(10.dp))

        BoxWithConstraints(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.Center
        ) {
            val cell = minOf(maxWidth / cols, maxHeight / rows).coerceAtMost(92.dp)

            Column {
                for (row in 0 until rows) {
                    Row {
                        for (col in 0 until cols) {
                            val index = row * cols + col
                            val patternPos = pattern.indexOf(index)
                            val tappedPos = tapped.indexOf(index)
                            val showing = phase == "show" && patternPos >= 0
                            val isTapped = tappedPos >= 0

                            Box(
                                modifier = Modifier
                                    .size(cell)
                                    .padding(6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            showing -> Color(0xFF12B5E5)
                                            isTapped -> Color(0xFF3B82F6)
                                            else -> MaterialTheme.colorScheme.surfaceVariant
                                        }
                                    )
                                    .clickable { onDot(index) }
                                    .testTag("hidden_dot_$index"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (showing) {
                                    Text(
                                        text = "${patternPos + 1}",
                                        color = Color.White,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                } else if (isTapped) {
                                    Text(
                                        text = "${tappedPos + 1}",
                                        color = Color.White,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        GameHint(
            text = if (reverse) "REVERSE round: tap the LAST number first, then go backwards." else "Forward round: tap the dots in order 1, 2, 3..."
        )
        Spacer(modifier = Modifier.height(4.dp))
    }
}

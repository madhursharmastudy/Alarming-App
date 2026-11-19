package com.example.challenge

import android.os.Bundle
import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ChallengeType
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabel
import com.google.mlkit.vision.label.ImageLabeler
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.common.model.LocalModel
import com.google.mlkit.vision.label.custom.CustomImageLabelerOptions
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Place + camera: show a chosen object (for example the toothbrush cup or a bottle in the
 * bathroom) to the back camera. The object names come from the alarm settings; without them
 * a common object is picked at random.
 */
class ObjectPhotoChallengeActivity : BaseChallengeActivity() {

    private val targetNameState = MutableStateFlow("")
    private val seenState = MutableStateFlow("")
    private val statusState = MutableStateFlow("Point the camera at it")

    private var keywords: List<String> = emptyList()
    private var hitCount = 0
    private var lastAnalyzed = 0L
    private var finished = false
    private var labeler: ImageLabeler? = null
    private var netLabeler: ImageLabeler? = null
    private var customMode = false

    // Names come from the bundled MobileNet model (1000 everyday object classes)
    private val defaultTargets = listOf(
        "a bottle" to listOf("water bottle", "pop bottle", "wine bottle", "beer bottle", "pill bottle", "water jug"),
        "a cup or mug" to listOf("cup", "coffee mug", "espresso", "measuring cup"),
        "a shoe" to listOf("running shoe", "loafer", "sandal", "clog", "cowboy boot", "sneaker"),
        "a chair" to listOf("chair", "throne"),
        "a laptop" to listOf("laptop", "notebook", "desktop computer"),
        "a book" to listOf("book jacket", "binder", "comic book"),
        "a bag" to listOf("backpack", "purse", "plastic bag", "pencil case")
    )

    override fun getChallengeType(): ChallengeType = ChallengeType.OBJECT_PHOTO

    override fun getStageTimeLimit(stage: Int): Int = when (stage) {
        1 -> 60
        2 -> 90
        else -> 120
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!canUseCamera()) {
            fallbackTo(MathChallengeActivity::class.java, "Camera not available. Switching to Math.")
            return
        }
        labeler = ImageLabeling.getClient(
            ImageLabelerOptions.Builder().setConfidenceThreshold(0.35f).build()
        )
        val localModel = LocalModel.Builder().setAssetFilePath("mobilenet_v2.tflite").build()
        netLabeler = ImageLabeling.getClient(
            CustomImageLabelerOptions.Builder(localModel)
                .setConfidenceThreshold(0.10f)
                .setMaxResultCount(6)
                .build()
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        labeler?.close()
        netLabeler?.close()
    }

    override fun onStageStarted(stage: Int) {
        pickTarget()
    }

    override fun onResetToStage1() {
        pickTarget()
    }

    private fun pickTarget() {
        val custom = (refLabels ?: "")
            .split(",")
            .map { it.trim().lowercase() }
            .filter { it.isNotBlank() }
        if (custom.isNotEmpty()) {
            val chosen = custom.random()
            targetNameState.value = chosen
            keywords = listOf(chosen)
            customMode = true
        } else {
            val (name, words) = defaultTargets.random()
            targetNameState.value = name
            keywords = words
            customMode = false
        }
        hitCount = 0
        finished = false
        seenState.value = ""
        statusState.value = "Point the camera at it"
    }

    private fun processFrame(image: InputImage, done: () -> Unit) {
        val l = if (customMode) labeler else netLabeler
        val now = SystemClock.elapsedRealtime()
        if (l == null || finished || now - lastAnalyzed < 600L) {
            done()
            return
        }
        lastAnalyzed = now
        l.process(image)
            .addOnSuccessListener { labels -> handleLabels(labels) }
            .addOnCompleteListener { done() }
    }

    private fun handleLabels(labels: List<ImageLabel>) {
        if (finished || isCompletedState.value) return
        seenState.value = if (labels.isEmpty()) "" else "I see: " + labels.take(4).joinToString(", ") {
            if (customMode) it.text else it.text + " " + (it.confidence * 100).toInt() + "%"
        }

        val match = labels.any { label ->
            val text = label.text.lowercase()
            if (customMode) {
                keywords.any { k -> text.contains(k) || k.contains(text) }
            } else {
                keywords.any { k -> text == k || text.contains(k) }
            }
        }
        hitCount = if (match) hitCount + 1 else 0
        if (hitCount >= 2) {
            finished = true
            statusState.value = "Found it!"
            setFeedbackMessage("Object found!", isSuccess = true)
            completeCurrentStage()
        } else {
            statusState.value = if (match) "Hold it steady..." else "Keep looking"
        }
    }

    @Composable
    override fun ChallengeContent(modifier: Modifier) {
        val target by targetNameState.collectAsState()
        val seen by seenState.collectAsState()
        val status by statusState.collectAsState()

        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TaskInfoCard(
                title = "Show $target",
                subtitle = "Find it and point the back camera at it"
            )

            CameraFrame(modifier = Modifier.weight(1f)) {
                MlCameraView(
                    modifier = Modifier.fillMaxSize(),
                    useFront = false,
                    analyze = { image, _, _, done -> processFrame(image, done) }
                )
            }

            Text(
                text = status,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = seen,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

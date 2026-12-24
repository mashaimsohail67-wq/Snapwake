package com.example.missions

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.EmberPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SignalTeal
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateCardElevated
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.VoidBackground
import kotlinx.coroutines.delay
import kotlin.random.Random

// ---------------------------------------------------------------------------
// 1. THREE SEQUENTIAL MATH PROBLEMS (with groggy-friendly custom numpad)
// ---------------------------------------------------------------------------

data class MathProblem(val expression: String, val answer: Int)

fun generateMathProblems(count: Int = 3): List<MathProblem> = List(count) { idx ->
    when (idx % 3) {
        0 -> {
            val a = Random.nextInt(14, 89)
            val b = Random.nextInt(13, 76)
            MathProblem("$a + $b", a + b)
        }
        1 -> {
            val a = Random.nextInt(11, 19)
            val b = Random.nextInt(6, 13)
            MathProblem("$a × $b", a * b)
        }
        else -> {
            val a = Random.nextInt(45, 99)
            val b = Random.nextInt(12, a - 10)
            MathProblem("$a − $b", a - b)
        }
    }
}

@Composable
fun MathMissionChallenge(
    onComplete: () -> Unit,
    onMistake: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val problems = remember { generateMathProblems(3) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var input by remember { mutableStateOf("") }
    var errorFlash by remember { mutableStateOf(false) }

    val problem = problems[currentIndex]

    LaunchedEffect(errorFlash) {
        if (errorFlash) {
            delay(450L)
            errorFlash = false
        }
    }

    val submit: () -> Unit = {
        val parsed = input.toIntOrNull()
        if (parsed == problem.answer) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            input = ""
            if (currentIndex + 1 >= problems.size) {
                onComplete()
            } else {
                currentIndex++
            }
        } else {
            errorFlash = true
            input = ""
            onMistake()
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        // Problem counter dots
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(problems.size) { idx ->
                val done = idx < currentIndex
                val active = idx == currentIndex
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = when {
                        done -> SignalTeal
                        active -> EmberPrimary
                        else -> MaterialTheme.colorScheme.outlineVariant
                    },
                    modifier = Modifier
                        .height(8.dp)
                        .width(if (active) 34.dp else 18.dp),
                ) {}
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "PROBLEM ${currentIndex + 1} OF ${problems.size}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(16.dp))

        // Problem display card
        val cardBorder by animateColorAsState(
            targetValue = if (errorFlash) AlertCrimson else MaterialTheme.colorScheme.outline,
            animationSpec = tween(180),
            label = "mathBorder",
        )
        Surface(
            color = if (errorFlash) MaterialTheme.colorScheme.errorContainer else SlateCard,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.5.dp, cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(vertical = 22.dp, horizontal = 16.dp),
            ) {
                Text(
                    text = "${problem.expression} = ?",
                    fontFamily = SpaceGroteskFontFamily,
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (input.isEmpty()) "—" else input,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (errorFlash) AlertCrimson else EmberPrimary,
                    modifier = Modifier.testTag("math_answer_display"),
                )
                if (errorFlash) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Wrong answer — try again!",
                        style = MaterialTheme.typography.labelMedium,
                        color = AlertCrimson,
                    )
                }
            }
        }

        Spacer(Modifier.weight(1f))

        // Groggy-friendly large custom numeric keypad
        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            rows.forEach { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    row.forEach { digit ->
                        KeypadButton(
                            label = digit,
                            onClick = {
                                if (input.length < 5) {
                                    input += digit
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("math_key_$digit"),
                        )
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    onClick = {
                        if (input.isNotEmpty()) input = input.dropLast(1)
                    },
                    shape = RoundedCornerShape(18.dp),
                    color = SlateCardElevated,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .height(64.dp)
                        .testTag("math_key_backspace"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                            contentDescription = "Backspace",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
                KeypadButton(
                    label = "0",
                    onClick = { if (input.length < 5) input += "0" },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("math_key_0"),
                )
                Button(
                    onClick = submit,
                    enabled = input.isNotEmpty(),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmberPrimary,
                        contentColor = VoidBackground,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(64.dp)
                        .testTag("math_submit_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Submit answer",
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun KeypadButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = SlateCard,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.height(64.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 2. DISTORTED ALPHANUMERIC CASE-SENSITIVE CAPTCHA
// ---------------------------------------------------------------------------

private const val CAPTCHA_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"

fun generateCaptchaString(length: Int = 6): String =
    buildString(length) {
        repeat(length) {
            append(CAPTCHA_CHARS[Random.nextInt(CAPTCHA_CHARS.length)])
        }
    }

@Composable
fun CaptchaMissionChallenge(
    onComplete: () -> Unit,
    onMistake: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var captchaText by remember { mutableStateOf(generateCaptchaString(6)) }
    var captchaSeed by remember { mutableIntStateOf(Random.nextInt()) }
    var typed by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val refreshCaptcha: () -> Unit = {
        captchaText = generateCaptchaString(6)
        captchaSeed = Random.nextInt()
        typed = ""
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Text(
            text = "TYPE THE EXACT CODE (CASE-SENSITIVE)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        // Distorted Captcha Canvas
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF1A202D),
            border = BorderStroke(
                1.5.dp,
                if (errorMsg != null) AlertCrimson else MaterialTheme.colorScheme.outline,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val rng = Random(captchaSeed)
                val w = size.width
                val h = size.height

                // Background interference dots
                repeat(95) {
                    drawCircle(
                        color = Color(
                            red = 0.45f + rng.nextFloat() * 0.45f,
                            green = 0.45f + rng.nextFloat() * 0.45f,
                            blue = 0.55f + rng.nextFloat() * 0.40f,
                            alpha = 0.25f + rng.nextFloat() * 0.25f,
                        ),
                        radius = 1.5f + rng.nextFloat() * 3.5f,
                        center = Offset(rng.nextFloat() * w, rng.nextFloat() * h),
                    )
                }

                // Wave distortion lines
                repeat(5) {
                    val path = Path()
                    val startY = h * (0.2f + rng.nextFloat() * 0.6f)
                    path.moveTo(0f, startY)
                    val segs = 5
                    for (i in 1..segs) {
                        val px = (w / segs) * i
                        val py = h * (0.15f + rng.nextFloat() * 0.7f)
                        val cx = (w / segs) * (i - 0.5f)
                        val cy = h * (0.05f + rng.nextFloat() * 0.9f)
                        path.quadraticTo(cx, cy, px, py)
                    }
                    drawPath(
                        path = path,
                        color = if (it % 2 == 0) EmberPrimary.copy(alpha = 0.48f) else SignalTeal.copy(alpha = 0.42f),
                        style = Stroke(width = 2.5f + rng.nextFloat() * 2.5f, cap = StrokeCap.Round),
                    )
                }

                // Draw each character with jitter, angle rotation, and vertical wave
                val slotWidth = (w - 60f) / captchaText.length
                val palette = listOf(
                    android.graphics.Color.rgb(245, 247, 250),
                    android.graphics.Color.rgb(255, 132, 76),
                    android.graphics.Color.rgb(94, 234, 212),
                    android.graphics.Color.rgb(199, 210, 254),
                )
                captchaText.forEachIndexed { idx, ch ->
                    val cx = 30f + slotWidth * idx + slotWidth / 2f
                    val cy = h * 0.58f + (rng.nextFloat() - 0.5f) * (h * 0.28f)
                    val angle = (rng.nextFloat() - 0.5f) * 34f
                    val textSizePx = h * (0.44f + rng.nextFloat() * 0.14f)

                    withTransform({
                        translate(left = cx, top = cy)
                        rotate(degrees = angle, pivot = Offset.Zero)
                    }) {
                        val paint = android.graphics.Paint().apply {
                            isAntiAlias = true
                            color = palette[rng.nextInt(palette.size)]
                            textSize = textSizePx
                            textAlign = android.graphics.Paint.Align.CENTER
                            typeface = android.graphics.Typeface.create(
                                android.graphics.Typeface.MONOSPACE,
                                android.graphics.Typeface.BOLD,
                            )
                        }
                        drawContext.canvas.nativeCanvas.drawText(ch.toString(), 0f, textSizePx * 0.30f, paint)
                    }
                }
            }
        }

        OutlinedTextField(
            value = typed,
            onValueChange = {
                typed = it.take(8)
                errorMsg = null
            },
            label = { Text("Enter 6 characters (exact case)") },
            singleLine = true,
            isError = errorMsg != null,
            textStyle = TextStyle(
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 4.sp,
                textAlign = TextAlign.Center,
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = EmberPrimary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                focusedContainerColor = SlateCard,
                unfocusedContainerColor = SlateCard,
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("captcha_input"),
        )

        if (errorMsg != null) {
            Text(
                text = errorMsg!!,
                style = MaterialTheme.typography.bodyMedium,
                color = AlertCrimson,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            OutlinedButton(
                onClick = {
                    errorMsg = null
                    refreshCaptcha()
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .height(58.dp)
                    .testTag("captcha_refresh_button"),
            ) {
                Icon(imageVector = Icons.Filled.Refresh, contentDescription = "New Captcha")
            }
            Button(
                onClick = {
                    if (typed == captchaText) {
                        onComplete()
                    } else {
                        errorMsg = "Mismatch! Exact uppercase/lowercase required. New code generated."
                        refreshCaptcha()
                        onMistake()
                    }
                },
                enabled = typed.length == captchaText.length,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmberPrimary,
                    contentColor = VoidBackground,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(58.dp)
                    .testTag("captcha_verify_button"),
            ) {
                Text(
                    text = "VERIFY CODE",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 3. 3x3 MEMORY PATTERN / TAP CHALLENGE
// ---------------------------------------------------------------------------

private enum class MemoryPhase { SHOWING, INPUT, WRONG, DONE }

@Composable
fun MemoryGridMissionChallenge(
    sequenceLength: Int = 5,
    onComplete: () -> Unit,
    onMistake: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    var roundSeed by remember { mutableIntStateOf(Random.nextInt()) }
    val pattern = remember(roundSeed) {
        val list = mutableListOf<Int>()
        while (list.size < sequenceLength) {
            val next = Random.nextInt(9)
            if (list.isEmpty() || list.last() != next) {
                list.add(next)
            }
        }
        list
    }

    var phase by remember { mutableStateOf(MemoryPhase.SHOWING) }
    var highlightedTile by remember { mutableIntStateOf(-1) }
    val tapped = remember { mutableStateListOf<Int>() }
    var replayTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(roundSeed, replayTrigger) {
        phase = MemoryPhase.SHOWING
        tapped.clear()
        highlightedTile = -1
        delay(550L)
        pattern.forEach { cell ->
            highlightedTile = cell
            delay(500L)
            highlightedTile = -1
            delay(220L)
        }
        phase = MemoryPhase.INPUT
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Text(
            text = when (phase) {
                MemoryPhase.SHOWING -> "MEMORIZE THE SEQUENCE..."
                MemoryPhase.INPUT -> "TAP ${tapped.size + 1} OF $sequenceLength IN ORDER"
                MemoryPhase.WRONG -> "WRONG TILE — WATCH AGAIN!"
                MemoryPhase.DONE -> "PATTERN MATCHED!"
            },
            style = MaterialTheme.typography.labelMedium,
            color = when (phase) {
                MemoryPhase.WRONG -> AlertCrimson
                MemoryPhase.DONE -> SignalTeal
                MemoryPhase.SHOWING -> EmberPrimary
                else -> MaterialTheme.colorScheme.onSurface
            },
            fontWeight = FontWeight.Bold,
        )

        Spacer(Modifier.height(10.dp))

        LinearProgressIndicator(
            progress = { tapped.size.toFloat() / sequenceLength.toFloat() },
            color = SignalTeal,
            trackColor = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp)),
        )

        Spacer(Modifier.height(22.dp))

        // 3x3 tactile grid
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        ) {
            for (r in 0..2) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    for (c in 0..2) {
                        val idx = r * 3 + c
                        val isFlashing = highlightedTile == idx
                        val orderBadge = if (phase == MemoryPhase.INPUT) {
                            tapped.indexOf(idx).takeIf { it >= 0 }?.plus(1)
                        } else null

                        val bgColor by animateColorAsState(
                            targetValue = when {
                                phase == MemoryPhase.WRONG && isFlashing -> AlertCrimson
                                phase == MemoryPhase.DONE -> SignalTeal.copy(alpha = 0.25f)
                                isFlashing -> EmberPrimary
                                orderBadge != null -> SignalTeal.copy(alpha = 0.24f)
                                else -> SlateCard
                            },
                            animationSpec = tween(140),
                            label = "tile_$idx",
                        )

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(20.dp))
                                .background(bgColor)
                                .clickable(enabled = phase == MemoryPhase.INPUT) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val expected = pattern[tapped.size]
                                    if (idx == expected) {
                                        tapped.add(idx)
                                        if (tapped.size == pattern.size) {
                                            phase = MemoryPhase.DONE
                                            onComplete()
                                        }
                                    } else {
                                        phase = MemoryPhase.WRONG
                                        highlightedTile = idx
                                        onMistake()
                                        roundSeed = Random.nextInt()
                                    }
                                }
                                .testTag("memory_tile_$idx"),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color.Transparent,
                                border = BorderStroke(
                                    width = 1.5.dp,
                                    color = when {
                                        isFlashing -> Color.White
                                        orderBadge != null -> SignalTeal
                                        else -> MaterialTheme.colorScheme.outline
                                    },
                                ),
                                modifier = Modifier.fillMaxSize(),
                            ) {}
                            if (orderBadge != null) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .background(SignalTeal, CircleShape),
                                ) {
                                    Text(
                                        text = orderBadge.toString(),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = VoidBackground,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            } else {
                                Text(
                                    text = "${idx + 1}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 18.sp,
                                    color = if (isFlashing) VoidBackground else MaterialTheme.colorScheme.outline,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        OutlinedButton(
            onClick = { replayTrigger++ },
            enabled = phase == MemoryPhase.INPUT,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .height(50.dp)
                .testTag("memory_replay_button"),
        ) {
            Icon(imageVector = Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Replay Sequence")
        }
    }
}

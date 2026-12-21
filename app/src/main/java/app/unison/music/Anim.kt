package app.unison.music

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max

// Те же кривые, что в CSS сайта.
private val Punch = CubicBezierEasing(0.3f, 1.5f, 0.4f, 1f)   // sp-bar: столбики с «пружинкой»
private val Smooth = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)  // буквы и появление блоков
private val Wipe = CubicBezierEasing(0.76f, 0f, 0.24f, 1f)    // sp-out: круг схлопывается
private val EaseIn = CubicBezierEasing(0.42f, 0f, 1f, 1f)
private val EaseOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)
private val InOut = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

private fun seg(t: Float, start: Float, dur: Float, e: Easing = LinearEasing): Float =
    e.transform(((t - start) / dur).coerceIn(0f, 1f))

// ---------------------------------------------------------------- Заставка «Унисон» (как интро на сайте)

private const val SPLASH_TOTAL = 2450f
private val SplashBars = floatArrayOf(0.45f, 1f, 0.65f, 0.85f)

private class CircleReveal(private val frac: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = hypot(size.width, size.height) / 2f * frac
        return Outline.Generic(Path().apply { addOval(Rect(Offset(size.width / 2f, size.height / 2f), r)) })
    }
}

/**
 * Таймлайн как на сайте: столбики вырастают по очереди и начинают «дышать», буквы «Унисон»
 * проявляются из размытия, потом подпись, а в конце экран схлопывается кругом.
 * Нажатие по заставке пропускает её.
 */
@Composable
fun SplashOverlay(onDone: () -> Unit) {
    val t = remember { Animatable(0f) }
    var skip by remember { mutableStateOf(false) }
    val done by rememberUpdatedState(onDone)

    LaunchedEffect(skip) {
        if (!skip) {
            t.animateTo(SPLASH_TOTAL, tween(SPLASH_TOTAL.toInt(), easing = LinearEasing))
        } else {
            val from = max(t.value, 1600f)
            t.snapTo(from)
            t.animateTo(
                SPLASH_TOTAL,
                tween(((SPLASH_TOTAL - from) * 0.53f).toInt().coerceAtLeast(1), easing = LinearEasing),
            )
        }
        done()
    }

    val v = t.value
    val reveal = 1f - seg(v, 1600f, 850f, Wipe)
    val exit = seg(v, 1400f, 400f, EaseIn)

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                shape = CircleReveal(reveal)
                clip = true
            }
            .background(Color.Black)
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        listOf(Yellow.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.46f),
                        radius = size.width * 0.8f,
                    ),
                )
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { skip = true },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.graphicsLayer {
                alpha = 1f - exit
                val sc = 1f + 0.2f * exit
                scaleX = sc
                scaleY = sc
            },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Row(
                Modifier.height(68.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                for (i in 0..3) {
                    val grow = seg(v, i * 100f, 700f, Punch)
                    val phase = ((v - (800f + i * 100f)).coerceAtLeast(0f) / 1100f) % 1f
                    val eq = 1f - 0.5f * (1f - cos(2f * PI.toFloat() * phase)) / 2f
                    Box(
                        Modifier
                            .width(14.dp)
                            .fillMaxHeight()
                            .graphicsLayer {
                                scaleY = SplashBars[i] * grow * eq
                                transformOrigin = TransformOrigin(0.5f, 1f)
                            }
                            .clip(RoundedCornerShape(7.dp))
                            .background(Yellow),
                    )
                }
            }
            Row {
                "Унисон".forEachIndexed { i, ch ->
                    val p = seg(v, 350f + i * 70f, 750f, Smooth)
                    Text(
                        ch.toString(),
                        fontSize = 56.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.04).em,
                        color = TextMain,
                        modifier = Modifier
                            .graphicsLayer {
                                alpha = p
                                translationY = (1f - p) * 28.dp.toPx()
                            }
                            .blur(((1f - p) * 10f).dp, BlurredEdgeTreatment.Unbounded),
                    )
                }
            }
            val sp = seg(v, 950f, 800f, EaseOut)
            Text(
                "слушайте музыку вместе",
                color = TextMain.copy(alpha = 0.6f),
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.02.em,
                modifier = Modifier.graphicsLayer {
                    alpha = sp
                    translationY = (1f - sp) * 8.dp.toPx()
                },
            )
        }
    }
}

// ---------------------------------------------------------------- Плывущий фон (три «пятна» как .bg на сайте)

/** Жёлтое, оранжевое и светлое пятна медленно плывут туда-обратно (26, 32 и 38 секунд). */
@Composable
fun AnimatedBackdrop(modifier: Modifier = Modifier, intensity: Float = 0.35f) {
    val inf = rememberInfiniteTransition(label = "backdrop")
    val a by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(26000, easing = InOut), RepeatMode.Reverse), label = "a")
    val b by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(32000, easing = InOut), RepeatMode.Reverse), label = "b")
    val c by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(38000, easing = InOut), RepeatMode.Reverse), label = "c")

    Canvas(modifier.fillMaxSize()) {
        val vm = max(size.width, size.height) / 100f

        fun blob(color: Color, alpha: Float, sizeV: Float, left: Float, top: Float, dx: Float, dy: Float, sc: Float, p: Float) {
            val s = sizeV * vm
            val center = Offset(left + s / 2f + dx * vm * p, top + s / 2f + dy * vm * p)
            val r = 0.48f * s * (1f + (sc - 1f) * p)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(color.copy(alpha = alpha * intensity), Color.Transparent),
                    center = center,
                    radius = r,
                ),
                radius = r,
                center = center,
            )
        }

        blob(Color(0xFFFFDD00), 0.6f, 62f, -16f * vm, -22f * vm, 22f, 16f, 1.18f, a)
        blob(Color(0xFFFF7A00), 0.5f, 50f, size.width + 18f * vm - 50f * vm, 12f * vm, -20f, -6f, 0.85f, b)
        blob(Color(0xFFFFF1A8), 0.32f, 46f, 18f * vm, size.height + 26f * vm - 46f * vm, 14f, -14f, 1.25f, c)
    }
}

// ---------------------------------------------------------------- Появление блоков (in-g на сайте)

/** Блок плавно всплывает: прозрачность, сдвиг на 16dp вверх и лёгкое увеличение. index задаёт задержку. */
@Composable
fun Modifier.enterIn(index: Int = 0): Modifier {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        p.animateTo(1f, tween(900, delayMillis = index * 110, easing = Smooth))
    }
    return this.graphicsLayer {
        alpha = p.value
        translationY = (1f - p.value) * 16.dp.toPx()
        val sc = 0.98f + 0.02f * p.value
        scaleX = sc
        scaleY = sc
    }
}

// ---------------------------------------------------------------- Столбики

/** Логотип из четырёх столбиков, слегка «дышит» как эквалайзер. */
@Composable
fun BrandBars(modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "brand")
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
        listOf(11, 26, 17, 22).forEachIndexed { i, h ->
            val k by inf.animateFloat(
                0.6f, 1f,
                infiniteRepeatable(
                    tween(1100, easing = InOut), RepeatMode.Reverse,
                    initialStartOffset = StartOffset(i * 200, StartOffsetType.FastForward),
                ),
                label = "brand$i",
            )
            Box(
                Modifier
                    .width(6.dp)
                    .height(h.dp)
                    .graphicsLayer {
                        scaleY = k
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    }
                    .clip(RoundedCornerShape(3.dp))
                    .background(Yellow),
            )
        }
    }
}

/** Индикатор загрузки из столбиков вместо крутилки. */
@Composable
fun BarsLoader(modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "loader")
    Row(modifier.height(48.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Bottom) {
        for (i in 0..3) {
            val k by inf.animateFloat(
                0.3f, 1f,
                infiniteRepeatable(
                    tween(550, easing = InOut), RepeatMode.Reverse,
                    initialStartOffset = StartOffset(i * 140, StartOffsetType.FastForward),
                ),
                label = "ld$i",
            )
            Box(
                Modifier
                    .width(9.dp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        scaleY = k
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    }
                    .clip(RoundedCornerShape(5.dp))
                    .background(Yellow),
            )
        }
    }
}

/** Значок «играет»: три столбика на чёрной плашке (.eq на сайте). */
@Composable
fun EqBadge(modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "eq")
    Row(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Black.copy(alpha = 0.7f))
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Row(Modifier.height(22.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
            for (i in 0..2) {
                val k by inf.animateFloat(
                    0.25f, 1f,
                    infiniteRepeatable(
                        tween(500, easing = InOut), RepeatMode.Reverse,
                        initialStartOffset = StartOffset(i * 250, StartOffsetType.FastForward),
                    ),
                    label = "eq$i",
                )
                Box(
                    Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleY = k
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        }
                        .clip(RoundedCornerShape(2.dp))
                        .background(Yellow),
                )
            }
        }
    }
}

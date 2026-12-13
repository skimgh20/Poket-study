package com.skimgh20.pocketstudy

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.DashPathEffect
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.animation.doOnEnd
import kotlin.math.abs
import kotlin.math.min
import kotlin.random.Random

/**
 * 진짜 부스터팩처럼 생긴 카드팩.
 *
 * - 위쪽 절취선을 손가락으로 옆으로 밀면 [tearProgress] 가 올라가며 팩 윗부분이 뜯긴다.
 * - [rip] 을 부르면 찢어진 윗부분이 빛을 남기며 날아간다.
 * - 터치 접근성을 위해 그냥 탭해도 [Listener.onTearComplete] 로 이어진다(액티비티가 자동으로 찢는다).
 */
class BoosterPackView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    interface Listener {
        fun onTearStart()
        fun onTearProgress(progress: Float)
        fun onTearComplete()
    }

    var listener: Listener? = null

    /** 0 = 그대로, 1 = 절취선까지 다 찢김 */
    var tearProgress = 0f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    /** 찢어진 윗부분이 날아간 정도 (0..1) */
    private var stripFly = 0f

    var torn = false
        private set

    private val pack = RectF()
    private var stripHeight = 0f
    private var corner = 0f

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create("sans-serif-black", Typeface.BOLD) }
    private val jagged = Path()
    private var bodyShader: Shader? = null
    private var stripShader: Shader? = null
    private var emblemGlow: Shader? = null

    private var downX = 0f
    private var downY = 0f
    private var dragging = false
    private var tearAnimator: ValueAnimator? = null
    private var hintAnimator: ValueAnimator? = null
    private var waveAnimator: ValueAnimator? = null
    private var hintAlpha = 1f
    private var hintWave = 0f

    private val jitter = Random(71213).let { r -> List(48) { r.nextFloat() * 0.8f - 0.4f } }

    init {
        isClickable = true
        isFocusable = true
        contentDescription = "포켓몬 카드팩. 윗부분을 옆으로 밀어서 뜯어요"
    }

    // ---------------------------------------------------------------- 측정

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val wMode = MeasureSpec.getMode(widthMeasureSpec)
        val hMode = MeasureSpec.getMode(heightMeasureSpec)
        val availW = MeasureSpec.getSize(widthMeasureSpec)
        val availH = MeasureSpec.getSize(heightMeasureSpec)

        var width = if (wMode == MeasureSpec.EXACTLY) availW else dp(268).toInt()
        if (wMode == MeasureSpec.AT_MOST) width = min(width, availW)
        var height = (width / RATIO).toInt()
        if (hMode != MeasureSpec.UNSPECIFIED && height > availH) {
            height = availH
            width = if (wMode == MeasureSpec.EXACTLY) availW else (height * RATIO).toInt()
        }
        setMeasuredDimension(width, height)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val inset = dp(2).toFloat()
        pack.set(inset, inset, w - inset, h - inset)
        stripHeight = pack.height() * 0.082f
        corner = pack.width() * 0.06f
        val tearY = pack.top + stripHeight
        bodyShader = LinearGradient(
            0f, tearY, 0f, pack.bottom,
            intArrayOf(0xFF53248C.toInt(), 0xFF2B2A75.toInt(), 0xFF141B44.toInt(), 0xFF090D24.toInt()),
            floatArrayOf(0f, 0.42f, 0.78f, 1f), Shader.TileMode.CLAMP
        )
        stripShader = LinearGradient(
            0f, pack.top, 0f, pack.top + stripHeight,
            intArrayOf(0xFF6A3AA8.toInt(), 0xFF241246.toInt()),
            null, Shader.TileMode.CLAMP
        )
        val cy = pack.top + pack.height() * 0.47f
        val r = pack.width() * 0.42f
        emblemGlow = RadialGradient(
            pack.centerX(), cy, r,
            intArrayOf(0x66FFE9A8, 0x33FF8AE2, 0x00000000),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        )
        buildJaggedEdge()
    }

    private val stripPath = Path()

    /** 절취선 위 i번째 지점의 y (몸통과 윗부분이 정확히 맞물리게 같은 값을 쓴다) */
    private fun tearY(i: Int): Float {
        val y = pack.top + stripHeight
        val dy = if (i % 2 == 0) dp(1f) else -dp(3f)
        return y + dy + jitter[((i % jitter.size) + jitter.size) % jitter.size] * dp(2)
    }

    private fun buildJaggedEdge() {
        val steps = 16
        val step = pack.width() / steps
        jagged.reset()
        jagged.moveTo(pack.left, tearY(0))
        for (i in 1..steps) jagged.lineTo(pack.left + step * i, tearY(i))
        jagged.lineTo(pack.right, pack.bottom - corner)
        jagged.quadTo(pack.right, pack.bottom, pack.right - corner, pack.bottom)
        jagged.lineTo(pack.left + corner, pack.bottom)
        jagged.quadTo(pack.left, pack.bottom, pack.left, pack.bottom - corner)
        jagged.close()

        stripPath.reset()
        stripPath.moveTo(pack.left, pack.top + corner)
        stripPath.quadTo(pack.left, pack.top, pack.left + corner, pack.top)
        stripPath.lineTo(pack.right - corner, pack.top)
        stripPath.quadTo(pack.right, pack.top, pack.right, pack.top + corner)
        stripPath.lineTo(pack.right, tearY(steps))
        for (i in steps downTo 0) stripPath.lineTo(pack.left + step * i, tearY(i))
        stripPath.close()
    }

    // ---------------------------------------------------------------- 그리기

    override fun onDraw(canvas: Canvas) {
        if (pack.width() <= 0f) return

        // 1) 팩 몸통 (찢긴 뒤에는 위쪽 가장자리가 들쭉날쭉)
        canvas.save()
        if (tearProgress > 0f) {
            canvas.clipPath(jagged)
        } else {
            canvas.clipPath(roundedTopBody())
        }
        canvas.drawRect(pack, fill.apply { shader = bodyShader })
        drawArt(canvas)
        canvas.restore()

        // 2) 절취선
        if (tearProgress < 1f) drawPerforation(canvas, pack.top + stripHeight)

        // 3) 찢어진 윗부분(크림프)
        if (tearProgress > 0f || stripFly > 0f) {
            drawTornStrip(canvas)
        } else {
            drawStrip(canvas)
        }

        // 4) 테두리 (찢긴 뒤에는 들쭉날쭉한 가장자리를 따라간다)
        stroke.color = 0x66FFD75E
        stroke.strokeWidth = dp(1.5f)
        canvas.drawPath(if (tearProgress > 0f) jagged else roundedTopBody(), stroke)

        // 4-1) 찢긴 자리의 하얀 종이 결
        if (tearProgress > 0f) {
            stroke.color = ((tearProgress * 200).toInt().coerceIn(0, 255) shl 24) or 0x00FFF6DF
            stroke.strokeWidth = dp(1.2f)
            canvas.drawPath(jagged, stroke)
        }

        // 5) 안내 문구 + 손가락 가이드
        if (!torn) {
            drawTearHint(canvas)
            if (tearProgress < 0.02f && waveAnimator != null) drawSwipeGuide(canvas)
        }
        else if (stripFly < 0.15f) drawRipFlash(canvas)
    }

    private fun roundedTopBody(): Path = Path().apply {
        addRoundRect(pack, corner, corner, Path.Direction.CW)
    }

    private fun drawStrip(canvas: Canvas) {
        val r = RectF(pack.left, pack.top, pack.right, pack.top + stripHeight)
        canvas.save()
        canvas.clipPath(stripPath)
        canvas.drawRect(r, fill.apply { shader = stripShader })
        // 크림프 주름
        stroke.color = 0x22FFFFFF
        stroke.strokeWidth = dp(1)
        var x = r.left + dp(3)
        while (x < r.right) {
            canvas.drawLine(x, r.top + dp(2), x, r.bottom - dp(2), stroke)
            x += dp(4.5f)
        }
        stroke.color = 0x88FFFFFF.toInt()
        stroke.strokeWidth = dp(1)
        canvas.drawLine(r.left + dp(2), r.top + dp(1.2f), r.right - dp(2), r.top + dp(1.2f), stroke)
        canvas.restore()
    }

    private fun drawTornStrip(canvas: Canvas) {
        val fly = stripFly
        val r = RectF(pack.left, pack.top, pack.right, pack.top + stripHeight)
        canvas.save()
        val pivotX = pack.left
        val pivotY = r.bottom
        canvas.rotate(-fly * 38f - tearProgress * 7f, pivotX, pivotY)
        canvas.translate(-fly * pack.width() * 0.12f + tearProgress * pack.width() * 0.06f,
            -fly * pack.height() * 0.65f - tearProgress * stripHeight * 0.85f)
        val paintAlpha = ((1f - fly * 1.15f) * (1f - tearProgress * 0.15f) * 255).toInt().coerceIn(0, 255)
        canvas.saveLayerAlpha(null, paintAlpha)
        canvas.clipPath(stripPath)
        canvas.drawRect(r, fill.apply { shader = stripShader })
        stroke.color = 0x22FFFFFF
        stroke.strokeWidth = dp(1)
        var x = r.left + dp(3)
        while (x < r.right) {
            canvas.drawLine(x, r.top + dp(2), x, r.bottom - dp(2), stroke)
            x += dp(4.5f)
        }
        canvas.restore()
        canvas.restore()
    }

    private fun drawArt(canvas: Canvas) {
        val w = pack.width()
        val h = pack.height()
        val cx = pack.centerX()

        // 은은한 광선
        canvas.save()
        canvas.rotate(-18f, cx, pack.top + h * 0.45f)
        fill.shader = null
        fill.color = 0x14FFFFFF
        for (i in -4..4) {
            val left = cx + i * w * 0.16f - w * 0.03f
            canvas.drawRect(left, pack.top, left + w * 0.06f, pack.bottom, fill)
        }
        canvas.restore()

        // 엠블럼 뒤 광채
        emblemGlow?.let {
            fill.shader = it
            val cy = pack.top + h * 0.47f
            canvas.drawCircle(cx, cy, w * 0.44f, fill)
            fill.shader = null
        }

        // 제목
        text.shader = null
        text.typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
        text.letterSpacing = 0f
        text.textAlign = Paint.Align.CENTER
        text.color = 0x33000000
        text.textSize = w * 0.155f
        canvas.drawText("POKÉMON", cx + dp(1), pack.top + h * 0.228f + dp(1.5f), text)
        text.color = 0xFFFFD75E.toInt()
        canvas.drawText("POKÉMON", cx, pack.top + h * 0.228f, text)

        text.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        text.letterSpacing = 0.22f
        text.textSize = w * 0.06f
        text.color = 0xFFBFA8FF.toInt()
        canvas.drawText("CARD GAME", cx, pack.top + h * 0.267f, text)
        text.letterSpacing = 0f

        // 몬스터볼 엠블럼
        drawPokeball(canvas, cx, pack.top + h * 0.47f, w * 0.19f)

        // 이름/설명
        text.typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
        text.textSize = w * 0.105f
        text.color = 0xFFF5F7FF.toInt()
        canvas.drawText("포켓 스터디", cx, pack.top + h * 0.685f, text)

        text.textSize = w * 0.085f
        text.color = 0xFFFFD75E.toInt()
        canvas.drawText("카드 3장", cx, pack.top + h * 0.755f, text)

        text.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        text.letterSpacing = 0.12f
        text.textSize = w * 0.045f
        text.color = 0xFF9FE6FF.toInt()
        canvas.drawText("NEW CARD PACK", cx, pack.top + h * 0.805f, text)
        text.letterSpacing = 0f

        // 아래 띠
        val bandTop = pack.top + h * 0.855f
        fill.shader = null
        fill.color = 0x55000000
        canvas.drawRect(pack.left, bandTop, pack.right, pack.top + h * 0.945f, fill)
        text.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        text.textSize = w * 0.05f
        text.color = 0xFFDCE3FF.toInt()
        canvas.drawText("5문제 완료 선물", cx, bandTop + h * 0.055f, text)

        // 반짝이
        drawSparkle(canvas, pack.left + w * 0.16f, pack.top + h * 0.30f, w * 0.055f, 0xCCFFFFFF.toInt())
        drawSparkle(canvas, pack.right - w * 0.15f, pack.top + h * 0.34f, w * 0.04f, 0xFFFFD75E.toInt())
        drawSparkle(canvas, pack.left + w * 0.22f, pack.top + h * 0.80f, w * 0.035f, 0xFFFF8AE2.toInt())
        drawSparkle(canvas, pack.right - w * 0.20f, pack.top + h * 0.78f, w * 0.05f, 0xCCFFFFFF.toInt())
    }

    private fun drawPokeball(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        fill.shader = null
        fill.color = 0x33000000
        canvas.drawCircle(cx, cy + dp(2), r, fill)
        fill.color = 0xFFF5F7FF.toInt()
        canvas.drawCircle(cx, cy, r, fill)
        canvas.save()
        canvas.clipRect(cx - r, cy - r, cx + r, cy)
        fill.color = 0xFFEE1515.toInt()
        canvas.drawCircle(cx, cy, r, fill)
        canvas.restore()
        fill.color = 0xFF10142B.toInt()
        canvas.drawRect(cx - r, cy - r * 0.13f, cx + r, cy + r * 0.13f, fill)
        canvas.drawCircle(cx, cy, r * 0.36f, fill)
        fill.color = 0xFFF5F7FF.toInt()
        canvas.drawCircle(cx, cy, r * 0.23f, fill)
        fill.color = 0xFFFFCB05.toInt()
        canvas.drawCircle(cx, cy, r * 0.11f, fill)
        stroke.color = 0x8810142B.toInt()
        stroke.strokeWidth = dp(1.2f)
        canvas.drawCircle(cx, cy, r, stroke)
    }

    private fun drawSparkle(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
        fill.shader = null
        fill.color = color
        val path = Path().apply {
            moveTo(cx, cy - size)
            quadTo(cx + size * 0.16f, cy - size * 0.16f, cx + size, cy)
            quadTo(cx + size * 0.16f, cy + size * 0.16f, cx, cy + size)
            quadTo(cx - size * 0.16f, cy + size * 0.16f, cx - size, cy)
            quadTo(cx - size * 0.16f, cy - size * 0.16f, cx, cy - size)
        }
        canvas.drawPath(path, fill)
    }

    private fun drawPerforation(canvas: Canvas, y: Float) {
        stroke.shader = null
        val fade = (1f - tearProgress * 0.85f).coerceIn(0f, 1f)
        stroke.color = (((0.6f * fade) * 255).toInt() shl 24) or 0x00FFFFFF
        stroke.strokeWidth = dp(1.4f)
        stroke.pathEffect = DashPathEffect(floatArrayOf(dp(3.2f), dp(3.4f)), 0f)
        canvas.drawLine(pack.left + dp(6), y, pack.right - dp(6), y, stroke)
        stroke.pathEffect = null
        // 양쪽 뜯기 홈
        fill.shader = null
        fill.color = 0xCCFFFFFF.toInt()
        val notch = dp(4f)
        val p = Path().apply {
            moveTo(pack.left - dp(1f), y - notch)
            lineTo(pack.left + notch, y)
            lineTo(pack.left - dp(1f), y + notch)
            close()
        }
        canvas.drawPath(p, fill)
        val p2 = Path().apply {
            moveTo(pack.right + dp(1f), y - notch)
            lineTo(pack.right - notch, y)
            lineTo(pack.right + dp(1f), y + notch)
            close()
        }
        canvas.drawPath(p2, fill)
    }

    private fun drawTearHint(canvas: Canvas) {
        val w = pack.width()
        val y = pack.top + stripHeight + pack.height() * 0.042f
        text.shader = null
        text.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        text.textAlign = Paint.Align.CENTER
        text.textSize = w * 0.052f
        text.color = ((hintAlpha * 225).toInt() shl 24) or 0x00F5F7FF
        val label = "←  절취선을 옆으로 밀어서 뜯기  →"
        canvas.drawText(label, pack.centerX(), y, text)
    }

    /** 절취선을 따라 미끄러지는 손가락 가이드 */
    private fun drawSwipeGuide(canvas: Canvas) {
        val y = pack.top + stripHeight
        val startX = pack.left + pack.width() * 0.26f
        val endX = pack.right - pack.width() * 0.26f
        val span = endX - startX
        val x = startX + span * hintWave
        val a = (hintAlpha * (1f - hintWave * 0.25f)).coerceIn(0f, 1f)
        fill.shader = null
        for (k in 1..3) {
            val tx = x - span * 0.055f * k
            val alpha = (a * 0.55f / k * 255).toInt().coerceIn(0, 255)
            fill.color = (alpha shl 24) or 0x00FFE9A8
            canvas.drawCircle(tx, y, dp(3.4f - k * 0.7f), fill)
        }
        fill.color = ((a * 255).toInt().coerceIn(0, 255) shl 24) or 0x00FFF6DF
        canvas.drawCircle(x, y, dp(5f), fill)
        fill.color = ((a * 160).toInt().coerceIn(0, 255) shl 24) or 0x00FFD75E
        canvas.drawCircle(x, y, dp(9f), fill)
    }

    private fun drawRipFlash(canvas: Canvas) {
        val y = pack.top + stripHeight
        val a = (1f - stripFly / 0.15f).coerceIn(0f, 1f)
        stroke.shader = null
        stroke.pathEffect = null
        for (i in 0..3) {
            stroke.color = ((a * (70 - i * 16)).toInt().coerceAtLeast(0) shl 24) or 0x00FFE9A8
            stroke.strokeWidth = dp(1f + i * 3f)
            canvas.drawLine(pack.left, y, pack.right, y, stroke)
        }
    }

    private fun dp(v: Number): Float = v.toFloat() * resources.displayMetrics.density

    // ---------------------------------------------------------------- 터치

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (torn || tearAnimator != null) return true
        val w = pack.width().coerceAtLeast(1f)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                dragging = true
                parent?.requestDisallowInterceptTouchEvent(true)
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (!dragging) return true
                val progress = (abs(event.x - downX) / (w * 0.52f)).coerceIn(0f, 1f)
                if (progress > 0.01f && tearProgress < 0.01f) {
                    listener?.onTearStart()
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                }
                if (progress > tearProgress) {
                    tearProgress = progress
                    listener?.onTearProgress(progress)
                }
                if (progress >= 0.99f) {
                    dragging = false
                    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    listener?.onTearComplete()
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!dragging) return true
                dragging = false
                val moved = abs(event.x - downX) + abs(event.y - downY)
                when {
                    tearProgress >= 0.30f -> {
                        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        listener?.onTearComplete()
                    }
                    event.actionMasked == MotionEvent.ACTION_UP && moved < dp(14f) -> performClick()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    // ---------------------------------------------------------------- 연출

    /** 찢어진 윗부분이 빛을 남기며 날아간다. 다 날아가면 [onRipped] 를 부른다. */
    fun rip(onRipped: () -> Unit) {
        if (torn) return
        torn = true
        stopHintPulse()
        tearProgress = 1f
        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        tearAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 430
            interpolator = DecelerateInterpolator(1.4f)
            addUpdateListener {
                stripFly = it.animatedValue as Float
                invalidate()
            }
            doOnEnd {
                tearAnimator = null
                onRipped()
            }
            start()
        }
    }

    /** 안내 문구를 살짝 깜빡이게 한다. */
    fun startHintPulse() {
        if (hintAnimator != null) return
        hintAnimator = ValueAnimator.ofFloat(1f, 0.45f).apply {
            duration = 760
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener {
                hintAlpha = it.animatedValue as Float
                invalidate()
            }
            start()
        }
        waveAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1500
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener {
                hintWave = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    fun stopHintPulse() {
        hintAnimator?.cancel()
        hintAnimator = null
        waveAnimator?.cancel()
        waveAnimator = null
        hintAlpha = 1f
        hintWave = 0f
        invalidate()
    }

    override fun onDetachedFromWindow() {
        stopHintPulse()
        tearAnimator?.cancel()
        tearAnimator = null
        super.onDetachedFromWindow()
    }

    companion object {
        /** 가로 : 세로 */
        const val RATIO = 0.62f
    }
}

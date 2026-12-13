package com.skimgh20.pocketstudy

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable

/** 등급별 배지·테두리·글로우 모양을 한 곳에서 만든다. */
object GradeStyle {

    /** 배지 글자색(밝은 색 위의 어두운 글자) */
    val BADGE_TEXT = 0xFF0B1026.toInt()

    fun nameColor(grade: CardGrade): Int = if (grade == CardGrade.C) 0xFFDCE3FF.toInt() else grade.accent

    /** 등급 배지: 둥근 사각형 + (고등급은 그라데이션) */
    fun badge(context: Context, grade: CardGrade): GradientDrawable {
        val d = GradientDrawable()
        d.cornerRadius = 7f * context.resources.displayMetrics.density
        d.colors = badgeColors(grade)
        d.setStroke((1f * context.resources.displayMetrics.density).toInt().coerceAtLeast(1), 0x66FFFFFF)
        return d
    }

    /** 배지 배경색 — UR 골드, SAR 오렌지→핑크, SSR 무지개, 나머지는 등급 색 */
    private fun badgeColors(grade: CardGrade): IntArray = when (grade) {
        CardGrade.UR -> intArrayOf(0xFFFFE9A0.toInt(), 0xFFFFB84D.toInt())
        CardGrade.SAR -> intArrayOf(0xFFFFC46B.toInt(), 0xFFFF6FA8.toInt())
        CardGrade.SSR -> intArrayOf(
            0xFFFF7AC6.toInt(), 0xFFFFD75E.toInt(), 0xFF66E6D0.toInt(), 0xFF8C9BFF.toInt()
        )
        else -> intArrayOf(grade.accent, grade.accent)
    }

    /** 카드 테두리(프레임) — 등급 색으로 은은하게 물들인다. */
    fun frame(context: Context, grade: CardGrade): GradientDrawable {
        val density = context.resources.displayMetrics.density
        val d = GradientDrawable()
        d.cornerRadius = 14f * density
        d.setColor(blend(0xFF0B1026.toInt(), grade.accent, 0.20f))
        d.setStroke((if (grade.rank >= CardGrade.AR.rank) 2.5f else 2f).let { (it * density).toInt() }, grade.accent)
        return d
    }

    /** 카드 뒤에서 빛나는 테두리 — 등급 색으로 차별화한다. */
    fun glow(context: Context, grade: CardGrade): GradientDrawable {
        val density = context.resources.displayMetrics.density
        val d = GradientDrawable()
        d.cornerRadius = 11f * density
        d.setColor(withAlpha(grade.accent, if (grade.rank >= CardGrade.SR.rank) 0x38 else 0x24))
        d.setStroke((3f * density).toInt(), grade.accent)
        return d
    }

    fun badgeText(grade: CardGrade): String = if (grade.shiny) "✦${grade.code}" else grade.code

    fun withAlpha(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or ((alpha and 0xFF) shl 24)

    fun blend(base: Int, over: Int, ratio: Float): Int {
        val r = (Color.red(base) * (1 - ratio) + Color.red(over) * ratio).toInt()
        val g = (Color.green(base) * (1 - ratio) + Color.green(over) * ratio).toInt()
        val b = (Color.blue(base) * (1 - ratio) + Color.blue(over) * ratio).toInt()
        return Color.rgb(r, g, b)
    }
}

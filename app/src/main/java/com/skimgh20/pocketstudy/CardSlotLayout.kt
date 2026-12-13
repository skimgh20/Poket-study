package com.skimgh20.pocketstudy

import android.content.Context
import android.util.AttributeSet
import android.widget.FrameLayout
import kotlin.math.min

/**
 * 카드 한 칸을 실제 카드 비율(가로:세로 ≈ 0.716)로 잡아 주는 프레임.
 * 부모가 주는 높이를 넘으면 높이에 맞춰 줄인다.
 */
class CardSlotLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val availW = MeasureSpec.getSize(widthMeasureSpec)
        val availH = MeasureSpec.getSize(heightMeasureSpec)
        val wMode = MeasureSpec.getMode(widthMeasureSpec)
        val hMode = MeasureSpec.getMode(heightMeasureSpec)

        var width = if (wMode == MeasureSpec.EXACTLY) availW else (availW * 0.9f).toInt()
        var height = (width / CARD_RATIO).toInt()
        if (hMode != MeasureSpec.UNSPECIFIED && height > availH) {
            height = availH
            width = min(width, (height * CARD_RATIO).toInt())
        }
        super.onMeasure(
            MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY)
        )
    }

    companion object {
        const val CARD_RATIO = 0.716f
    }
}

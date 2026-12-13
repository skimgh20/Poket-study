package com.skimgh20.pocketstudy

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.TextView

/**
 * 도감 그리드 한 칸. 모은 카드는 실제 카드 그림, 못 모은 카드는 실루엣으로 보여 준다.
 * 칸 왼쪽 위에 실제 카드 레어도 배지(C·U·R·RR·AR·SR·SAR·UR·S·SSR)를 붙인다.
 */
class CardGridAdapter(
    private val context: Context,
    private val images: ImageLoader,
    private val ownedLookup: (String) -> Int
) : BaseAdapter() {

    private val items = ArrayList<PokemonCard>()

    fun submit(list: List<PokemonCard>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun getCount(): Int = items.size
    override fun getItem(position: Int): PokemonCard = items[position]
    override fun getItemId(position: Int): Long = items[position].id.hashCode().toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
        val view = convertView ?: LayoutInflater.from(context).inflate(R.layout.item_card, parent, false)
        val card = items[position]
        val image = view.findViewById<ImageView>(R.id.cardImage)
        val emptyMark = view.findViewById<TextView>(R.id.emptyMark)
        val badge = view.findViewById<TextView>(R.id.ownedBadge)
        val gradeBadge = view.findViewById<TextView>(R.id.gradeBadge)
        val name = view.findViewById<TextView>(R.id.cardName)
        val frame = view.findViewById<View>(R.id.cardFrame)

        frame.background = GradeStyle.frame(context, card.grade)

        gradeBadge.text = GradeStyle.badgeText(card.grade)
        gradeBadge.background = GradeStyle.badge(context, card.grade)
        gradeBadge.setTextColor(GradeStyle.BADGE_TEXT)
        gradeBadge.contentDescription = "${card.grade.code} ${card.grade.label}"
        gradeBadge.alpha = 1f

        val count = ownedLookup(card.id)
        if (count > 0) {
            image.visibility = View.VISIBLE
            image.setImageDrawable(null)
            image.contentDescription = "${card.nameKo}, ${card.grade.code} ${card.grade.label}"
            emptyMark.visibility = View.GONE
            badge.visibility = View.VISIBLE
            badge.text = "×$count"
            name.text = card.nameKo
            name.setTextColor(0xFFF5F7FF.toInt())
            images.load(card.imageSmall, image)
        } else {
            image.tag = null
            image.visibility = View.INVISIBLE
            image.setImageDrawable(null)
            image.contentDescription = "아직 못 모은 카드"
            emptyMark.visibility = View.VISIBLE
            badge.visibility = View.GONE
            name.text = "${card.grade.code} · ???"
            name.setTextColor(0xFF6E7BA8.toInt())
            gradeBadge.alpha = 0.85f
        }
        return view
    }

    companion object {
        fun tierTint(color: Int): GradientDrawable = GradientDrawable().apply {
            cornerRadius = 24f
            setColor(color)
        }
    }
}

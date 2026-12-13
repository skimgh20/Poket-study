package com.skimgh20.pocketstudy

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Dialog
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/**
 * 카드팩 개봉 화면.
 *
 * 1) 부스터팩이 크게 보인다. 절취선을 옆으로 밀어 찢으면(또는 탭하면) 윗부분이 빛을 남기며 날아간다.
 * 2) 카드 3장이 뒷면으로 나온다. 아이가 한 장씩 탭해서 3D 플립으로 뒤집어 확인한다.
 * 3) 등급이 높은 카드는 뒤집기 전부터 테두리가 등급 색으로 빛나 기대감을 준다.
 *    뒤집으면 카드 이름 옆에 실제 등급 배지(C·U·R·RR·AR·SR·SAR·UR·S·SSR)가 붙는다.
 *
 * 화면 회전 등으로 다시 만들어져도 팩을 두 번 소모하지 않도록
 * 뽑은 카드/뒤집은 상태를 savedInstanceState 에 저장하고 그대로 복원한다.
 */
class PackActivity : AppCompatActivity(), BoosterPackView.Listener {

    private lateinit var store: ProfileStore
    private lateinit var repo: CardRepository
    private lateinit var images: ImageLoader
    private var profile = Profile.BIG
    private var kind = PackKind.BASIC

    private lateinit var packView: BoosterPackView
    private lateinit var cardRow: LinearLayout
    private lateinit var flash: View
    private lateinit var packTitle: TextView
    private lateinit var packSub: TextView
    private lateinit var packResult: TextView
    private lateinit var doneButton: TextView

    private var stage = STAGE_PACK
    private var results: List<PackCard> = emptyList()
    private val flipped = ArrayList<Boolean>()
    private val glowAnims = HashMap<Int, ObjectAnimator>()
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = ProfileStore(this)
        repo = CardRepository(this)
        images = ImageLoader.get(this)
        profile = Profile.fromKey(intent.getStringExtra(EXTRA_PROFILE))
        kind = PackKind.fromKey(intent.getStringExtra(EXTRA_PACK_KIND))

        setContentView(R.layout.activity_pack)
        packView = findViewById(R.id.packView)
        cardRow = findViewById(R.id.cardRow)
        flash = findViewById(R.id.flash)
        packTitle = findViewById(R.id.packTitle)
        packSub = findViewById(R.id.packSub)
        packResult = findViewById(R.id.packResult)
        doneButton = findViewById(R.id.doneButton)

        packView.listener = this
        packSub.text = "${profile.emoji} ${profile.shortLabel} · ${kind.emoji} ${kind.label} · 카드 3장"

        val packs = store.packs(profile, kind)
        if (packs <= 0) {
            packTitle.text = "카드팩이 없어요"
            packSub.text = "공부를 5문제 마치면 팩을 받을 수 있어요"
            packView.isEnabled = false
        } else {
            packTitle.text = "카드팩을 탭해서 열어 봐!"
            packResult.text = "가진 ${kind.label} ${packs}개 · ${kind.blurb}"
        }

        packView.setOnClickListener { openPack() }
        doneButton.setOnClickListener { finish() }

        if (savedInstanceState?.getBoolean(KEY_OPENED, false) == true) {
            restore(savedInstanceState)
        } else {
            packView.startHintPulse()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val opened = stage != STAGE_PACK && results.isNotEmpty()
        outState.putBoolean(KEY_OPENED, opened)
        if (!opened) return
        outState.putStringArrayList(KEY_CARD_IDS, ArrayList(results.map { it.card.id }))
        outState.putBooleanArray(KEY_IS_NEW, results.map { it.isNew }.toBooleanArray())
        outState.putIntArray(KEY_COUNTS, results.map { it.newCount }.toIntArray())
        outState.putBooleanArray(KEY_FLIPPED, flipped.toBooleanArray())
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        glowAnims.values.forEach { it.cancel() }
        glowAnims.clear()
        super.onDestroy()
    }

    // ------------------------------------------------------------ 팩 뜯기

    private fun openPack() {
        if (stage != STAGE_PACK) return
        if (!store.takePack(profile, kind)) {
            Toast.makeText(this, "카드팩이 없어요. 공부를 5문제 마치면 팩을 받아요!", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        store.addOpenedPacks(profile, 1)

        val drawn = PackOpener().open(repo.cards, kind)
        if (drawn.isEmpty()) {
            finish()
            return
        }
        val counts = store.addCards(profile, drawn.map { it.card.id })
        results = drawn.map { p ->
            val c = counts[p.card.id] ?: 1
            p.copy(isNew = c == 1, newCount = c)
        }
        flipped.clear()
        results.forEach { flipped.add(false) }

        // 상태는 바로 확정한다(회전/재생성 대비). 연출은 그 위에 얹는다.
        stage = STAGE_CARDS
        packView.stopHintPulse()
        packTitle.text = "쫙! 하고 뜯는다!"
        packSub.text = if (kind == PackKind.BASIC) "빛이 번쩍 ✨" else "${kind.emoji} ${kind.guaranteedLabel} 확정!"
        buildCards(results, animateIn = true)
        packResult.text = "카드를 한 장씩 탭해서 뒤집어 봐!"

        packView.rip { onRipped() }
    }

    /** 찢어진 팩이 완전히 사라진 뒤: 빛이 터지고 카드가 떠오른다. */
    private fun onRipped() {
        flash.animate().alpha(0.95f).setDuration(110).withEndAction {
            packView.visibility = View.GONE
            packTitle.text = "카드 3장이 나왔다!"
            packSub.text = "등급이 높은 카드는 테두리가 빛나요 ✨"
            cardRow.animate().alpha(1f).setDuration(220).start()
            applyEntranceAnimation()
            flash.animate().alpha(0f).setDuration(400).start()
        }.start()
    }

    // ------------------------------------------------------------ 터치(찢기) 콜백

    override fun onTearStart() {
        packTitle.text = "옆으로 쫙~!"
        packSub.text = "조금만 더 밀면 뜯어져요"
    }

    override fun onTearProgress(progress: Float) {
        if (progress > 0.45f) packSub.text = "거의 다 왔어! 조금만 더!"
    }

    override fun onTearComplete() {
        if (stage != STAGE_PACK) return
        openPack()
    }

    // ------------------------------------------------------------ 카드

    private fun buildCards(list: List<PackCard>, animateIn: Boolean) {
        cardRow.removeAllViews()
        val inflater = LayoutInflater.from(this)
        cardRow.alpha = if (animateIn) 0f else 1f
        cardRow.visibility = View.VISIBLE

        list.forEachIndexed { index, result ->
            val cell = inflater.inflate(R.layout.view_pack_card, cardRow, false)
            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            lp.setMargins(dp(4), 0, dp(4), 0)
            cell.layoutParams = lp
            cell.rotation = (index - 1) * 2.5f
            cell.alpha = 1f

            val holder = cell.findViewById<View>(R.id.cardHolder)
            val back = cell.findViewById<View>(R.id.cardBack)
            val image = cell.findViewById<ImageView>(R.id.cardImage)
            val glow = cell.findViewById<View>(R.id.cardGlow)
            val name = cell.findViewById<TextView>(R.id.cardName)
            val mark = cell.findViewById<TextView>(R.id.cardBackMark)
            val gradeBadge = cell.findViewById<TextView>(R.id.cardGradeBadge)

            holder.contentDescription = "카드 ${index + 1}번, 탭해서 뒤집기"
            holder.cameraDistance = resources.displayMetrics.density * 2600f
            holder.rotationY = if (animateIn) -92f else 0f
            holder.scaleX = if (animateIn) 0.82f else 1f
            holder.scaleY = if (animateIn) 0.82f else 1f
            back.visibility = View.VISIBLE
            image.visibility = View.INVISIBLE
            name.visibility = View.INVISIBLE
            mark.visibility = View.VISIBLE
            gradeBadge.visibility = View.GONE

            // 뒤집기 전에도 등급 색으로 테두리가 빛난다 (R 이상)
            val grade = result.card.grade
            if (grade.rank >= CardGrade.R.rank) {
                glow.background = GradeStyle.glow(this, grade)
                glow.visibility = View.VISIBLE
                startGlow(index, glow, strong = false)
            } else {
                glow.visibility = View.GONE
            }
            mark.text = "탭!"
            mark.setTextColor(GradeStyle.nameColor(grade))

            holder.setOnClickListener { onCardTapped(index) }
            cardRow.addView(cell)
        }
    }

    private fun applyEntranceAnimation() {
        for (i in 0 until cardRow.childCount) {
            val cell = cardRow.getChildAt(i)
            val holder = cell.findViewById<View>(R.id.cardHolder)
            holder.animate()
                .rotationY(0f).scaleX(1f).scaleY(1f)
                .setStartDelay(90L * i)
                .setDuration(360)
                .setInterpolator(OvershootInterpolator(1.1f))
                .start()
            cell.translationY = dp(18).toFloat()
            cell.animate().translationY(0f).setStartDelay(90L * i).setDuration(300).start()
        }
    }

    private fun onCardTapped(index: Int) {
        if (index !in results.indices) return
        if (flipped.getOrNull(index) == true) {
            // 이미 뒤집은 카드는 크게 감상할 수 있게 한다.
            showCardDialog(index)
            return
        }
        flipped[index] = true
        revealFace(index, animated = true)
        updateProgress()
        if (flipped.all { it }) showSummary()
    }

    private fun revealFace(index: Int, animated: Boolean) {
        val cell = cardRow.getChildAt(index) ?: return
        val result = results[index]
        val holder = cell.findViewById<View>(R.id.cardHolder)
        val back = cell.findViewById<View>(R.id.cardBack)
        val image = cell.findViewById<ImageView>(R.id.cardImage)
        val glow = cell.findViewById<View>(R.id.cardGlow)
        val name = cell.findViewById<TextView>(R.id.cardName)
        val gradeBadge = cell.findViewById<TextView>(R.id.cardGradeBadge)

        back.visibility = View.GONE
        image.visibility = View.VISIBLE
        image.contentDescription = result.card.nameKo
        images.load(result.card.imageLarge, image)

        // 카드 위에 실제 등급 배지 (C·U·R·RR·AR·SR·SAR·UR·S·SSR)
        gradeBadge.text = GradeStyle.badgeText(result.card.grade)
        gradeBadge.background = GradeStyle.badge(this, result.card.grade)
        gradeBadge.setTextColor(GradeStyle.BADGE_TEXT)
        gradeBadge.contentDescription = "${result.card.grade.code} ${result.card.grade.label}"
        gradeBadge.visibility = View.VISIBLE

        name.visibility = View.VISIBLE
        name.text = buildString {
            append(result.card.nameKo)
            if (result.isNew) append("  NEW!")
            else if (result.newCount > 1) append("  ×${result.newCount}")
        }
        name.setTextColor(GradeStyle.nameColor(result.card.grade))

        if (result.card.grade.rank >= CardGrade.R.rank) {
            glow.background = GradeStyle.glow(this, result.card.grade)
            glow.visibility = View.VISIBLE
            startGlow(index, glow, strong = true)
        }

        holder.cameraDistance = resources.displayMetrics.density * 2600f
        if (animated) {
            holder.rotationY = -92f
            holder.animate()
                .rotationY(0f)
                .setDuration(330)
                .setInterpolator(OvershootInterpolator(1.25f))
                .start()
        } else {
            holder.rotationY = 0f
        }

        if (result.card.grade.rank >= CardGrade.SR.rank) {
            flash.animate().alpha(0.42f).setDuration(90)
                .withEndAction { flash.animate().alpha(0f).setDuration(300).start() }
                .start()
        }
    }

    private fun startGlow(index: Int, glow: View, strong: Boolean) {
        glowAnims.remove(index)?.cancel()
        glow.alpha = if (strong) 0.35f else 0.12f
        val anim = ObjectAnimator.ofFloat(
            glow, View.ALPHA,
            if (strong) 0.35f else 0.12f,
            if (strong) 1f else 0.55f
        ).apply {
            duration = if (strong) 720 else 1100
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
        }
        anim.start()
        glowAnims[index] = anim
    }

    // ------------------------------------------------------------ 상태 복원 / 요약

    private fun restore(state: Bundle) {
        val ids = state.getStringArrayList(KEY_CARD_IDS).orEmpty()
        val isNew = state.getBooleanArray(KEY_IS_NEW) ?: BooleanArray(ids.size)
        val counts = state.getIntArray(KEY_COUNTS) ?: IntArray(ids.size)
        val faces = state.getBooleanArray(KEY_FLIPPED) ?: BooleanArray(ids.size)

        val restored = ArrayList<PackCard>(ids.size)
        ids.forEachIndexed { i, id ->
            val card = repo.byId(id)
            if (card != null) {
                restored.add(PackCard(card, isNew.getOrElse(i) { false }, counts.getOrElse(i) { 1 }))
            }
        }
        if (restored.isEmpty()) {
            stage = STAGE_PACK
            packView.startHintPulse()
            return
        }

        results = restored
        flipped.clear()
        restored.indices.forEach { flipped.add(faces.getOrElse(it) { false }) }

        stage = STAGE_CARDS
        packView.visibility = View.GONE
        packView.stopHintPulse()
        packTitle.text = "카드 3장이 나왔다!"
        packSub.text = "등급이 높은 카드는 테두리가 빛나요 ✨"
        buildCards(results, animateIn = false)
        restored.indices.forEach { if (flipped[it]) revealFace(it, animated = false) }
        updateProgress()
        if (flipped.isNotEmpty() && flipped.all { it }) showSummary()
    }

    /** 뒤집은 카드를 크게 보는 창 */
    private fun showCardDialog(index: Int) {
        val result = results.getOrNull(index) ?: return
        val dialog = Dialog(this)
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_card, null)
        dialog.setContentView(view)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.92).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        view.findViewById<View>(R.id.dialogFrame).background = GradeStyle.frame(this, result.card.grade)
        images.load(result.card.imageLarge, view.findViewById(R.id.dialogImage), maxSide = ImageLoader.FULL_MAX_SIDE)
        val badge = view.findViewById<TextView>(R.id.dialogGradeBadge)
        badge.text = GradeStyle.badgeText(result.card.grade)
        badge.background = GradeStyle.badge(this, result.card.grade)
        badge.setTextColor(GradeStyle.BADGE_TEXT)
        view.findViewById<TextView>(R.id.dialogName).text = result.card.nameKo
        view.findViewById<TextView>(R.id.dialogMeta).text =
            "${result.card.grade.code} · ${result.card.grade.label} · 도감 ×${result.newCount}"
        view.findViewById<TextView>(R.id.dialogRarity).text =
            "${result.card.whereFrom()} · 원본 표기 · ${result.card.rarity}"
        view.findViewById<TextView>(R.id.dialogClose).setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    private fun updateProgress() {
        val n = flipped.count { it }
        if (n == 0) {
            packResult.text = "카드를 한 장씩 탭해서 뒤집어 봐!"
        } else if (n < results.size) {
            packResult.text = "카드 ${n} / ${results.size}장 확인! 계속 탭!"
        }
    }

    private fun showSummary() {
        val best = results.maxByOrNull { it.card.grade.rank }?.card
        val grade = best?.grade
        packResult.text = when {
            grade == null -> "카드 ${results.size}장을 도감에 담았어!"
            grade.rank >= CardGrade.UR.rank -> "🌈 ${grade.code} ${grade.label} 카드가 나왔어! 대박!"
            grade.rank >= CardGrade.AR.rank -> "✨ ${grade.code} ${grade.label} 카드가 나왔어!"
            else -> "카드 ${results.size}장을 도감에 담았어!"
        }
        if (best != null && grade != null && grade.rank >= CardGrade.AR.rank) {
            packSub.text = "${grade.code} ${grade.label} · ${best.nameKo} · ${best.rarity}"
        }
        doneButton.visibility = View.VISIBLE
    }

    /** 개발용 미리보기에서 뽑힌 카드를 확인할 때 쓴다. */
    internal val drawnCards: List<PackCard> get() = results

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_PROFILE = "profile"
        const val EXTRA_PACK_KIND = "pack_kind"
        const val STAGE_PACK = 0
        const val STAGE_CARDS = 1

        const val KEY_OPENED = "pack_opened"
        const val KEY_CARD_IDS = "pack_card_ids"
        const val KEY_IS_NEW = "pack_is_new"
        const val KEY_COUNTS = "pack_counts"
        const val KEY_FLIPPED = "pack_flipped"
    }
}

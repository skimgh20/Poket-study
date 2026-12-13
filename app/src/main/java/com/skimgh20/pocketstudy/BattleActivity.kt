package com.skimgh20.pocketstudy

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.GridView
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import kotlin.random.Random

/**
 * AI(컴퓨터)와 1 대 1 카드 배틀.
 *
 * 1) 내가 모은 카드 중 한 장을 고른다. (카드가 없으면 팩을 먼저 열라는 안내)
 * 2) 내 차례에 ⚔️ 공격 / 💥 필살기(한 번) / 🛡️ 방어(3번) 중 하나를 고른다.
 * 3) 카드가 공격하면 상대 체력이 줄고, 이어서 컴퓨터가 반격한다.
 * 4) 이기면 ⭐ 15개. 져도 잃는 별은 없다. 언제든 다시 도전할 수 있다.
 *
 * 카드 그림은 도감과 같은 [ImageLoader] 를 써서 양쪽에 크게 보여 준다.
 */
class BattleActivity : AppCompatActivity() {

    private lateinit var store: ProfileStore
    private lateinit var repo: CardRepository
    private lateinit var images: ImageLoader
    private var profile = Profile.BIG

    private val handler = Handler(Looper.getMainLooper())
    private val random = Random.Default

    private var engine: BattleEngine? = null
    private var chosen: PokemonCard? = null
    private var adapter: CardGridAdapter? = null
    private var turnInProgress = false

    // 고르기
    private lateinit var pickPanel: View
    private lateinit var pickTitle: TextView
    private lateinit var pickHint: TextView
    private lateinit var pickEmptyText: TextView
    private lateinit var pickGrid: GridView

    // 배틀
    private lateinit var battleScroll: View
    private lateinit var arena: View
    private lateinit var playerName: TextView
    private lateinit var playerGradeBadge: TextView
    private lateinit var playerHpBar: ProgressBar
    private lateinit var playerHpText: TextView
    private lateinit var playerImage: ImageView
    private lateinit var playerHitText: TextView
    private lateinit var playerHealText: TextView
    private lateinit var enemyName: TextView
    private lateinit var enemyGradeBadge: TextView
    private lateinit var enemyHpBar: ProgressBar
    private lateinit var enemyHpText: TextView
    private lateinit var enemyImage: ImageView
    private lateinit var enemyHitText: TextView
    private lateinit var enemyHealText: TextView
    private lateinit var battleLog: TextView
    private lateinit var actionRow: View
    private lateinit var attackButton: TextView
    private lateinit var skillButton: TextView
    private lateinit var guardButton: TextView
    private lateinit var skillHint: TextView
    private lateinit var resultPanel: View
    private lateinit var resultTitle: TextView
    private lateinit var resultDetail: TextView
    private lateinit var battleRecordText: TextView
    private lateinit var retryButton: TextView
    private lateinit var changeCardButton: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = ProfileStore(this)
        repo = CardRepository(this)
        images = ImageLoader.get(this)
        profile = Profile.fromKey(intent.getStringExtra(EXTRA_PROFILE))

        setContentView(R.layout.activity_battle)
        bindViews()
        setupPicker()
        setupListeners()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun bindViews() {
        pickPanel = findViewById(R.id.pickPanel)
        pickTitle = findViewById(R.id.pickTitle)
        pickHint = findViewById(R.id.pickHint)
        pickEmptyText = findViewById(R.id.pickEmptyText)
        pickGrid = findViewById(R.id.pickGrid)

        battleScroll = findViewById(R.id.battleScroll)
        arena = findViewById(R.id.arena)
        playerName = findViewById(R.id.playerName)
        playerGradeBadge = findViewById(R.id.playerGradeBadge)
        playerHpBar = findViewById(R.id.playerHpBar)
        playerHpText = findViewById(R.id.playerHpText)
        playerImage = findViewById(R.id.playerImage)
        playerHitText = findViewById(R.id.playerHitText)
        playerHealText = findViewById(R.id.playerHealText)
        enemyName = findViewById(R.id.enemyName)
        enemyGradeBadge = findViewById(R.id.enemyGradeBadge)
        enemyHpBar = findViewById(R.id.enemyHpBar)
        enemyHpText = findViewById(R.id.enemyHpText)
        enemyImage = findViewById(R.id.enemyImage)
        enemyHitText = findViewById(R.id.enemyHitText)
        enemyHealText = findViewById(R.id.enemyHealText)
        battleLog = findViewById(R.id.battleLog)
        actionRow = findViewById(R.id.actionRow)
        attackButton = findViewById(R.id.attackButton)
        skillButton = findViewById(R.id.skillButton)
        guardButton = findViewById(R.id.guardButton)
        skillHint = findViewById(R.id.skillHint)
        resultPanel = findViewById(R.id.resultPanel)
        resultTitle = findViewById(R.id.resultTitle)
        resultDetail = findViewById(R.id.resultDetail)
        battleRecordText = findViewById(R.id.battleRecordText)
        retryButton = findViewById(R.id.retryButton)
        changeCardButton = findViewById(R.id.changeCardButton)
    }

    private fun setupPicker() {
        val adapter = CardGridAdapter(this, images) { store.ownedCount(profile, it) }
        this.adapter = adapter
        pickGrid.adapter = adapter
        val mine = BattleSetup.playableCards(store, profile, repo.cards)
            .sortedByDescending { it.grade.rank }
        adapter.submit(mine)

        if (mine.isEmpty()) {
            pickTitle.text = "먼저 카드를 모아요"
            pickHint.text = "공부를 5문제 마치면 카드팩을 받아요"
            pickEmptyText.text = "먼저 팩을 열어 카드를 모아 보자! 🎁"
            pickEmptyText.visibility = View.VISIBLE
            pickGrid.visibility = View.GONE
        }

        pickGrid.onItemClickListener = android.widget.AdapterView.OnItemClickListener { _, _, position, _ ->
            val card = adapter.getItem(position)
            beginBattle(card)
        }
    }

    private fun setupListeners() {
        findViewById<TextView>(R.id.battleCloseButton).setOnClickListener { finish() }
        attackButton.setOnClickListener { play(BattleAction.ATTACK) }
        skillButton.setOnClickListener { play(BattleAction.SKILL) }
        guardButton.setOnClickListener { play(BattleAction.GUARD) }
        retryButton.setOnClickListener {
            val card = chosen
            if (card != null) beginBattle(card) else showPicker()
        }
        changeCardButton.setOnClickListener { showPicker() }
    }

    // ------------------------------------------------------------ 카드 고르기

    private fun showPicker() {
        handler.removeCallbacksAndMessages(null)
        engine = null
        turnInProgress = false
        battleScroll.visibility = View.GONE
        pickPanel.visibility = View.VISIBLE
    }

    /** 카드를 고르면 컴퓨터 카드를 뽑아 배틀을 시작한다. */
    internal fun beginBattle(card: PokemonCard) {
        val enemyCard = BattleSetup.pickOpponent(repo.cards, card, random)
        if (enemyCard == null) {
            battleLog.text = "컴퓨터 카드를 찾지 못했어요."
            return
        }
        chosen = card
        engine = BattleEngine(card, enemyCard, random)
        turnInProgress = false

        pickPanel.visibility = View.GONE
        battleScroll.visibility = View.VISIBLE
        resultPanel.visibility = View.GONE
        actionRow.visibility = View.VISIBLE
        skillHint.visibility = View.VISIBLE

        playerName.text = card.nameKo
        enemyName.text = "🤖 ${enemyCard.nameKo}"
        bindBadge(playerGradeBadge, card.grade)
        bindBadge(enemyGradeBadge, enemyCard.grade)
        images.load(card.imageLarge, playerImage, maxSide = ImageLoader.FULL_MAX_SIDE)
        images.load(enemyCard.imageLarge, enemyImage, maxSide = ImageLoader.FULL_MAX_SIDE)

        renderHp(animated = false)
        setButtonsEnabled(true)
        updateSkillButtons()
        battleLog.text = "내 차례! 무엇을 할까?"
        playerHitText.visibility = View.GONE
        enemyHitText.visibility = View.GONE
        playerHealText.visibility = View.GONE
        enemyHealText.visibility = View.GONE
        playerImage.translationX = 0f
        enemyImage.translationX = 0f
    }

    private fun bindBadge(badge: TextView, grade: CardGrade) {
        badge.text = GradeStyle.badgeText(grade)
        badge.background = GradeStyle.badge(this, grade)
        badge.setTextColor(GradeStyle.BADGE_TEXT)
        badge.contentDescription = "${grade.code} ${grade.label}"
        badge.visibility = View.VISIBLE
    }

    // ------------------------------------------------------------ 배틀

    private fun play(action: BattleAction) {
        val e = engine ?: return
        if (turnInProgress || e.isOver) return
        turnInProgress = true
        setButtonsEnabled(false)

        val step = e.playerTurn(action)
        if (step.blocked) {
            battleLog.text = when (action) {
                BattleAction.SKILL -> "필살기는 한 판에 한 번이에요! 다음엔 공격해 봐요."
                BattleAction.GUARD -> "방어는 3번까지예요! 이제 공격해 봐요."
                else -> "지금은 할 수 없어요."
            }
            turnInProgress = false
            setButtonsEnabled(true)
            updateSkillButtons()
            return
        }

        if (step.damage > 0) {
            lunge(playerImage, +1f)
            showHit(enemyHitText, step.damage)
            battleLog.text = "⚔️ 내 공격! ${e.enemy.card.nameKo}에게 ${step.damage} 데미지!"
            if (action == BattleAction.SKILL) {
                battleLog.text = "💥 필살기! ${e.enemy.card.nameKo}에게 ${step.damage} 데미지!"
            }
        } else {
            showHeal(playerHealText, step.heal)
            battleLog.text = "🛡️ 방어! 이번 공격은 절반만 받고 체력을 ${step.heal} 회복했어요."
        }
        renderHp(animated = true)
        updateSkillButtons()

        if (step.outcome == BattleOutcome.WIN) {
            handler.postDelayed({ finishBattle(BattleOutcome.WIN) }, 620)
            return
        }
        handler.postDelayed({ enemyTurn() }, 820)
    }

    private fun enemyTurn() {
        val e = engine ?: return
        if (e.isOver) return
        val step = e.enemyTurn()

        if (step.damage > 0) {
            lunge(enemyImage, -1f)
            showHit(playerHitText, step.damage)
            battleLog.text = when (step.action) {
                BattleAction.SKILL -> "🤖 컴퓨터의 필살기! 내가 ${step.damage} 데미지를 받았어요."
                else -> "🤖 컴퓨터의 공격! 내가 ${step.damage} 데미지를 받았어요."
            }
        } else {
            showHeal(enemyHealText, step.heal)
            battleLog.text = "🤖 컴퓨터가 방어하며 체력을 ${step.heal} 회복했어요."
        }
        renderHp(animated = true)
        updateSkillButtons()

        if (step.outcome == BattleOutcome.LOSE) {
            handler.postDelayed({ finishBattle(BattleOutcome.LOSE) }, 620)
            return
        }
        turnInProgress = false
        setButtonsEnabled(true)
        battleLog.append("  내 차례!")
    }

    private fun finishBattle(outcome: BattleOutcome) {
        turnInProgress = true
        setButtonsEnabled(false)
        actionRow.visibility = View.GONE
        skillHint.visibility = View.GONE

        val stars = BattleRules.starsFor(outcome)
        if (stars > 0) store.addPoints(profile, stars)
        store.addBattleResult(profile, won = outcome == BattleOutcome.WIN)

        resultPanel.visibility = View.VISIBLE
        if (outcome == BattleOutcome.WIN) {
            resultTitle.text = "승리! 🏆"
            resultTitle.setTextColor(android.graphics.Color.parseColor("#FFCB05"))
            resultDetail.text = "⭐ +$stars 받았어요!"
            battleLog.text = "내 카드가 이겼어요! 정말 멋져요 🎉"
        } else {
            resultTitle.text = "아쉽다! 다시 도전 💪"
            resultTitle.setTextColor(android.graphics.Color.parseColor("#FF8A9B"))
            resultDetail.text = "져도 별을 잃지 않아요. 한 번 더 해 봐요!"
            battleLog.text = "컴퓨터가 이겼어요. 다른 카드로도 도전해 봐요!"
        }
        battleRecordText.text = battleRecordLine()
    }

    private fun battleRecordLine(): String {
        val wins = store.battleWins(profile)
        val losses = store.battleLosses(profile)
        val streak = store.battleStreak(profile)
        val best = store.battleBestStreak(profile)
        val streakText = if (streak > 0) " · 연승 $streak" else ""
        return "⚔️ ${wins}승 ${losses}패$streakText · 최고 연승 $best"
    }

    private fun setButtonsEnabled(enabled: Boolean) {
        attackButton.isEnabled = enabled
        guardButton.isEnabled = enabled
        attackButton.alpha = if (enabled) 1f else 0.5f
        guardButton.alpha = if (enabled) 1f else 0.5f
        skillButton.isEnabled = enabled && engine?.player?.skillUsed == false
        guardButton.isEnabled = enabled && (engine?.player?.guardsLeft ?: 0) > 0
        updateSkillButtons()
    }

    private fun updateSkillButtons() {
        val p = engine?.player ?: return
        skillButton.alpha = if (p.skillUsed) 0.4f else if (attackButton.isEnabled) 1f else 0.6f
        skillButton.text = if (p.skillUsed) "💥 사용함" else "💥 필살기"
        guardButton.text = "🛡️ 방어 ${p.guardsLeft}"
        guardButton.alpha = if (p.guardsLeft <= 0) 0.4f else if (attackButton.isEnabled) 1f else 0.6f
    }

    // ------------------------------------------------------------ 표시

    private fun renderHp(animated: Boolean) {
        val e = engine ?: return
        renderBar(playerHpBar, playerHpText, e.player.hp, e.player.maxHp, animated)
        renderBar(enemyHpBar, enemyHpText, e.enemy.hp, e.enemy.maxHp, animated)
    }

    private fun renderBar(bar: ProgressBar, label: TextView, hp: Int, maxHp: Int, animated: Boolean) {
        bar.max = maxHp
        val target = hp.coerceIn(0, maxHp)
        if (animated) {
            val from = bar.progress
            if (from != target) {
                android.animation.ObjectAnimator.ofInt(bar, "progress", from, target)
                    .setDuration(280)
                    .start()
            }
        } else {
            bar.progress = target
        }
        label.text = "HP $hp / $maxHp"
    }

    private fun lunge(view: View, direction: Float) {
        val distance = (10 * resources.displayMetrics.density) * direction
        view.animate().translationX(distance).setDuration(110).withEndAction {
            view.animate().translationX(0f).setDuration(160).start()
        }.start()
    }

    private fun showHit(view: TextView, damage: Int) {
        view.text = "−$damage"
        view.visibility = View.VISIBLE
        view.alpha = 1f
        view.translationY = 0f
        view.animate().translationY(-dp(34).toFloat()).alpha(0f).setDuration(760).withEndAction {
            view.visibility = View.GONE
        }.start()
    }

    private fun showHeal(view: TextView, heal: Int) {
        if (heal <= 0) return
        view.text = "+$heal"
        view.visibility = View.VISIBLE
        view.alpha = 1f
        view.translationY = 0f
        view.animate().translationY(-dp(28).toFloat()).alpha(0f).setDuration(760).withEndAction {
            view.visibility = View.GONE
        }.start()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    // ------------------------------------------------------------ 테스트·미리보기용

    internal fun engineOrNull(): BattleEngine? = engine

    internal fun chosenCardOrNull(): PokemonCard? = chosen

    internal fun playableCards(): List<PokemonCard> =
        BattleSetup.playableCards(store, profile, repo.cards)

    internal fun isPickingCards(): Boolean = pickPanel.visibility == View.VISIBLE

    /** 미리보기 화면을 찍을 때 체력 바를 애니메이션 없이 최종 값으로 맞춘다. */
    internal fun settleHpBars() = renderHp(animated = false)

    companion object {
        const val EXTRA_PROFILE = "profile"
    }
}

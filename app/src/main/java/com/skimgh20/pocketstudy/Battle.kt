package com.skimgh20.pocketstudy

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/** 등급 하나의 배틀 능력치 */
data class BattleStats(val hp: Int, val atk: Int)

/** 내 차례에 고를 수 있는 행동 */
enum class BattleAction(val label: String, val emoji: String) {
    ATTACK("공격", "⚔️"),
    SKILL("필살기", "💥"),
    GUARD("방어", "🛡️")
}

enum class BattleOutcome { ONGOING, WIN, LOSE }

/**
 * 카드 배틀 규칙.
 *
 * 아이들이 셈을 해 볼 수 같이 딱 떨어지는 숫자로 맞췄다.
 * 높은 등급 카드를 뽑을수록 체력·공격력이 세져서 배틀이 쉬워진다.
 */
object BattleRules {
    /** 이기면 받는 별 */
    const val WIN_STARS = 15

    /** 방어는 한 판에 3번까지 */
    const val MAX_GUARDS = 3

    /** 방어 중에 받는 피해 비율 (절반) */
    const val GUARD_DAMAGE_FACTOR = 0.5f

    /** 필살기 = 공격력 × 2 + 4, 한 판에 한 번 */
    const val SKILL_MULTIPLIER = 2
    const val SKILL_BONUS = 4

    fun stats(grade: CardGrade): BattleStats = when (grade) {
        CardGrade.C -> BattleStats(hp = 80, atk = 12)
        CardGrade.U -> BattleStats(hp = 90, atk = 14)
        CardGrade.R -> BattleStats(hp = 110, atk = 17)
        CardGrade.RR -> BattleStats(hp = 130, atk = 20)
        CardGrade.AR -> BattleStats(hp = 140, atk = 22)
        CardGrade.SR -> BattleStats(hp = 170, atk = 27)
        CardGrade.SAR -> BattleStats(hp = 185, atk = 30)
        CardGrade.UR -> BattleStats(hp = 195, atk = 32)
        CardGrade.S -> BattleStats(hp = 200, atk = 34)
        CardGrade.SSR -> BattleStats(hp = 210, atk = 37)
    }

    fun starsFor(outcome: BattleOutcome): Int =
        if (outcome == BattleOutcome.WIN) WIN_STARS else 0

    /** 방어하며 회복하는 체력 */
    fun guardHeal(stats: BattleStats): Int = max(6, stats.hp / 10)
}

/** 배틀에 나서는 카드 한 장의 상태 */
class Fighter(val card: PokemonCard) {
    val stats: BattleStats = BattleRules.stats(card.grade)
    val maxHp: Int = stats.hp

    var hp: Int = stats.hp
        private set

    /** 필살기는 한 판에 한 번 */
    var skillUsed: Boolean = false
        private set

    /** 남은 방어 횟수 */
    var guardsLeft: Int = BattleRules.MAX_GUARDS
        private set

    /** 지금 방어 자세인지 (다음에 받는 공격을 절반으로) */
    var guarding: Boolean = false
        private set

    fun damage(amount: Int): Int {
        val blocked = if (guarding) {
            guarding = false
            (amount * BattleRules.GUARD_DAMAGE_FACTOR).toInt().coerceAtLeast(1)
        } else {
            amount
        }
        hp = max(0, hp - blocked)
        return blocked
    }

    /** 체력을 채우고 실제로 채운 양을 돌려준다. */
    fun heal(amount: Int): Int {
        val before = hp
        hp = min(maxHp, hp + amount)
        return hp - before
    }

    fun useSkill() {
        skillUsed = true
    }

    fun useGuard(): Boolean {
        if (guardsLeft <= 0) return false
        guardsLeft--
        guarding = true
        return true
    }

    val isDown: Boolean get() = hp <= 0

    /** 테스트·미리보기에서 체력을 맞출 때 */
    internal fun setHpForTest(value: Int) {
        hp = value.coerceIn(0, maxHp)
    }
}

/** 한 번의 행동 결과 */
data class TurnStep(
    val action: BattleAction,
    val damage: Int,
    val heal: Int,
    val outcome: BattleOutcome,
    val blocked: Boolean = false
)

/**
 * 1 대 1 턴제 배틀.
 * 내가 행동하면 [playerTurn], 그다음 컴퓨터가 [enemyTurn] 으로 반격한다.
 * 먼저 체력이 0이 되는 쪽이 진다.
 */
class BattleEngine(
    val playerCard: PokemonCard,
    val enemyCard: PokemonCard,
    private val random: Random = Random.Default
) {
    val player = Fighter(playerCard)
    val enemy = Fighter(enemyCard)

    var outcome: BattleOutcome = BattleOutcome.ONGOING
        private set

    val isOver: Boolean get() = outcome != BattleOutcome.ONGOING

    fun playerTurn(action: BattleAction): TurnStep {
        if (isOver) return TurnStep(action, 0, 0, outcome, blocked = true)

        var damage = 0
        var heal = 0
        when (action) {
            BattleAction.ATTACK -> damage = attackDamage(player.stats.atk)
            BattleAction.SKILL -> {
                if (player.skillUsed) return TurnStep(action, 0, 0, outcome, blocked = true)
                player.useSkill()
                damage = skillDamage(player.stats.atk)
            }
            BattleAction.GUARD -> {
                if (!player.useGuard()) return TurnStep(action, 0, 0, outcome, blocked = true)
                heal = player.heal(BattleRules.guardHeal(player.stats))
            }
        }

        val dealt = if (damage > 0) enemy.damage(damage) else 0
        if (enemy.isDown) outcome = BattleOutcome.WIN
        return TurnStep(action, dealt, heal, outcome)
    }

    fun enemyTurn(): TurnStep {
        if (isOver) return TurnStep(BattleAction.ATTACK, 0, 0, outcome, blocked = true)

        val action = chooseEnemyAction()
        var damage = 0
        var heal = 0
        when (action) {
            BattleAction.ATTACK -> damage = attackDamage(enemy.stats.atk)
            BattleAction.SKILL -> {
                enemy.useSkill()
                damage = skillDamage(enemy.stats.atk)
            }
            BattleAction.GUARD -> heal = enemy.heal(BattleRules.guardHeal(enemy.stats))
        }

        val dealt = if (damage > 0) player.damage(damage) else 0
        if (player.isDown) outcome = BattleOutcome.LOSE
        return TurnStep(action, dealt, heal, outcome)
    }

    /** 기본 공격은 공격력 ±1 */
    private fun attackDamage(atk: Int): Int = (atk + random.nextInt(-1, 2)).coerceAtLeast(1)

    private fun skillDamage(atk: Int): Int = atk * BattleRules.SKILL_MULTIPLIER + BattleRules.SKILL_BONUS

    /**
     * 컴퓨터의 선택 — 체력이 절반 아래로 떨어졌거나 가끔 필살기를 쓰고,
     * 아주 가끔 방어하며 체력을 채운다.
     */
    private fun chooseEnemyAction(): BattleAction {
        if (!enemy.skillUsed && (enemy.hp * 2 <= enemy.maxHp || random.nextInt(100) < 30)) {
            return BattleAction.SKILL
        }
        if (enemy.guardsLeft > 0 && random.nextInt(100) < 10) return BattleAction.GUARD
        return BattleAction.ATTACK
    }
}

/** 배틀 준비 — 내가 모은 카드와, 그 카드와 비슷한 세기의 컴퓨터 카드를 고른다. */
object BattleSetup {

    /** 도감에 모은(보유 장수 1장 이상) 카드만 */
    fun playableCards(store: ProfileStore, profile: Profile, cards: List<PokemonCard>): List<PokemonCard> =
        playable(cards) { store.ownedCount(profile, it) }

    fun playable(cards: List<PokemonCard>, ownedCount: (String) -> Int): List<PokemonCard> =
        cards.filter { ownedCount(it.id) > 0 }

    /**
     * 컴퓨터 카드는 내 카드와 등급이 1단계 안쪽에서 고른다.
     * 너무 세거나 너무 약한 상대가 나오지 않게 해서 초등학생도 이길 맛이 나게 한다.
     */
    fun pickOpponent(
        cards: List<PokemonCard>,
        playerCard: PokemonCard,
        random: Random = Random.Default
    ): PokemonCard? {
        if (cards.isEmpty()) return null
        val near = cards.filter {
            it.id != playerCard.id && abs(it.grade.rank - playerCard.grade.rank) <= 1
        }
        val pool = near.ifEmpty { cards.filter { it.id != playerCard.id } }.ifEmpty { cards }
        return pool[random.nextInt(pool.size)]
    }
}

package com.skimgh20.pocketstudy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** 배틀 규칙 — 등급별 능력치, 데미지, 필살기·방어, 승패, 보상. */
class BattleEngineTest {

    private fun card(id: String, grade: CardGrade) = PokemonCard(
        id = id,
        name = "Pikachu",
        nameKo = "피카츄",
        number = "1",
        setId = "test",
        rarity = grade.code,
        grade = grade,
        types = listOf("Lightning"),
        imageSmall = "https://example.com/small.png",
        imageLarge = "https://example.com/large.png"
    )

    private fun engine(
        playerGrade: CardGrade = CardGrade.R,
        enemyGrade: CardGrade = CardGrade.R,
        seed: Int = 1
    ) = BattleEngine(card("p", playerGrade), card("e", enemyGrade), Random(seed))

    // ---------------------------------------------------------------- 능력치

    @Test
    fun strongerGradesGetMoreHpAndAttack() {
        val grades = CardGrade.values().sortedBy { it.rank }
        val stats = grades.map { BattleRules.stats(it) }
        stats.forEachIndexed { i, s ->
            assertTrue("체력은 등급이 높을수록 많다: ${grades[i].code}", s.hp > 0)
            assertTrue("공격력도 0보다 크다", s.atk > 0)
            if (i > 0) {
                assertTrue(
                    "체력이 등급 순서대로 커진다: ${grades[i - 1].code}->${grades[i].code}",
                    s.hp > stats[i - 1].hp
                )
                assertTrue(
                    "공격력도 등급 순서대로 커진다",
                    s.atk > stats[i - 1].atk
                )
            }
        }
        assertEquals("C 는 HP 80 · 공격 12", BattleStats(80, 12), BattleRules.stats(CardGrade.C))
        assertEquals("SSR 은 HP 210 · 공격 37", BattleStats(210, 37), BattleRules.stats(CardGrade.SSR))
    }

    @Test
    fun fightStartsAtFullHp() {
        val e = engine(CardGrade.SR, CardGrade.C)
        assertEquals(170, e.player.hp)
        assertEquals(80, e.enemy.hp)
        assertEquals(BattleOutcome.ONGOING, e.outcome)
        assertFalse(e.isOver)
    }

    // ---------------------------------------------------------------- 데미지

    @Test
    fun basicAttackDealsAttackDamageWithinOnePoint() {
        repeat(50) { seed ->
            val e = engine(seed = seed)
            val before = e.enemy.hp
            val step = e.playerTurn(BattleAction.ATTACK)
            assertFalse(step.blocked)
            assertEquals(BattleAction.ATTACK, step.action)
            assertTrue("데미지는 공격력 ±1: ${step.damage}", step.damage in 16..18)
            assertEquals("상대 체력이 그만큼 줄어든다", before - step.damage, e.enemy.hp)
        }
    }

    @Test
    fun skillHitsHarderButOnlyOnce() {
        val e = engine()
        val atk = e.player.stats.atk
        val enemyBefore = e.enemy.hp
        val first = e.playerTurn(BattleAction.SKILL)
        assertEquals("필살기 = 공격력×2+4", atk * 2 + 4, first.damage)
        assertEquals(enemyBefore - (atk * 2 + 4), e.enemy.hp)
        assertTrue("필살기를 썼다", e.player.skillUsed)

        val hpBefore = e.enemy.hp
        val second = e.playerTurn(BattleAction.SKILL)
        assertTrue("두 번째 필살기는 막힌다", second.blocked)
        assertEquals("막히면 데미지 없음", 0, second.damage)
        assertEquals(hpBefore, e.enemy.hp)
    }

    @Test
    fun guardHalvesTheNextHitAndHeals() {
        // 컴퓨터가 공격하는 턴을 골라서 확인한다. (방어·필살기가 나오는 턴은 피한다)
        val seed = (0..500).first { s ->
            BattleEngine(card("p", CardGrade.R), card("e", CardGrade.R), Random(s))
                .enemyTurn().action == BattleAction.ATTACK
        }
        val e = BattleEngine(card("p", CardGrade.R), card("e", CardGrade.R), Random(seed))
        e.player.setHpForTest(50)
        val step = e.playerTurn(BattleAction.GUARD)
        assertFalse(step.blocked)
        assertTrue("방어하며 조금 회복한다", step.heal > 0)
        assertTrue(e.player.guarding)

        val hpBefore = e.player.hp
        val enemyStep = e.enemyTurn()
        val received = hpBefore - e.player.hp
        val maxFull = e.enemy.stats.atk + 1
        assertEquals("컴퓨터는 공격했다", BattleAction.ATTACK, enemyStep.action)
        assertEquals("받은 피해는 결과와 같다", enemyStep.damage, received)
        assertTrue(
            "방어 중에는 절반만 받는다: 받은 피해 $received / 원래 최대 $maxFull",
            received <= (maxFull * BattleRules.GUARD_DAMAGE_FACTOR).toInt() + 1
        )
        assertFalse("방어는 한 번 쓰면 풀린다", e.player.guarding)
        assertTrue(enemyStep.damage > 0)
    }

    @Test
    fun fighterDamageIsHalvedWhileGuarding() {
        val f = Fighter(card("x", CardGrade.R))
        assertTrue(f.useGuard())
        assertEquals("20 을 받으면 10", 10, f.damage(20))
        assertEquals("방어는 한 번만", 20, f.damage(20))
    }

    @Test
    fun guardIsLimitedToThreeTimes() {
        val e = engine()
        repeat(BattleRules.MAX_GUARDS) {
            val step = e.playerTurn(BattleAction.GUARD)
            assertFalse("${it + 1}번째 방어는 된다", step.blocked)
            e.enemyTurn()
        }
        assertEquals(0, e.player.guardsLeft)
        val blocked = e.playerTurn(BattleAction.GUARD)
        assertTrue("네 번째 방어는 막힌다", blocked.blocked)
    }

    // ---------------------------------------------------------------- 승패

    @Test
    fun winningWhenEnemyHpHitsZero() {
        val e = engine()
        e.enemy.setHpForTest(5)
        val step = e.playerTurn(BattleAction.ATTACK)
        assertTrue("상대가 쓰러지면 이긴다", step.outcome == BattleOutcome.WIN)
        assertEquals(0, e.enemy.hp)
        assertTrue(e.isOver)
        assertEquals(BattleOutcome.WIN, e.outcome)
    }

    @Test
    fun losingWhenPlayerHpHitsZero() {
        val e = engine()
        e.player.setHpForTest(1)
        val step = e.enemyTurn()
        assertTrue("내 체력이 0이면 진다", step.outcome == BattleOutcome.LOSE)
        assertEquals(0, e.player.hp)
        assertEquals(BattleOutcome.LOSE, e.outcome)
    }

    @Test
    fun nothingHappensAfterTheBattleEnds() {
        val e = engine()
        e.enemy.setHpForTest(1)
        e.playerTurn(BattleAction.ATTACK)
        assertTrue(e.playerTurn(BattleAction.ATTACK).blocked)
        assertTrue(e.enemyTurn().blocked)
    }

    @Test
    fun enemyFightsBackAndSometimesUsesItsSkill() {
        var skills = 0
        var attacks = 0
        repeat(200) { seed ->
            val e = engine(CardGrade.R, CardGrade.SR, seed)
            repeat(30) {
                if (!e.isOver) {
                    val step = e.enemyTurn()
                    if (step.action == BattleAction.SKILL) skills++
                    if (step.action == BattleAction.ATTACK) attacks++
                }
            }
        }
        assertTrue("컴퓨터도 공격한다: $attacks", attacks > 0)
        assertTrue("컴퓨터도 필살기를 쓴다: $skills", skills > 0)
    }

    // ---------------------------------------------------------------- 보상

    @Test
    fun onlyWinningGivesStars() {
        assertEquals(15, BattleRules.starsFor(BattleOutcome.WIN))
        assertEquals(0, BattleRules.starsFor(BattleOutcome.LOSE))
        assertEquals(0, BattleRules.starsFor(BattleOutcome.ONGOING))
    }

    // ---------------------------------------------------------------- 상대 고르기

    @Test
    fun opponentIsCloseInGradeToMyCard() {
        val cards = CardGrade.values().flatMap { g -> (1..5).map { card("${g.code}-$it", g) } }
        val me = cards.first { it.grade == CardGrade.SR }
        repeat(100) { seed ->
            val enemy = BattleSetup.pickOpponent(cards, me, Random(seed))
            assertNotNull(enemy)
            enemy!!
            assertTrue(
                "상대는 내 카드와 1단계 안쪽: ${me.grade.code} vs ${enemy.grade.code}",
                kotlin.math.abs(enemy.grade.rank - me.grade.rank) <= 1
            )
            assertFalse("내 카드가 상대로 나오지 않는다", enemy.id == me.id)
        }
    }

    @Test
    fun ownedCardsOnlyEnterBattle() {
        val stub = PlayableStub()
        val cards = listOf(
            stub.card("a", CardGrade.C),
            stub.card("b", CardGrade.R),
            stub.card("c", CardGrade.SR)
        )
        val owned = mapOf("a" to 2, "b" to 1)
        val picked = BattleSetup.playable(cards) { owned[it] ?: 0 }
        assertEquals(2, picked.size)
        assertEquals(listOf("a", "b"), picked.map { it.id })
    }

    private class PlayableStub {
        fun card(id: String, grade: CardGrade) = PokemonCard(
            id, "p", "피카츄", "1", "set", grade.code, grade,
            listOf("Lightning"), "s", "l"
        )
    }
}

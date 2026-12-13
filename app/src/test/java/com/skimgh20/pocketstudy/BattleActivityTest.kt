package com.skimgh20.pocketstudy

import android.content.Context
import android.content.Intent
import android.os.Looper
import android.view.View
import android.widget.GridView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** 카드 배틀 화면 — 카드 고르기 → 공격/반격 → 승패·보상 → 다시 도전 흐름. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w420dp-h900dp-xxhdpi")
class BattleActivityTest {

    private lateinit var context: Context
    private lateinit var store: ProfileStore
    private lateinit var repo: CardRepository
    private lateinit var controller: org.robolectric.android.controller.ActivityController<BattleActivity>
    private lateinit var activity: BattleActivity

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        // BattleActivity 가 앱과 같은 저장소를 읽으므로 테스트도 같은 저장소를 쓴다.
        store = ProfileStore(context)
        store.reset(Profile.BIG)
        store.reset(Profile.SMALL)
        store.setCurrentProfile(Profile.BIG)
        repo = CardRepository(context)
    }

    private fun launch(): BattleActivity {
        val intent = Intent(context, BattleActivity::class.java)
            .putExtra(BattleActivity.EXTRA_PROFILE, Profile.BIG.key)
        controller = Robolectric.buildActivity(BattleActivity::class.java, intent).setup()
        activity = controller.get()
        return activity
    }

    private fun text(id: Int): String = activity.findViewById<TextView>(id).text.toString()

    private fun idle(ms: Long) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    }

    private fun strongestCard(): PokemonCard = repo.cards.maxByOrNull { it.grade.rank }!!

    // ---------------------------------------------------------------- 카드 고르기

    @Test
    fun showsOnlyMyOwnedCardsToPick() {
        val mine = repo.cards.take(2)
        store.addCards(Profile.BIG, mine.map { it.id })
        launch()

        assertTrue("카드 고르기 화면", activity.isPickingCards())
        val grid = activity.findViewById<GridView>(R.id.pickGrid)
        assertEquals(View.VISIBLE, grid.visibility)
        assertEquals("모은 카드만", 2, grid.adapter.count)
        assertEquals(View.GONE, activity.findViewById<View>(R.id.pickEmptyText).visibility)
    }

    @Test
    fun withoutCardsItAsksToOpenAPackFirst() {
        launch()
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.pickEmptyText).visibility)
        assertTrue(text(R.id.pickEmptyText).contains("팩을 열어"))
        assertEquals(View.GONE, activity.findViewById<GridView>(R.id.pickGrid).visibility)
    }

    @Test
    fun pickingACardStartsTheBattleWithAnOpponent() {
        store.addCard(Profile.BIG, strongestCard().id)
        launch()
        activity.beginBattle(strongestCard())

        assertFalse("배틀 화면으로 넘어간다", activity.isPickingCards())
        val engine = activity.engineOrNull()
        assertNotNull(engine)
        engine!!
        assertEquals(strongestCard().id, engine.player.card.id)
        assertTrue("컴퓨터 카드가 있다", engine.enemy.hp > 0)
        assertEquals(strongestCard().nameKo, text(R.id.playerName))
        assertTrue("컴퓨터 카드 이름", text(R.id.enemyName).startsWith("🤖"))
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.actionRow).visibility)
        assertEquals(View.GONE, activity.findViewById<View>(R.id.resultPanel).visibility)
        assertEquals("내 체력 표시", "HP ${engine.player.hp} / ${engine.player.maxHp}", text(R.id.playerHpText))
    }

    // ---------------------------------------------------------------- 턴 진행

    @Test
    fun attackLowersEnemyHpAndThenTheComputerHitsBack() {
        val card = strongestCard()
        store.addCard(Profile.BIG, card.id)
        launch()
        activity.beginBattle(card)
        val engine = activity.engineOrNull()!!

        val enemyBefore = engine.enemy.hp
        val playerBefore = engine.player.hp
        activity.findViewById<TextView>(R.id.attackButton).performClick()
        assertTrue("내 공격으로 상대 체력이 줄어든다", engine.enemy.hp < enemyBefore)
        assertTrue(text(R.id.battleLog).contains("내 공격"))

        idle(1200)
        assertTrue("이어서 컴퓨터가 반격한다", engine.player.hp < playerBefore)
        assertTrue(text(R.id.battleLog).contains("컴퓨터"))
        assertEquals(
            "화면 체력 표시도 맞는다",
            "HP ${engine.player.hp} / ${engine.player.maxHp}",
            text(R.id.playerHpText)
        )
    }

    @Test
    fun skillButtonGoesDownAfterOneUse() {
        val card = strongestCard()
        store.addCard(Profile.BIG, card.id)
        launch()
        activity.beginBattle(card)
        val engine = activity.engineOrNull()!!

        activity.findViewById<TextView>(R.id.skillButton).performClick()
        idle(1500)
        assertTrue(engine.player.skillUsed)
        assertTrue("필살기는 한 번만", text(R.id.skillButton).contains("사용함"))

        activity.findViewById<TextView>(R.id.skillButton).performClick()
        idle(200)
        assertTrue("두 번째 필살기는 안내만 보여 준다", text(R.id.battleLog).contains("한 판에 한 번"))
    }

    @Test
    fun guardButtonCountsDown() {
        val card = strongestCard()
        store.addCard(Profile.BIG, card.id)
        launch()
        activity.beginBattle(card)
        val engine = activity.engineOrNull()!!
        val guards = engine.player.guardsLeft

        activity.findViewById<TextView>(R.id.guardButton).performClick()
        assertTrue("방어하면 남은 횟수가 준다", engine.player.guardsLeft < guards)
        assertTrue(text(R.id.guardButton).contains("방어"))
    }

    // ---------------------------------------------------------------- 승패와 보상

    @Test
    fun winningGivesFifteenStarsAndRecordsTheWin() {
        val card = strongestCard()
        store.addCard(Profile.BIG, card.id)
        val starsBefore = store.points(Profile.BIG)
        launch()
        activity.beginBattle(card)
        activity.engineOrNull()!!.enemy.setHpForTest(1)

        activity.findViewById<TextView>(R.id.attackButton).performClick()
        idle(900)

        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.resultPanel).visibility)
        assertTrue("승리 문구", text(R.id.resultTitle).contains("승리"))
        assertTrue("보상 안내", text(R.id.resultDetail).contains("+15"))
        assertEquals("별 +15", starsBefore + 15, store.points(Profile.BIG))
        assertEquals(1, store.battleWins(Profile.BIG))
        assertEquals(0, store.battleLosses(Profile.BIG))
        assertEquals(1, store.battleStreak(Profile.BIG))
        assertEquals("결과 화면에 전적", true, text(R.id.battleRecordText).contains("1승 0패"))
        assertEquals(View.GONE, activity.findViewById<View>(R.id.actionRow).visibility)
    }

    @Test
    fun losingTakesNoStarsAndStillAllowsARetry() {
        val card = repo.cards.first { it.grade == CardGrade.C }
        store.addCard(Profile.BIG, card.id)
        val starsBefore = store.points(Profile.BIG)
        launch()
        activity.beginBattle(card)
        val engine = activity.engineOrNull()!!
        engine.player.setHpForTest(1)

        activity.findViewById<TextView>(R.id.attackButton).performClick()
        idle(1400)

        assertEquals("패배 화면", View.VISIBLE, activity.findViewById<View>(R.id.resultPanel).visibility)
        assertTrue(text(R.id.resultTitle).contains("아쉽다"))
        assertEquals("져도 별은 그대로", starsBefore, store.points(Profile.BIG))
        assertEquals(0, store.battleWins(Profile.BIG))
        assertEquals(1, store.battleLosses(Profile.BIG))
        assertEquals("연승은 0", 0, store.battleStreak(Profile.BIG))

        // 다시 도전하면 같은 카드로 체력이 가득 찬 새 배틀이 시작된다.
        activity.findViewById<TextView>(R.id.retryButton).performClick()
        assertEquals(View.GONE, activity.findViewById<View>(R.id.resultPanel).visibility)
        assertEquals(engine.player.maxHp, activity.engineOrNull()!!.player.hp)
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.actionRow).visibility)
    }

    @Test
    fun changingCardGoesBackToThePicker() {
        val card = strongestCard()
        store.addCard(Profile.BIG, card.id)
        launch()
        activity.beginBattle(card)
        activity.engineOrNull()!!.enemy.setHpForTest(1)
        activity.findViewById<TextView>(R.id.attackButton).performClick()
        idle(900)

        activity.findViewById<TextView>(R.id.changeCardButton).performClick()
        assertTrue("카드 고르기로 돌아간다", activity.isPickingCards())
        assertEquals(View.VISIBLE, activity.findViewById<GridView>(R.id.pickGrid).visibility)
    }

    @Test
    fun closeButtonFinishesTheScreen() {
        launch()
        activity.findViewById<TextView>(R.id.battleCloseButton).performClick()
        assertTrue(activity.isFinishing)
    }

    @Test
    fun hpBarNeverGoesBelowZero() {
        val card = strongestCard()
        store.addCard(Profile.BIG, card.id)
        launch()
        activity.beginBattle(card)
        activity.engineOrNull()!!.enemy.setHpForTest(2)
        activity.findViewById<TextView>(R.id.attackButton).performClick()
        idle(900)
        val bar = activity.findViewById<ProgressBar>(R.id.enemyHpBar)
        assertTrue("체력 바는 0 아래로 가지 않는다", bar.progress >= 0)
        assertTrue(text(R.id.enemyHpText).startsWith("HP 0 /"))
    }
}

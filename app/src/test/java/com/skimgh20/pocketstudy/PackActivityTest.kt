package com.skimgh20.pocketstudy

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

/** 팩 뜯기 → 뒷면 카드 3장 → 한 장씩 뒤집기 흐름과 회전 방어를 확인한다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w420dp-h900dp-xxhdpi")
class PackActivityTest {

    private lateinit var store: ProfileStore
    private lateinit var controller: ActivityController<PackActivity>
    private lateinit var activity: PackActivity

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        store = ProfileStore(context)
        store.reset(Profile.BIG)
        store.reset(Profile.SMALL)
        store.setCurrentProfile(Profile.BIG)
        store.addPacks(Profile.BIG, 1)
        launch()
    }

    private fun launch() {
        val intent = Intent(ApplicationProvider.getApplicationContext(), PackActivity::class.java)
            .putExtra(PackActivity.EXTRA_PROFILE, Profile.BIG.key)
        controller = Robolectric.buildActivity(PackActivity::class.java, intent).setup()
        activity = controller.get()
    }

    private fun packView(): BoosterPackView = activity.findViewById(R.id.packView)
    private fun cardRow(): LinearLayout = activity.findViewById(R.id.cardRow)
    private fun cell(i: Int): View = cardRow().getChildAt(i)
    private fun holder(i: Int): View = cell(i).findViewById(R.id.cardHolder)
    private fun back(i: Int): View = cell(i).findViewById(R.id.cardBack)
    private fun image(i: Int): ImageView = cell(i).findViewById(R.id.cardImage)
    private fun name(i: Int): TextView = cell(i).findViewById(R.id.cardName)

    private fun tearByTap() {
        packView().performClick()
    }

    @Test
    fun tappingThePackTearsItAndShowsThreeFaceDownCards() {
        assertEquals("팩 1개로 시작", 1, store.packs(Profile.BIG))
        tearByTap()

        assertEquals("팩은 한 번만 소모된다", 0, store.packs(Profile.BIG))
        assertEquals("카드 3장이 도감에 들어간다", 3, store.totalCards(Profile.BIG))
        assertEquals("연 팩 기록", 1, store.openedPacks(Profile.BIG))

        assertEquals(View.VISIBLE, cardRow().visibility)
        assertEquals(3, cardRow().childCount)
        repeat(3) { i ->
            assertEquals("${i + 1}번 카드는 뒷면", View.VISIBLE, back(i).visibility)
            assertEquals("${i + 1}번 카드는 아직 안 보인다", View.INVISIBLE, image(i).visibility)
            assertEquals("${i + 1}번 카드 이름도 아직 숨김", View.INVISIBLE, name(i).visibility)
        }

        // 한 번 더 탭해도 팩이 또 소모되거나 카드가 더 생기지 않는다.
        tearByTap()
        packView().performClick()
        assertEquals(0, store.packs(Profile.BIG))
        assertEquals(3, store.totalCards(Profile.BIG))
        assertEquals(3, cardRow().childCount)
    }

    @Test
    fun cardsFlipOneAtATime() {
        tearByTap()

        holder(0).performClick()
        assertEquals("첫 카드가 뒤집힌다", View.VISIBLE, image(0).visibility)
        assertEquals(View.VISIBLE, name(0).visibility)
        assertEquals("나머지는 그대로 뒷면", View.VISIBLE, back(1).visibility)
        assertEquals(View.INVISIBLE, image(1).visibility)
        assertEquals(View.GONE, activity.findViewById<View>(R.id.doneButton).visibility)

        holder(1).performClick()
        holder(2).performClick()
        assertEquals("세 장 모두 확인", View.VISIBLE, image(2).visibility)
        assertEquals("확인 버튼이 나온다", View.VISIBLE, activity.findViewById<View>(R.id.doneButton).visibility)
        val result = activity.findViewById<TextView>(R.id.packResult).text.toString()
        assertTrue("결과 문구: $result", result.contains("카드가 나왔어") || result.contains("도감에 담았어"))
    }

    @Test
    fun flippedCardShowsNameAndDuplicateCount() {
        tearByTap()
        holder(0).performClick()
        val shown = name(0).text.toString()
        assertTrue("카드 이름이 보인다: $shown", shown.contains("NEW!") || shown.contains("×"))
    }

    @Test
    fun flippedCardShowsItsRealGradeBadge() {
        tearByTap()
        repeat(3) { i ->
            val badge = cell(i).findViewById<TextView>(R.id.cardGradeBadge)
            assertEquals("${i + 1}번 배지는 뒤집기 전 숨김", View.GONE, badge.visibility)
            holder(i).performClick()
            assertEquals("${i + 1}번 배지가 보인다", View.VISIBLE, badge.visibility)
            val expected = activity.drawnCards[i].card.grade
            assertEquals(expected.code, badge.text.toString())
            assertNotNull("등급 배지 배경", badge.background)
            assertEquals("등급 이름이 읽힌다", "${expected.code} ${expected.label}", badge.contentDescription)
        }
    }

    @Test
    fun rareOrBetterCardsGlowBeforeFlipping() {
        tearByTap()
        repeat(3) { i ->
            val grade = activity.drawnCards[i].card.grade
            val glow = cell(i).findViewById<View>(R.id.cardGlow)
            if (grade.rank >= CardGrade.R.rank) {
                assertEquals("${grade.code} 카드는 뒤집기 전부터 빛난다", View.VISIBLE, glow.visibility)
            } else {
                assertEquals("${grade.code} 카드는 빛나지 않는다", View.GONE, glow.visibility)
            }
        }
    }

    @Test
    fun everyRealPackHasRareOrBetterAsItsLastCard() {
        repeat(8) {
            store.addPacks(Profile.BIG, 1)
            launch()
            tearByTap()
            val last = activity.drawnCards[2].card.grade
            assertTrue("3번째 카드는 R 이상: ${last.code}", last.rank >= CardGrade.R.rank)
            controller.destroy()
        }
    }

    @Test
    fun summaryUsesTheRealGradeName() {
        tearByTap()
        repeat(3) { holder(it).performClick() }
        val best = activity.drawnCards.maxByOrNull { it.card.grade.rank }!!.card.grade
        val result = activity.findViewById<TextView>(R.id.packResult).text.toString()
        if (best.rank >= CardGrade.AR.rank) {
            assertTrue("고등급이면 등급 코드를 띄운다: $result", result.contains(best.code))
            val sub = activity.findViewById<TextView>(R.id.packSub).text.toString()
            assertTrue("등급 이름도 함께: $sub", sub.contains(best.label))
        } else {
            assertTrue(result.contains("도감에 담았어"))
        }
    }

    @Test
    fun rotationDoesNotConsumeAnotherPackOrResetCards() {
        tearByTap()
        holder(0).performClick()
        val cardsBefore = store.totalCards(Profile.BIG)

        controller.recreate()
        activity = controller.get()

        assertEquals("회전해도 팩이 또 소모되지 않는다", 0, store.packs(Profile.BIG))
        assertEquals("카드도 그대로", cardsBefore, store.totalCards(Profile.BIG))
        assertEquals(3, cardRow().childCount)
        assertEquals("이미 뒤집은 카드는 뒤집힌 채로 복원", View.VISIBLE, image(0).visibility)
        assertEquals(
            "복원된 카드에도 등급 배지가 보인다",
            View.VISIBLE,
            cell(0).findViewById<TextView>(R.id.cardGradeBadge).visibility
        )
        assertEquals("안 뒤집은 카드는 뒷면으로 복원", View.INVISIBLE, image(1).visibility)
        assertEquals(View.VISIBLE, back(1).visibility)
    }

    @Test
    fun swipingAcrossTheTearLineTearsThePack() {
        val view = packView()
        if (view.width <= 0) {
            view.measure(
                View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.AT_MOST)
            )
            view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        }
        assertTrue("팩 크기가 있다", view.width > 0 && view.height > 0)

        val y = view.height * 0.05f
        val start = view.width * 0.12f
        val now = SystemClock.uptimeMillis()
        fun event(action: Int, x: Float) = MotionEvent.obtain(now, now + 20, action, x, y, 0)

        view.dispatchTouchEvent(event(MotionEvent.ACTION_DOWN, start))
        view.dispatchTouchEvent(event(MotionEvent.ACTION_MOVE, start + view.width * 0.2f))
        assertTrue("조금 밀면 찢기가 시작된다", view.tearProgress > 0f)
        view.dispatchTouchEvent(event(MotionEvent.ACTION_MOVE, start + view.width * 0.55f))
        view.dispatchTouchEvent(event(MotionEvent.ACTION_UP, start + view.width * 0.55f))

        assertTrue("절취선까지 찢어졌다", view.tearProgress >= 0.99f)
        assertEquals("스와이프로도 팩이 열린다", 0, store.packs(Profile.BIG))
        assertEquals(3, cardRow().childCount)
        assertEquals(View.VISIBLE, cardRow().visibility)
    }

    @Test
    fun tappingInsideThePackStillOpensIt() {
        val view = packView()
        if (view.width <= 0) {
            view.measure(
                View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.AT_MOST)
            )
            view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        }
        val now = SystemClock.uptimeMillis()
        val x = view.width / 2f
        val y = view.height / 2f
        view.dispatchTouchEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0))
        view.dispatchTouchEvent(MotionEvent.obtain(now, now + 60, MotionEvent.ACTION_UP, x + 3f, y + 2f, 0))

        assertEquals("탭 접근성: 한 번 탭해도 열린다", 0, store.packs(Profile.BIG))
        assertEquals(3, cardRow().childCount)
    }

    @Test
    fun noPackMeansNoOpening() {
        store.reset(Profile.BIG)
        store.addPacks(Profile.BIG, 0)
        launch()
        packView().performClick()
        assertTrue("팩이 없으면 화면을 닫는다", activity.isFinishing)
        assertEquals(0, store.totalCards(Profile.BIG))
    }
}

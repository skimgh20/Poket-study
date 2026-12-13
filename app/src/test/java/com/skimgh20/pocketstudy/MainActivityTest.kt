package com.skimgh20.pocketstudy

import android.view.View
import android.widget.EditText
import android.widget.GridLayout
import android.widget.GridView
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

/** 앱 화면이 실제로 뜨고, 5문제 → 팩 지급까지 이어지는지 확인한다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainActivityTest {

    private lateinit var controller: ActivityController<MainActivity>
    private lateinit var activity: MainActivity
    private lateinit var store: ProfileStore

    @Before
    fun setUp() {
        store = ProfileStore(ApplicationProvider.getApplicationContext())
        store.reset(Profile.BIG)
        store.reset(Profile.SMALL)
        store.setCurrentProfile(Profile.BIG)
        controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        activity = controller.get()
    }

    private fun text(id: Int): String = activity.findViewById<TextView>(id).text.toString()

    @Test
    fun launchesWithProfileSwitchAndHeader() {
        assertEquals("⭐ 0", text(R.id.pointsChip))
        assertEquals("🎁 0", text(R.id.packsChip))
        assertTrue(activity.findViewById<View>(R.id.profileBig).isSelected)
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.screenStudy).visibility)
        assertEquals(4, activity.findViewById<GridLayout>(R.id.optionsGrid).childCount)
    }

    @Test
    fun fiveAnswersFinishQuizAndGrantPack() {
        val grid = activity.findViewById<GridLayout>(R.id.optionsGrid)
        repeat(5) {
            if (grid.childCount > 0) {
                assertEquals("보기 4개", 4, grid.childCount)
                grid.getChildAt(0).performClick()
            } else {
                // 종합에 섞여 나온 받아쓰기 문제는 정답을 적고 제출한다.
                val answer = activity.currentQuestion()!!.correctAnswer
                activity.findViewById<EditText>(R.id.dictationInput).setText(answer)
                activity.findViewById<TextView>(R.id.submitButton).performClick()
            }
            val feedback = text(R.id.feedbackText)
            assertTrue("채점 결과가 보여야 한다", feedback.contains("정답") || feedback.contains("아쉽"))
            activity.findViewById<TextView>(R.id.nextButton).performClick()
        }
        assertEquals("결과 화면이 나온다", View.VISIBLE, activity.findViewById<View>(R.id.resultPanel).visibility)
        assertEquals("5문제 기록", 5, store.answered(Profile.BIG))
        assertTrue("카드팩 1개 이상 지급", store.packs(Profile.BIG) >= 1)
        assertTrue(text(R.id.packsChip).startsWith("🎁 ${store.packs(Profile.BIG)}"))
        assertEquals("결과 화면에 팩 안내", true, text(R.id.resultDetail).contains("카드팩"))
    }

    @Test
    fun switchingProfileKeepsProgressSeparate() {
        store.addPoints(Profile.BIG, 120)
        store.addPacks(Profile.BIG, 3)
        activity.findViewById<TextView>(R.id.profileBig).performClick()
        controller.pause().resume()
        assertEquals("⭐ 120", text(R.id.pointsChip))

        activity.findViewById<TextView>(R.id.profileSmall).performClick()
        assertEquals(Profile.SMALL, store.currentProfile())
        assertEquals("⭐ 0", text(R.id.pointsChip))
        assertEquals("🎁 0", text(R.id.packsChip))
        assertEquals("작은아이는 큰 버튼 2열", 2, activity.findViewById<GridLayout>(R.id.optionsGrid).columnCount)

        activity.findViewById<TextView>(R.id.profileBig).performClick()
        assertEquals("⭐ 120", text(R.id.pointsChip))
        assertEquals("🎁 3", text(R.id.packsChip))
    }

    @Test
    fun packTabReflectsPackCount() {
        val openButton = activity.findViewById<TextView>(R.id.packOpenButton)
        activity.findViewById<TextView>(R.id.tabPack).performClick()
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.screenPack).visibility)
        assertEquals("팩이 없으면 열 수 없다", 0.45f, openButton.alpha, 0.01f)

        store.addPacks(Profile.BIG, 2)
        controller.pause().resume()
        activity.findViewById<TextView>(R.id.tabPack).performClick()
        assertEquals("가진 일반 팩 2개", text(R.id.packCountText))
        assertEquals(1f, openButton.alpha, 0.01f)
    }

    @Test
    fun dexTabShowsAllCardsAndFilters() {
        val repo = CardRepository(activity)
        activity.findViewById<TextView>(R.id.tabDex).performClick()
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.screenDex).visibility)
        assertTrue("도감 진행률", text(R.id.dexProgress).endsWith("/ ${repo.cards.size} 수집"))
        val grid = activity.findViewById<GridView>(R.id.dexGrid)
        assertEquals(repo.cards.size, grid.adapter.count)

        activity.filterChip(MainActivity.DexFilter.SUPER).performClick()
        assertEquals(repo.byGrade(CardGrade.SR).size, grid.adapter.count)

        activity.filterChip(MainActivity.DexFilter.SPECIAL).performClick()
        assertEquals(
            "SAR·UR 칩은 두 등급을 함께 보여 준다",
            repo.cards.count { it.grade == CardGrade.SAR || it.grade == CardGrade.UR },
            grid.adapter.count
        )

        activity.filterChip(MainActivity.DexFilter.OWNED).performClick()
        assertEquals("아직 모은 카드가 없다", 0, grid.adapter.count)
    }

    @Test
    fun dexFilterChipsCoverEveryRealGrade() {
        activity.findViewById<TextView>(R.id.tabDex).performClick()
        val labels = MainActivity.DexFilter.values().map { it.label }
        assertEquals(
            listOf("전체", "C·U", "R", "RR", "AR", "SR", "SAR·UR", "S·SSR", "모은 것"),
            labels
        )
        MainActivity.DexFilter.values().forEach { f ->
            assertTrue("${f.label} 칩이 화면에 있다", activity.filterChip(f).parent != null)
        }
        // 등급 필터는 서로 겹치지 않고 전체를 덮는다
        val covered = MainActivity.DexFilter.values()
            .filter { !it.grades.isEmpty() }
            .flatMap { it.grades }
        assertEquals(CardGrade.values().toSet(), covered.toSet())
    }

    @Test
    fun toddlerModeShowsKoreanNumberPlayWithoutEnglish() {
        activity.findViewById<TextView>(R.id.profileSmall).performClick()
        assertEquals("🐣 한글·숫자 놀이", text(R.id.studyTitle))
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.studySub).visibility)
        assertEquals("유아 모드에는 과목 선택이 없다", View.GONE, activity.findViewById<View>(R.id.subjectRow).visibility)

        val latin = Regex("[A-Za-z]")
        val grid = activity.findViewById<GridLayout>(R.id.optionsGrid)
        repeat(5) {
            val seen = buildString {
                append(text(R.id.progressText)); append(text(R.id.questionEmoji))
                append(text(R.id.questionPrompt)); append(text(R.id.questionSub))
                for (i in 0 until grid.childCount) {
                    append((grid.getChildAt(i) as TextView).text)
                }
            }
            assertTrue("유아 문제에 영어가 없다: $seen", !latin.containsMatchIn(seen))
            assertEquals("보기는 4개", 4, grid.childCount)

            grid.getChildAt(0).performClick()
            val feedback = text(R.id.feedbackText)
            assertTrue("채점 문구가 보인다", feedback.isNotBlank())
            assertTrue("해설에도 영어가 없다: $feedback", !latin.containsMatchIn(feedback))
            activity.findViewById<TextView>(R.id.nextButton).performClick()
        }
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.resultPanel).visibility)
    }

    @Test
    fun dexCellCarriesGradeBadge() {
        val repo = CardRepository(activity)
        val grade = CardGrade.SAR
        val card = repo.byGrade(grade).first()
        store.addCard(Profile.BIG, card.id)
        activity.findViewById<TextView>(R.id.tabDex).performClick()
        activity.filterChip(MainActivity.DexFilter.SPECIAL).performClick()

        val adapter = activity.findViewById<GridView>(R.id.dexGrid).adapter as CardGridAdapter
        val view = adapter.getView(0, null, activity.findViewById(R.id.dexGrid))
        val badge = view.findViewById<TextView>(R.id.gradeBadge)
        assertEquals(grade.code, badge.text.toString())
        assertEquals(View.VISIBLE, badge.visibility)
        assertEquals("배지에 등급 이름이 읽힌다", "${grade.code} ${grade.label}", badge.contentDescription)
    }
}

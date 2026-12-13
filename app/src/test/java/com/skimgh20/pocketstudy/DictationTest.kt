package com.skimgh20.pocketstudy

import android.view.View
import android.widget.EditText
import android.widget.GridLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

/** 받아쓰기 문제은행·힌트·채점 규칙 (화면 없이) */
class DictationBankTest {

    private val latin = Regex("[A-Za-z]")
    private val digit = Regex("[0-9]")

    @Test
    fun bankHasEnoughProblemsAndNoDuplicates() {
        val bank = QuestionEngine.DICTATION
        assertTrue("받아쓰기 문제 40개 이상: ${bank.size}", bank.size >= 40)
        assertEquals("같은 문장이 두 번 들어가지 않는다", bank.size, bank.map { it.sentence }.toSet().size)
        bank.forEach { item ->
            assertTrue("한글 문장: ${item.sentence}", item.sentence.all { it in '가'..'힣' || it.isWhitespace() })
            assertFalse("영어가 섞이면 안 된다: ${item.sentence}", latin.containsMatchIn(item.sentence))
            assertFalse("숫자가 섞이면 안 된다: ${item.sentence}", digit.containsMatchIn(item.sentence))
            assertTrue("설명이 있다: ${item.sentence}", item.tip.isNotBlank())
            assertTrue("문제 성격이 있다: ${item.sentence}", item.kind.isNotBlank())
            assertTrue("너무 길지 않다: ${item.sentence}", item.letterCount in 2..24)
        }
    }

    @Test
    fun bankCoversCommonlyMisspelledCases() {
        val sentences = QuestionEngine.DICTATION.map { it.sentence }
        listOf(
            "그건 안 돼요", "이제 어떡해", "오늘이 며칠이지", "숙제를 금세 끝냈어요",
            "손을 깨끗이 씻었어요", "무지개가 떴어요", "바람이 시원해요",
            "도서관에서 책을 빌렸어요", "아침 일찍이 비가 왔어요"
        ).forEach { wanted ->
            assertTrue("문제은행에 ‘$wanted’ 가 있다", sentences.contains(wanted))
        }
        val kinds = QuestionEngine.DICTATION.map { it.kind }.toSet()
        assertTrue("받침·띄어쓰기·이중모음·자주 틀리는 말이 골고루: $kinds", kinds.size >= 4)
    }

    @Test
    fun hintShowsSpacingAndLetterCount() {
        val item = QuestionEngine.DICTATION.first { it.sentence == "무지개가 떴어요" }
        assertEquals(1, item.spaceCount)
        assertEquals(7, item.letterCount)
        assertTrue("힌트: ${item.hint}", item.hint.contains("띄어쓰기 1곳"))
        assertTrue("힌트: ${item.hint}", item.hint.contains("총 7글자"))
        assertEquals("무○○○ 떴○○", item.firstLetterHint)

        val oneWord = QuestionEngine.DICTATION.first { it.sentence == "괜찮아요" }
        assertEquals(0, oneWord.spaceCount)
        assertTrue("띄어쓰기가 없으면 ‘없음’", oneWord.hint.contains("띄어쓰기 없음"))
    }

    @Test
    fun speechTextEndsWithPeriodAndNeverDoubles() {
        QuestionEngine.DICTATION.forEach { item ->
            assertTrue("읽어 줄 문장: ${item.speakText}", item.speakText.endsWith("."))
            assertFalse("마침표가 두 번 붙지 않는다: ${item.speakText}", item.speakText.contains(".."))
            assertTrue("화면에 보여 줄 문장은 마침표를 뺀 형태", !item.sentence.contains("."))
        }
    }

    @Test
    fun graderIgnoresSurroundingAndRepeatedSpaces() {
        val answer = "무지개가 떴어요"
        assertTrue(DictationGrader.isCorrect("무지개가 떴어요", answer))
        assertTrue(DictationGrader.isCorrect("   무지개가 떴어요  ", answer))
        assertTrue(DictationGrader.isCorrect("무지개가   떴어요", answer))
        assertTrue(DictationGrader.isCorrect("무지개가\t떴어요\n", answer))
        assertFalse("붙여 쓰면 틀린다", DictationGrader.isCorrect("무지개가떴어요", answer))
        assertFalse(DictationGrader.isCorrect("무지개가 뗐어요", answer))
        assertFalse(DictationGrader.isCorrect("", answer))
    }

    @Test
    fun graderNotePointsAtWhatDiffers() {
        val answer = "무지개가 떴어요"
        assertEquals("", DictationGrader.note(answer, answer))
        assertTrue(DictationGrader.note("무지개 떴어요", answer).contains("글자 수"))
        assertTrue(DictationGrader.note("무지개가떴어요", answer).contains("띄어쓰기"))
        assertTrue(DictationGrader.note("무지개가 뗐어요", answer).contains("글자 하나"))
        assertTrue(DictationGrader.note("   ", answer).contains("아무것도"))
    }

    @Test
    fun dictationQuestionHidesAnswerAndGivesHint() {
        val engine = QuestionEngine(Random(9))
        repeat(60) {
            val q = engine.dictationQuestion()
            val item = q.dictation ?: error("받아쓰기 문제여야 한다")
            assertTrue(q.isDictation)
            assertTrue("보기가 없어야 한다", q.options.isEmpty())
            assertEquals(item.sentence, q.correctAnswer)
            assertFalse("문제 문구가 정답을 알려 주면 안 된다", q.prompt.contains(item.sentence))
            assertTrue("힌트가 보인다: ${q.sub} ", q.sub.contains("띄어쓰기"))
            assertEquals(q.speakText, item.speakText)
        }
    }

    @Test
    fun dictationSubjectMakesFiveDistinctDictationQuestions() {
        repeat(20) { seed ->
            val quiz = QuestionEngine(Random(seed)).makeQuiz(Profile.BIG, Subject.DICTATION, 5)
            assertEquals(5, quiz.size)
            assertTrue("모두 받아쓰기", quiz.all { it.isDictation })
            assertEquals("문장이 겹치지 않는다", 5, quiz.map { it.correctAnswer }.toSet().size)
        }
    }

    @Test
    fun mixSubjectSometimesIncludesDictation() {
        val hasDictation = (0..11).any { seed ->
            QuestionEngine(Random(seed)).makeQuiz(Profile.BIG, Subject.MIX, 8).any { it.isDictation }
        }
        assertTrue("종합에도 받아쓰기가 섞여 나온다", hasDictation)
    }

    @Test
    fun sessionGradesTextAnswersWithSameRewards() {
        val engine = QuestionEngine(Random(21))
        val quiz = engine.makeQuiz(Profile.BIG, Subject.DICTATION, 5)
        val session = QuizSession(quiz)
        repeat(5) { i ->
            val q = session.current()!!
            assertEquals("정답을 맞으면 true", true, session.submitText(" ${q.correctAnswer} "))
            assertNull("두 번 채점할 수 없다", session.submitText(q.correctAnswer))
            session.advance()
            assertEquals(i + 1, session.correctCount)
        }
        assertTrue(session.isFinished)
        assertEquals("만점 보상은 기존과 같다", 60, Rewards.pointsFor(session.correctCount, session.total))
        assertEquals(2, Rewards.packsFor(session.correctCount, session.total))
    }

    @Test
    fun wrongTextAnswerCountsAsWrong() {
        val quiz = QuestionEngine(Random(4)).makeQuiz(Profile.BIG, Subject.DICTATION, 5)
        val session = QuizSession(quiz)
        assertEquals(false, session.submitText("전혀 다른 말"))
        assertEquals(1, session.wrongCount)
        assertEquals(0, session.correctCount)
    }

}

/** 받아쓰기 화면 흐름 (Robolectric) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DictationFlowTest {

    private lateinit var activity: MainActivity
    private lateinit var store: ProfileStore

    @Before
    fun setUp() {
        store = ProfileStore(ApplicationProvider.getApplicationContext())
        store.reset(Profile.BIG)
        store.reset(Profile.SMALL)
        store.setCurrentProfile(Profile.BIG)
        activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
    }

    private fun text(id: Int): String = activity.findViewById<TextView>(id).text.toString()

    private fun input(typed: String) {
        activity.findViewById<EditText>(R.id.dictationInput).setText(typed)
        activity.findViewById<TextView>(R.id.submitButton).performClick()
    }

    @Test
    fun dictationChipStartsTypingQuestion() {
        activity.findViewById<TextView>(R.id.subjectDictation).performClick()

        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.dictationPanel).visibility)
        assertEquals("보기 그리드는 숨는다", View.GONE, activity.findViewById<View>(R.id.optionsGrid).visibility)
        assertEquals(0, activity.findViewById<GridLayout>(R.id.optionsGrid).childCount)
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.submitButton).visibility)
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.listenButton).visibility)
        assertTrue("문제 문구", text(R.id.questionPrompt).contains("받아 적어"))
        assertTrue("힌트 문구: ${text(R.id.questionSub)}", text(R.id.questionSub).contains("띄어쓰기"))

        val q = activity.currentQuestion()!!
        assertTrue(q.isDictation)
        assertFalse("문제 문구가 정답을 그대로 알려 주면 안 된다", text(R.id.questionPrompt).contains(q.correctAnswer))
        assertTrue("입력칸은 비어 있다", activity.findViewById<EditText>(R.id.dictationInput).text.isEmpty())
    }

    @Test
    fun hintButtonShowsFirstLetterHint() {
        activity.startSubject(Subject.DICTATION)
        val hint = activity.findViewById<TextView>(R.id.hintText)
        if (hint.visibility != View.VISIBLE) activity.findViewById<TextView>(R.id.hintButton).performClick()
        assertEquals(View.VISIBLE, hint.visibility)
        assertTrue("첫 글자 힌트: ${hint.text}", hint.text.contains("○"))
    }

    @Test
    fun correctTypingIsGradedAsCorrect() {
        activity.startSubject(Subject.DICTATION)
        val q = activity.currentQuestion()!!
        input("  ${q.correctAnswer}   ")
        assertTrue("정답 문구: ${text(R.id.feedbackText)}", text(R.id.feedbackText).contains("정답"))
        assertEquals("비교 패널은 숨는다", View.GONE, activity.findViewById<View>(R.id.dictationCompare).visibility)
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.nextButton).visibility)
        assertFalse("채점 뒤에는 다시 제출할 수 없다", activity.findViewById<EditText>(R.id.dictationInput).isEnabled)
    }

    @Test
    fun wrongTypingShowsMyAnswerAndCorrectAnswerSideBySide() {
        activity.startSubject(Subject.DICTATION)
        val q = activity.currentQuestion()!!
        input("전혀 다른 말")
        assertTrue("격려 문구", text(R.id.feedbackText).isNotBlank())
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.dictationCompare).visibility)
        assertTrue("내 답: ${text(R.id.myAnswerText)}", text(R.id.myAnswerText).contains("내가 쓴 답"))
        assertTrue("내 답이 보인다", text(R.id.myAnswerText).contains("전혀 다른 말"))
        assertTrue("정답: ${text(R.id.answerText)}", text(R.id.answerText).contains(q.correctAnswer))
        assertTrue("무엇이 다른지 알려 준다", text(R.id.dictationNote).isNotBlank())
        assertEquals("결과는 5문제를 마친 뒤에 기록된다", 0, store.answered(Profile.BIG))
    }

    @Test
    fun fiveDictationQuestionsFinishQuizAndGrantPack() {
        activity.startSubject(Subject.DICTATION)
        repeat(5) {
            val q = activity.currentQuestion()!!
            assertTrue("받아쓰기 문제", q.isDictation)
            input(q.correctAnswer)
            activity.findViewById<TextView>(R.id.nextButton).performClick()
        }
        assertEquals("결과 화면", View.VISIBLE, activity.findViewById<View>(R.id.resultPanel).visibility)
        assertEquals("5문제 기록", 5, store.answered(Profile.BIG))
        assertEquals("만점 포인트 60", 60, store.points(Profile.BIG))
        assertEquals("만점이면 팩 2개", 2, store.packs(Profile.BIG))
        assertEquals(View.GONE, activity.findViewById<View>(R.id.dictationPanel).visibility)
    }

    @Test
    fun emptyTypingIsRejectedWithoutGrading() {
        activity.startSubject(Subject.DICTATION)
        input("   ")
        assertEquals("아직 채점하지 않았다", View.GONE, activity.findViewById<View>(R.id.nextButton).visibility)
        assertEquals(0, store.answered(Profile.BIG))
        assertNotNull("문제는 그대로", activity.currentQuestion())
    }
}

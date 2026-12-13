package com.skimgh20.pocketstudy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizSessionTest {

    private fun q(answer: String) = Question(
        prompt = "문제 $answer",
        options = listOf(answer, "x1", "x2", "x3"),
        correctIndex = 0
    )

    @Test
    fun fiveQuestionsCompleteGivesOnePack() {
        val session = QuizSession(List(5) { q("정답") })
        assertEquals(5, session.total)
        repeat(4) {
            assertEquals("모두 정답", true, session.submit(0))
            assertTrue("다음 문제로 넘어간다", session.advance())
        }
        assertEquals(true, session.submit(0))
        assertFalse("마지막 문제 뒤에는 세션이 끝난다", session.advance())
        assertTrue(session.isFinished)
        assertEquals(5, session.correctCount)
        assertEquals("만점이면 팩 1+1", 2, Rewards.packsFor(session.correctCount, session.total))
        assertEquals(60, Rewards.pointsFor(session.correctCount, session.total))
    }

    @Test
    fun partialScoreStillGivesBasePack() {
        val session = QuizSession(List(5) { q("정답") })
        repeat(5) { i ->
            session.submit(if (i < 3) 0 else 1)
            session.advance()
        }
        assertEquals(3, session.correctCount)
        assertEquals(2, session.wrongCount)
        assertEquals(1, Rewards.packsFor(session.correctCount, session.total))
        assertEquals(30, Rewards.pointsFor(session.correctCount, session.total))
    }

    @Test
    fun cannotAnswerTwiceOrAdvanceBeforeAnswering() {
        val session = QuizSession(List(5) { q("정답") })
        assertFalse("답하기 전에는 넘어가지 않는다", session.advance())
        assertEquals(true, session.submit(0))
        assertNull("같은 문제에 두 번 답할 수 없다", session.submit(1))
        assertEquals(1, session.answeredCount)
        assertTrue(session.advance())
        assertEquals(1, session.currentIndex)
    }

    @Test
    fun currentIsNullAfterFinish() {
        val session = QuizSession(List(1) { q("정답") })
        session.submit(0)
        assertFalse(session.advance())
        assertTrue(session.isFinished)
        assertNull(session.current())
        assertNull(session.submit(0))
        assertEquals(1, session.correctCount)
    }

    @Test
    fun resetStartsOver() {
        val session = QuizSession(List(5) { q("정답") })
        session.submit(1)
        session.advance()
        session.reset()
        assertEquals(0, session.correctCount)
        assertEquals(0, session.currentIndex)
        assertEquals(0, session.answeredCount)
        assertEquals(0, session.currentIndex)
    }

    @Test
    fun pointsNeverNegative() {
        assertEquals(0, Rewards.pointsFor(0, 5))
        assertEquals(40, Rewards.pointsFor(4, 5))
        assertEquals(50, Rewards.pointsFor(5, 5) - Rewards.PERFECT_BONUS_POINTS)
    }
}

package com.skimgh20.pocketstudy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QuestionEngineTest {

    private val engine = QuestionEngine(Random(7))
    private val multiply = Regex("""^(\d+) × (\d+) = \?$""")
    private val add = Regex("""^(\d+) \+ (\d+) = \?$""")
    private val sub = Regex("""^(\d+) - (\d+) = \?$""")
    private val div = Regex("""^(\d+) ÷ (\d+) = \?$""")

    private fun assertWellFormed(q: Question) {
        assertEquals("보기는 4개여야 한다: ${q.prompt}", 4, q.options.size)
        assertEquals("보기는 중복이 없어야 한다", q.options.size, q.options.toSet().size)
        assertTrue("정답 위치가 범위를 벗어남", q.correctIndex in 0..3)
        assertTrue(q.options[q.correctIndex].isNotBlank())
    }

    @Test
    fun multiplicationIsCorrectAndInRange() {
        repeat(200) {
            val q = engine.multiplicationQuestion()
            assertWellFormed(q)
            val m = multiply.find(q.prompt)
            assertNotNull("구구단 문제 형식: ${q.prompt}", m)
            val a = m!!.groupValues[1].toInt()
            val b = m.groupValues[2].toInt()
            assertEquals("2~9단", true, a in 2..9)
            assertEquals("1~9", true, b in 1..9)
            assertEquals((a * b).toString(), q.correctAnswer)
        }
    }

    @Test
    fun additionAndSubtractionAreCorrect() {
        repeat(200) {
            val plus = engine.additionQuestion()
            assertWellFormed(plus)
            val p = add.find(plus.prompt)!!
            assertEquals(
                (p.groupValues[1].toInt() + p.groupValues[2].toInt()).toString(),
                plus.correctAnswer
            )

            val minus = engine.subtractionQuestion()
            assertWellFormed(minus)
            val s = sub.find(minus.prompt)!!
            val left = s.groupValues[1].toInt()
            val right = s.groupValues[2].toInt()
            assertTrue("음수가 나오면 안 된다", left > right)
            assertEquals((left - right).toString(), minus.correctAnswer)
        }
    }

    @Test
    fun divisionIsExact() {
        repeat(200) {
            val q = engine.divisionQuestion()
            assertWellFormed(q)
            val m = div.find(q.prompt)!!
            val a = m.groupValues[1].toInt()
            val b = m.groupValues[2].toInt()
            assertEquals("나머지가 없어야 한다", 0, a % b)
            assertEquals((a / b).toString(), q.correctAnswer)
        }
    }

    @Test
    fun englishQuestionsMatchWordBank() {
        repeat(200) {
            val q = engine.englishQuestion()
            assertWellFormed(q)
            val byEn = QuestionEngine.WORDS.firstOrNull { q.prompt.contains("‘${it.en}’") }
            val byKo = QuestionEngine.WORDS.firstOrNull { q.prompt.contains("‘${it.ko}’") }
            val word = byEn ?: byKo
            assertNotNull("문제은행에 있는 낱말이어야 한다: ${q.prompt}", word)
            if (byEn != null) assertEquals(byEn.ko, q.correctAnswer)
            else assertEquals(word!!.en, q.correctAnswer)
        }
    }

    @Test
    fun spellingAndProverbQuestionsUseBanks() {
        val correctWords = QuestionEngine.SPELLING.map { it.correct }.toSet()
        val wrongWords = QuestionEngine.SPELLING.map { it.wrong }.toSet()
        repeat(150) {
            val q = engine.spellingQuestion()
            assertWellFormed(q)
            assertTrue("정답은 바른 표기여야 한다", q.correctAnswer in correctWords)
            assertTrue("정답이 틀린 표기면 안 된다", q.correctAnswer !in wrongWords)
        }
        repeat(100) {
            val q = engine.proverbQuestion()
            assertWellFormed(q)
            assertTrue(QuestionEngine.PROVERBS.any { it.answer == q.correctAnswer })
        }
    }

    @Test
    fun wordBanksMeetBrief() {
        assertTrue("영단어 60개 이상", QuestionEngine.WORDS.size >= 60)
        assertTrue("맞춤법 30개 이상", QuestionEngine.SPELLING.size >= 30)
        assertTrue("속담 10개 이상", QuestionEngine.PROVERBS.size >= 10)
        assertEquals("맞춤법 정답은 서로 달라야 한다",
            QuestionEngine.SPELLING.size, QuestionEngine.SPELLING.map { it.correct }.toSet().size)
    }

    @Test
    fun toddlerCountQuestionMatchesEmojiCount() {
        repeat(120) {
            val q = engine.toddlerCountQuestion()
            assertWellFormed(q)
            assertTrue(q.bigOptions)
            val tokens = q.emoji.trim().split(" ").filter { it.isNotBlank() }
            assertEquals(tokens.size.toString(), q.correctAnswer)
            assertTrue(q.correctAnswer.toInt() in 1..10)
        }
    }

    @Test
    fun toddlerBiggerQuestionPicksMaxOrMin() {
        repeat(120) {
            val q = engine.toddlerBiggerQuestion()
            assertWellFormed(q)
            val nums = q.options.map { it.toInt() }
            val answer = q.correctAnswer.toInt()
            if (q.prompt.contains("더 클")) assertEquals(nums.maxOrNull(), answer)
            else assertEquals(nums.minOrNull(), answer)
        }
    }

    @Test
    fun toddlerDifferentQuestionHasOneOddEmoji() {
        repeat(120) {
            val q = engine.toddlerDifferentQuestion()
            assertWellFormed(q)
            val tokens = q.emoji.trim().split("  ").filter { it.isNotBlank() }
            assertEquals(4, tokens.size)
            val groups = tokens.groupingBy { it }.eachCount()
            val odd = groups.entries.first { it.value == 1 }.key
            val common = groups.entries.first { it.value == 3 }.key
            assertNotEquals(odd, common)
            assertEquals(odd, q.correctAnswer)
        }
    }

    @Test
    fun toddlerAnimalAndColorQuestionsAreWellFormed() {
        repeat(80) {
            val animal = engine.toddlerAnimalQuestion()
            assertWellFormed(animal)
            assertTrue(QuestionEngine.TODDLER_ANIMALS.any { it.name == animal.correctAnswer })
            assertTrue(animal.emoji.isNotBlank())

            val color = engine.toddlerColorQuestion()
            assertWellFormed(color)
            assertNotNull("색 문제는 색상값이 있어야 한다", color.colorArgb)
            assertTrue(QuestionEngine.TODDLER_COLORS.any { it.name == color.correctAnswer })
        }
    }

    @Test
    fun toddlerQuizMixesKoreanAndMathAndNeverEnglish() {
        val quiz = QuestionEngine(Random(5)).makeQuiz(Profile.SMALL, Subject.MIX, 20)
        assertEquals(20, quiz.size)
        val prompts = quiz.map { it.prompt }
        assertTrue(
            "그림 낱말·첫 글자·낱말 완성 문제가 나온다",
            prompts.any { it == "이 그림은 무엇일까요?" || it.contains("첫 글자") || it.contains("낱말을 완성") }
        )
        assertTrue(
            "숫자 세기·크기 비교·덧셈 문제가 나온다",
            prompts.any { it.contains(" + ") || it.contains("몇 개") || it.contains("어느 수가") }
        )
        val latin = Regex("[A-Za-z]")
        quiz.forEach { q ->
            listOf(q.prompt, q.sub, q.explanation, q.emoji).forEach { s ->
                assertTrue("유아 문제에 영어가 없다: $s", !latin.containsMatchIn(s))
            }
            assertTrue(q.bigOptions)
        }
    }

    @Test
    fun everyToddlerRoundHasKoreanAndMath() {
        repeat(30) { seed ->
            val quiz = QuestionEngine(Random(seed)).makeQuiz(Profile.SMALL, Subject.MIX, 5)
            val prompts = quiz.map { it.prompt }
            assertTrue(
                "한 판에 한글 문제가 들어간다: $prompts",
                prompts.any { it == "이 그림은 무엇일까요?" || it.contains("첫 글자") || it.contains("낱말을 완성") }
            )
            assertTrue(
                "한 판에 숫자 문제가 들어간다: $prompts",
                prompts.any { it.contains(" + ") || it.contains("몇 개") || it.contains("어느 수가") }
            )
        }
    }

    @Test
    fun toddlerKoreanWordBankIsRich() {
        val bank = QuestionEngine.TODDLER_WORDS
        assertTrue("그림 낱말이 40개 이상: ${bank.size}", bank.size >= 40)
        assertTrue("낱말은 모두 한글로만", bank.all { it.ko.all { ch -> ch in '가'..'힣' } })
        assertEquals("같은 낱말이 두 번 들어가지 않는다", bank.size, bank.map { it.ko }.toSet().size)
        assertTrue("낱말마다 그림이 있다", bank.all { it.emoji.isNotBlank() })
        assertTrue("받침 없는 쉬운 낱말이 충분: ${QuestionEngine.EASY_FILL_WORDS.size}",
            QuestionEngine.EASY_FILL_WORDS.size >= 30)
    }

    @Test
    fun toddlerWordQuestionMatchesPictureBank() {
        repeat(150) {
            val q = engine.toddlerWordQuestion()
            assertWellFormed(q)
            assertTrue(q.bigOptions)
            val word = QuestionEngine.TODDLER_WORDS.first { it.emoji == q.emoji }
            assertEquals(word.ko, q.correctAnswer)
        }
    }

    @Test
    fun toddlerFirstLetterQuestionUsesFirstSyllable() {
        repeat(150) {
            val q = engine.toddlerFirstLetterQuestion()
            assertWellFormed(q)
            val word = QuestionEngine.TODDLER_WORDS.first { q.prompt.contains("‘${it.ko}’") }
            assertEquals(word.ko.first().toString(), q.correctAnswer)
            assertEquals("보기는 한 글자", 1, q.correctAnswer.length)
        }
    }

    @Test
    fun toddlerFillSyllableCompletesWordsWithoutBatchim() {
        repeat(150) {
            val q = engine.toddlerFillSyllableQuestion()
            assertWellFormed(q)
            val shown = q.prompt.removePrefix("‘").substringBefore("’")
            assertTrue("빈칸이 있다: ${q.prompt}", shown.endsWith("○"))
            val completed = shown.dropLast(1) + q.correctAnswer
            assertTrue(
                "받침 없는 낱말이 완성된다: $completed",
                QuestionEngine.EASY_FILL_WORDS.any { it.ko == completed }
            )
        }
    }

    @Test
    fun toddlerAddQuestionStaysUnderTen() {
        repeat(200) {
            val q = engine.toddlerAddQuestion()
            assertWellFormed(q)
            assertTrue(q.bigOptions)
            val m = Regex("^(\\d+) \\+ (\\d+) = \\?$").find(q.prompt)
            assertNotNull("덧셈 문제 형식: ${q.prompt}", m)
            val a = m!!.groupValues[1].toInt()
            val b = m.groupValues[2].toInt()
            assertTrue("1 이상", a >= 1 && b >= 1)
            assertTrue("합은 9 이하: ${a + b}", a + b <= 9)
            assertEquals((a + b).toString(), q.correctAnswer)
            assertTrue("그림으로 보여 준다", q.emoji.contains("+"))
            assertTrue("해설에 개수가 나온다", q.explanation.contains("모두 ${a + b} 개"))
        }
    }

    @Test
    fun makeQuizProducesFiveDistinctQuestionsPerProfile() {
        Subject.values().forEach { subject ->
            val big = QuestionEngine(Random(11)).makeQuiz(Profile.BIG, subject, 5)
            assertEquals(5, big.size)
            assertEquals(5, big.map { it.prompt + it.options + (it.dictation?.sentence ?: "") }.toSet().size)
            big.forEach {
                if (it.isDictation) {
                    // 받아쓰기는 보기 없이 직접 입력한다.
                    assertTrue("받아쓰기에 보기가 있으면 안 된다", it.options.isEmpty())
                    assertTrue("적어야 할 문장이 있다", it.correctAnswer.isNotBlank())
                } else {
                    assertWellFormed(it)
                }
                assertTrue("큰아이 문제는 큰 버튼 모드가 아니다", !it.bigOptions)
            }
        }
        val small = QuestionEngine(Random(12)).makeQuiz(Profile.SMALL, Subject.MATH, 5)
        assertEquals(5, small.size)
        small.forEach { assertTrue("작은아이는 큰 버튼 모드", it.bigOptions) }
    }

    @Test
    fun mixSubjectUsesMoreThanOneSubject() {
        val quiz = QuestionEngine(Random(3)).makeQuiz(Profile.BIG, Subject.MIX, 5)
        val hasMath = quiz.any { multiply.matches(it.prompt) || add.matches(it.prompt) || sub.matches(it.prompt) || div.matches(it.prompt) }
        val hasKorean = quiz.any { q ->
            QuestionEngine.PROVERBS.any { p -> p.sentence == q.prompt } ||
                QuestionEngine.SPELLING.any { s -> s.correct == q.correctAnswer }
        }
        val hasEnglish = quiz.any { q -> QuestionEngine.WORDS.any { q.prompt.contains("‘${it.en}’") || q.prompt.contains("‘${it.ko}’") } }
        assertTrue("수학 문제 포함", hasMath)
        assertTrue("영어 문제 포함", hasEnglish)
        assertTrue("맞춤법/속담 문제 포함", hasKorean)
    }
}

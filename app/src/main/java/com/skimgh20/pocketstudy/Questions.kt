package com.skimgh20.pocketstudy

import kotlin.random.Random

/** 과목 */
enum class Subject(val key: String, val label: String, val emoji: String) {
    MATH("math", "수학", "🔢"),
    ENGLISH("english", "영어", "🔤"),
    KOREAN("korean", "맞춤법", "📖"),
    MIX("mix", "종합", "🎲");

    companion object {
        fun fromKey(key: String?): Subject = values().firstOrNull { it.key == key } ?: MIX
    }
}

/** 화면에 그대로 그릴 수 있는 4지선다 문제 */
data class Question(
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    val sub: String = "",
    val emoji: String = "",
    val colorArgb: Int? = null,
    val bigOptions: Boolean = false,
    val explanation: String = ""
) {
    val correctAnswer: String get() = options[correctIndex]
}

/** 문제은행 + 생성기 (랜덤 시드를 넣을 수 있어 테스트가 가능하다) */
class QuestionEngine(private val random: Random = Random.Default) {

    // ---------------------------------------------------------------- 공개 API

    fun makeQuiz(profile: Profile, subject: Subject, count: Int = 5): List<Question> {
        val list = ArrayList<Question>(count)
        val seen = HashSet<String>()
        var attempt = 0
        while (list.size < count && attempt < count * 30) {
            val slot = attempt
            attempt++
            val q = if (profile == Profile.SMALL) {
                toddlerQuestionForSlot(slot)
            } else {
                when (subject) {
                    Subject.MATH -> mathQuestion()
                    Subject.ENGLISH -> englishQuestion()
                    Subject.KOREAN -> koreanQuestion()
                    Subject.MIX -> when (slot % 3) {
                        0 -> mathQuestion()
                        1 -> englishQuestion()
                        else -> koreanQuestion()
                    }
                }
            }
            if (!seen.add(q.prompt + "|" + q.options.joinToString(","))) continue
            list.add(q)
        }
        while (list.size < count) list.add(toddlerQuestion())
        return list
    }

    // ---------------------------------------------------------------- 큰아이 · 수학

    fun mathQuestion(): Question = when (random.nextInt(4)) {
        0 -> multiplicationQuestion()
        1 -> additionQuestion()
        2 -> subtractionQuestion()
        else -> divisionQuestion()
    }

    fun multiplicationQuestion(): Question {
        val a = random.nextInt(2, 10)   // 2~9단
        val b = random.nextInt(1, 10)
        val answer = a * b
        val pool = mutableListOf(answer + a, answer - a, answer + b, answer - b, answer + 1, answer - 1)
            .filter { it > 0 && it != answer }
        return build(
            prompt = "$a × $b = ?",
            sub = "구구단을 떠올려 봐!",
            answer = answer,
            distractors = pool,
            explanation = "$a × $b 은 $answer 이야."
        )
    }

    fun additionQuestion(): Question {
        val a = random.nextInt(10, 70)
        val b = random.nextInt(10, 21)
        val answer = a + b
        return build(
            prompt = "$a + $b = ?",
            sub = "두 자리 수 덧셈",
            answer = answer,
            distractors = listOf(answer - 1, answer + 1, answer - 10, answer + 10, answer - 2),
            explanation = "일의 자리부터 차근차근 더하면 $answer!"
        )
    }

    fun subtractionQuestion(): Question {
        val a = random.nextInt(40, 100)
        val b = random.nextInt(10, a - 9)
        val answer = a - b
        return build(
            prompt = "$a - $b = ?",
            sub = "두 자리 수 뺄셈",
            answer = answer,
            distractors = listOf(answer - 1, answer + 1, answer + 10, answer - 10, answer + 2),
            explanation = "$a 에서 $b 를 빼면 $answer 이야."
        )
    }

    fun divisionQuestion(): Question {
        val b = random.nextInt(2, 10)
        val q = random.nextInt(2, 10)
        val a = b * q
        return build(
            prompt = "$a ÷ $b = ?",
            sub = "곱셈을 거꾸로 생각해 봐!",
            answer = q,
            distractors = listOf(q + 1, q - 1, q + 2, q - 2, q + 3).filter { it > 0 },
            explanation = "$b × $q = $a 니까, $a ÷ $b = $q!"
        )
    }

    // ---------------------------------------------------------------- 큰아이 · 영어

    fun englishQuestion(): Question {
        val word = WORDS[random.nextInt(WORDS.size)]
        val same = WORDS.filter { it.category == word.category && it.en != word.en }
        return if (random.nextBoolean()) {
            build(
                prompt = "‘${word.en}’ 의 뜻은?",
                sub = "영어 낱말의 뜻을 골라 봐!",
                answer = word.ko,
                distractors = same.shuffled(random).map { it.ko },
                explanation = "${word.en} = ${word.ko}"
            )
        } else {
            build(
                prompt = "‘${word.ko}’ 는 영어로?",
                sub = "영어 낱말을 골라 봐!",
                answer = word.en,
                distractors = same.shuffled(random).map { it.en },
                explanation = "${word.ko} = ${word.en}"
            )
        }
    }

    // ---------------------------------------------------------------- 큰아이 · 맞춤법 & 속담

    fun koreanQuestion(): Question =
        if (random.nextInt(3) == 0) proverbQuestion() else spellingQuestion()

    fun spellingQuestion(): Question {
        val item = SPELLING[random.nextInt(SPELLING.size)]
        val otherWrongs = SPELLING.filter { it.correct != item.correct }
            .shuffled(random)
            .map { it.wrong }
        return build(
            prompt = "맞춤법이 맞는 말은?",
            sub = "자주 틀리는 낱말이에요",
            answer = item.correct,
            distractors = otherWrongs,
            explanation = "‘${item.correct}’ 가 맞아요. ‘${item.wrong}’ 는 틀린 말이에요."
        )
    }

    fun proverbQuestion(): Question {
        val item = PROVERBS[random.nextInt(PROVERBS.size)]
        return build(
            prompt = item.sentence,
            sub = "속담을 완성해 봐!",
            answer = item.answer,
            distractors = item.distractors,
            explanation = "‘${item.full}’ 이라고 해요."
        )
    }

    // ---------------------------------------------------------------- 작은아이

    fun toddlerQuestion(): Question = when (random.nextInt(10)) {
        0, 1 -> toddlerWordQuestion()
        2 -> toddlerFirstLetterQuestion()
        3 -> toddlerFillSyllableQuestion()
        4 -> toddlerCountQuestion()
        5 -> toddlerBiggerQuestion()
        6 -> toddlerAddQuestion()
        7 -> toddlerDifferentQuestion()
        8 -> toddlerAnimalQuestion()
        else -> toddlerColorQuestion()
    }

    /** 5문제 한 판에서 한글 2문제 · 숫자 2문제 · 그림놀이 1문제가 섞이게 자리를 나눈다. */
    private fun toddlerQuestionForSlot(slot: Int): Question = when (slot % 5) {
        0, 2 -> when (random.nextInt(3)) {
            0 -> toddlerWordQuestion()
            1 -> toddlerFirstLetterQuestion()
            else -> toddlerFillSyllableQuestion()
        }
        1, 3 -> when (random.nextInt(3)) {
            0 -> toddlerCountQuestion()
            1 -> toddlerBiggerQuestion()
            else -> toddlerAddQuestion()
        }
        else -> when (random.nextInt(3)) {
            0 -> toddlerAnimalQuestion()
            1 -> toddlerColorQuestion()
            else -> toddlerDifferentQuestion()
        }
    }

    /** 그림 이모지 → 맞는 한글 낱말 고르기 */
    fun toddlerWordQuestion(): Question {
        val word = TODDLER_WORDS[random.nextInt(TODDLER_WORDS.size)]
        val others = TODDLER_WORDS.filter { it.ko != word.ko }.shuffled(random).map { it.ko }
        val options = buildOptions(word.ko, others)
        return Question(
            prompt = "이 그림은 무엇일까요?",
            options = options.texts,
            correctIndex = options.correctIndex,
            emoji = word.emoji,
            bigOptions = true,
            explanation = "${word.emoji} 은 ${word.ko}!"
        )
    }

    /** 쉬운 낱말의 첫 글자 고르기 (예: 사과 → 사) */
    fun toddlerFirstLetterQuestion(): Question {
        val bank = TODDLER_WORDS.filter { it.ko.length >= 2 }
        val word = bank[random.nextInt(bank.size)]
        val answer = word.ko.first().toString()
        val others = bank.map { it.ko.first().toString() }.filter { it != answer }.distinct()
        val options = buildOptions(answer, others)
        return Question(
            prompt = "‘${word.ko}’ 의 첫 글자는?",
            options = options.texts,
            correctIndex = options.correctIndex,
            emoji = word.emoji,
            bigOptions = true,
            explanation = "${word.ko} 는 ‘$answer’ 로 시작해요!"
        )
    }

    /** 받침 없는 쉬운 낱말의 마지막 글자 채우기 (예: 사○ → 과) */
    fun toddlerFillSyllableQuestion(): Question {
        val word = EASY_FILL_WORDS[random.nextInt(EASY_FILL_WORDS.size)]
        val answer = word.ko.last().toString()
        val shown = word.ko.dropLast(1) + "○"
        val others = EASY_FILL_WORDS.map { it.ko.last().toString() }.filter { it != answer }.distinct()
        val options = buildOptions(answer, others)
        return Question(
            prompt = "‘$shown’ 낱말을 완성해 봐!",
            options = options.texts,
            correctIndex = options.correctIndex,
            emoji = word.emoji,
            bigOptions = true,
            explanation = "‘${word.ko}’ 가 맞아요!"
        )
    }

    fun toddlerCountQuestion(): Question {
        val n = random.nextInt(1, 11)
        val emoji = TODDLER_EMOJIS[random.nextInt(TODDLER_EMOJIS.size)]
        val shown = (0 until n).joinToString(" ") { emoji }
        val near = mutableListOf<Int>()
        for (d in listOf(1, 2, 3, -1, -2, -3)) {
            val v = n + d
            if (v in 1..10) near.add(v)
        }
        val options = buildOptions(n.toString(), near.map { it.toString() }.distinct())
        return Question(
            prompt = "몇 개일까요?",
            options = options.texts,
            correctIndex = options.correctIndex,
            emoji = shown,
            bigOptions = true,
            explanation = "$n 개예요!"
        )
    }

    fun toddlerAnimalQuestion(): Question {
        val animal = TODDLER_ANIMALS[random.nextInt(TODDLER_ANIMALS.size)]
        val others = TODDLER_ANIMALS.filter { it.name != animal.name }.shuffled(random).map { it.name }
        val options = buildOptions(animal.name, others)
        return Question(
            prompt = "이 동물은 무엇일까요?",
            options = options.texts,
            correctIndex = options.correctIndex,
            emoji = animal.emoji,
            bigOptions = true,
            explanation = "${animal.emoji} 은 ${animal.name}!"
        )
    }

    fun toddlerColorQuestion(): Question {
        val color = TODDLER_COLORS[random.nextInt(TODDLER_COLORS.size)]
        val others = TODDLER_COLORS.filter { it.name != color.name }.shuffled(random).map { it.name }
        val options = buildOptions(color.name, others)
        return Question(
            prompt = "무슨 색일까요?",
            options = options.texts,
            correctIndex = options.correctIndex,
            colorArgb = color.argb,
            bigOptions = true,
            explanation = "${color.name} 색이에요!"
        )
    }

    fun toddlerBiggerQuestion(): Question {
        val nums = HashSet<Int>()
        while (nums.size < 4) nums.add(random.nextInt(1, 11))
        val list = nums.toList()
        val bigger = random.nextBoolean()
        val answer = if (bigger) list.max() else list.min()
        val ordered = if (bigger) list.sortedDescending() else list.sorted()
        return Question(
            prompt = if (bigger) "어느 수가 더 클까요?" else "어느 수가 더 작을까요?",
            options = ordered.map { it.toString() },
            correctIndex = ordered.indexOf(answer),
            bigOptions = true,
            explanation = "${if (bigger) "큰" else "작은"} 수는 $answer!"
        )
    }

    fun toddlerDifferentQuestion(): Question {
        val baseIdx = random.nextInt(TODDLER_EMOJIS.size)
        var oddIdx = random.nextInt(TODDLER_EMOJIS.size)
        while (oddIdx == baseIdx) oddIdx = random.nextInt(TODDLER_EMOJIS.size)
        val base = TODDLER_EMOJIS[baseIdx]
        val odd = TODDLER_EMOJIS[oddIdx]
        val seq = mutableListOf(base, base, base, odd).also { it.shuffle(random) }
        val others = TODDLER_EMOJIS.filter { it != base && it != odd }
            .shuffled(random).take(3)
        val options = buildOptions(odd, others)
        return Question(
            prompt = "다른 그림을 찾아봐!",
            options = options.texts,
            correctIndex = options.correctIndex,
            emoji = seq.joinToString("  "),
            bigOptions = true,
            explanation = "혼자 다른 그림은 $odd 이에요!"
        )
    }

    /** 그림과 함께하는 아주 쉬운 한 자릿수 덧셈 (합 9 이하) */
    fun toddlerAddQuestion(): Question {
        val a = random.nextInt(1, 5)          // 1~4
        val b = random.nextInt(1, 10 - a)     // 합이 9를 넘지 않게
        val answer = a + b
        val emoji = TODDLER_EMOJIS[random.nextInt(TODDLER_EMOJIS.size)]
        val near = listOf(answer - 1, answer + 1, answer - 2, answer + 2, answer - 3, answer + 3)
            .filter { it in 1..10 && it != answer }
        val options = buildOptions(answer.toString(), near.map { it.toString() }.distinct())
        return Question(
            prompt = "$a + $b = ?",
            options = options.texts,
            correctIndex = options.correctIndex,
            emoji = emoji.repeat(a) + "  +  " + emoji.repeat(b),
            bigOptions = true,
            explanation = "$emoji 가 $a 개랑 $b 개, 모두 $answer 개예요!"
        )
    }

    // ---------------------------------------------------------------- 도우미

    private data class BuiltOptions(val texts: List<String>, val correctIndex: Int)

    private fun buildOptions(answer: String, distractors: List<String>, size: Int = 4): BuiltOptions {
        val picked = LinkedHashSet<String>()
        for (d in distractors) {
            if (picked.size >= size - 1) break
            if (d != answer && d.isNotBlank()) picked.add(d)
        }
        val texts = (picked + answer).shuffled(random)
        return BuiltOptions(texts, texts.indexOf(answer))
    }

    private fun build(
        prompt: String,
        answer: Int,
        distractors: List<Int>,
        sub: String = "",
        explanation: String = ""
    ): Question = build(prompt, answer.toString(), distractors.map { it.toString() }, sub, explanation)

    private fun build(
        prompt: String,
        answer: String,
        distractors: List<String>,
        sub: String = "",
        explanation: String = ""
    ): Question {
        val o = buildOptions(answer, distractors)
        return Question(
            prompt = prompt,
            options = o.texts,
            correctIndex = o.correctIndex,
            sub = sub,
            explanation = explanation
        )
    }

    // ---------------------------------------------------------------- 문제은행

    data class Word(val en: String, val ko: String, val category: String)

    data class SpellingItem(val correct: String, val wrong: String)

    data class Proverb(val sentence: String, val answer: String, val distractors: List<String>, val full: String)

    data class ToddlerAnimal(val emoji: String, val name: String)

    data class ToddlerColor(val name: String, val argb: Int)

    data class ToddlerWord(val emoji: String, val ko: String)

    companion object {
        val TODDLER_EMOJIS = listOf("🍎", "🍌", "🐤", "⭐", "🎈", "🍓", "🐟", "🌸", "🚗", "🐶", "🍇", "🧸")
        val TODDLER_ANIMALS = listOf(
            ToddlerAnimal("🐘", "코끼리"), ToddlerAnimal("🦁", "사자"), ToddlerAnimal("🐰", "토끼"),
            ToddlerAnimal("🐶", "강아지"), ToddlerAnimal("🐱", "고양이"), ToddlerAnimal("🐮", "소"),
            ToddlerAnimal("🐷", "돼지"), ToddlerAnimal("🐸", "개구리"), ToddlerAnimal("🐧", "펭귄"),
            ToddlerAnimal("🦒", "기린"), ToddlerAnimal("🐵", "원숭이"), ToddlerAnimal("🐯", "호랑이"),
            ToddlerAnimal("🐻", "곰"), ToddlerAnimal("🐔", "닭"), ToddlerAnimal("🐟", "물고기"),
            ToddlerAnimal("🦋", "나비"), ToddlerAnimal("🐢", "거북이"), ToddlerAnimal("🐝", "벌"),
            ToddlerAnimal("🦆", "오리"), ToddlerAnimal("🐑", "양")
        )
        val TODDLER_COLORS = listOf(
            ToddlerColor("빨강", 0xFFEE1515.toInt()),
            ToddlerColor("파랑", 0xFF3D7DCA.toInt()),
            ToddlerColor("노랑", 0xFFFFCB05.toInt()),
            ToddlerColor("초록", 0xFF42D392.toInt()),
            ToddlerColor("보라", 0xFFC77DFF.toInt()),
            ToddlerColor("분홍", 0xFFFF8AE2.toInt()),
            ToddlerColor("주황", 0xFFFF9A3D.toInt()),
            ToddlerColor("갈색", 0xFF8B5A2B.toInt())
        )
        /** 5세 눈높이 그림 낱말 — 영어 없이 한글만 쓴다. */
        val TODDLER_WORDS = listOf(
            ToddlerWord("🍎", "사과"), ToddlerWord("🍌", "바나나"), ToddlerWord("🍓", "딸기"),
            ToddlerWord("🍇", "포도"), ToddlerWord("🍉", "수박"), ToddlerWord("🍊", "귤"),
            ToddlerWord("🍑", "복숭아"), ToddlerWord("🍒", "체리"),
            ToddlerWord("🥛", "우유"), ToddlerWord("🍞", "빵"), ToddlerWord("🍚", "밥"),
            ToddlerWord("🍰", "케이크"), ToddlerWord("🍬", "사탕"), ToddlerWord("🍦", "아이스크림"),
            ToddlerWord("🥚", "달걀"), ToddlerWord("🥤", "주스"),
            ToddlerWord("🚗", "자동차"), ToddlerWord("🚌", "버스"), ToddlerWord("🚂", "기차"),
            ToddlerWord("✈️", "비행기"), ToddlerWord("🚲", "자전거"), ToddlerWord("🚢", "배"),
            ToddlerWord("🏍️", "오토바이"), ToddlerWord("👟", "신발"),
            ToddlerWord("🐶", "강아지"), ToddlerWord("🐱", "고양이"), ToddlerWord("🐰", "토끼"),
            ToddlerWord("🐻", "곰"), ToddlerWord("🦁", "사자"), ToddlerWord("🐯", "호랑이"),
            ToddlerWord("🐘", "코끼리"), ToddlerWord("🦒", "기린"),
            ToddlerWord("🐵", "원숭이"), ToddlerWord("🐷", "돼지"), ToddlerWord("🐮", "소"),
            ToddlerWord("🐑", "양"), ToddlerWord("🐔", "닭"), ToddlerWord("🦆", "오리"),
            ToddlerWord("🐧", "펭귄"), ToddlerWord("🐟", "물고기"),
            ToddlerWord("🦋", "나비"), ToddlerWord("🐝", "벌"), ToddlerWord("🐸", "개구리"),
            ToddlerWord("🐢", "거북이"), ToddlerWord("🌸", "꽃"), ToddlerWord("🌳", "나무"),
            ToddlerWord("🌞", "해"), ToddlerWord("🌙", "달"),
            ToddlerWord("⭐", "별"), ToddlerWord("☁️", "구름"), ToddlerWord("🌈", "무지개"),
            ToddlerWord("📖", "책"), ToddlerWord("✏️", "연필"), ToddlerWord("🎒", "가방"),
            ToddlerWord("🧢", "모자"), ToddlerWord("👓", "안경"),
            ToddlerWord("🎈", "풍선"), ToddlerWord("⚽", "공"), ToddlerWord("⏰", "시계"),
            ToddlerWord("🏠", "집"), ToddlerWord("💺", "의자"), ToddlerWord("🛏️", "침대"),
            ToddlerWord("✋", "손"), ToddlerWord("👀", "눈"),
            ToddlerWord("🐜", "개미"), ToddlerWord("🐳", "고래"), ToddlerWord("🦊", "여우"),
            ToddlerWord("🦟", "모기"), ToddlerWord("🕷️", "거미"),
            ToddlerWord("🌰", "도토리"), ToddlerWord("🥄", "수저"), ToddlerWord("👖", "바지"),
            ToddlerWord("👗", "치마"), ToddlerWord("👞", "구두"), ToddlerWord("🥒", "오이"),
            ToddlerWord("🍠", "고구마"), ToddlerWord("🍪", "과자"),
            ToddlerWord("🧼", "비누"), ToddlerWord("✂️", "가위"), ToddlerWord("📄", "종이"),
            ToddlerWord("🎵", "노래"), ToddlerWord("🌊", "바다")
        )

        /** 받침이 없어 마지막 글자 채우기 놀이에 쓰기 좋은 낱말 */
        val EASY_FILL_WORDS: List<ToddlerWord> = TODDLER_WORDS.filter { word ->
            word.ko.length >= 2 && word.ko.all { ch -> ch in '가'..'힣' && (ch.code - 0xAC00) % 28 == 0 }
        }

        val WORDS: List<Word> = listOf(
            // 동물
            Word("cat", "고양이", "animal"), Word("dog", "개", "animal"),
            Word("lion", "사자", "animal"), Word("tiger", "호랑이", "animal"),
            Word("elephant", "코끼리", "animal"), Word("monkey", "원숭이", "animal"),
            Word("rabbit", "토끼", "animal"), Word("bird", "새", "animal"),
            Word("fish", "물고기", "animal"), Word("bear", "곰", "animal"),
            Word("fox", "여우", "animal"), Word("horse", "말", "animal"),
            Word("cow", "소", "animal"), Word("pig", "돼지", "animal"),
            Word("duck", "오리", "animal"), Word("frog", "개구리", "animal"),
            Word("snake", "뱀", "animal"), Word("mouse", "쥐", "animal"),
            Word("turtle", "거북이", "animal"), Word("penguin", "펭귄", "animal"),
            Word("giraffe", "기린", "animal"), Word("zebra", "얼룩말", "animal"),
            Word("whale", "고래", "animal"), Word("butterfly", "나비", "animal"),
            // 음식
            Word("apple", "사과", "food"), Word("banana", "바나나", "food"),
            Word("bread", "빵", "food"), Word("milk", "우유", "food"),
            Word("water", "물", "food"), Word("rice", "밥", "food"),
            Word("egg", "달걀", "food"), Word("cake", "케이크", "food"),
            Word("pizza", "피자", "food"), Word("orange", "오렌지", "food"),
            Word("grape", "포도", "food"), Word("candy", "사탕", "food"),
            Word("cheese", "치즈", "food"), Word("soup", "수프", "food"),
            Word("noodles", "국수", "food"), Word("juice", "주스", "food"),
            // 학교
            Word("book", "책", "school"), Word("pencil", "연필", "school"),
            Word("eraser", "지우개", "school"), Word("desk", "책상", "school"),
            Word("chair", "의자", "school"), Word("teacher", "선생님", "school"),
            Word("student", "학생", "school"), Word("school", "학교", "school"),
            Word("bag", "가방", "school"), Word("friend", "친구", "school"),
            Word("ruler", "자", "school"), Word("notebook", "공책", "school"),
            Word("classroom", "교실", "school"), Word("homework", "숙제", "school"),
            // 자연
            Word("sun", "해", "nature"), Word("moon", "달", "nature"),
            Word("star", "별", "nature"), Word("sky", "하늘", "nature"),
            Word("tree", "나무", "nature"), Word("flower", "꽃", "nature"),
            Word("rain", "비", "nature"), Word("rainbow", "무지개", "nature"),
            Word("wind", "바람", "nature"), Word("cloud", "구름", "nature"),
            Word("sea", "바다", "nature"), Word("mountain", "산", "nature"),
            Word("river", "강", "nature"), Word("leaf", "잎", "nature"),
            // 동사
            Word("run", "달리다", "verb"), Word("jump", "뛰다", "verb"),
            Word("eat", "먹다", "verb"), Word("sleep", "자다", "verb"),
            Word("read", "읽다", "verb"), Word("write", "쓰다", "verb"),
            Word("sing", "노래하다", "verb"), Word("dance", "춤추다", "verb"),
            Word("swim", "수영하다", "verb"), Word("walk", "걷다", "verb"),
            Word("play", "놀다", "verb"), Word("study", "공부하다", "verb"),
            Word("draw", "그리다", "verb"), Word("laugh", "웃다", "verb"),
            Word("open", "열다", "verb"), Word("cook", "요리하다", "verb"),
            // 색깔
            Word("red", "빨강", "color"), Word("blue", "파랑", "color"),
            Word("yellow", "노랑", "color"), Word("green", "초록", "color"),
            Word("black", "검정", "color"), Word("white", "하양", "color"),
            Word("pink", "분홍", "color"), Word("purple", "보라", "color"),
            Word("brown", "갈색", "color"),
            // 몸
            Word("head", "머리", "body"), Word("eye", "눈", "body"),
            Word("hand", "손", "body"), Word("foot", "발", "body"),
            Word("nose", "코", "body"), Word("mouth", "입", "body"),
            Word("ear", "귀", "body")
        )

        val SPELLING: List<SpellingItem> = listOf(
            SpellingItem("웬일", "왠일"),
            SpellingItem("금세", "금새"),
            SpellingItem("오랜만에", "오랫만에"),
            SpellingItem("며칠", "몇일"),
            SpellingItem("어떻게", "어떻해"),
            SpellingItem("웬만하면", "왠만하면"),
            SpellingItem("설거지", "설겆이"),
            SpellingItem("뒤처지다", "뒤쳐지다"),
            SpellingItem("할게", "할께"),
            SpellingItem("갈게", "갈께"),
            SpellingItem("뵙겠습니다", "봽겠습니다"),
            SpellingItem("가든지", "가던지"),
            SpellingItem("냄새", "냄세"),
            SpellingItem("예쁘다", "이쁘다"),
            SpellingItem("깨끗이", "깨끗히"),
            SpellingItem("일일이", "일일히"),
            SpellingItem("틈틈이", "틈틈히"),
            SpellingItem("곰곰이", "곰곰히"),
            SpellingItem("번번이", "번번히"),
            SpellingItem("부딪히다", "부딛히다"),
            SpellingItem("설렘", "설램"),
            SpellingItem("통째로", "통채로"),
            SpellingItem("떡볶이", "떡볶기"),
            SpellingItem("육개장", "육계장"),
            SpellingItem("김치찌개", "김치찌게"),
            SpellingItem("눈곱", "눈꼽"),
            SpellingItem("괜찮아", "괜찬아"),
            SpellingItem("드릴게요", "드릴께요"),
            SpellingItem("조용히", "조용이"),
            SpellingItem("일찍", "일찌기"),
            SpellingItem("해돋이", "해도지"),
            SpellingItem("깨뜨리다", "깨트리다"),
            SpellingItem("가르치다", "가르키다"),
            SpellingItem("웃어요", "우서요")
        )

        val PROVERBS: List<Proverb> = listOf(
            Proverb("티끌 모아 ( )", "태산", listOf("보물", "황금", "구름"), "티끌 모아 태산"),
            Proverb("가는 말이 고와야 ( )", "오는 말이 곱다", listOf("오는 사람이 곱다", "가는 사람이 밉다", "오는 말이 밉다"), "가는 말이 고와야 오는 말이 곱다"),
            Proverb("빈 수레가 ( )", "요란하다", listOf("조용하다", "빠르다", "무겁다"), "빈 수레가 요란하다"),
            Proverb("우물 안 ( )", "개구리", listOf("거북이", "물고기", "두꺼비"), "우물 안 개구리"),
            Proverb("고생 끝에 ( )", "낙이 온다", listOf("복이 온다", "꽃이 핀다", "비가 온다"), "고생 끝에 낙이 온다"),
            Proverb("낮말은 새가 듣고 ( )", "밤말은 쥐가 듣는다", listOf("밤말은 개가 듣는다", "밤말은 귀신이 듣는다", "밤말은 고양이가 듣는다"), "낮말은 새가 듣고 밤말은 쥐가 듣는다"),
            Proverb("백지장도 맞들면 ( )", "낫다", listOf("무겁다", "커진다", "예쁘다"), "백지장도 맞들면 낫다"),
            Proverb("원숭이도 나무에서 ( )", "떨어진다", listOf("잠을 잔다", "노래한다", "웃는다"), "원숭이도 나무에서 떨어진다"),
            Proverb("소 잃고 ( )", "외양간 고친다", listOf("소를 찾는다", "밥을 먹는다", "문을 닫는다"), "소 잃고 외양간 고친다"),
            Proverb("호랑이도 제 말 하면 ( )", "온다", listOf("간다", "운다", "웃는다"), "호랑이도 제 말 하면 온다"),
            Proverb("김칫국부터 ( )", "마시지 마라", listOf("먹지 마라", "붓지 마라", "버리지 마라"), "김칫국부터 마시지 마라")
        )
    }
}

/** 5문제 한 판의 진행 상태 */
class QuizSession(val questions: List<Question>) {
    private var index = 0
    private var answeredCurrent = false

    var correctCount = 0
        private set
    var wrongCount = 0
        private set
    var answeredCount = 0
        private set

    val total: Int get() = questions.size
    val currentIndex: Int get() = index.coerceAtMost(questions.size)
    val isFinished: Boolean get() = index >= questions.size
    val hasAnsweredCurrent: Boolean get() = answeredCurrent

    fun current(): Question? = questions.getOrNull(index)

    /** @return 정답이면 true, 오답이면 false, 이미 답한 문제면 null */
    fun submit(choice: Int): Boolean? {
        val q = current() ?: return null
        if (answeredCurrent) return null
        answeredCurrent = true
        answeredCount++
        val ok = choice == q.correctIndex
        if (ok) correctCount++ else wrongCount++
        return ok
    }

    /** @return 다음 문제로 넘어갔으면 true, 세션 끝이면 false */
    fun advance(): Boolean {
        if (!answeredCurrent) return false
        if (index < questions.size) index++
        answeredCurrent = false
        return index < questions.size
    }

    fun reset() {
        index = 0
        answeredCurrent = false
        correctCount = 0
        wrongCount = 0
        answeredCount = 0
    }
}

/** 보상 규칙: 맞힌 문제당 포인트, 5문제 완료 시 팩 1개(만점이면 +1) */
object Rewards {
    const val POINTS_PER_CORRECT = 10
    const val PERFECT_BONUS_POINTS = 10
    const val PACKS_ON_COMPLETE = 1
    const val PACKS_ON_PERFECT = 1

    fun pointsFor(correct: Int, total: Int = 5): Int =
        correct * POINTS_PER_CORRECT + if (total > 0 && correct == total) PERFECT_BONUS_POINTS else 0

    fun packsFor(correct: Int, total: Int): Int {
        var packs = PACKS_ON_COMPLETE
        if (total > 0 && correct == total) packs += PACKS_ON_PERFECT
        return packs
    }
}

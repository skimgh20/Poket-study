package com.skimgh20.pocketstudy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** 실제 카드팩처럼: 3장 중 마지막 장은 최소 R, 가끔 RR·AR·SR·SAR·UR·SSR 이 터진다. */
class PackOpenerTest {

    private fun card(id: String, grade: CardGrade, rarity: String = grade.label) = PokemonCard(
        id = id,
        name = "Pikachu",
        nameKo = "피카츄",
        number = "1",
        setId = "test",
        rarity = rarity,
        grade = grade,
        types = listOf("Lightning"),
        imageSmall = "https://images.pokemontcg.io/sv3pt5/1.png",
        imageLarge = "https://images.pokemontcg.io/sv3pt5/1_hires.png"
    )

    private fun pool(): List<PokemonCard> = buildList {
        repeat(6) { add(card("c$it", CardGrade.C)) }
        repeat(4) { add(card("u$it", CardGrade.U)) }
        repeat(4) { add(card("r$it", CardGrade.R)) }
        repeat(3) { add(card("rr$it", CardGrade.RR)) }
        repeat(2) { add(card("ar$it", CardGrade.AR)) }
        repeat(2) { add(card("sr$it", CardGrade.SR)) }
        add(card("sar1", CardGrade.SAR))
        add(card("ur1", CardGrade.UR))
        add(card("s1", CardGrade.S))
        add(card("ssr1", CardGrade.SSR))
    }

    @Test
    fun packAlwaysHasThreeCardsFromThePool() {
        repeat(200) { seed ->
            val p = pool()
            val result = PackOpener(Random(seed)).open(p)
            assertEquals(3, result.size)
            result.forEach {
                assertTrue("카드팩에는 풀에 있는 카드만 나온다", p.contains(it.card))
                assertEquals(0, it.newCount)
            }
        }
    }

    @Test
    fun lastCardIsAlwaysRareOrBetter() {
        val opener = PackOpener(Random(7))
        repeat(5000) {
            val grade = opener.rollGrade(boosted = true)
            assertTrue("마지막 장은 R 이상: ${grade.code}", grade.rank >= CardGrade.R.rank)
        }
    }

    @Test
    fun regularSlotsAreMostlyCommonAndUncommon() {
        val opener = PackOpener(Random(42))
        val n = 20000
        var low = 0
        repeat(n) {
            val grade = opener.rollGrade(boosted = false)
            if (grade.rank <= CardGrade.U.rank) low++
        }
        val ratio = low.toDouble() / n
        assertTrue("C·U 비중이 88~96%: $ratio", ratio in 0.88..0.96)
    }

    @Test
    fun boostedOddsFavourRareThenHighGrades() {
        val opener = PackOpener(Random(42))
        val n = 20000
        val counts = HashMap<CardGrade, Int>()
        repeat(n) {
            val g = opener.rollGrade(boosted = true)
            counts[g] = (counts[g] ?: 0) + 1
        }
        fun ratio(g: CardGrade) = (counts[g] ?: 0).toDouble() / n
        assertTrue("R 이 가장 흔하다: ${ratio(CardGrade.R)}", ratio(CardGrade.R) in 0.50..0.60)
        assertTrue("RR: ${ratio(CardGrade.RR)}", ratio(CardGrade.RR) in 0.17..0.23)
        assertTrue("AR: ${ratio(CardGrade.AR)}", ratio(CardGrade.AR) in 0.08..0.12)
        assertTrue("SR: ${ratio(CardGrade.SR)}", ratio(CardGrade.SR) in 0.06..0.10)
        assertTrue("SAR: ${ratio(CardGrade.SAR)}", ratio(CardGrade.SAR) in 0.02..0.045)
        assertTrue("UR: ${ratio(CardGrade.UR)}", ratio(CardGrade.UR) in 0.008..0.025)
        assertTrue("SSR 은 아주 드물다: ${ratio(CardGrade.SSR)}", ratio(CardGrade.SSR) in 0.002..0.01)
        assertTrue("고등급이 실제로 나온다", (counts[CardGrade.SAR] ?: 0) > 0 && (counts[CardGrade.UR] ?: 0) > 0)
    }

    @Test
    fun fillsMissingGradeFromWholePool() {
        val onlyCommon = listOf(card("c1", CardGrade.C), card("c2", CardGrade.C))
        repeat(30) { seed ->
            val result = PackOpener(Random(seed)).open(onlyCommon)
            assertEquals(3, result.size)
            result.forEach { assertEquals(CardGrade.C, it.card.grade) }
        }
    }

    @Test
    fun emptyPoolYieldsNothing() {
        assertTrue(PackOpener().open(emptyList()).isEmpty())
    }

    @Test
    fun openingFullRepositoryWithStoreCountsDuplicates() {
        // 카드팩 → 도감 반영까지의 흐름을 순수 로직으로 확인
        val cards = buildList {
            repeat(8) { add(card("sv3pt5-1$it", CardGrade.C, "Common")) }
            repeat(4) { add(card("sv3pt5-2$it", CardGrade.R, "Rare")) }
            repeat(2) { add(card("sv3pt5-3$it", CardGrade.SR, "Ultra Rare")) }
        }
        val opener = PackOpener(Random(9))
        val store = InMemoryCollection()
        val pack = opener.open(cards)
        assertEquals(3, pack.size)
        pack.forEach { store.add(it.card.id) }
        assertNotNull(pack.first().card.nameKo)
        assertEquals("팩 3장이 모두 도감에 들어간다", 3, store.total())
    }

    private class InMemoryCollection {
        private val map = HashMap<String, Int>()
        fun add(id: String) { map[id] = (map[id] ?: 0) + 1 }
        fun count(id: String) = map[id] ?: 0
        fun total() = map.values.sum()
    }
}

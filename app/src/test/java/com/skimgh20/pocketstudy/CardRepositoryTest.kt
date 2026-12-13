package com.skimgh20.pocketstudy

import android.widget.LinearLayout
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** assets/pokemon_cards.json 에 실제 인터넷 카드가 충분히(350종 이상) 들어 있는지 확인한다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CardRepositoryTest {

    private val repo by lazy { CardRepository(ApplicationProvider.getApplicationContext()) }

    @Test
    fun loadsEnoughRealCards() {
        assertTrue("카드가 350장 이상이어야 한다: ${repo.cards.size}", repo.cards.size >= 350)
        assertTrue("카드가 400장을 넘지 않게 정리", repo.cards.size <= 420)
        assertTrue("카드 id 는 중복이 없다", repo.cards.size == repo.cards.map { it.id }.toSet().size)
    }

    @Test
    fun keepsEveryCardTheChildrenAlreadyCollected() {
        // 이미 앱을 설치해 모은 도감(SharedPreferences 의 카드 id)이 깨지지 않아야 한다.
        val legacy = javaClass.classLoader!!
            .getResourceAsStream("legacy_card_ids.txt")!!
            .bufferedReader().readLines().filter { it.isNotBlank() }
        assertTrue("기존 카드 목록을 읽었다", legacy.size >= 90)
        val ids = repo.cards.map { it.id }.toSet()
        legacy.forEach { assertTrue("기존 카드 id 보존: $it", it in ids) }
    }

    @Test
    fun everyCardPointsAtARealKoreanCardImage() {
        // 한국 공식 포켓몬 카드 게임 사이트가 내려 주는 실제 한국판 카드 그림(WebP)
        repo.cards.forEach { card ->
            assertTrue("${card.id} small URL", card.imageSmall.startsWith("https://pokemoncard.co.kr/public-assets/"))
            assertTrue("${card.id} large URL", card.imageLarge.startsWith("https://pokemoncard.co.kr/public-assets/"))
            assertTrue("${card.id} small 은 WebP", card.imageSmall.contains(".webp"))
            assertTrue("${card.id} large 는 WebP", card.imageLarge.contains(".webp"))
            assertTrue("${card.id} 한국어 이름", card.nameKo.isNotBlank())
            assertTrue("${card.id} 영문 이름", card.name.isNotBlank())
            assertTrue("${card.id} 세트 이름", card.setName.isNotBlank())
            assertTrue("${card.id} 카드 번호 123/165 형식", card.number.matches(Regex("""\d{3}/\d{3}""")))
        }
    }

    @Test
    fun everyCardKnowsWhichKoreanSetItCameFrom() {
        val sets = repo.cards.map { it.setId to it.setName }.toSet()
        sets.forEach { (id, name) ->
            assertTrue("$id 세트 코드", id.matches(Regex("""SV[0-9]+[a-z]?""")))
            assertTrue("$id 세트 한글 이름", name.any { c -> c in '가'..'힣' })
        }
    }

    @Test
    fun koreanNamesAreActuallyKorean() {
        val noHangul = repo.cards.filter { !it.nameKo.any { c -> c in '가'..'힣' } }
        assertTrue("한글 이름이 없는 카드: ${noHangul.map { it.name }}", noHangul.isEmpty())
    }

    @Test
    fun everyRealGradeIsStocked() {
        val counts = CardGrade.values().associateWith { repo.byGrade(it).size }
        val expected = mapOf(
            CardGrade.C to 92, CardGrade.U to 58, CardGrade.R to 51, CardGrade.RR to 28,
            CardGrade.AR to 41, CardGrade.SR to 23, CardGrade.SAR to 15, CardGrade.UR to 6,
            CardGrade.S to 42, CardGrade.SSR to 4
        )
        assertEquals(expected, counts)
        assertTrue("등급 10종이 모두 카드를 가진다", counts.values.all { it > 0 })
        assertEquals("등급 합계가 전체와 같다", repo.cards.size, counts.values.sum())
    }

    @Test
    fun rarityStringsMapToRealCardGrades() {
        // 한국판 카드에 찍히는 등급 코드
        val koreanCodes = mapOf(
            "C" to CardGrade.C, "U" to CardGrade.U, "R" to CardGrade.R, "RR" to CardGrade.RR,
            "AR" to CardGrade.AR, "SR" to CardGrade.SR, "SAR" to CardGrade.SAR,
            "UR" to CardGrade.UR, "S" to CardGrade.S, "SSR" to CardGrade.SSR
        )
        koreanCodes.forEach { (rarity, grade) ->
            assertEquals("$rarity → ${grade.code}", grade, CardGrade.fromRarity(rarity))
        }
        val expected = mapOf(
            "Common" to CardGrade.C,
            "Uncommon" to CardGrade.U,
            "Rare" to CardGrade.R,
            "Rare Holo" to CardGrade.R,
            "Amazing Rare" to CardGrade.R,
            "Double Rare" to CardGrade.RR,
            "Rare Holo V" to CardGrade.RR,
            "Illustration Rare" to CardGrade.AR,
            "Trainer Gallery Rare Holo" to CardGrade.AR,
            "Ultra Rare" to CardGrade.SR,
            "Rare Ultra" to CardGrade.SR,
            "Rare Holo VMAX" to CardGrade.SR,
            "Rare Holo VSTAR" to CardGrade.SR,
            "Special Illustration Rare" to CardGrade.SAR,
            "Hyper Rare" to CardGrade.UR,
            "Shiny Rare" to CardGrade.S,
            "Shiny Ultra Rare" to CardGrade.SSR
        )
        expected.forEach { (rarity, grade) ->
            assertEquals("$rarity → ${grade.code}", grade, CardGrade.fromRarity(rarity))
        }
        assertEquals("모르는 표기는 C", CardGrade.C, CardGrade.fromRarity(null))
        assertEquals("모르는 표기는 C", CardGrade.C, CardGrade.fromRarity(""))
    }

    @Test
    fun everyCardGetsAGradeFromItsRarity() {
        repo.cards.forEach { card ->
            assertEquals("${card.id} ${card.rarity}", CardGrade.fromRarity(card.rarity), card.grade)
        }
        // 카드 id 는 이번 개편에서도 그대로
        assertTrue(repo.byId("base1-28") != null)
    }

    @Test
    fun gradeFiltersTogetherCoverTheWholeDex() {
        val filters = listOf(
            setOf(CardGrade.C, CardGrade.U), setOf(CardGrade.R), setOf(CardGrade.RR),
            setOf(CardGrade.AR), setOf(CardGrade.SR), setOf(CardGrade.SAR, CardGrade.UR),
            setOf(CardGrade.S, CardGrade.SSR)
        )
        val union = filters.flatten()
        assertEquals("필터 7묶음이 등급 10종을 모두 덮는다", CardGrade.values().toSet(), union.toSet())
        assertEquals("겹치지 않는다", filters.sumOf { g -> repo.cards.count { it.grade in g } }, repo.cards.size)
    }

    @Test
    fun highGradeCardsAreSpecial() {
        CardGrade.values().filter { it.rank >= CardGrade.AR.rank }.forEach { grade ->
            repo.byGrade(grade).forEach { assertTrue("${grade.code} 원본 표기", it.rarity.isNotBlank()) }
        }
    }

    @Test
    fun manyDifferentPokemonAreIncluded() {
        val names = repo.cards.map { it.nameKo }.toSet()
        assertTrue("서로 다른 포켓몬 200종 이상: ${names.size}", names.size >= 200)
    }

    @Test
    fun popularPokemonAreIncluded() {
        // '리자몽 ex' 처럼 뒤에 ex 가 붙은 카드도 같은 포켓몬으로 본다
        val names = repo.cards.map { it.nameKo }
        listOf("피카츄", "리자몽", "이상해씨", "꼬부기", "이브이", "뮤츠", "루카리오", "팬텀")
            .forEach { pokemon ->
                assertTrue(
                    "인기 포켓몬 $pokemon 포함",
                    names.any { it == pokemon || it.startsWith("$pokemon ") }
                )
            }
    }

    @Test
    fun ultraRareCardsAreSpecial() {
        val top = repo.fromGrade(CardGrade.SR, includeHigher = true)
        assertTrue("SR 이상 카드가 80장 이상: ${top.size}", top.size >= 80)
        top.forEach { assertTrue("SR+ 등급 이름", it.rarity.isNotBlank()) }
        assertTrue("SSR 카드가 있다", repo.byGrade(CardGrade.SSR).isNotEmpty())
    }

    @Test
    fun everySetIsRepresented() {
        val sets = repo.cards.map { it.setId }.toSet()
        listOf("SV2a", "SV8", "SV7", "SV6", "SV3", "SV4a")
            .forEach { assertTrue("$it 세트 카드 포함", it in sets) }
    }

    @Test
    fun byIdFindsCards() {
        val first = repo.cards.first()
        assertTrue(repo.byId(first.id) == first)
        assertTrue(repo.byId("no-such-card") == null)
    }

    @Test
    fun gridAdapterBuildsEveryCellQuickly() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val adapter = CardGridAdapter(context, ImageLoader.get(context)) { 0 }
        adapter.submit(repo.cards)
        val parent = LinearLayout(context)
        assertNotNull(adapter.getView(0, null, parent))
        assertNotNull(adapter.getView(repo.cards.size - 1, null, parent))
        assertTrue(adapter.count == repo.cards.size)
        // 필터별 개수도 새 카드 풀에 맞게 나뉜다
        val sum = CardGrade.values().sumOf { grade -> repo.byGrade(grade).size }
        assertEquals("등급 합계가 전체와 같다", repo.cards.size, sum)
    }
}

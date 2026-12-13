package com.skimgh20.pocketstudy

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

/**
 * 별 상점 — 별 차감, 종류별 팩 지급, 보장 등급, 별이 모자랄 때 방어.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ShopTest {

    private lateinit var context: Context
    private lateinit var store: ProfileStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        // PackActivity 는 앱과 같은 저장소를 쓰므로 테스트도 같은 이름의 저장소를 쓴다.
        store = ProfileStore(context)
        store.reset(Profile.BIG)
        store.reset(Profile.SMALL)
        store.setCurrentProfile(Profile.BIG)
    }

    // ---------------------------------------------------------------- 구매

    @Test
    fun buyingDeductsStarsAndAddsThatKindOfPack() {
        store.addPoints(Profile.BIG, 200)

        val result = Shop.buy(store, Profile.BIG, PackKind.RARE)

        assertTrue("구매 성공: $result", result is ShopResult.Bought)
        result as ShopResult.Bought
        assertEquals(PackKind.RARE, result.kind)
        assertEquals("별이 가격만큼 줄어든다", 80, store.points(Profile.BIG))
        assertEquals("별은 결과와 같다", 80, result.starsLeft)
        assertEquals("레어 팩 1개", 1, store.packs(Profile.BIG, PackKind.RARE))
        assertEquals("다른 종류 팩은 그대로", 0, store.packs(Profile.BIG, PackKind.BASIC))
        assertEquals(0, store.packs(Profile.BIG, PackKind.MASTER))
    }

    @Test
    fun eachShopPackHasItsOwnCount() {
        store.addPoints(Profile.BIG, 500)
        Shop.buy(store, Profile.BIG, PackKind.BASIC)
        Shop.buy(store, Profile.BIG, PackKind.RARE)
        Shop.buy(store, Profile.BIG, PackKind.MASTER)

        assertEquals(1, store.packs(Profile.BIG, PackKind.BASIC))
        assertEquals(1, store.packs(Profile.BIG, PackKind.RARE))
        assertEquals(1, store.packs(Profile.BIG, PackKind.MASTER))
        assertEquals("상점 팩까지 합친 전체", 3, store.totalPacks(Profile.BIG))
        assertEquals(500 - 50 - 120 - 250, store.points(Profile.BIG))
    }

    @Test
    fun notEnoughStarsChangesNothing() {
        store.addPoints(Profile.BIG, 30)
        val before = store.packs(Profile.BIG, PackKind.MASTER)

        val result = Shop.buy(store, Profile.BIG, PackKind.MASTER)

        assertTrue("모자라면 구매 실패: $result", result is ShopResult.NotEnough)
        result as ShopResult.NotEnough
        assertEquals("모자란 별 수를 알려 준다", 250 - 30, result.short)
        assertEquals("별은 그대로", 30, store.points(Profile.BIG))
        assertEquals("팩도 그대로", before, store.packs(Profile.BIG, PackKind.MASTER))
        assertTrue(Shop.shortMessage(result).contains("220"))
        assertTrue(Shop.shortMessage(result).contains("모자라요"))
    }

    @Test
    fun exactPriceLeavesZeroStarsAndStillGivesThePack() {
        store.addPoints(Profile.BIG, 120)
        val result = Shop.buy(store, Profile.BIG, PackKind.RARE)
        assertTrue(result is ShopResult.Bought)
        assertEquals(0, store.points(Profile.BIG))
        assertEquals(1, store.packs(Profile.BIG, PackKind.RARE))
        // 별이 0이면 다음 구매는 실패한다.
        assertTrue(Shop.buy(store, Profile.BIG, PackKind.BASIC) is ShopResult.NotEnough)
    }

    @Test
    fun spentStarsAreKeptPerProfile() {
        store.addPoints(Profile.BIG, 200)
        store.addPoints(Profile.SMALL, 60)
        Shop.buy(store, Profile.BIG, PackKind.RARE)
        assertEquals(80, store.points(Profile.BIG))
        assertEquals("작은아이 별은 건드리지 않는다", 60, store.points(Profile.SMALL))
        assertEquals(0, store.packs(Profile.SMALL, PackKind.RARE))
    }

    // ---------------------------------------------------------------- 보장 등급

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

    private fun fullPool(): List<PokemonCard> = CardGrade.values().flatMap { grade ->
        (1..3).map { card("${grade.code}-$it", grade) }
    }

    @Test
    fun eachPackKeepsItsGuaranteedGrade() {
        val pool = fullPool()
        PackKind.values().forEach { kind ->
            repeat(400) { seed ->
                val pack = PackOpener(Random(seed)).open(pool, kind)
                assertEquals("3장", 3, pack.size)
                val best = pack.maxOf { it.card.grade.rank }
                assertTrue(
                    "${kind.label} 은(는) ${kind.guaranteedLabel} 1장 확정: ${pack.map { it.card.grade.code }}",
                    best >= kind.guaranteed.rank
                )
            }
        }
    }

    @Test
    fun masterPackNeverLetsLowGradesIntoTheGuaranteedSlot() {
        val opener = PackOpener(Random(3))
        repeat(2000) {
            val grade = opener.rollGrade(boosted = true, guaranteed = PackKind.MASTER.guaranteed)
            assertTrue("마스터 팩 마지막 자리는 SR 이상: ${grade.code}", grade.rank >= CardGrade.SR.rank)
        }
    }

    @Test
    fun rarePackGuaranteedSlotIsAtLeastDoubleRare() {
        val opener = PackOpener(Random(11))
        repeat(2000) {
            val grade = opener.rollGrade(boosted = true, guaranteed = PackKind.RARE.guaranteed)
            assertTrue("레어 팩 마지막 자리는 RR 이상: ${grade.code}", grade.rank >= CardGrade.RR.rank)
        }
    }

    // ---------------------------------------------------------------- 팩 뜯기 연결

    private fun launchPack(kind: PackKind): PackActivity {
        val intent = Intent(context, PackActivity::class.java)
            .putExtra(PackActivity.EXTRA_PROFILE, Profile.BIG.key)
            .putExtra(PackActivity.EXTRA_PACK_KIND, kind.key)
        return Robolectric.buildActivity(PackActivity::class.java, intent).setup().get()
    }

    @Test
    fun openingABoughtRarePackUsesOnlyThatPackAndGuaranteesRR() {
        store.addPoints(Profile.BIG, 120)
        Shop.buy(store, Profile.BIG, PackKind.RARE)
        assertEquals(1, store.packs(Profile.BIG, PackKind.RARE))

        val activity = launchPack(PackKind.RARE)
        activity.findViewById<android.view.View>(R.id.packView).performClick()

        assertEquals("산 레어 팩만 소모", 0, store.packs(Profile.BIG, PackKind.RARE))
        assertEquals("일반 팩은 그대로", 0, store.packs(Profile.BIG, PackKind.BASIC))
        assertEquals("카드 3장이 도감에", 3, store.totalCards(Profile.BIG))
        val grades = activity.drawnCards.map { it.card.grade }
        assertTrue(
            "레어 팩 결과에 RR 이상이 있다: ${grades.map { it.code }}",
            grades.any { it.rank >= CardGrade.RR.rank }
        )
    }

    @Test
    fun openingAMasterPackGivesSRorBetter() {
        store.addPoints(Profile.BIG, 250)
        Shop.buy(store, Profile.BIG, PackKind.MASTER)

        val activity = launchPack(PackKind.MASTER)
        activity.findViewById<android.view.View>(R.id.packView).performClick()

        assertEquals(0, store.packs(Profile.BIG, PackKind.MASTER))
        assertTrue(
            "마스터 팩 결과에 SR 이상이 있다: ${activity.drawnCards.map { it.card.grade.code }}",
            activity.drawnCards.any { it.card.grade.rank >= CardGrade.SR.rank }
        )
    }

    @Test
    fun normalPackFromStudyStillOpensTheSameWay() {
        store.addPacks(Profile.BIG, 1)
        val activity = launchPack(PackKind.BASIC)
        activity.findViewById<android.view.View>(R.id.packView).performClick()
        assertEquals(0, store.packs(Profile.BIG))
        assertEquals(3, store.totalCards(Profile.BIG))
    }
}

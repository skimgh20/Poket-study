package com.skimgh20.pocketstudy

import android.content.DialogInterface
import android.os.Looper
import android.view.View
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowToast

/** 메인 화면의 별 상점과 ⚔️ 배틀 탭이 실제로 동작하는지 확인한다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w420dp-h900dp-xxhdpi")
class ShopAndBattleTabTest {

    private lateinit var store: ProfileStore
    private lateinit var activity: MainActivity

    @Before
    fun setUp() {
        store = ProfileStore(ApplicationProvider.getApplicationContext())
        store.reset(Profile.BIG)
        store.reset(Profile.SMALL)
        store.setCurrentProfile(Profile.BIG)
    }

    /** 저장 상태를 먼저 만들고 화면을 띄운다. (별·팩은 화면을 만들 때 읽는다) */
    private fun launch(): MainActivity {
        activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        return activity
    }

    private fun text(id: Int): String = activity.findViewById<TextView>(id).text.toString()

    /** AlertDialog 버튼은 메시지로 처리되므로 로퍼를 한 번 돌려야 눌린다. */
    private fun pressDialogButton(which: Int) {
        val dialog = ShadowAlertDialog.getLatestAlertDialog()
        assertNotNull("확인 창이 떠 있다", dialog)
        dialog!!.getButton(which).performClick()
        shadowOf(Looper.getMainLooper()).idle()
    }

    // ---------------------------------------------------------------- 별 상점

    @Test
    fun packTabShowsShopWithThreeProductsAndMyStars() {
        store.addPoints(Profile.BIG, 100)
        launch()
        activity.findViewById<TextView>(R.id.tabPack).performClick()

        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.screenPack).visibility)
        assertEquals("⭐ 100", text(R.id.shopStarText))
        assertEquals("⭐ 100", text(R.id.pointsChip))
        assertEquals("⭐50 사기", text(R.id.shopBuyBasic))
        assertEquals("⭐120 사기", text(R.id.shopBuyRare))
        assertEquals("⭐250 사기", text(R.id.shopBuyMaster))
        assertEquals("가진 팩 0개", text(R.id.shopOwnedBasic))
        assertEquals("별이 120 미만인 상품은 흐려진다", 0.5f, activity.shopBuy(PackKind.RARE).alpha, 0.01f)
        assertEquals("별이 충분한 상품은 밝다", 1f, activity.shopBuy(PackKind.BASIC).alpha, 0.01f)
    }

    @Test
    fun buyingARarePackTakesStarsAndOpensItRightAway() {
        store.addPoints(Profile.BIG, 200)
        launch()
        activity.findViewById<TextView>(R.id.tabPack).performClick()

        activity.shopBuy(PackKind.RARE).performClick()
        pressDialogButton(DialogInterface.BUTTON_POSITIVE)

        assertEquals("별 200-120", 80, store.points(Profile.BIG))
        assertEquals("레어 팩 1개", 1, store.packs(Profile.BIG, PackKind.RARE))
        assertEquals("⭐ 80", text(R.id.shopStarText))
        assertTrue("샀다는 안내", ShadowToast.getTextOfLatestToast().contains("레어 스페셜 팩"))
        val started = shadowOf(activity).nextStartedActivity
        assertNotNull("산 팩을 바로 뜯는 화면이 열린다", started)
        assertEquals(PackActivity::class.java.name, started.component?.className)
        assertEquals(PackKind.RARE.key, started.getStringExtra(PackActivity.EXTRA_PACK_KIND))
    }

    @Test
    fun buyingWithTooFewStarsSaysHowManyAreMissingAndChangesNothing() {
        store.addPoints(Profile.BIG, 30)
        launch()
        activity.findViewById<TextView>(R.id.tabPack).performClick()

        activity.shopBuy(PackKind.MASTER).performClick()

        assertEquals("별은 그대로", 30, store.points(Profile.BIG))
        assertEquals("팩도 생기지 않는다", 0, store.packs(Profile.BIG, PackKind.MASTER))
        assertNull("구매 확인 창은 뜨지 않는다", ShadowDialog.getLatestDialog())
        val toast = ShadowToast.getTextOfLatestToast()
        assertTrue("모자란 별 수를 알려 준다: $toast", toast.contains("220"))
        assertNull("화면도 넘어가지 않는다", shadowOf(activity).nextStartedActivity)
    }

    @Test
    fun cancellingTheConfirmDialogBuysNothing() {
        store.addPoints(Profile.BIG, 300)
        launch()
        activity.findViewById<TextView>(R.id.tabPack).performClick()

        activity.shopBuy(PackKind.MASTER).performClick()
        assertNotNull("무엇을 살지 확인하는 창이 뜬다", ShadowAlertDialog.getLatestAlertDialog())
        pressDialogButton(DialogInterface.BUTTON_NEGATIVE)

        assertEquals(300, store.points(Profile.BIG))
        assertEquals(0, store.packs(Profile.BIG, PackKind.MASTER))
        assertNull(shadowOf(activity).nextStartedActivity)
    }

    @Test
    fun specialPacksShowTheirOpenButtonsOnlyWhenOwned() {
        store.addPacks(Profile.BIG, 2, PackKind.RARE)
        store.addPacks(Profile.BIG, 1, PackKind.MASTER)
        launch()
        activity.findViewById<TextView>(R.id.tabPack).performClick()

        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.specialPackTitle).visibility)
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.openRarePackButton).visibility)
        assertEquals("💎 레어 스페셜 팩 2개 뜯기", text(R.id.openRarePackButton))
        assertEquals("🌟 초희귀 마스터 팩 1개 뜯기", text(R.id.openMasterPackButton))
        assertEquals("가진 팩 2개", text(R.id.shopOwnedRare))
        assertEquals("특별팩도 헤더 팩 수에 들어간다", "🎁 3", text(R.id.packsChip))

        activity.findViewById<TextView>(R.id.openMasterPackButton).performClick()
        val started = shadowOf(activity).nextStartedActivity
        assertEquals(PackKind.MASTER.key, started.getStringExtra(PackActivity.EXTRA_PACK_KIND))
    }

    @Test
    fun withoutSpecialPacksTheirOpenButtonsAreHidden() {
        launch()
        activity.findViewById<TextView>(R.id.tabPack).performClick()
        assertEquals(View.GONE, activity.findViewById<View>(R.id.openRarePackButton).visibility)
        assertEquals(View.GONE, activity.findViewById<View>(R.id.openMasterPackButton).visibility)
        assertEquals(View.GONE, activity.findViewById<View>(R.id.specialPackTitle).visibility)
    }

    // ---------------------------------------------------------------- 배틀 탭

    @Test
    fun battleTabWithoutCardsAsksToCollectCardsFirst() {
        launch()
        activity.findViewById<TextView>(R.id.tabBattle).performClick()

        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.screenBattle).visibility)
        assertEquals(View.GONE, activity.findViewById<View>(R.id.screenStudy).visibility)
        assertEquals("카드가 없어요", text(R.id.startBattleButton))
        assertFalse(activity.findViewById<View>(R.id.startBattleButton).isEnabled)
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.battleGoPackButton).visibility)
        assertTrue(text(R.id.battleNeedHint).contains("팩을 열어"))

        // 시작 버튼을 눌러도 화면이 넘어가지 않고 카드팩 탭으로 안내한다.
        activity.findViewById<TextView>(R.id.startBattleButton).performClick()
        assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.screenPack).visibility)
        assertNull(shadowOf(activity).nextStartedActivity)
    }

    @Test
    fun battleTabWithCardsStartsTheBattleScreen() {
        val repo = CardRepository(ApplicationProvider.getApplicationContext())
        store.addCard(Profile.BIG, repo.cards.first { it.grade == CardGrade.SR }.id)
        launch()
        activity.findViewById<TextView>(R.id.tabBattle).performClick()

        assertTrue(text(R.id.battleMineText).startsWith("내 카드 1장"))
        assertEquals("⚔️ 배틀 시작", text(R.id.startBattleButton))
        assertTrue(activity.findViewById<View>(R.id.startBattleButton).isEnabled)
        assertEquals(View.GONE, activity.findViewById<View>(R.id.battleGoPackButton).visibility)
        assertTrue("이기면 별 15개를 알려 준다", text(R.id.battleNeedHint).contains("15"))

        activity.findViewById<TextView>(R.id.startBattleButton).performClick()
        val started = shadowOf(activity).nextStartedActivity
        assertNotNull(started)
        assertEquals(BattleActivity::class.java.name, started.component?.className)
        assertEquals(Profile.BIG.key, started.getStringExtra(BattleActivity.EXTRA_PROFILE))
    }

    @Test
    fun battleRecordIsShownPerProfile() {
        store.addBattleResult(Profile.BIG, won = true)
        store.addBattleResult(Profile.BIG, won = true)
        store.addBattleResult(Profile.BIG, won = false)
        launch()
        activity.findViewById<TextView>(R.id.tabBattle).performClick()
        assertEquals("⚔️ 2승 1패 · 최고 연승 2", text(R.id.battleRecordText))

        activity.findViewById<TextView>(R.id.profileSmall).performClick()
        activity.findViewById<TextView>(R.id.tabBattle).performClick()
        assertEquals("⚔️ 0승 0패 · 최고 연승 0", text(R.id.battleRecordText))
    }
}

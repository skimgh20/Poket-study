package com.skimgh20.pocketstudy

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

/** 두 아이 프로필이 완전히 분리 저장되는지 확인한다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProfileStoreTest {

    private lateinit var context: Context
    private lateinit var prefsName: String
    private lateinit var store: ProfileStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        prefsName = "test_prefs_" + UUID.randomUUID()
        store = ProfileStore(context, prefsName)
    }

    @Test
    fun currentProfilePersistsAcrossInstances() {
        assertEquals(Profile.BIG, store.currentProfile())
        assertEquals(Profile.BIG, Profile.fromKey(null))
        store.setCurrentProfile(Profile.SMALL)
        assertEquals(Profile.SMALL, store.currentProfile())
        assertEquals(Profile.SMALL, ProfileStore(context, prefsName).currentProfile())
    }

    @Test
    fun pointsAreStoredPerProfile() {
        store.addPoints(Profile.BIG, 30)
        store.addPoints(Profile.SMALL, 5)
        assertEquals(30, store.points(Profile.BIG))
        assertEquals(5, store.points(Profile.SMALL))

        store.addPoints(Profile.BIG, 10)
        assertEquals(40, store.points(Profile.BIG))
        assertEquals(5, store.points(Profile.SMALL))
    }

    @Test
    fun packsAreStoredPerProfileAndConsumedOneAtATime() {
        assertEquals(0, store.packs(Profile.BIG))
        store.addPacks(Profile.BIG, 2)
        assertEquals(2, store.packs(Profile.BIG))
        assertEquals(0, store.packs(Profile.SMALL))

        assertTrue(store.takePack(Profile.BIG))
        assertEquals(1, store.packs(Profile.BIG))
        assertTrue(store.takePack(Profile.BIG))
        assertEquals(0, store.packs(Profile.BIG))
        assertFalse("팩이 없으면 소모되지 않는다", store.takePack(Profile.BIG))
        assertEquals(0, store.packs(Profile.BIG))
    }

    @Test
    fun collectionCountsDuplicatesAndStaysSeparate() {
        val first = store.addCard(Profile.BIG, "sv3pt5-25")
        val second = store.addCard(Profile.BIG, "sv3pt5-25")
        assertEquals(1, first)
        assertEquals(2, second)
        assertEquals(2, store.ownedCount(Profile.BIG, "sv3pt5-25"))
        assertEquals(0, store.ownedCount(Profile.SMALL, "sv3pt5-25"))

        store.addCards(Profile.SMALL, listOf("sv3pt5-25", "sv3pt5-25", "sv3pt5-151"))
        assertEquals(2, store.ownedCount(Profile.SMALL, "sv3pt5-25"))
        assertEquals(1, store.ownedCount(Profile.SMALL, "sv3pt5-151"))

        assertEquals("큰아이는 1종", 1, store.distinctOwned(Profile.BIG))
        assertEquals("작은아이는 2종", 2, store.distinctOwned(Profile.SMALL))
        assertEquals("큰아이는 중복 포함 2장", 2, store.totalCards(Profile.BIG))
        assertEquals("작은아이는 중복 포함 3장", 3, store.totalCards(Profile.SMALL))
    }

    @Test
    fun collectionGradeCountsUseRepository() {
        val repo = CardRepository(context)
        val top = repo.byGrade(CardGrade.SSR).first()
        val common = repo.byGrade(CardGrade.C).first()
        store.addCards(Profile.BIG, listOf(top.id, common.id, common.id))
        assertEquals(1, store.distinctOwned(Profile.BIG, CardGrade.SSR, repo))
        assertEquals(1, store.distinctOwned(Profile.BIG, CardGrade.C, repo))
        assertEquals(0, store.distinctOwned(Profile.BIG, CardGrade.UR, repo))
    }

    @Test
    fun studyHistoryIsPerProfile() {
        store.addStudyResult(Profile.BIG, 5, 4)
        store.addStudyResult(Profile.BIG, 5, 5)
        store.addStudyResult(Profile.SMALL, 5, 2)
        assertEquals(10, store.answered(Profile.BIG))
        assertEquals(9, store.correct(Profile.BIG))
        assertEquals(5, store.answered(Profile.SMALL))
        assertEquals(2, store.correct(Profile.SMALL))
    }

    @Test
    fun resetOnlyClearsOneProfile() {
        store.addPoints(Profile.BIG, 100)
        store.addPacks(Profile.BIG, 3)
        store.addCard(Profile.BIG, "x")
        store.addPoints(Profile.SMALL, 50)
        store.reset(Profile.BIG)
        assertEquals(0, store.points(Profile.BIG))
        assertEquals(0, store.packs(Profile.BIG))
        assertEquals(0, store.distinctOwned(Profile.BIG))
        assertEquals("다른 프로필은 그대로", 50, store.points(Profile.SMALL))
    }
}

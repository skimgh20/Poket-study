package com.skimgh20.pocketstudy

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject

/** 두 아이 프로필. 저장은 SharedPreferences 안에서 접두어로 완전히 분리한다. */
enum class Profile(val key: String, val label: String, val shortLabel: String, val emoji: String) {
    BIG("big", "큰아이 · 초등", "큰아이", "🧒"),
    SMALL("small", "작은아이 · 유아", "작은아이", "🐣");

    companion object {
        fun fromKey(key: String?): Profile = values().firstOrNull { it.key == key } ?: BIG
    }
}

/**
 * 프로필별 진도 저장소.
 * - 포인트 / 팩 / 도감(카드별 중복 장수) / 푼 문제 수가 프로필마다 따로 저장된다.
 */
class ProfileStore(
    context: Context,
    prefsName: String = PREFS_NAME
) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
    private val lock = Any()

    fun currentProfile(): Profile = Profile.fromKey(prefs.getString(KEY_CURRENT, null))

    fun setCurrentProfile(profile: Profile) {
        prefs.edit().putString(KEY_CURRENT, profile.key).apply()
    }

    // ---------- 포인트 ----------
    fun points(profile: Profile): Int = prefs.getInt(key(profile, "points"), 0)

    fun addPoints(profile: Profile, amount: Int): Int = synchronized(lock) {
        val next = (points(profile) + amount).coerceAtLeast(0)
        prefs.edit().putInt(key(profile, "points"), next).apply()
        next
    }

    /**
     * 별을 쓴다. 별이 모자라면 하나도 깎지 않고 false 를 돌려준다.
     * (상점에서 확인 없이 별만 사라지는 일이 없도록 한 번에 처리한다.)
     */
    fun spendPoints(profile: Profile, amount: Int): Boolean = synchronized(lock) {
        if (amount <= 0) return true
        val current = points(profile)
        if (current < amount) return false
        prefs.edit().putInt(key(profile, "points"), current - amount).apply()
        true
    }

    // ---------- 카드팩 ----------
    /** 일반 팩 개수 (공부를 마치면 받는 팩) */
    fun packs(profile: Profile): Int = packs(profile, PackKind.BASIC)

    fun packs(profile: Profile, kind: PackKind): Int =
        prefs.getInt(key(profile, "packs" + kind.storeSuffix), 0)

    fun addPacks(profile: Profile, amount: Int): Int = addPacks(profile, amount, PackKind.BASIC)

    fun addPacks(profile: Profile, amount: Int, kind: PackKind): Int = synchronized(lock) {
        val next = (packs(profile, kind) + amount).coerceAtLeast(0)
        prefs.edit().putInt(key(profile, "packs" + kind.storeSuffix), next).apply()
        next
    }

    /** 팩 1개를 소모한다. 팩이 없으면 false. */
    fun takePack(profile: Profile): Boolean = takePack(profile, PackKind.BASIC)

    fun takePack(profile: Profile, kind: PackKind): Boolean = synchronized(lock) {
        val current = packs(profile, kind)
        if (current <= 0) return false
        prefs.edit().putInt(key(profile, "packs" + kind.storeSuffix), current - 1).apply()
        true
    }

    /** 상점에서 산 팩까지 합친 전체 보유 팩 */
    fun totalPacks(profile: Profile): Int = PackKind.values().sumOf { packs(profile, it) }

    // ---------- 도감 ----------
    /** cardId -> 보유 장수 */
    fun collection(profile: Profile): Map<String, Int> = synchronized(lock) {
        val raw = prefs.getString(key(profile, "collection"), null) ?: return emptyMap()
        val map = LinkedHashMap<String, Int>()
        runCatching {
            val o = JSONObject(raw)
            val it = o.keys()
            while (it.hasNext()) {
                val k = it.next()
                val v = o.optInt(k, 0)
                if (v > 0) map[k] = v
            }
        }
        map
    }

    fun ownedCount(profile: Profile, cardId: String): Int = collection(profile)[cardId] ?: 0

    /** 카드를 1장 추가하고, 추가 후 그 카드의 보유 장수를 돌려준다. */
    fun addCard(profile: Profile, cardId: String): Int = synchronized(lock) {
        val map = LinkedHashMap(collection(profile))
        val next = (map[cardId] ?: 0) + 1
        map[cardId] = next
        save(profile, map)
        next
    }

    fun addCards(profile: Profile, cardIds: List<String>): Map<String, Int> = synchronized(lock) {
        val map = LinkedHashMap(collection(profile))
        val result = LinkedHashMap<String, Int>()
        for (id in cardIds) {
            val next = (map[id] ?: 0) + 1
            map[id] = next
            result[id] = next
        }
        save(profile, map)
        result
    }

    /** 서로 다른 카드를 몇 종류 모았는지 */
    fun distinctOwned(profile: Profile): Int = collection(profile).count { it.value > 0 }

    /** 중복까지 포함한 전체 장수 */
    fun totalCards(profile: Profile): Int = collection(profile).values.sum()

    fun distinctOwned(profile: Profile, grade: CardGrade, cards: CardRepository): Int {
        val owned = collection(profile)
        return cards.byGrade(grade).count { (owned[it.id] ?: 0) > 0 }
    }

    private fun save(profile: Profile, map: Map<String, Int>) {
        val o = JSONObject()
        for ((k, v) in map) if (v > 0) o.put(k, v)
        prefs.edit().putString(key(profile, "collection"), o.toString()).apply()
    }

    // ---------- 학습 기록 ----------
    fun answered(profile: Profile): Int = prefs.getInt(key(profile, "answered"), 0)

    fun correct(profile: Profile): Int = prefs.getInt(key(profile, "correct"), 0)

    fun addStudyResult(profile: Profile, answered: Int, correct: Int) = synchronized(lock) {
        prefs.edit()
            .putInt(key(profile, "answered"), answered(profile) + answered)
            .putInt(key(profile, "correct"), correct(profile) + correct)
            .apply()
    }

    fun openedPacks(profile: Profile): Int = prefs.getInt(key(profile, "opened"), 0)

    fun addOpenedPacks(profile: Profile, amount: Int) = synchronized(lock) {
        prefs.edit().putInt(key(profile, "opened"), openedPacks(profile) + amount).apply()
    }

    // ---------- 카드 배틀 기록 ----------
    fun battleWins(profile: Profile): Int = prefs.getInt(key(profile, "battleWins"), 0)

    fun battleLosses(profile: Profile): Int = prefs.getInt(key(profile, "battleLosses"), 0)

    /** 지금 연승 (지면 0으로 돌아간다) */
    fun battleStreak(profile: Profile): Int = prefs.getInt(key(profile, "battleStreak"), 0)

    fun battleBestStreak(profile: Profile): Int = prefs.getInt(key(profile, "battleBestStreak"), 0)

    /** 배틀 한 판의 결과를 기록한다. 이기면 연승이 늘고, 지면 연승이 0이 된다. */
    fun addBattleResult(profile: Profile, won: Boolean) = synchronized(lock) {
        val wins = battleWins(profile) + if (won) 1 else 0
        val losses = battleLosses(profile) + if (won) 0 else 1
        val streak = if (won) battleStreak(profile) + 1 else 0
        val best = maxOf(battleBestStreak(profile), streak)
        prefs.edit()
            .putInt(key(profile, "battleWins"), wins)
            .putInt(key(profile, "battleLosses"), losses)
            .putInt(key(profile, "battleStreak"), streak)
            .putInt(key(profile, "battleBestStreak"), best)
            .apply()
    }

    /** 테스트·초기화용 */
    fun reset(profile: Profile) = synchronized(lock) {
        prefs.edit()
            .remove(key(profile, "points"))
            .remove(key(profile, "packs"))
            .remove(key(profile, "collection"))
            .remove(key(profile, "answered"))
            .remove(key(profile, "correct"))
            .remove(key(profile, "opened"))
            .remove(key(profile, "packs_rare"))
            .remove(key(profile, "packs_master"))
            .remove(key(profile, "battleWins"))
            .remove(key(profile, "battleLosses"))
            .remove(key(profile, "battleStreak"))
            .remove(key(profile, "battleBestStreak"))
            .apply()
    }

    private fun key(profile: Profile, name: String) = "${profile.key}.$name"

    companion object {
        const val PREFS_NAME = "pocket_study_prefs"
        private const val KEY_CURRENT = "current_profile"
    }
}

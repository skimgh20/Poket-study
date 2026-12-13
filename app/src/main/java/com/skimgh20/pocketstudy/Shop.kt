package com.skimgh20.pocketstudy

/**
 * 별 상점에서 파는 카드팩 종류.
 *
 * - 일반 팩: 공부를 마치면 받는 팩과 같은 팩. 마지막 1장은 R 이상.
 * - 레어 스페셜 팩: 3장 중 RR 이상이 1장 확정.
 * - 초희귀 마스터 팩: 3장 중 SR 이상이 1장 확정.
 *
 * 팩 개수는 종류별로 따로 저장한다. [storeSuffix] 가 저장 키 뒤에 붙는다.
 * (일반 팩은 v1.4.0 까지 쓰던 "packs" 키를 그대로 써서 기존 보유 팩이 유지된다.)
 */
enum class PackKind(
    val key: String,
    val label: String,
    val emoji: String,
    val blurb: String,
    val price: Int,
    val guaranteed: CardGrade,
    val storeSuffix: String
) {
    BASIC("basic", "일반 팩", "🎁", "카드 3장 · 마지막 1장 R 이상", 50, CardGrade.R, ""),
    RARE("rare", "레어 스페셜 팩", "💎", "카드 3장 · RR 이상 1장 확정", 120, CardGrade.RR, "_rare"),
    MASTER("master", "초희귀 마스터 팩", "🌟", "카드 3장 · SR 이상 1장 확정!", 250, CardGrade.SR, "_master");

    /** "RR 이상" 처럼 보장 등급을 짧게 */
    val guaranteedLabel: String get() = "${guaranteed.code} 이상"

    companion object {
        fun fromKey(key: String?): PackKind = values().firstOrNull { it.key == key } ?: BASIC

        /** 상점에 진열되는 순서 (싼 것 → 비싼 것) */
        val shopOrder: List<PackKind> = listOf(BASIC, RARE, MASTER)
    }
}

/** 상점 구매 결과 */
sealed class ShopResult {
    data class Bought(val kind: PackKind, val starsLeft: Int, val owned: Int) : ShopResult()
    data class NotEnough(val kind: PackKind, val stars: Int, val short: Int) : ShopResult()
}

/**
 * 별 상점 규칙 — 별이 충분할 때만 별을 깎고 팩을 하나 넣는다.
 * 별이 모자라면 아무것도 바꾸지 않고 모자란 별 수를 알려 준다.
 */
object Shop {

    fun buy(store: ProfileStore, profile: Profile, kind: PackKind): ShopResult {
        val stars = store.points(profile)
        if (stars < kind.price) return ShopResult.NotEnough(kind, stars, kind.price - stars)
        if (!store.spendPoints(profile, kind.price)) {
            val left = store.points(profile)
            return ShopResult.NotEnough(kind, left, (kind.price - left).coerceAtLeast(1))
        }
        val owned = store.addPacks(profile, 1, kind)
        return ShopResult.Bought(kind, store.points(profile), owned)
    }

    /** 별이 모자랄 때 보여 줄 안내 */
    fun shortMessage(result: ShopResult.NotEnough): String =
        "${result.kind.emoji} ${result.kind.label}은(는) ⭐${result.kind.price}이 필요해요. " +
            "지금 ⭐${result.stars}이라 별이 ${result.short}개 모자라요!"

    fun boughtMessage(result: ShopResult.Bought): String =
        "${result.kind.emoji} ${result.kind.label}을(를) 샀어요! ⭐${result.starsLeft} 남았어요"
}

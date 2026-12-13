package com.skimgh20.pocketstudy

import kotlin.random.Random

/**
 * 카드팩 개봉 규칙.
 *
 * 팩 하나에 카드 3장. 실제 카드팩을 뜯는 느낌이 나도록
 * - 앞 1~2장은 주로 C / U, 가끔 R~ (낮은 확률로 AR)
 * - 마지막 3번째 장은 반드시 R 이상, 일정 확률로 RR / AR / SR / SAR / UR / SSR 이 터진다.
 */
class PackOpener(private val random: Random = Random.Default) {

    /**
     * 팩 하나를 연다. [kind] 에 따라 마지막 자리의 최소 등급이 달라진다.
     * (일반 R 이상 · 레어 RR 이상 · 마스터 SR 이상)
     */
    fun open(
        pool: List<PokemonCard>,
        kind: PackKind = PackKind.BASIC,
        cardsPerPack: Int = CARDS_PER_PACK
    ): List<PackCard> {
        if (pool.isEmpty()) return emptyList()
        val byGrade = pool.groupBy { it.grade }
        val result = ArrayList<PackCard>(cardsPerPack)
        for (i in 0 until cardsPerPack) {
            val boosted = i == cardsPerPack - 1
            val grade = rollGrade(boosted, kind.guaranteed)
            val candidates = candidatesFor(grade, byGrade, pool)
            val card = candidates[random.nextInt(candidates.size)]
            result.add(PackCard(card, isNew = false, newCount = 0))
        }
        return result
    }

    /** 뽑으려던 등급 카드가 풀에 없으면, 가장 가까운 아래 등급으로 내려간다. */
    private fun candidatesFor(
        grade: CardGrade,
        byGrade: Map<CardGrade, List<PokemonCard>>,
        pool: List<PokemonCard>
    ): List<PokemonCard> {
        byGrade[grade]?.takeIf { it.isNotEmpty() }?.let { return it }
        CardGrade.values()
            .filter { it.rank < grade.rank }
            .sortedByDescending { it.rank }
            .forEach { g -> byGrade[g]?.takeIf { it.isNotEmpty() }?.let { return it } }
        return pool
    }

    /** 마지막 자리(boosted)는 [guaranteed] 이상이 보장된다. */
    fun rollGrade(boosted: Boolean, guaranteed: CardGrade = CardGrade.R): CardGrade {
        val table = if (boosted) boostedTable(guaranteed) else REGULAR_WEIGHTS
        val total = table.sumOf { it.second }
        if (total <= 0) return guaranteed
        var roll = random.nextInt(total)
        for ((grade, weight) in table) {
            if (roll < weight) return grade
            roll -= weight
        }
        return table.last().first
    }

    /** 보장 등급보다 낮은 칸을 빼고 확률을 다시 나눈 표 */
    fun boostedTable(guaranteed: CardGrade): List<Pair<CardGrade, Int>> {
        val filtered = BOOSTED_WEIGHTS.filter { it.first.rank >= guaranteed.rank }
        return filtered.ifEmpty { BOOSTED_WEIGHTS }
    }

    companion object {
        const val CARDS_PER_PACK = 3

        /** 일반 자리(1~2번째): C·U 위주, 가끔 R 이상 */
        val REGULAR_WEIGHTS: List<Pair<CardGrade, Int>> = listOf(
            CardGrade.C to 620,
            CardGrade.U to 300,
            CardGrade.R to 60,
            CardGrade.RR to 15,
            CardGrade.AR to 5
        )

        /** 마지막 자리: 최소 R 보장 + 고등급 확률 */
        val BOOSTED_WEIGHTS: List<Pair<CardGrade, Int>> = listOf(
            CardGrade.R to 550,
            CardGrade.RR to 200,
            CardGrade.AR to 100,
            CardGrade.SR to 80,
            CardGrade.SAR to 30,
            CardGrade.UR to 15,
            CardGrade.S to 20,
            CardGrade.SSR to 5
        )
    }
}

/** 개봉 결과 한 장 (도감 반영 후 새 카드 여부/장수를 채운다) */
data class PackCard(val card: PokemonCard, val isNew: Boolean, val newCount: Int)

package com.skimgh20.pocketstudy

import android.content.Context
import org.json.JSONArray

/**
 * 카드 등급 — 실제 한국/일본 포켓몬 카드 게임의 레어도 표기(C·U·R·RR·AR·SR·SAR·UR·S·SSR)를 따른다.
 *
 * assets/pokemon_cards.json 의 원본 `rarity` 문자열을 [fromRarity] 로 옮겨 등급을 정한다.
 * 카드 `id` 는 절대 바꾸지 않으므로 이미 모은 도감(SharedPreferences 의 카드 id)은 그대로 유지된다.
 */
enum class CardGrade(
    val code: String,   // 카드에 찍히는 등급 배지
    val label: String,  // 한글 등급 이름
    val rank: Int,      // 높을수록 희귀 (팩 연출·정렬·요약에 사용)
    val accent: Int     // 배지·테두리·글로우 색
) {
    C("C", "커먼", 0, 0xFF9AA6C8.toInt()),
    U("U", "언커먼", 1, 0xFF7ED957.toInt()),
    R("R", "레어", 2, 0xFF4EA8FF.toInt()),
    RR("RR", "더블 레어", 3, 0xFFA97BFF.toInt()),
    AR("AR", "아트 레어", 4, 0xFF35E0D0.toInt()),
    SR("SR", "슈퍼 레어", 5, 0xFFFF7AC6.toInt()),
    SAR("SAR", "스페셜 아트 레어", 6, 0xFFFF9F45.toInt()),
    UR("UR", "울트라 레어", 7, 0xFFFFD75E.toInt()),
    S("S", "이로치 레어", 8, 0xFFBFE9FF.toInt()),
    SSR("SSR", "이로치 울트라 레어", 9, 0xFFFF4D6D.toInt());

    /** 이로치 계열인지 (배지에 반짝임을 붙인다) */
    val shiny: Boolean get() = this == S || this == SSR

    companion object {
        /** 원본 rarity 문자열 → 앱 등급. 모르는 값은 C 로 둔다. */
        fun fromRarity(rarity: String?): CardGrade {
            val raw = rarity.orEmpty().trim()
            // 한국판 카드 아래쪽에 찍히는 등급 코드(C·U·R·RR·AR·SR·SAR·UR·S·SSR)
            when (raw.uppercase()) {
                "C" -> return C
                "U" -> return U
                "R" -> return R
                "RR" -> return RR
                "AR" -> return AR
                "SR" -> return SR
                "SAR" -> return SAR
                "UR" -> return UR
                "S" -> return S
                "SSR" -> return SSR
            }
            // 영문 카드 데이터의 표기(예전 데이터 호환)
            val r = raw.lowercase()
            return when {
                r.contains("special illustration") -> SAR
                r.contains("illustration") -> AR
                r.contains("trainer gallery") -> AR
                r.contains("shiny ultra") -> SSR
                r.contains("shiny") -> S
                r.contains("hyper") -> UR
                r.contains("rare ultra") -> SR
                r.contains("ultra") -> SR
                r.contains("vmax") || r.contains("vstar") -> SR
                r == "rare holo v" || r.endsWith(" v") -> RR
                r.contains("double") -> RR
                r.contains("amazing") -> R
                r.contains("holo") -> R
                r == "rare" -> R
                r == "uncommon" -> U
                else -> C
            }
        }

        /** 도감 필터 순서(낮은 등급 → 높은 등급) */
        val byRank: List<CardGrade> = values().sortedBy { it.rank }
    }
}

/** 앱에 내장된 실제 포켓몬 카드 1장 */
data class PokemonCard(
    val id: String,
    val name: String,
    val nameKo: String,
    val number: String,
    val setId: String,
    val rarity: String,
    val grade: CardGrade,
    val types: List<String>,
    val imageSmall: String,
    val imageLarge: String,
    val setName: String = ""
) {
    val displayName: String get() = nameKo
    val subName: String get() = if (name == nameKo) name else "$name · $nameKo"

    /** 어느 세트·몇 번 카드인지 (한국판 카드 상세에 보여 준다) */
    fun whereFrom(): String =
        listOf(setName, number).filter { it.isNotBlank() }.joinToString(" · ")
}

/** assets/pokemon_cards.json 을 읽어 카드 목록을 제공한다. */
class CardRepository(private val context: Context) {

    val cards: List<PokemonCard> by lazy { parse(context.assets.open(ASSET).bufferedReader().use { it.readText() }) }

    fun byId(id: String): PokemonCard? = cards.firstOrNull { it.id == id }

    fun byGrade(grade: CardGrade): List<PokemonCard> = cards.filter { it.grade == grade }

    fun fromGrade(grade: CardGrade, includeHigher: Boolean = false): List<PokemonCard> =
        if (includeHigher) cards.filter { it.grade.rank >= grade.rank } else byGrade(grade)

    fun countByGrade(grade: CardGrade): Int = cards.count { it.grade == grade }

    companion object {
        const val ASSET = "pokemon_cards.json"

        fun parse(json: String): List<PokemonCard> {
            val arr = JSONArray(json)
            val list = ArrayList<PokemonCard>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val typesArr = o.optJSONArray("types")
                val types = ArrayList<String>()
                if (typesArr != null) {
                    for (j in 0 until typesArr.length()) types.add(typesArr.getString(j))
                }
                val rarity = o.optString("rarity", "Common")
                list.add(
                    PokemonCard(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        nameKo = o.optString("nameKo", o.getString("name")),
                        number = o.optString("number", ""),
                        setId = o.optString("setId", ""),
                        rarity = rarity,
                        grade = CardGrade.fromRarity(rarity),
                        types = types,
                        imageSmall = o.getString("imageSmall"),
                        imageLarge = o.getString("imageLarge"),
                        setName = o.optString("setName", "")
                    )
                )
            }
            return list
        }
    }
}

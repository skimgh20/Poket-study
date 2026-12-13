#!/usr/bin/env python3
"""Pick 96 real Pokemon TCG cards whose images.pokemontcg.io URLs all return 200,
and write them into app/src/main/assets/pokemon_cards.json.

Source: PokemonTCG/pokemon-tcg-data (github raw) -- card name / rarity / image URLs.
"""
import json, glob, os, random, urllib.request
from collections import Counter, defaultdict
from concurrent.futures import ThreadPoolExecutor

HERE = os.path.dirname(os.path.abspath(__file__))
DATA = os.path.join(HERE, 'data')
OUT = os.path.join(HERE, '..', 'app/src/main/assets/pokemon_cards.json')

ULTRA = ['Special Illustration Rare', 'Hyper Rare', 'Rare Secret', 'Rare Rainbow',
         'Ultra Rare', 'Rare Ultra', 'Shiny Ultra Rare', 'Illustration Rare',
         'Trainer Gallery Rare Holo']
RARE = ['Rare Holo VMAX', 'Rare Holo VSTAR', 'Rare Holo V', 'Double Rare',
        'Amazing Rare', 'Rare Holo', 'Rare', 'Shiny Rare']
COMMON = ['Common', 'Uncommon']

# 한국어 이름 (카드 데이터의 영문 이름 기준; ' ex' / ' V' 등 접미어는 떼고 찾는다)
KO = {
    'Bulbasaur': '이상해씨', 'Ivysaur': '이상해풀', 'Venusaur': '이상해꽃',
    'Charmander': '파이리', 'Charmeleon': '리자드', 'Charizard': '리자몽',
    'Squirtle': '꼬부기', 'Wartortle': '어니부기', 'Blastoise': '거북왕',
    'Pikachu': '피카츄', 'Raichu': '라이츄', 'Eevee': '이브이',
    'Vaporeon': '샤미드', 'Jolteon': '쥬피썬더', 'Flareon': '부스터',
    'Espeon': '에브이', 'Umbreon': '블래키', 'Leafeon': '리피아',
    'Glaceon': '글레이시아', 'Sylveon': '님피아',
    'Mewtwo': '뮤츠', 'Mew': '뮤', 'Gengar': '팬텀', 'Haunter': '고우스트',
    'Gastly': '고오스', 'Lucario': '루카리오', 'Riolu': '리오르',
    'Snorlax': '잠만보', 'Psyduck': '고라파덕', 'Jigglypuff': '푸린',
    'Meowth': '나옹', 'Slowpoke': '야돈', 'Slowbro': '야도란',
    'Magikarp': '잉어킹', 'Gyarados': '갸라도스', 'Dragonite': '망나뇽',
    'Dratini': '미뇽', 'Dragonair': '신뇽', 'Lapras': '라프라스',
    'Growlithe': '가디', 'Arcanine': '윈디', 'Pidgey': '구구', 'Rattata': '꼬렛',
    'Oddish': '뚜벅쵸', 'Gloom': '냄새꼬', 'Vileplume': '라플레시아',
    'Poliwag': '발챙이', 'Poliwhirl': '슈륙챙이', 'Poliwrath': '강챙이',
    'Diglett': '디그다', 'Abra': '캐이시', 'Kadabra': '윤겔라', 'Alakazam': '후딘',
    'Machop': '알통몬', 'Machoke': '근육몬', 'Machamp': '괴력몬',
    'Geodude': '꼬마돌', 'Graveler': '데구리', 'Golem': '딱구리',
    'Onix': '롱스톤', 'Cubone': '탕구리', 'Marowak': '텅구리', 'Ditto': '메타몽',
    'Nidoking': '니드킹', 'Nidoqueen': '니드퀸', 'Nidorino': '니드리노',
    'Nidorina': '니드리나', 'Nidoran♂': '니드런♂', 'Nidoran♀': '니드런♀',
    'Clefairy': '삐삐', 'Clefable': '픽시', 'Vulpix': '식스테일',
    'Ninetales': '나인테일', 'Zubat': '주뱃', 'Golbat': '골뱃', 'Paras': '파라스',
    'Venonat': '콘팡', 'Bellsprout': '모다피', 'Weepinbell': '우츠동',
    'Victreebel': '우츠보트', 'Tentacool': '왕눈해', 'Ponyta': '포니타',
    'Rapidash': '날쌩마', 'Slowbro': '야도란', 'Magnemite': '코일',
    'Magneton': '레어코일', 'Doduo': '두두', 'Seel': '쥬쥬', 'Dewgong': '쥬레곤',
    'Grimer': '질퍽이', 'Muk': '질뻐기', 'Shellder': '셸더', 'Cloyster': '파르셀',
    'Krabby': '크랩', 'Kingler': '킹크랩', 'Voltorb': '찌리리공',
    'Electrode': '붐볼', 'Exeggcute': '아라리', 'Exeggutor': '나시',
    'Hitmonlee': '시라소몬', 'Hitmonchan': '홍수몬', 'Chansey': '럭키',
    'Tangela': '덩쿠리', 'Kangaskhan': '캥카', 'Horsea': '쏘드라',
    'Seadra': '시드라', 'Goldeen': '콘치', 'Seaking': '왕콘치',
    'Staryu': '별가사리', 'Starmie': '아쿠스타', 'Mr. Mime': '마임맨',
    'Scyther': '스라크', 'Jynx': '루주라', 'Electabuzz': '에레브',
    'Magmar': '마그마', 'Pinsir': '쁘사이저', 'Tauros': '켄타로스',
    'Omanyte': '암나이트', 'Omastar': '암스타', 'Kabuto': '투구',
    'Kabutops': '투구푸스', 'Aerodactyl': '프테라', 'Articuno': '프리져',
    'Zapdos': '썬더', 'Moltres': '파이어', 'Lickitung': '내루미',
    'Wigglytuff': '푸크린', 'Weezing': '또도가스', 'Rhydon': '코뿌리',
    'Porygon': '폴리곤', 'Farfetchd': '파오리', 'Spearow': '깨비참',
    'Fearow': '깨비드릴조', 'Ekans': '아보', 'Arbok': '아보크',
    'Sandshrew': '모래두지', 'Sandslash': '고지', 'Jigglypuff ': '푸린',
    'Sprigatito': '나오하', 'Floragato': '나로테', 'Meowscarada': '마스카나',
    'Fuecoco': '뜨아거', 'Crocalor': '악뜨거', 'Skeledirge': '라우드본',
    'Quaxly': '꾸왁스', 'Quaxwell': '아꾸왁', 'Quaquaval': '웨이니발',
    'Pawmi': '빠모', 'Pawmo': '빠모트', 'Pawmot': '빠르모트',
    'Lechonk': '꿀꺽몬', 'Tinkatink': '데스프링', 'Tinkatuff': '데스틴',
    'Tinkaton': '데스판', 'Gardevoir': '가디안', 'Ralts': '랄토스',
    'Kirlia': '킬리아', 'Greninja': '개굴닌자', 'Froakie': '개구마르',
    'Dragapult': '드래펄트', 'Dreepy': '드라꼬', 'Drakloak': '드래런치',
    'Tyranitar': '마기라스', 'Metagross': '메타그로스', 'Rayquaza': '레쿠쟈',
    'Garchomp': '한카리아스', 'Zoroark': '조로아크', 'Hydreigon': '삼삼드래',
    'Chandelure': '샹델라', 'Lugia': '루기아', 'Ho-Oh': '칠색조',
    'Celebi': '세레비', 'Entei': '앤테이', 'Suicune': '스이쿤', 'Raikou': '라이코',
    'Hisuian Voltorb': '히스이 찌리리공', 'Hisuian Zoroark': '히스이 조로아크',
    'Latias': '라티아스', 'Latios': '라티오스', 'Milotic': '밀로틱',
    'Feebas': '빈티나', 'Absol': '앱솔', 'Aggron': '보스로라',
    'Armarouge': '카디나르마', 'Ceruledge': '파라블레이즈',
    'Iron Valiant': '무쇠발톱', 'Roaring Moon': '고동치는달',
    'Miraidon': '미라이돈', 'Koraidon': '코라이돈',
    'Chien-Pao': '파오젠', 'Chi-Yu': '위유이', 'Wo-Chien': '총지엽',
    'Ting-Lu': '딩루', 'Maushold': '파밀리쥐', 'Clodsire': '토오',
    'Cetitan': '우르가', 'Baxcalibur': '드래곤스톰', 'Frigibax': '드라고',
    'Arctibax': '드래곤바', 'Annihilape': '저승갓숭', 'Primeape': '성원숭',
    'Mankey': '망키', 'Palafin': '돌핀맨', 'Finizen': '돌핀맨',
    'Bombirdier': '떨구새', 'Squawkabilly': '시리얼', 'Flamigo': '꼬이밍고',
    'Grafaiai': '아마조네스', 'Capsakid': '캡싸이', 'Scovillain': '스코빌런',
    'Nacli': '베베솔트', 'Naclstack': '스태솔트', 'Garganacl': '콜로솔트',
    'Glimmet': '초롱순', 'Glimmora': '킬라플로르', 'Toedscool': '들이깨비',
    'Toedscruel': '킬라플로르', 'Klawf': '절벼게', 'Fidough': '쫀도기',
    'Dachsbun': '바우첼', 'Smoliv': '올리뇨', 'Dolliv': '올리브르',
    'Arboliva': '올리브녹', 'Nacli ': '베베솔트', 'Tandemaus': '두짝코',
    'Charcadet': '카르본', 'Azurill': '루리리', 'Marill': '마릴',
    'Azumarill': '마릴리', 'Hoppip': '통통코', 'Skiploom': '두코',
    'Jumpluff': '솜솜코', 'Pineco': '피콘', 'Forretress': '쏘콘',
    'Weedle': '뿔충이', 'Kakuna': '딱충이', 'Beedrill': '독침붕',
    'Caterpie': '캐터피', 'Metapod': '단데기', 'Butterfree': '버터플',
    'Blitzle': '줄뮤마', 'Zebstrika': '제브라이카', 'Wooloo': '우르',
    'Dubwool': '배우르', 'Mareep': '메리프', 'Flaaffy': '보송송',
    'Ampharos': '전룡', 'Volbeat': '볼비트', 'Illumise': '네오비트',
    'Hatenna': '몸지브림', 'Hattrem': '손지브림', 'Hatterene': '브리무음',
    'Impidimp': '메롱꿍', 'Morgrem': '쏘겨모', 'Grimmsnarl': '오롱털',
    'Snubbull': '블루', 'Granbull': '그랑블루', 'Swirlix': '나룸퍼프',
    'Slurpuff': '나루림', 'Spritzee': '슈쁘', 'Aromatisse': '프레프티르',
    'Dedenne': '데덴네', 'Morpeko': '모르페코', 'Eiscue': '빙큐보',
    'Stonjourner': '돌헨진', 'Morpeko ': '모르페코', 'Indeedee': '에써르',
    'Pincurchin': '찌로꼬치', 'Falinks': '대여르', 'Copperajah': '대왕끼리동',
    'Cufant': '끼리동', 'Rookidee': '파라꼬', 'Corvisquire': '파크로우',
    'Corviknight': '아머까오', 'Skwovet': '탐리스', 'Greedent': '요씽리스',
    'Nickit': '훔처우', 'Thievul': '폭슬라이', 'Gossifleur': '꼬모카',
    'Eldegoss': '백솜모카', 'Chewtle': '깨물부기', 'Drednaw': '갈가부기',
    'Rolycoly': '탄동', 'Carkol': '탄차곤', 'Coalossal': '석탄산',
    'Applin': '사과동', 'Flapple': '애프룡', 'Appletun': '단지래플',
    'Silicobra': '모래뱀', 'Sandaconda': '사다이사', 'Cramorant': '윈디',
}

# 접미어( ex, V, VMAX ...)를 떼고 포켓몬 본 이름으로 비교
SUFFIXES = (' ex', ' VMAX', ' VSTAR', ' V-UNION', ' V', ' δ', ' ★', ' δ★')


def base_name(n):
    out = n.strip()
    changed = True
    while changed:
        changed = False
        for s in SUFFIXES:
            if out.endswith(s):
                out = out[: -len(s)].strip()
                changed = True
    return out


POPULAR = ['Pikachu', 'Charizard', 'Bulbasaur', 'Squirtle', 'Eevee', 'Mewtwo',
           'Lucario', 'Gengar', 'Mew', 'Charmander', 'Blastoise', 'Venusaur',
           'Snorlax', 'Psyduck', 'Jigglypuff', 'Meowth', 'Slowpoke', 'Magikarp',
           'Gyarados', 'Dragonite', 'Lapras', 'Gardevoir', 'Umbreon', 'Sylveon',
           'Greninja', 'Dragapult', 'Raichu', 'Alakazam', 'Machamp', 'Growlithe']

SET_WEIGHT = {'sv3pt5': 1.9, 'sv4pt5': 1.7, 'sv8': 2.0, 'swsh12pt5gg': 1.9,
              'sv2': 1.7, 'sv1': 1.5, 'swsh4': 1.5, 'base1': 1.0}

TARGET = {'common': 40, 'rare': 32, 'ultra': 24}
RARITY_ORDER = {r: i for i, r in enumerate(ULTRA)}
RARITY_ORDER.update({r: i for i, r in enumerate(RARE)})


def tier_of(r):
    if r in COMMON:
        return 'common'
    if r in RARE:
        return 'rare'
    if r in ULTRA:
        return 'ultra'
    return None


def load():
    cards = []
    for f in sorted(glob.glob(os.path.join(DATA, '*.json'))):
        set_id = os.path.basename(f)[:-5]
        for c in json.load(open(f)):
            if c.get('supertype') != 'Pokémon':
                continue
            t = tier_of(c.get('rarity'))
            if not t:
                continue
            img = c.get('images') or {}
            if not img.get('small') or not img.get('large'):
                continue
            bn = base_name(c['name'])
            ko = KO.get(bn)
            if not ko:
                continue
            cards.append({
                'id': c['id'], 'name': c['name'], 'nameKo': ko, 'base': bn,
                'number': c['number'], 'setId': set_id,
                'rarity': c['rarity'], 'tier': t,
                'types': c.get('types') or [],
                'imageSmall': img['small'], 'imageLarge': img['large'],
            })
    return cards


def head_ok(url, tries=3):
    for _ in range(tries):
        try:
            req = urllib.request.Request(url, method='HEAD',
                                         headers={'User-Agent': 'Mozilla/5.0'})
            with urllib.request.urlopen(req, timeout=25) as r:
                if r.status == 200 and int(r.headers.get('Content-Length', '1')) > 1000:
                    return True
        except Exception:
            pass
    return False


def verify(cards):
    urls = sorted({u for c in cards for u in (c['imageSmall'], c['imageLarge'])})
    with ThreadPoolExecutor(max_workers=6) as ex:
        res = list(ex.map(head_ok, urls))
    m = dict(zip(urls, res))
    for c in cards:
        c['_ok'] = bool(m[c['imageSmall']] and m[c['imageLarge']])
    return [c for c in cards if c['_ok']]


def main():
    random.seed(20261213)
    cards = load()
    # 한 번에 다 검증하기엔 많으니, 검증된 카드만 후보로 쓴다.
    cards = verify(cards)
    print('verified candidates:', len(cards))

    chosen, ids = [], set()
    per_name = defaultdict(int)
    per_set_tier = Counter()

    def add(c):
        chosen.append(c)
        ids.add(c['id'])
        per_name[c['base']] += 1
        per_set_tier[(c['setId'], c['tier'])] += 1

    def score(c, popular, setcap=14):
        # 세트가 한쪽으로 몰리지 않도록 세트별 상한을 둔 가중치
        w = SET_WEIGHT.get(c['setId'], 1.0)
        if per_set_tier[(c['setId'], c['tier'])] >= setcap:
            w *= 0.05
        if popular and c['base'] in popular:
            w *= 2.2
        # 초희귀 등급 중에서도 '일러스트'보다 ex/UR/금장 카드를 살짝 우선
        w *= 1.0 + 0.06 * max(0, 6 - RARITY_ORDER.get(c['rarity'], 6))
        return w * random.uniform(0.85, 1.15)

    def fill(tier, n, popular=(), max_same_name=2):
        need = n - len([c for c in chosen if c['tier'] == tier])
        cand = [c for c in cards if c['tier'] == tier and c['id'] not in ids
                and per_name[c['base']] < max_same_name]
        cand.sort(key=lambda c: -score(c, popular))
        got = 0
        for c in cand:
            if got >= need:
                break
            if c['id'] in ids or per_name[c['base']] >= max_same_name:
                continue
            add(c)
            got += 1
        print('  filled', tier, got, 'of', need)

    # 1) 인기 포켓몬의 초희귀 카드 (ex / V / 풀아트)
    for name in POPULAR:
        if len([c for c in chosen if c['tier'] == 'ultra']) >= TARGET['ultra'] - 4:
            break
        pool = [c for c in cards if c['base'] == name and c['tier'] == 'ultra'
                and c['id'] not in ids]
        if not pool:
            continue
        pool.sort(key=lambda c: -score(c, (),))
        add(pool[0])

    # 2) 인기 포켓몬의 레어 카드
    for name in POPULAR:
        if len([c for c in chosen if c['tier'] == 'rare']) >= TARGET['rare'] - 8:
            break
        pool = [c for c in cards if c['base'] == name and c['tier'] == 'rare'
                and c['id'] not in ids and per_name[name] < 3]
        if not pool:
            continue
        pool.sort(key=lambda c: -score(c, ()))
        add(pool[0])

    # 3) 인기 포켓몬의 일반 카드
    for name in POPULAR:
        if len([c for c in chosen if c['tier'] == 'common']) >= TARGET['common'] - 8:
            break
        pool = [c for c in cards if c['base'] == name and c['tier'] == 'common'
                and c['id'] not in ids and per_name[name] < 2]
        if not pool:
            continue
        pool.sort(key=lambda c: -score(c, ()))
        add(pool[0])

    # 4) 등급별 목표 수량까지 채우기
    fill('ultra', TARGET['ultra'], POPULAR)
    fill('rare', TARGET['rare'], POPULAR)
    fill('common', TARGET['common'], POPULAR)

    # 'Shiny Rare'가 rare 등급을 다 먹지 않게 몇 장은 일반 레어로 교체
    chosen.sort(key=lambda c: (['common', 'rare', 'ultra'].index(c['tier']), c['id']))

    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    out = [{k: v for k, v in c.items() if k not in ('_ok', 'base')} for c in chosen]
    with open(OUT, 'w', encoding='utf-8') as f:
        json.dump(out, f, ensure_ascii=False, indent=1)
    print('wrote', OUT, len(out))
    print(Counter(c['tier'] for c in out))
    print(Counter(c['setId'] for c in out))
    print(Counter(c['rarity'] for c in out))
    present = {c['nameKo'] for c in out}
    print('popular missing:', [n for n in POPULAR if KO.get(n) not in present])


if __name__ == '__main__':
    main()

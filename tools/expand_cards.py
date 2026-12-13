#!/usr/bin/env python3
"""기존 96종 카드 id 를 그대로 보존하면서 카드 풀을 360종 내외로 확장한다.

- 입력: tools/data/*.json (PokemonTCG/pokemon-tcg-data 8개 세트)
- 한글 이름: PokeAPI 의 pokemon_species_names.csv (ko / en) 매핑
- 출력: app/src/main/assets/pokemon_cards.json, app/src/test/resources/legacy_card_ids.txt
- 선택된 카드의 이미지 URL 은 HEAD 요청으로 실제 200 응답을 확인한다.
"""
import csv, glob, json, os, random, re, urllib.request
from collections import Counter, defaultdict
from concurrent.futures import ThreadPoolExecutor

HERE = os.path.dirname(os.path.abspath(__file__))
DATA = os.path.join(HERE, 'data')
CACHE = os.path.join(HERE, 'cache')
OUT = os.path.join(HERE, '..', 'app/src/main/assets/pokemon_cards.json')
LEGACY_OUT = os.path.join(HERE, '..', 'app/src/test/resources/legacy_card_ids.txt')
NAMES_CSV = os.path.join(CACHE, 'pokemon_species_names.csv')
LEGACY_JSON = os.path.join(CACHE, 'legacy_ids_96.json')   # 최초 96종 id 고정 목록

ULTRA = ['Special Illustration Rare', 'Hyper Rare', 'Rare Secret', 'Rare Rainbow',
         'Ultra Rare', 'Rare Ultra', 'Shiny Ultra Rare', 'Illustration Rare',
         'Trainer Gallery Rare Holo']
RARE = ['Rare Holo VMAX', 'Rare Holo VSTAR', 'Rare Holo V', 'Double Rare',
        'Amazing Rare', 'Rare Holo', 'Rare', 'Shiny Rare']
COMMON = ['Common', 'Uncommon']

SUFFIXES = [' ex', ' VMAX', ' VSTAR', ' V-UNION', ' V', ' δ', ' ★', ' Radiant',
            ' Shining', ' BREAK', ' GX', '-GX', ' EX', ' LV.X', ' LEGEND']
REGION = {'Alolan': '알로라', 'Galarian': '가라르', 'Hisuian': '히스이',
          'Paldean': '팔데아', 'Radiant': '빛나는'}

# PokeAPI 이름 표에 없는 폼/표기 수동 보정
MANUAL_KO = {
    'Black Kyurem': '블랙큐레무',
    'White Kyurem': '화이트큐레무',
    'Castform Sunny Form': '캐스퐁 햇살모습',
    'Castform Rainy Form': '캐스퐁 빗방울모습',
    'Castform Snowy Form': '캐스퐁 눈구름모습',
    'Heat Rotom': '히트로토무',
    'Wash Rotom': '워시로토무',
    'Frost Rotom': '프로스트로토무',
    'Fan Rotom': '스핀로토무',
    'Mow Rotom': '커트로토무',
    'Nidoran ♀': '니드런♀',
    'Nidoran ♂': '니드런♂',
    'Origin Forme Dialga': '디아루가 오리진폼',
    'Origin Forme Palkia': '펄기아 오리진폼',
}

POPULAR = ['Pikachu', 'Charizard', 'Bulbasaur', 'Squirtle', 'Eevee', 'Mewtwo',
           'Lucario', 'Gengar', 'Mew', 'Charmander', 'Blastoise', 'Venusaur',
           'Snorlax', 'Psyduck', 'Jigglypuff', 'Meowth', 'Slowpoke', 'Magikarp',
           'Gyarados', 'Dragonite', 'Lapras', 'Gardevoir', 'Umbreon', 'Sylveon',
           'Greninja', 'Dragapult', 'Raichu', 'Alakazam', 'Machamp', 'Growlithe',
           'Charmeleon', 'Ivysaur', 'Wartortle', 'Pidgeot', 'Onix', 'Steelix',
           'Tyranitar', 'Metagross', 'Garchomp', 'Rayquaza', 'Lugia', 'Ho-Oh',
           'Celebi', 'Suicune', 'Entei', 'Raikou', 'Blaziken', 'Sceptile',
           'Swampert', 'Salamence', 'Absol', 'Riolu', 'Togepi', 'Mimikyu',
           'Rowlet', 'Litten', 'Popplio', 'Sprigatito', 'Fuecoco', 'Quaxly',
           'Pawmi', 'Ceruledge', 'Armarouge', 'Miraidon', 'Koraidon',
           'Iron Valiant', 'Roaring Moon', 'Chien-Pao', 'Charizard', 'Articuno',
           'Zapdos', 'Moltres', 'Poliwrath', 'Ninetales', 'Vaporeon', 'Jolteon',
           'Flareon', 'Espeon', 'Leafeon', 'Glaceon', 'Kingler', 'Muk', 'Weezing',
           'Golem', 'Kangaskhan', 'Ditto', 'Vulpix', 'Clefairy', 'Zoroark',
           'Hydreigon', 'Chandelure', 'Tinkaton', 'Dachsbun', 'Clodsire',
           'Cetitan', 'Baxcalibur', 'Annihilape', 'Palafin', 'Gholdengo',
           'Ogerpon', 'Terapagos', 'Sinistcha', 'Pecharunt', 'Flutter Mane']

TARGET = {'common': 150, 'rare': 126, 'ultra': 84}   # 합계 360
TARGET_TOTAL = sum(TARGET.values())
MAX_PER_NAME = 3
SET_WEIGHT = {'sv3pt5': 1.9, 'sv4pt5': 1.9, 'sv8': 2.0, 'swsh12pt5gg': 1.8,
              'sv2': 1.7, 'sv1': 1.6, 'swsh4': 1.6, 'base1': 1.5}
TIER_ORDER = {'common': 0, 'rare': 1, 'ultra': 2}


def norm(s):
    return s.replace('\u2019', "'").replace('\u2018', "'").strip()


def load_names():
    en, ko = {}, {}
    with open(NAMES_CSV, encoding='utf-8') as f:
        for r in csv.DictReader(f):
            sid = int(r['pokemon_species_id'])
            lang = int(r['local_language_id'])
            if lang == 9:
                en[norm(r['name'])] = sid
            elif lang == 3:
                ko[sid] = r['name'].strip()
    return en, ko


def base_name(name):
    out = norm(name)
    changed = True
    while changed:
        changed = False
        for s in SUFFIXES:
            if out.endswith(s):
                out = out[: -len(s)].strip()
                changed = True
    m = re.match(r"^(.+?)'s (.+)$", out)
    if m:
        out = m.group(2)
    return out


def tier_of(rarity):
    if rarity in COMMON:
        return 'common'
    if rarity in RARE:
        return 'rare'
    if rarity in ULTRA:
        return 'ultra'
    return None


def korean_name(card_name, en, ko):
    raw = norm(card_name)
    if raw in MANUAL_KO:
        return MANUAL_KO[raw], base_name(card_name)
    base = base_name(card_name)
    if base in MANUAL_KO:
        return MANUAL_KO[base], base
    region = ''
    rest = base
    for pre, ko_pre in REGION.items():
        if rest.startswith(pre + ' '):
            region = ko_pre
            rest = rest[len(pre) + 1:]
            break
    sp = en.get(rest)
    if sp is None:
        return None, rest
    return (region + ' ' if region else '') + ko[sp], rest


def load_candidates(en, ko):
    cards, missing = [], set()
    for f in sorted(glob.glob(os.path.join(DATA, '*.json'))):
        set_id = os.path.basename(f)[:-5]
        for c in json.load(open(f, encoding='utf-8')):
            if c.get('supertype') != 'Pokémon':
                continue
            tier = tier_of(c.get('rarity'))
            if not tier:
                continue
            img = c.get('images') or {}
            if not img.get('small') or not img.get('large'):
                continue
            name_ko, base = korean_name(c['name'], en, ko)
            if not name_ko:
                missing.add(c['name'])
                continue
            cards.append({
                'id': c['id'], 'name': c['name'], 'nameKo': name_ko, 'base': base,
                'number': c['number'], 'setId': set_id, 'rarity': c['rarity'],
                'tier': tier, 'types': c.get('types') or [],
                'imageSmall': img['small'], 'imageLarge': img['large'],
            })
    return cards, missing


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


def verify_many(urls, workers=10):
    urls = sorted(set(urls))
    with ThreadPoolExecutor(max_workers=workers) as ex:
        res = list(ex.map(head_ok, urls))
    return dict(zip(urls, res))


def choose(candidates, legacy_ids):
    random.seed(20261213)
    by_id = {c['id']: c for c in candidates}
    chosen = []
    ids = set()
    per_name = Counter()
    per_set_tier = Counter()

    def add(c):
        chosen.append(c)
        ids.add(c['id'])
        per_name[c['base']] += 1
        per_set_tier[(c['setId'], c['tier'])] += 1

    # 0) 기존 카드 96종은 id 그대로 보존
    for cid in legacy_ids:
        c = by_id.get(cid)
        if c is None:
            raise SystemExit('legacy id missing from data: ' + cid)
        add(c)

    def score(c, popular):
        w = SET_WEIGHT.get(c['setId'], 1.0)
        if per_set_tier[(c['setId'], c['tier'])] >= 26:
            w *= 0.12
        if c['base'] in popular:
            w *= 2.4
        if per_name[c['base']] == 0:
            w *= 1.5
        return w * random.uniform(0.85, 1.15)

    def fill(tier, n, popular=()):
        need = n - sum(1 for c in chosen if c['tier'] == tier)
        cand = [c for c in candidates if c['tier'] == tier and c['id'] not in ids
                and per_name[c['base']] < MAX_PER_NAME]
        cand.sort(key=lambda c: -score(c, popular))
        got = 0
        for c in cand:
            if got >= need:
                break
            if c['id'] in ids or per_name[c['base']] >= MAX_PER_NAME:
                continue
            add(c)
            got += 1
        print('  filled', tier, got, 'of', need)

    # 1) 인기 포켓몬은 최소 1장씩 도감에 들어가게 한다.
    #    (등급 목표에서 가장 모자란 등급으로 넣어 균형을 맞춘다)
    tier_count = lambda t: sum(1 for c in chosen if c['tier'] == t)
    for name in dict.fromkeys(POPULAR):
        present = any(c['base'] == name for c in chosen)
        if present or per_name[name] >= MAX_PER_NAME:
            continue
        pools = {t: [c for c in candidates if c['base'] == name and c['tier'] == t
                     and c['id'] not in ids]
                 for t in ('ultra', 'rare', 'common')}
        pools = {t: p for t, p in pools.items() if p and tier_count(t) < TARGET[t]}
        if not pools:
            continue
        tier = min(pools, key=lambda t: -(TARGET[t] - tier_count(t)) / TARGET[t])
        pool = pools[tier]
        pool.sort(key=lambda c: -score(c, (name,)))
        add(pool[0])

    # 2) 남은 자리를 등급 목표까지 채운다
    for tier in ('ultra', 'rare', 'common'):
        fill(tier, TARGET[tier], POPULAR)

    return chosen


def main():
    if not os.path.exists(NAMES_CSV):
        os.makedirs(CACHE, exist_ok=True)
        url = 'https://raw.githubusercontent.com/PokeAPI/pokeapi/master/data/v2/csv/pokemon_species_names.csv'
        urllib.request.urlretrieve(url, NAMES_CSV)

    en, ko = load_names()
    candidates, missing = load_candidates(en, ko)
    print('candidates:', len(candidates), 'tiers:', dict(Counter(c['tier'] for c in candidates)))
    print('이름 매핑 실패:', len(missing), sorted(missing)[:10])

    if os.path.exists(LEGACY_JSON):
        legacy_ids = json.load(open(LEGACY_JSON, encoding='utf-8'))
    else:
        legacy_ids = [c['id'] for c in json.load(open(OUT, encoding='utf-8'))]
        with open(LEGACY_JSON, 'w', encoding='utf-8') as f:
            json.dump(legacy_ids, f, ensure_ascii=False, indent=0)
    print('legacy cards:', len(legacy_ids))

    chosen = choose(candidates, legacy_ids)
    print('selected:', len(chosen), dict(Counter(c['tier'] for c in chosen)))

    # 3) 이미지 URL 실제 응답 확인 (실패하면 다음 후보로 교체)
    by_id = {c['id']: c for c in candidates}
    for round_no in range(1, 7):
        ok_map = verify_many([u for c in chosen for u in (c['imageSmall'], c['imageLarge'])])
        bad = [c for c in chosen if not (ok_map.get(c['imageSmall']) and ok_map.get(c['imageLarge']))]
        print('verify round', round_no, 'bad:', len(bad))
        if not bad:
            break
        ids = {c['id'] for c in chosen}
        per_name = Counter(c['base'] for c in chosen)
        for bad_card in bad:
            pool = [c for c in candidates
                    if c['tier'] == bad_card['tier'] and c['id'] not in ids
                    and per_name[c['base']] < MAX_PER_NAME
                    and ok_map.get(c['imageSmall']) and ok_map.get(c['imageLarge'])]
            pool.sort(key=lambda c: (per_name[c['base']], c['id']))
            if not pool:
                raise SystemExit('no replacement for ' + bad_card['id'])
            new = pool[0]
            chosen[chosen.index(bad_card)] = new
            ids.discard(bad_card['id'])
            ids.add(new['id'])
            per_name[new['base']] += 1

    chosen.sort(key=lambda c: (TIER_ORDER[c['tier']], c['setId'],
                               (len(c['number']), c['number'])))
    out = [{k: v for k, v in c.items() if k != 'base'} for c in chosen]

    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, 'w', encoding='utf-8') as f:
        json.dump(out, f, ensure_ascii=False, indent=1)

    os.makedirs(os.path.dirname(LEGACY_OUT), exist_ok=True)
    with open(LEGACY_OUT, 'w', encoding='utf-8') as f:
        f.write('\n'.join(legacy_ids) + '\n')

    print('wrote', OUT, len(out))
    print('tiers:', dict(Counter(c['tier'] for c in out)))
    print('sets:', dict(Counter(c['setId'] for c in out)))
    print('distinct pokemon:', len({c['nameKo'] for c in out}))
    print('legacy kept:', all(i in {c['id'] for c in out} for i in legacy_ids))
    present = {c['name'] for c in out}
    print('popular missing:', [n for n in POPULAR if n not in present and n not in
                               {base_name(x) for x in present}][:12])
    print('korean names:', sum(1 for c in out if re.search(r'[가-힣]', c['nameKo'])), '/', len(out))


if __name__ == '__main__':
    main()

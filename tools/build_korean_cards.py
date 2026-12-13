#!/usr/bin/env python3
"""한국판 포켓몬 카드를 골라 app/src/main/assets/pokemon_cards.json 을 새로 만든다.

재료
- tools/cache/kr/official_<Set>.json : 공식 사이트 카드검색 결과(카드 번호 → 이미지 경로). scrape_korean_cards.py
- tools/cache/kr/collechub_sets.json  : 한국판 카드 목록(한글 이름·번호·레어도)
- tools/cache/kr/dexli_sets.json      : 같은 카드의 레어도 교차 확인(영문 이름 포함)
- 두 곳의 레어도가 다르면 그 카드는 쓰지 않는다. (현재 SV 6세트 1,000여 장 전부 일치)

절차
1) 세트·등급별로 정해진 수량만큼 카드를 고른다. 인기 포켓몬을 먼저 넣고, 그다음 이름이 겹치지 않는 카드를 고른다.
2) 고른 카드의 공식 이미지 URL 이 실제로 200(image/webp) 인지 확인한다.
3) 기존 도감 id 360개를 그대로 두고, 같은 포켓몬 → 같은 등급 → 남는 자리 순서로 새 카드를 붙인다.
"""
import csv, html, json, os, re, sys, time, urllib.error, urllib.request

HERE = os.path.dirname(os.path.abspath(__file__))
KR = os.path.join(HERE, 'cache', 'kr')
ASSET = os.path.join(HERE, '..', 'app/src/main/assets/pokemon_cards.json')
HOST = 'https://pokemoncard.co.kr/public-assets/home/data/cards.image_www/data/'
UA = {'User-Agent': 'Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120 Mobile Safari/537.36'}

SET_NAMES = {
    'SV2a': '포켓몬 카드 151',
    'SV8': '초전브레이커',
    'SV7': '스텔라미라클',
    'SV6': '변환의 가면',
    'SV3': '흑염의 지배자',
    'SV4a': '샤이니트레저 ex',
    'SV6a': '나이트원더러',
}
CODE = {k.lower(): k for k in SET_NAMES}

# 세트·등급별 목표 수량 (합계 360)
QUOTA = {
    'C':   [('SV2a', 55), ('SV8', 20), ('SV7', 9), ('SV6', 8)],
    'U':   [('SV2a', 50), ('SV6', 8)],
    'R':   [('SV2a', 22), ('SV8', 9), ('SV7', 9), ('SV3', 9), ('SV6', 2)],
    'RR':  [('SV2a', 12), ('SV8', 8), ('SV7', 8)],
    'AR':  [('SV2a', 18), ('SV8', 12), ('SV7', 11)],
    'SR':  [('SV2a', 16), ('SV8', 7)],
    'SAR': [('SV2a', 8), ('SV8', 6), ('SV4a', 1)],
    'UR':  [('SV2a', 3), ('SV8', 3)],
    'S':   [('SV4a', 42)],
    'SSR': [('SV4a', 4)],
}

# 꼭 넣고 싶은 카드 (포켓몬 이름, 세트, 번호)
MUST = [
    ('SV2a', 25), ('SV2a', 1), ('SV2a', 7), ('SV2a', 6), ('SV2a', 150), ('SV2a', 133),
    ('SV2a', 166), ('SV2a', 170), ('SV2a', 173), ('SV2a', 183), ('SV2a', 201), ('SV2a', 185),
    ('SV2a', 94),
    ('SV8', 33), ('SV8', 122), ('SV8', 132), ('SV8', 136),
    ('SV4a', 236), ('SV4a', 281), ('SV4a', 331), ('SV4a', 349),
]

POPULAR = ['피카츄', '리자몽', '이상해씨', '꼬부기', '이브이', '뮤츠', '루카리오', '팬텀',
           '잠만보', '갸라도스', '망나뇽', '님피아', '뮤', '한카리아스']


def load(name):
    return json.load(open(os.path.join(KR, name)))


def cache_json(name, default):
    path = os.path.join(KR, name)
    if os.path.exists(path):
        return json.load(open(path))
    return default


def save(name, obj):
    json.dump(obj, open(os.path.join(KR, name), 'w'), ensure_ascii=False, indent=0)


def detail_info(card_num, cache):
    """공식 상세 페이지에서 한글 이름·타입을 읽는다(이름이 목록에 없을 때만)."""
    if card_num in cache:
        return cache[card_num]
    url = 'https://pokemoncard.co.kr/cards/detail/' + card_num
    h = urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=40).read().decode('utf-8', 'replace')
    name = re.search(r'<span class="card-hp title">([^<]+)</span>', h)
    typ = re.search(r'title="(풀|불꽃|물|번개|초|격투|악|강철|드래곤|무색|페어리)"', h)
    pnum = re.search(r'<span class="p_num">([^<]+)<', h)
    info = {'nameKo': name.group(1).strip() if name else None,
            'type': typ.group(1) if typ else None,
            'number': pnum.group(1).strip() if pnum else None}
    cache[card_num] = info
    save('detail_names.json', cache)
    time.sleep(1.2)
    return info


def master_cards():
    """(세트, 번호) → 카드 정보. 레어도가 두 DB 에서 일치하는 카드만."""
    collec = load('collechub_sets.json')
    dexli = load('dexli_sets.json')
    names_cache = cache_json('detail_names.json', {})
    cards = []
    for code_lc, rows in collec.items():
        if code_lc not in CODE:
            continue
        code = CODE[code_lc]  # 파일은 SV2a 표기
        if not os.path.exists(os.path.join(KR, 'official_%s.json' % code)):
            continue
        off = {int(v['num']): v for v in load('official_%s.json' % code).values()}
        dx = {int(k): v for k, v in dexli.get(code_lc, {}).items()}
        for name_ko, num, denom, rarity in rows:
            n = int(num)
            if rarity in ('ACE', 'None', ''):
                continue
            if n not in off:
                continue
            if dx.get(n, {}).get('rarity') != rarity:
                continue  # 교차 확인 실패 카드는 제외
            image = off[n]['feature_image'].replace('.png', '.webp')
            cards.append({
                'setId': code,
                'setName': SET_NAMES[code],
                'num': n,
                'number': '%s/%s' % (num, denom),
                'nameKo': name_ko,
                'name': html.unescape(dx.get(n, {}).get('en') or '') or None,   # 영문 이름(참고용)
                'rarity': rarity,
                'image': HOST + image,
                'cardNum': off[n]['CardNum'],
            })
        # collec 목록에 없는 번호는 공식 상세 페이지에서 한글 이름을 채운다
        known = {int(r[1]) for r in rows}
        for n, o in sorted(off.items()):
            if n in known:
                continue
            d = dx.get(n) or {}
            rarity = d.get('rarity')
            if rarity in (None, 'ACE', 'None', ''):
                continue
            info = detail_info(o['CardNum'], names_cache)
            if not info.get('nameKo'):
                continue
            cards.append({
                'setId': code,
                'setName': SET_NAMES[code],
                'num': n,
                'number': d.get('number') or info.get('number') or '%03d' % n,
                'nameKo': info['nameKo'],
                'name': html.unescape(d.get('en') or '') or None,
                'rarity': rarity,
                'image': HOST + o['feature_image'].replace('.png', '.webp'),
                'cardNum': o['CardNum'],
            })
    return cards


def verify_images(cards):
    """모든 이미지 URL 이 200 + image/webp 인지 확인(결과 캐시)."""
    cache = cache_json('image_check.json', {})
    bad = []
    for c in cards:
        url = c['image']
        if url not in cache:
            try:
                req = urllib.request.Request(url, headers={'User-Agent': 'PocketStudy/1.0 (family app)'})
                with urllib.request.urlopen(req, timeout=30) as r:
                    cache[url] = {'code': r.status, 'type': r.headers.get('content-type')}
            except urllib.error.HTTPError as e:
                cache[url] = {'code': e.code, 'type': e.headers.get('content-type')}
            except Exception as e:
                cache[url] = {'code': 0, 'type': str(e)}
            time.sleep(0.15)
        got = cache[url]
        if got['code'] != 200 or 'image' not in (got['type'] or ''):
            bad.append((c['setId'], c['num'], got))
    save('image_check.json', cache)
    return bad


def pick(cards):
    """세트·등급별 목표 수량만큼 고른다. 꼭 넣을 카드 → 인기 포켓몬 → 이름이 겹치지 않는 카드 순."""
    used_names = set()
    chosen = []
    by_key = {(c['setId'], c['num']): c for c in cards}
    must_keys = set(MUST)

    for rarity, plan in QUOTA.items():
        for code, want in plan:
            pool = [c for c in cards if c['setId'] == code and c['rarity'] == rarity]
            picked = [c for c in pool if (c['setId'], c['num']) in must_keys]
            rest = [c for c in pool if c not in picked]
            rest.sort(key=lambda c: (c['nameKo'] not in POPULAR, c['nameKo'] in used_names, c['num']))
            for c in rest:
                if len(picked) >= want:
                    break
                picked.append(c)
            for c in picked:
                used_names.add(c['nameKo'])
            chosen.extend(picked)
    return chosen


TCG_TYPE = {'normal': 'Colorless', 'flying': 'Colorless', 'bug': 'Grass', 'poison': 'Psychic',
            'ground': 'Fighting', 'rock': 'Fighting', 'ice': 'Water', 'steel': 'Metal',
            'electric': 'Lightning', 'fairy': 'Psychic', 'dark': 'Darkness', 'dragon': 'Dragon',
            'fire': 'Fire', 'water': 'Water', 'grass': 'Grass', 'psychic': 'Psychic',
            'fighting': 'Fighting'}


def korean_species_types():
    """PokeAPI 표에서 포켓몬 한글 이름 → 타입. (한국판에만 있는 포켓몬까지 채우기)"""
    cache = os.path.join(HERE, 'cache')
    try:
        types_csv = {r['id']: r['identifier'] for r in csv.DictReader(open(os.path.join(cache, 'types.csv')))}
        mons = {r['id']: int(r['species_id']) for r in csv.DictReader(open(os.path.join(cache, 'pokemon.csv')))}
        mon_types = {}
        for r in csv.DictReader(open(os.path.join(cache, 'pokemon_types.csv'))):
            mon_types.setdefault(int(r['pokemon_id']), []).append((int(r['slot']), types_csv[r['type_id']]))
        species_types = {}
        for pid, sid in ((int(k), v) for k, v in mons.items()):
            if sid in species_types or pid not in mon_types:
                continue
            species_types[sid] = list(dict.fromkeys(TCG_TYPE[t] for _, t in sorted(mon_types[pid]) if t in TCG_TYPE))
        ko_names = {}
        for r in csv.DictReader(open(os.path.join(cache, 'pokemon_species_names.csv'))):
            if r['local_language_id'] == '3':
                ko_names[int(r['pokemon_species_id'])] = r['name']
        return {ko_names[sid]: t for sid, t in species_types.items() if sid in ko_names}
    except Exception as e:
        print('PokeAPI 타입 표를 읽지 못했어요:', e)
        return {}


def species_types():
    """영문 카드 데이터 + PokeAPI 로 포켓몬 이름 → 타입을 만든다."""
    types = {}
    data_dir = os.path.join(HERE, 'data')
    for name in sorted(os.listdir(data_dir)):
        if not name.endswith('.json'):
            continue
        try:
            arr = json.load(open(os.path.join(data_dir, name)))
        except Exception:
            continue
        for c in arr:
            base = re.sub(r'\s+(ex|EX|V|VMAX|VSTAR|V-UNION|GX|BREAK|Radiant|Shining|LV\.X)$', '', c.get('name', '')).strip()
            if base and base not in types and c.get('types'):
                types[base] = c['types']
    types.update(korean_species_types())
    return types


TIER = {'C': 'common', 'U': 'common', 'R': 'rare', 'RR': 'rare', 'AR': 'rare',
        'SR': 'rare', 'SAR': 'ultra', 'UR': 'ultra', 'S': 'ultra', 'SSR': 'ultra'}


def write_asset(chosen):
    """기존 도감 id 360개를 유지하면서 새 한국판 카드를 붙여 assets/pokemon_cards.json 을 쓴다."""
    old = load_previous()
    types = species_types()
    free = list(chosen)
    slot = {}

    def take(match):
        for c in free:
            if match(c):
                free.remove(c)
                return c
        return None

    # 1) 같은 포켓몬 → 2) 같은 등급 → 3) 남는 자리
    for o in old:
        c = take(lambda c: c['nameKo'] == o['nameKo'] and c['rarity'] == CardRepositoryGrade(o['rarity']))
        if c is None:
            c = take(lambda c: c['nameKo'] == o['nameKo'])
        if c is not None:
            slot[o['id']] = c
    for o in old:
        if o['id'] in slot:
            continue
        c = take(lambda c: c['rarity'] == CardRepositoryGrade(o['rarity']))
        if c is not None:
            slot[o['id']] = c
    for o in old:
        if o['id'] in slot:
            continue
        slot[o['id']] = free.pop(0)

    out = []
    for o in old:
        c = slot[o['id']]
        base = re.sub(r'\s+(ex|EX|V|VMAX|VSTAR|V-UNION|GX|BREAK|Radiant|Shining|LV\.X)$', '', c.get('name') or '').strip()
        region_stripped = re.sub(r'^(알로라|가라르|히스이|팔데아) ', '', c['nameKo'])
        out.append({
            'id': o['id'],
            'name': c.get('name') or c['nameKo'],
            'nameKo': c['nameKo'],
            'number': c['number'],
            'setId': c['setId'],
            'setName': c['setName'],
            'rarity': c['rarity'],
            'tier': TIER[c['rarity']],
            'types': types.get(base) or types.get(region_stripped) or [],
            'imageSmall': c['image'],
            'imageLarge': c['image'],
            'source': 'https://pokemoncard.co.kr/cards/detail/' + c['cardNum'],
            'cardNum': c['cardNum'],
        })
    json.dump(out, open(ASSET, 'w'), ensure_ascii=False, indent=2)
    return out


def CardRepositoryGrade(rarity):
    """옛 데이터의 영문 표기를 앱 등급 코드로 단순 변환(슬롯 매칭용)."""
    r = (rarity or '').lower()
    if 'special illustration' in r:
        return 'SAR'
    if 'illustration' in r or 'trainer gallery' in r:
        return 'AR'
    if 'shiny ultra' in r:
        return 'SSR'
    if 'shiny' in r:
        return 'S'
    if 'hyper' in r:
        return 'UR'
    if 'ultra' in r or 'vmax' in r or 'vstar' in r:
        return 'SR'
    if 'double' in r or r.endswith(' v'):
        return 'RR'
    if 'rare' in r or 'holo' in r or 'amazing' in r:
        return 'R'
    if 'uncommon' in r:
        return 'U'
    return 'C'


def load_previous():
    return load('previous_cards.json')


def main():
    cards = master_cards()
    print('pool', len(cards), flush=True)
    chosen = pick(cards)
    print('chosen', len(chosen), flush=True)
    from collections import Counter
    print('grade', Counter(c['rarity'] for c in chosen), flush=True)
    print('sets', Counter(c['setId'] for c in chosen), flush=True)
    print('names', len({c['nameKo'] for c in chosen}), flush=True)

    bad = verify_images(chosen)
    print('bad images', len(bad), bad[:5], flush=True)

    json.dump(chosen, open(os.path.join(KR, 'chosen.json'), 'w'), ensure_ascii=False, indent=0)
    out = write_asset(chosen)
    print('asset cards', len(out), flush=True)
    print('empty types', sum(1 for c in out if not c['types']), flush=True)


if __name__ == '__main__':
    main()

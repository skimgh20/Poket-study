#!/usr/bin/env python3
"""한국 공식 포켓몬 카드 게임 사이트(pokemoncard.co.kr)에서 한국판 카드 목록을 모은다.

- 카드검색 ajax(/v2/ajax2_dev2, action=search_text_cards)로 확장팩별 카드 번호·이미지 경로를 받는다.
- 한 번에 30개씩, 페이지 단위로 순차 요청하고 응답은 tools/cache/kr/ 에 저장해 다시 쓰지 않는다.
- 미러(레어도 다른 같은 그림, CardNum 끝 'm') 카드는 건너뛴다.

결과: tools/cache/kr/official_<SetCode>.json  { "<CardNum>": {"feature_image": "...", "set": "SV2a", "num": "016"} }
"""
import json, os, re, sys, time, urllib.parse, urllib.request

HERE = os.path.dirname(os.path.abspath(__file__))
CACHE = os.path.join(HERE, 'cache', 'kr')
os.makedirs(CACHE, exist_ok=True)

UA = {
    'User-Agent': 'Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120 Mobile Safari/537.36',
    'Content-Type': 'application/x-www-form-urlencoded',
    'X-Requested-With': 'XMLHttpRequest',
    'Referer': 'https://pokemoncard.co.kr/cards',
}

SETS = {
    'SV2a': '포켓몬 카드 151',
    'SV8': '초전브레이커',
    'SV7': '스텔라미라클',
    'SV4a': '샤이니트레저 ex',
    'SV3': '흑염의 지배자',
    'SV6': '변환의 가면',
    'SV6a': '나이트원더러',
}

# 서버에 부담을 주지 않도록 요청 사이 간격을 둔다.
DELAY = 1.2


def ajax(**kw):
    data = urllib.parse.urlencode(kw).encode()
    req = urllib.request.Request('https://pokemoncard.co.kr/v2/ajax2_dev2', data=data, headers=UA)
    with urllib.request.urlopen(req, timeout=40) as r:
        return json.loads(r.read().decode('utf-8', 'replace'))


def page_path(code, page):
    return os.path.join(CACHE, 'official_%s_p%s.json' % (code, page))


def fetch_page(code, name, page):
    path = page_path(code, page)
    if os.path.exists(path):
        return json.load(open(path))
    r = ajax(action='search_text_cards', search_text=name, search_params='all', limit=str(page))
    res = r.get('result') or {}
    vals = list(res.values()) if isinstance(res, dict) else list(res)
    rows = []
    for v in vals:
        cn = v.get('CardNum', '')
        fi = v.get('feature_image', '')
        m = re.search(r'wmimages/([^/]+)/([^/]+)/', fi)
        if not m or m.group(2).lower() != code.lower():
            continue
        if cn.endswith('m'):
            continue
        rows.append({'CardNum': cn, 'feature_image': fi, 'set': m.group(2),
                     'num': re.search(r'_(\d+)', fi.split('/')[-1]).group(1)})
    json.dump(rows, open(path, 'w'), ensure_ascii=False)
    time.sleep(DELAY)
    return rows


def collect(code, name, max_pages=16):
    out = {}
    empty = 0
    for page in range(0, max_pages):
        rows = fetch_page(code, name, page)
        if not rows:
            empty += 1
            if empty >= 2:
                break
            continue
        empty = 0
        for row in rows:
            out[row['CardNum']] = row
    json.dump(out, open(os.path.join(CACHE, 'official_%s.json' % code), 'w'), ensure_ascii=False)
    return out


def main():
    only = sys.argv[1:] or list(SETS)
    for code in only:
        out = collect(code, SETS[code])
        nums = sorted(int(v['num']) for v in out.values())
        print(code, len(out), 'numbers', (nums[0], nums[-1]) if nums else None, flush=True)


if __name__ == '__main__':
    main()

#!/usr/bin/env python3
"""포켓 스터디 런처 아이콘 (몬스터볼 + 별빛) 생성."""
import os
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..'))
RES = os.path.join(ROOT, 'app/src/main/res')
DOWNLOADS = '/workspace/downloads'
SS = 4  # 슈퍼샘플링 배율

SIZES = {'mdpi': 48, 'hdpi': 72, 'xhdpi': 96, 'xxhdpi': 144, 'xxxhdpi': 192}


def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(len(a)))


def gradient_bg(size):
    top = (35, 47, 99)
    bottom = (7, 10, 24)
    img = Image.new('RGB', (size, size), bottom)
    d = ImageDraw.Draw(img)
    for y in range(size):
        d.line([(0, y), (size, y)], fill=lerp(top, bottom, y / max(1, size - 1)))
    return img


def star(d, cx, cy, r, color):
    k = 0.26
    pts = [
        (cx, cy - r), (cx + r * k, cy - r * k), (cx + r, cy), (cx + r * k, cy + r * k),
        (cx, cy + r), (cx - r * k, cy + r * k), (cx - r, cy), (cx - r * k, cy - r * k),
    ]
    d.polygon(pts, fill=color)


def draw_icon(size, round_shape=False):
    S = size * SS
    base = gradient_bg(S).convert('RGBA')
    d = ImageDraw.Draw(base, 'RGBA')

    # 별빛 (배경)
    star(d, S * 0.80, S * 0.20, S * 0.075, (255, 215, 94, 235))
    star(d, S * 0.19, S * 0.27, S * 0.055, (255, 255, 255, 210))
    star(d, S * 0.83, S * 0.72, S * 0.045, (255, 255, 255, 190))
    star(d, S * 0.15, S * 0.78, S * 0.038, (255, 215, 94, 200))

    # 몬스터볼 그림자
    cx, cy, r = S * 0.5, S * 0.515, S * 0.315
    shadow = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    sd = ImageDraw.Draw(shadow)
    sd.ellipse([cx - r * 1.03, cy - r * 0.97, cx + r * 1.03, cy + r * 1.09], fill=(0, 0, 0, 110))
    shadow = shadow.filter(ImageFilter.GaussianBlur(S * 0.02))
    base.alpha_composite(shadow)
    d = ImageDraw.Draw(base, 'RGBA')

    # 위/아래 반원
    d.pieslice([cx - r, cy - r, cx + r, cy + r], 180, 360, fill=(238, 21, 21, 255))
    d.pieslice([cx - r, cy - r, cx + r, cy + r], 0, 180, fill=(246, 247, 252, 255))
    # 위쪽 하이라이트 (얇은 호)
    d.arc([cx - r * 0.86, cy - r * 0.86, cx + r * 0.86, cy + r * 0.86], 200, 250,
          fill=(255, 190, 190, 170), width=max(2, int(S * 0.016)))
    # 검은 띠
    band_h = r * 0.175
    d.rectangle([cx - r, cy - band_h / 2, cx + r, cy + band_h / 2], fill=(12, 15, 34, 255))
    # 테두리 링
    d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=(12, 15, 34, 255), width=max(2, int(S * 0.022)))
    # 가운데 버튼
    d.ellipse([cx - r * 0.32, cy - r * 0.32, cx + r * 0.32, cy + r * 0.32], fill=(12, 15, 34, 255))
    d.ellipse([cx - r * 0.23, cy - r * 0.23, cx + r * 0.23, cy + r * 0.23], fill=(246, 247, 252, 255))
    d.ellipse([cx - r * 0.11, cy - r * 0.11, cx + r * 0.11, cy + r * 0.11], fill=(255, 203, 5, 255))
    d.ellipse([cx - r * 0.045, cy - r * 0.10, cx + r * 0.045, cy - r * 0.0], fill=(255, 240, 170, 220))

    # 모양 마스크
    mask = Image.new('L', (S, S), 0)
    md = ImageDraw.Draw(mask)
    if round_shape:
        md.ellipse([0, 0, S - 1, S - 1], fill=255)
    else:
        md.rounded_rectangle([0, 0, S - 1, S - 1], radius=int(S * 0.235), fill=255)
    out = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    out.paste(base, (0, 0), mask)

    if not round_shape:
        od = ImageDraw.Draw(out)
        od.rounded_rectangle([int(S * 0.008), int(S * 0.008), S - int(S * 0.008), S - int(S * 0.008)],
                             radius=int(S * 0.23), outline=(72, 88, 150, 190),
                             width=max(2, int(S * 0.012)))
    return out.resize((size, size), Image.LANCZOS)


def main():
    for density, size in SIZES.items():
        folder = os.path.join(RES, 'mipmap-' + density)
        os.makedirs(folder, exist_ok=True)
        draw_icon(size).save(os.path.join(folder, 'ic_launcher.png'))
        draw_icon(size, round_shape=True).save(os.path.join(folder, 'ic_launcher_round.png'))
        print('wrote', density, size)

    os.makedirs(DOWNLOADS, exist_ok=True)
    big = draw_icon(512)
    big.save(os.path.join(DOWNLOADS, 'pocket-study-icon.png'))
    print('wrote', os.path.join(DOWNLOADS, 'pocket-study-icon.png'), big.size)


if __name__ == '__main__':
    main()

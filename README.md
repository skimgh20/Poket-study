# 🐙 포켓 스터디 (Pocket Study)

아이들이 **공부를 5문제 끝내면 포켓몬 카드팩을 뜯는** 안드로이드 학습 앱입니다.
큰아이(초등)는 수학·영어·맞춤법·받아쓰기를, 작은아이(5세)는 그림으로 한글·숫자를 익히고,
모은 카드는 실제 한국판 포켓몬 카드 **360장 도감**에 차곡차곡 쌓입니다.

[![Latest release](https://img.shields.io/github/v/release/skimgh20/Poket-study?label=%EC%B5%9C%EC%8B%A0%20%EB%B2%84%EC%A0%84&color=FFCB05)](https://github.com/skimgh20/Poket-study/releases/latest)
[![Android](https://img.shields.io/badge/Android-7.0%2B%20(API%2024)-3DDC84?logo=android&logoColor=white)](#빌드-환경)
[![Kotlin](https://img.shields.io/badge/Kotlin-1.9.24-7F52FF?logo=kotlin&logoColor=white)]()

**현재 버전: v1.4.0 (versionCode 5)** · 📥 [APK 바로 받기](https://github.com/skimgh20/Poket-study/releases/latest/download/pocket-study-debug.apk)

---

## 스크린샷

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/big-kid-quiz.png" width="230"><br><b>큰아이 · 오늘의 5문제</b></td>
    <td align="center"><img src="docs/screenshots/small-kid-quiz.png" width="230"><br><b>작은아이 · 한글·숫자 놀이</b></td>
    <td align="center"><img src="docs/screenshots/pack-cards.png" width="230"><br><b>카드 3장 개봉</b></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/pack-tear.png" width="230"><br><b>부스터팩 찢기</b></td>
    <td align="center"><img src="docs/screenshots/dex.png" width="230"><br><b>한국판 카드 도감</b></td>
    <td align="center"><img src="docs/screenshots/dictation.png" width="230"><br><b>받아쓰기 · 듣고 적기</b></td>
  </tr>
</table>

---

## 주요 기능

### 🧒 큰아이 · 초등
- **수학** — 두 자리 덧셈·뺄셈, 구구단 곱셈, 나눗셈
- **영어** — 낱말의 뜻 맞히기 / 뜻에 맞는 낱말 고르기
- **맞춤법** — 자주 틀리는 표기를 고르는 문제
- **받아쓰기** — 불러 주는 문장을 듣고 직접 적는 문제 (아래 설명)
- **종합** — 수학·영어·맞춤법·받아쓰기가 섞여 나오는 5문제 한 판

### ✏️ 받아쓰기 (v1.4.0 새 기능)
초등 2~3학년 눈높이 문장 **60개**를 담았습니다. 받침·겹받침, 띄어쓰기,
이중모음, 자주 틀리는 말(`안 돼요` · `어떡해` · `며칠` · `금세` · `깨끗이` 등)이 골고루 섞여 있습니다.

| 요소 | 동작 |
| --- | --- |
| 🔊 읽어 주기 | 문제가 뜨면 Android 기본 TTS(`Locale.KOREAN`)로 문장을 **0.8배속**으로 천천히 읽어 줍니다. `🔊 다시 듣기` 로 언제든 다시 들을 수 있습니다. |
| 💡 힌트 | 문제 카드에 `띄어쓰기 2곳 · 총 9글자 · 자주 틀리는 말` 이 늘 보이고, `💡 힌트 보기` 를 누르면 첫 글자 힌트(`떡○○가 먹○ 싶○○`)가 열립니다. |
| ⌨️ 직접 입력 | 보기 대신 한글 키보드로 적고 `제출하기` 를 누릅니다. |
| ✅ 채점 | 앞뒤 공백을 지우고 연속 공백을 1칸으로 정리해 비교합니다. 틀리면 `내가 쓴 답` / `정답` 을 나란히 보여 주고, 글자 수·띄어쓰기 중 어디가 다른지 한 줄로 짚어 줍니다. |
| 🎁 보상 | 기존과 똑같이 정답 10⭐, 만점 +10⭐, 카드팩 1개(만점 +1개)입니다. |

> 기기에 한국어 TTS 엔진이 없거나 소리를 낼 수 없어도 앱은 그대로 동작합니다.
> 그때는 첫 글자 힌트가 자동으로 열려서 소리 없이도 문제를 풀 수 있습니다.
> 기존 카드 ID·별·카드팩·도감 저장 데이터(`SharedPreferences`)는 그대로 이어집니다.

### 🐣 작은아이 · 유아 (5세)
그림 이모지와 큰 글씨로 혼자서도 풀 수 있는 5문제 한 판.
한글 2문제 + 숫자 2문제 + 그림놀이 1문제가 자연스럽게 섞입니다.

| 영역 | 문제 유형 |
| --- | --- |
| 한글 | 그림 보고 낱말 고르기 · 첫 글자 고르기 · 빈 글자(○) 채우기 |
| 숫자 | 몇 개일까요 · 더 큰 수 고르기 · 쉬운 덧셈 |
| 그림놀이 | 동물 이름 · 색깔 · 다른 그림 찾기 |

### 🎁 공부 → 카드팩 보상
| 조건 | 보상 |
| --- | --- |
| 정답 1문제 | ⭐ 10 포인트 |
| 5문제 만점 | ⭐ +10 포인트 (한 판 최대 60) |
| 5문제 완료 | 🎁 카드팩 1개 |
| 5문제 만점 | 🎁 카드팩 +1개 (한 판 최대 2개) |

- 정답을 맞히면 바로 해설이 나오고, 틀려도 정답과 풀이를 함께 보여 줍니다.
- 포인트·카드팩·도감은 **큰아이 / 작은아이 프로필별로 완전히 따로** 저장됩니다.

### 🃏 카드팩 뜯기
- 팩 윗부분을 옆으로 밀어 **찢으면** 절취선이 빛을 남기며 날아가는 모션
- 카드 3장이 뒷면으로 나오고, 한 장씩 탭해서 **3D 플립**으로 확인
- 등급이 높은 카드는 뒤집기 전부터 테두리가 등급 색으로 빛납니다
- 1~2번째 장은 C·U 위주, **3번째 장은 R 이상 보장**

| 자리 | 등급 확률 |
| --- | --- |
| 1~2번째 | C 62% · U 30% · R 6% · RR 1.5% · AR 0.5% |
| 3번째 (보장) | R 55% · RR 20% · AR 10% · SR 8% · SAR 3% · UR 1.5% · S 2% · SSR 0.5% |

### 📔 한국판 카드 도감
- **실제 한국판 포켓몬 카드 360장** (6개 세트) 수록
  — 포켓몬 카드 151 · 샤이니트레저 ex · 흑염의 지배자 · 변환의 가면 · 스텔라미라클 · 초전브레이커
- 실제 카드에 찍히는 **10등급** 표기와 배지 색을 그대로 따릅니다

| 등급 | 이름 | 장수 | 등급 | 이름 | 장수 |
| --- | --- | ---: | --- | --- | ---: |
| C | 커먼 | 92 | SAR | 스페셜 아트 레어 | 15 |
| U | 언커먼 | 58 | UR | 울트라 레어 | 6 |
| R | 레어 | 51 | S | 이로치 레어 | 42 |
| RR | 더블 레어 | 28 | SSR | 이로치 울트라 레어 | 4 |
| AR | 아트 레어 | 41 | SR | 슈퍼 레어 | 23 |

- 등급별 필터(전체 · C·U · R · RR · AR · SR · SAR·UR · S·SSR · 모은 것), 수집 진행률, `✨ SR+` 카운트
- 카드를 누르면 큰 그림과 세트·카드 번호를 볼 수 있습니다 (못 모은 카드는 잠금)
- 카드 그림은 한국 공식 포켓몬 카드 사이트에서 불러오며, 한 번 받은 그림은 기기에 캐시됩니다.
  (그림을 처음 볼 때만 인터넷이 필요하고, 학습·도감 기록 자체는 오프라인에서도 그대로 남습니다.)

---

## 빌드 환경

| 항목 | 값 |
| --- | --- |
| 언어 | Kotlin 1.9.24 |
| 빌드 도구 | Android Gradle Plugin 8.5.2 · Gradle 8.7 |
| JDK | 17 |
| compileSdk / targetSdk | 34 (Android 14) |
| minSdk | 24 (Android 7.0) |
| 화면 | 세로 고정, XML 레이아웃 (View Binding 미사용) |
| 테스트 | JUnit4 + Robolectric 4.13 |

### APK 만들기

```bash
# 1) JDK 17 과 Android SDK(플랫폼 34, 빌드 도구 34.0.0) 설치
# 2) SDK 경로 지정 (Android Studio 로 열면 자동 생성)
echo "sdk.dir=$HOME/Android/Sdk" > local.properties

# 3) 디버그 APK 빌드
./gradlew assembleDebug

# 결과: app/build/outputs/apk/debug/app-debug.apk
```

Android Studio에서는 **File → Open** 으로 이 폴더를 열고 ▶ 실행하면 됩니다.

### 단위 테스트

```bash
./gradlew test          # JUnit + Robolectric (문제 생성·받아쓰기 채점·보상·팩 확률·프로필 저장 등)
```

---

## 설치 방법

1. 📥 [최신 릴리스의 `pocket-study-debug.apk`](https://github.com/skimgh20/Poket-study/releases/latest/download/pocket-study-debug.apk) 를 폰으로 내려받습니다.
2. 내려받은 파일을 열고, 안내가 나오면 **"이 출처의 앱 설치 허용"** 을 켭니다.
3. **설치** 를 누르면 끝. (Play 스토어를 거치지 않는 디버그 서명 APK입니다.)

PC에서 연결해 설치하려면:

```bash
adb install -r pocket-study-debug.apk
```

> 처음 설치하거나, 서명이 다른 APK가 이미 있으면 기존 앱을 지우고 설치해야 할 수 있습니다.
> 앱 안의 학습 기록은 기기(SharedPreferences)에만 저장되므로, 앱을 지우면 함께 사라집니다.

---

## 프로젝트 구조

```
app/src/main/java/com/skimgh20/pocketstudy/
├── MainActivity.kt      # 공부 · 카드팩 · 도감 3개 탭, 퀴즈 진행과 보상 지급
├── PackActivity.kt      # 카드팩 개봉 화면 (찢기 → 3장 공개 → 3D 플립)
├── BoosterPackView.kt   # 부스터팩 찢기 커스텀 뷰
├── Questions.kt         # 문제은행·문제 생성기·받아쓰기 채점·보상 규칙
├── Speech.kt            # 받아쓰기 문장 TTS (한국어·천천히, 실패해도 안전)
├── Cards.kt             # 카드 10등급 모델과 assets JSON 로더
├── PackOpener.kt        # 팩 3장 등급 추첨 규칙 (3번째 장 R 이상 보장)
├── ProfileStore.kt      # 큰아이/작은아이별 포인트·팩·도감 저장
├── CardGridAdapter.kt   # 도감 그리드
├── CardSlotLayout.kt    # 카드 슬롯 레이아웃
├── ImageLoader.kt       # 카드 그림 로더 (메모리 + 디스크 캐시)
└── GradeStyle.kt        # 등급별 색·배지 스타일

app/src/main/assets/pokemon_cards.json   # 한국판 카드 360장 데이터
app/src/main/res/                        # 레이아웃·드로어블·아이콘
app/src/test/                            # Robolectric 단위 테스트
tools/                                   # 카드 데이터 수집·가공 스크립트 (Python)
```

---

## 카드 데이터

`app/src/main/assets/pokemon_cards.json` 은 [한국 공식 포켓몬 카드 게임 사이트](https://pokemoncard.co.kr) 의
공개 카드 정보(이름·세트·카드 번호·레어도·그림 주소)를 `tools/` 스크립트로 모아 만든 것입니다.
카드는 각 세트에서 등급이 고르게 섞이도록 골라 360장으로 정리했습니다.

포켓몬, 포켓몬 캐릭터 이름, 카드 이미지와 텍스트의 권리는 **Nintendo / Creatures Inc. / GAME FREAK inc.** 에 있습니다.
이 앱은 아이들이 공부를 이어 가도록 만든 **비공식 개인 학습용 프로젝트**이며, 상업적 이용이나 재배포를 위한 것이 아닙니다.

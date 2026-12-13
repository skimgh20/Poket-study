package com.skimgh20.pocketstudy

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.time.Duration
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import java.security.MessageDigest

/**
 * 개발용: 실제 화면을 PNG 로 떠서 눈으로 확인한다. (앱 동작과는 무관한 미리보기)
 * 결과는 /workspace/downloads/pocket-study-preview-*.png
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w420dp-h900dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PreviewScreenshotTest {

    private val width = 1080
    private val height = 2300

    private fun capture(view: View, name: String, taller: Int = height, beforeDraw: (() -> Unit)? = null) {
        view.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(taller, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, width, taller)
        beforeDraw?.invoke()
        val bmp = Bitmap.createBitmap(width, taller, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        val dir = File("/workspace/downloads")
        dir.mkdirs()
        FileOutputStream(File(dir, name)).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun captureStudyScreen() {
        val store = ProfileStore(ApplicationProvider.getApplicationContext())
        store.reset(Profile.BIG)
        store.reset(Profile.SMALL)
        store.setCurrentProfile(Profile.BIG)
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        capture(activity.window.decorView, "pocket-study-preview-study.png")
    }

    @Test
    fun captureToddlerScreen() {
        val store = ProfileStore(ApplicationProvider.getApplicationContext())
        store.reset(Profile.BIG)
        store.reset(Profile.SMALL)
        store.setCurrentProfile(Profile.SMALL)
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        capture(activity.window.decorView, "pocket-study-preview-toddler.png")
    }

    @Test
    fun captureResultScreen() {
        val store = ProfileStore(ApplicationProvider.getApplicationContext())
        store.reset(Profile.BIG)
        store.setCurrentProfile(Profile.BIG)
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        repeat(5) {
            val grid = activity.findViewById<android.widget.GridLayout>(R.id.optionsGrid)
            if (grid.childCount > 0) {
                grid.getChildAt(0).performClick()
            } else {
                // 종합에 섞여 나온 받아쓰기 문제는 정답을 적고 제출한다.
                activity.findViewById<android.widget.EditText>(R.id.dictationInput)
                    .setText(activity.currentQuestion()!!.correctAnswer)
                activity.findViewById<android.widget.TextView>(R.id.submitButton).performClick()
            }
            activity.findViewById<View>(R.id.nextButton).performClick()
        }
        capture(activity.window.decorView, "pocket-study-preview-result.png")
    }

    // ---------------------------------------------------------------- 받아쓰기 화면 미리보기

    @Test
    fun captureDictationTyping() {
        val store = freshStore()
        store.setCurrentProfile(Profile.BIG)
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        activity.startSubject(Subject.DICTATION)
        // 아이가 힌트를 열고 문장을 쓰다 만 순간
        activity.findViewById<android.widget.TextView>(R.id.hintButton).performClick()
        val answer = activity.currentQuestion()!!.correctAnswer
        val typing = if (answer.length > 4) answer.dropLast(1) else answer
        activity.findViewById<android.widget.EditText>(R.id.dictationInput).setText(typing)
        // 입력한 글자가 자리 잡도록 한 번 돌려 준 뒤 찍는다. (미리보기용)
        shadowOf(Looper.getMainLooper()).idle()
        capture(activity.window.decorView, "pocket-study-preview-dictation.png")
    }

    @Test
    fun captureDictationGraded() {
        val store = freshStore()
        store.setCurrentProfile(Profile.BIG)
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        activity.startSubject(Subject.DICTATION)
        val answer = activity.currentQuestion()!!.correctAnswer
        // 흔하게 하는 실수(띄어쓰기 빼먹기, 마지막 글자 빼먹기)로 제출한 순간
        val wrong = if (answer.contains(" ")) answer.replace(" ", "") else answer.dropLast(1)
        activity.findViewById<android.widget.EditText>(R.id.dictationInput).setText(wrong)
        shadowOf(Looper.getMainLooper()).idle()
        activity.findViewById<android.widget.TextView>(R.id.submitButton).performClick()
        // 채점 화면은 비교 카드와 해설까지 길어져서, 한 장에 다 담기게 조금 길게 찍는다.
        capture(activity.window.decorView, "pocket-study-preview-dictation-graded.png", taller = 3000)
    }

    @Test
    fun capturePackTab() {
        val store = ProfileStore(ApplicationProvider.getApplicationContext())
        store.reset(Profile.BIG)
        store.setCurrentProfile(Profile.BIG)
        store.addPacks(Profile.BIG, 2)
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        activity.findViewById<View>(R.id.tabPack).performClick()
        capture(activity.window.decorView, "pocket-study-preview-pack.png")
    }

    @Test
    fun captureDexTab() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = ProfileStore(context)
        store.reset(Profile.BIG)
        store.setCurrentProfile(Profile.BIG)
        val repo = CardRepository(context)
        store.addCards(Profile.BIG, repo.cards.take(9).map { it.id })
        repo.cards.take(9).forEach { seedImage(context, it.imageSmall) }
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        activity.findViewById<View>(R.id.tabDex).performClick()
        Thread.sleep(2500)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1200))
        capture(activity.window.decorView, "pocket-study-preview-dex.png")
    }

    @Test
    fun capturePackSealed() {
        val store = ProfileStore(ApplicationProvider.getApplicationContext())
        store.reset(Profile.BIG)
        store.setCurrentProfile(Profile.BIG)
        store.addPacks(Profile.BIG, 1)
        val intent = Intent(ApplicationProvider.getApplicationContext(), PackActivity::class.java)
            .putExtra(PackActivity.EXTRA_PROFILE, Profile.BIG.key)
        val activity = Robolectric.buildActivity(PackActivity::class.java, intent).setup().get()
        shadowOf(Looper.getMainLooper()).idle()
        capture(activity.window.decorView, "pocket-study-preview-pack-sealed.png")
    }

    @Test
    fun capturePackCards() {
        val store = ProfileStore(ApplicationProvider.getApplicationContext())
        store.reset(Profile.BIG)
        store.setCurrentProfile(Profile.BIG)
        store.addPacks(Profile.BIG, 1)
        val intent = Intent(ApplicationProvider.getApplicationContext(), PackActivity::class.java)
            .putExtra(PackActivity.EXTRA_PROFILE, Profile.BIG.key)
        val activity = Robolectric.buildActivity(PackActivity::class.java, intent).setup().get()
        activity.findViewById<View>(R.id.packView).performClick()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1500))
        capture(activity.window.decorView, "pocket-study-preview-pack-cards.png")
    }

    @Test
    fun capturePackCardFlipped() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = ProfileStore(context)
        store.reset(Profile.BIG)
        store.setCurrentProfile(Profile.BIG)
        store.addPacks(Profile.BIG, 1)
        val intent = Intent(context, PackActivity::class.java)
            .putExtra(PackActivity.EXTRA_PROFILE, Profile.BIG.key)
        val activity = Robolectric.buildActivity(PackActivity::class.java, intent).setup().get()
        activity.findViewById<View>(R.id.packView).performClick()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1500))
        activity.drawnCards.forEach { seedImage(context, it.card.imageLarge) }
        repeat(3) { i ->
            activity.findViewById<android.widget.LinearLayout>(R.id.cardRow)
                .getChildAt(i).findViewById<View>(R.id.cardHolder).performClick()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(400))
        }
        Thread.sleep(2000)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1000))
        capture(activity.window.decorView, "pocket-study-preview-pack-flipped.png")
    }

    @Test
    fun capturePackHalfTorn() {
        val store = ProfileStore(ApplicationProvider.getApplicationContext())
        store.reset(Profile.BIG)
        store.setCurrentProfile(Profile.BIG)
        store.addPacks(Profile.BIG, 1)
        val intent = Intent(ApplicationProvider.getApplicationContext(), PackActivity::class.java)
            .putExtra(PackActivity.EXTRA_PROFILE, Profile.BIG.key)
        val activity = Robolectric.buildActivity(PackActivity::class.java, intent).setup().get()
        val pack = activity.findViewById<BoosterPackView>(R.id.packView)
        pack.tearProgress = 0.55f
        capture(activity.window.decorView, "pocket-study-preview-pack-torn.png")
    }

    @Test
    fun capturePackCardsWithArtwork() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = ProfileStore(context)
        store.reset(Profile.BIG)
        store.setCurrentProfile(Profile.BIG)
        store.addPacks(Profile.BIG, 1)
        val intent = Intent(context, PackActivity::class.java)
            .putExtra(PackActivity.EXTRA_PROFILE, Profile.BIG.key)
        val activity = Robolectric.buildActivity(PackActivity::class.java, intent).setup().get()
        // 실제 카드 그림을 미리 받아 두고 카드를 펼친 뒤 찍는다.
        activity.findViewById<View>(R.id.packView).performClick()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1500))
        activity.drawnCards.forEach { seedImage(context, it.card.imageLarge) }
        println("seeded: " + activity.drawnCards.map { File(context.cacheDir, "cardimg/" + md5(it.card.imageLarge) + ".img").length() })
        repeat(3) { i ->
            activity.findViewById<android.widget.LinearLayout>(R.id.cardRow)
                .getChildAt(i).findViewById<View>(R.id.cardHolder).performClick()
        }
        Thread.sleep(3000)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(2500))
        capture(activity.window.decorView, "pocket-study-preview-pack-artwork.png")
    }

    // ---------------------------------------------------------------- v1.5.0 미리보기 (별 상점 · AI 배틀)

    @Test
    fun captureShopPreview() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = freshStore()
        store.setCurrentProfile(Profile.BIG)
        store.addPoints(Profile.BIG, 180)
        store.addPacks(Profile.BIG, 1, PackKind.RARE)
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        activity.findViewById<View>(R.id.tabPack).performClick()
        val decor = activity.window.decorView
        decor.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
        )
        decor.layout(0, 0, width, height)
        val scroll = activity.findViewById<android.widget.ScrollView>(R.id.screenPack)
        val shopRow = activity.findViewById<View>(R.id.shopBasicRow)
        val density = context.resources.displayMetrics.density
        val offset = (shopRow.top - (110 * density)).toInt()
        scroll.scrollTo(0, offset.coerceAtLeast(0))
        shadowOf(Looper.getMainLooper()).idle()
        capture(decor, "pocket-study-preview-shop.png")
    }

    @Test
    fun captureBattlePreview() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = freshStore()
        store.setCurrentProfile(Profile.BIG)
        val repo = CardRepository(context)
        val mine = repo.cards.first { it.grade == CardGrade.SR }
        store.addCard(Profile.BIG, mine.id)
        seedImage(context, mine.imageLarge)

        val intent = Intent(context, BattleActivity::class.java)
            .putExtra(BattleActivity.EXTRA_PROFILE, Profile.BIG.key)
        val activity = Robolectric.buildActivity(BattleActivity::class.java, intent).setup().get()
        activity.beginBattle(mine)
        seedImage(context, activity.engineOrNull()!!.enemy.card.imageLarge)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
        activity.findViewById<View>(R.id.attackButton).performClick()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(320))
        Thread.sleep(1500)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(150))
        activity.settleHpBars()
        capture(activity.window.decorView, "pocket-study-preview-battle.png", taller = 1760)
    }

    // ---------------------------------------------------------------- 개편 화면 미리보기

    private fun freshStore(): ProfileStore {
        val store = ProfileStore(ApplicationProvider.getApplicationContext())
        store.reset(Profile.BIG)
        store.reset(Profile.SMALL)
        return store
    }

    private fun captureToddlerQuestion(activity: MainActivity, name: String, match: (String) -> Boolean) {
        val grid = activity.findViewById<android.widget.GridLayout>(R.id.optionsGrid)
        val prompt = activity.findViewById<android.widget.TextView>(R.id.questionPrompt)
        repeat(60) {
            if (match(prompt.text.toString())) {
                capture(activity.window.decorView, name)
                return
            }
            if (activity.findViewById<View>(R.id.resultPanel).visibility == View.VISIBLE) {
                activity.findViewById<android.widget.TextView>(R.id.againButton).performClick()
            } else {
                grid.getChildAt(0).performClick()
                activity.findViewById<android.widget.TextView>(R.id.nextButton).performClick()
            }
        }
        println("$name: 조건에 맞는 문제를 찾지 못해 마지막 화면을 찍어요")
        capture(activity.window.decorView, name)
    }

    @Test
    fun captureToddlerKoreanQuestion() {
        val store = freshStore()
        store.setCurrentProfile(Profile.SMALL)
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        captureToddlerQuestion(activity, "pocket-study-preview-toddler-korean.png") { prompt ->
            prompt == "이 그림은 무엇일까요?" || prompt.contains("첫 글자") || prompt.contains("낱말을 완성")
        }
    }

    @Test
    fun captureToddlerMathQuestion() {
        val store = freshStore()
        store.setCurrentProfile(Profile.SMALL)
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        captureToddlerQuestion(activity, "pocket-study-preview-toddler-math.png") { prompt ->
            prompt.contains(" + ") || prompt.contains("몇 개")
        }
    }

    @Test
    fun captureDexWithGradeBadges() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = freshStore()
        store.setCurrentProfile(Profile.BIG)
        val repo = CardRepository(context)
        // 등급마다 한 장씩 모아 두면 배지가 골고루 보인다.
        val picks = CardGrade.values().mapNotNull { grade -> repo.byGrade(grade).firstOrNull() }
        store.addCards(Profile.BIG, picks.map { it.id })
        picks.forEach { seedImage(context, it.imageSmall) }
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        activity.findViewById<View>(R.id.tabDex).performClick()
        // 등급마다 한 장씩 모은 것만 보여 주면 배지가 한 화면에 다 보인다.
        activity.filterChip(MainActivity.DexFilter.OWNED).performClick()
        val decor = activity.window.decorView
        decor.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
        )
        decor.layout(0, 0, width, height)
        activity.findViewById<android.widget.HorizontalScrollView>(R.id.filterScroll)
            .fullScroll(View.FOCUS_RIGHT)
        shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(2500)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1200))
        capture(decor, "pocket-study-preview-dex-grades.png")
    }

    @Test
    fun captureCardDialogWithGrade() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = freshStore()
        store.setCurrentProfile(Profile.BIG)
        val repo = CardRepository(context)
        val card = repo.cards.first { it.grade == CardGrade.SAR }
        store.addCard(Profile.BIG, card.id)
        seedImage(context, card.imageLarge)
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        activity.findViewById<View>(R.id.tabDex).performClick()
        activity.filterChip(MainActivity.DexFilter.SPECIAL).performClick()
        val position = repo.cards.filter { it.grade == CardGrade.SAR || it.grade == CardGrade.UR }
            .indexOfFirst { it.id == card.id }
        val grid = activity.findViewById<android.widget.GridView>(R.id.dexGrid)
        grid.performItemClick(null, position, position.toLong())
        shadowOf(Looper.getMainLooper()).idle()
        val dialog = ShadowDialog.getLatestDialog()
        capture(dialog.window!!.decorView, "pocket-study-preview-card-dialog.png")
    }

    @Test
    fun capturePackWithHighGrade() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = freshStore()
        store.setCurrentProfile(Profile.BIG)

        var best: PackActivity? = null
        var attempts = 0
        while (best == null && attempts < 14) {
            attempts++
            store.addPacks(Profile.BIG, 1)
            val intent = Intent(context, PackActivity::class.java)
                .putExtra(PackActivity.EXTRA_PROFILE, Profile.BIG.key)
            val controller = Robolectric.buildActivity(PackActivity::class.java, intent).setup()
            val candidate = controller.get()
            candidate.findViewById<View>(R.id.packView).performClick()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1400))
            if (candidate.drawnCards.any { it.card.grade.rank >= CardGrade.AR.rank }) {
                best = candidate
            } else {
                controller.destroy()
            }
        }
        val activity = best ?: return
        println("high grade pack: " + activity.drawnCards.map { it.card.grade.code })
        // 뒤집기 전 등급 색 글로우
        capture(activity.window.decorView, "pocket-study-preview-pack-grade-glow.png")

        activity.drawnCards.forEach { seedImage(context, it.card.imageLarge) }
        val row = activity.findViewById<android.widget.LinearLayout>(R.id.cardRow)
        repeat(3) { i -> row.getChildAt(i).findViewById<View>(R.id.cardHolder).performClick() }
        Thread.sleep(2500)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(2000))
        capture(activity.window.decorView, "pocket-study-preview-pack-grade-badge.png")
    }

    private fun seedImage(context: android.content.Context, url: String) {
        val dir = File(context.cacheDir, "cardimg").apply { mkdirs() }
        val target = File(dir, md5(url) + ".img")
        if (target.exists() && target.length() > 1000) return
        val ok = runCatching {
            URL(url).openConnection().apply {
                connectTimeout = 15000
                readTimeout = 20000
                setRequestProperty("User-Agent", "PocketStudy/1.0 (family app)")
            }.getInputStream().use { input ->
                FileOutputStream(target).use { out -> input.copyTo(out, 64 * 1024) }
            }
            true
        }.getOrElse { false }
        println("download $url -> $ok (${target.length()})")
    }

    private fun md5(s: String): String =
        MessageDigest.getInstance("MD5").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
}

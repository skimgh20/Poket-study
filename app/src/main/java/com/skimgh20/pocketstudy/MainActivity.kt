package com.skimgh20.pocketstudy

import android.animation.ObjectAnimator
import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.GridLayout
import android.widget.GridView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var store: ProfileStore
    private lateinit var repo: CardRepository
    private lateinit var engine: QuestionEngine
    private lateinit var images: ImageLoader
    private lateinit var adapter: CardGridAdapter

    /** 받아쓰기 문장을 읽어 주는 TTS 도우미 (없거나 실패해도 null 로 두고 계속 동작) */
    private var speech: Speech? = null

    /** 과목 칩 순서 — 화면에 그린 순서와 같다. */
    private val subjectOrder = listOf(
        Subject.MATH, Subject.ENGLISH, Subject.KOREAN, Subject.DICTATION, Subject.MIX
    )

    private var profile = Profile.BIG
    private var subject = Subject.MIX
    private var session: QuizSession? = null
    private var filter: DexFilter = DexFilter.ALL
    private var optionViews = ArrayList<TextView>()
    private var currentTab = TAB_STUDY

    enum class DexFilter(val label: String, val grades: Set<CardGrade>) {
        ALL("전체", emptySet()),
        BASIC("C·U", setOf(CardGrade.C, CardGrade.U)),
        RARE("R", setOf(CardGrade.R)),
        DOUBLE("RR", setOf(CardGrade.RR)),
        ART("AR", setOf(CardGrade.AR)),
        SUPER("SR", setOf(CardGrade.SR)),
        SPECIAL("SAR·UR", setOf(CardGrade.SAR, CardGrade.UR)),
        SHINY("S·SSR", setOf(CardGrade.S, CardGrade.SSR)),
        OWNED("모은 것", emptySet())
    }

    // 상단 / 탭
    private lateinit var pointsChip: TextView
    private lateinit var packsChip: TextView
    private lateinit var profileBig: TextView
    private lateinit var profileSmall: TextView
    private lateinit var tabStudy: TextView
    private lateinit var tabPack: TextView
    private lateinit var tabDex: TextView

    // 공부 화면
    private lateinit var screenStudy: View
    private lateinit var screenPack: View
    private lateinit var screenDex: View
    private lateinit var subjectRow: View
    private lateinit var studyTitle: TextView
    private lateinit var studySub: TextView
    private lateinit var subjectViews: List<TextView>
    private lateinit var progressText: TextView
    private lateinit var questionCard: View
    private lateinit var questionEmoji: TextView
    private lateinit var questionPrompt: TextView
    private lateinit var questionSub: TextView
    private lateinit var colorSwatch: View
    private lateinit var optionsGrid: GridLayout
    private lateinit var dictationPanel: View
    private lateinit var listenButton: TextView
    private lateinit var hintButton: TextView
    private lateinit var hintText: TextView
    private lateinit var dictationInput: EditText
    private lateinit var submitButton: TextView
    private lateinit var dictationCompare: View
    private lateinit var myAnswerText: TextView
    private lateinit var answerText: TextView
    private lateinit var dictationNote: TextView
    private lateinit var feedbackText: TextView
    private lateinit var nextButton: TextView
    private lateinit var resultPanel: View
    private lateinit var resultTitle: TextView
    private lateinit var resultDetail: TextView
    private lateinit var openPackButton: TextView
    private lateinit var againButton: TextView

    // 팩 화면
    private lateinit var packBall: BoosterPackView
    private lateinit var packCountText: TextView
    private lateinit var packOpenButton: TextView
    private lateinit var packNeedHint: TextView
    private lateinit var goDexButton: TextView

    // 도감 화면
    private lateinit var dexProgress: TextView
    private lateinit var dexTopCount: TextView
    private lateinit var dexBar: ProgressBar
    private lateinit var dexGrid: GridView
    private lateinit var filterRow: LinearLayout
    private val filterChips = LinkedHashMap<DexFilter, TextView>()

    private val studyReturnCode = 1001
    private val packReturnCode = 1002

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = ProfileStore(this)
        repo = CardRepository(this)
        engine = QuestionEngine()
        images = ImageLoader.get(this)
        profile = store.currentProfile()
        speech = Speech(this).also { helper ->
            // 엔진이 준비되지 못하면 소리 대신 힌트가 열리게 한다.
            helper.onUnavailable = { runCatching { if (!isFinishing) onSpeechUnavailable() } }
        }

        setContentView(R.layout.activity_main)
        bindViews()
        setupListeners()

        adapter = CardGridAdapter(this, images) { cardId -> store.ownedCount(profile, cardId) }
        dexGrid.adapter = adapter

        buildFilterChips()
        updateProfileChips()
        updateHeader()
        selectTab(TAB_STUDY)
        startQuiz()
        updateDex()
    }

    override fun onDestroy() {
        speech?.shutdown()
        speech = null
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        if (::store.isInitialized) {
            updateHeader()
            if (currentTab == TAB_PACK) updatePackTab()
            if (currentTab == TAB_DEX) updateDex()
        }
    }

    // ------------------------------------------------------------------ 바인딩

    private fun bindViews() {
        pointsChip = findViewById(R.id.pointsChip)
        packsChip = findViewById(R.id.packsChip)
        profileBig = findViewById(R.id.profileBig)
        profileSmall = findViewById(R.id.profileSmall)
        tabStudy = findViewById(R.id.tabStudy)
        tabPack = findViewById(R.id.tabPack)
        tabDex = findViewById(R.id.tabDex)

        screenStudy = findViewById(R.id.screenStudy)
        screenPack = findViewById(R.id.screenPack)
        screenDex = findViewById(R.id.screenDex)
        subjectRow = findViewById(R.id.subjectRow)
        studyTitle = findViewById(R.id.studyTitle)
        studySub = findViewById(R.id.studySub)
        subjectViews = listOf(
            findViewById(R.id.subjectMath),
            findViewById(R.id.subjectEnglish),
            findViewById(R.id.subjectKorean),
            findViewById(R.id.subjectDictation),
            findViewById(R.id.subjectMix)
        )
        progressText = findViewById(R.id.progressText)
        questionCard = findViewById(R.id.questionCard)
        questionEmoji = findViewById(R.id.questionEmoji)
        questionPrompt = findViewById(R.id.questionPrompt)
        questionSub = findViewById(R.id.questionSub)
        colorSwatch = findViewById(R.id.colorSwatch)
        optionsGrid = findViewById(R.id.optionsGrid)
        dictationPanel = findViewById(R.id.dictationPanel)
        listenButton = findViewById(R.id.listenButton)
        hintButton = findViewById(R.id.hintButton)
        hintText = findViewById(R.id.hintText)
        dictationInput = findViewById(R.id.dictationInput)
        submitButton = findViewById(R.id.submitButton)
        dictationCompare = findViewById(R.id.dictationCompare)
        myAnswerText = findViewById(R.id.myAnswerText)
        answerText = findViewById(R.id.answerText)
        dictationNote = findViewById(R.id.dictationNote)
        feedbackText = findViewById(R.id.feedbackText)
        nextButton = findViewById(R.id.nextButton)
        resultPanel = findViewById(R.id.resultPanel)
        resultTitle = findViewById(R.id.resultTitle)
        resultDetail = findViewById(R.id.resultDetail)
        openPackButton = findViewById(R.id.openPackButton)
        againButton = findViewById(R.id.againButton)

        packBall = findViewById(R.id.packBall)
        packCountText = findViewById(R.id.packCountText)
        packOpenButton = findViewById(R.id.packOpenButton)
        packNeedHint = findViewById(R.id.packNeedHint)
        goDexButton = findViewById(R.id.goDexButton)

        dexProgress = findViewById(R.id.dexProgress)
        dexTopCount = findViewById(R.id.dexTopCount)
        dexBar = findViewById(R.id.dexBar)
        dexGrid = findViewById(R.id.dexGrid)
        filterRow = findViewById(R.id.filterRow)
    }

    private fun setupListeners() {
        profileBig.setOnClickListener { switchProfile(Profile.BIG) }
        profileSmall.setOnClickListener { switchProfile(Profile.SMALL) }

        tabStudy.setOnClickListener { selectTab(TAB_STUDY) }
        tabPack.setOnClickListener { selectTab(TAB_PACK) }
        tabDex.setOnClickListener { selectTab(TAB_DEX) }

        subjectViews.forEachIndexed { index, view ->
            view.setOnClickListener {
                subject = subjectOrder[index]
                startQuiz()
            }
        }

        listenButton.setOnClickListener { speakCurrent(showTipWhenUnavailable = true) }
        hintButton.setOnClickListener { toggleHint() }
        submitButton.setOnClickListener { onSubmitDictation() }
        dictationInput.setOnEditorActionListener { _, _, _ ->
            onSubmitDictation()
            true
        }

        nextButton.setOnClickListener { onNext() }
        openPackButton.setOnClickListener { openPackScreen() }
        againButton.setOnClickListener { startQuiz() }

        packOpenButton.setOnClickListener { openPackScreen() }
        goDexButton.setOnClickListener { selectTab(TAB_DEX) }

        dexGrid.onItemClickListener = android.widget.AdapterView.OnItemClickListener { _, _, position, _ ->
            val card = adapter.getItem(position)
            if (store.ownedCount(profile, card.id) > 0) showCardDialog(card)
            else Toast.makeText(this, "아직 못 모은 카드예요! 팩을 뜯어 봐요 🎁", Toast.LENGTH_SHORT).show()
        }

        // 팩 탭의 부스터팩 살랑살랑
        ObjectAnimator.ofFloat(packBall, View.ROTATION, -5f, 3f).apply {
            duration = 1400
            repeatMode = ObjectAnimator.REVERSE
            repeatCount = ObjectAnimator.INFINITE
        }.start()
    }

    // ------------------------------------------------------------------ 프로필

    private fun switchProfile(next: Profile) {
        if (next == profile) return
        profile = next
        store.setCurrentProfile(next)
        updateProfileChips()
        updateHeader()
        startQuiz()
        updateDex()
        if (currentTab == TAB_PACK) updatePackTab()
        Toast.makeText(this, "${next.emoji} ${next.shortLabel} 모드로 바꿨어요", Toast.LENGTH_SHORT).show()
    }

    private fun updateProfileChips() {
        profileBig.isSelected = profile == Profile.BIG
        profileSmall.isSelected = profile == Profile.SMALL
        profileBig.setTextColor(if (profile == Profile.BIG) Color.parseColor("#0B1026") else Color.parseColor("#F5F7FF"))
        profileSmall.setTextColor(if (profile == Profile.SMALL) Color.parseColor("#0B1026") else Color.parseColor("#F5F7FF"))
    }

    private fun updateHeader() {
        pointsChip.text = "⭐ ${store.points(profile)}"
        packsChip.text = "🎁 ${store.packs(profile)}"
    }

    // ------------------------------------------------------------------ 공부

    private fun startQuiz() {
        val isSmall = profile == Profile.SMALL
        subjectRow.visibility = if (isSmall) View.GONE else View.VISIBLE
        studyTitle.text = if (isSmall) "🐣 한글·숫자 놀이" else "오늘의 5문제"
        studySub.visibility = if (isSmall) View.VISIBLE else View.GONE
        subjectViews.forEachIndexed { index, view ->
            val selected = subject == subjectOrder[index]
            view.isSelected = selected
            view.setTextColor(if (selected) Color.parseColor("#0B1026") else Color.parseColor("#F5F7FF"))
        }
        resultPanel.visibility = View.GONE
        questionCard.visibility = View.VISIBLE
        feedbackText.text = ""
        nextButton.visibility = View.GONE
        speech?.stop()
        hideDictationUi()
        session = QuizSession(engine.makeQuiz(profile, subject, 5))
        showQuestion()
    }

    private fun showQuestion() {
        val s = session ?: return
        val q = s.current()
        if (q == null) {
            finishQuiz()
            return
        }
        questionCard.visibility = View.VISIBLE
        feedbackText.text = ""
        nextButton.visibility = View.GONE

        progressText.text = "문제 ${s.currentIndex + 1} / ${s.total}   ·   맞힌 문제 ${s.correctCount}"
        questionEmoji.text = q.emoji
        questionEmoji.visibility = if (q.emoji.isBlank()) View.GONE else View.VISIBLE
        questionEmoji.setTextSize(if (q.bigOptions) 30f else 28f)
        questionPrompt.text = q.prompt
        questionPrompt.setTextSize(if (q.bigOptions) 26f else 22f)
        questionSub.text = q.sub
        questionSub.visibility = if (q.sub.isBlank()) View.GONE else View.VISIBLE

        val color = q.colorArgb
        if (color != null) {
            colorSwatch.visibility = View.VISIBLE
            colorSwatch.background = GradientDrawable().apply {
                cornerRadius = 28f
                setColor(color)
                setStroke(dp(3), Color.parseColor("#33406E"))
            }
        } else {
            colorSwatch.visibility = View.GONE
        }

        if (q.isDictation) showDictation() else showChoices(q)
    }

    // ------------------------------------------------------------------ 받아쓰기

    private fun showDictation() {
        optionsGrid.visibility = View.GONE
        optionsGrid.removeAllViews()
        optionViews.clear()
        dictationPanel.visibility = View.VISIBLE
        dictationInput.setText("")
        dictationInput.isEnabled = true
        submitButton.isEnabled = true
        submitButton.alpha = 1f
        dictationCompare.visibility = View.GONE
        hintButton.text = "💡 힌트 보기"
        hintText.visibility = View.GONE
        hintText.text = ""
        listenButton.isEnabled = true
        if (speech?.available == true) {
            speakCurrent()
        } else {
            // 소리를 낼 수 없는 기기에서도 막히지 않게 첫 글자 힌트를 바로 보여 준다.
            revealHint()
        }
    }

    private fun showChoices(q: Question) {
        hideDictationUi()
        optionsGrid.visibility = View.VISIBLE
        optionsGrid.removeAllViews()
        optionViews.clear()
        buildOptions(q)
    }

    private fun hideDictationUi() {
        if (::dictationPanel.isInitialized) dictationPanel.visibility = View.GONE
        speech?.stop()
    }

    /** 지금 문제의 문장을 한국어로 천천히 읽어 준다. */
    private fun speakCurrent(showTipWhenUnavailable: Boolean = false) {
        val q = session?.current() ?: return
        if (!q.isDictation) return
        val helper = speech
        val spoken = helper?.speak(q.speakText) == true
        if (!spoken) {
            if (showTipWhenUnavailable) {
                Toast.makeText(this, "이 기기에서는 소리가 나지 않아요. 힌트를 보고 풀어 봐요 💡", Toast.LENGTH_LONG).show()
            }
            revealHint()
        }
    }

    /** 소리를 낼 수 없을 때: 지금이 받아쓰기 문제라면 첫 글자 힌트를 바로 보여 준다. */
    private fun onSpeechUnavailable() {
        if (::hintText.isInitialized && session?.current()?.isDictation == true) revealHint()
    }

    private fun toggleHint() {
        if (!::hintText.isInitialized) return
        if (hintText.visibility == View.VISIBLE) {
            hintText.visibility = View.GONE
            hintButton.text = "💡 힌트 보기"
        } else {
            revealHint()
        }
    }

    /** 첫 글자만 보여 주는 힌트를 띄운다. */
    private fun revealHint() {
        val item = session?.current()?.dictation ?: return
        hintText.text = "첫 글자 힌트: ${item.firstLetterHint}"
        hintText.visibility = View.VISIBLE
        hintButton.text = "💡 힌트 숨기기"
    }

    /** 아이가 직접 적은 답을 채점한다. */
    private fun onSubmitDictation() {
        val s = session ?: return
        val q = s.current() ?: return
        val item = q.dictation ?: return
        if (s.hasAnsweredCurrent) return

        val typed = dictationInput.text?.toString().orEmpty()
        if (DictationGrader.normalize(typed).isEmpty()) {
            Toast.makeText(this, "적은 답이 없어요. 들은 대로 적어 봐요!", Toast.LENGTH_SHORT).show()
            return
        }

        val correct = s.submitText(typed) ?: return
        dictationInput.isEnabled = false
        submitButton.isEnabled = false
        submitButton.alpha = 0.5f
        hideKeyboard()

        if (correct) {
            feedbackText.setTextColor(Color.parseColor("#42D392"))
            feedbackText.text = "정답이야! 🎉  ${q.explanation}"
            dictationCompare.visibility = View.GONE
        } else {
            feedbackText.setTextColor(Color.parseColor("#FF8A9B"))
            feedbackText.text = "아쉽다! 어디가 달랐는지 봐 봐"
            dictationCompare.visibility = View.VISIBLE
            myAnswerText.text = "내가 쓴 답: ${DictationGrader.normalize(typed)}"
            answerText.text = "정답: ${item.sentence}"
            dictationNote.text = DictationGrader.note(typed, item.sentence)
        }
        nextButton.visibility = View.VISIBLE
        nextButton.text = if (s.currentIndex + 1 >= s.total) "결과 보기 →" else "다음 문제 →"
        progressText.text = "문제 ${s.currentIndex + 1} / ${s.total}   ·   맞힌 문제 ${s.correctCount}"
    }

    private fun hideKeyboard() {
        runCatching {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(dictationInput.windowToken, 0)
        }
    }

    private fun buildOptions(q: Question) {
        optionsGrid.removeAllViews()
        optionViews.clear()
        val big = q.bigOptions
        optionsGrid.columnCount = if (big) 2 else 1

        q.options.forEachIndexed { index, text ->
            val tv = TextView(this).apply {
                this.text = text
                gravity = android.view.Gravity.CENTER
                setTextColor(Color.parseColor("#F5F7FF"))
                setTextSize(if (big) android.util.TypedValue.COMPLEX_UNIT_SP else android.util.TypedValue.COMPLEX_UNIT_SP, if (big) 24f else 18f)
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                background = optionBackground(Color.parseColor("#273257"), Color.parseColor("#3E4C80"))
                isClickable = true
                isFocusable = true
                setPadding(dp(8), dp(10), dp(8), dp(10))
                minHeight = dp(if (big) 84 else 60)
            }
            val lp = GridLayout.LayoutParams()
            lp.width = 0
            lp.height = if (big) dp(92) else ViewGroup.LayoutParams.WRAP_CONTENT
            lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
            lp.setMargins(dp(5), dp(5), dp(5), dp(5))
            tv.layoutParams = lp
            tv.setOnClickListener { onAnswer(index) }
            optionsGrid.addView(tv)
            optionViews.add(tv)
        }
    }

    private fun onAnswer(choice: Int) {
        val s = session ?: return
        val q = s.current() ?: return
        val correct = s.submit(choice) ?: return

        optionViews.forEachIndexed { index, view ->
            view.isEnabled = false
            view.background = when {
                index == q.correctIndex -> optionBackground(Color.parseColor("#1E7A4F"), Color.parseColor("#42D392"))
                index == choice -> optionBackground(Color.parseColor("#7A1E33"), Color.parseColor("#FF6B81"))
                else -> optionBackground(Color.parseColor("#1A2140"), Color.parseColor("#2A3358"))
            }
            if (index == q.correctIndex || index == choice) {
                view.setTextColor(Color.parseColor("#FFFFFF"))
            } else {
                view.setTextColor(Color.parseColor("#8E99C4"))
            }
        }

        if (correct) {
            feedbackText.setTextColor(Color.parseColor("#42D392"))
            feedbackText.text = "정답이야! 🎉  ${q.explanation}"
        } else {
            feedbackText.setTextColor(Color.parseColor("#FF8A9B"))
            feedbackText.text = "아쉽다! 정답은 ‘${q.correctAnswer}’  ${q.explanation}"
        }
        nextButton.visibility = View.VISIBLE
        nextButton.text = if (s.currentIndex + 1 >= s.total) "결과 보기 →" else "다음 문제 →"
        progressText.text = "문제 ${s.currentIndex + 1} / ${s.total}   ·   맞힌 문제 ${s.correctCount}"
    }

    private fun onNext() {
        val s = session ?: return
        if (s.advance()) showQuestion() else finishQuiz()
    }

    private fun finishQuiz() {
        val s = session ?: return
        if (s.total == 0) return
        val points = Rewards.pointsFor(s.correctCount, s.total)
        val packs = Rewards.packsFor(s.correctCount, s.total)
        store.addPoints(profile, points)
        store.addPacks(profile, packs)
        store.addStudyResult(profile, s.total, s.correctCount)

        questionCard.visibility = View.GONE
        optionsGrid.removeAllViews()
        optionsGrid.visibility = View.VISIBLE
        optionViews.clear()
        hideDictationUi()
        feedbackText.text = ""
        nextButton.visibility = View.GONE
        colorSwatch.visibility = View.GONE
        progressText.text = "오늘의 ${s.total}문제 완료!"

        resultPanel.visibility = View.VISIBLE
        resultTitle.text = if (s.correctCount == s.total) "만점! 완벽해 🏆" else "5문제 완료! 🎉"
        resultDetail.text = "정답 ${s.correctCount} / ${s.total}   ·   ⭐ +$points   ·   🎁 카드팩 +$packs"
        updateHeader()
    }

    // ------------------------------------------------------------------ 팩

    private fun updatePackTab() {
        val count = store.packs(profile)
        packCountText.text = "가진 카드팩 ${count}개"
        packOpenButton.isEnabled = count > 0
        packOpenButton.alpha = if (count > 0) 1f else 0.45f
        packOpenButton.text = if (count > 0) "팩 뜯기" else "팩이 없어요"
        packNeedHint.text = if (count > 0) {
            "팩을 뜯고 카드를 한 장씩 뒤집어 봐요!"
        } else {
            "공부를 5문제 마치면 팩을 받을 수 있어요"
        }
    }

    private fun openPackScreen() {
        updatePackTab()
        if (store.packs(profile) <= 0) {
            Toast.makeText(this, "카드팩이 없어요. 공부를 5문제 마치면 팩을 받아요!", Toast.LENGTH_SHORT).show()
            selectTab(TAB_STUDY)
            return
        }
        val intent = Intent(this, PackActivity::class.java)
        intent.putExtra(PackActivity.EXTRA_PROFILE, profile.key)
        @Suppress("DEPRECATION")
        startActivityForResult(intent, packReturnCode)
    }

    // ------------------------------------------------------------------ 도감

    /** 전체·C·U·R·RR·AR·SR·SAR·UR·S·SSR·모은 것 — 가로 스크롤 칩 */
    private fun buildFilterChips() {
        filterRow.removeAllViews()
        filterChips.clear()
        val density = resources.displayMetrics.density
        DexFilter.values().forEach { f ->
            val chip = TextView(this).apply {
                text = f.label
                gravity = android.view.Gravity.CENTER
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13f)
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                background = getDrawable(R.drawable.bg_chip)
                isClickable = true
                isFocusable = true
                setPadding((14 * density).toInt(), 0, (14 * density).toInt(), 0)
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                (36 * density).toInt()
            )
            lp.marginEnd = (6 * density).toInt()
            chip.layoutParams = lp
            chip.setOnClickListener {
                filter = f
                updateDex()
            }
            filterRow.addView(chip)
            filterChips[f] = chip
        }
        filter = DexFilter.ALL
    }

    /** 테스트에서 등급 필터 칩을 누를 수 있게 열어 둔다. */
    internal fun filterChip(filter: DexFilter): TextView = filterChips.getValue(filter)

    /** 테스트·미리보기에서 지금 문제를 확인할 수 있게 열어 둔다. */
    internal fun currentQuestion(): Question? = session?.current()

    /** 테스트·미리보기에서 받아쓰기 세트를 바로 시작할 수 있게 열어 둔다. */
    internal fun startSubject(next: Subject) {
        subject = next
        startQuiz()
    }

    private fun updateDex() {
        val owned = store.collection(profile)
        val all = repo.cards
        dexProgress.text = "${owned.count { it.value > 0 }} / ${all.size} 수집"
        val top = all.filter { it.grade.rank >= CardGrade.SR.rank }
        val topOwned = top.count { (owned[it.id] ?: 0) > 0 }
        dexTopCount.text = "✨ SR+ $topOwned / ${top.size}"
        dexBar.max = 100
        dexBar.progress = if (all.isEmpty()) 0 else (owned.count { it.value > 0 } * 100 / all.size)

        filterChips.forEach { (f, chip) ->
            chip.isSelected = filter == f
            chip.setTextColor(if (filter == f) Color.parseColor("#0B1026") else Color.parseColor("#F5F7FF"))
        }

        val list = when (filter) {
            DexFilter.ALL -> all
            DexFilter.OWNED -> all.filter { (owned[it.id] ?: 0) > 0 }
            else -> all.filter { it.grade in filter.grades }
        }
        adapter.submit(list)
    }

    private fun showCardDialog(card: PokemonCard) {
        val dialog = Dialog(this)
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_card, null)
        dialog.setContentView(view)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.92).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        val frame = view.findViewById<View>(R.id.dialogFrame)
        frame.background = GradeStyle.frame(this, card.grade)
        val image = view.findViewById<ImageView>(R.id.dialogImage)
        images.load(card.imageLarge, image, maxSide = ImageLoader.FULL_MAX_SIDE)

        val badge = view.findViewById<TextView>(R.id.dialogGradeBadge)
        badge.text = GradeStyle.badgeText(card.grade)
        badge.background = GradeStyle.badge(this, card.grade)
        badge.setTextColor(GradeStyle.BADGE_TEXT)

        view.findViewById<TextView>(R.id.dialogName).text = card.nameKo
        val count = store.ownedCount(profile, card.id)
        view.findViewById<TextView>(R.id.dialogMeta).text =
            "${card.grade.code} · ${card.grade.label} · 보유 ×$count"
        view.findViewById<TextView>(R.id.dialogRarity).text =
            "${card.whereFrom()} · 원본 표기 · ${card.rarity}"
        view.findViewById<TextView>(R.id.dialogClose).setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    // ------------------------------------------------------------------ 탭

    private fun selectTab(tab: Int) {
        currentTab = tab
        screenStudy.visibility = if (tab == TAB_STUDY) View.VISIBLE else View.GONE
        screenPack.visibility = if (tab == TAB_PACK) View.VISIBLE else View.GONE
        screenDex.visibility = if (tab == TAB_DEX) View.VISIBLE else View.GONE

        val active = Color.parseColor("#FFCB05")
        val inactive = Color.parseColor("#A9B4D8")
        tabStudy.setTextColor(if (tab == TAB_STUDY) active else inactive)
        tabPack.setTextColor(if (tab == TAB_PACK) active else inactive)
        tabDex.setTextColor(if (tab == TAB_DEX) active else inactive)

        when (tab) {
            TAB_PACK -> updatePackTab()
            TAB_DEX -> updateDex()
        }
    }

    // ------------------------------------------------------------------ 도우미

    private fun optionBackground(fill: Int, stroke: Int): GradientDrawable = GradientDrawable().apply {
        cornerRadius = dp(16).toFloat()
        setColor(fill)
        setStroke(dp(1), stroke)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val TAB_STUDY = 0
        const val TAB_PACK = 1
        const val TAB_DEX = 2
    }
}

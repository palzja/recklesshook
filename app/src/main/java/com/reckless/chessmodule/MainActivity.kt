package com.reckless.chessmodule

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.highcapable.yukihookapi.YukiHook
import com.highcapable.yukihookapi.hook.log.YLog
import com.highcapable.yukihookapi.runtime.bridge.FrameworkServiceBridge
import com.reckless.chessmodule.engine.AnalysisListener
import com.reckless.chessmodule.engine.HumanizeLine
import com.reckless.chessmodule.engine.HumanizeSelector
import com.reckless.chessmodule.engine.AnalysisRequest
import com.reckless.chessmodule.engine.AnalysisUpdate
import com.reckless.chessmodule.engine.PvLine
import com.reckless.chessmodule.engine.SearchResult
import com.reckless.chessmodule.engine.UciEngine
import com.reckless.chessmodule.engine.UciEngineException
import com.reckless.chessmodule.engine.fenSideToMove
import com.reckless.chessmodule.overlay.EngineScore
import com.reckless.chessmodule.overlay.ScoreFormat
import com.reckless.chessmodule.overlay.Side
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

class MainActivity : Activity() {

    private lateinit var statusPill: TextView
    private lateinit var statusText: TextView
    private lateinit var versionText: TextView
    private lateinit var savedText: TextView
    private lateinit var engineEnabled: Switch
    private lateinit var moveTimeSeek: SeekBar
    private lateinit var moveTimeValue: TextView
    private lateinit var depthSeek: SeekBar
    private lateinit var depthValue: TextView
    private lateinit var multiPv1: Button
    private lateinit var multiPv2: Button
    private lateinit var multiPv3: Button
    private lateinit var threads1: Button
    private lateinit var threads2: Button
    private lateinit var showArrow: Switch
    private lateinit var onlyMyTurn: Switch
    private lateinit var showEval: Switch
    private lateinit var showEvalBar: Switch
    private lateinit var showDetail: Switch
    private lateinit var humanize: Switch
    private lateinit var maxLossSeek: SeekBar
    private lateinit var maxLossValue: TextView
    private lateinit var arrowOpacitySeek: SeekBar
    private lateinit var arrowOpacityValue: TextView
    private lateinit var presetFast: Button
    private lateinit var presetBalanced: Button
    private lateinit var presetStrong: Button
    private lateinit var presetNatural: Button
    private lateinit var cornerTL: Button
    private lateinit var cornerTR: Button
    private lateinit var cornerBL: Button
    private lateinit var cornerBR: Button
    private lateinit var sizeSmall: Button
    private lateinit var sizeMedium: Button
    private lateinit var sizeLarge: Button
    private lateinit var testHumanizeButton: Button
    private lateinit var testButton: Button
    private lateinit var testProgress: ProgressBar
    private lateinit var testStatus: TextView
    private lateinit var testOutput: TextView

    private var serviceBridge: FrameworkServiceBridge? = null
    private var summaryText: String? = null
    private var selectedMultiPv: Int = Config.DEFAULT_MULTI_PV
    private var selectedThreads: Int = Config.DEFAULT_THREADS
    private var selectedBadgeCorner: Int = Config.DEFAULT_BADGE_CORNER
    private var selectedTextSize: Int = Config.DEFAULT_TEXT_SIZE

    private var testRunning = false
    private var testGeneration = 0L

    @Volatile
    private var testEngine: UciEngine? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusPill = findViewById(R.id.statusPill)
        statusText = findViewById(R.id.statusText)
        versionText = findViewById(R.id.versionText)
        savedText = findViewById(R.id.savedText)
        engineEnabled = findViewById(R.id.engineEnabled)
        moveTimeSeek = findViewById(R.id.moveTimeSeek)
        moveTimeValue = findViewById(R.id.moveTimeValue)
        depthSeek = findViewById(R.id.depthSeek)
        depthValue = findViewById(R.id.depthValue)
        multiPv1 = findViewById(R.id.multiPv1)
        multiPv2 = findViewById(R.id.multiPv2)
        multiPv3 = findViewById(R.id.multiPv3)
        threads1 = findViewById(R.id.threads1)
        threads2 = findViewById(R.id.threads2)
        showArrow = findViewById(R.id.showArrow)
        onlyMyTurn = findViewById(R.id.onlyMyTurn)
        showEval = findViewById(R.id.showEval)
        showEvalBar = findViewById(R.id.showEvalBar)
        showDetail = findViewById(R.id.showDetail)
        humanize = findViewById(R.id.humanize)
        maxLossSeek = findViewById(R.id.maxLossSeek)
        maxLossValue = findViewById(R.id.maxLossValue)
        arrowOpacitySeek = findViewById(R.id.arrowOpacitySeek)
        arrowOpacityValue = findViewById(R.id.arrowOpacityValue)
        presetFast = findViewById(R.id.presetFast)
        presetBalanced = findViewById(R.id.presetBalanced)
        presetStrong = findViewById(R.id.presetStrong)
        presetNatural = findViewById(R.id.presetNatural)
        cornerTL = findViewById(R.id.cornerTL)
        cornerTR = findViewById(R.id.cornerTR)
        cornerBL = findViewById(R.id.cornerBL)
        cornerBR = findViewById(R.id.cornerBR)
        sizeSmall = findViewById(R.id.sizeSmall)
        sizeMedium = findViewById(R.id.sizeMedium)
        sizeLarge = findViewById(R.id.sizeLarge)
        testHumanizeButton = findViewById(R.id.testHumanizeButton)
        testButton = findViewById(R.id.testButton)
        testProgress = findViewById(R.id.testProgress)
        testStatus = findViewById(R.id.testStatus)
        testOutput = findViewById(R.id.testOutput)

        versionText.text = getString(R.string.version_format, BuildConfig.VERSION_NAME)

        setupControls()
        bind(Config.read(this))

        findViewById<Button>(R.id.saveButton).setOnClickListener { saveSettings() }

        refreshStatus(false)
        serviceBridge = YukiHook.Status.observeFrameworkService(null, object : FrameworkServiceBridge {
            override fun onServiceChanged(available: Boolean) {
                val sync = if (available) {
                    Config.pushToShared(this@MainActivity)
                } else {
                    Config.SyncState.UNAVAILABLE
                }
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    if (summaryText != null) {
                        renderSync(sync)
                    }
                    refreshStatus(available)
                }
            }
        })
    }

    override fun onDestroy() {
        testGeneration++
        testRunning = false
        val engine = testEngine
        testEngine = null
        if (engine != null) {
            Thread({
                runCatching { engine.shutdown() }
            }, "reckless-test-shutdown").apply { isDaemon = true }.start()
        }
        serviceBridge?.unregister()
        serviceBridge = null
        super.onDestroy()
    }

    private fun setupControls() {
        moveTimeSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                updateMoveTimeLabel()
                updatePresetSelection()
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
        depthSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                updateDepthLabel()
                updatePresetSelection()
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
        multiPv1.setOnClickListener { selectMultiPv(1) }
        multiPv2.setOnClickListener { selectMultiPv(2) }
        multiPv3.setOnClickListener { selectMultiPv(3) }
        threads1.setOnClickListener { selectThreads(1) }
        threads2.setOnClickListener { selectThreads(2) }
        testButton.setOnClickListener { runEngineTest() }
        testHumanizeButton.setOnClickListener { runEngineTest(humanizeTest = true) }

        presetFast.setOnClickListener { applyPreset(Preset.FAST) }
        presetBalanced.setOnClickListener { applyPreset(Preset.BALANCED) }
        presetStrong.setOnClickListener { applyPreset(Preset.STRONG) }
        presetNatural.setOnClickListener { applyPreset(Preset.NATURAL) }

        cornerTL.setOnClickListener { selectBadgeCorner(0) }
        cornerTR.setOnClickListener { selectBadgeCorner(1) }
        cornerBL.setOnClickListener { selectBadgeCorner(2) }
        cornerBR.setOnClickListener { selectBadgeCorner(3) }
        sizeSmall.setOnClickListener { selectTextSize(0) }
        sizeMedium.setOnClickListener { selectTextSize(1) }
        sizeLarge.setOnClickListener { selectTextSize(2) }

        maxLossSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                updateMaxLossLabel()
                updatePresetSelection()
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
        arrowOpacitySeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                updateArrowOpacityLabel()
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
        humanize.setOnCheckedChangeListener { _, _ -> updatePresetSelection() }
        engineEnabled.setOnCheckedChangeListener { _, _ -> updatePresetSelection() }
    }

    private fun applyPreset(preset: Preset) {
        val tuning = preset.tuning
        moveTimeSeek.progress =
            ((tuning.moveTimeMs - Config.MIN_MOVE_TIME_MS) / MOVE_TIME_STEP_MS.toFloat())
                .roundToInt()
                .coerceIn(0, MOVE_TIME_MAX_PROGRESS)
        depthSeek.progress = tuning.depth.coerceIn(0, UI_MAX_DEPTH)
        selectedMultiPv = tuning.multiPv.coerceIn(Config.MIN_MULTI_PV, Config.MAX_MULTI_PV)
        selectedThreads = tuning.threads.coerceIn(Config.MIN_THREADS, Config.MAX_THREADS)
        humanize.isChecked = tuning.humanize
        maxLossSeek.progress = tuning.maxLossCp.coerceIn(0, Config.MAX_MAX_LOSS_CP)
        updateMoveTimeLabel()
        updateDepthLabel()
        updateMaxLossLabel()
        updateSegmentedSelection()
    }

    private fun currentTuning(): EngineTuning = EngineTuning(
        moveTimeMs = moveTimeFromSeek(),
        depth = depthSeek.progress,
        multiPv = selectedMultiPv,
        threads = selectedThreads,
        humanize = humanize.isChecked,
        maxLossCp = maxLossSeek.progress
    )

    /** Highlights the preset whose tuning matches the controls; none when edited by hand. */
    private fun updatePresetSelection() {
        val match = Preset.matching(currentTuning())
        presetFast.isSelected = match == Preset.FAST
        presetBalanced.isSelected = match == Preset.BALANCED
        presetStrong.isSelected = match == Preset.STRONG
        presetNatural.isSelected = match == Preset.NATURAL
    }

    private fun selectBadgeCorner(index: Int) {
        selectedBadgeCorner = index.coerceIn(0, Config.MAX_BADGE_CORNER)
        updateSegmentedSelection()
    }

    private fun selectTextSize(index: Int) {
        selectedTextSize = index.coerceIn(0, Config.MAX_TEXT_SIZE)
        updateSegmentedSelection()
    }

    private fun arrowOpacity(): Int =
        Config.MIN_ARROW_OPACITY + arrowOpacitySeek.progress

    private fun updateMaxLossLabel() {
        maxLossValue.text = getString(R.string.max_loss_value, maxLossSeek.progress)
    }

    private fun updateArrowOpacityLabel() {
        arrowOpacityValue.text = getString(R.string.arrow_opacity_value, arrowOpacity())
    }

    private fun selectMultiPv(value: Int) {
        selectedMultiPv = value.coerceIn(Config.MIN_MULTI_PV, Config.MAX_MULTI_PV)
        updateSegmentedSelection()
    }

    private fun selectThreads(value: Int) {
        selectedThreads = value.coerceIn(Config.MIN_THREADS, Config.MAX_THREADS)
        updateSegmentedSelection()
    }

    private fun updateSegmentedSelection() {
        multiPv1.isSelected = selectedMultiPv == 1
        multiPv2.isSelected = selectedMultiPv == 2
        multiPv3.isSelected = selectedMultiPv == 3
        threads1.isSelected = selectedThreads == 1
        threads2.isSelected = selectedThreads == 2
        cornerTL.isSelected = selectedBadgeCorner == 0
        cornerTR.isSelected = selectedBadgeCorner == 1
        cornerBL.isSelected = selectedBadgeCorner == 2
        cornerBR.isSelected = selectedBadgeCorner == 3
        sizeSmall.isSelected = selectedTextSize == 0
        sizeMedium.isSelected = selectedTextSize == 1
        sizeLarge.isSelected = selectedTextSize == 2
        updatePresetSelection()
    }

    private fun moveTimeFromSeek(): Int =
        Config.MIN_MOVE_TIME_MS + moveTimeSeek.progress * MOVE_TIME_STEP_MS

    private fun updateMoveTimeLabel() {
        moveTimeValue.text = getString(R.string.move_time_value, moveTimeFromSeek())
    }

    private fun updateDepthLabel() {
        val depth = depthSeek.progress
        depthValue.text = if (depth <= 0) {
            getString(R.string.depth_time_only)
        } else {
            getString(R.string.depth_value, depth)
        }
    }

    private fun saveSettings() {
        val parsed = parseSettings()
        val result = Config.write(this, parsed.settings)
        bind(result.settings)
        summaryText = getString(
            if (parsed.adjusted) R.string.saved_summary_adjusted else R.string.saved_summary,
            result.settings.moveTimeMs,
            result.settings.depth,
            result.settings.multiPv
        )
        renderSync(result.sync)
        Toast.makeText(this, R.string.saved, Toast.LENGTH_SHORT).show()
    }

    private fun parseSettings(): ParsedSettings {
        val requested = Config.Settings(
            engineEnabled = engineEnabled.isChecked,
            moveTimeMs = moveTimeFromSeek(),
            depth = depthSeek.progress,
            multiPv = selectedMultiPv,
            showArrow = showArrow.isChecked,
            onlyMyTurn = onlyMyTurn.isChecked,
            showEval = showEval.isChecked,
            threads = selectedThreads,
            showDetail = showDetail.isChecked,
            showEvalBar = showEvalBar.isChecked,
            humanize = humanize.isChecked,
            maxLossCp = maxLossSeek.progress,
            badgeCorner = selectedBadgeCorner,
            textSize = selectedTextSize,
            arrowOpacity = arrowOpacity()
        )
        val normalized = Config.sanitize(requested)
        val adjusted = normalized != requested
        return ParsedSettings(normalized, adjusted)
    }

    private fun renderSync(sync: Config.SyncState) {
        val summary = summaryText ?: return
        val syncText = getString(
            when (sync) {
                Config.SyncState.SYNCED -> R.string.sync_synced
                Config.SyncState.UNAVAILABLE -> R.string.sync_unavailable
                Config.SyncState.FAILED -> R.string.sync_failed
            }
        )
        savedText.text = "$summary\n$syncText"
        savedText.setTextColor(
            when (sync) {
                Config.SyncState.SYNCED -> getColor(R.color.accent)
                Config.SyncState.UNAVAILABLE -> getColor(R.color.warning)
                Config.SyncState.FAILED -> getColor(R.color.error)
            }
        )
    }

    private fun bind(settings: Config.Settings) {
        engineEnabled.isChecked = settings.engineEnabled
        val clampedMoveTime = settings.moveTimeMs.coerceIn(UI_MIN_MOVE_TIME_MS, UI_MAX_MOVE_TIME_MS)
        moveTimeSeek.progress = ((clampedMoveTime - Config.MIN_MOVE_TIME_MS) / MOVE_TIME_STEP_MS.toFloat())
            .roundToInt()
            .coerceIn(0, MOVE_TIME_MAX_PROGRESS)
        depthSeek.progress = settings.depth.coerceIn(0, UI_MAX_DEPTH)
        selectedMultiPv = settings.multiPv.coerceIn(Config.MIN_MULTI_PV, Config.MAX_MULTI_PV)
        selectedThreads = settings.threads.coerceIn(Config.MIN_THREADS, Config.MAX_THREADS)
        showArrow.isChecked = settings.showArrow
        onlyMyTurn.isChecked = settings.onlyMyTurn
        showEval.isChecked = settings.showEval
        showEvalBar.isChecked = settings.showEvalBar
        showDetail.isChecked = settings.showDetail
        humanize.isChecked = settings.humanize
        maxLossSeek.progress = settings.maxLossCp.coerceIn(0, Config.MAX_MAX_LOSS_CP)
        selectedBadgeCorner = settings.badgeCorner.coerceIn(0, Config.MAX_BADGE_CORNER)
        selectedTextSize = settings.textSize.coerceIn(0, Config.MAX_TEXT_SIZE)
        arrowOpacitySeek.progress = settings.arrowOpacity
            .coerceIn(Config.MIN_ARROW_OPACITY, Config.MAX_ARROW_OPACITY) - Config.MIN_ARROW_OPACITY
        updateMoveTimeLabel()
        updateDepthLabel()
        updateMaxLossLabel()
        updateArrowOpacityLabel()
        updateSegmentedSelection()
    }

    private fun refreshStatus(serviceAvailable: Boolean) {
        val text = runCatching {
            val active = YukiHook.Status.isModuleActive
            val executor = YukiHook.Status.Executor
            buildString {
                append("Framework service: ").append(if (serviceAvailable) "connected" else "not connected")
                append("\nModule active: ").append(active)
                if (active) {
                    append("\nFramework: ").append(executor.name).append(" ").append(executor.version)
                    append(" (API ").append(executor.apiVersion).append(")")
                }
                append("\nScope targets: com.chess, com.splendapps.checkmate")
            }
        }.getOrElse {
            YLog.warn("Status check failed: ${it.message}")
            getString(R.string.status_loading)
        }
        statusText.text = text
        statusPill.text = getString(
            if (serviceAvailable) R.string.status_connected else R.string.status_disconnected
        )
        statusPill.setBackgroundResource(
            if (serviceAvailable) R.drawable.bg_pill_green else R.drawable.bg_pill_amber
        )
    }

    // ---------------------------------------------------------------------------------------------
    // In-app engine test bench
    // ---------------------------------------------------------------------------------------------

    private fun runEngineTest(humanizeTest: Boolean = false) {
        if (testRunning) return
        val binary = resolveEngineBinary()
        if (binary == null) {
            showTestError(getString(R.string.test_binary_missing))
            return
        }

        testRunning = true
        val generation = ++testGeneration
        testButton.isEnabled = false
        testHumanizeButton.isEnabled = false
        testProgress.visibility = View.VISIBLE
        testStatus.setTextColor(getColor(R.color.text_secondary))
        testStatus.setText(R.string.test_engine_thinking)
        testOutput.visibility = View.GONE
        testOutput.text = getString(R.string.test_no_result)

        Thread({
            val engine = UciEngine(binary.absolutePath, "Reckless")
            testEngine = engine
            var finishedResult: SearchResult? = null
            var finishedName: String? = null
            var failure: String? = null
            try {
                if (!runCatching { binary.canExecute() }.getOrDefault(false)) {
                    runCatching { binary.setExecutable(true, false) }
                }
                engine.start(HANDSHAKE_TIMEOUT_MS)
                engine.setOption("Hash", "16")
                engine.setOption("Threads", "1")
                engine.setPositionStartpos()

                val latch = CountDownLatch(1)
                var completion: SearchResult? = null
                val listener = object : AnalysisListener {
                    override fun onUpdate(update: AnalysisUpdate) {
                        val line = update.lines.firstOrNull { it.multipv == 1 } ?: update.latest
                        postToUi(generation) {
                            if (completion == null && testRunning) {
                                testStatus.text = if (line.depth > 0) {
                                    getString(R.string.test_engine_thinking_depth, line.depth)
                                } else {
                                    getString(R.string.test_engine_thinking)
                                }
                            }
                        }
                    }

                    override fun onComplete(result: SearchResult) {
                        completion = result
                        latch.countDown()
                    }
                }
                val started = engine.analyze(
                    AnalysisRequest(
                        movetimeMs = TEST_MOVETIME_MS,
                        multiPV = if (humanizeTest) Config.MAX_MULTI_PV else 1
                    ),
                    listener
                )
                if (!started) throw UciEngineException(getString(R.string.test_analyze_failed))
                if (!latch.await(TEST_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                    runCatching { engine.stop() }
                    throw UciEngineException(getString(R.string.test_timeout))
                }
                val result = completion ?: throw UciEngineException(getString(R.string.test_unknown_error))
                if (result.error != null) throw UciEngineException(result.error)
                finishedResult = result
                finishedName = engine.engineUciName ?: "Reckless"
            } catch (t: Throwable) {
                failure = t.message?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName
            } finally {
                runCatching { engine.shutdown() }
                if (testEngine === engine) testEngine = null
            }

            val result = finishedResult
            val name = finishedName
            val error = failure
            postToUi(generation) {
                finishTestUi()
                if (result != null) {
                    if (humanizeTest) {
                        showHumanizeResult(result)
                    } else {
                        showTestResult(result, name ?: "Reckless")
                    }
                } else {
                    showTestError(error ?: getString(R.string.test_unknown_error))
                }
            }
        }, "reckless-engine-test").apply { isDaemon = true }.start()
    }

    private fun finishTestUi() {
        testRunning = false
        testButton.isEnabled = true
        testHumanizeButton.isEnabled = true
        testProgress.visibility = View.GONE
    }

    private fun showTestResult(result: SearchResult, engineName: String) {
        val pv = result.lines.firstOrNull { it.multipv == 1 } ?: result.lines.firstOrNull()
        val bestMove = result.bestMove ?: getString(R.string.test_no_move)
        val scoreText = formatTestScore(pv, result.fen)
        val depth = pv?.depth ?: 0
        val nps = pv?.nps ?: 0L
        val output = buildString {
            append(getString(R.string.test_result_name, engineName)).append('\n')
            append(getString(R.string.test_result_move, bestMove)).append('\n')
            append(getString(R.string.test_result_score, scoreText)).append('\n')
            append(getString(R.string.test_result_depth, depth)).append('\n')
            append(getString(R.string.test_result_nps, ScoreFormat.formatNps(nps)))
        }
        testStatus.setTextColor(getColor(R.color.accent))
        testStatus.setText(R.string.test_engine_done)
        testOutput.setTextColor(getColor(R.color.text_primary))
        testOutput.text = output
        testOutput.visibility = View.VISIBLE
    }

    private fun showTestError(message: String) {
        testRunning = false
        testButton.isEnabled = true
        testHumanizeButton.isEnabled = true
        testProgress.visibility = View.GONE
        testStatus.setTextColor(getColor(R.color.error))
        testStatus.setText(R.string.test_engine_failed)
        testOutput.setTextColor(getColor(R.color.error))
        testOutput.text = getString(R.string.test_error_prefix, message)
        testOutput.visibility = View.VISIBLE
    }

    /**
     * Runs the same picker the overlay uses and prints every candidate with its loss, so the
     * feature can be checked on the device without watching the board.
     */
    private fun showHumanizeResult(result: SearchResult) {
        val lines = result.lines.sortedBy { it.multipv }
            .map { HumanizeLine(it.firstMove.orEmpty(), it.multipv, it.scoreCp, it.mateIn) }
            .filter { it.uci.isNotBlank() }
        val maxLoss = maxLossSeek.progress
        val pick = HumanizeSelector.pick(lines, maxLoss, result.fen.hashCode())
        val output = if (pick == null) {
            getString(R.string.test_humanize_none)
        } else {
            val best = lines.firstOrNull()?.let { HumanizeSelector.scoreOf(it) }
            buildString {
                for (line in lines) {
                    val value = HumanizeSelector.scoreOf(line) ?: continue
                    val loss = if (best == null) 0 else (best - value).coerceAtLeast(0)
                    append(
                        getString(
                            R.string.test_humanize_line,
                            line.multipv,
                            line.uci,
                            formatTestScore(
                                PvLine(multipv = line.multipv, scoreCp = line.cp, mateIn = line.mateIn),
                                result.fen
                            ),
                            loss
                        )
                    ).append('\n')
                }
                append(getString(R.string.test_humanize_picked, pick.uci, pick.lossCp))
            }
        }
        testStatus.setTextColor(getColor(R.color.accent))
        testStatus.setText(R.string.test_engine_done)
        testOutput.setTextColor(getColor(R.color.text_primary))
        testOutput.text = output
        testOutput.visibility = View.VISIBLE
    }

    private fun formatTestScore(pv: PvLine?, fen: String): String {
        if (pv == null) return "—"
        val raw: EngineScore = pv.scoreCp?.let { EngineScore.Centipawns(it) }
            ?: pv.mateIn?.let { EngineScore.Mate(it) }
            ?: return "—"
        val side = if (fenSideToMove(fen) == 'b') Side.BLACK else Side.WHITE
        val whiteScore = ScoreFormat.toWhitePerspective(raw, side)
        return ScoreFormat.formatWhitePov(whiteScore)
    }

    private fun postToUi(generation: Long, block: () -> Unit) {
        runOnUiThread {
            if (generation != testGeneration || isFinishing || isDestroyed) return@runOnUiThread
            block()
        }
    }

    private fun resolveEngineBinary(): File? {
        val info = applicationInfo
        if (info == null) return null
        val candidates = ArrayList<File>()

        val nativeDir = info.nativeLibraryDir
        if (!nativeDir.isNullOrEmpty()) {
            val dir = File(nativeDir)
            candidates += File(dir, ENGINE_LIB_NAME)
            runCatching { dir.listFiles() }.getOrNull()?.forEach { file ->
                if (file.isFile && file.name == ENGINE_LIB_NAME) candidates += file
            }
        }

        val sourceDir = info.sourceDir
        if (!sourceDir.isNullOrEmpty()) {
            val base = File(sourceDir).parentFile
            if (base != null) {
                val libRoot = File(base, "lib")
                runCatching { libRoot.listFiles() }.getOrNull()?.forEach { abiDir ->
                    if (abiDir.isDirectory) {
                        candidates += File(abiDir, ENGINE_LIB_NAME)
                        runCatching { abiDir.listFiles() }.getOrNull()?.forEach { file ->
                            if (file.isFile && file.name == ENGINE_LIB_NAME) candidates += file
                        }
                    }
                }
                runCatching { Build.SUPPORTED_ABIS }.getOrNull()?.forEach { abi ->
                    candidates += File(File(libRoot, mapAbiDir(abi)), ENGINE_LIB_NAME)
                }
                candidates += File(base, ENGINE_LIB_NAME)
            }
        }

        val seen = HashSet<String>()
        for (candidate in candidates) {
            if (!seen.add(candidate.absolutePath)) continue
            if (runCatching { candidate.isFile && candidate.canRead() }.getOrDefault(false)) {
                return candidate
            }
        }
        return null
    }

    private fun mapAbiDir(abi: String): String = when (abi) {
        "arm64-v8a" -> "arm64"
        "armeabi-v7a", "armeabi" -> "arm"
        "x86_64" -> "x86_64"
        "x86" -> "x86"
        else -> abi
    }

    private data class ParsedSettings(
        val settings: Config.Settings,
        val adjusted: Boolean
    )

    companion object {
        private const val MOVE_TIME_STEP_MS = 50
        private const val UI_MIN_MOVE_TIME_MS = Config.MIN_MOVE_TIME_MS
        private const val UI_MAX_MOVE_TIME_MS = 5_000
        private const val MOVE_TIME_MAX_PROGRESS = (UI_MAX_MOVE_TIME_MS - UI_MIN_MOVE_TIME_MS) / MOVE_TIME_STEP_MS
        private const val UI_MAX_DEPTH = 30
        private const val TEST_MOVETIME_MS = 800L
        private const val TEST_TIMEOUT_SECONDS = 15L
        private const val HANDSHAKE_TIMEOUT_MS = 10_000L
        private const val ENGINE_LIB_NAME = "libreckless.so"
    }
}

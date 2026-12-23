package com.example.pocketlauncher.engine

import java.util.Locale

/** Deliberately structured, bounded diagnostics. No raw logs, game names, URIs or credentials. */
internal enum class DiagnosticEvent(val label: String) {
    BOOT_FAILED("Game preparation or core opening failed"),
    RUNTIME_FAILED("Gameplay stopped unexpectedly"),
    NATIVE_BRIDGE_UNAVAILABLE("Native bridge unavailable"),
    AUDIO_UNAVAILABLE("Audio output could not initialise"),
    AUDIO_WRITE_FAILED("Audio output write failed"),
    STATE_OPERATION_FAILED("Save-state or disc/controller operation failed"),
    AUTO_STATE_FAILED("Automatic resume save failed"),
    BATTERY_SAVE_FAILED("In-game save write failed"),
    GPU_FALLBACK("OpenGL ES presentation fell back to Canvas")
}

internal enum class DiagnosticRenderer(val label: String) {
    UNKNOWN("Not measured"), CANVAS("Canvas"), GLES_STARTING("OpenGL ES (starting)"),
    GLES("OpenGL ES"), CANVAS_FALLBACK("Canvas (fallback)"), PSP_GLES("Native GLES / PPSSPP"), SATURN_GLES("Native GLES / YabaSanshiro"), DREAMCAST_GLES("Native GLES / Flycast"), N64_GLES("Native GLES / Mupen64Plus-Next"), GAMECUBE_GLES("Native GLES / Dolphin");

    companion object {
        fun fromLabel(label: String) = entries.firstOrNull { it.label == label } ?: UNKNOWN
    }
}

internal enum class DiagnosticStorage(val label: String) {
    UNKNOWN("Not measured"), MEMORY("ROM loaded into memory"), STAGED("Local compatibility copy"),
    DIRECT("Direct seekable disc access")
}

internal enum class DiagnosticPhase(val label: String) {
    STARTING("Preparing game"), OPENED("Core opened"), PLAYING("Gameplay measured"),
    ENDED("Session ended"), FAILED("Session failed"), CANCELLED("Cancelled before gameplay")
}

internal enum class GpuTestStatus(val label: String) {
    NOT_RUN("Not run"), STARTING("Starting"), PRESENTED("Frames presented"),
    FAILED("Failed"), CANCELLED("Stopped before first frame")
}

internal data class DeviceReport(
    val appVersion: String, val manufacturer: String, val model: String,
    val androidVersion: String, val sdk: Int, val abi: String,
    val displayWidth: Int, val displayHeight: Int, val refreshHz: Float, val densityDpi: Int,
    val advertisedGles: String
)

internal data class GameReport(
    val system: String, val coreRevision: String,
    val phase: DiagnosticPhase = DiagnosticPhase.STARTING,
    val renderer: DiagnosticRenderer = DiagnosticRenderer.UNKNOWN,
    val storage: DiagnosticStorage = DiagnosticStorage.UNKNOWN,
    val scaleMode: Int? = null,
    val shader: String? = null,
    val intensity: Int? = null,
    val smoothing: Boolean? = null,
    val pspResolution: Int? = null,
    val viewport: String? = null,
    val source: String? = null,
    val sample: PerformanceSample? = null,
    val fastForward: Boolean? = null,
    val droppedAudioFrames: Long? = null,
    val audioOk: Boolean? = null,
    val events: List<DiagnosticEvent> = emptyList()
)

internal data class ReportSnapshot(
    val gpu: String? = null,
    val gpuSource: String? = null,
    val gpuTest: GpuTestStatus = GpuTestStatus.NOT_RUN,
    val gpuTestFps: Int? = null,
    val game: GameReport? = null
)

/** Process-local, thread-safe latest-session snapshot. No file or network side effects. */
internal class DiagnosticRecorder {
    private var state = ReportSnapshot()

    @Synchronized fun snapshot(): ReportSnapshot = state

    @Synchronized fun begin(system: String, renderer: DiagnosticRenderer = DiagnosticRenderer.UNKNOWN) {
        val platform = DisplayProfile.system(system)
        val spec = CoreRegistry.forSystem(platform)
        state = state.copy(game = GameReport(platform, spec?.stateNamespace ?: "Unknown", renderer = renderer))
    }

    @Synchronized fun backend(renderer: DiagnosticRenderer) {
        updateGame { it.copy(renderer = renderer) }
        if (renderer == DiagnosticRenderer.CANVAS_FALLBACK) event(DiagnosticEvent.GPU_FALLBACK)
    }

    @Synchronized fun prepared(storage: DiagnosticStorage, pspResolution: Int?) {
        updateGame { it.copy(storage = storage, pspResolution = pspResolution) }
    }

    @Synchronized fun opened(storage: DiagnosticStorage, pspResolution: Int?) {
        updateGame { it.copy(phase = DiagnosticPhase.OPENED, storage = storage, pspResolution = pspResolution) }
    }

    @Synchronized fun event(event: DiagnosticEvent) {
        updateGame { game ->
            val events = if (game.events.lastOrNull() == event) game.events else (game.events + event).takeLast(12)
            game.copy(events = events)
        }
    }

    @Synchronized fun measure(
        renderer: DiagnosticRenderer, scale: Int, shader: String?, intensity: Int?, smoothing: Boolean,
        viewport: String, source: String?, sample: PerformanceSample, fast: Boolean,
        dropped: Long, audioOk: Boolean
    ) {
        updateGame {
            it.copy(phase = DiagnosticPhase.PLAYING, renderer = renderer, scaleMode = scale,
                shader = shader, intensity = intensity, smoothing = smoothing, viewport = viewport,
                source = source, sample = sample, fastForward = fast,
                droppedAudioFrames = dropped.coerceAtLeast(0), audioOk = audioOk)
        }
        if (renderer == DiagnosticRenderer.CANVAS_FALLBACK) event(DiagnosticEvent.GPU_FALLBACK)
    }

    @Synchronized fun end(failed: Boolean, played: Boolean) {
        updateGame { it.copy(phase = when {
            failed -> DiagnosticPhase.FAILED
            played -> DiagnosticPhase.ENDED
            else -> DiagnosticPhase.CANCELLED
        }) }
    }

    /** Only actual driver identity strings from a GL context, never an exception message. */
    @Synchronized fun gpu(identity: String, source: String) {
        if (identity.isNotBlank()) state = state.copy(gpu = oneLine(identity), gpuSource = source)
    }

    @Synchronized fun gpuTest(status: GpuTestStatus, fps: Int? = null) {
        state = state.copy(gpuTest = status, gpuTestFps = fps?.coerceIn(0, 10000))
    }

    @Synchronized fun finishGpuTest() {
        if (state.gpuTest == GpuTestStatus.STARTING) gpuTest(GpuTestStatus.CANCELLED)
    }

    private inline fun updateGame(change: (GameReport) -> GameReport) {
        state.game?.let { state = state.copy(game = change(it)) }
    }
}

internal object TesterDiagnostics {
    val recorder = DiagnosticRecorder()
}

/** Keep each supplied device/driver label on a single bounded line. */
private fun oneLine(value: String): String =
    value.map { if (it.isISOControl() || it == '\u2028' || it == '\u2029') ' ' else it }
        .joinToString("").trim().take(200).ifBlank { "Unavailable" }

internal object DiagnosticReport {
    private val scales = listOf("Fullscreen stretch", "Original aspect", "Crop to fill", "Integer scale")
    private fun number(value: Double): String =
        if (value.isFinite() && value >= 0) String.format(Locale.ROOT, "%.1f", value) else "Unavailable"
    private fun optional(value: Any?) = value?.toString() ?: "Not measured"

    fun format(device: DeviceReport, snapshot: ReportSnapshot): String = buildString {
        appendLine("PocketLauncher tester report")
        appendLine("Report format: 1")
        appendLine("App: " + oneLine(device.appVersion))
        appendLine("Device: " + oneLine(device.manufacturer) + " " + oneLine(device.model))
        appendLine("Android: " + oneLine(device.androidVersion) + " (API " + device.sdk + ")")
        appendLine("ABI: " + oneLine(device.abi))
        appendLine("Display: " + device.displayWidth + " × " + device.displayHeight + " @ " + number(device.refreshHz.toDouble()) + " Hz")
        appendLine("Density: " + device.densityDpi + " dpi")
        appendLine("Advertised OpenGL ES: " + oneLine(device.advertisedGles))
        appendLine("Last observed GPU: " + (snapshot.gpu?.let(::oneLine) ?: "Not measured"))
        snapshot.gpuSource?.let { appendLine("GPU observation: " + oneLine(it)) }
        appendLine("GPU test: " + snapshot.gpuTest.label +
            (snapshot.gpuTestFps?.let { " ($it FPS)" } ?: ""))
        appendLine()
        appendLine("Latest retro session (this app process)")
        val game = snapshot.game
        if (game == null) {
            appendLine("No retro session recorded. Launch a game or run GPU diagnostics first.")
        } else {
            appendLine("System: " + game.system)
            appendLine("Core revision: " + game.coreRevision)
            appendLine("Result: " + game.phase.label)
            appendLine("Renderer: " + game.renderer.label)
            appendLine("Storage: " + game.storage.label)
            appendLine("Scaling: " + (game.scaleMode?.let { scales.getOrNull(it) } ?: "Not measured"))
            appendLine("Shader: " + (game.shader?.let(::oneLine) ?: "Not measured / not applicable"))
            appendLine("Shader intensity: " + optional(game.intensity))
            appendLine("Smoothing: " + optional(game.smoothing))
            game.pspResolution?.let { appendLine("PSP internal resolution: " + it + "×") }
            appendLine("Viewport: " + (game.viewport?.let(::oneLine) ?: "Not measured"))
            game.source?.let { appendLine("Source frame: " + oneLine(it)) }
            game.sample?.let {
                appendLine("Core FPS: " + number(it.coreFps))
                appendLine("Presented FPS: " + number(it.presentedFps))
                appendLine("Speed: " + number(it.speedPercent) + "%")
            } ?: appendLine("Performance: Not measured")
            appendLine("Fast forward: " + optional(game.fastForward))
            appendLine("Dropped audio frames: " + optional(game.droppedAudioFrames))
            appendLine("Audio: " + when (game.audioOk) { true -> "OK"; false -> "Issue detected"; null -> "Not measured" })
            appendLine("Recent diagnostic events: " + if (game.events.isEmpty()) "None recorded" else game.events.joinToString("; ") { it.label })
        }
        appendLine()
        appendLine("Please add the affected system/game, symptoms and reproduction steps yourself.")
    }.trimEnd()
}

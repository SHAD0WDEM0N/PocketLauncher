package com.example.pocketlauncher.ui.main

import com.example.pocketlauncher.engine.*
import org.junit.Assert.*
import org.junit.Test

class DiagnosticReportTest {
    private val device = DeviceReport("0.25.1 (58)", "Example", "Handheld", "14", 34, "arm64-v8a",
        960, 640, 60f, 240, "3.2")

    @Test fun emptyReportNeedsNoGameOrGpuTest() {
        val report = DiagnosticReport.format(device, DiagnosticRecorder().snapshot())
        assertTrue(report.contains("960 × 640"))
        assertTrue(report.contains("No retro session recorded"))
        assertTrue(report.contains("GPU test: Not run"))
    }

    @Test fun reportIncludesLatestMeasuredSessionWithoutRawLogs() {
        val recorder = DiagnosticRecorder()
        recorder.gpu("Example GPU / OpenGL ES 3.2", "Hardware GPU test")
        recorder.gpuTest(GpuTestStatus.PRESENTED, 58)
        recorder.begin("PSP", DiagnosticRenderer.PSP_GLES)
        recorder.prepared(DiagnosticStorage.DIRECT, 2)
        recorder.opened(DiagnosticStorage.DIRECT, 2)
        recorder.measure(DiagnosticRenderer.PSP_GLES, 0, null, null, false, "960×640", null,
            PerformanceSample(60.0, 59.0, 100.0), false, 0, true)
        recorder.end(false, true)
        val report = DiagnosticReport.format(device, recorder.snapshot())
        assertTrue(report.contains("System: PSP"))
        assertTrue(report.contains("Core revision: ppsspp-e49c0bd"))
        assertTrue(report.contains("Storage: Direct seekable disc access"))
        assertTrue(report.contains("Scaling: Fullscreen stretch"))
        assertTrue(report.contains("PSP internal resolution: 2×"))
        assertTrue(report.contains("Core FPS: 60.0"))
        assertTrue(report.contains("GPU test: Frames presented (58 FPS)"))
        assertTrue(report.contains("Result: Session ended"))
    }

    @Test fun recentEventsAreBoundedAndNewSessionDoesNotLeakOldGame() {
        val recorder = DiagnosticRecorder()
        recorder.begin("SNES")
        repeat(100) {
            recorder.event(DiagnosticEvent.BATTERY_SAVE_FAILED)
            recorder.event(DiagnosticEvent.AUDIO_UNAVAILABLE)
        }
        val before = recorder.snapshot().game!!
        assertEquals(12, before.events.size)
        recorder.event(DiagnosticEvent.AUDIO_UNAVAILABLE)
        assertEquals(12, recorder.snapshot().game!!.events.size)
        recorder.end(true, false)
        assertEquals(DiagnosticPhase.FAILED, recorder.snapshot().game!!.phase)
        recorder.begin("GB")
        assertEquals("GB", recorder.snapshot().game!!.system)
        assertTrue(recorder.snapshot().game!!.events.isEmpty())
        assertNull(recorder.snapshot().game!!.sample)
    }

    @Test fun unrecognisedInputsDoNotBecomeRendererOrSystemLabels() {
        val recorder = DiagnosticRecorder()
        recorder.begin("content://private/path.rom", DiagnosticRenderer.fromLabel("/storage/private"))
        val report = DiagnosticReport.format(device, recorder.snapshot())
        assertTrue(report.contains("System: OTHER"))
        assertTrue(report.contains("Renderer: Not measured"))
        assertFalse(report.contains("private/path"))
        assertFalse(report.contains("/storage/"))
    }

    @Test fun longOrMultilineDriverLabelsAreBounded() {
        val recorder = DiagnosticRecorder()
        recorder.gpu("GPU\n\u0000" + "x".repeat(1000), "Hardware GPU test")
        val gpu = recorder.snapshot().gpu!!
        assertTrue(gpu.length <= 200)
        assertFalse(gpu.contains('\n'))
        assertFalse(gpu.contains('\u0000'))
    }

    @Test fun gpuTestCancellationDoesNotOverwriteSuccessfulOrFailedResult() {
        val recorder = DiagnosticRecorder()
        recorder.gpuTest(GpuTestStatus.STARTING)
        recorder.finishGpuTest()
        assertEquals(GpuTestStatus.CANCELLED, recorder.snapshot().gpuTest)
        recorder.gpuTest(GpuTestStatus.PRESENTED, 60)
        recorder.finishGpuTest()
        assertEquals(GpuTestStatus.PRESENTED, recorder.snapshot().gpuTest)
        recorder.gpuTest(GpuTestStatus.FAILED)
        recorder.finishGpuTest()
        assertEquals(GpuTestStatus.FAILED, recorder.snapshot().gpuTest)
    }
}

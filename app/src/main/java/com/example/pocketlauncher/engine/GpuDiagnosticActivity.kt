package com.example.pocketlauncher.engine

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import java.util.concurrent.atomic.AtomicBoolean

/** A real hardware Libretro render path without ROM files or gameplay changes. */
class GpuDiagnosticActivity:Activity(),SurfaceHolder.Callback{
    private lateinit var surface:SurfaceView
    private lateinit var status:TextView
    private var worker:Thread?=null
    private val stop=AtomicBoolean(false)
    private var resumed=false
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility=5894
        surface=SurfaceView(this)
        status=TextView(this).apply{
            setTextColor(Color.WHITE);textSize=13f;gravity=Gravity.CENTER
            setBackgroundColor(0xCC101419.toInt());setPadding(16,10,16,10)
            text="Starting hardware rendering test…\nB Return"
            setOnClickListener{finish()}
        }
        setContentView(FrameLayout(this).apply{
            setBackgroundColor(Color.BLACK)
            addView(surface,FrameLayout.LayoutParams(-1,-1))
            addView(status,FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM))
        })
        surface.holder.addCallback(this)
    }
    override fun onResume(){super.onResume();resumed=true;startIfReady()}
    override fun onPause(){resumed=false;stopWorker();super.onPause()}
    override fun surfaceCreated(holder:SurfaceHolder){startIfReady()}
    override fun surfaceChanged(holder:SurfaceHolder,format:Int,width:Int,height:Int){startIfReady()}
    override fun surfaceDestroyed(holder:SurfaceHolder){stopWorker()}
    private fun startIfReady(){
        if(!resumed||worker!=null||!surface.holder.surface.isValid)return
        stop.set(false)
        TesterDiagnostics.recorder.gpuTest(GpuTestStatus.STARTING)
        val target=surface.holder.surface
        worker=Thread({
            var opened=false
            try{
                if(CoreDiagnosticActivity.isSessionActive()){
                    TesterDiagnostics.recorder.gpuTest(GpuTestStatus.FAILED)
                    report("GPU test unavailable while a game is running.");return@Thread
                }
                val error=PocketEngine.nativeGpuTestOpen(target)
                if(error.isNotEmpty()){TesterDiagnostics.recorder.gpuTest(GpuTestStatus.FAILED);report(error);return@Thread}
                opened=true
                val gpu=PocketEngine.nativeGpuTestDevice()
                TesterDiagnostics.recorder.gpu(gpu,"Hardware GPU test")
                var frames=0
                val start=System.nanoTime()
                var last=start
                var lastFrame=0
                while(!stop.get()){
                    if(!PocketEngine.nativeGpuTestStep()){
                        if(!stop.get()){
                            TesterDiagnostics.recorder.gpuTest(GpuTestStatus.FAILED)
                            report("GPU frame presentation failed.\n$gpu")
                        }
                        break
                    }
                    frames++
                    val now=System.nanoTime()
                    if(frames==1||now-last>=1_000_000_000L){
                        val fps=if(now>last) ((frames-lastFrame)*1e9/(now-last)).toInt() else 0
                        report("GLES hardware frames: $frames • ${if(frames==1) "active" else "$fps FPS"}\n$gpu")
                        TesterDiagnostics.recorder.gpuTest(GpuTestStatus.PRESENTED,if(frames==1)null else fps)
                        last=now;lastFrame=frames
                    }
                    // eglSwapInterval usually throttles naturally; cap fast drivers to ~60fps.
                    val delay=start+frames*16_666_667L-System.nanoTime()
                    if(delay>0)java.util.concurrent.locks.LockSupport.parkNanos(delay)
                }
            }catch(e:Exception){if(!stop.get())TesterDiagnostics.recorder.gpuTest(GpuTestStatus.FAILED);report("GPU test failed: "+(e.message?:"Unknown error"))}
            catch(e:UnsatisfiedLinkError){TesterDiagnostics.recorder.gpuTest(GpuTestStatus.FAILED);report("GPU test unavailable in this build")}
            finally{try{if(opened)PocketEngine.nativeClose()}finally{TesterDiagnostics.recorder.finishGpuTest()}}
        },"PocketHardwareCore").also{it.start()}
    }
    private fun report(message:String){runOnUiThread{if(!isFinishing&&!stop.get())status.text="$message\nB Return"}}
    private fun stopWorker(){
        // Surface destruction must wait until EGL releases it on the owner thread.
        stop.set(true)
        worker?.let{thread->thread.interrupt();try{thread.join()}catch(e:InterruptedException){Thread.currentThread().interrupt()}}
        worker=null
    }
    override fun dispatchKeyEvent(event:KeyEvent):Boolean{
        if(event.keyCode in setOf(KeyEvent.KEYCODE_BACK,KeyEvent.KEYCODE_BUTTON_B)){
            if(event.action==KeyEvent.ACTION_UP)finish()
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}

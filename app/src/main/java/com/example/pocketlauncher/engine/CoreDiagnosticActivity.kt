package com.example.pocketlauncher.engine

import android.app.Activity
import android.os.Bundle
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.Uri
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.example.pocketlauncher.input.PocketInputMapper
import com.example.pocketlauncher.input.PocketButton
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.locks.LockSupport
import java.io.File

/** Deliberately bounded diagnostic, not the final player. No battery saves are written. */
class CoreDiagnosticActivity:Activity(){
    companion object {
        private val session=AtomicBoolean(false)
        const val MAX_FRAMES=600
        const val MAX_ROM=64*1024*1024
    }
    private val stopped=AtomicBoolean(false)
    private val keys=AtomicInteger(0)
    private val axes=AtomicInteger(0)
    private lateinit var status:TextView
    private lateinit var video:FrameView
    private lateinit var stop:Button
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility=5894
        val title=TextView(this).apply{
            text="LIBRETRO DIAGNOSTIC • "+(intent.getStringExtra("title")?:"Selected ROM")
            setTextColor(Color.WHITE);textSize=18f
        }
        status=TextView(this).apply{setTextColor(Color.WHITE);textSize=14f;text="Opening ROM…"}
        video=FrameView(this)
        stop=Button(this).apply{text="Stop / Return";setOnClickListener{stopped.set(true);finish()}}
        val controls=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL
            addView(status,LinearLayout.LayoutParams(0,-2,1f));addView(stop)}
        val layout=LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL;setBackgroundColor(Color.rgb(16,22,20));setPadding(24,8,24,8)
            addView(title);addView(video,LinearLayout.LayoutParams(-1,0,1f));addView(controls)
        }
        setContentView(layout)
        val uri=intent.getStringExtra("uri")
        if(uri.isNullOrBlank()){status.text="FAIL • Missing ROM URI";return}
        if(!session.compareAndSet(false,true)){status.text="Previous diagnostic still closing; return and retry.";return}
        Thread({runProbe(Uri.parse(uri))},"PocketLibretro").start()
    }
    private fun postStatus(text:String){runOnUiThread{if(!isFinishing&&!isDestroyed)status.text=text}}
    private fun loadRom(uri:Uri):ByteArray{
        if(uri.scheme!="content")throw IOException("Expected a selected library content URI")
        val stream=contentResolver.openInputStream(uri)?:throw IOException("Cannot open ROM")
        return stream.use{
            val output=ByteArrayOutputStream();val buffer=ByteArray(65536)
            while(!stopped.get()){
                val n=it.read(buffer);if(n<0)break
                if(output.size()+n>MAX_ROM)throw IOException("ROM exceeds diagnostic size limit")
                output.write(buffer,0,n)
            }
            if(stopped.get())throw IOException("Cancelled")
            output.toByteArray()
        }
    }
    private fun runProbe(uri:Uri){
        var track:AudioTrack?=null
        var nativeStarted=false
        var written=0L
        var dropped=0L
        var audioProblem=""
        try{
            val rom=loadRom(uri)
            if(stopped.get())return
            val directory=File(filesDir,"libretro/system").apply{mkdirs()}
            if(PocketEngine.getStatus()!="READY")throw IOException("Native host unavailable")
            nativeStarted=true
            val error=PocketEngine.nativeOpen(directory.absolutePath,rom)
            if(error.isNotBlank())throw IOException(error)
            val core=PocketEngine.nativeCoreName()
            val timing=PocketEngine.nativeTiming()
            val fps=timing[0];val rate=timing[1].toInt()
            try{
                val min=AudioTrack.getMinBufferSize(rate,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_16BIT)
                if(min<=0)throw IOException("Unsupported audio rate")
                val t=AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                    .setBufferSizeInBytes(maxOf(min,rate*4/5)).setTransferMode(AudioTrack.MODE_STREAM).build()
                track=t
                if(t.state!=AudioTrack.STATE_INITIALIZED)throw IOException("AudioTrack initialization failed")
                t.play()
            }catch(e:Exception){audioProblem=e.message?:"AudioTrack unavailable";track?.release();track=null}
            val period=(1_000_000_000.0/fps).toLong()
            var deadline=System.nanoTime()
            for(i in 0 until MAX_FRAMES){
                if(stopped.get())break
                val frame=PocketEngine.nativeStep(keys.get() or axes.get())?:break
                if(frame.size>2)video.offer(frame)
                val samples=PocketEngine.nativeAudio()
                if(samples.isNotEmpty()&&track!=null){
                    val n=track.write(samples,0,samples.size,AudioTrack.WRITE_NON_BLOCKING)
                    if(n<0){audioProblem="AudioTrack write error "+n;dropped+=samples.size/2}
                    else{written+=n/2;dropped+=(samples.size-n)/2}
                }
                if(i%30==0){
                    val s=PocketEngine.nativeStats()
                    postStatus("$core • frame ${s[0]}/$MAX_FRAMES • ${fps.toInt()} fps target • PCM ${s[2]} • active input reads ${s[5]}")
                }
                deadline+=period
                val now=System.nanoTime()
                if(deadline>now)LockSupport.parkNanos(deadline-now)
                else if(now-deadline>period*3)deadline=now
            }
            val s=PocketEngine.nativeStats()
            val callbackPass=s[0]>=MAX_FRAMES&&s[1]>0&&s[2]>0&&s[3]>0&&s[4]>0
            val report=(if(callbackPass)"CALLBACK PASS" else if(stopped.get())"STOPPED" else "INCOMPLETE")+
                " • "+core+" • Frames "+s[0]+" • Video "+s[1]+" • PCM "+s[2]+" • Audio written "+written+" • Dropped "+dropped+
                " • Input polls "+s[3]+" • Reads "+s[4]+" • Active "+s[5]+
                (if(audioProblem.isBlank())"" else " • Audio: "+audioProblem)
            android.util.Log.i("PocketLibretro",report)
            postStatus(report)
        }catch(e:Exception){postStatus("FAIL • "+(e.message?:"Runtime error"))}
        catch(e:UnsatisfiedLinkError){postStatus("FAIL • Native bridge unavailable")}
        finally{
            try{track?.stop()}catch(_:Exception){}
            try{track?.release()}catch(_:Exception){}
            try{if(nativeStarted)PocketEngine.nativeClose()}finally{session.set(false)}
        }
    }
    override fun dispatchKeyEvent(event:KeyEvent):Boolean{
        if(event.keyCode==KeyEvent.KEYCODE_BACK||event.keyCode==KeyEvent.KEYCODE_MENU){
            if(event.action==KeyEvent.ACTION_DOWN){stopped.set(true);finish()}
            return true
        }
        val b=PocketInputMapper.map(event)?:return super.dispatchKeyEvent(event)
        if(b==PocketButton.MENU){if(event.action==KeyEvent.ACTION_DOWN){stopped.set(true);finish()};return true}
        val bit=RetroInput.bit(b)
        if(event.action==KeyEvent.ACTION_DOWN)keys.set(keys.get() or bit)
        else if(event.action==KeyEvent.ACTION_UP)keys.set(keys.get() and bit.inv())
        return true
    }
    override fun dispatchGenericMotionEvent(event:MotionEvent):Boolean{
        if(event.action==MotionEvent.ACTION_MOVE&&(event.isFromSource(InputDevice.SOURCE_JOYSTICK)||event.isFromSource(InputDevice.SOURCE_GAMEPAD)||event.isFromSource(InputDevice.SOURCE_DPAD))){
            val hat=RetroInput.axes(event.getAxisValue(MotionEvent.AXIS_HAT_X),event.getAxisValue(MotionEvent.AXIS_HAT_Y))
            val analog=RetroInput.axes(event.getAxisValue(MotionEvent.AXIS_X),event.getAxisValue(MotionEvent.AXIS_Y))
            axes.set(if(hat!=0)hat else analog)
            return true
        }
        return super.dispatchGenericMotionEvent(event)
    }
    override fun onWindowFocusChanged(hasFocus:Boolean){super.onWindowFocusChanged(hasFocus);if(!hasFocus){keys.set(0);axes.set(0)}}
    override fun onPause(){stopped.set(true);keys.set(0);axes.set(0);super.onPause()}
    override fun onDestroy(){stopped.set(true);super.onDestroy()}
}

private class FrameView(context:Context):View(context){
    private val latest=AtomicReference<IntArray?>(null)
    private var bitmap:Bitmap?=null
    private val paint=Paint().apply{isFilterBitmap=false}
    fun offer(frame:IntArray){latest.set(frame);postInvalidate()}
    override fun onDraw(canvas:Canvas){
        super.onDraw(canvas)
        latest.getAndSet(null)?.let{frame->
            val w=frame[0];val h=frame[1]
            if(w>0&&h>0&&frame.size==w*h+2){
                var b=bitmap
                if(b==null||b.width!=w||b.height!=h){b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);bitmap=b}
                b.setPixels(frame,2,w,0,0,w,h)
            }
        }
        bitmap?.let{b->
            val scale=minOf(width.toFloat()/b.width,height.toFloat()/b.height)
            val w=b.width*scale;val h=b.height*scale
            canvas.drawBitmap(b,null,RectF((width-w)/2,(height-h)/2,(width+w)/2,(height+h)/2),paint)
        }
    }
}

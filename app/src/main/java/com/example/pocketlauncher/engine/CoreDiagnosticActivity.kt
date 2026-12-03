package com.example.pocketlauncher.engine

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.net.Uri
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import com.example.pocketlauncher.input.PocketInputMapper
import com.example.pocketlauncher.input.PocketButton
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.locks.LockSupport
import java.io.File
import android.util.Log

/** Fullscreen player; one core owner thread, no UI chrome during gameplay. */
class CoreDiagnosticActivity:Activity(){
    companion object {
        private val session=AtomicBoolean(false)
        const val MAX_ROM=64*1024*1024
    }
    private val stopped=AtomicBoolean(false)
    private val paused=AtomicBoolean(false)
    private val input=GameplayInput()
    private val focusGranted=AtomicBoolean(true)
    private lateinit var video:FrameView
    private lateinit var overlay:TextView
    private var menu:AlertDialog?=null
    private var running=false
    private var backgrounded=false
    private var shortcut=false
    private var showStats=false
    private val prefs by lazy{getSharedPreferences("gameplay_display",MODE_PRIVATE)}
    private fun immersive(){
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility=5894
    }
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        volumeControlStream=AudioManager.STREAM_MUSIC
        immersive()
        video=FrameView(this).apply{
            scaleMode=prefs.getInt("scale",0).coerceIn(0,2)
            isFocusable=true;isFocusableInTouchMode=true
            setOnLongClickListener{openMenu();true}
        }
        overlay=TextView(this).apply{
            setTextColor(Color.WHITE);setBackgroundColor(0x88000000.toInt());textSize=12f
            visibility=View.GONE
        }
        val layout=FrameLayout(this).apply{
            setBackgroundColor(Color.BLACK)
            addView(video,FrameLayout.LayoutParams(-1,-1))
            addView(overlay,FrameLayout.LayoutParams(-2,-2,android.view.Gravity.TOP or android.view.Gravity.START))
        }
        setContentView(layout);video.requestFocus()
        val uri=intent.getStringExtra("uri")
        if(uri.isNullOrBlank()){error("Missing ROM URI");return}
        if(!session.compareAndSet(false,true)){error("Previous game still closing. Try again.");return}
        running=true
        Thread({runGame(Uri.parse(uri))},"PocketLibretro").start()
    }
    private fun error(text:String){runOnUiThread{
        if(!isFinishing&&!isDestroyed)AlertDialog.Builder(this).setTitle("PocketLauncher").setMessage(text)
            .setPositiveButton("Return"){_,_->finish()}.setOnCancelListener{finish()}.show()
    }}
    private fun openMenu(){
        if(stopped.get()||menu?.isShowing==true)return
        paused.set(true);input.clear()
        val scale=listOf("Stretch to screen","Original aspect ratio","Crop to fill")[video.scaleMode]
        menu=AlertDialog.Builder(this).setTitle("Game paused")
            .setItems(arrayOf("Resume","Display: "+scale,if(showStats)"Hide diagnostics" else "Show diagnostics","Exit to collection")){_,i->
                when(i){
                    1->{video.scaleMode=(video.scaleMode+1)%3;prefs.edit().putInt("scale",video.scaleMode).apply();video.invalidate()}
                    2->{showStats=!showStats;overlay.visibility=if(showStats)View.VISIBLE else View.GONE}
                    3->{stopped.set(true);if(!running)finish()}
                }
            }.setOnDismissListener{
                menu=null;input.clear();if(!stopped.get())paused.set(false);immersive();video.requestFocus()
            }.create()
        menu?.show()
    }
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

    private fun runGame(uri:Uri){
        var track:AudioTrack?=null
        var nativeStarted=false
        var save:BatteryStore?=null
        var frames=0L;var written=0L;var dropped=0L
        var peak=0;var audioError=""
        val manager=getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val attributes=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
        val focus=AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener{change->focusGranted.set(change>0)}.build()
        var failure:String?=null
        try{
            val rom=loadRom(uri)
            if(stopped.get())return
            val directory=File(filesDir,"libretro/system").apply{mkdirs()}
            if(PocketEngine.getStatus()!="READY")throw IOException("Native host unavailable")
            nativeStarted=true
            val err=PocketEngine.nativeOpen(directory.absolutePath,rom)
            if(err.isNotBlank())throw IOException(err)
            save=BatteryStore(File(filesDir,"libretro/saves"),rom).also{it.restore()}
            val core=PocketEngine.nativeCoreName()
            val timing=PocketEngine.nativeTiming()
            val fps=timing[0];val inputRate=timing[1].toInt()
            val rate=manager.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull()?.takeIf{it in 8000..192000}?:48000
            val resampler=StereoResampler(inputRate,rate)
            focusGranted.set(manager.requestAudioFocus(focus)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
            try{
                val minimum=AudioTrack.getMinBufferSize(rate,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_16BIT)
                if(minimum<=0)throw IOException("Unsupported output rate")
                val t=AudioTrack.Builder().setAudioAttributes(attributes)
                    .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                    .setBufferSizeInBytes(maxOf(minimum,rate*4/10)).setTransferMode(AudioTrack.MODE_STREAM).build()
                track=t
                if(t.state!=AudioTrack.STATE_INITIALIZED)throw IOException("AudioTrack initialization failed")
                t.setVolume(1f)
                Log.i("PocketLibretro","Audio source=$inputRate output=$rate focus=${focusGranted.get()} buffer=${t.bufferSizeInFrames}")
            }catch(e:Exception){audioError=e.message?:"AudioTrack unavailable";track?.release();track=null}
            val period=(1_000_000_000.0/fps).toLong()
            var deadline=System.nanoTime()
            var pending=ShortArray(0);var pendingOffset=0;var primed=0
            var audioPlaying=false
            var lastSave=System.nanoTime()
            var lastReport=lastSave
            var reportFrames=0L
            while(!stopped.get()){
                if(paused.get()||!focusGranted.get()){
                    if(audioPlaying){track?.pause();track?.flush();audioPlaying=false}
                    pending=ShortArray(0);pendingOffset=0;primed=0
                    deadline=System.nanoTime()
                    LockSupport.parkNanos(15_000_000);continue
                }
                val mask=input.mask()
                val frame=PocketEngine.nativeStep(mask)?:break
                frames++
                if(frame.size>2)video.offer(frame)
                val samples=PocketEngine.nativeAudio()
                if(samples.isNotEmpty()){
                    for(s in samples)peak=maxOf(peak,kotlin.math.abs(s.toInt()))
                    if(track!=null){
                        val fresh=resampler.process(samples)
                        val retained=pending.size-pendingOffset
                        if(retained+fresh.size>rate/2){dropped+=retained/2;pending=fresh}
                        else{pending=pending.copyOfRange(pendingOffset,pending.size)+fresh}
                        pendingOffset=0
                    }
                }
                track?.let{t->
                    if(pendingOffset<pending.size){
                        val n=t.write(pending,pendingOffset,pending.size-pendingOffset,AudioTrack.WRITE_NON_BLOCKING)
                        if(n>0){pendingOffset+=n;written+=n/2;primed+=n/2}
                        else if(n<0){audioError="write error $n";dropped+=(pending.size-pendingOffset)/2;pendingOffset=pending.size}
                    }
                    if(!audioPlaying&&primed>=minOf(rate/25,t.bufferSizeInFrames/2)&&primed>0){t.play();audioPlaying=true}
                }
                val now=System.nanoTime()
                if(now-lastSave>=10_000_000_000L){
                    try{save?.flush()}catch(e:Exception){Log.e("PocketLibretro","Save failed",e)}
                    lastSave=now
                }
                if(now-lastReport>=1_000_000_000L){
                    val measured=(frames-reportFrames)*1e9/(now-lastReport)
                    val s=PocketEngine.nativeStats()
                    val report="$core | %.1f FPS".format(measured)+" | PCM ${s[2]} peak $peak | written $written head ${track?.playbackHeadPosition?:0} | drop $dropped | pad 0x"+mask.toString(16)+" | active ${s[5]} | "+(audioError.ifBlank{"audio OK"})
                    Log.i("PocketLibretro",report)
                    runOnUiThread{if(!isDestroyed)overlay.text=report}
                    peak=0;reportFrames=frames;lastReport=now
                }
                deadline+=period
                val remaining=deadline-System.nanoTime()
                if(remaining>0)LockSupport.parkNanos(remaining)
                else if(remaining < -period*3)deadline=System.nanoTime()
            }
        }catch(e:Exception){if(!stopped.get())failure=e.message?:"Runtime error"}
        catch(e:UnsatisfiedLinkError){failure="Native bridge unavailable"}
        finally{
            if(frames>0)try{save?.flush()}catch(e:Exception){Log.e("PocketLibretro","Final save failed",e);failure="Battery save failed: "+(e.message?:"storage error")}
            try{track?.stop()}catch(_:Exception){}
            try{track?.release()}catch(_:Exception){}
            manager.abandonAudioFocusRequest(focus)
            try{if(nativeStarted)PocketEngine.nativeClose()}finally{session.set(false)}
            runOnUiThread{
                running=false
                if(!isFinishing&&!isDestroyed){
                    if(failure!=null)error(failure!!) else finish()
                }
            }
        }
    }
    override fun dispatchKeyEvent(event:KeyEvent):Boolean{
        if(menu?.isShowing==true)return super.dispatchKeyEvent(event)
        if(event.keyCode==KeyEvent.KEYCODE_BACK||event.keyCode==KeyEvent.KEYCODE_MENU){
            if(event.action==KeyEvent.ACTION_DOWN&&event.repeatCount==0)openMenu()
            return true
        }
        val b=when(event.keyCode){
            KeyEvent.KEYCODE_DPAD_UP->PocketButton.UP;KeyEvent.KEYCODE_DPAD_DOWN->PocketButton.DOWN
            KeyEvent.KEYCODE_DPAD_LEFT->PocketButton.LEFT;KeyEvent.KEYCODE_DPAD_RIGHT->PocketButton.RIGHT
            else->PocketInputMapper.map(event)
        }?:return super.dispatchKeyEvent(event)
        if(b==PocketButton.MENU){if(event.action==KeyEvent.ACTION_DOWN&&event.repeatCount==0)openMenu();return true}
        if(event.action==KeyEvent.ACTION_DOWN||event.action==KeyEvent.ACTION_UP){
            input.key(event.deviceId,event.keyCode,RetroInput.bit(b),event.action==KeyEvent.ACTION_DOWN)
            val combo=RetroInput.bit(PocketButton.START) or RetroInput.bit(PocketButton.L1) or RetroInput.bit(PocketButton.R1)
            val pressed=input.mask() and combo==combo
            if(pressed&&!shortcut)openMenu()
            shortcut=pressed
        }
        return true
    }
    override fun dispatchGenericMotionEvent(event:MotionEvent):Boolean{
        if(menu?.isShowing==true)return super.dispatchGenericMotionEvent(event)
        if(event.action==MotionEvent.ACTION_MOVE&&(event.isFromSource(InputDevice.SOURCE_JOYSTICK)||event.isFromSource(InputDevice.SOURCE_GAMEPAD)||event.isFromSource(InputDevice.SOURCE_DPAD))){
            val hat=RetroInput.axes(event.getAxisValue(MotionEvent.AXIS_HAT_X),event.getAxisValue(MotionEvent.AXIS_HAT_Y))
            val stick=RetroInput.axes(event.getAxisValue(MotionEvent.AXIS_X),event.getAxisValue(MotionEvent.AXIS_Y))
            input.axes(event.deviceId,hat,stick)
            return true
        }
        return super.dispatchGenericMotionEvent(event)
    }
    override fun onWindowFocusChanged(hasFocus:Boolean){super.onWindowFocusChanged(hasFocus);if(!hasFocus){input.clear();shortcut=false}else{immersive();video.requestFocus()}}
    override fun onPause(){backgrounded=true;stopped.set(true);input.clear();super.onPause()}
    override fun onResume(){super.onResume();if(backgrounded&&!running)finish()}
    override fun onDestroy(){stopped.set(true);super.onDestroy()}
}

private class FrameView(context:Context):View(context){
    var scaleMode=0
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
            if(scaleMode==0){canvas.drawBitmap(b,null,RectF(0f,0f,width.toFloat(),height.toFloat()),paint)}
            else{
                val sx=width.toFloat()/b.width;val sy=height.toFloat()/b.height
                val scale=if(scaleMode==1)minOf(sx,sy) else maxOf(sx,sy)
                val w=b.width*scale;val h=b.height*scale
                canvas.drawBitmap(b,null,RectF((width-w)/2,(height-h)/2,(width+w)/2,(height+h)/2),paint)
            }
        }
    }
}

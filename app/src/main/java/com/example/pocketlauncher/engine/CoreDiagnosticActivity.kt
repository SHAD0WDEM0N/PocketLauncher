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
import android.widget.LinearLayout
import android.widget.ScrollView
import android.view.Gravity
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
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
    private lateinit var video:GameVideoView
    private lateinit var statsView:TextView
    private lateinit var drawer:LinearLayout
    private lateinit var scrim:View
    private lateinit var menuList:LinearLayout
    private lateinit var menuScroll:ScrollView
    private lateinit var menuNote:TextView
    private lateinit var menuTitle:TextView
    private var page="main"
    private var selected=0
    private var slot=1
    private var menuAxis=0
    private var rows=emptyList<Pair<String,()->Unit>>()
    private val command=AtomicReference<Pair<String,Int>?>(null)
    @Volatile private var stateStore:StateStore?=null
    private var stateBusy=false
    private val volume=java.util.concurrent.atomic.AtomicInteger(100)
    private fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()
    private var running=false
    private var backgrounded=false
    private val hotkeys=HotkeyTracker()
    private val hotkeyPrefs by lazy{HotkeyPreferences(this,platform)}
    private val hotkeyBindings by lazy{hotkeyPrefs.bindings()}
    private val hotkeyDelay by lazy{hotkeyPrefs.delay()}
    private val hotkeyHandler=android.os.Handler(android.os.Looper.getMainLooper())
    @Volatile private var suppressMask=0
    private val fastForward=AtomicBoolean(false)
    private val hotkeyTick=object:Runnable{
        override fun run(){
            if(stopped.get()||isDestroyed)return
            val hit=hotkeys.update(android.os.SystemClock.uptimeMillis(),hotkeyBindings,hotkeyDelay,!isMenuOpen()&&!stateBusy)
            suppressMask=hotkeys.suppression()
            if(hit!=null)fireHotkey(hit.action)
            if(hotkeys.held())hotkeyHandler.postDelayed(this,20)
        }
    }
    private fun evaluateHotkeys(){
        hotkeyHandler.removeCallbacks(hotkeyTick)
        hotkeyTick.run()
    }
    private fun resetHotkeys(){
        hotkeyHandler.removeCallbacks(hotkeyTick);hotkeys.clear();suppressMask=0
    }
    private fun fireHotkey(action:HotkeyAction){
        when(action){HotkeyAction.MENU->openMenu()}
    }
    private var overlayOptions=OverlayOptions()
    private var overlaySample:PerformanceSample?=null
    private var overlayReport=""
    @Volatile private var overlayEpoch=0L
    private fun loadOverlay()=OverlayOptions(
        fps=prefs.getBoolean("overlay_fps",false),
        speed=prefs.getBoolean("overlay_speed",false),
        presented=prefs.getBoolean("overlay_presented",false),
        diagnostics=prefs.getBoolean("overlay_diagnostics",false))
    private fun changeOverlay(next:OverlayOptions){
        overlayOptions=next
        prefs.edit().putBoolean("overlay_fps",next.fps).putBoolean("overlay_speed",next.speed)
            .putBoolean("overlay_presented",next.presented).putBoolean("overlay_diagnostics",next.diagnostics).apply()
        refreshOverlay()
        rebuildMenu()
    }
    private fun refreshOverlay(){
        if(!::statsView.isInitialized)return
        val visible=overlayOptions.enabled&&!isMenuOpen()
        statsView.visibility=if(visible)View.VISIBLE else View.GONE
        if(visible)statsView.text=overlayOptions.text(overlaySample,overlayReport)
    }
    private fun resetOverlaySample(){
        overlayEpoch++
        overlaySample=null
        overlayReport=""
        refreshOverlay()
    }
    private val platform by lazy{DisplayProfile.system(intent.getStringExtra("system"))}
    private val prefs by lazy{getSharedPreferences(DisplayProfile.preferenceName(platform),MODE_PRIVATE)}
    private val controllerPreset by lazy{java.util.concurrent.atomic.AtomicInteger(prefs.getInt("controller_preset",0).coerceIn(0,3))}
    private val audioPrefs by lazy{getSharedPreferences("gameplay_display",MODE_PRIVATE)}
    private fun immersive(){
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility=5894
    }
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        volumeControlStream=AudioManager.STREAM_MUSIC
        immersive()
        video=GameVideoView(this).apply{
            scaleMode=prefs.getInt("scale",DisplayProfile.DEFAULT_SCALE).coerceIn(0,3)
            effect=prefs.getInt("effect",0).coerceIn(0,VideoEffects.labels.lastIndex)
            intensity=prefs.getInt("shader_intensity",100).coerceIn(0,100)
            smooth=prefs.getBoolean("smooth",false)
            isFocusable=true;isFocusableInTouchMode=true
            setOnLongClickListener{openMenu();true}
        }
        overlayOptions=loadOverlay()
        statsView=TextView(this).apply{
            setTextColor(Color.WHITE);textSize=12f
            setTypeface(android.graphics.Typeface.MONOSPACE)
            setPadding(dp(7),dp(3),dp(7),dp(3))
            background=android.graphics.drawable.GradientDrawable().apply{
                setColor(0xAA000000.toInt());cornerRadius=dp(5).toFloat()
            }
            maxWidth=(resources.displayMetrics.widthPixels*.84f).toInt()
            gravity=Gravity.END
            isClickable=false;isFocusable=false
            visibility=View.GONE
        }
        val layout=FrameLayout(this).apply{
            setBackgroundColor(Color.BLACK)
            addView(video,FrameLayout.LayoutParams(-1,-1))
            addView(statsView,FrameLayout.LayoutParams(-2,-2,Gravity.TOP or Gravity.END).apply{
                topMargin=dp(5);marginEnd=dp(5)
            })
        }
        scrim=View(this).apply{setBackgroundColor(0x66000000);visibility=View.GONE;setOnClickListener{closeMenu()}}
        layout.addView(scrim,FrameLayout.LayoutParams(-1,-1))
        drawer=LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL;setBackgroundColor(0xF21A2521.toInt())
            setPadding(dp(16),dp(12),dp(16),dp(10));visibility=View.GONE
        }
        menuTitle=TextView(this).apply{setTextColor(0xFFC2E8D4.toInt());textSize=20f;setPadding(0,0,0,dp(6))}
        menuList=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        menuScroll=ScrollView(this).apply{isFillViewport=false;addView(menuList)}
        menuNote=TextView(this).apply{setTextColor(0xFFB1C4BA.toInt());textSize=12f}
        drawer.addView(menuTitle);drawer.addView(menuScroll,LinearLayout.LayoutParams(-1,0,1f));drawer.addView(menuNote)
        layout.addView(drawer,FrameLayout.LayoutParams((resources.displayMetrics.widthPixels*.43f).toInt(),-1,Gravity.LEFT))
        volume.set(audioPrefs.getInt("volume",100).coerceIn(0,100))
        setContentView(layout);video.requestFocus()
        refreshOverlay()
        video.onBackendChanged={if(isMenuOpen()&&page=="display"&&!stateBusy)rebuildMenu()}
        video.selectGpu(prefs.getBoolean("gpu_renderer",true))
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
    private fun isMenuOpen()=::drawer.isInitialized&&drawer.visibility==View.VISIBLE
    private fun openMenu(){
        if(stopped.get()||isMenuOpen())return
        paused.set(true);input.clear();menuAxis=0;hotkeys.cancelCandidate()
        page="main";selected=0
        scrim.visibility=View.VISIBLE;drawer.visibility=View.VISIBLE
        resetOverlaySample()
        drawer.translationX=-drawer.layoutParams.width.toFloat()
        drawer.animate().translationX(0f).setDuration(180).start()
        rebuildMenu()
    }
    private fun closeMenu(){
        if(stateBusy)return
        drawer.visibility=View.GONE;scrim.visibility=View.GONE
        input.clear();menuAxis=0;hotkeys.cancelCandidate()
        resetOverlaySample()
        if(!stopped.get())paused.set(false)
        immersive();video.requestFocus()
    }
    private fun go(target:String){page=target;selected=0;rebuildMenu()}
    private fun enqueue(action:String){
        if(stateBusy||stateStore==null){if(isMenuOpen())menuNote.text="Game not ready" else Toast.makeText(this,"Game not ready",Toast.LENGTH_SHORT).show();return}
        if(command.compareAndSet(null,action to slot)){stateBusy=true;if(isMenuOpen())menuNote.text="Working…"}
    }
    private fun rebuildMenu(){
        val displayNames=listOf("Fullscreen stretch","Original aspect","Crop to fill","Integer scale")
        val effects=VideoEffects.labels
        val entries:List<Pair<String,()->Unit>> = when(page){
            "states"->listOf(
                "Slot "+slot+" • "+(stateStore?.label(slot)?:"Not ready") to {slot=slot%10+1;rebuildMenu()},
                "Save to slot" to {enqueue("save")},
                "Load from slot" to {enqueue("load")},
                "Delete slot" to {go("delete")},
                "Back" to {go("main")})
            "exit"->listOf("Cancel" to {go("main")},"Confirm exit" to {stopped.set(true);if(!running)finish()})
            "delete"->listOf("Cancel" to {go("states")},"Confirm delete slot "+slot to {enqueue("delete")})
            "display"->listOf(
                "Aspect: "+displayNames[video.scaleMode] to {video.scaleMode=(video.scaleMode+1)%4;prefs.edit().putInt("scale",video.scaleMode).apply();video.invalidate();rebuildMenu()},
                "Shader: "+effects[video.effect] to {video.effect=(video.effect+1)%effects.size;prefs.edit().putInt("effect",video.effect).apply();rebuildMenu()},
                "Shader intensity: "+video.intensity+"%" to {video.intensity=(video.intensity+25)%125;prefs.edit().putInt("shader_intensity",video.intensity).apply();rebuildMenu()},
                "Renderer: "+video.backendLabel to {val next=!video.gpuRequested;prefs.edit().putBoolean("gpu_renderer",next).apply();video.selectGpu(next);rebuildMenu()},
                ("Smoothing: "+if(video.smooth)"On" else "Off") to {video.smooth=!video.smooth;prefs.edit().putBoolean("smooth",video.smooth).apply();video.invalidate();rebuildMenu()},
                ("Overlay • "+if(overlayOptions.enabled)"${overlayOptions.count} enabled" else "Off") to {go("overlay")},
                "Reset "+platform+" display" to {
                    video.scaleMode=DisplayProfile.DEFAULT_SCALE;video.effect=0;video.smooth=false;video.intensity=100
                    prefs.edit().remove("scale").remove("effect").remove("smooth").remove("shader_intensity").remove("gpu_renderer")
                        .remove("overlay_fps").remove("overlay_speed").remove("overlay_presented").remove("overlay_diagnostics").apply()
                    overlayOptions=OverlayOptions();refreshOverlay()
                    video.selectGpu(true)
                    video.invalidate();rebuildMenu()
                },
                "Back" to {go("main")})
            "overlay"->listOf(
                ("FPS counter: "+if(overlayOptions.fps)"On" else "Off") to {changeOverlay(overlayOptions.copy(fps=!overlayOptions.fps))},
                ("Speed counter: "+if(overlayOptions.speed)"On" else "Off") to {changeOverlay(overlayOptions.copy(speed=!overlayOptions.speed))},
                ("Rendered FPS: "+if(overlayOptions.presented)"On" else "Off") to {changeOverlay(overlayOptions.copy(presented=!overlayOptions.presented))},
                ("Detailed diagnostics: "+if(overlayOptions.diagnostics)"On" else "Off") to {changeOverlay(overlayOptions.copy(diagnostics=!overlayOptions.diagnostics))},
                "Back" to {go("display")})
            "controls"->listOf(
                "Face buttons: "+ControllerProfile.labels[controllerPreset.get()] to {
                    val next=(controllerPreset.get()+1)%ControllerProfile.labels.size
                    controllerPreset.set(next);prefs.edit().putInt("controller_preset",next).apply();rebuildMenu()
                },
                "Back" to {go("main")})
            "audio"->listOf(
                "Volume: "+volume.get()+"%" to {volume.set((volume.get()+25)%125);audioPrefs.edit().putInt("volume",volume.get()).apply();rebuildMenu()},
                "Mute / unmute" to {volume.set(if(volume.get()==0)100 else 0);audioPrefs.edit().putInt("volume",volume.get()).apply();rebuildMenu()},
                "Back" to {go("main")})
            else->listOf("Resume game" to {closeMenu()},"Save states" to {go("states")},
                "Display & graphics" to {go("display")},"Audio" to {go("audio")},
                "Controls" to {go("controls")},
                ("Fast forward: "+if(fastForward.get())"2× (muted)" else "Off") to {fastForward.set(!fastForward.get());rebuildMenu()},
                "Exit to collection" to {go("exit")})
        }
        menuTitle.text=when(page){"states"->"SAVE STATES";"display"->"DISPLAY & GRAPHICS • "+platform;"overlay"->"OVERLAY • "+platform;"audio"->"AUDIO";"controls"->"CONTROLS • "+platform;"delete"->"DELETE STATE";"exit"->"EXIT GAME";else->"QUICK MENU"}
        rows=entries;selected=selected.coerceIn(0,rows.lastIndex)
        menuList.removeAllViews()
        rows.forEachIndexed{i,item->
            val row=TextView(this).apply{
                text=item.first;textSize=15f;setTextColor(Color.WHITE)
                setPadding(dp(10),dp(10),dp(10),dp(10))
                setBackgroundColor(if(i==selected)0xFF365649.toInt() else Color.TRANSPARENT)
                setOnClickListener{if(!stateBusy){selected=i;item.second()}}
            }
            menuList.addView(row)
        }
        menuScroll.post{menuList.getChildAt(selected)?.let{menuScroll.smoothScrollTo(0,it.top)}}
        menuNote.text=if(page=="overlay")"A Toggle  •  B Back  •  Shows in game" else "A Select  •  B Back"
    }
    private fun menuMove(delta:Int){if(!stateBusy){selected=Math.floorMod(selected+delta,rows.size);rebuildMenu()}}
    private fun menuBack(){if(stateBusy)return;if(page=="main")closeMenu() else go(when(page){"delete"->"states";"overlay"->"display";else->"main"})}
    private fun menuSelect(){if(!stateBusy)rows.getOrNull(selected)?.second?.invoke()}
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
        var stagedRom:File?=null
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
            val spec=CoreRegistry.forSystem(platform)?:throw IOException("Unsupported platform")
            // The Sega core selects console hardware from the real file extension. SAF is not a path.
            if(rom.size.toLong()>com.example.pocketlauncher.library.RomIdentity.maxBytes(platform))
                throw IOException("ROM exceeds platform size limit")
            if(spec.fileBacked){
                val extension=CoreRegistry.stagedExtension(platform,intent.getStringExtra("fileName"))
                val temp=File.createTempFile("pocket-${spec.id}-", ".$extension", cacheDir)
                stagedRom=temp
                temp.writeBytes(rom)
            }
            val err=PocketEngine.nativeOpen(directory.absolutePath,rom,spec.id,stagedRom?.absolutePath.orEmpty())
            if(err.isNotBlank())throw IOException(err)
            save=BatteryStore(File(filesDir,"libretro/saves"),rom).also{it.restore()}
            stateStore=StateStore(File(filesDir,"libretro/states"),rom,spec)
            val core=PocketEngine.nativeCoreName()
            val timing=PocketEngine.nativeTiming()
            if(spec!=CoreSpec.MGBA){
                val aspect=PocketEngine.nativeAspect()
                runOnUiThread{if(!isDestroyed)video.setCoreAspect(aspect)}
            }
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
            val meter=PerformanceMeter(fps)
            meter.reset(lastSave,frames,video.framesPresented())
            var measuredEpoch=overlayEpoch
            var previousFast=false
            while(!stopped.get()){
                command.getAndSet(null)?.let{(action,index)->
                    val message=try{
                        val store=stateStore?:throw IOException("State store unavailable")
                        when(action){"save"->store.save(index);"load"->store.load(index);"delete"->store.delete(index)}
                        if(action=="load"){pending=ShortArray(0);pendingOffset=0;primed=0;if(audioPlaying){track?.pause();track?.flush();audioPlaying=false}}
                        "Slot $index • "+when(action){"save"->"Saved";"load"->"Loaded";else->"Deleted"}
                    }catch(e:Exception){e.message?:"State operation failed"}
                    runOnUiThread{stateBusy=false;if(isMenuOpen()){if(page=="delete")page="states";rebuildMenu();menuNote.text=message} else if(!isFinishing&&!isDestroyed)Toast.makeText(this,message,Toast.LENGTH_SHORT).show()}
                }
                if(paused.get()){
                    if(audioPlaying){track?.pause();track?.flush();audioPlaying=false}
                    pending=ShortArray(0);pendingOffset=0;primed=0
                    deadline=System.nanoTime()
                    meter.reset(deadline,frames,video.framesPresented())
                    LockSupport.parkNanos(15_000_000);continue
                }
                val fast=fastForward.get()
                val epoch=overlayEpoch
                if(epoch!=measuredEpoch){
                    meter.reset(System.nanoTime(),frames,video.framesPresented())
                    peak=0;measuredEpoch=epoch
                }
                if(fast!=previousFast){
                    if(audioPlaying){track?.pause();track?.flush();audioPlaying=false}
                    pending=ShortArray(0);pendingOffset=0;primed=0;deadline=System.nanoTime();previousFast=fast
                    meter.reset(deadline,frames,video.framesPresented());peak=0
                }
                val mask=ControllerProfile.remap(input.mask() and suppressMask.inv(),controllerPreset.get())
                val frame=PocketEngine.nativeStep(mask)?:break
                frames++
                if(frame.size>2)video.offer(frame)
                val samples=PocketEngine.nativeAudio()
                if(samples.isNotEmpty()){
                    for(s in samples)peak=maxOf(peak,kotlin.math.abs(s.toInt()))
                    if(track!=null&&!fast){
                        val fresh=resampler.process(samples)
                        val retained=pending.size-pendingOffset
                        if(retained+fresh.size>rate/2){dropped+=retained/2;pending=fresh}
                        else{pending=pending.copyOfRange(pendingOffset,pending.size)+fresh}
                        pendingOffset=0
                    }
                }
                if(!fast)track?.let{t->
                    t.setVolume(if(focusGranted.get())volume.get()/100f else 0f)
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
                meter.sample(now,frames,video.framesPresented())?.let{sample->
                    val stats=PocketEngine.nativeStats()
                    val report="$core | %.1f FPS".format(sample.coreFps)+" | "+video.backendLabel+" | %.1f rendered/s".format(sample.presentedFps)+" | PCM ${stats[2]} peak $peak | written $written head ${track?.playbackHeadPosition?:0} | drop $dropped | pad 0x"+mask.toString(16)+" | active ${stats[5]} | "+(audioError.ifBlank{"audio OK"})
                    Log.i("PocketLibretro",report)
                    val reportEpoch=measuredEpoch
                    runOnUiThread{
                        if(!isDestroyed&&!isMenuOpen()&&reportEpoch==overlayEpoch&&overlayOptions.enabled){
                            overlaySample=sample;overlayReport=report.replace(" | ","\n")
                            refreshOverlay()
                        }
                    }
                    peak=0
                }
                deadline+=if(fast)period/2 else period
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
            try{if(nativeStarted)PocketEngine.nativeClose()}finally{stagedRom?.delete();session.set(false)}
            runOnUiThread{
                running=false
                if(!isFinishing&&!isDestroyed){
                    if(failure!=null)error(failure!!) else finish()
                }
            }
        }
    }
    private fun padBit(event:KeyEvent):Int=when(event.keyCode){
        KeyEvent.KEYCODE_BUTTON_THUMBL->1 shl 14
        KeyEvent.KEYCODE_BUTTON_THUMBR->1 shl 15
        else->PocketInputMapper.map(event)?.let{RetroInput.bit(it)}?:0
    }
    override fun dispatchKeyEvent(event:KeyEvent):Boolean{
        val code=event.keyCode
        val bit=padBit(event)
        val down=event.action==KeyEvent.ACTION_DOWN
        val up=event.action==KeyEvent.ACTION_UP
        val wasOpen=isMenuOpen()
        val previouslySuppressed=suppressMask
        // Record physical releases even while the drawer is visible.
        if(bit!=0&&(down||up)){
            hotkeys.key(event.deviceId,code,bit,down)
            if(!wasOpen){
                if(up||event.repeatCount==0)input.key(event.deviceId,code,bit,down)
            }
            evaluateHotkeys()
        }
        if(wasOpen||isMenuOpen()){
            if(down && bit and (previouslySuppressed or suppressMask)==0){
                when(code){
                    KeyEvent.KEYCODE_DPAD_UP->menuMove(-1)
                    KeyEvent.KEYCODE_DPAD_DOWN->menuMove(1)
                    KeyEvent.KEYCODE_BUTTON_A,KeyEvent.KEYCODE_DPAD_CENTER,KeyEvent.KEYCODE_ENTER->if(event.repeatCount==0)menuSelect()
                    KeyEvent.KEYCODE_BUTTON_B,KeyEvent.KEYCODE_BACK,KeyEvent.KEYCODE_MENU->if(event.repeatCount==0)menuBack()
                    else->Unit
                }
            }
            return true
        }
        if(code==KeyEvent.KEYCODE_BACK||code==KeyEvent.KEYCODE_MENU){
            if(down&&event.repeatCount==0)openMenu()
            return true
        }
        return if(bit!=0)true else super.dispatchKeyEvent(event)
    }
    override fun dispatchGenericMotionEvent(event:MotionEvent):Boolean{
        if(event.action==MotionEvent.ACTION_MOVE&&(event.isFromSource(InputDevice.SOURCE_JOYSTICK)||event.isFromSource(InputDevice.SOURCE_GAMEPAD)||event.isFromSource(InputDevice.SOURCE_DPAD))){
            val hat=RetroInput.axes(event.getAxisValue(MotionEvent.AXIS_HAT_X),event.getAxisValue(MotionEvent.AXIS_HAT_Y))
            val stick=RetroInput.axes(event.getAxisValue(MotionEvent.AXIS_X),event.getAxisValue(MotionEvent.AXIS_Y))
            val wasOpen=isMenuOpen()
            hotkeys.hat(event.deviceId,hat)
            if(!wasOpen)input.axes(event.deviceId,hat,stick)
            evaluateHotkeys()
            if(wasOpen&&isMenuOpen()){
                val y=if(kotlin.math.abs(event.getAxisValue(MotionEvent.AXIS_HAT_Y))>.5f)event.getAxisValue(MotionEvent.AXIS_HAT_Y) else event.getAxisValue(MotionEvent.AXIS_Y)
                val direction=if(y<-.55f)-1 else if(y>.55f)1 else 0
                if(direction!=0&&direction!=menuAxis&&suppressMask and (16 or 32)==0)menuMove(direction)
                menuAxis=direction
            }
            return true
        }
        return super.dispatchGenericMotionEvent(event)
    }
    override fun onWindowFocusChanged(hasFocus:Boolean){super.onWindowFocusChanged(hasFocus);if(!hasFocus){input.clear();resetHotkeys()}else{immersive();video.requestFocus()}}
    override fun onPause(){backgrounded=true;stopped.set(true);input.clear();resetHotkeys();super.onPause()}
    override fun onResume(){super.onResume();if(backgrounded&&!running)finish()}
    override fun onDestroy(){stopped.set(true);resetHotkeys();if(::video.isInitialized)video.close();super.onDestroy()}
}

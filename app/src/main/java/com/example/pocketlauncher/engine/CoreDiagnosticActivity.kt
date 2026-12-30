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
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.pocketlauncher.theme.AppearancePreferences
import com.example.pocketlauncher.theme.paletteFor
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.locks.LockSupport
import java.io.File
import com.example.pocketlauncher.library.DiscStorage
import com.example.pocketlauncher.library.DirectDiscSession
import com.example.pocketlauncher.library.RomLibrary
import com.example.pocketlauncher.library.PspStorage
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import java.util.Locale
import android.util.Log

/** Fullscreen player; one core owner thread, no UI chrome during gameplay. */
class CoreDiagnosticActivity:Activity(){
    companion object {
        private val session=AtomicBoolean(false)
        fun isSessionActive():Boolean=session.get()
        const val MAX_ROM=64*1024*1024
        private const val DiscLayoutLimit=16
    }
    private val menuPalette by lazy{paletteFor(AppearancePreferences.load(applicationContext),com.example.pocketlauncher.personalisation.PersonalisationPreferences.load(applicationContext).accent)}
    private val stopped=AtomicBoolean(false)
    private val explicitExit=AtomicBoolean(false)
    private val paused=AtomicBoolean(false)
    private val input=GameplayInput()
    private val focusGranted=AtomicBoolean(true)
    private lateinit var video:GameVideoView
    private lateinit var statsView:TextView
    private lateinit var loadingView:TextView
    private val pspSurface=AtomicReference<Surface?>(null)
    @Volatile private var directAttempted=false
    @Volatile private var gameWorker:Thread?=null
    private val analog=AtomicReference(IntArray(4))
    private val triggers=AtomicReference(IntArray(2))
    @Volatile private var discInfo=intArrayOf(0,-1)
    private val psxDualshock by lazy{AtomicBoolean(prefs.getBoolean("psx_dualshock",false))}
    private fun clearInput(){input.clear();analog.set(IntArray(4));triggers.set(IntArray(2))}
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
    private val hardwarePlatform get()=platform=="PSP"||platform=="DC"||platform=="N64"||platform=="GC"||platform=="SAT"
    private fun hardwareRenderer()=when(platform){"SAT"->DiagnosticRenderer.SATURN_GLES;"DC"->DiagnosticRenderer.DREAMCAST_GLES;"N64"->DiagnosticRenderer.N64_GLES;"GC"->DiagnosticRenderer.GAMECUBE_GLES;else->DiagnosticRenderer.PSP_GLES}
    private val prefs by lazy{getSharedPreferences(DisplayProfile.preferenceName(platform),MODE_PRIVATE)}
    private val controllerMapping by lazy{AtomicReference(SystemButtonMapping.load(platform,
        prefs.getString("controller_map_v1",null),prefs.getInt("controller_preset",-1).takeIf{it in 0..3}))}
    private var mappingSource=8
    private var layoutToast:Toast?=null
    private fun ndsView():NdsView{
        val old=NdsScreens.fromOld(prefs.getInt("nds_layout",1))
        return NdsView(NdsScreens.valid(prefs.getInt("nds_view",old.layout)),prefs.getBoolean("nds_swapped",old.swapped))
    }
    private fun setNdsView(view:NdsView){
        prefs.edit().putInt("nds_view",view.layout).putBoolean("nds_swapped",view.swapped).apply()
        PocketEngine.nativeSetNdsLayout(NdsScreens.nativeValue(view))
    }
    private var mappingRow=0
    private fun saveMapping(mapping:SystemButtonMapping){
        controllerMapping.set(mapping)
        prefs.edit().putString("controller_map_v1",mapping.encode()).remove("controller_preset").apply()
        clearInput()
    }
    private fun returnToRemap(){
        page="remap";selected=mappingRow;rebuildMenu()
    }
    private val audioPrefs by lazy{getSharedPreferences("gameplay_display",MODE_PRIVATE)}
    private fun immersive(){
        // The gameplay surface follows the real landscape window, including on 3:2 and 4:3 handhelds.
        WindowCompat.setDecorFitsSystemWindows(window,false)
        WindowCompat.getInsetsController(window,window.decorView).apply{
            systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if(android.os.Build.VERSION.SDK_INT>=28){
            window.attributes=window.attributes.apply{
                layoutInDisplayCutoutMode=if(android.os.Build.VERSION.SDK_INT>=30)
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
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
        if(platform=="NDS"){
            // A finger is the DS stylus, so holding the screen must not open the menu.
            video.setOnLongClickListener(null);video.isLongClickable=false
            video.setOnTouchListener{view,event->
                val down=event.actionMasked!=android.view.MotionEvent.ACTION_UP&&event.actionMasked!=android.view.MotionEvent.ACTION_CANCEL
                video.pointerAt(event.x,event.y)?.let{PocketEngine.nativePointer(it.first,it.second,down)}
                if(event.actionMasked==android.view.MotionEvent.ACTION_UP)view.performClick()
                true
            }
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
        loadingView=TextView(this).apply{
            setTextColor(Color.WHITE);textSize=16f;gravity=Gravity.CENTER
            setPadding(dp(16),dp(10),dp(16),dp(10))
            setBackgroundColor(0xDD111114.toInt())
            text=when(platform){"PSP"->"Preparing PSP image…\nB Cancel";"SAT"->"Preparing Saturn disc…\nB Cancel";"DC"->"Preparing Dreamcast disc…\nB Cancel";"N64"->"Preparing Nintendo 64 cartridge…\nB Cancel";"GC"->"Preparing GameCube disc…\nB Cancel";else->"Preparing PlayStation disc…\nB Cancel"}
            visibility=if(platform=="PS1"||hardwarePlatform)View.VISIBLE else View.GONE
        }
        val layout=FrameLayout(this).apply{
            setBackgroundColor(Color.BLACK)
            addView(video,FrameLayout.LayoutParams(-1,-1))
            if(hardwarePlatform){
                val surfaceView=SurfaceView(this@CoreDiagnosticActivity).apply{
                    isFocusable=false
                    holder.addCallback(object:SurfaceHolder.Callback{
                        override fun surfaceCreated(holder:SurfaceHolder){pspSurface.set(holder.surface)}
                        override fun surfaceChanged(holder:SurfaceHolder,format:Int,width:Int,height:Int){pspSurface.set(holder.surface)}
                        override fun surfaceDestroyed(holder:SurfaceHolder){
                            pspSurface.set(null);stopped.set(true)
                            try{gameWorker?.join(1500)}catch(_:InterruptedException){Thread.currentThread().interrupt()}
                        }
                    })
                }
                addView(surfaceView,FrameLayout.LayoutParams(-1,-1))
            }
            addView(loadingView,FrameLayout.LayoutParams(-2,-2,Gravity.CENTER))
            addView(statsView,FrameLayout.LayoutParams(-2,-2,Gravity.TOP or Gravity.END).apply{
                topMargin=dp(5);marginEnd=dp(5)
            })
        }
        scrim=View(this).apply{setBackgroundColor(0x66000000);visibility=View.GONE;setOnClickListener{closeMenu()}}
        layout.addView(scrim,FrameLayout.LayoutParams(-1,-1))
        drawer=LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL
            background=android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(menuPalette.panelTop.copy(alpha=.97f).toArgb(),menuPalette.surface.copy(alpha=.97f).toArgb()))
            setPadding(dp(16),dp(12),dp(16),dp(10));visibility=View.GONE
        }
        menuTitle=TextView(this).apply{setTextColor(menuPalette.accent.toArgb());typeface=android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL);textSize=16f;setPadding(0,0,0,dp(6))}
        menuList=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        menuScroll=ScrollView(this).apply{isFillViewport=false;addView(menuList)}
        menuNote=TextView(this).apply{setTextColor(menuPalette.muted.toArgb());textSize=12f}
        drawer.addView(menuTitle);drawer.addView(menuScroll,LinearLayout.LayoutParams(-1,0,1f));drawer.addView(menuNote)
        layout.addView(drawer,FrameLayout.LayoutParams((resources.displayMetrics.widthPixels*.43f).toInt(),-1,Gravity.LEFT))
        volume.set(audioPrefs.getInt("volume",100).coerceIn(0,100))
        setContentView(layout);video.requestFocus()
        refreshOverlay()
        video.onBackendChanged={
            if(running&&!hardwarePlatform)TesterDiagnostics.recorder.backend(DiagnosticRenderer.fromLabel(video.backendLabel))
            if(isMenuOpen()&&page=="display"&&!stateBusy)rebuildMenu()
        }
        if(!hardwarePlatform)video.selectGpu(prefs.getBoolean("gpu_renderer",true))
        val uri=intent.getStringExtra("uri")
        if(uri.isNullOrBlank()){error("Missing ROM URI");return}
        if(!session.compareAndSet(false,true)){error("Previous game still closing. Try again.");return}
        TesterDiagnostics.recorder.begin(platform,if(hardwarePlatform)hardwareRenderer() else DiagnosticRenderer.fromLabel(video.backendLabel))
        running=true
        val trail=LaunchTrail.start(this,platform)
        runCatching{PocketEngine.nativeSetTrail(trail)}
        gameWorker=Thread({runGame(Uri.parse(uri))},"PocketLibretro").also{it.start()}
    }
    private fun error(text:String){runOnUiThread{
        if(!isFinishing&&!isDestroyed){
            val dialog=AlertDialog.Builder(this,AppearancePreferences.dialogStyle(this)).setTitle("PocketLauncher").setMessage(text)
                .setPositiveButton("Return"){_,_->finish()}.setOnCancelListener{finish()}
            if(directAttempted&&!intent.getBooleanExtra("forceDiscCopy",false)){
                dialog.setNeutralButton("Retry with copying"){_,_->
                    startActivity(android.content.Intent(intent).putExtra("forceDiscCopy",true));finish()
                }
            }
            dialog.show()
        }
    }}
    private fun isMenuOpen()=::drawer.isInitialized&&drawer.visibility==View.VISIBLE
    private fun openMenu(){
        if(stopped.get()||isMenuOpen()||loadingView.visibility==View.VISIBLE)return
        paused.set(true);clearInput();menuAxis=0;hotkeys.cancelCandidate()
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
        clearInput();menuAxis=0;hotkeys.cancelCandidate()
        resetOverlaySample()
        if(!stopped.get())paused.set(false)
        immersive();video.requestFocus()
    }
    private fun go(target:String){page=target;selected=0;rebuildMenu()}
    private fun enqueue(action:String,index:Int=slot){
        if(stateBusy||stateStore==null){if(isMenuOpen())menuNote.text="Game not ready" else Toast.makeText(this,"Game not ready",Toast.LENGTH_SHORT).show();return}
        if(command.compareAndSet(null,action to index)){stateBusy=true;if(isMenuOpen())menuNote.text="Working…"}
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
            "exit"->listOf("Cancel" to {go("main")},"Confirm exit" to {explicitExit.set(true);if(platform=="PSP"||platform=="N64"||platform=="GC"){stateBusy=true;menuNote.text="Saving automatic resume…"};stopped.set(true);if(!running)finish()})
            "delete"->listOf("Cancel" to {go("states")},"Confirm delete slot "+slot to {enqueue("delete")})
            "display"->if(hardwarePlatform)buildList<Pair<String,()->Unit>>{
                add(("Aspect: "+displayNames[video.scaleMode]+(if(video.scaleMode==0)" (${video.viewportLabel()})" else "")) to {video.scaleMode=(video.scaleMode+1)%4;prefs.edit().putInt("scale",video.scaleMode).apply();rebuildMenu()})
                add(("Smoothing: "+if(video.smooth)"On" else "Off") to {video.smooth=!video.smooth;prefs.edit().putBoolean("smooth",video.smooth).apply();rebuildMenu()})
                add(("Shader: "+effects[video.effect]) to {video.effect=(video.effect+1)%effects.size;prefs.edit().putInt("effect",video.effect).apply();rebuildMenu()})
                add(("Shader intensity: "+video.intensity+"%") to {video.intensity=(video.intensity+25)%125;prefs.edit().putInt("shader_intensity",video.intensity).apply();rebuildMenu()})
                if(platform=="SAT")add(("Saturn processor: "+(if(prefs.getBoolean("sat_interpreter",false))"Compatible (slower)" else "Fast")+" (next launch)") to {
                    prefs.edit().putBoolean("sat_interpreter",!prefs.getBoolean("sat_interpreter",false)).apply();rebuildMenu()
                })
                if(platform=="PSP")add(("Internal resolution: "+prefs.getInt("psp_resolution",1).coerceIn(1,4)+"× (next launch)") to {
                    prefs.edit().putInt("psp_resolution",prefs.getInt("psp_resolution",1).coerceIn(1,4)%4+1).apply();rebuildMenu()
                })
                if(platform=="GC"){
                    add(("Internal resolution: "+prefs.getInt("gc_resolution",1).coerceIn(1,2)+"× (next launch)") to {
                        prefs.edit().putInt("gc_resolution",prefs.getInt("gc_resolution",1).coerceIn(1,2)%2+1).apply();rebuildMenu()
                    })
                    add(("Fast memory: "+(if(prefs.getBoolean("gc_fast_memory",true))"On" else "Off")+" (next launch)") to {
                        prefs.edit().putBoolean("gc_fast_memory",!prefs.getBoolean("gc_fast_memory",true)).apply();rebuildMenu()
                    })
                }
                if(platform=="N64")add(("Internal resolution: "+prefs.getInt("n64_resolution",1).coerceIn(1,4)+"× (next launch)") to {
                    prefs.edit().putInt("n64_resolution",prefs.getInt("n64_resolution",1).coerceIn(1,4)%4+1).apply();rebuildMenu()
                })
                if(platform=="N64")for((key,label) in listOf("n64_accurate_blending" to "Accurate blending","n64_native_2d" to "Native 2D graphics",
                    "n64_smooth_joins" to "Smooth 2D joins","n64_sync_color" to "Copy frame to memory")){
                    add((label+": "+(if(prefs.getBoolean(key,false))"On" else "Off")+" (next launch)") to {
                        prefs.edit().putBoolean(key,!prefs.getBoolean(key,false)).apply();rebuildMenu()
                    })
                }
                add(("Overlay • "+if(overlayOptions.enabled)"${overlayOptions.count} enabled" else "Off") to {go("overlay")})
                add("Back" to {go("main")})
            }
            else listOfNotNull(
                if(platform=="NDS")("DS layout: "+NdsScreens.layoutLabel(ndsView().layout)) to {setNdsView(NdsScreens.nextLayout(ndsView()));rebuildMenu()} else null,
                if(platform=="NDS")("DS screens: "+NdsScreens.screenLabel(ndsView())) to {setNdsView(NdsScreens.swap(ndsView()));rebuildMenu()} else null,
                "Aspect: "+displayNames[video.scaleMode]+(if(video.scaleMode==0)" (${video.viewportLabel()})" else "") to {video.scaleMode=(video.scaleMode+1)%4;prefs.edit().putInt("scale",video.scaleMode).apply();video.invalidate();rebuildMenu()},
                "Shader: "+effects[video.effect] to {video.effect=(video.effect+1)%effects.size;prefs.edit().putInt("effect",video.effect).apply();rebuildMenu()},
                "Shader intensity: "+video.intensity+"%" to {video.intensity=(video.intensity+25)%125;prefs.edit().putInt("shader_intensity",video.intensity).apply();rebuildMenu()},
                "Renderer: "+video.backendLabel to {val next=!video.gpuRequested;prefs.edit().putBoolean("gpu_renderer",next).apply();video.selectGpu(next);rebuildMenu()},
                ("Smoothing: "+if(video.smooth)"On" else "Off") to {video.smooth=!video.smooth;prefs.edit().putBoolean("smooth",video.smooth).apply();video.invalidate();rebuildMenu()},
                ("Overlay • "+if(overlayOptions.enabled)"${overlayOptions.count} enabled" else "Off") to {go("overlay")},
                "Reset "+platform+" display" to {
                    video.scaleMode=DisplayProfile.DEFAULT_SCALE;video.effect=0;video.smooth=false;video.intensity=100
                    prefs.edit().remove("scale").remove("effect").remove("smooth").remove("shader_intensity").remove("gpu_renderer")
                        .remove("nds_layout").remove("nds_view").remove("nds_swapped").remove("overlay_fps").remove("overlay_speed").remove("overlay_presented").remove("overlay_diagnostics").apply()
                    overlayOptions=OverlayOptions();refreshOverlay()
                    video.selectGpu(true)
                    if(platform=="NDS")setNdsView(NdsScreens.DEFAULT)
                    video.invalidate();rebuildMenu()
                },
                "Back" to {go("main")})
            "overlay"->listOf(
                ("FPS counter: "+if(overlayOptions.fps)"On" else "Off") to {changeOverlay(overlayOptions.copy(fps=!overlayOptions.fps))},
                ("Speed counter: "+if(overlayOptions.speed)"On" else "Off") to {changeOverlay(overlayOptions.copy(speed=!overlayOptions.speed))},
                ("Rendered FPS: "+if(overlayOptions.presented)"On" else "Off") to {changeOverlay(overlayOptions.copy(presented=!overlayOptions.presented))},
                ("Detailed diagnostics: "+if(overlayOptions.diagnostics)"On" else "Off") to {changeOverlay(overlayOptions.copy(diagnostics=!overlayOptions.diagnostics))},
                "Tester report (copy)" to {TesterReportDialog.show(this,allowShare=false)},
                "Back" to {go("display")})
            "controls"->buildList {
                add("Remap controls" to {go("remap")})
                if(platform!="N64"&&platform!="GC")add("Button presets" to {go("presets")})
                add("Reset controls" to {go("reset_controls")})
                if(platform=="GC")add(("D-pad moves: "+if(prefs.getBoolean("gc_dpad_stick",true))"Control Stick" else "D-pad") to {
                    prefs.edit().putBoolean("gc_dpad_stick",!prefs.getBoolean("gc_dpad_stick",true)).apply();rebuildMenu()
                })
                if(platform=="PS1")add(("Controller: "+if(psxDualshock.get())"DualShock" else "Digital pad") to {
                    enqueue("controller",if(psxDualshock.get())0 else 1)
                })
                add("Back" to {go("main")})
            }
            "remap"->buildList {
                val mapping=controllerMapping.get()
                for((index,id) in SystemButtonMapping.physicalOrder.withIndex()){
                    val target=SystemButtonMapping.targetLabel(platform,mapping.target(id))
                    add((SystemButtonMapping.physicalLabel(id)+" → "+target) to {
                        mappingSource=id;mappingRow=index
                        page="remap_target"
                        val targets=SystemButtonMapping.availableTargets(platform)
                        selected=targets.indexOf(mapping.target(id)).takeIf{it>=0}?:targets.size
                        rebuildMenu()
                    })
                }
                add("Back" to {go("controls")})
            }
            "remap_target"->buildList {
                val current=controllerMapping.get()
                for(id in SystemButtonMapping.availableTargets(platform)+listOf(-1)){
                    val label=SystemButtonMapping.targetLabel(platform,id)+(if(current.target(mappingSource)==id)" • Current" else "")
                    add(label to {saveMapping(current.assign(mappingSource,id));returnToRemap()})
                }
                add("Cancel" to {returnToRemap()})
            }
            "presets"->buildList {
                for(index in ControllerProfile.labels.indices){
                    val label=if(platform=="DC")when(index){0->"Original position layout";3->"Match Dreamcast labels (default)";else->ControllerProfile.labels[index]} else ControllerProfile.labels[index]
                    add(label to {saveMapping(SystemButtonMapping.fromPreset(index));go("controls")})
                }
                add("Back" to {go("controls")})
            }
            "reset_controls"->listOf(
                "Cancel" to {go("controls")},
                "Reset $platform controls" to {
                    saveMapping(SystemButtonMapping.default(platform))
                    go("controls")
                })
            "discs"->buildList {
                val count=discInfo[0];val active=discInfo[1]
                for(i in 0 until count.coerceIn(0,DiscLayoutLimit)){
                    add(("Disc ${i+1}"+if(i==active)" • Inserted" else "") to {if(i!=active)enqueue("disc",i)})
                }
                add("Back" to {go("main")})
            }
            "audio"->listOf(
                "Volume: "+volume.get()+"%" to {volume.set((volume.get()+25)%125);audioPrefs.edit().putInt("volume",volume.get()).apply();rebuildMenu()},
                "Mute / unmute" to {volume.set(if(volume.get()==0)100 else 0);audioPrefs.edit().putInt("volume",volume.get()).apply();rebuildMenu()},
                "Back" to {go("main")})
            else->buildList {
                add("Resume game" to {closeMenu()})
                add("Save states" to {go("states")})
                if(platform=="PS1"&&discInfo[0]>1)add("Disc switch • ${discInfo[1]+1}/${discInfo[0]}" to {go("discs")})
                add("Display & graphics" to {go("display")})
                add("Audio" to {go("audio")})
                add("Controls" to {go("controls")})
                add(("Fast forward: "+if(fastForward.get())"2× (muted)" else "Off") to {fastForward.set(!fastForward.get());rebuildMenu()})
                add("Exit to collection" to {go("exit")})
            }
        }
        menuTitle.text=when(page){"states"->"SAVE STATES";"display"->"DISPLAY & GRAPHICS • "+platform;"overlay"->"OVERLAY • "+platform;"audio"->"AUDIO";"controls"->"CONTROLS • "+platform;"remap"->"REMAP • "+platform;"remap_target"->"MAP "+SystemButtonMapping.physicalLabel(mappingSource);"presets"->"PRESETS • "+platform;"reset_controls"->"RESET • "+platform;"delete"->"DELETE STATE";"discs"->"DISC SWITCH";"exit"->"EXIT GAME";else->"QUICK MENU"}
        rows=entries;selected=selected.coerceIn(0,rows.lastIndex)
        menuList.removeAllViews()
        rows.forEachIndexed{i,item->
            val row=TextView(this).apply{
                text=item.first;textSize=15f;setTextColor(if(i==selected)menuPalette.accent.toArgb() else menuPalette.text.toArgb())
                setPadding(dp(10),dp(8),dp(10),dp(8))
                setBackgroundColor(if(i==selected)menuPalette.focusTop.toArgb() else Color.TRANSPARENT)
                setOnClickListener{if(!stateBusy){selected=i;item.second()}}
            }
            menuList.addView(row)
        }
        menuScroll.post{menuList.getChildAt(selected)?.let{menuScroll.smoothScrollTo(0,it.top)}}
        menuNote.text=when(page){
            "overlay"->"A Toggle  •  B Back  •  Shows in game"
            "remap"->"Physical → game  •  Saved for $platform"
            "remap_target"->"A Assign  •  B Cancel  •  Swaps if in use"
            "presets"->"A Replace $platform map  •  B Back"
            else->"A Select  •  B Back"
        }
    }
    private fun menuMove(delta:Int){if(!stateBusy){selected=Math.floorMod(selected+delta,rows.size);rebuildMenu()}}
    private fun menuBack(){if(stateBusy)return;when(page){"main"->closeMenu();"remap_target"->returnToRemap();else->go(when(page){"delete"->"states";"overlay"->"display";"remap","presets","reset_controls"->"controls";else->"main"})}}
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
        var stagedDirectory:File?=null
        var directSession:DirectDiscSession?=null
        var save:BatteryStore?=null
        val playClock=com.example.pocketlauncher.library.PlaytimeClock()
        val historyKey=com.example.pocketlauncher.library.GameHistory.key(platform,intent.getStringExtra("gameSha").orEmpty())
        val history by lazy{com.example.pocketlauncher.library.GameHistoryStore(applicationContext)}
        var playStarted=0L
        var recorded=false
        var lastCheckpoint=0L
        fun checkpoint(now:Long,force:Boolean=false){
            val key=historyKey?:return
            if(playStarted==0L)return
            if(!force&&lastCheckpoint!=0L&&now-lastCheckpoint<15_000_000_000L)return
            val delta=playClock.pendingMillis()
            if(delta==0L&&recorded)return
            try{
                history.addPlay(key,playStarted,delta)
                playClock.committed(delta);recorded=true;lastCheckpoint=now
            }catch(e:Exception){Log.w("PocketLibretro","Playtime checkpoint failed",e);lastCheckpoint=now}
        }
        var frames=0L;var written=0L;var dropped=0L
        var peak=0;var audioError=""
        val manager=getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val attributes=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
        val focus=AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener{change->focusGranted.set(change>0)}.build()
        var failure:String?=null
        var gracefulStop=false
        var coreOpened=false
        try{
            val spec=CoreRegistry.forSystem(platform)?:throw IOException("Unsupported platform")
            val psx=spec==CoreSpec.PCSX
            val psp=spec==CoreSpec.PPSSPP
            val dc=spec==CoreSpec.FLYCAST
            val sat=spec==CoreSpec.YABASANSHIRO
            val n64=spec==CoreSpec.MUPEN64
            val gc=spec==CoreSpec.DOLPHIN
            val nds=spec==CoreSpec.MELONDS
            val hw=psp||dc||n64||gc||sat
            if(dc)DreamcastBios.requireInstalled(this)
            if(sat)SaturnBios.requireInstalled(this)
            fun presentedCount()=if(hw)PocketEngine.nativeHardwareFrames() else video.framesPresented()
            val rom=if(psx||psp||dc||gc||nds||sat)ByteArray(0) else loadRom(uri)
            if(n64&&!com.example.pocketlauncher.library.N64Cartridge.normalizeInPlace(rom))throw IOException("Invalid Nintendo 64 cartridge")
            if(stopped.get())return
            val directory=if(sat)SaturnBios.system(this) else if(gc)GameCubeAssets.system(this){stopped.get()} else if(dc)DreamcastBios.system(this) else if(psp)PspAssets.system(this){stopped.get()} else if(psx)PsxBios.directory(this) else if(n64)File(filesDir,"libretro/n64/system").apply{mkdirs()} else File(filesDir,"libretro/system").apply{mkdirs()}
            var saveDirectory=if(sat)SaturnBios.saves(this) else if(gc)GameCubeAssets.saves(this) else if(dc)DreamcastBios.saves(this) else if(psp)PspAssets.saves(this) else if(psx)File(filesDir,"libretro/psx/cards").apply{mkdirs()} else CoreRegistry.batteryNamespace(spec)?.let{File(filesDir,"libretro/core-data/$it").apply{mkdirs()}} ?: directory
            if(PocketEngine.getStatus()!="READY")throw IOException("Native host unavailable")
            val discHash=if(psx||dc||sat){
                val hash=intent.getStringExtra("gameSha").orEmpty().lowercase(Locale.ROOT)
                if(!hash.matches(Regex("[0-9a-f]{40}")))throw IOException("Disc not indexed; rescan the library")
                val game=RomLibrary(this).load().systems.first{it.shortName==platform}.games
                    .firstOrNull{it.sha1.equals(hash,true)&&it.uri==uri.toString()}
                    ?:throw IOException("Disc not found; rescan the library")
                val plan=game.discPlan?:throw IOException("Disc layout missing; rescan the library")
                if(dc||sat||intent.getIntExtra("resumeSlot",0)!=0){
                    // Revalidate the existing sampled disc fingerprint on an explicit resume.
                    val currentHash=DiscStorage.identity(this,plan){if(stopped.get())throw IOException("Cancelled")}
                    if(!currentHash.equals(hash,true))throw IOException("Cannot resume: disc changed. Rescan your library.")
                }
                // A previous process may have died while staging; the session guard excludes concurrent players.
                val discPrefix=if(sat)"pocket-sat-" else if(dc)"pocket-dc-" else "pocket-psx-"
                cacheDir.listFiles()?.filter{it.isDirectory&&it.name.startsWith(discPrefix)}?.forEach{it.deleteRecursively()}
                val temp=File(cacheDir,discPrefix+java.util.UUID.randomUUID()).apply{if(!mkdir())throw IOException("Cannot create disc staging folder")}
                stagedDirectory=temp
                val direct=DirectDiscSession().also{directSession=it}
                stagedRom=if(sat||intent.getBooleanExtra("forceDiscCopy",false))null else DiscStorage.direct(this,plan,temp,direct){stopped.get()}
                if(stagedRom==null){
                    direct.close();directSession=null
                    temp.listFiles()?.forEach{it.delete()}
                    stagedRom=DiscStorage.stage(this,plan,temp,{stopped.get()}){message->
                        runOnUiThread{if(!isDestroyed)loadingView.text="Compatibility copy\n"+message+"\nB Cancel"}
                    }
                }else Log.i("PocketLibretro","$platform direct seekable storage: no ROM copy")
                runOnUiThread{if(!isDestroyed)loadingView.text=if(sat)"Starting Saturn…\nB Cancel" else if(dc)"Starting Dreamcast…\nB Cancel" else "Starting PlayStation…"}
                hash
            }else if(nds){
                val hash=intent.getStringExtra("gameSha").orEmpty().lowercase(Locale.ROOT)
                if(!hash.matches(Regex("[0-9a-f]{40}")))throw IOException("Nintendo DS game not indexed; rescan the library")
                RomLibrary(this).load().systems.first{it.shortName==platform}.games
                    .firstOrNull{it.sha1.equals(hash,true)&&it.uri==uri.toString()}
                    ?:throw IOException("Game not found; rescan the library")
                runOnUiThread{if(!isDestroyed)loadingView.text="Starting Nintendo DS…\nB Cancel"}
                hash
            }else if(psp){
                val hash=intent.getStringExtra("gameSha").orEmpty().lowercase(Locale.ROOT)
                if(!hash.matches(Regex("[0-9a-f]{40}")))throw IOException("PSP image not indexed; rescan the library")
                val extension=intent.getStringExtra("fileName").orEmpty().substringAfterLast('.').lowercase(Locale.ROOT)
                cacheDir.listFiles()?.filter{it.isDirectory&&it.name.startsWith("pocket-psp-")}?.forEach{it.deleteRecursively()}
                val temp=File(cacheDir,"pocket-psp-"+java.util.UUID.randomUUID()).apply{if(!mkdir())throw IOException("Cannot create PSP staging folder")}
                stagedDirectory=temp
                val identity=PspStorage.identify(this,uri,extension)
                if(identity==null||!identity.equals(hash,true))throw IOException("PSP image changed; rescan library")
                val direct=DirectDiscSession().also{directSession=it}
                val alias=File(temp,"game.$extension")
                if(!intent.getBooleanExtra("forceDiscCopy",false)&&direct.add(this,uri,alias)){
                    stagedRom=alias;Log.i("PocketLibretro","PSP direct seekable storage: no ROM copy")
                }else{
                    direct.close();directSession=null
                    stagedRom=PspStorage.stage(this,uri,extension,hash,temp,{stopped.get()}){message->
                        runOnUiThread{if(!isDestroyed)loadingView.text="Compatibility copy\n"+message+"\nB Cancel"}
                    }
                }
                runOnUiThread{if(!isDestroyed)loadingView.text="Starting PPSSPP…\nB Cancel"}
                hash
            }else if(gc){
                val hash=intent.getStringExtra("gameSha").orEmpty().lowercase(Locale.ROOT)
                if(!hash.matches(Regex("[0-9a-f]{40}")))throw IOException("GameCube disc not indexed; rescan the library")
                val extension=intent.getStringExtra("fileName").orEmpty().substringAfterLast('.').lowercase(Locale.ROOT)
                cacheDir.listFiles()?.filter{it.isDirectory&&it.name.startsWith("pocket-gc-")}?.forEach{it.deleteRecursively()}
                val temp=File(cacheDir,"pocket-gc-"+java.util.UUID.randomUUID()).apply{if(!mkdir())throw IOException("Cannot create GameCube staging folder")}
                stagedDirectory=temp
                val info=com.example.pocketlauncher.library.GameCubeStorage.inspect(this,uri,extension)
                if(info==null||!info.hash.equals(hash,true))throw IOException("GameCube disc changed; rescan library")
                val direct=DirectDiscSession().also{directSession=it}
                val alias=File(temp,"game.$extension")
                if(!intent.getBooleanExtra("forceDiscCopy",false)&&direct.add(this,uri,alias)){
                    stagedRom=alias;Log.i("PocketLibretro","GameCube direct seekable storage: no ROM copy")
                }else{
                    direct.close();directSession=null
                    stagedRom=com.example.pocketlauncher.library.GameCubeStorage.stage(this,uri,extension,hash,temp,{stopped.get()}){message->
                        runOnUiThread{if(!isDestroyed)loadingView.text="Compatibility copy\n"+message+"\nB Cancel"}
                    }
                }
                runOnUiThread{if(!isDestroyed)loadingView.text="Starting GameCube…\nThe first start can take a while\nB Cancel"}
                hash
            }else if(n64){
                val hash=java.security.MessageDigest.getInstance("SHA-1").digest(rom).joinToString(""){"%02x".format(Locale.ROOT,it.toInt() and 255)}
                if(!hash.equals(intent.getStringExtra("gameSha").orEmpty(),true))throw IOException("Nintendo 64 cartridge changed; rescan the library")
                runOnUiThread{if(!isDestroyed)loadingView.text="Starting Nintendo 64…\nB Cancel"}
                hash
            }else{
                if(rom.size.toLong()>com.example.pocketlauncher.library.RomIdentity.maxBytes(platform))
                    throw IOException("ROM exceeds platform size limit")
                if(spec.fileBacked){
                    val extension=CoreRegistry.stagedExtension(platform,intent.getStringExtra("fileName"))
                    val temp=if(spec==CoreSpec.BEETLE_NGP){
                        // This core writes its cartridge save itself and names it after the ROM file,
                        // so the name must be stable and the folder private to this cartridge.
                        val cartridge=java.security.MessageDigest.getInstance("SHA-1").digest(rom).joinToString(""){"%02x".format(Locale.ROOT,it.toInt() and 255)}
                        saveDirectory=File(filesDir,"libretro/saves/${spec.stateNamespace}/$cartridge").apply{mkdirs()}
                        val folder=File(cacheDir,"pocket-ngp-"+java.util.UUID.randomUUID()).apply{if(!mkdir())throw IOException("Cannot create staging folder")}
                        stagedDirectory=folder
                        File(folder,"game.$extension")
                    }else File.createTempFile("pocket-${spec.id}-", ".$extension", cacheDir)
                    stagedRom=temp;temp.writeBytes(rom)
                }
                ""
            }
            if(stopped.get())return
            directSession?.let{directAttempted=true;if(!PocketEngine.nativeSetDiscFiles(it.paths,it.fds))throw IOException("Could not register read-only disc handles")}
            val storageMode=when{directSession!=null->DiagnosticStorage.DIRECT;stagedRom!=null->DiagnosticStorage.STAGED;else->DiagnosticStorage.MEMORY}
            val pspResolution=if(psp)prefs.getInt("psp_resolution",1) else null
            TesterDiagnostics.recorder.prepared(storageMode,pspResolution)
            LaunchTrail.note(this,"Game files ready ("+storageMode.label+")")
            stagedRom?.parentFile?.listFiles()?.sortedBy{it.name}?.forEach{file->
                LaunchTrail.note(this,"  "+file.name+" "+file.length()+" bytes")
                if(file.extension=="cue")runCatching{file.useLines{lines->lines.take(40).forEach{LaunchTrail.note(this,"    "+it.trim())}}}
            }
            LaunchTrail.note(this,"Opening the emulator")
            val err=if(hw){
                val until=System.nanoTime()+5_000_000_000L
                while(pspSurface.get()==null&&!stopped.get()&&System.nanoTime()<until)LockSupport.parkNanos(20_000_000)
                if(stopped.get())return
                val surface=pspSurface.get()?.takeIf{it.isValid}?:throw IOException("GPU surface unavailable")
                val result=if(gc)PocketEngine.nativeOpenGameCube(directory.absolutePath,stagedRom!!.absolutePath,saveDirectory.absolutePath,surface,
                        prefs.getInt("gc_resolution",1),prefs.getBoolean("gc_fast_memory",true))
                    else if(sat)run{PocketEngine.nativeSetSaturnInterpreter(prefs.getBoolean("sat_interpreter",false));PocketEngine.nativeOpenSaturn(directory.absolutePath,stagedRom!!.absolutePath,saveDirectory.absolutePath,surface)}
                    else if(dc)PocketEngine.nativeOpenFlycast(directory.absolutePath,stagedRom!!.absolutePath,saveDirectory.absolutePath,surface)
                    else if(n64)PocketEngine.nativeOpenN64(directory.absolutePath,rom,saveDirectory.absolutePath,surface,prefs.getInt("n64_resolution",1),
                        (if(prefs.getBoolean("n64_accurate_blending",false))1 else 0) or (if(prefs.getBoolean("n64_native_2d",false))2 else 0)
                            or (if(prefs.getBoolean("n64_smooth_joins",false))4 else 0) or (if(prefs.getBoolean("n64_sync_color",false))8 else 0))
                    else PocketEngine.nativeOpenPsp(directory.absolutePath,stagedRom!!.absolutePath,saveDirectory.absolutePath,surface,pspResolution ?: 1)
                nativeStarted=result.isBlank()
                result
            }else{
                nativeStarted=true
                if(nds){
                    PocketEngine.nativeSetNdsLayout(NdsScreens.nativeValue(ndsView()))
                    // The cartridge is mapped straight from storage; the descriptor only needs to outlive the open.
                    (contentResolver.openFileDescriptor(uri,"r")?:throw IOException("Cannot read the game file")).use{file->
                        PocketEngine.nativeSetRomDescriptor(file.fd)
                        try{PocketEngine.nativeOpen(directory.absolutePath,rom,spec.id,"",saveDirectory.absolutePath)}
                        finally{PocketEngine.nativeSetRomDescriptor(-1)}
                    }
                }else PocketEngine.nativeOpen(directory.absolutePath,rom,spec.id,stagedRom?.absolutePath.orEmpty(),saveDirectory.absolutePath)
            }
            if(err.isNotBlank())throw IOException(if(spec==CoreSpec.BSNES&&err=="Core rejected ROM")
                "SNES game could not load. If its cartridge has a special chip, import the firmware in Settings > BIOS > SNES" else err)
            coreOpened=true
            LaunchTrail.note(this,"Emulator opened")
            TesterDiagnostics.recorder.opened(storageMode,pspResolution)
            if(hw){
                // The existing native API reports the attached hardware context, also for PSP.
                TesterDiagnostics.recorder.gpu(PocketEngine.nativeGpuTestDevice(),when{sat->"Saturn native OpenGL ES";gc->"GameCube native OpenGL ES";dc->"Dreamcast native OpenGL ES";n64->"Nintendo 64 native OpenGL ES";else->"PSP native OpenGL ES"})
                PocketEngine.nativeHardwareOptions(video.scaleMode,video.smooth,video.effect,video.intensity)
            }
            if(psx){
                PocketEngine.nativeSetPsxController(psxDualshock.get())
                discInfo=PocketEngine.nativeDiskInfo()
            }
            val legacyBatteryRoot=File(filesDir,"libretro/saves")
            val batteryRoot=CoreRegistry.batteryNamespace(spec)?.let{File(legacyBatteryRoot,it)} ?: legacyBatteryRoot
            val stateRoot=File(filesDir,"libretro/states")
            if(!hw||n64){
                save=(if(psx||n64||nds)BatteryStore(batteryRoot,discHash) else BatteryStore(batteryRoot,rom)).also{it.restore()}
            }
            stateStore=if(psx||hw||nds)StateStore(stateRoot,discHash,spec) else StateStore(stateRoot,rom,spec)
            // Resume is explicit. Never silently start a fresh game if the requested state is invalid.
            val resumeSlot=intent.getIntExtra("resumeSlot",0)
            if(resumeSlot!=0){
                val store=stateStore?:throw IOException("Resume not available for this core")
                if(stopped.get())return
                if(!com.example.pocketlauncher.quick.ResumeIndex.validSlot(resumeSlot)||!store.matchesContent(intent.getStringExtra("gameSha").orEmpty()))
                    throw IOException("Cannot resume: ROM changed. Rescan your library.")
                try{
                    if(psp){
                        runOnUiThread{if(!isDestroyed)loadingView.text="Restoring PSP saved game…\nB Cancel"}
                        val until=System.nanoTime()+60_000_000_000L
                        // The GPU may present a boot/loading frame before PSP_InitUpdate
                        // completes. Wait for the core's explicit state-ready signal.
                        while(!PocketEngine.nativePspStateReady()){
                            if(stopped.get())return
                            if(System.nanoTime()>=until)throw IOException("PPSSPP boot timed out")
                            if(PocketEngine.nativeStep(0,0,0,0,0)==null)throw IOException(PocketEngine.nativeHardwareFailure())
                            PocketEngine.nativeAudio()
                        }
                        if(stopped.get())return
                    }
                    if(gc){
                        // Dolphin boots on its own thread; states only apply once the game is drawing.
                        runOnUiThread{if(!isDestroyed)loadingView.text="Restoring GameCube saved game…\nB Cancel"}
                        val until=System.nanoTime()+90_000_000_000L
                        while(PocketEngine.nativeHardwareFrames()<30){
                            if(stopped.get())return
                            if(System.nanoTime()>=until)throw IOException("Dolphin boot timed out")
                            if(PocketEngine.nativeStep(0,0,0,0,0)==null)throw IOException(PocketEngine.nativeHardwareFailure())
                            PocketEngine.nativeAudio()
                        }
                        if(stopped.get())return
                    }
                    if(sat){
                        // Saturn states only apply once the game is drawing.
                        val until=System.nanoTime()+60_000_000_000L
                        while(PocketEngine.nativeHardwareFrames()<30){
                            if(stopped.get())return
                            if(System.nanoTime()>=until)throw IOException("Saturn boot timed out")
                            if(PocketEngine.nativeStep(0,0,0,0,0)==null)throw IOException(PocketEngine.nativeHardwareFailure())
                            PocketEngine.nativeAudio()
                        }
                        if(stopped.get())return
                    }
                    if(nds){
                        // A DS state only applies to a console that has started running.
                        repeat(30){PocketEngine.nativeStep(0,0,0,0,0);PocketEngine.nativeAudio()}
                        if(stopped.get())return
                    }
                    store.load(resumeSlot)
                    PocketEngine.nativeAudio()
                }catch(e:Exception){
                    throw IOException("Cannot resume saved game: "+(e.message?:"State rejected")+". Launch normally from Retro to start the game without resuming.",e)
                }
                if(psx)discInfo=PocketEngine.nativeDiskInfo()
            }
            if(!hw)runOnUiThread{if(!isDestroyed)loadingView.visibility=View.GONE}
            val core=PocketEngine.nativeCoreName()
            val timing=PocketEngine.nativeTiming()
            if(spec!=CoreSpec.MGBA&&!hw){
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
            }catch(e:Exception){audioError=e.message?:"AudioTrack unavailable";TesterDiagnostics.recorder.event(DiagnosticEvent.AUDIO_UNAVAILABLE);track?.release();track=null}
            val period=(1_000_000_000.0/fps).toLong()
            var deadline=System.nanoTime()
            var pending=ShortArray(0);var pendingOffset=0;var primed=0
            var audioPlaying=false
            var lastAspectCheck=0L;var shownAspect=0f;var layoutHeld=false;var swapHeld=false
            var lastSave=System.nanoTime()
            val meter=PerformanceMeter(fps)
            meter.reset(lastSave,frames,presentedCount())
            var measuredEpoch=overlayEpoch
            var previousFast=false
            var historyPaused=false
            var pspFirstFrame=false
            var pspLastScale=video.scaleMode
            var pspLastSmooth=video.smooth
            var lastEffect=video.effect
            var lastIntensity=video.intensity
            val pspBootDeadline=System.nanoTime()+60_000_000_000L
            while(!stopped.get()){
                command.getAndSet(null)?.let{(action,index)->
                    val message=try{
                        when(action){
                            "controller"->{
                                if(!PocketEngine.nativeSetPsxController(index==1))throw IOException("Controller change unavailable")
                                psxDualshock.set(index==1);prefs.edit().putBoolean("psx_dualshock",index==1).apply()
                                if(index==1)"DualShock enabled" else "Digital pad enabled"
                            }
                            "disc"->{
                                save?.flush()
                                if(!PocketEngine.nativeSwitchDisk(index))throw IOException("Disc switch failed")
                                discInfo=PocketEngine.nativeDiskInfo()
                                "Disc ${index+1} inserted"
                            }
                            else->{
                                val store=stateStore?:throw IOException("State store unavailable")
                                when(action){"save"->store.save(index);"load"->store.load(index);"delete"->store.delete(index)}
                                if(action=="load"){
                                    pending=ShortArray(0);pendingOffset=0;primed=0
                                    if(audioPlaying){track?.pause();track?.flush();audioPlaying=false}
                                    if(psx)discInfo=PocketEngine.nativeDiskInfo()
                                }
                                "Slot $index • "+when(action){"save"->"Saved";"load"->"Loaded";else->"Deleted"}
                            }
                        }
                    }catch(e:Exception){TesterDiagnostics.recorder.event(DiagnosticEvent.STATE_OPERATION_FAILED);e.message?:"State operation failed"}
                    runOnUiThread{stateBusy=false;if(isMenuOpen()){if(page=="delete")page="states";rebuildMenu();menuNote.text=message} else if(!isFinishing&&!isDestroyed)Toast.makeText(this,message,Toast.LENGTH_SHORT).show()}
                }
                if(paused.get()){
                    playClock.pause()
                    if(!historyPaused){checkpoint(System.nanoTime(),force=true);historyPaused=true}
                    if(audioPlaying){track?.pause();track?.flush();audioPlaying=false}
                    pending=ShortArray(0);pendingOffset=0;primed=0
                    deadline=System.nanoTime()
                    meter.reset(deadline,frames,presentedCount())
                    LockSupport.parkNanos(15_000_000);continue
                }
                historyPaused=false
                val fast=fastForward.get()
                val epoch=overlayEpoch
                if(epoch!=measuredEpoch){
                    meter.reset(System.nanoTime(),frames,presentedCount())
                    peak=0;measuredEpoch=epoch
                }
                if(fast!=previousFast){
                    if(hw)PocketEngine.nativeHardwareFast(fast)
                    if(audioPlaying){track?.pause();track?.flush();audioPlaying=false}
                    pending=ShortArray(0);pendingOffset=0;primed=0;deadline=System.nanoTime();previousFast=fast
                    meter.reset(deadline,frames,presentedCount());peak=0
                }
                val mapping=controllerMapping.get()
                val physicalTriggers=triggers.get()
                val suppressed=suppressMask
                val physicalMask=(input.mask() or SystemButtonMapping.triggerMask(physicalTriggers[0],physicalTriggers[1])) and suppressed.inv()
                val mask=mapping.apply(physicalMask)
                val axes=analog.get()
                if(hw&&(pspLastScale!=video.scaleMode||pspLastSmooth!=video.smooth||lastEffect!=video.effect||lastIntensity!=video.intensity)){
                    pspLastScale=video.scaleMode;pspLastSmooth=video.smooth
                    lastEffect=video.effect;lastIntensity=video.intensity
                    PocketEngine.nativeHardwareOptions(pspLastScale,pspLastSmooth,lastEffect,lastIntensity)
                }
                if(dc||gc){val t=mapping.triggerValues(physicalTriggers[0],physicalTriggers[1],suppressed);PocketEngine.nativeSetFlycastTriggers(t[0],t[1])}
                // Handhelds without sticks: the D-pad can drive the GameCube Control Stick.
                // DS: one button changes the layout, another swaps the screens, once per press.
                if(nds){
                    val layoutNow=mask and (1 shl NdsScreens.LAYOUT_TARGET)!=0
                    val swapNow=mask and (1 shl NdsScreens.SWAP_TARGET)!=0
                    val changeLayout=layoutNow&&!layoutHeld;val swapScreens=swapNow&&!swapHeld
                    if(changeLayout||swapScreens){
                        var view=ndsView()
                        if(changeLayout)view=NdsScreens.nextLayout(view)
                        if(swapScreens)view=NdsScreens.swap(view)
                        setNdsView(view);lastAspectCheck=0L
                        val message=if(changeLayout)NdsScreens.layoutLabel(view.layout) else NdsScreens.screenLabel(view)
                        runOnUiThread{if(!isDestroyed){
                            layoutToast?.cancel()
                            layoutToast=Toast.makeText(this,message,Toast.LENGTH_SHORT).also{it.show()}
                        }}
                    }
                    layoutHeld=layoutNow;swapHeld=swapNow
                }
                var buttons=if(nds)mask and NdsScreens.CORE_BUTTONS else mask;var leftX=axes[0];var leftY=axes[1]
                if(gc&&prefs.getBoolean("gc_dpad_stick",true)&&leftX==0&&leftY==0&&buttons and 0xF0!=0){
                    leftX=if(buttons and 0x40!=0)-32767 else if(buttons and 0x80!=0)32767 else 0
                    leftY=if(buttons and 0x10!=0)-32767 else if(buttons and 0x20!=0)32767 else 0
                    buttons=buttons and 0xF0.inv()
                }
                val frame=PocketEngine.nativeStep(buttons,leftX,leftY,axes[2],axes[3])
                if(frame==null){
                    if(hw&&!stopped.get())throw IOException(PocketEngine.nativeHardwareFailure())
                    break
                }
                frames++
                if(hw&&!pspFirstFrame){
                    if(presentedCount()>0&&(!psp||PocketEngine.nativePspStateReady())){
                        pspFirstFrame=true
                        runOnUiThread{if(!isDestroyed)loadingView.visibility=View.GONE}
                    }else if(System.nanoTime()>pspBootDeadline)throw IOException("$platform did not present a frame")
                }
                if(playStarted==0L&&(!hw||pspFirstFrame))playStarted=System.currentTimeMillis()
                val historyNow=System.nanoTime()
                if(!paused.get()&&!stopped.get()&&(!hw||pspFirstFrame))playClock.frame(historyNow) else playClock.pause()
                checkpoint(historyNow)
                if(!hw&&frame.size>2)video.offer(frame)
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
                        else if(n<0){if(audioError.isBlank())TesterDiagnostics.recorder.event(DiagnosticEvent.AUDIO_WRITE_FAILED);audioError="write error $n";dropped+=(pending.size-pendingOffset)/2;pendingOffset=pending.size}
                    }
                    if(!audioPlaying&&primed>=minOf(rate/25,t.bufferSizeInFrames/2)&&primed>0){t.play();audioPlaying=true}
                }
                val now=System.nanoTime()
                // WonderSwan games can turn the picture, and DS layouts change its shape.
                if((spec==CoreSpec.BEETLE_WSWAN||nds)&&now-lastAspectCheck>=250_000_000L){
                    lastAspectCheck=now
                    val turned=PocketEngine.nativeAspect()
                    if(turned!=shownAspect){shownAspect=turned;runOnUiThread{if(!isDestroyed)video.setCoreAspect(turned)}}
                }
                if(now-lastSave>=10_000_000_000L){
                    try{save?.flush()}catch(e:Exception){TesterDiagnostics.recorder.event(DiagnosticEvent.BATTERY_SAVE_FAILED);Log.e("PocketLibretro","Save failed",e)}
                    lastSave=now
                }
                meter.sample(now,frames,presentedCount())?.let{sample->
                    val stats=PocketEngine.nativeStats()
                    val report="$core | %.1f FPS".format(sample.coreFps)+" | "+(if(hw)hardwareRenderer().label else video.backendLabel)+" | %.1f rendered/s".format(sample.presentedFps)+" | View ${video.viewportLabel()}"+(if(hw)"" else " | Source ${video.sourceLabel()}")+" | PCM ${stats[2]} peak $peak | written $written head ${track?.playbackHeadPosition?:0} | drop $dropped | pad 0x"+mask.toString(16)+" | active ${stats[5]} | "+(audioError.ifBlank{"audio OK"})
                    Log.i("PocketLibretro",report)
                    TesterDiagnostics.recorder.measure(
                        if(hw)hardwareRenderer() else DiagnosticRenderer.fromLabel(video.backendLabel),
                        video.scaleMode,if(hw)null else VideoEffects.labels.getOrNull(video.effect),
                        if(hw)null else video.intensity,video.smooth,video.viewportLabel(),
                        if(hw)null else video.sourceLabel(),sample,fast,dropped,audioError.isBlank())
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
            gracefulStop=stopped.get()
        }catch(e:Exception){if(!stopped.get()){
            failure=e.message?:"Runtime error"
            TesterDiagnostics.recorder.event(if(coreOpened)DiagnosticEvent.RUNTIME_FAILED else DiagnosticEvent.BOOT_FAILED)
        }}
        catch(e:UnsatisfiedLinkError){failure="Native bridge unavailable";TesterDiagnostics.recorder.event(DiagnosticEvent.NATIVE_BRIDGE_UNAVAILABLE)}
        finally{
            checkpoint(System.nanoTime(),force=true)
            // Save only after real gameplay and a graceful stop. Never replace a good
            // resume file on cancellation, a rejected resume, or a runtime failure.
            if(frames>0&&gracefulStop&&failure==null&&
                platform!="DC"&&platform!="SAT"&& // Automatic resume awaits manual state testing.
                // Hardware cores serialize through their GPU context, so only save on a confirmed exit.
                ((platform!="PSP"&&platform!="N64"&&platform!="GC")||(explicitExit.get()&&playStarted>0L&&pspSurface.get()?.isValid==true&&
                    (platform!="PSP"||PocketEngine.nativePspStateReady())))){
                // Keep the cartridge save safe before asking the N64 core to serialize.
                if(platform=="N64")try{save?.flush()}catch(e:Exception){Log.e("PocketLibretro","Save before resume state failed",e)}
                try{stateStore?.save(com.example.pocketlauncher.quick.ResumeIndex.AUTO_SLOT)}
                catch(e:Exception){
                    TesterDiagnostics.recorder.event(DiagnosticEvent.AUTO_STATE_FAILED)
                    Log.w("PocketLibretro","Automatic resume save failed",e)
                    if(platform=="PSP"||platform=="N64"||platform=="GC")runOnUiThread{if(!isDestroyed)Toast.makeText(this,"Automatic resume not saved: "+(e.message?:"State unavailable"),Toast.LENGTH_LONG).show()}
                }
            }
            if(frames>0)try{save?.flush()}catch(e:Exception){TesterDiagnostics.recorder.event(DiagnosticEvent.BATTERY_SAVE_FAILED);Log.e("PocketLibretro","Final save failed",e);failure="Battery save failed: "+(e.message?:"storage error")}
            val unexpectedEnd=!gracefulStop&&!stopped.get()&&failure==null
            LaunchTrail.note(this,"Game ended after "+frames+" frames"+(failure?.let{": "+it}?:""))
            if(unexpectedEnd)TesterDiagnostics.recorder.event(DiagnosticEvent.RUNTIME_FAILED)
            TesterDiagnostics.recorder.end(failure!=null||unexpectedEnd,frames>0)
            try{track?.stop()}catch(_:Exception){}
            try{track?.release()}catch(_:Exception){}
            manager.abandonAudioFocusRequest(focus)
            try{if(nativeStarted)PocketEngine.nativeClose()}finally{
                if(directSession!=null){try{PocketEngine.nativeSetDiscFiles(emptyArray(),IntArray(0))}finally{directSession?.close()}}
                stagedRom?.delete();stagedDirectory?.deleteRecursively();session.set(false)
            }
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
        if(loadingView.visibility==View.VISIBLE){
            if(down&&(code==KeyEvent.KEYCODE_BUTTON_B||code==KeyEvent.KEYCODE_BACK))stopped.set(true)
            return true
        }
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
            if(!wasOpen){
                val dual=(platform=="PS1"&&psxDualshock.get())||hardwarePlatform
                input.axes(event.deviceId,hat,if(dual)0 else stick)
                if(dual){
                    val device=event.device
                    val rightX=if(device?.getMotionRange(MotionEvent.AXIS_Z,event.source)!=null)MotionEvent.AXIS_Z else MotionEvent.AXIS_RX
                    val rightY=if(device?.getMotionRange(MotionEvent.AXIS_RZ,event.source)!=null)MotionEvent.AXIS_RZ else MotionEvent.AXIS_RY
                    analog.set(intArrayOf(RetroInput.analog(event.getAxisValue(MotionEvent.AXIS_X)),
                        RetroInput.analog(event.getAxisValue(MotionEvent.AXIS_Y)),RetroInput.analog(event.getAxisValue(rightX)),RetroInput.analog(event.getAxisValue(rightY))))
                }else analog.set(IntArray(4))
                // Some handhelds emit trigger axes only; others also send button key events.
                fun trigger(primary:Int,alternate:Int):Int = (maxOf(event.getAxisValue(primary),event.getAxisValue(alternate)).coerceIn(0f,1f)*32767).toInt()
                triggers.set(intArrayOf(trigger(MotionEvent.AXIS_LTRIGGER,MotionEvent.AXIS_BRAKE),trigger(MotionEvent.AXIS_RTRIGGER,MotionEvent.AXIS_GAS)))
            }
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
    override fun onWindowFocusChanged(hasFocus:Boolean){super.onWindowFocusChanged(hasFocus);if(!hasFocus){clearInput();resetHotkeys()}else{immersive();video.requestFocus()}}
    override fun onPause(){backgrounded=true;stopped.set(true);clearInput();resetHotkeys();super.onPause()}
    override fun onResume(){super.onResume();if(backgrounded&&!running)finish()}
    override fun onDestroy(){stopped.set(true);resetHotkeys();if(::video.isInitialized)video.close();super.onDestroy()}
}

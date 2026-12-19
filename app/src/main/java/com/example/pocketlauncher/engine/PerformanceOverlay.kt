package com.example.pocketlauncher.engine

import java.util.Locale

data class PerformanceSample(val coreFps:Double,val presentedFps:Double,val speedPercent:Double)

/** Frame rates measured over active gameplay time against the core's reported native speed. */
class PerformanceMeter(private val targetFps:Double){
    init{require(targetFps.isFinite()&&targetFps>0)}
    private var started=false
    private var startNs=0L
    private var startFrames=0L
    private var startPresented=0L
    fun reset(nowNs:Long,frames:Long,presented:Long){
        started=true
        startNs=nowNs;startFrames=frames;startPresented=presented
    }
    fun sample(nowNs:Long,frames:Long,presented:Long):PerformanceSample?{
        if(!started||nowNs<startNs||frames<startFrames||presented<startPresented){
            reset(nowNs,frames,presented);return null
        }
        val elapsed=nowNs-startNs
        if(elapsed<1_000_000_000L)return null
        val core=(frames-startFrames)*1e9/elapsed
        val display=(presented-startPresented)*1e9/elapsed
        val result=PerformanceSample(core,display,core/targetFps*100.0)
        reset(nowNs,frames,presented)
        return result
    }
}

/** Independent opt-in counters. No fake speed from the fast-forward toggle. */
data class OverlayOptions(
    val fps:Boolean=false,
    val speed:Boolean=false,
    val presented:Boolean=false,
    val diagnostics:Boolean=false
){
    val enabled:Boolean get()=fps||speed||presented||diagnostics
    val count:Int get()=listOf(fps,speed,presented,diagnostics).count{it}
    fun text(sample:PerformanceSample?,report:String):String{
        val fields=mutableListOf<String>()
        if(fps)fields.add(if(sample==null)"FPS —" else String.format(Locale.ROOT,"%.1f FPS",sample.coreFps))
        if(speed)fields.add(if(sample==null)"Speed —" else String.format(Locale.ROOT,"%.0f%% speed",sample.speedPercent))
        if(presented)fields.add(if(sample==null)"Rendered —" else String.format(Locale.ROOT,"%.1f rendered/s",sample.presentedFps))
        val lines=mutableListOf<String>()
        if(fields.isNotEmpty())lines.add(fields.joinToString("  •  "))
        if(diagnostics)lines.add(report.ifBlank{"Collecting diagnostics…"})
        return lines.joinToString("\n")
    }
}

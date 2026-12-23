package com.example.pocketlauncher.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SurfaceTexture
import android.view.TextureView
import android.view.View
import android.widget.FrameLayout
import android.util.Log
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/** Latest-frame mailbox shared by the GPU renderer and Canvas fallback.
 *  Options and backend selection are changed on the UI thread.
 */
internal class GameVideoView(context:Context):FrameLayout(context){
    private val latest=AtomicReference<IntArray?>(null)
    private val options=AtomicReference(VideoOptions())
    private val presented=AtomicLong(0)
    private val canvasView=CanvasVideoView(context,latest,options,presented)
    @Volatile private var worker:GpuVideoRenderer?=null
    private var textureView:TextureView?=null
    @Volatile private var canvasActive=true
    @Volatile var backendLabel="Canvas"
        private set
    var onBackendChanged:(()->Unit)?=null
    var gpuRequested=true
        private set
    private var closed=false
    private var generation=0
    fun setCoreAspect(aspect:Float){options.set(options.get().copy(aspect=aspect));redraw()}
    var scaleMode:Int
        get()=options.get().scale
        set(value){options.set(options.get().copy(scale=value.coerceIn(0,3)));redraw()}
    var effect:Int
        get()=options.get().effect
        set(value){options.set(options.get().copy(effect=value.coerceIn(0,VideoEffects.labels.lastIndex)));redraw()}
    var smooth:Boolean
        get()=options.get().smooth
        set(value){options.set(options.get().copy(smooth=value));redraw()}
    var intensity:Int
        get()=options.get().intensity
        set(value){options.set(options.get().copy(intensity=value.coerceIn(0,100)));redraw()}
    init{
        setBackgroundColor(Color.BLACK)
        addView(canvasView,LayoutParams(-1,-1))
    }
    @Volatile private var viewportSize=0 to 0
    override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){
        super.onSizeChanged(w,h,oldw,oldh)
        viewportSize=w to h
    }
    fun viewportLabel():String{val (w,h)=viewportSize;return "${w}×${h}"}
    fun sourceLabel():String=latest.get()?.let{"${it[0]}×${it[1]}"}?:"Waiting"
    fun framesPresented()=presented.get()
    /** Libretro pointer coordinates for a view position; positions outside the picture clamp to its edge. */
    fun pointerAt(x:Float,y:Float):Pair<Int,Int>?{
        val frame=latest.get()?:return null
        if(width<=0||height<=0)return null
        val settings=options.get()
        val dest=VideoGeometry.size(width,height,frame[0],frame[1],settings.scale,settings.aspect)
        if(dest.width<=0f||dest.height<=0f)return null
        fun axis(value:Float,view:Int,size:Float)=(((value-(view-size)/2f)/size).coerceIn(0f,1f)*65534f-32767f).toInt()
        return axis(x,width,dest.width) to axis(y,height,dest.height)
    }
    fun offer(frame:IntArray){
        if(!VideoGeometry.validFrame(frame))return
        latest.set(frame)
        worker?.signal()
        if(canvasActive)canvasView.postInvalidateOnAnimation()
    }
    private fun redraw(){worker?.signal();if(canvasActive)canvasView.postInvalidateOnAnimation()}
    fun selectGpu(enable:Boolean){
        if(closed)return
        gpuRequested=enable
        generation++
        val token=generation
        removeTexture()
        canvasActive=true;canvasView.visibility=View.VISIBLE
        if(!enable){backendLabel="Canvas";redraw();onBackendChanged?.invoke();return}
        if(!isHardwareAccelerated&&isAttachedToWindow){
            fallback(token,"Hardware acceleration unavailable")
            return
        }
        backendLabel="OpenGL ES (starting)"
        val view=TextureView(context).apply{isOpaque=true;isFocusable=false;isClickable=false}
        textureView=view
        view.surfaceTextureListener=object:TextureView.SurfaceTextureListener{
            private var renderer:GpuVideoRenderer?=null
            override fun onSurfaceTextureAvailable(surface:SurfaceTexture,width:Int,height:Int){
                if(token!=generation||closed)return
                val thread=GpuVideoRenderer(surface,width,height,latest,options,presented,
                    ready={post{
                        if(token==generation&&!closed){
                            canvasActive=false;canvasView.visibility=View.GONE
                            backendLabel="OpenGL ES";onBackendChanged?.invoke()
                        }
                    }},
                    failed={reason->post{fallback(token,reason)}})
                renderer=thread;worker=thread;thread.start()
            }
            override fun onSurfaceTextureSizeChanged(surface:SurfaceTexture,width:Int,height:Int){renderer?.resize(width,height)}
            override fun onSurfaceTextureDestroyed(surface:SurfaceTexture):Boolean{
                val thread=renderer?:return true
                if(worker===thread)worker=null
                renderer=null;thread.stopAndRelease()
                return false
            }
            override fun onSurfaceTextureUpdated(surface:SurfaceTexture){}
        }
        addView(view,LayoutParams(-1,-1))
        onBackendChanged?.invoke()
        // If initialization or first swap never finishes, keep the game usable.
        fun watchdog(){
            if(closed||token!=generation||backendLabel!="OpenGL ES (starting)")return
            if(latest.get()!=null)fallback(token,"GPU did not present a frame") else postDelayed({watchdog()},3000)
        }
        postDelayed({watchdog()},5000)
    }
    private fun removeTexture(){
        val old=textureView
        textureView=null
        if(old!=null)removeView(old)
        // The SurfaceTexture listener retains the old thread until teardown.
        worker=null
    }
    private fun fallback(token:Int,reason:String){
        if(closed||token!=generation)return
        Log.w("PocketVideo","Canvas fallback: "+reason)
        generation++;gpuRequested=false
        removeTexture()
        canvasActive=true;canvasView.visibility=View.VISIBLE
        backendLabel="Canvas (fallback)"
        redraw();onBackendChanged?.invoke()
    }
    fun close(){
        if(closed)return
        closed=true;generation++
        removeTexture();latest.set(null);canvasActive=false
    }
}

/** Same scale modes and simplified versions of effects, without an EGL context. */
private class CanvasVideoView(
    context:Context,
    private val latest:AtomicReference<IntArray?>,
    private val options:AtomicReference<VideoOptions>,
    private val presented:AtomicLong
):View(context){
    private var previous:IntArray?=null
    private var bitmap:Bitmap?=null
    private val paint=Paint()
    private val lines=Paint()
    private var lastEffect=-1
    private var lastIntensity=-1
    private var matrixFilter:ColorMatrixColorFilter?=null
    private fun filter(effect:Int,intensity:Int):ColorMatrixColorFilter?{
        if(lastEffect==effect&&lastIntensity==intensity)return matrixFilter
        lastEffect=effect;lastIntensity=intensity
        val matrix=when(effect){
            3->floatArrayOf(.18f,.35f,.07f,0f,15f,.19f,.38f,.07f,0f,40f,.08f,.16f,.03f,0f,25f,0f,0f,0f,1f,0f)
            4->floatArrayOf(.74f,.12f,.075f,0f,6f,.11f,.75f,.075f,0f,6f,.094f,.197f,.65f,0f,6f,0f,0f,0f,1f,0f)
            else->null
        }
        matrixFilter=matrix?.let{
            val amount=intensity/100f
            val identity=floatArrayOf(1f,0f,0f,0f,0f,0f,1f,0f,0f,0f,0f,0f,1f,0f,0f,0f,0f,0f,1f,0f)
            ColorMatrixColorFilter(ColorMatrix(FloatArray(20){i->identity[i]+(it[i]-identity[i])*amount}))
        }
        return matrixFilter
    }
    override fun onDraw(canvas:Canvas){
        super.onDraw(canvas);canvas.drawColor(Color.BLACK)
        val frame=latest.get()
        val fresh=frame!=null&&frame!==previous&&VideoGeometry.validFrame(frame)
        if(fresh&&frame!=null){
            val w=frame[0];val h=frame[1]
            var b=bitmap
            if(b==null||b.width!=w||b.height!=h){b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);bitmap=b}
            b.setPixels(frame,2,w,0,0,w,h);previous=frame
        }
        val b=bitmap?:return
        if(width<=0||height<=0)return
        val settings=options.get()
        val dest=VideoGeometry.size(width,height,b.width,b.height,settings.scale,settings.aspect)
        val rect=RectF((width-dest.width)/2,(height-dest.height)/2,(width+dest.width)/2,(height+dest.height)/2)
        paint.isFilterBitmap=settings.smooth
        paint.colorFilter=filter(settings.effect,settings.intensity)
        canvas.drawBitmap(b,null,rect,paint)
        val strength=settings.intensity/100f
        if(strength>0f&&settings.effect in listOf(1,2,5,6)){
            canvas.save();canvas.clipRect(rect)
            val dy=rect.height()/b.height;val dx=rect.width()/b.width
            lines.color=Color.argb((65*strength).toInt(),0,0,0)
            if(dy>=2f)for(y in 0 until b.height){
                val bottom=rect.top+(y+1)*dy
                canvas.drawRect(rect.left,bottom-dy*.22f,rect.right,bottom,lines)
            }
            if(settings.effect==1&&dx>=2f)for(x in 0 until b.width){
                val right=rect.left+(x+1)*dx
                canvas.drawRect(right-dx*.16f,rect.top,right,rect.bottom,lines)
            }
            if(settings.effect==5&&dx>=3f)for(x in 0 until b.width){
                val left=rect.left+x*dx
                for(channel in 0..2){
                    lines.color=Color.argb((30*strength).toInt(),if(channel==0)255 else 0,if(channel==1)255 else 0,if(channel==2)255 else 0)
                    canvas.drawRect(left+channel*dx/3,rect.top,left+(channel+1)*dx/3,rect.bottom,lines)
                }
            }
            canvas.restore()
        }
        if(fresh)presented.incrementAndGet()
    }
}

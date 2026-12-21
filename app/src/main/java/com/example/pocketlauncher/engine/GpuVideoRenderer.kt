package com.example.pocketlauncher.engine

import android.graphics.SurfaceTexture
import android.opengl.EGL14.*
import android.opengl.EGLConfig
import android.opengl.GLES20.*
import android.view.Surface
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.atomic.AtomicLong

/** Owns all EGL/GL objects on one thread. SurfaceTexture is released only after EGL teardown. */
internal class GpuVideoRenderer(
    private val texture:SurfaceTexture,
    width:Int,height:Int,
    private val latest:AtomicReference<IntArray?>,
    private val options:AtomicReference<VideoOptions>,
    private val presented:AtomicLong,
    private val ready:()->Unit,
    private val failed:(String)->Unit
):Thread("PocketVideoGL"){
    private val lock=java.lang.Object()
    private var size=width to height
    private var dirty=true
    private var stopping=false
    private var finished=false
    private var releaseTexture=false
    fun signal(){synchronized(lock){dirty=true;lock.notifyAll()}}
    fun resize(w:Int,h:Int){synchronized(lock){size=w to h;dirty=true;lock.notifyAll()}}
    fun stopAndRelease(){
        synchronized(lock){
            if(releaseTexture)return
            releaseTexture=true;stopping=true
            if(finished)texture.release()
            lock.notifyAll()
        }
    }
    private fun checkEgl(ok:Boolean,stage:String){if(!ok)throw IllegalStateException(stage+" EGL 0x"+eglGetError().toString(16))}
    private fun checkGl(stage:String){val error=glGetError();if(error!=GL_NO_ERROR)throw IllegalStateException(stage+" GL 0x"+error.toString(16))}
    override fun run(){
        var display=EGL_NO_DISPLAY
        var context=EGL_NO_CONTEXT
        var surface=EGL_NO_SURFACE
        var window:Surface?=null
        var program=0
        var tex=0
        var vertexBuffer=0
        try{
            display=eglGetDisplay(EGL_DEFAULT_DISPLAY)
            checkEgl(display!=EGL_NO_DISPLAY,"display")
            checkEgl(eglInitialize(display,IntArray(2),0,IntArray(2),0),"initialize")
            checkEgl(eglBindAPI(EGL_OPENGL_ES_API),"bind API")
            val configs=arrayOfNulls<EGLConfig>(1);val count=IntArray(1)
            val attrs=intArrayOf(EGL_SURFACE_TYPE,EGL_WINDOW_BIT,EGL_RENDERABLE_TYPE,EGL_OPENGL_ES2_BIT,
                EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,EGL_ALPHA_SIZE,8,EGL_NONE)
            checkEgl(eglChooseConfig(display,attrs,0,configs,0,1,count,0)&&count[0]>0,"config")
            val config=configs[0]?:throw IllegalStateException("No EGL config")
            context=eglCreateContext(display,config,EGL_NO_CONTEXT,intArrayOf(EGL_CONTEXT_CLIENT_VERSION,2,EGL_NONE),0)
            checkEgl(context!=EGL_NO_CONTEXT,"context")
            window=Surface(texture)
            surface=eglCreateWindowSurface(display,config,window,intArrayOf(EGL_NONE),0)
            checkEgl(surface!=EGL_NO_SURFACE,"surface")
            checkEgl(eglMakeCurrent(display,surface,surface,context),"make current")
            // A driver may choose a different interval; the core still owns game timing.
            eglSwapInterval(display,1)
            val gpuIdentity=glGetString(GL_RENDERER)+" / "+glGetString(GL_VERSION)
            Log.i("PocketVideo","GPU "+gpuIdentity)
            TesterDiagnostics.recorder.gpu(gpuIdentity,"Gameplay OpenGL ES display")
            program=createProgram()
            val ids=IntArray(1);glGenTextures(1,ids,0);tex=ids[0]
            glUseProgram(program)
            glActiveTexture(GL_TEXTURE0);glBindTexture(GL_TEXTURE_2D,tex)
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE)
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE)
            glUniform1i(glGetUniformLocation(program,"uTexture"),0)
            val position=glGetAttribLocation(program,"aPosition")
            val uv=glGetAttribLocation(program,"aUv")
            val scale=glGetUniformLocation(program,"uScale")
            val source=glGetUniformLocation(program,"uSource")
            val target=glGetUniformLocation(program,"uTarget")
            val effect=glGetUniformLocation(program,"uEffect")
            val intensity=glGetUniformLocation(program,"uIntensity")
            val quad=ByteBuffer.allocateDirect(16*4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            quad.put(floatArrayOf(-1f,-1f,0f,1f, 1f,-1f,1f,1f, -1f,1f,0f,0f, 1f,1f,1f,0f)).position(0)
            // Keep vertices in GL-owned storage. A JNI client-address pointer into the
            // temporary direct FloatBuffer can outlive the Java buffer under ART/GC,
            // especially when larger console frames create more allocation pressure.
            glGenBuffers(1,ids,0);vertexBuffer=ids[0]
            check(vertexBuffer!=0){"Unable to allocate vertex buffer"}
            glBindBuffer(GL_ARRAY_BUFFER,vertexBuffer)
            glBufferData(GL_ARRAY_BUFFER,16*4,quad,GL_STATIC_DRAW)
            glEnableVertexAttribArray(position);glVertexAttribPointer(position,2,GL_FLOAT,false,16,0)
            glEnableVertexAttribArray(uv);glVertexAttribPointer(uv,2,GL_FLOAT,false,16,2*4)
            glBindBuffer(GL_ARRAY_BUFFER,0)
            glDisable(GL_DEPTH_TEST);glDisable(GL_BLEND);glPixelStorei(GL_UNPACK_ALIGNMENT,4)
            checkGl("setup")
            var buffer=ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder())
            var fw=0;var fh=0
            var previous:IntArray?=null
            var first=true
            var lastSize=0 to 0
            while(true){
                val dimensions=synchronized(lock){
                    while(!dirty&&!stopping)lock.wait()
                    if(stopping)null else{dirty=false;size}
                }?:break
                val (sw,sh)=dimensions
                if(sw<=0||sh<=0)continue
                // TextureView supplies its measured drawable size; use that same size
                // for the viewport and destination, as in the tested 2.14.4 renderer.
                if(dimensions!=lastSize){lastSize=dimensions;Log.i("PocketVideo","TextureView drawable ${sw}x${sh}")}
                val frame=latest.get()
                val settings=options.get()
                glViewport(0,0,sw,sh);glClearColor(0f,0f,0f,1f);glClear(GL_COLOR_BUFFER_BIT)
                val fresh=frame!=null&&frame!==previous&&VideoGeometry.validFrame(frame)
                if(fresh&&frame!=null){
                    val w=frame[0];val h=frame[1];val bytes=w*h*4
                    if(buffer.capacity()<bytes)buffer=ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder())
                    buffer.clear()
                    val ints=buffer.asIntBuffer()
                    for(i in 2 until frame.size)ints.put(VideoGeometry.rgbaWord(frame[i]))
                    buffer.position(0);buffer.limit(bytes)
                    if(w!=fw||h!=fh){
                        glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA,w,h,0,GL_RGBA,GL_UNSIGNED_BYTE,buffer)
                        fw=w;fh=h
                    }else glTexSubImage2D(GL_TEXTURE_2D,0,0,0,w,h,GL_RGBA,GL_UNSIGNED_BYTE,buffer)
                    previous=frame
                }
                if(fw>0&&fh>0){
                    val dest=VideoGeometry.size(sw,sh,fw,fh,settings.scale,settings.aspect)
                    val filter=if(settings.smooth)GL_LINEAR else GL_NEAREST
                    glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,filter)
                    glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,filter)
                    glUniform2f(scale,dest.width/sw,dest.height/sh)
                    glUniform2f(source,fw.toFloat(),fh.toFloat())
                    glUniform2f(target,dest.width,dest.height)
                    glUniform1i(effect,settings.effect)
                    glUniform1f(intensity,settings.intensity/100f)
                    glDrawArrays(GL_TRIANGLE_STRIP,0,4)
                }
                checkGl("draw")
                checkEgl(eglSwapBuffers(display,surface),"swap")
                if(fresh)presented.incrementAndGet()
                if(first&&fw>0){first=false;ready()}
            }
        }catch(e:Exception){
            val report=synchronized(lock){!stopping}
            if(report){Log.e("PocketVideo","GPU renderer failed",e);failed(e.message?:"OpenGL initialization failed")}
        }finally{
            if(display!=EGL_NO_DISPLAY){
                if(context!=EGL_NO_CONTEXT&&surface!=EGL_NO_SURFACE){
                    if(vertexBuffer!=0)glDeleteBuffers(1,intArrayOf(vertexBuffer),0)
                    if(tex!=0)glDeleteTextures(1,intArrayOf(tex),0)
                    if(program!=0)glDeleteProgram(program)
                }
                eglMakeCurrent(display,EGL_NO_SURFACE,EGL_NO_SURFACE,EGL_NO_CONTEXT)
                if(surface!=EGL_NO_SURFACE)eglDestroySurface(display,surface)
                if(context!=EGL_NO_CONTEXT)eglDestroyContext(display,context)
                eglTerminate(display)
            }
            eglReleaseThread()
            window?.release()
            synchronized(lock){finished=true;if(releaseTexture)texture.release()}
        }
    }
    private fun shader(type:Int,source:String):Int{
        val id=glCreateShader(type)
        glShaderSource(id,source);glCompileShader(id)
        val ok=IntArray(1);glGetShaderiv(id,GL_COMPILE_STATUS,ok,0)
        if(ok[0]==0){val log=glGetShaderInfoLog(id);glDeleteShader(id);throw IllegalStateException("Shader compile: "+log)}
        return id
    }
    private fun createProgram():Int{
        val v=shader(GL_VERTEX_SHADER,VERTEX)
        var f=0
        try{
            f=shader(GL_FRAGMENT_SHADER,FRAGMENT)
            val program=glCreateProgram()
            glAttachShader(program,v);glAttachShader(program,f);glLinkProgram(program)
            val ok=IntArray(1);glGetProgramiv(program,GL_LINK_STATUS,ok,0)
            if(ok[0]==0){val log=glGetProgramInfoLog(program);glDeleteProgram(program);throw IllegalStateException("Shader link: "+log)}
            return program
        }finally{glDeleteShader(v);if(f!=0)glDeleteShader(f)}
    }
    companion object{
        private const val VERTEX="""
            attribute vec2 aPosition;
            attribute vec2 aUv;
            uniform vec2 uScale;
            varying mediump vec2 vUv;
            void main(){vUv=aUv;gl_Position=vec4(aPosition*uScale,0.0,1.0);}
        """
        // Original single-pass GLSL effects; not imported RetroArch shader presets.
        private const val FRAGMENT="""
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            uniform sampler2D uTexture;
            uniform vec2 uSource;
            uniform vec2 uTarget;
            uniform int uEffect;
            uniform float uIntensity;
            varying mediump vec2 vUv;
            void main(){
                vec2 uv=vUv;
                float strength=clamp(uIntensity,0.0,1.0);
                if(uEffect==6){
                    vec2 p=uv*2.0-1.0;
                    p*=1.0+0.075*strength*vec2(p.y*p.y,p.x*p.x);
                    uv=p*0.5+0.5;
                    if(uv.x<0.0||uv.x>1.0||uv.y<0.0||uv.y>1.0){gl_FragColor=vec4(0.0,0.0,0.0,1.0);return;}
                }
                vec3 c=texture2D(uTexture,uv).rgb;
                vec2 cell=fract(uv*uSource);
                vec2 pixels=uTarget/uSource;
                if(uEffect==1){
                    float x=smoothstep(0.76,1.0,cell.x)*step(2.0,pixels.x);
                    float y=smoothstep(0.76,1.0,cell.y)*step(2.0,pixels.y);
                    c*=1.0-strength*0.28*max(x,y);
                }else if(uEffect==2||uEffect==6){
                    float line=0.5+0.5*cos(6.2831853*cell.y);
                    float edge=clamp(dot((uv-0.5)*1.45,(uv-0.5)*1.45),0.0,1.0);
                    c*=1.0-strength*(0.24*line*step(2.0,pixels.y)+(uEffect==6?0.18*edge:0.0));
                }else if(uEffect==3){
                    float l=dot(c,vec3(0.299,0.587,0.114));
                    vec3 green=mix(vec3(0.06,0.16,0.10),vec3(0.73,0.80,0.38),l);
                    c=mix(c,green,strength);
                }else if(uEffect==4){
                    vec3 lcd=vec3(dot(c,vec3(0.79,0.13,0.08)),dot(c,vec3(0.12,0.80,0.08)),dot(c,vec3(0.10,0.21,0.69)));
                    lcd=pow(clamp(lcd,0.0,1.0),vec3(1.12))*0.94+0.025;
                    c=mix(c,lcd,strength);
                }else if(uEffect==5){
                    float band=floor(cell.x*3.0);
                    vec3 mask=band<1.0?vec3(1.0,0.76,0.76):(band<2.0?vec3(0.76,1.0,0.76):vec3(0.76,0.76,1.0));
                    c*=mix(vec3(1.0),mask,strength*step(3.0,pixels.x));
                    c*=1.0-strength*0.15*smoothstep(0.8,1.0,cell.y)*step(2.0,pixels.y);
                }
                gl_FragColor=vec4(clamp(c,0.0,1.0),1.0);
            }
        """
    }
}

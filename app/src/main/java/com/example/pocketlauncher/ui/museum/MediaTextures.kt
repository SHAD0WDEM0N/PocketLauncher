package com.example.pocketlauncher.ui.museum

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.pocketlauncher.ui.home.SampleGame
import kotlin.math.min
import kotlin.math.roundToInt

/** Original generic moulding and label preview. Uses local box art, never invents an authentic cart/disc label. */
internal object MediaTextures {
    private val ink=0xFF17202E.toInt()
    private val paper=0xFFF1F3F7.toInt()
    private fun tone(color:Int,factor:Float):Int=Color.rgb(
        (Color.red(color)*factor).roundToInt().coerceIn(0,255),
        (Color.green(color)*factor).roundToInt().coerceIn(0,255),
        (Color.blue(color)*factor).roundToInt().coerceIn(0,255))
    private fun fitText(c:Canvas,p:Paint,text:String,x:Float,y:Float,maxWidth:Float,initial:Float) {
        p.textSize=initial
        while(p.textSize>10f&&p.measureText(text)>maxWidth)p.textSize-=1f
        if(p.measureText(text)>maxWidth){
            var n=p.breakText(text,true,(maxWidth-p.measureText("…")).coerceAtLeast(0f),null)
            if(n>0&&Character.isHighSurrogate(text[n-1]))n--
            c.drawText(text.take(n)+"…",x,y,p)
        }else c.drawText(text,x,y,p)
    }
    private fun art(c:Canvas,p:Paint,cover:Bitmap?,rect:RectF){
        if(cover==null||cover.width<=0||cover.height<=0)return
        val scale=min(rect.width()/cover.width,rect.height()/cover.height)
        val w=cover.width*scale;val h=cover.height*scale
        c.drawBitmap(cover,null,RectF(rect.centerX()-w/2,rect.centerY()-h/2,rect.centerX()+w/2,rect.centerY()+h/2),p)
    }
    fun cartridge(game:SampleGame,system:String,side:CaseSide,cover:Bitmap?):Bitmap{
        val profile=CollectorProfiles.forSystem(system)
        val h=384
        val w=(h*profile.mediaAspect).roundToInt()
        val bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
        val c=Canvas(bitmap)
        val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val shell=profile.shell.toInt()
        val light=tone(shell,1.16f);val dark=tone(shell,.65f)
        val accent=game.color.toInt()
        val width=w.toFloat();val height=h.toFloat()
        fun rect(x:Float,y:Float,r:Float,b:Float,color:Int,radius:Float=0f){
            p.color=color;c.drawRoundRect(RectF(x*width,y*height,r*width,b*height),radius,radius,p)
        }
        p.shader=LinearGradient(0f,0f,0f,height,light,shell,Shader.TileMode.CLAMP)
        c.drawRect(0f,0f,width,height,p);p.shader=null
        p.typeface=Typeface.create("sans-serif",Typeface.BOLD)
        p.textAlign=Paint.Align.CENTER
        if(side==CaseSide.FRONT){
            val labelTop=if(system=="NES") .04f else .16f
            val labelBottom=if(system=="NES") .56f else .83f
            // Moulded lip, recessed label and lower grip.
            rect(.025f,labelTop-.025f,.975f,labelBottom+.025f,dark,7f)
            rect(.04f,labelTop,.96f,labelBottom,ink,5f)
            rect(.055f,labelTop+.012f,.945f,labelTop+.094f,accent,3f)
            p.color=paper
            fitText(c,p,system,width*.5f,height*(labelTop+.073f),width*.82f,22f)
            if(cover!=null)art(c,p,cover,RectF(.08f*width,(labelTop+.105f)*height,.92f*width,(labelBottom-.105f)*height))
            else {
                rect(.10f,labelTop+.12f,.9f,labelBottom-.10f,tone(accent,.7f),5f)
                p.color=paper;fitText(c,p,"NO ARTWORK",width*.5f,height*((labelTop+labelBottom)/2+.015f),width*.73f,18f)
            }
            p.color=paper
            fitText(c,p,game.title,width*.5f,height*(labelBottom-.035f),width*.82f,20f)
            if(system!="NES"){
                rect(.18f,.025f,.82f,.105f,dark,5f)
                rect(.20f,.032f,.80f,.095f,light,5f)
                p.color=ink
                fitText(c,p,when(system){"GB"->"GAME BOY";"GBC"->"GAME BOY COLOR";"GBA"->"ADVANCE";"SNES"->"SUPER NINTENDO";"MD"->"MEGA DRIVE";"SMS"->"MASTER SYSTEM";"GG"->"GAME GEAR";else->system},
                    width*.5f,height*.083f,width*.56f,18f)
            }
            val gripStart=labelBottom+.045f
            for(i in 0..5){
                val x=.10f+i*.14f
                rect(x,gripStart,x+.09f,.96f,dark,3f)
                rect(x+.012f,gripStart+.008f,x+.025f,.95f,light,2f)
            }
        }else{
            rect(.11f,.09f,.89f,.65f,dark,8f)
            rect(.125f,.105f,.875f,.635f,shell,7f)
            p.color=ink
            fitText(c,p,system+" CARTRIDGE",width*.5f,height*.21f,width*.7f,22f)
            fitText(c,p,"POCKET COLLECTION",width*.5f,height*.31f,width*.7f,16f)
            // Neutral mould markings and screws; no fake manufacturer labels.
            for(i in 0..5)rect(.22f,.40f+i*.026f,.78f,.414f+i*.026f,dark,2f)
            val radius=height*.028f
            listOf(.13f to .82f,.87f to .82f,.50f to .08f).forEach{(x,y)->
                p.color=dark;c.drawCircle(width*x,height*y,radius,p)
                p.color=light;c.drawCircle(width*x,height*y,radius*.60f,p)
                p.color=ink;p.strokeWidth=2f;c.drawLine(width*x-radius*.4f,height*y,width*x+radius*.4f,height*y,p)
            }
            rect(.16f,.91f,.84f,.98f,ink,4f)
        }
        return bitmap
    }
    fun disc(game:SampleGame,side:CaseSide,cover:Bitmap?):Bitmap{
        val size=448
        val mid=size/2f
        val bitmap=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888)
        val c=Canvas(bitmap);val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val clip=Path().apply{
            fillType=Path.FillType.EVEN_ODD
            addCircle(mid,mid,mid*.988f,Path.Direction.CW)
            addCircle(mid,mid,mid*.132f,Path.Direction.CW)
        }
        c.save();c.clipPath(clip)
        val accent=game.color.toInt()
        if(side==CaseSide.FRONT){
            p.shader=LinearGradient(0f,0f,size.toFloat(),size.toFloat(),tone(accent,.85f),ink,Shader.TileMode.CLAMP)
            c.drawCircle(mid,mid,mid,p);p.shader=null
            p.color=paper
            c.drawRect(0f,mid*1.32f,size.toFloat(),mid*1.63f,p)
            art(c,p,cover,RectF(mid*.46f,mid*.25f,mid*1.54f,mid*.83f))
            p.color=paper;p.textAlign=Paint.Align.CENTER;p.typeface=Typeface.create("sans-serif",Typeface.BOLD)
            fitText(c,p,"PLAYSTATION",mid,mid*.21f,mid*1.3f,19f)
            if(cover==null)fitText(c,p,"NO ARTWORK",mid,mid*.57f,mid*1.0f,20f)
            p.color=ink;fitText(c,p,game.title,mid,mid*1.51f,mid*1.45f,24f)
        }else{
            // Original iridescent optical surface, not copyrighted media artwork.
            p.shader=LinearGradient(0f,0f,size.toFloat(),size.toFloat(),
                intArrayOf(0xFF353743.toInt(),0xFFA8B8C9.toInt(),0xFF767485.toInt(),0xFFD5D9CA.toInt(),0xFF434557.toInt()),null,Shader.TileMode.CLAMP)
            c.drawCircle(mid,mid,mid,p);p.shader=null
            p.style=Paint.Style.STROKE;p.strokeWidth=1.2f
            for(i in 28..96 step 4){p.color=0x25FFFFFF;c.drawCircle(mid,mid,mid*i/100f,p)}
            p.style=Paint.Style.FILL
        }
        p.style=Paint.Style.STROKE;p.strokeWidth=mid*.035f;p.color=0xFFBFC6CD.toInt()
        c.drawCircle(mid,mid,mid*.175f,p)
        p.strokeWidth=mid*.018f;p.color=0x80D6DEE6.toInt();c.drawCircle(mid,mid,mid*.965f,p)
        c.restore()
        return bitmap
    }
}

package com.example.pocketlauncher.ui.museum

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.RectF
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.example.pocketlauncher.ui.home.SampleGame
import kotlin.math.*

private fun label(game: SampleGame, system: String, back: Boolean, cartridge: Boolean, cover: Bitmap? = null): Bitmap {
    val width=384; val height=if(cartridge) 220 else 480
    val bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
    val c=AndroidCanvas(bitmap)
    val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    val base=game.color.toInt()
    c.drawColor(base)
    if(!back && cover!=null){
        val ratio=min(width.toFloat()/cover.width,height.toFloat()/cover.height)
        val w=cover.width*ratio;val h=cover.height*ratio
        c.drawBitmap(cover,null,RectF((width-w)/2,(height-h)/2,(width+w)/2,(height+h)/2),Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        return bitmap
    }
    paint.color=0xFFF0F0E7.toInt()
    c.drawRect(0f,0f,width.toFloat(),height*.18f,paint)
    paint.color=0xFF192220.toInt();paint.typeface=Typeface.create("sans-serif",Typeface.BOLD);paint.textSize=if(cartridge) 23f else 27f
    c.drawText(when(system){"GB"->"GAME BOY";"GBC"->"GAME BOY COLOR";else->"GAME BOY ADVANCE"},12f,height*.125f,paint)
    if(back) {
        paint.color=0xDDF0F0E7.toInt();paint.textSize=if(cartridge) 18f else 24f
        c.drawText(if(cartridge) "CARTRIDGE" else "POCKET COLLECTION",14f,height*.36f,paint)
        paint.color=0xAAFFFFFF.toInt()
        repeat(5) { i -> c.drawRect(15f,height*(.44f+i*.06f),width*(.9f-i*.05f),height*(.46f+i*.06f),paint) }
        if(!cartridge) {
            paint.color=AndroidColor.WHITE;c.drawRect(width*.55f,height*.79f,width*.95f,height*.94f,paint)
            paint.color=AndroidColor.BLACK
            repeat(26) { i -> val x=width*.57f+i*5f; c.drawRect(x,height*.81f,x+if(i%3==0) 3f else 1.5f,height*.91f,paint) }
        }
    } else {
        paint.color=0x35FFFFFF;c.drawCircle(width*.60f,height*.48f,min(width,height)*.28f,paint)
        paint.color=0x39000000;c.drawCircle(width*.36f,height*.58f,min(width,height)*.20f,paint)
        paint.color=0x55FFFFFF;paint.strokeWidth=3f
        repeat(4) { i -> c.drawLine(width*.1f,height*(.72f+i*.04f),width*.92f,height*(.38f+i*.06f),paint) }
        paint.color=0xFFF8F8EF.toInt();paint.textSize=if(cartridge) 30f else 36f;paint.textAlign=Paint.Align.CENTER
        while(paint.measureText(game.title)>width*.91f && paint.textSize>13f) paint.textSize-=1f
        c.drawText(game.title,width*.5f,height*.90f,paint)
    }
    return bitmap
}

private data class Surface(val points: List<Vec3>,val depth: Float,val color: Color?,val texture: Bitmap?=null,val light: Float=1f)

/** Projects real XYZ polygon meshes onto the Compose canvas. No extra rendering dependency. */
@Composable
fun MuseumObject(game: SampleGame, system: String, cartridge: Boolean, yaw: Float, pitch: Float, modifier: Modifier=Modifier) {
    val model=remember(system,cartridge){ if(cartridge) MuseumMeshes.cartridge(system) else MuseumMeshes.box(system) }
    val cover=produceState<Bitmap?>(null,game.artPath) {
        value=withContext(Dispatchers.IO) {
            if(game.artPath.isBlank())null else {
                val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
                BitmapFactory.decodeFile(game.artPath,bounds)
                var sample=1
                while(max(bounds.outWidth,bounds.outHeight)/sample>768)sample*=2
                BitmapFactory.decodeFile(game.artPath,BitmapFactory.Options().apply{inSampleSize=sample})
            }
        }
    }.value
    val front=remember(game,system,cartridge,cover){label(game,system,false,cartridge,cover)}
    val back=remember(game,system,cartridge){label(game,system,true,cartridge)}
    Canvas(modifier) {
        val scale=min(size.width/(model.width+.28f),size.height/(model.height+.21f))
        val cx=size.width*.5f;val cy=size.height*.48f
        val lightDir=Vec3(-.45f,.7f,1f).normalized()
        fun project(v: Vec3): Offset {
            val factor=3.8f/(3.8f-v.z)
            return Offset(cx+v.x*scale*factor,cy-v.y*scale*factor)
        }
        val surfaces=mutableListOf<Surface>()
        model.faces.forEach { face ->
            val n=face.normal.rotated(yaw,pitch)
            if(n.z>0.005f) {
                val vertices=face.vertices.map{it.rotated(yaw,pitch)}
                val strength=(.39f+.61f*max(0f,n.dot(lightDir))).coerceIn(0f,1f)
                val base=when(face.material){
                    Material.CARDBOARD->Color(game.color)
                    Material.PLASTIC->when(system){"GB"->Color(0xFFAAA9A0);"GBC"->Color(0xFF777D92);else->Color(0xFF555C65)}
                    Material.RECESS->Color(0xFF252A2B)
                    Material.CONTACT->Color(0xFFD1A747)
                    else->Color(0xFF555B57)
                }
                surfaces.add(Surface(vertices,vertices.map{it.z}.average().toFloat(),Color(base.red*strength,base.green*strength,base.blue*strength)))
            }
        }
        model.labels.forEach { plane ->
            val normal=Vec3(0f,0f,if(plane.back) -1f else 1f).rotated(yaw,pitch)
            if(normal.z>0.015f) {
                val points=plane.corners.map{it.rotated(yaw,pitch)}
                val strength=(.45f+.55f*max(0f,normal.dot(lightDir))).coerceIn(0f,1f)
                surfaces.add(Surface(points,points.map{it.z}.average().toFloat(),null,if(plane.back) back else front,strength))
            }
        }
        val shadowCenter=Offset(cx, size.height*.92f)
        val shadowRadius=scale*model.width*.57f
        drawOval(Brush.radialGradient(listOf(Color.Black.copy(alpha=.56f),Color.Transparent),center=shadowCenter,radius=shadowRadius.coerceAtLeast(1f)),
            topLeft=Offset(cx-shadowRadius,shadowCenter.y-scale*.055f),size=Size(shadowRadius*2,scale*.11f))
        surfaces.sortedBy{it.depth}.forEach { surface ->
            val points=surface.points.map{project(it)}
            val path=Path().apply { moveTo(points[0].x,points[0].y);points.drop(1).forEach{lineTo(it.x,it.y)};close() }
            val texture=surface.texture
            if(texture==null) {
                surface.color?.let{drawPath(path,it)}
            } else {
                val src=floatArrayOf(0f,0f,texture.width.toFloat(),0f,texture.width.toFloat(),texture.height.toFloat(),0f,texture.height.toFloat())
                val dst=points.flatMap{listOf(it.x,it.y)}.toFloatArray()
                val matrix=Matrix()
                if(matrix.setPolyToPoly(src,0,dst,0,4)) {
                    drawIntoCanvas { canvas -> canvas.nativeCanvas.drawBitmap(texture,matrix,Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)) }
                    drawPath(path,Color.Black.copy(alpha=1f-surface.light))
                }
            }
        }
    }
}

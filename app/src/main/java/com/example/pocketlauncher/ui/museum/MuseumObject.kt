package com.example.pocketlauncher.ui.museum

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.RectF
import androidx.compose.runtime.produceState
import androidx.compose.runtime.State
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.LightingColorFilter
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

private fun platformName(system:String)=when(system) {
    "GB"->"GAME BOY";"GBC"->"GAME BOY COLOR";"GBA"->"GAME BOY ADVANCE";"NES"->"NINTENDO ENTERTAINMENT SYSTEM";"SNES"->"SUPER NINTENDO";"MD"->"MEGA DRIVE";"SMS"->"MASTER SYSTEM";"GG"->"GAME GEAR";"PS1"->"PLAYSTATION";"PSP"->"PLAYSTATION PORTABLE";"DC"->"DREAMCAST";"N64"->"NINTENDO 64";"GC"->"GAMECUBE";"PCE"->"PC ENGINE";"NGPC"->"NEO GEO POCKET";"WS"->"WONDERSWAN";"NDS"->"NINTENDO DS";"SAT"->"SEGA SATURN";else->system
}
private fun fit(p:Paint,text:String,maxWidth:Float,size:Float) {
    p.textSize=size
    while(p.measureText(text)>maxWidth && p.textSize>12f)p.textSize-=1f
}
private fun clipped(p:Paint,text:String,width:Float):String {
    if(p.measureText(text)<=width)return text
    var n=p.breakText(text,true,(width-p.measureText("…")).coerceAtLeast(0f),null)
    if(n>0 && Character.isHighSurrogate(text[n-1]))n--
    return text.take(n)+"…"
}
private fun caseTexture(game:SampleGame,system:String,side:CaseSide,cover:Bitmap?=null,aspect:Float=MuseumMeshes.CASE_WIDTH):Bitmap {
    val spine=side==CaseSide.SPINE
    val width=if(spine) 56 else (CoverLayout.HEIGHT*aspect).roundToInt()
    val height=CoverLayout.HEIGHT
    val bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
    val c=AndroidCanvas(bitmap)
    val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val accent=game.color.toInt()
    val ink=0xFF1C2535.toInt()
    val paper=0xFFF2F5FC.toInt()
    val dim=0xFFBCC8DA.toInt()
    c.drawColor(ink)
    paint.typeface=Typeface.create("sans-serif",Typeface.BOLD)
    if(spine) {
        paint.color=accent;c.drawRect(0f,0f,width.toFloat(),height.toFloat(),paint)
        paint.color=paper;c.drawRect(0f,0f,width.toFloat(),65f,paint)
        paint.color=ink;paint.textAlign=Paint.Align.CENTER
        fit(paint,system,50f,22f);c.drawText(system,width/2f,40f,paint)
        c.save();c.translate(width/2f,82f);c.rotate(90f)
        paint.textAlign=Paint.Align.LEFT;paint.color=paper
        fit(paint,game.title,445f,22f)
        c.drawText(clipped(paint,game.title,445f),0f,8f,paint)
        c.restore()
        return bitmap
    }
    if(side==CaseSide.FRONT&&cover!=null&&!game.hasEmbeddedIcon){
        val scale=min(width.toFloat()/cover.width,height.toFloat()/cover.height)
        val w=cover.width*scale;val h=cover.height*scale
        c.drawBitmap(cover,null,RectF((width-w)/2f,(height-h)/2f,(width+w)/2f,(height+h)/2f),paint)
        return bitmap
    }
    val center=width/2f
    val banner=if(side==CaseSide.FRONT) CoverLayout.BANNER.toFloat() else 56f
    paint.color=paper;c.drawRect(0f,0f,width.toFloat(),banner,paint)
    paint.color=ink;paint.textAlign=Paint.Align.CENTER
    val platform=platformName(system)
    fit(paint,platform,width-24f,if(side==CaseSide.FRONT) 23f else 26f)
    c.drawText(platform,center,if(side==CaseSide.FRONT) 28f else 36f,paint)
    if(side==CaseSide.FRONT) {
        if(cover!=null&&game.hasEmbeddedIcon){
            // ICON0 is a landscape menu thumbnail, not retail box art. Place it in a
            // deliberate generic case design instead of letterboxing it as a full cover.
            paint.color=accent;c.drawRect(0f,banner,width.toFloat(),height.toFloat(),paint)
            val scale=min((width-36f)/cover.width,160f/cover.height)
            val w=cover.width*scale;val h=cover.height*scale
            c.drawBitmap(cover,null,RectF(center-w/2f,220f-h/2f,center+w/2f,220f+h/2f),paint)
            paint.color=paper;fit(paint,game.title,width-28f,32f)
            c.drawText(clipped(paint,game.title,width-28f),center,426f,paint)
            paint.textSize=17f;c.drawText("BOX COVER MISSING",center,470f,paint)
        }else{
            paint.color=accent;c.drawRect(0f,banner,width.toFloat(),height.toFloat(),paint)
            paint.color=0x35FFFFFF;c.drawCircle(center+42f,230f,96f,paint)
            paint.color=0x39000000;c.drawCircle(center-48f,295f,74f,paint)
            paint.color=paper;fit(paint,game.title,width-28f,32f)
            c.drawText(clipped(paint,game.title,width-28f),center,426f,paint)
            paint.textSize=17f;c.drawText("ARTWORK UNAVAILABLE",center,470f,paint)
        }
    }else{
        paint.color=accent;c.drawRect(0f,56f,width.toFloat(),64f,paint)
        paint.color=paper;fit(paint,game.title,width-34f,25f)
        c.drawText(clipped(paint,game.title,width-34f),center,105f,paint)
        paint.color=dim;paint.textSize=15f;c.drawText("COLLECTION PROFILE",center,135f,paint)
        paint.textAlign=Paint.Align.LEFT
        val rows=listOf("GENRE" to game.subtitle.takeUnless{it=="Local ROM"||it=="ROM identified"}.orEmpty(),
            "RELEASE YEAR" to game.year,"DEVELOPER" to game.developer,"PUBLISHER" to game.publisher,
            "REGION" to game.region,"LANGUAGE" to game.language)
        rows.forEachIndexed { i,(key,value) ->
            val y=160f+i*59f
            paint.color=accent;c.drawRect(16f,y,width-16f,y+2f,paint)
            paint.color=dim;paint.textSize=13f;c.drawText(key,17f,y+19f,paint)
            paint.color=paper;val field=value.ifBlank{"Not available"}
            fit(paint,field,width-34f,21f);c.drawText(clipped(paint,field,width-34f),17f,y+43f,paint)
        }
        paint.color=dim;paint.textSize=14f
        c.drawText(if(game.tgdbId>0)"Metadata • TheGamesDB" else "Metadata • Libretro when matched",17f,544f,paint)
    }
    return bitmap
}

private data class Surface(val points: List<Vec3>,val depth: Float,val color: Color?,val texture: Bitmap?=null,val light: Float=1f)

/** Projects real XYZ polygon meshes onto the Compose canvas. No extra rendering dependency. */
@Composable
fun MuseumObject(game: SampleGame, system: String, yaw: Float, pitch: Float, modifier: Modifier=Modifier, idlePhase: State<Float>?=null, favourite:Boolean=false) {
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
    val model=remember(system){MuseumMeshes.forSystem(system)}
    val aspect=model.width/model.height
    val front=remember(game,system,cover,aspect){caseTexture(game,system,CaseSide.FRONT,cover,aspect)}
    val spine=remember(game,system){caseTexture(game,system,CaseSide.SPINE)}
    Canvas(modifier) {
        if(size.width<=0f || size.height<=0f)return@Canvas
        val scale=min(size.width/(model.width+.20f),size.height/(model.height+.21f))
        // Read animation state only during drawing; text, layout and textures
        // remain unchanged across animation frames.
        val pose=idlePhase?.value?.let(InspectionMotion::pose)
        val drawYaw=pose?.yaw?:yaw
        val drawPitch=pose?.pitch?:pitch
        val cx=size.width*(.5f+(pose?.sway?:0f))
        val cy=size.height*(.48f+(pose?.bob?:0f))
        val lightDir=Vec3(-.45f,.7f,1f).normalized()
        fun project(v: Vec3): Offset {
            val factor=3.8f/(3.8f-v.z)
            return Offset(cx+v.x*scale*factor,cy-v.y*scale*factor)
        }
        val surfaces=mutableListOf<Surface>()
        model.faces.forEach { face ->
            val n=face.normal.rotated(drawYaw,drawPitch)
            if(n.z>0.005f) {
                val vertices=face.vertices.map{it.rotated(drawYaw,drawPitch)}
                val strength=(.39f+.61f*max(0f,n.dot(lightDir))).coerceIn(0f,1f)
                val shell=if(system=="PS1")Color(0xFF3C434E) else Color(0xFF505B6A)
                val base=when(face.material){
                    Material.PLASTIC->shell
                    Material.BEVEL->Color((shell.red*1.45f+.08f).coerceAtMost(1f),(shell.green*1.45f+.08f).coerceAtMost(1f),(shell.blue*1.45f+.08f).coerceAtMost(1f))
                    Material.SEAM->Color(shell.red*.48f,shell.green*.48f,shell.blue*.48f)
                }
                val highlight=max(0f,n.dot(Vec3(-.24f,.42f,1f).normalized())).pow(12f)*.10f
                surfaces.add(Surface(vertices,vertices.map{it.z}.average().toFloat(),
                    Color((base.red*strength+highlight).coerceAtMost(1f),(base.green*strength+highlight).coerceAtMost(1f),(base.blue*strength+highlight).coerceAtMost(1f))))
            }
        }
        model.labels.forEach { plane ->
            if(plane.side==CaseSide.BACK)return@forEach // Never exposed by the shelf or idle pose.
            val normal=plane.normal.rotated(drawYaw,drawPitch)
            if(normal.z>0.015f) {
                val points=plane.corners.map{it.rotated(drawYaw,drawPitch)}
                val strength=(.45f+.55f*max(0f,normal.dot(lightDir))).coerceIn(0f,1f)
                surfaces.add(Surface(points,points.map{it.z}.average().toFloat(),null,when(plane.side){CaseSide.FRONT->front;CaseSide.BACK->null;CaseSide.SPINE->spine},strength))
            }
        }
        val shadowCenter=Offset(cx, size.height*.92f)
        val shadowRadius=scale*model.width*.57f
        drawOval(Brush.radialGradient(listOf(Color.Black.copy(alpha=.56f),Color.Transparent),center=shadowCenter,radius=shadowRadius.coerceAtLeast(1f)),
            topLeft=Offset(cx-shadowRadius,shadowCenter.y-scale*.055f),size=Size(shadowRadius*2,scale*.11f))
        surfaces.sortedWith(compareBy<Surface>{it.texture!=null}.thenBy{it.depth}).forEach { surface ->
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
                    // Apply scene lighting directly to the cover texture.
                    val l=(255*surface.light).roundToInt().coerceIn(0,255)
                    val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply{
                        colorFilter=LightingColorFilter(AndroidColor.rgb(l,l,l),0)
                    }
                    drawIntoCanvas { canvas -> canvas.nativeCanvas.drawBitmap(texture,matrix,p) }
                }
            }
        }
        if(favourite){
            val corner=model.labels.first{it.side==CaseSide.FRONT}.corners[1]
            val anchor=project(corner.rotated(drawYaw,drawPitch))
            val radius=(scale*.087f).coerceAtLeast(2f)
            val c=Offset(anchor.x-radius*.45f,anchor.y+radius*.48f)
            val star=Path().apply{
                for(i in 0..9){
                    val angle=-PI/2+i*PI/5
                    val r=if(i%2==0)radius else radius*.46f
                    val x=c.x+cos(angle).toFloat()*r
                    val y=c.y+sin(angle).toFloat()*r
                    if(i==0)moveTo(x,y) else lineTo(x,y)
                }
                close()
            }
            drawCircle(Brush.radialGradient(listOf(Color(0x66FFD35B),Color.Transparent),c,radius*1.55f),
                radius*1.55f,c)
            drawPath(star,Color(0xFF493815),style=androidx.compose.ui.graphics.drawscope.Stroke(radius*.16f))
            drawPath(star,Brush.verticalGradient(listOf(Color(0xFFFFF6C2),Color(0xFFFFC13A),Color(0xFFD48B1A)),c.y-radius,c.y+radius))
            val glint=c+Offset(-radius*.24f,-radius*.35f)
            drawLine(Color.White,glint-Offset(radius*.19f,0f),glint+Offset(radius*.19f,0f),radius*.085f,androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(Color.White,glint-Offset(0f,radius*.19f),glint+Offset(0f,radius*.19f),radius*.085f,androidx.compose.ui.graphics.StrokeCap.Round)
        }
    }
}

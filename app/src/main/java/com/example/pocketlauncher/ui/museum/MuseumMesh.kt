package com.example.pocketlauncher.ui.museum

import kotlin.math.*

data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun minus(v: Vec3) = Vec3(x-v.x,y-v.y,z-v.z)
    fun cross(v: Vec3) = Vec3(y*v.z-z*v.y,z*v.x-x*v.z,x*v.y-y*v.x)
    fun dot(v: Vec3) = x*v.x+y*v.y+z*v.z
    fun normalized(): Vec3 { val l = sqrt(dot(this)).coerceAtLeast(1e-12f); return Vec3(x/l,y/l,z/l) }
    fun rotated(yaw: Float, pitch: Float): Vec3 {
        val a = yaw * PI.toFloat()/180f
        val b = pitch * PI.toFloat()/180f
        val xx = x*cos(a)+z*sin(a)
        val zz = -x*sin(a)+z*cos(a)
        return Vec3(xx,y*cos(b)-zz*sin(b),y*sin(b)+zz*cos(b))
    }
}

enum class Material { CARDBOARD, PLASTIC, LABEL, RECESS, CONTACT, SEAM }
data class Face(val vertices: List<Vec3>, val material: Material) {
    val normal: Vec3 get() = (vertices[1]-vertices[0]).cross(vertices[2]-vertices[0]).normalized()
}
data class LabelPlane(val corners: List<Vec3>, val back: Boolean = false)
data class MuseumModel(val faces: List<Face>, val labels: List<LabelPlane>, val width: Float, val height: Float)

/** Original procedural convex meshes; coordinates in model units, +Z faces the viewer. */
object MuseumMeshes {
    private fun prism(outline: List<Pair<Float,Float>>, z0: Float, z1: Float, material: Material): List<Face> {
        val front = outline.map { Vec3(it.first,it.second,z1) }
        val back = outline.map { Vec3(it.first,it.second,z0) }
        return listOf(Face(front,material),Face(back.reversed(),material)) + outline.indices.map { i ->
            val j = (i+1)%outline.size
            Face(listOf(back[i],back[j],front[j],front[i]),material)
        }
    }
    private fun outline(w: Float,h: Float,c: Float,cx: Float=0f,cy: Float=0f): List<Pair<Float,Float>> {
        val x=w/2; val y=h/2
        return listOf(-x+c to -y,x-c to -y,x to -y+c,x to y-c,x-c to y,-x+c to y,-x to y-c,-x to -y+c)
            .map { (a,b) -> a+cx to b+cy }
    }
    private fun rect(w: Float,h: Float,cx: Float,cy: Float,z: Float,back: Boolean=false): LabelPlane {
        val a=Vec3(cx-w/2,cy+h/2,z);val b=Vec3(cx+w/2,cy+h/2,z)
        val c=Vec3(cx+w/2,cy-h/2,z);val d=Vec3(cx-w/2,cy-h/2,z)
        return LabelPlane(if(back) listOf(b,a,d,c) else listOf(a,b,c,d),back)
    }
    fun box(system: String): MuseumModel {
        val w = if(system=="GBA") 1f else .80f
        val h=1f; val d=if(system=="GBA") .15f else .17f
        val faces=prism(outline(w,h,.014f),-d/2,d/2,Material.CARDBOARD)
        return MuseumModel(faces,listOf(rect(w*.94f,h*.94f,0f,0f,d/2+.001f),
            rect(w*.94f,h*.94f,0f,0f,-d/2-.001f,true)),w,h)
    }
    fun cartridge(system: String): MuseumModel {
        val gba=system=="GBA";val gbc=system=="GBC"
        val w=if(gba) 1f else .80f;val h=if(gba) .60f else .90f;val d=if(gba) .14f else .12f
        val faces=mutableListOf<Face>()
        // Shell, chamfered edge, front inset, moulded bottom connector recess and gold pads.
        faces += prism(outline(w,h,if(gba) .055f else .032f),-d/2,d/2,Material.PLASTIC)
        val labelW=w*.80f;val labelH=h*if(gba) .45f else .48f;val labelY=h*if(gba) .10f else .04f
        faces += prism(outline(labelW+.025f,labelH+.025f,.018f,0f,labelY),d/2,d/2+.006f,Material.RECESS)
        val lipY=h*.37f
        faces += prism(outline(w*.85f,h*.10f,.018f,0f,lipY),d/2,d/2+.016f,Material.PLASTIC)
        if(gbc) faces += prism(outline(w*.88f,h*.10f,.025f,0f,h*.40f),-d/2-.013f,-d/2,Material.PLASTIC)
        faces += prism(outline(w*.76f,h*.16f,.012f,0f,-h*.36f),-d/2-.009f,-d/2,Material.RECESS)
        repeat(if(gba) 16 else 12) { i ->
            val n=if(gba) 16 else 12
            val x=(i-(n-1)/2f)*w*.67f/n
            faces += prism(outline(w*.38f/n,h*.08f,.001f,x,-h*.36f),-d/2-.011f,-d/2-.009f,Material.CONTACT)
        }
        val labels=listOf(rect(labelW,labelH,0f,labelY,d/2+.008f),
            rect(w*.62f,h*.23f,0f,h*.04f,-d/2-.002f,true))
        return MuseumModel(faces,labels,w,h)
    }
}

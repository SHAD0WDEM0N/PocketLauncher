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

enum class Material { PLASTIC, BEVEL, SEAM }
enum class CaseSide { FRONT, BACK, SPINE }
data class Face(val vertices: List<Vec3>, val material: Material) {
    val normal: Vec3 get() = (vertices[1]-vertices[0]).cross(vertices[2]-vertices[0]).normalized()
}
data class LabelPlane(val corners: List<Vec3>, val side: CaseSide, val normal: Vec3)
data class MuseumModel(val faces: List<Face>, val labels: List<LabelPlane>, val width: Float, val height: Float)

object MuseumMeshes {
    const val CASE_WIDTH = .84f
    const val CASE_HEIGHT = 1f
    const val CASE_DEPTH = .125f
    private fun ring(w: Float,h: Float,c: Float,z: Float): List<Vec3> {
        val x=w/2; val y=h/2
        return listOf(-x+c to -y,x-c to -y,x to -y+c,x to y-c,x-c to y,-x+c to y,-x to y-c,-x to -y+c)
            .map { (a,b) -> Vec3(a,b,z) }
    }
    fun collectorCase(aspect:Float=CASE_WIDTH, depth:Float=CASE_DEPTH): MuseumModel {
        val w=aspect.coerceIn(.70f,1.55f);val h=CASE_HEIGHT;val d=depth.coerceIn(.09f,.19f)
        val rings=listOf(
            ring(w-.026f,h-.026f,.023f,-d/2),
            ring(w,h,.030f,-d/2+.013f),
            ring(w,h,.030f,-.009f),
            ring(w-.007f,h-.007f,.029f,-.003f),
            ring(w,h,.030f,.003f),
            ring(w,h,.030f,d/2-.013f),
            ring(w-.026f,h-.026f,.023f,d/2)
        )
        val faces=mutableListOf(Face(rings.first().reversed(),Material.PLASTIC),Face(rings.last(),Material.PLASTIC))
        for(k in 0 until rings.lastIndex) {
            val lower=rings[k];val upper=rings[k+1]
            val material=when(k){0,5->Material.BEVEL;2,3->Material.SEAM;else->Material.PLASTIC}
            for(i in lower.indices){
                val j=(i+1)%lower.size
                faces+=Face(listOf(lower[i],lower[j],upper[j],upper[i]),material)
            }
        }
        val x=w*.465f;val y=h*.465f;val z=d/2+.001f
        val front=LabelPlane(listOf(Vec3(-x,y,z),Vec3(x,y,z),Vec3(x,-y,z),Vec3(-x,-y,z)),CaseSide.FRONT,Vec3(0f,0f,1f))
        val back=LabelPlane(listOf(Vec3(x,y,-z),Vec3(-x,y,-z),Vec3(-x,-y,-z),Vec3(x,-y,-z)),CaseSide.BACK,Vec3(0f,0f,-1f))
        val sx=-w/2-.001f;val sz=d/2-.016f
        val spine=LabelPlane(listOf(Vec3(sx,y,-sz),Vec3(sx,y,sz),Vec3(sx,-y,sz),Vec3(sx,-y,-sz)),CaseSide.SPINE,Vec3(-1f,0f,0f))
        return MuseumModel(faces,listOf(front,back,spine),w,h)
    }

    fun forView(system:String,view:CollectorView):MuseumModel {
        val profile=CollectorProfiles.forSystem(system)
        return if(view==CollectorView.BOX) collectorCase(profile.boxAspect,profile.boxDepth)
            else if(system=="PS1") disc() else cartridge(profile)
    }

    /** Bevelled moulded shell, with real depth, front/back planes and a recessed seam. */
    fun cartridge(profile:CollectorProfile):MuseumModel {
        val w=profile.mediaAspect
        val h=1f
        val d=profile.mediaDepth
        val c=profile.corner
        val rings=listOf(
            ring(w-.034f,h-.034f,c,-d/2),
            ring(w,h,c+.008f,-d/2+.017f),
            ring(w,h,c+.008f,-.004f),
            ring(w-.009f,h-.009f,c,.0f),
            ring(w,h,c+.008f,.004f),
            ring(w,h,c+.008f,d/2-.017f),
            ring(w-.034f,h-.034f,c,d/2)
        )
        val faces=mutableListOf(Face(rings.first().reversed(),Material.PLASTIC),Face(rings.last(),Material.PLASTIC))
        for(k in 0 until rings.lastIndex) {
            val lower=rings[k];val upper=rings[k+1]
            val material=when(k){0,5->Material.BEVEL;2,3->Material.SEAM;else->Material.PLASTIC}
            for(i in lower.indices){
                val j=(i+1)%lower.size
                faces+=Face(listOf(lower[i],lower[j],upper[j],upper[i]),material)
            }
        }
        val x=w*.43f;val y=h*.43f;val z=d/2+.001f
        return MuseumModel(faces,listOf(
            LabelPlane(listOf(Vec3(-x,y,z),Vec3(x,y,z),Vec3(x,-y,z),Vec3(-x,-y,z)),CaseSide.FRONT,Vec3(0f,0f,1f)),
            LabelPlane(listOf(Vec3(x,y,-z),Vec3(-x,y,-z),Vec3(-x,-y,-z),Vec3(x,-y,-z)),CaseSide.BACK,Vec3(0f,0f,-1f))
        ),w,h)
    }

    /** An annular optical disc with a real central hole and inner/outer edge faces. */
    fun disc():MuseumModel {
        val count=48
        val d=.022f
        val outer=.5f
        val inner=.064f
        fun circle(radius:Float,z:Float)=List(count){i->
            val a=(i*2*PI/count).toFloat()
            Vec3(cos(a)*radius,sin(a)*radius,z)
        }
        val front=circle(outer,d/2);val back=circle(outer,-d/2)
        val frontInner=circle(inner,d/2);val backInner=circle(inner,-d/2)
        val faces=buildList {
            for(i in 0 until count){
                val j=(i+1)%count
                add(Face(listOf(front[i],front[j],frontInner[j],frontInner[i]),Material.PLASTIC))
                add(Face(listOf(backInner[i],backInner[j],back[j],back[i]),Material.PLASTIC))
                add(Face(listOf(back[i],back[j],front[j],front[i]),Material.BEVEL))
                add(Face(listOf(frontInner[i],frontInner[j],backInner[j],backInner[i]),Material.SEAM))
            }
        }
        val z=d/2+.001f
        val x=.5f
        return MuseumModel(faces,listOf(
            LabelPlane(listOf(Vec3(-x,x,z),Vec3(x,x,z),Vec3(x,-x,z),Vec3(-x,-x,z)),CaseSide.FRONT,Vec3(0f,0f,1f)),
            LabelPlane(listOf(Vec3(x,x,-z),Vec3(-x,x,-z),Vec3(-x,-x,-z),Vec3(x,-x,-z)),CaseSide.BACK,Vec3(0f,0f,-1f))
        ),1f,1f)
    }
}

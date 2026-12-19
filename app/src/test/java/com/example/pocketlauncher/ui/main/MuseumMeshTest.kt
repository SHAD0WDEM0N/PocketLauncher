package com.example.pocketlauncher.ui.main
import com.example.pocketlauncher.ui.museum.*
import org.junit.Assert.*
import org.junit.Test

class MuseumMeshTest {
    @Test fun caseGeometryAndNormals() {
        val model=MuseumMeshes.collectorCase()
        val points=model.faces.flatMap{it.vertices}
        assertEquals(MuseumMeshes.CASE_DEPTH,points.maxOf{it.z}-points.minOf{it.z},.001f)
        assertTrue(model.faces.all{it.normal.dot(it.normal)>.99f})
        assertTrue(model.faces.all{face->
            val v=face.vertices
            val center=Vec3(v.map{it.x}.average().toFloat(),v.map{it.y}.average().toFloat(),v.map{it.z}.average().toFloat())
            face.normal.dot(center)>0f
        })
        assertEquals(3,model.labels.size)
        assertEquals(CaseSide.values().toSet(),model.labels.map{it.side}.toSet())
        assertTrue(model.faces.any{it.material==Material.BEVEL})
        assertTrue(model.faces.any{it.material==Material.SEAM})
    }
    @Test fun rotationExposesAllPrintedSurfaces() {
        val model=MuseumMeshes.collectorCase()
        assertTrue(model.height>model.width)
        val surfaces=model.labels.associateBy{it.side}
        assertEquals(1f,surfaces.getValue(CaseSide.FRONT).normal.rotated(0f,0f).z,.001f)
        assertEquals(1f,surfaces.getValue(CaseSide.SPINE).normal.rotated(90f,0f).z,.001f)
        assertEquals(1f,surfaces.getValue(CaseSide.BACK).normal.rotated(180f,0f).z,.001f)
        assertTrue(model.labels.flatMap{it.corners}.all{val v=it.rotated(180f,35f);v.x.isFinite()&&v.y.isFinite()&&v.z.isFinite()})
    }
    @Test fun widerCaseAndInsetWithinBevel() {
        val model=MuseumMeshes.collectorCase()
        assertEquals(.84f,model.width,.001f)
        assertEquals(.125f,MuseumMeshes.CASE_DEPTH,.001f)
        val front=model.labels.first{it.side==CaseSide.FRONT}
        val x=front.corners.maxOf{it.x}
        val y=front.corners.maxOf{it.y}
        assertTrue(x<model.width/2-.013f)
        assertTrue(y<model.height/2-.013f)
        assertTrue(x+y<model.width/2+model.height/2-.026f-.023f)
        assertEquals((2*x)/(2*y),CoverLayout.WIDTH.toFloat()/CoverLayout.HEIGHT,.002f)
    }
    @Test fun everyConsoleHasDistinctUsableProfiles(){
        val ids=com.example.pocketlauncher.ui.home.emptySystems.map{it.shortName}.toSet()
        assertEquals(ids,CollectorProfiles.supported)
        for(id in ids){
            for(view in CollectorView.entries){
                val model=MuseumMeshes.forView(id,view)
                assertTrue(model.width>0f&&model.height>0f)
                assertTrue(model.faces.all{it.normal.dot(it.normal)>.99f})
                assertTrue(model.faces.flatMap{it.vertices}.all{v->v.x.isFinite()&&v.y.isFinite()&&v.z.isFinite()})
                assertEquals(if(view==CollectorView.BOX)3 else 2,model.labels.size)
                assertEquals(1f,model.labels.first{it.side==CaseSide.FRONT}.normal.rotated(0f,0f).z,.001f)
                assertEquals(1f,model.labels.first{it.side==CaseSide.BACK}.normal.rotated(180f,0f).z,.001f)
            }
            assertEquals(CollectorProfiles.forSystem(id).boxAspect,MuseumMeshes.forView(id,CollectorView.BOX).width,.001f)
        }
        assertTrue(MuseumMeshes.forView("GBA",CollectorView.MEDIA).width>1.5f)
        assertTrue(MuseumMeshes.forView("NES",CollectorView.MEDIA).width<1f)
        assertEquals("Disc",CollectorProfiles.viewName("PS1",CollectorView.MEDIA))
        assertEquals("Jewel case",CollectorProfiles.viewName("PS1",CollectorView.BOX))
    }

    @Test fun cartridgeLabelPlanesStayInsideMouldAndDiscHasActualHole(){
        for(id in CollectorProfiles.supported-"PS1"){
            val model=MuseumMeshes.forView(id,CollectorView.MEDIA)
            val profile=CollectorProfiles.forSystem(id)
            assertTrue(model.faces.all{face->
                val v=face.vertices
                val center=Vec3(v.map{it.x}.average().toFloat(),v.map{it.y}.average().toFloat(),v.map{it.z}.average().toFloat())
                face.normal.dot(center)>0f
            })
            assertTrue(model.labels.flatMap{it.corners}.all{v->
                kotlin.math.abs(v.x)<model.width/2-.017f&&kotlin.math.abs(v.y)<model.height/2-.017f&&
                    kotlin.math.abs(v.x)+kotlin.math.abs(v.y)<model.width/2+model.height/2-.034f-profile.corner
            })
        }
        val disc=MuseumMeshes.disc()
        val points=disc.faces.flatMap{it.vertices}
        assertTrue(points.all{it.x*it.x+it.y*it.y>=.063f*.063f})
        assertEquals(.022f,points.maxOf{it.z}-points.minOf{it.z},.001f)
        assertTrue(disc.faces.filter{it.material==Material.SEAM}.all{f->
            val v=f.vertices.first()
            f.normal.dot(Vec3(v.x,v.y,0f))<0f
        })
        assertTrue(disc.faces.any{it.normal.z>.99f})
        assertTrue(disc.faces.any{it.normal.z<-.99f})
    }
}

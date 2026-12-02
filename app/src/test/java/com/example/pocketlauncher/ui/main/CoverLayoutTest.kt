package com.example.pocketlauncher.ui.main
import com.example.pocketlauncher.ui.museum.CoverLayout
import org.junit.Assert.*
import org.junit.Test

class CoverLayoutTest {
    @Test fun coversFillWithoutDistortion(){
        val w=CoverLayout.WIDTH.toFloat()
        val h=(CoverLayout.HEIGHT-CoverLayout.BANNER).toFloat()
        val top=CoverLayout.BANNER.toFloat()
        for((sw,sh) in listOf(500 to 500,300 to 450,640 to 400,100 to 900,900 to 100)){
            val p=CoverLayout.fill(sw,sh,w,h,top)
            assertTrue(p.left<=.001f)
            assertTrue(p.right>=w-.001f)
            assertTrue(p.top<=top+.001f)
            assertTrue(p.bottom>=top+h-.001f)
            assertEquals(sw.toFloat()/sh,(p.right-p.left)/(p.bottom-p.top),.001f)
            assertEquals(w/2f,(p.left+p.right)/2f,.001f)
            assertEquals(top+h/2f,(p.top+p.bottom)/2f,.001f)
        }
    }
}

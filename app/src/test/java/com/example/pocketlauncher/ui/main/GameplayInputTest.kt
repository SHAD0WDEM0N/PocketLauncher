package com.example.pocketlauncher.ui.main
import com.example.pocketlauncher.engine.*
import org.junit.Assert.*
import org.junit.Test
class GameplayInputTest {
    @Test fun heldKeysAndMotion(){
        val state=GameplayInput()
        state.key(1,21,64,true)
        state.axes(1,0,0)
        assertEquals(64,state.mask())
        state.axes(1,16,128)
        assertEquals(80,state.mask())
        state.key(1,21,64,false)
        assertEquals(16,state.mask())
        state.axes(1,0,0)
        assertEquals(0,state.mask())
    }
    @Test fun multipleSourcesAndOpposites(){
        val state=GameplayInput()
        state.key(1,21,64,true);state.key(2,21,64,true)
        state.key(1,21,64,false);assertEquals(64,state.mask())
        state.axes(3,128,0);assertEquals(0,state.mask())
        state.clear();assertEquals(0,state.mask())
    }
    @Test fun resamplerMaintainsRateAndStereo(){
        val r=StereoResampler(32768,48000)
        var frames=0
        repeat(64){
            val output=r.process(ShortArray(1024){if(it%2==0)1200 else -1200})
            frames+=output.size/2
            assertTrue(output.indices.all{output[it].toInt()==if(it%2==0)1200 else -1200})
        }
        assertEquals(48000,frames)
    }
}

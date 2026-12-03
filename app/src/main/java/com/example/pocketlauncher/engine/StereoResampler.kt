package com.example.pocketlauncher.engine

/** Stateful stereo linear interpolation. Preserve phase and last sample across batches. */
class StereoResampler(private val inputRate:Int,private val outputRate:Int){
    private var phase=0L
    private var previousL=0
    private var previousR=0
    private var initialized=false
    init{require(inputRate>0&&outputRate>0)}
    fun process(samples:ShortArray):ShortArray{
        require(samples.size%2==0)
        if(inputRate==outputRate)return samples
        val out=ShortArray(((samples.size.toLong()*outputRate/inputRate)+8).toInt())
        var n=0
        for(i in samples.indices step 2){
            val l=samples[i].toInt();val r=samples[i+1].toInt()
            if(!initialized){previousL=l;previousR=r;initialized=true}
            while(phase<outputRate){
                val fraction=phase.toDouble()/outputRate
                out[n++]=(previousL+(l-previousL)*fraction).toInt().toShort()
                out[n++]=(previousR+(r-previousR)*fraction).toInt().toShort()
                phase+=inputRate
            }
            phase-=outputRate
            previousL=l;previousR=r
        }
        return out.copyOf(n)
    }
}

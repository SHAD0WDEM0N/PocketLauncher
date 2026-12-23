package com.example.pocketlauncher.engine

/** DS screen layouts. The numbers are stored in preferences and passed to the native host. */
object NdsScreens {
    const val DEFAULT=1
    /** Core input the DS does not have, reused as the remappable "Switch screens" action (R2 by default). */
    const val SWITCH_TARGET=13
    /** The DS buttons end at R; higher bits never reach the core. */
    const val CORE_BUTTONS=0x0FFF
    private val labels=listOf("Stacked","Side by side","Big top, small touch","Top screen full","Touch screen full","Big touch, small top")
    private val sequence=listOf(1,2,5,3,4,0)
    fun valid(layout:Int)=if(layout in labels.indices)layout else DEFAULT
    fun label(layout:Int)=labels[valid(layout)]
    /** Menu order, which is also the order the switch button steps through. */
    val order:List<Int> get()=sequence
    const val ALL=0x3F
    /** At least two layouts must stay ticked, or the button would do nothing. */
    fun validCycle(mask:Int)=if(Integer.bitCount(mask and ALL)>=2)mask and ALL else ALL
    fun inCycle(mask:Int,layout:Int)=validCycle(mask) and (1 shl layout)!=0
    fun toggle(mask:Int,layout:Int):Int{
        val next=validCycle(mask) xor (1 shl valid(layout))
        return if(Integer.bitCount(next)>=2)next else validCycle(mask)
    }
    /** The next ticked layout after the current one, whether or not the current one is ticked. */
    fun next(layout:Int,mask:Int=ALL):Int{
        val start=sequence.indexOf(valid(layout))
        return (1..sequence.size).map{sequence[(start+it)%sequence.size]}.first{inCycle(mask,it)}
    }
}

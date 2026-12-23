package com.example.pocketlauncher.engine

/** DS screen layouts. The numbers are stored in preferences and passed to the native host. */
object NdsScreens {
    const val DEFAULT=1
    /** Core input the DS does not have, reused as the remappable "Switch screens" action (R2 by default). */
    const val SWITCH_TARGET=13
    /** The DS buttons end at R; higher bits never reach the core. */
    const val CORE_BUTTONS=0x0FFF
    private val labels=listOf("Stacked","Side by side","Big top, small touch","Top screen full","Touch screen full","Big touch, small top")
    private val order=listOf(1,2,5,3,4,0)
    fun valid(layout:Int)=if(layout in labels.indices)layout else DEFAULT
    fun label(layout:Int)=labels[valid(layout)]
    fun next(layout:Int)=order[(order.indexOf(valid(layout))+1)%order.size]
}

package com.example.pocketlauncher.engine

/** DS screen layout, plus which screen takes the first or larger position. */
data class NdsView(val layout:Int,val swapped:Boolean)

object NdsScreens {
    /** Core inputs the DS does not have, reused as remappable actions (L2 and R2 by default). */
    const val LAYOUT_TARGET=12
    const val SWAP_TARGET=13
    /** The DS buttons end at R; higher bits never reach the core. */
    const val CORE_BUTTONS=0x0FFF
    const val STACKED=0
    const val SIDE_BY_SIDE=1
    const val BIG_AND_SMALL=2
    const val ONE_SCREEN=3
    val DEFAULT=NdsView(SIDE_BY_SIDE,false)
    private val labels=listOf("Stacked","Side by side","One big, one small","One screen full")
    fun valid(layout:Int)=if(layout in labels.indices)layout else DEFAULT.layout
    fun layoutLabel(layout:Int)=labels[valid(layout)]
    fun screenLabel(view:NdsView)=when(valid(view.layout)){
        STACKED->if(view.swapped)"Touch screen above" else "Top screen above"
        SIDE_BY_SIDE->if(view.swapped)"Touch screen left" else "Top screen left"
        BIG_AND_SMALL->if(view.swapped)"Touch screen big" else "Top screen big"
        else->if(view.swapped)"Touch screen" else "Top screen"
    }
    fun nextLayout(view:NdsView)=view.copy(layout=(valid(view.layout)+1)%labels.size)
    fun swap(view:NdsView)=view.copy(swapped=!view.swapped)
    /** The number the native host understands. */
    fun nativeValue(view:NdsView)=valid(view.layout)*2+(if(view.swapped)1 else 0)
    /** Carries over the single number stored by 0.35.0 and 0.36.0. */
    fun fromOld(old:Int)=when(old){
        0->NdsView(STACKED,false);2->NdsView(BIG_AND_SMALL,false);3->NdsView(ONE_SCREEN,false)
        4->NdsView(ONE_SCREEN,true);5->NdsView(BIG_AND_SMALL,true);else->DEFAULT
    }
}

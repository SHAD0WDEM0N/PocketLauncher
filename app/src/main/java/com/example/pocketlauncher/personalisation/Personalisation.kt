package com.example.pocketlauncher.personalisation

import com.example.pocketlauncher.apps.AndroidApp
import com.example.pocketlauncher.apps.DashboardItem

enum class PocketAccent(val label:String){
    OCEAN("Ocean blue"), MINT("Mint green"), AMBER("Amber"), VIOLET("Violet"), ROSE("Rose");
    companion object{fun fromStored(value:String?)=entries.firstOrNull{it.name==value}?:OCEAN}
}
enum class SystemArtStyle(val label:String){
    COLOUR("Colour hardware"), OUTLINE("Modern outline"), PIXEL("Classic pixel");
    companion object{fun fromStored(value:String?)=entries.firstOrNull{it.name==value}?:COLOUR}
}
sealed interface HomeCard{
    val key:String
    val title:String
    data class Builtin(val item:DashboardItem):HomeCard{
        override val key=HomeLayout.key(item)
        override val title get()=item.title
    }
    data class Shortcut(val app:AndroidApp):HomeCard{
        override val key=HomeLayout.appKey(app.id)
        override val title get()=app.label
    }
}

/** Stable typed keys, never positions: renamed/reordered Android apps keep their shortcuts. */
data class HomeLayout(
    val order:List<String> = defaultOrder,
    val hidden:Set<DashboardItem> = emptySet()
){
    companion object{
        const val MAX_PINS=12
        fun key(item:DashboardItem)="builtin:"+item.name
        fun appKey(id:String)="app:$id"
        val defaultOrder get()=DashboardItem.entries.map{key(it)}
        val optional=setOf(DashboardItem.SETTINGS,DashboardItem.RECENT)
        fun builtin(id:String)=DashboardItem.entries.firstOrNull{id==key(it)}
        fun pinId(key:String)=key.takeIf{it.startsWith("app:")}?.removePrefix("app:")
            ?.takeIf{it.length in 3..512&&it.count{c->c=='/'}==1&&it.none{c->c.isWhitespace()||c.isISOControl()}&&it.substringBefore('/').isNotEmpty()&&it.substringAfter('/').isNotEmpty()}
    }
    fun normalised():HomeLayout{
        val valid=order.distinct().filter{builtin(it)!=null||pinId(it)!=null}
        val acceptedPins=valid.mapNotNull{pinId(it)}.take(MAX_PINS).toSet()
        val canonical=valid.filter{builtin(it)!=null||pinId(it)?.let{pin->pin in acceptedPins}==true}
        return copy(order=canonical+(defaultOrder-canonical.toSet()),hidden=hidden.intersect(optional))
    }
    val pins:List<String> get()=normalised().order.mapNotNull{pinId(it)}
    fun visible(apps:List<AndroidApp>,hiddenApps:Set<String>):List<HomeCard>{
        val layout=normalised()
        val installed=apps.associateBy{it.id}
        return layout.order.mapNotNull{key->
            val item=builtin(key)
            if(item!=null){if(item in layout.hidden)null else HomeCard.Builtin(item)}
            else pinId(key)?.let{installed[it]}?.takeUnless{it.id in hiddenApps}?.let{HomeCard.Shortcut(it)}
        }
    }
    fun togglePin(id:String):HomeLayout{
        val layout=normalised()
        val key=appKey(id)
        if(pinId(key)==null)return layout
        return if(key in layout.order)layout.copy(order=layout.order-key)
        else if(layout.pins.size>=MAX_PINS)layout else layout.copy(order=layout.order+key)
    }
    fun toggleBuiltin(item:DashboardItem):HomeLayout{
        val layout=normalised()
        if(item !in optional)return layout
        return layout.copy(hidden=if(item in layout.hidden)layout.hidden-item else layout.hidden+item)
    }
    fun move(key:String,delta:Int):HomeLayout{
        val layout=normalised()
        val from=layout.order.indexOf(key)
        if(from<0)return layout
        val to=(from+delta).coerceIn(0,layout.order.lastIndex)
        if(from==to)return layout
        return layout.copy(order=layout.order.toMutableList().apply{add(to,removeAt(from))})
    }
    fun resetOrder():HomeLayout=normalised().let{it.copy(order=defaultOrder+it.pins.map{pin->appKey(pin)},hidden=emptySet())}
}
data class Personalisation(
    val home:HomeLayout=HomeLayout(),
    val accent:PocketAccent=PocketAccent.OCEAN,
    val animate:Boolean=true,
    val systemArt:SystemArtStyle=SystemArtStyle.COLOUR,
    val storeMode:StoreMode=StoreMode.AUTO,
    val managedStoreId:String?=null
)

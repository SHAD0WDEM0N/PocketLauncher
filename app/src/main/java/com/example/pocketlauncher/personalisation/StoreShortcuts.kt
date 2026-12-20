package com.example.pocketlauncher.personalisation

import com.example.pocketlauncher.apps.AndroidApp

enum class StoreMode(val label:String,val packageName:String?=null){
    AUTO("Automatic detection"),
    PLAY("Google Play Store","com.android.vending"),
    AURORA("Aurora Store","com.aurora.store"),
    OFF("Disabled");
    companion object{
        fun fromStored(value:String?)=entries.firstOrNull{it.name==value}?:AUTO
    }
}

/**
 * A managed store pin uses an ordinary component key, so reordering and launching
 * are identical to manual pins. Only pins created by this policy may be replaced.
 */
object StoreShortcuts{
    private val supported=setOf(StoreMode.PLAY.packageName,StoreMode.AURORA.packageName)
    fun isStoreId(id:String)=HomeLayout.pinId(HomeLayout.appKey(id))==id&&id.substringBefore('/') in supported
    fun selected(value:Personalisation,apps:List<AndroidApp>,hidden:Set<String>,preferredPackage:String?):AndroidApp?{
        if(value.storeMode==StoreMode.OFF)return null
        val candidates=apps.filter{it.packageName in supported&&it.id !in hidden}
        fun pick(pkg:String?):AndroidApp?{
            val matching=candidates.filter{it.packageName==pkg}
            // Keep an already pinned launch component when the package exposes aliases.
            return matching.firstOrNull{it.id in value.home.pins}?:matching.firstOrNull()
        }
        return if(value.storeMode==StoreMode.AUTO)pick(preferredPackage)?:pick(StoreMode.PLAY.packageName)?:pick(StoreMode.AURORA.packageName)
        else pick(value.storeMode.packageName)
    }
    fun reconcile(value:Personalisation,apps:List<AndroidApp>,hidden:Set<String>,preferredPackage:String?):Personalisation{
        val layout=value.home.normalised()
        val previous=value.managedStoreId?.takeIf{isStoreId(it)&&it in layout.pins}
        val target=selected(value,apps,hidden,preferredPackage)?.id
        if(previous!=null&&(target==previous||
            (target==null&&value.storeMode!=StoreMode.OFF&&
                (value.storeMode==StoreMode.AUTO||value.storeMode.packageName==previous.substringBefore('/'))))){
            // A temporarily absent or hidden store has no visible card but retains its slot.
            return value.copy(home=layout,managedStoreId=previous)
        }
        val previousKey=previous?.let{HomeLayout.appKey(it)}
        val originalPosition=previousKey?.let{layout.order.indexOf(it)}?:-1
        var order=layout.order.filter{it!=previousKey}
        val nextKey=target?.let{HomeLayout.appKey(it)}
        var managed:String?=null
        // A manual pin is never converted to a managed pin or removed on a mode change.
        if(nextKey!=null&&nextKey !in order&&order.count{HomeLayout.pinId(it)!=null}<HomeLayout.MAX_PINS){
            order=order.toMutableList().apply{add(if(originalPosition>=0)originalPosition.coerceAtMost(size) else size,nextKey)}
            managed=target
        }
        return value.copy(home=layout.copy(order=order),managedStoreId=managed)
    }
    /** Respect an explicit unpin even if the next app scan sees the same store. */
    fun unpin(value:Personalisation,id:String,apps:List<AndroidApp>,hidden:Set<String>,preferredPackage:String?):Personalisation{
        val selected=selected(value,apps,hidden,preferredPackage)?.id
        val disable=id==value.managedStoreId||id==selected
        val next=value.home.togglePin(id)
        val staleManaged=value.managedStoreId?.takeIf{disable&&it!=id&&isStoreId(it)&&it in next.pins}
        return value.copy(home=if(staleManaged!=null)next.togglePin(staleManaged) else next,
            storeMode=if(disable)StoreMode.OFF else value.storeMode,
            managedStoreId=if(disable)null else value.managedStoreId)
    }
}

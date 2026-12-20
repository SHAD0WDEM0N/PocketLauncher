package com.example.pocketlauncher.personalisation

import android.content.Context
import com.example.pocketlauncher.apps.DashboardItem

object PersonalisationPreferences{
    private const val NAME="launcher_personalisation"
    fun load(context:Context):Personalisation{
        val prefs=context.getSharedPreferences(NAME,Context.MODE_PRIVATE)
        val order=prefs.getString("home_order",null)?.split('\n')?:HomeLayout.defaultOrder
        val hidden=prefs.getStringSet("hidden_cards",emptySet()).orEmpty().mapNotNull{value->
            DashboardItem.entries.firstOrNull{it.name==value}
        }.toSet()
        return Personalisation(HomeLayout(order,hidden).normalised(),
            PocketAccent.fromStored(prefs.getString("accent",null)),
            prefs.getBoolean("animate",true),
            SystemArtStyle.fromStored(prefs.getString("system_art",null)).let{
                // Phase 2.13's default outline art is replaced, but a Classic pixel choice is retained.
                if(prefs.getInt("art_revision",1)<2&&it==SystemArtStyle.OUTLINE)SystemArtStyle.COLOUR else it
            },
            StoreMode.fromStored(prefs.getString("store_mode",null)),
            prefs.getString("managed_store",null)?.takeIf{StoreShortcuts.isStoreId(it)})
    }
    fun save(context:Context,value:Personalisation){
        val home=value.home.normalised()
        context.getSharedPreferences(NAME,Context.MODE_PRIVATE).edit()
            .putString("home_order",home.order.joinToString("\n"))
            .putStringSet("hidden_cards",home.hidden.map{it.name}.toSet())
            .putString("accent",value.accent.name).putBoolean("animate",value.animate)
            .putString("system_art",value.systemArt.name).putInt("art_revision",2)
            .putString("store_mode",value.storeMode.name).putString("managed_store",value.managedStoreId).apply()
    }
}

package com.example.pocketlauncher.apps

import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp

/** Component identity survives renames. No Android objects or bitmaps in the navigation state. */
data class AndroidApp(
    val packageName:String,
    val activityName:String,
    val label:String,
    val detectedGame:Boolean,
    val revision:Long=0
) {
    val id:String get()="$packageName/$activityName"
}

enum class DashboardItem(val title:String) { RETRO("Retro"), APPS("Games & apps"), SETTINGS("Settings"), RECENT("Recently played") }
enum class AppTab(val title:String) { ALL("All"), GAMES("Games"), APPS("Apps"), FAVOURITES("Favourites"), HIDDEN("Hidden") }

data class AppPreferences(
    val favourites:Set<String> = emptySet(),
    val hidden:Set<String> = emptySet(),
    val markedGames:Set<String> = emptySet(),
    val markedApps:Set<String> = emptySet()
) {
    fun isGame(app:AndroidApp):Boolean=when(app.id){
        in markedGames->true
        in markedApps->false
        else->app.detectedGame
    }
    fun toggleFavourite(id:String)=copy(favourites=if(id in favourites)favourites-id else favourites+id)
    fun toggleHidden(id:String)=copy(hidden=if(id in hidden)hidden-id else hidden+id)
    fun classify(id:String,game:Boolean?)=copy(
        markedGames=(markedGames-id)+(if(game==true)setOf(id) else emptySet()),
        markedApps=(markedApps-id)+(if(game==false)setOf(id) else emptySet())
    )
}

enum class AppOption { FAVOURITE, HIDE, MARK_GAME, MARK_APP, AUTO_CATEGORY }
sealed interface AndroidAction {
    data class Launch(val app:AndroidApp):AndroidAction
    data class Manage(val app:AndroidApp):AndroidAction
    data object Settings:AndroidAction
    data object HomeRole:AndroidAction
    data object Refresh:AndroidAction
}

object AndroidAppLibrary {
    const val COLUMNS=4

    /** Distance in pixels needed to reveal the selected row, not jump to the next page. */
    fun revealDelta(targetIndex:Int,anchorIndex:Int,anchorTop:Int,rowHeight:Int,rowSpacing:Int,
                    viewportTop:Int,viewportBottom:Int):Int {
        if(rowHeight<=0||viewportBottom<=viewportTop)return 0
        val top=anchorTop+(targetIndex/COLUMNS-anchorIndex/COLUMNS)*(rowHeight+rowSpacing)
        val bottom=top+rowHeight
        // An unusually short viewport cannot show a full tile: align its leading edge.
        return when{
            rowHeight>viewportBottom-viewportTop->top-viewportTop
            top<viewportTop->top-viewportTop
            bottom>viewportBottom->bottom-viewportBottom
            else->0
        }
    }
    /** Frame-rate-independent easing; cap catch-up speed to avoid skipped rows on slow devices. */
    fun scrollStep(delta:Int,rowPitch:Int,seconds:Float):Float{
        if(delta==0||rowPitch<=0)return 0f
        val dt=seconds.coerceIn(0f,1f/30f)
        if(dt==0f)return 0f
        val distance=abs(delta).toFloat()
        val ease=distance*(1f-exp(-24f*dt))
        val step=minOf(distance,maxOf(1f,minOf(ease,rowPitch*12f*dt)))
        return if(delta<0)-step else step
    }
    fun ordered(apps:List<AndroidApp>)=apps.distinctBy{it.id}.sortedWith(
        compareBy<AndroidApp>{it.label.lowercase(Locale.ROOT)}.thenBy{it.id})
    fun filter(ordered:List<AndroidApp>,prefs:AppPreferences,tab:AppTab)=ordered.filter{app->
        if(tab==AppTab.HIDDEN)app.id in prefs.hidden
        else app.id !in prefs.hidden && when(tab){
            AppTab.ALL->true
            AppTab.GAMES->prefs.isGame(app)
            AppTab.APPS->!prefs.isGame(app)
            AppTab.FAVOURITES->app.id in prefs.favourites
            AppTab.HIDDEN->false
        }
    }
    /** Preserve component selection on refresh; clamp if an app disappears or is hidden. */
    fun retain(old:List<AndroidApp>,index:Int,next:List<AndroidApp>):Int{
        val id=old.getOrNull(index)?.id
        return next.indexOfFirst{it.id==id}.takeIf{it>=0}?:index.coerceIn(0,(next.size-1).coerceAtLeast(0))
    }
    fun move(index:Int,count:Int,x:Int,y:Int):Int{
        if(count<=0)return 0
        val safe=index.coerceIn(0,count-1)
        // A phone-like catalogue has real boundaries, rather than wrapping across the whole list.
        return if(y==0)(safe+x).coerceIn(0,count-1)
        else {
            val row=safe/COLUMNS
            val rows=(count+COLUMNS-1)/COLUMNS
            val target=(row+y).coerceIn(0,rows-1)
            if(target==row)safe else (target*COLUMNS+safe%COLUMNS).coerceAtMost(count-1)
        }
    }
}

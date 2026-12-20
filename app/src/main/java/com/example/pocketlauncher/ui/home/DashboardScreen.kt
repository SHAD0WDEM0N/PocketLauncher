package com.example.pocketlauncher.ui.home

import android.graphics.Bitmap
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pocketlauncher.PocketUiState
import com.example.pocketlauncher.R
import com.example.pocketlauncher.apps.AndroidApp
import com.example.pocketlauncher.apps.AndroidAppCatalog
import com.example.pocketlauncher.apps.AndroidAppLibrary
import com.example.pocketlauncher.apps.AppTab
import com.example.pocketlauncher.apps.DashboardItem
import com.example.pocketlauncher.theme.LocalPocketPalette
import com.example.pocketlauncher.theme.LocalPocketPersonalisation
import com.example.pocketlauncher.personalisation.HomeCard
import com.example.pocketlauncher.theme.PocketFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/** Minimal smooth vector glyphs; use theme-aware outline colours, not pixel-art scaling. */
@Composable
private fun DashboardGlyph(item:DashboardItem,modifier:Modifier){
    val palette=LocalPocketPalette.current
    val id=when(item){
        DashboardItem.RETRO->R.drawable.dashboard_outline_retro
        DashboardItem.APPS->R.drawable.dashboard_outline_apps
        DashboardItem.SETTINGS->R.drawable.dashboard_outline_settings
        DashboardItem.RECENT->R.drawable.dashboard_outline_recent
    }
    val light=palette.background==Color.White
    val tint=if(item==DashboardItem.APPS){
        if(light)Color(0xFF24796F) else Color(0xFF8ACBC2)
    }else{
        if(light)Color(0xFF526680) else Color(0xFFB8C9DF)
    }
    Box(modifier,contentAlignment=Alignment.Center){
        Image(
            painter=painterResource(id),
            contentDescription=null,
            modifier=Modifier.fillMaxSize(.78f),
            colorFilter=ColorFilter.tint(tint)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DashboardPanel(state:PocketUiState,unit:Float,modifier:Modifier,onChoice:(HomeCard)->Unit,onFocus:(HomeCard)->Unit){
    val palette=LocalPocketPalette.current
    val retroCount=state.systems.sumOf{it.games.size}
    val appCount=state.androidApps.count{it.id !in state.appPreferences.hidden}
    val recent=remember(state.systems,state.gameHistory,state.androidApps,state.appPreferences,state.nativeUsage,state.resumeStates){state.recentEntries}
    val items=state.dashboardCards
    val selected=state.homeSelection
    val animate=state.personalisation.animate
    val selectedIndex=items.indexOfFirst{it.key==selected.key}.coerceAtLeast(0)
    val lastStart=(items.size-3).coerceAtLeast(0)
    val list=rememberLazyListState(initialFirstVisibleItemIndex=(selectedIndex-2).coerceIn(0,lastStart))
    val dragging by list.interactionSource.collectIsDraggedAsState()
    var touchSession by remember(list){mutableStateOf(false)}
    val latestFocus=rememberUpdatedState(onFocus)
    val latestIndex=rememberUpdatedState(selectedIndex)
    LaunchedEffect(dragging,list.isScrollInProgress){
        if(dragging)touchSession=true
        else if(touchSession&&!list.isScrollInProgress){
            withFrameNanos{}
            val layout=list.layoutInfo
            val visible=layout.visibleItemsInfo.filter{it.offset>=layout.viewportStartOffset&&
                it.offset+it.size<=layout.viewportEndOffset+1}
            if(visible.none{it.index==latestIndex.value}){
                visible.minByOrNull{abs(it.index-latestIndex.value)}?.index?.let{items.getOrNull(it)}?.let(latestFocus.value)
            }
            touchSession=false
        }
    }
    // Always keep three full-size cards in view at rest. The fourth is reachable
    // via controller navigation or a touch swipe, even with no game history.
    LaunchedEffect(selected.key,items.map{it.key},animate){
        snapshotFlow{list.layoutInfo.visibleItemsInfo}.first{it.isNotEmpty()}
        val layout=list.layoutInfo
        val fullyVisible=layout.visibleItemsInfo.any{it.index==selectedIndex&&
            it.offset>=layout.viewportStartOffset&&it.offset+it.size<=layout.viewportEndOffset+1}
        if(!fullyVisible&&!dragging){
            val start=if(selectedIndex<list.firstVisibleItemIndex)selectedIndex else selectedIndex-2
            if(animate)list.animateScrollToItem(start.coerceIn(0,lastStart))
            else list.scrollToItem(start.coerceIn(0,lastStart))
        }
    }
    BoxWithConstraints(modifier,contentAlignment=Alignment.Center){
        val gap=(10*unit).dp
        val w=(maxWidth-gap*2)/3
        val h=minOf(maxHeight*.79f,(188*unit).dp)
        Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally){
            LazyRow(state=list,flingBehavior=rememberSnapFlingBehavior(lazyListState=list),
                modifier=Modifier.fillMaxWidth().height(h),
                horizontalArrangement=Arrangement.spacedBy(gap,Alignment.CenterHorizontally)){
                items(items,key={it.key}){item->
                    val focused=item.key==selected.key
                    Column(Modifier.width(w).fillMaxHeight().pixelPanel(palette,focused).clickable{onChoice(item)}
                        .padding(horizontal=(5*unit).dp,vertical=(8*unit).dp),
                        verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
                        val iconSize=minOf((110*unit).dp,h*.58f,w*.74f)
                        when(item){
                            is HomeCard.Builtin->DashboardGlyph(item.item,Modifier.size(iconSize))
                            is HomeCard.Shortcut->AppIcon(item.app,Modifier.size(iconSize*.78f))
                        }
                        Spacer(Modifier.height((5*unit).dp))
                        Text(item.title,color=if(focused)palette.accent else palette.text,fontFamily=PocketFontFamily,fontWeight=FontWeight.SemiBold,
                            fontSize=(13*unit).sp,maxLines=2,textAlign=TextAlign.Center)
                        Spacer(Modifier.height((4*unit).dp))
                        val subtitle=when(item){
                            is HomeCard.Shortcut->"Pinned app"
                            is HomeCard.Builtin->when(item.item){
                            DashboardItem.RETRO->if(retroCount==0)"ROM collection" else "$retroCount games"
                            DashboardItem.APPS->if(state.appsLoading&&state.androidApps.isEmpty())"Discovering…" else "$appCount installed"
                            DashboardItem.SETTINGS->"Device settings"
                            DashboardItem.RECENT->if(recent.isEmpty())"No games yet" else "${recent.size} "+if(recent.size==1)"game" else "games"
                            }
                        }
                        Text(subtitle,color=palette.muted,fontSize=(11*unit).sp,textAlign=TextAlign.Center,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                }
            }
            Spacer(Modifier.height((8*unit).dp))
            Row(horizontalArrangement=Arrangement.spacedBy((4*unit).dp)){
                items.forEach{item->
                    Box(Modifier.size((if(item.key==selected.key)14*unit else 6*unit).dp,(3*unit).dp)
                        .background(if(item.key==selected.key)palette.accent else palette.border))
                }
            }
        }
    }
}

// Keep package resource decoding off the render thread, with a small bounded worker pool.
private val appIconDispatcher=Dispatchers.IO.limitedParallelism(3)

@Composable
internal fun AppIcon(app:AndroidApp,modifier:Modifier){
    val context=LocalContext.current.applicationContext
    val palette=LocalPocketPalette.current
    // A new component or package revision gets a fresh state, never the old tile's icon.
    key(app.id,app.revision){
        val cached=remember(app.id,app.revision){AndroidAppCatalog.cachedIcon(app)}
        val bitmap by produceState<Bitmap?>(cached,app.id,app.revision){
            if(value==null)value=withContext(appIconDispatcher){AndroidAppCatalog.icon(context,app)}
        }
        val rendered=remember(bitmap){bitmap?.asImageBitmap()}
        Box(modifier,contentAlignment=Alignment.Center){
            rendered?.let{Image(bitmap=it,contentDescription=null,modifier=Modifier.fillMaxSize())}
                ?:Box(Modifier.fillMaxSize().background(palette.surfaceAlt),contentAlignment=Alignment.Center){
                    Text(app.label.take(1).uppercase(),color=palette.text,fontWeight=FontWeight.Bold)
                }
        }
    }
}

private data class GridFocus(val index:Int,val count:Int,val id:String?)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AndroidAppsPanel(state:PocketUiState,unit:Float,modifier:Modifier,
                     onTab:(AppTab)->Unit,onOpen:(String)->Unit,onManage:(String)->Unit,onFocus:(String)->Unit){
    val palette=LocalPocketPalette.current
    val context=LocalContext.current.applicationContext
    val entries=remember(state.androidApps,state.appPreferences,state.appTab){state.visibleAndroidApps}
    // Re-enter near the remembered selection; changing a filter intentionally starts at the top.
    val gridState=key(state.appTab){
        rememberLazyGridState(initialFirstVisibleItemIndex=(state.appIndex/AndroidAppLibrary.COLUMNS)*AndroidAppLibrary.COLUMNS)
    }
    val selected=rememberUpdatedState(state.appIndex)
    val favourites=state.appPreferences.favourites
    val pins=state.personalisation.home.pins.toSet()
    val animate=LocalPocketPersonalisation.current.animate
    val latestOpen=rememberUpdatedState(onOpen)
    val latestManage=rememberUpdatedState(onManage)
    val latestFocus=rememberUpdatedState(onFocus)
    val target=rememberUpdatedState(GridFocus(state.appIndex,entries.size,entries.getOrNull(state.appIndex)?.id))
    val dragging by gridState.interactionSource.collectIsDraggedAsState()
    var touchSession by remember(gridState){mutableStateOf(false)}
    val touchActive=rememberUpdatedState(dragging||touchSession)

    // Do not pull the catalogue back to the old controller selection while a finger is scrolling.
    // When the touch/fling finishes, focus a visible tile without opening it.
    LaunchedEffect(gridState,dragging,gridState.isScrollInProgress){
        if(dragging)touchSession=true
        else if(touchSession&&!gridState.isScrollInProgress){
            withFrameNanos{}
            if(!gridState.isScrollInProgress){
                val layout=gridState.layoutInfo
                val fullyVisible=layout.visibleItemsInfo.filter{
                    it.offset.y>=layout.viewportStartOffset && it.offset.y+it.size.height<=layout.viewportEndOffset
                }
                val candidates=fullyVisible.ifEmpty{layout.visibleItemsInfo}
                if(candidates.none{it.index==selected.value}){
                    candidates.minByOrNull{abs(it.index-selected.value)}?.key?.let{key->
                        (key as? String)?.let(latestFocus.value)
                    }
                }
                touchSession=false
            }
        }
    }

    // One frame-driven scroll owner. New controller targets are read in place, not by
    // cancelling/restarting a tween every key repeat. A user drag can preempt the owner.
    LaunchedEffect(gridState,unit,animate){
        var follower:Job?=null
        snapshotFlow{target.value to touchActive.value}.collect{(request,touch)->
            if(touch||request.index !in 0 until request.count)return@collect
            if(follower?.isActive==true)return@collect
            follower=launch {
                snapshotFlow{gridState.layoutInfo}.first{
                    it.totalItemsCount==target.value.count&&it.visibleItemsInfo.isNotEmpty()
                }
                if(touchActive.value)return@launch
                gridState.scroll {
                    var lastFrame=0L
                    while(true){
                        val now=withFrameNanos{it}
                        val current=target.value
                        if(touchActive.value||current.index !in 0 until current.count)break
                        val layout=gridState.layoutInfo
                        val anchor=layout.visibleItemsInfo.firstOrNull()
                        if(anchor==null||layout.totalItemsCount!=current.count){
                            lastFrame=now
                            continue
                        }
                        val delta=AndroidAppLibrary.revealDelta(current.index,anchor.index,anchor.offset.y,
                            anchor.size.height,layout.mainAxisItemSpacing,layout.viewportStartOffset,layout.viewportEndOffset)
                        if(delta==0||delta>0&&!gridState.canScrollForward||delta<0&&!gridState.canScrollBackward)break
                        val elapsed=if(lastFrame==0L)1f/60f else (now-lastFrame)/1_000_000_000f
                        lastFrame=now
                        val step=if(animate)AndroidAppLibrary.scrollStep(delta,anchor.size.height+layout.mainAxisItemSpacing,elapsed) else delta.toFloat()
                        if(step!=0f)scrollBy(step)
                    }
                }
            }
        }
    }

    // Load a small window around the visible row in the background, so upcoming
    // icons are already in memory. Cancel stale work when the user moves quickly.
    LaunchedEffect(gridState,entries){
        snapshotFlow{gridState.firstVisibleItemIndex/AndroidAppLibrary.COLUMNS}.collectLatest{row->
            val start=((row-1)*AndroidAppLibrary.COLUMNS).coerceAtLeast(0).coerceAtMost(entries.size)
            val end=((row+4)*AndroidAppLibrary.COLUMNS).coerceAtMost(entries.size)
            withContext(appIconDispatcher){
                for(app in entries.subList(start,end.coerceAtLeast(start))){
                    ensureActive()
                    if(AndroidAppCatalog.cachedIcon(app)==null)AndroidAppCatalog.icon(context,app)
                }
            }
        }
    }
    Column(modifier.padding(top=(7*unit).dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Text("Games & apps",fontFamily=PocketFontFamily,fontSize=(16*unit).sp,color=palette.text)
            Spacer(Modifier.weight(1f))
            Text(if(state.appsLoading)"Refreshing…" else "${entries.size} installed",color=palette.muted,fontSize=(10*unit).sp)
        }
        Spacer(Modifier.height((5*unit).dp))
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy((3*unit).dp)){
            Text("L1",color=palette.muted,fontSize=(10*unit).sp)
            AppTab.entries.forEach{tab->
                val selected=state.appTab==tab
                Box(Modifier.weight(1f).pixelPanel(palette,selected).clickable{onTab(tab)}.padding(vertical=(5*unit).dp),
                    contentAlignment=Alignment.Center){
                    Text(tab.title,color=if(selected)palette.accent else palette.text,
                        fontSize=(9*unit).sp,fontWeight=if(selected)FontWeight.SemiBold else FontWeight.Normal,maxLines=1)
                }
            }
            Text("R1",color=palette.muted,fontSize=(10*unit).sp)
        }
        Spacer(Modifier.height((5*unit).dp))
        if(entries.isEmpty()){
            Column(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
                Text(when{
                    state.appsError->"App list unavailable"
                    state.appsLoading->"Finding apps"
                    state.appTab==AppTab.FAVOURITES->"No favourites"
                    state.appTab==AppTab.HIDDEN->"No hidden apps"
                    state.appTab==AppTab.GAMES->"No games found"
                    else->"No apps found"
                },fontFamily=PocketFontFamily,fontSize=(15*unit).sp,color=palette.text,textAlign=TextAlign.Center)
                if(state.appsError||state.appTab==AppTab.FAVOURITES||state.appTab==AppTab.GAMES)
                    Text(when{
                        state.appsError->"Return Home and reopen to refresh."
                        state.appTab==AppTab.FAVOURITES->"Press X on an app to add it."
                        else->"Use Y on an app to mark it as a game."
                    },color=palette.muted,fontSize=(11*unit).sp,textAlign=TextAlign.Center)
            }
        }else LazyVerticalGrid(columns=GridCells.Fixed(AndroidAppLibrary.COLUMNS),state=gridState,
            modifier=Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement=Arrangement.spacedBy((5*unit).dp),verticalArrangement=Arrangement.spacedBy((5*unit).dp),
            contentPadding=PaddingValues(bottom=(3*unit).dp)){
            itemsIndexed(entries,key={_,app->app.id},contentType={_,_->"app"}){index,app->
                // Per-tile derived state: only the old and new selected cards redraw on controller navigation.
                val focused by remember(index,selected){derivedStateOf{selected.value==index}}
                Box(Modifier.fillMaxWidth().height((80*unit).dp).pixelPanel(palette,focused)
                    .combinedClickable(onClick={latestOpen.value(app.id)},onLongClick={latestManage.value(app.id)})
                    .padding((4*unit).dp)){
                    Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
                        AppIcon(app,Modifier.size((42*unit).dp))
                        Spacer(Modifier.height((3*unit).dp))
                        Text(app.label,color=if(focused)palette.accent else palette.text,fontSize=(10*unit).sp,
                            lineHeight=(12*unit).sp,maxLines=2,overflow=TextOverflow.Ellipsis,textAlign=TextAlign.Center)
                    }
                    if(app.id in pins)Text("◆",color=palette.muted,fontSize=(12*unit).sp,modifier=Modifier.align(Alignment.TopStart))
                    if(app.id in favourites)
                        Text("★",color=palette.accent,fontSize=(13*unit).sp,modifier=Modifier.align(Alignment.TopEnd))
                }
            }
        }
    }
}

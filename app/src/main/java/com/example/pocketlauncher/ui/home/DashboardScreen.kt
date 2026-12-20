package com.example.pocketlauncher.ui.home

import android.graphics.Bitmap
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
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
import com.example.pocketlauncher.theme.PixelFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlin.math.abs
import kotlinx.coroutines.withContext

/** Minimal smooth vector glyphs; use theme-aware outline colours, not pixel-art scaling. */
@Composable
private fun DashboardGlyph(item:DashboardItem,modifier:Modifier){
    val palette=LocalPocketPalette.current
    val id=when(item){
        DashboardItem.RETRO->R.drawable.dashboard_outline_retro
        DashboardItem.APPS->R.drawable.dashboard_outline_apps
        DashboardItem.SETTINGS->R.drawable.dashboard_outline_settings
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

@Composable
fun DashboardPanel(state:PocketUiState,unit:Float,modifier:Modifier,onChoice:(DashboardItem)->Unit){
    val palette=LocalPocketPalette.current
    val retroCount=state.systems.sumOf{it.games.size}
    val appCount=state.androidApps.count{it.id !in state.appPreferences.hidden}
    BoxWithConstraints(modifier,contentAlignment=Alignment.Center){
        val h=minOf(maxHeight*.84f,(188*unit).dp)
        Row(Modifier.fillMaxWidth().height(h),horizontalArrangement=Arrangement.spacedBy((10*unit).dp)){
            DashboardItem.entries.forEach{item->
                val selected=item==state.dashboardItem
                Column(Modifier.weight(1f).fillMaxHeight().pixelPanel(palette,selected).clickable{onChoice(item)}
                    .padding(horizontal=(5*unit).dp,vertical=(8*unit).dp),
                    verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
                    // Keep the same dashboard icon slot, with a restrained outline symbol inside.
                    DashboardGlyph(item,Modifier.size(minOf((110*unit).dp,h*.58f)))
                    Spacer(Modifier.height((5*unit).dp))
                    Text(item.title,color=if(selected)palette.accent else palette.text,fontFamily=PixelFontFamily,
                        fontSize=(13*unit).sp,maxLines=2,textAlign=TextAlign.Center)
                    Spacer(Modifier.height((4*unit).dp))
                    val subtitle=when(item){
                        DashboardItem.RETRO->if(retroCount==0)"ROM collection" else "$retroCount games"
                        DashboardItem.APPS->if(state.appsLoading&&state.androidApps.isEmpty())"Discovering…" else "$appCount installed"
                        DashboardItem.SETTINGS->"Device settings"
                    }
                    Text(subtitle,color=palette.muted,fontSize=(11*unit).sp,textAlign=TextAlign.Center,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun AppIcon(app:AndroidApp,modifier:Modifier){
    val context=LocalContext.current.applicationContext
    val palette=LocalPocketPalette.current
    // A new component or package revision gets a fresh state, never the old tile's icon.
    key(app.id,app.revision){
        val bitmap by produceState<Bitmap?>(null){
            value=withContext(Dispatchers.IO){AndroidAppCatalog.icon(context,app)}
        }
        Box(modifier,contentAlignment=Alignment.Center){
            bitmap?.let{Image(bitmap=it.asImageBitmap(),contentDescription=null,modifier=Modifier.fillMaxSize())}
                ?:Box(Modifier.fillMaxSize().background(palette.surfaceAlt),contentAlignment=Alignment.Center){
                    Text(app.label.take(1).uppercase(),color=palette.text,fontWeight=FontWeight.Bold)
                }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AndroidAppsPanel(state:PocketUiState,unit:Float,modifier:Modifier,
                     onTab:(AppTab)->Unit,onOpen:(String)->Unit,onManage:(String)->Unit){
    val palette=LocalPocketPalette.current
    val entries=remember(state.androidApps,state.appPreferences,state.appTab){state.visibleAndroidApps}
    // A new filter starts at the top; within a filter, one continuous scroll surface.
    val gridState=key(state.appTab){rememberLazyGridState()}
    LaunchedEffect(state.appTab,state.appIndex,entries.size,entries.getOrNull(state.appIndex)?.id){
        if(state.appIndex !in entries.indices)return@LaunchedEffect
        val layout=snapshotFlow{gridState.layoutInfo}.first{
            it.totalItemsCount==entries.size && it.visibleItemsInfo.isNotEmpty()
        }
        val anchor=layout.visibleItemsInfo.first()
        val delta=AndroidAppLibrary.revealDelta(state.appIndex,anchor.index,anchor.offset.y,
            anchor.size.height,layout.mainAxisItemSpacing,layout.viewportStartOffset,layout.viewportEndOffset)
        if(delta!=0){
            // Repeated D-pad/analogue events cancel and retarget from the current offset.
            // Only distant jumps (wrapping or a refresh) use the lazy grid's long-distance animation.
            val viewport=layout.viewportEndOffset-layout.viewportStartOffset
            if(abs(delta)>viewport*3)gridState.animateScrollToItem(state.appIndex)
            else gridState.animateScrollBy(delta.toFloat(),tween(durationMillis=145,easing=FastOutSlowInEasing))
        }
    }
    Column(modifier.padding(top=(7*unit).dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Text("GAMES & APPS",fontFamily=PixelFontFamily,fontSize=(16*unit).sp,color=palette.text)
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
                    state.appsError->"APP LIST UNAVAILABLE"
                    state.appsLoading->"FINDING APPS"
                    state.appTab==AppTab.FAVOURITES->"NO FAVOURITES"
                    state.appTab==AppTab.HIDDEN->"NO HIDDEN APPS"
                    state.appTab==AppTab.GAMES->"NO GAMES FOUND"
                    else->"NO APPS FOUND"
                },fontFamily=PixelFontFamily,fontSize=(15*unit).sp,color=palette.text,textAlign=TextAlign.Center)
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
            itemsIndexed(entries,key={_,app->app.id}){index,app->
                val selected=index==state.appIndex
                Box(Modifier.fillMaxWidth().height((80*unit).dp).pixelPanel(palette,selected)
                    .combinedClickable(onClick={onOpen(app.id)},onLongClick={onManage(app.id)})
                    .padding((4*unit).dp)){
                    Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
                        AppIcon(app,Modifier.size((42*unit).dp))
                        Spacer(Modifier.height((3*unit).dp))
                        Text(app.label,color=if(selected)palette.accent else palette.text,fontSize=(10*unit).sp,
                            lineHeight=(12*unit).sp,maxLines=2,overflow=TextOverflow.Ellipsis,textAlign=TextAlign.Center)
                    }
                    if(app.id in state.appPreferences.favourites)
                        Text("★",color=palette.accent,fontSize=(13*unit).sp,modifier=Modifier.align(Alignment.TopEnd))
                }
            }
        }
    }
}

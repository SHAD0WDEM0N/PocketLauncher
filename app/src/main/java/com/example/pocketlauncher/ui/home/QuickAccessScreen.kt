package com.example.pocketlauncher.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pocketlauncher.PocketUiState
import com.example.pocketlauncher.apps.AndroidAppLibrary
import com.example.pocketlauncher.library.GameHistory
import com.example.pocketlauncher.quick.*
import com.example.pocketlauncher.theme.LocalPocketPalette
import com.example.pocketlauncher.theme.LocalPocketPersonalisation
import com.example.pocketlauncher.theme.PocketFontFamily
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import kotlin.math.abs

@Composable
private fun rememberQuickEntries(state:PocketUiState):List<QuickEntry> =
    remember(state.systems,state.gameHistory,state.androidApps,state.appPreferences,state.nativeUsage,state.resumeStates){state.quickAllEntries}

private data class ListFocus(val index:Int,val count:Int,val id:String?)

@Composable
fun QuickListPanel(state:PocketUiState,unit:Float,modifier:Modifier,onOpen:(String)->Unit,
                   onFocus:(String)->Unit,onSearch:()->Unit,onSort:()->Unit){
    val palette=LocalPocketPalette.current
    val animate=LocalPocketPersonalisation.current.animate
    val all=rememberQuickEntries(state)
    val entries=remember(all,state.quickCategory,state.quickQuery,state.quickSort){
        QuickLibrary.filter(all,state.quickCategory,state.quickQuery,state.quickSort)
    }
    val selected=QuickLibrary.selected(entries,state.quickSelectedId)
    val selectedIndex=entries.indexOfFirst{it.id==selected?.id}
    val selectedId=rememberUpdatedState(selected?.id)
    val selectedIndexState=rememberUpdatedState(selectedIndex)
    val target=rememberUpdatedState(ListFocus(selectedIndex,entries.size,selected?.id))
    val list=key(state.quickCategory){rememberLazyListState(initialFirstVisibleItemIndex=selectedIndex.coerceAtLeast(0))}
    val dragging by list.interactionSource.collectIsDraggedAsState()
    var touchSession by remember(list){mutableStateOf(false)}
    val touchActive=rememberUpdatedState(dragging||touchSession)
    val latestFocus=rememberUpdatedState(onFocus)
    LaunchedEffect(list,dragging,list.isScrollInProgress){
        if(dragging)touchSession=true
        else if(touchSession&&!list.isScrollInProgress){
            withFrameNanos{}
            if(!list.isScrollInProgress){
                val layout=list.layoutInfo
                val candidates=layout.visibleItemsInfo.filter{
                    it.offset>=layout.viewportStartOffset&&it.offset+it.size<=layout.viewportEndOffset
                }.ifEmpty{layout.visibleItemsInfo}
                if(candidates.none{it.index==selectedIndexState.value}){
                    (candidates.minByOrNull{abs(it.index-selectedIndexState.value)}?.key as? String)?.let(latestFocus.value)
                }
                touchSession=false
            }
        }
    }
    // Same bounded frame-clock approach as Games & Apps; held directions retarget a single scroll.
    LaunchedEffect(list,unit,animate){
        var follower:Job?=null
        snapshotFlow{target.value to touchActive.value}.collect{(request,touch)->
            if(touch||request.index !in 0 until request.count||follower?.isActive==true)return@collect
            follower=launch{
                snapshotFlow{list.layoutInfo}.first{it.totalItemsCount==target.value.count&&it.visibleItemsInfo.isNotEmpty()}
                if(touchActive.value)return@launch
                list.scroll{
                    var previous=0L
                    while(true){
                        val now=withFrameNanos{it}
                        val current=target.value
                        if(touchActive.value||current.index !in 0 until current.count)break
                        val layout=list.layoutInfo
                        val anchor=layout.visibleItemsInfo.firstOrNull()
                        if(anchor==null||layout.totalItemsCount!=current.count){previous=now;continue}
                        val pitch=anchor.size+layout.mainAxisItemSpacing
                        val top=anchor.offset+(current.index-anchor.index)*pitch
                        val bottom=top+anchor.size
                        val delta=when{
                            anchor.size>layout.viewportEndOffset-layout.viewportStartOffset->top-layout.viewportStartOffset
                            top<layout.viewportStartOffset->top-layout.viewportStartOffset
                            bottom>layout.viewportEndOffset->bottom-layout.viewportEndOffset
                            else->0
                        }
                        if(delta==0||delta>0&&!list.canScrollForward||delta<0&&!list.canScrollBackward)break
                        val elapsed=if(previous==0L)1f/60f else (now-previous)/1_000_000_000f
                        previous=now
                        val step=if(animate)AndroidAppLibrary.scrollStep(delta,pitch,elapsed) else delta.toFloat()
                        if(step!=0f)scrollBy(step)
                    }
                }
            }
        }
    }
    Column(modifier.padding(top=(8*unit).dp,bottom=(4*unit).dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text(state.quickCategory.title,color=palette.text,fontSize=(19*unit).sp,fontWeight=FontWeight.SemiBold,maxLines=1)
                val count="${entries.size} "+if(entries.size==1)"item" else "items"
                Text(if(state.quickCategory==QuickCategory.SEARCH&&state.quickQuery.isNotBlank())"${state.quickQuery} • $count" else count,
                    color=palette.muted,fontSize=(11*unit).sp,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
            if(state.quickCategory==QuickCategory.SEARCH)Text("Sort: "+state.quickSort.title,color=palette.accent,fontSize=(11*unit).sp,
                modifier=Modifier.clickable(onClick=onSort).padding((5*unit).dp),maxLines=1)
            if(state.quickCategory==QuickCategory.SEARCH)Row(Modifier.clickable(onClick=onSearch).padding((5*unit).dp),verticalAlignment=Alignment.CenterVertically){
                ControllerGlyph("SELECT",unit)
                Spacer(Modifier.width((4*unit).dp))
                Text("Search",color=palette.accent,fontSize=(12*unit).sp)
            }
        }
        if(state.quickSort==QuickSort.MOST_USED)
            Text("Retro by play time • Android by launch count",color=palette.muted,fontSize=(10*unit).sp)
        Spacer(Modifier.height((5*unit).dp))
        if(entries.isEmpty()){
            Column(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
                Text(when(state.quickCategory){
                    QuickCategory.RECENT->"Nothing played yet"
                    QuickCategory.SEARCH->"No matching games or apps"
                },color=palette.text,fontSize=(16*unit).sp,fontWeight=FontWeight.SemiBold,textAlign=TextAlign.Center)
                Spacer(Modifier.height((5*unit).dp))
                Text(when(state.quickCategory){
                    QuickCategory.RECENT->"Launch a game to add it here."
                    QuickCategory.SEARCH->"Try a different name or system."
                },color=palette.muted,fontSize=(12*unit).sp,textAlign=TextAlign.Center)
            }
        }else LazyColumn(state=list,modifier=Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement=Arrangement.spacedBy((5*unit).dp),contentPadding=PaddingValues(bottom=(3*unit).dp)){
            itemsIndexed(entries,key={_,entry->entry.id},contentType={_,_->"quick"}){_,entry->
                val focused by remember(entry.id,selectedId){derivedStateOf{entry.id==selectedId.value}}
                Row(Modifier.fillMaxWidth().height((51*unit).dp).pixelPanel(palette,focused)
                    .clickable{onOpen(entry.id)}.padding(horizontal=(8*unit).dp,vertical=(4*unit).dp),
                    verticalAlignment=Alignment.CenterVertically){
                    when(entry){
                        is QuickEntry.Retro->ConsoleArt(entry.system.shortName,Modifier.size((45*unit).dp,(35*unit).dp))
                        is QuickEntry.Native->AppIcon(entry.app,Modifier.size((36*unit).dp))
                    }
                    Spacer(Modifier.width((8*unit).dp))
                    Column(Modifier.weight(1f)){
                        Text(entry.title,color=if(focused)palette.accent else palette.text,fontSize=(14*unit).sp,
                            fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                        val subtitle=when(entry){
                            is QuickEntry.Retro->if(state.quickCategory==QuickCategory.RECENT&&entry.resume!=null){
                                val saved=remember(entry.resume){DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(Date(entry.resume.modifiedAt))}
                                entry.system.name+" • "+(if(entry.resume.slot==ResumeIndex.AUTO_SLOT)"Auto save" else "Slot "+entry.resume.slot)+" • "+saved
                            }else entry.system.name+" • "+GameHistory.label(entry.history.playMillis,entry.lastUsed>0)
                            is QuickEntry.Native->(if(entry.isGame)"Android game" else "Android app")+" • "+
                                if(entry.usage.launches==0L)"Not opened" else "${entry.usage.launches} "+if(entry.usage.launches==1L)"launch" else "launches"
                        }
                        Text(subtitle,color=palette.muted,fontSize=(11*unit).sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                    if(state.quickCategory==QuickCategory.RECENT){
                        Text(if(entry is QuickEntry.Retro&&entry.resume!=null)"Resume" else "Play",
                            color=if(focused)palette.accent else palette.muted,fontSize=(11*unit).sp,modifier=Modifier.padding(horizontal=(5*unit).dp))
                    }
                }
            }
        }
    }
}

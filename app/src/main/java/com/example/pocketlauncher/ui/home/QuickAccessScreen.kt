package com.example.pocketlauncher.ui.home

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.example.pocketlauncher.theme.PocketFontFamily
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
private fun QuickGlyph(category:QuickCategory,modifier:Modifier){
    val palette=LocalPocketPalette.current
    Canvas(modifier){
        val w=size.minDimension
        val c=Offset(size.width/2,size.height/2)
        val line=Stroke(width=w*.065f,cap=StrokeCap.Round,join=StrokeJoin.Round)
        val tint=palette.accent
        when(category){
            QuickCategory.RECENT->{
                drawCircle(tint,w*.34f,c,style=line)
                drawLine(tint,c,c+Offset(0f,-w*.19f),line.width,StrokeCap.Round)
                drawLine(tint,c,c+Offset(w*.17f,w*.09f),line.width,StrokeCap.Round)
            }
            QuickCategory.FAVOURITES->{
                val star=Path().apply{
                    for(i in 0..9){
                        val angle=-Math.PI/2+i*Math.PI/5
                        val r=if(i%2==0)w*.39f else w*.18f
                        val x=c.x+cos(angle).toFloat()*r
                        val y=c.y+sin(angle).toFloat()*r
                        if(i==0)moveTo(x,y) else lineTo(x,y)
                    }
                    close()
                }
                drawPath(star,tint,style=line)
            }
            QuickCategory.CONTINUE->{
                drawCircle(tint,w*.34f,c,style=line)
                val triangle=Path().apply{
                    moveTo(c.x-w*.085f,c.y-w*.15f)
                    lineTo(c.x+w*.16f,c.y)
                    lineTo(c.x-w*.085f,c.y+w*.15f)
                    close()
                }
                drawPath(triangle,tint)
            }
            QuickCategory.SEARCH->{
                val center=c-Offset(w*.06f,w*.06f)
                drawCircle(tint,w*.23f,center,style=line)
                drawLine(tint,center+Offset(w*.165f,w*.165f),c+Offset(w*.32f,w*.32f),line.width,StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun rememberQuickEntries(state:PocketUiState):List<QuickEntry> =
    remember(state.systems,state.gameHistory,state.androidApps,state.appPreferences,state.nativeUsage,state.resumeStates){state.quickAllEntries}

@Composable
fun QuickAccessPanel(state:PocketUiState,unit:Float,modifier:Modifier,onChoose:(QuickCategory)->Unit,onSearch:()->Unit){
    val palette=LocalPocketPalette.current
    val entries=rememberQuickEntries(state)
    val counts=remember(entries){
        QuickCategory.cards.associateWith{QuickLibrary.filter(entries,it,"",QuickSort.DEFAULT).size}
    }
    Column(modifier.padding(top=(8*unit).dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Text("Quick access",fontFamily=PocketFontFamily,fontWeight=FontWeight.SemiBold,fontSize=(19*unit).sp,color=palette.text)
            Spacer(Modifier.weight(1f))
            Row(Modifier.clickable(onClick=onSearch).padding((5*unit).dp),verticalAlignment=Alignment.CenterVertically){
                QuickGlyph(QuickCategory.SEARCH,Modifier.size((21*unit).dp))
                Text("Search",color=palette.accent,fontSize=(12*unit).sp,fontWeight=FontWeight.Medium)
            }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){
            val h=minOf(maxHeight*.86f,(188*unit).dp)
            Row(Modifier.fillMaxWidth().height(h),horizontalArrangement=Arrangement.spacedBy((10*unit).dp)){
                QuickCategory.cards.forEachIndexed{index,category->
                    val selected=index==state.quickCard
                    Column(Modifier.weight(1f).fillMaxHeight().pixelPanel(palette,selected).clickable{onChoose(category)}
                        .padding(horizontal=(5*unit).dp,vertical=(8*unit).dp),
                        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                        QuickGlyph(category,Modifier.size(minOf((100*unit).dp,h*.56f)))
                        Spacer(Modifier.height((5*unit).dp))
                        Text(category.title,color=if(selected)palette.accent else palette.text,fontSize=(14*unit).sp,
                            fontWeight=FontWeight.SemiBold,maxLines=2,textAlign=TextAlign.Center)
                        Spacer(Modifier.height((4*unit).dp))
                        val count=counts[category]?:0
                        Text(when(category){
                            QuickCategory.CONTINUE->"$count saved games"
                            else->"$count items"
                        },color=palette.muted,fontSize=(11*unit).sp,maxLines=1,textAlign=TextAlign.Center)
                    }
                }
            }
        }
    }
}

private data class ListFocus(val index:Int,val count:Int,val id:String?)

@Composable
fun QuickListPanel(state:PocketUiState,unit:Float,modifier:Modifier,onOpen:(String)->Unit,
                   onFocus:(String)->Unit,onFavourite:(String)->Unit,onSearch:()->Unit,onSort:()->Unit){
    val palette=LocalPocketPalette.current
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
    LaunchedEffect(list,unit){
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
                        val step=AndroidAppLibrary.scrollStep(delta,pitch,elapsed)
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
            Text("Sort: "+state.quickSort.title,color=palette.accent,fontSize=(11*unit).sp,
                modifier=Modifier.clickable(onClick=onSort).padding((5*unit).dp),maxLines=1)
            Row(Modifier.clickable(onClick=onSearch).padding((5*unit).dp),verticalAlignment=Alignment.CenterVertically){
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
                    QuickCategory.FAVOURITES->"No favourites yet"
                    QuickCategory.CONTINUE->"No compatible save states"
                    QuickCategory.SEARCH->"No matching games or apps"
                },color=palette.text,fontSize=(16*unit).sp,fontWeight=FontWeight.SemiBold,textAlign=TextAlign.Center)
                Spacer(Modifier.height((5*unit).dp))
                Text(when(state.quickCategory){
                    QuickCategory.RECENT->"Launch a game or an app to add it here."
                    QuickCategory.FAVOURITES->"Press X on an app or select a game in your collection."
                    QuickCategory.CONTINUE->"Save a state from a retro game's quick menu."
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
                            is QuickEntry.Retro->if(state.quickCategory==QuickCategory.CONTINUE&&entry.resume!=null){
                                val saved=remember(entry.resume){DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(Date(entry.resume.modifiedAt))}
                                entry.system.name+" • Slot "+entry.resume.slot+" • "+saved
                            }else entry.system.name+" • "+GameHistory.label(entry.history.playMillis,entry.lastUsed>0)
                            is QuickEntry.Native->(if(entry.isGame)"Android game" else "Android app")+" • "+
                                if(entry.usage.launches==0L)"Not opened" else "${entry.usage.launches} "+if(entry.usage.launches==1L)"launch" else "launches"
                        }
                        Text(subtitle,color=palette.muted,fontSize=(11*unit).sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                    if(state.quickCategory==QuickCategory.CONTINUE)
                        Text("Resume",color=palette.accent,fontSize=(11*unit).sp,modifier=Modifier.padding(horizontal=(5*unit).dp))
                    Text(if(entry.favourite)"★" else "☆",color=if(entry.favourite)palette.accent else palette.muted,
                        fontSize=(19*unit).sp,modifier=Modifier.clickable{onFavourite(entry.id)}.padding((5*unit).dp))
                }
            }
        }
    }
}

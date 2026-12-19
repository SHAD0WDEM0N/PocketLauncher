package com.example.pocketlauncher

import android.view.KeyEvent
import androidx.lifecycle.ViewModel
import com.example.pocketlauncher.input.PocketButton
import com.example.pocketlauncher.input.PocketInputMapper
import com.example.pocketlauncher.ui.home.emptySystems
import com.example.pocketlauncher.ui.home.SampleSystem
import com.example.pocketlauncher.ui.home.SampleGame
import com.example.pocketlauncher.library.GameHistory
import com.example.pocketlauncher.theme.PocketAppearance
import com.example.pocketlauncher.ui.museum.CollectorView
import com.example.pocketlauncher.ui.museum.CollectorProfiles
import com.example.pocketlauncher.ui.home.settingsItems
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import com.example.pocketlauncher.ui.input.ButtonEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class LibraryAction { PICK, RESCAN, SCRAPER, MANUAL, CORE_DIAGNOSTIC, HOTKEYS, UPDATE, BIOS, MANAGE_SYSTEMS, STOP_ENRICHMENT }
enum class Screen { HOME, SYSTEMS, SETTINGS, INPUT_TEST, DETAILS, GAME_LIBRARY, APPEARANCE }
enum class GameLibraryTab { RECENT, FAVOURITES }
data class HistoryEntry(val systemIndex:Int,val gameIndex:Int,val system:SampleSystem,val game:SampleGame,val key:String,val record:GameHistory)
data class PocketUiState(
    val screen: Screen = Screen.SYSTEMS,
    val menuIndex: Int = 0,
    val systemIndex: Int = 0,
    val settingsIndex: Int = 0,
    val inspectYaw: Float = 22f,
    val inspectPitch: Float = 8f,
    val systems: List<SampleSystem> = emptySystems,
    val pinnedSystems: Set<String> = emptySet(),
    val libraryStatus: String = "Choose your ROM folder to get started",
    val scanning: Boolean = false,
    val onlineEnrichment: Boolean = false,
    val scanDone: Int = 0,
    val scanTotal: Int = 0,
    val scanTitle: String = "",
    val carouselPosition: Long = 0L,
    val systemCarouselPosition: Long = 0L,
    val rawInput: String = "",
    val rememberedGames: List<Int> = List(emptySystems.size) { 0 },
    val settingsReturn: Screen = Screen.SYSTEMS,
    val engineReady: Boolean = false,
    val inputEvents: List<ButtonEvent> = emptyList(),
    val currentlyHeld: Set<PocketButton> = emptySet(),
    val gameHistory:Map<String,GameHistory> = emptyMap(),
    val libraryTab:GameLibraryTab = GameLibraryTab.RECENT,
    val libraryIndex:Int = 0,
    val detailsReturn:Screen = Screen.HOME,
    val appearance:PocketAppearance=PocketAppearance.BLACK,
    val appearanceIndex:Int=0,
    val mediaSystems:Set<String> = emptySet(),
) {
    val collectorView:CollectorView get()=if(systems.getOrNull(systemIndex)?.shortName?.let{it in mediaSystems}==true)CollectorView.MEDIA else CollectorView.BOX
    // Canonical indices never change: saved selections, ROM storage and scraper routing stay stable.
    val visibleSystemIndices:List<Int>
        get()=systems.indices.filter{systems[it].games.isNotEmpty()||systems[it].shortName in pinnedSystems}
    val visibleSystems:List<SampleSystem> get()=visibleSystemIndices.map{systems[it]}
    val visibleIndex:Int get()=visibleSystemIndices.indexOf(systemIndex).coerceAtLeast(0)
    val hasVisibleSystems:Boolean get()=visibleSystemIndices.isNotEmpty()
    val currentGameHistoryKey:String? get()=systems.getOrNull(systemIndex)?.let{system->
        system.games.getOrNull(menuIndex)?.let{GameHistory.key(system.shortName,it.sha1)}
    }
    val currentGameHistory:GameHistory get()=currentGameHistoryKey?.let{gameHistory[it]}?:GameHistory()
    val historyEntries:List<HistoryEntry> get(){
        if(gameHistory.isEmpty())return emptyList()
        val entries=buildList{
            systems.forEachIndexed{si,system->system.games.forEachIndexed gameLoop@{gi,game->
                val key=GameHistory.key(system.shortName,game.sha1)?:return@gameLoop
                val record=gameHistory[key]?:return@gameLoop
                if((libraryTab==GameLibraryTab.RECENT&&record.lastPlayed>0)||(libraryTab==GameLibraryTab.FAVOURITES&&record.favourite))
                    add(HistoryEntry(si,gi,system,game,key,record))
            }}
        }
        val unique=entries.distinctBy{it.key}
        return if(libraryTab==GameLibraryTab.RECENT)unique.sortedWith(compareByDescending<HistoryEntry>{it.record.lastPlayed}.thenBy{it.key})
        else unique.sortedWith(compareBy<HistoryEntry>{it.game.title.lowercase(java.util.Locale.ROOT)}.thenBy{it.key})
    }
}
class MainViewModel : ViewModel() {
    private val actionsChannel = Channel<LibraryAction>(Channel.BUFFERED)
    val actions = actionsChannel.receiveAsFlow()
    private val _uiState = MutableStateFlow(PocketUiState())
    val uiState: StateFlow<PocketUiState> = _uiState.asStateFlow()
    private var saveMediaSystems:(Set<String>)->Unit={}
    fun attachCollectorViews(mediaSystems:Set<String>,persist:(Set<String>)->Unit){
        saveMediaSystems=persist
        _uiState.update{it.copy(mediaSystems=mediaSystems.intersect(CollectorProfiles.supported))}
    }
    private fun toggleCollectorView(){
        val current=_uiState.value
        val id=current.systems.getOrNull(current.systemIndex)?.shortName?:return
        if(id !in CollectorProfiles.supported)return
        val next=if(id in current.mediaSystems)current.mediaSystems-id else current.mediaSystems+id
        saveMediaSystems(next)
        _uiState.update{it.copy(mediaSystems=next,inspectYaw=22f,inspectPitch=8f)}
    }
    private var saveAppearance:(PocketAppearance)->Unit={}
    fun attachAppearance(appearance:PocketAppearance,persist:(PocketAppearance)->Unit){
        saveAppearance=persist
        _uiState.update{it.copy(appearance=appearance,appearanceIndex=appearance.ordinal)}
    }
    private fun applyAppearance(){
        val selected=PocketAppearance.entries[_uiState.value.appearanceIndex]
        saveAppearance(selected)
        _uiState.update{it.copy(appearance=selected)}
    }
    private var saveFavourite:(String,Boolean)->Unit = {_,_->}
    fun attachHistory(records:Map<String,GameHistory>,persist:(String,Boolean)->Unit){
        saveFavourite=persist
        refreshHistory(records)
    }
    fun refreshHistory(records:Map<String,GameHistory>){
        _uiState.update{s->retainLibrarySelection(s,s.copy(gameHistory=records))}
    }
    private fun retainLibrarySelection(old:PocketUiState,next:PocketUiState):PocketUiState{
        if(old.screen!=Screen.GAME_LIBRARY&&old.detailsReturn!=Screen.GAME_LIBRARY&&old.settingsReturn!=Screen.GAME_LIBRARY)return next
        val previousKey=old.historyEntries.getOrNull(old.libraryIndex)?.key
        val entries=next.historyEntries
        val index=entries.indexOfFirst{it.key==previousKey}.takeIf{it>=0}
            ?:old.libraryIndex.coerceIn(0,(entries.size-1).coerceAtLeast(0))
        return next.copy(libraryIndex=index)
    }
    private fun toggleFavourite(key:String?){
        if(key==null)return
        val old=_uiState.value.gameHistory[key]?:GameHistory()
        val next=old.copy(favourite=!old.favourite)
        saveFavourite(key,next.favourite)
        _uiState.update{s->
            val records=if(next==GameHistory())s.gameHistory-key else s.gameHistory+(key to next)
            retainLibrarySelection(s,s.copy(gameHistory=records))
        }
    }
    private fun openHistoryGame(s:PocketUiState):PocketUiState{
        val entry=s.historyEntries.getOrNull(s.libraryIndex)?:return s
        return s.copy(screen=Screen.DETAILS,detailsReturn=Screen.GAME_LIBRARY,systemIndex=entry.systemIndex,
            systemCarouselPosition=s.visibleSystemIndices.indexOf(entry.systemIndex).coerceAtLeast(0).toLong(),
            menuIndex=entry.gameIndex,carouselPosition=entry.gameIndex.toLong(),
            rememberedGames=s.rememberedGames.mapIndexed{i,old->if(i==entry.systemIndex)entry.gameIndex else old},
            inspectYaw=22f,inspectPitch=8f)
    }
    private fun switchLibraryTab(s:PocketUiState)=s.copy(
        libraryTab=if(s.libraryTab==GameLibraryTab.RECENT)GameLibraryTab.FAVOURITES else GameLibraryTab.RECENT,libraryIndex=0)


    fun onKeyEvent(event: KeyEvent, pressed: Boolean): Boolean {
        val button = PocketInputMapper.map(event) ?: return false
        if (pressed && event.repeatCount > 0 && button !in listOf(PocketButton.LEFT, PocketButton.RIGHT, PocketButton.UP, PocketButton.DOWN)) return true
        return onButton(button, pressed, event.keyCode)
    }

    fun onButton(button: PocketButton, pressed: Boolean = true, keyCode: Int? = null): Boolean {
        if (_uiState.value.screen == Screen.INPUT_TEST) {
            _uiState.update { s ->
                s.copy(currentlyHeld = if (pressed) s.currentlyHeld + button else s.currentlyHeld - button,
                    inputEvents = (s.inputEvents + ButtonEvent(button, pressed, keyCode = keyCode)).takeLast(100))
            }
        }
        if (!pressed) return true
        val current = _uiState.value
        if(current.onlineEnrichment && button==PocketButton.Y && current.screen in listOf(Screen.SYSTEMS,Screen.HOME)){
            actionsChannel.trySend(LibraryAction.STOP_ENRICHMENT);return true
        }
        if(current.screen==Screen.SYSTEMS&&button==PocketButton.X){
            if(!current.scanning)actionsChannel.trySend(LibraryAction.MANAGE_SYSTEMS)
            return true
        }
        if(current.screen==Screen.SYSTEMS&&button==PocketButton.A&&!current.hasVisibleSystems){
            if(!current.scanning)actionsChannel.trySend(LibraryAction.PICK)
            return true
        }
        if (current.screen == Screen.HOME && current.systems[current.systemIndex].games.isEmpty() && button in listOf(PocketButton.A,PocketButton.X)) {
            if(!current.scanning)actionsChannel.trySend(LibraryAction.PICK); return true
        }
        if (current.screen == Screen.SETTINGS && button == PocketButton.A && current.settingsIndex in 0..1) {
            if(!current.scanning)actionsChannel.trySend(if(current.settingsIndex==0) LibraryAction.PICK else LibraryAction.RESCAN);return true
        }
        if(current.screen==Screen.SETTINGS && current.settingsIndex==3 && button==PocketButton.A){if(!current.scanning)actionsChannel.trySend(LibraryAction.SCRAPER);return true}
        if(current.screen==Screen.SETTINGS && current.settingsIndex==4 && button==PocketButton.A){actionsChannel.trySend(LibraryAction.HOTKEYS);return true}
        if(current.screen==Screen.SETTINGS && current.settingsIndex==5 && button==PocketButton.A){actionsChannel.trySend(LibraryAction.UPDATE);return true}
        if(current.screen==Screen.SETTINGS && current.settingsIndex==6 && button==PocketButton.A){actionsChannel.trySend(LibraryAction.BIOS);return true}
        if(current.screen==Screen.SETTINGS && current.settingsIndex==7 && button==PocketButton.A){if(!current.scanning)actionsChannel.trySend(LibraryAction.MANAGE_SYSTEMS);return true}
        if(button==PocketButton.R2 && current.screen in listOf(Screen.HOME,Screen.DETAILS)){
            if(current.systems.getOrNull(current.systemIndex)?.games?.getOrNull(current.menuIndex)!=null)toggleCollectorView()
            return true
        }
        if(current.screen==Screen.APPEARANCE&&button==PocketButton.A){applyAppearance();return true}
        if(current.screen==Screen.DETAILS && button==PocketButton.SELECT){toggleFavourite(current.currentGameHistoryKey);return true}
        if(current.screen==Screen.GAME_LIBRARY && button==PocketButton.X){toggleFavourite(current.historyEntries.getOrNull(current.libraryIndex)?.key);return true}
        if(current.screen==Screen.DETAILS && button==PocketButton.A){actionsChannel.trySend(LibraryAction.CORE_DIAGNOSTIC);return true}
        if(current.screen==Screen.DETAILS && button==PocketButton.X){if(!current.scanning)actionsChannel.trySend(LibraryAction.MANUAL);return true}
        _uiState.update { s ->
            when (s.screen) {
                Screen.HOME -> when (button) {
                    PocketButton.LEFT -> moveGame(s, -1)
                    PocketButton.RIGHT -> moveGame(s, 1)
                    PocketButton.L1, PocketButton.UP -> moveSystem(s, -1)
                    PocketButton.R1, PocketButton.DOWN -> moveSystem(s, 1)
                    PocketButton.A, PocketButton.X -> s.copy(screen = Screen.DETAILS, detailsReturn=Screen.HOME, inspectYaw = 22f, inspectPitch = 8f)
                    PocketButton.B, PocketButton.SELECT -> s.copy(screen = Screen.SYSTEMS)
                    PocketButton.START, PocketButton.MENU, PocketButton.Y -> s.copy(screen = Screen.SETTINGS, settingsIndex = 0, settingsReturn = Screen.HOME)
                    else -> s
                }
                Screen.SYSTEMS -> when (button) {
                    PocketButton.LEFT, PocketButton.UP, PocketButton.L1 -> moveSystem(s, -1)
                    PocketButton.RIGHT, PocketButton.DOWN, PocketButton.R1 -> moveSystem(s, 1)
                    PocketButton.A -> s.copy(screen = Screen.HOME)
                    PocketButton.SELECT -> s.copy(screen=Screen.GAME_LIBRARY,libraryIndex=0,libraryTab=GameLibraryTab.RECENT,detailsReturn=Screen.HOME)
                    PocketButton.B -> s
                    PocketButton.START, PocketButton.MENU, PocketButton.Y -> s.copy(screen = Screen.SETTINGS, settingsIndex = 0, settingsReturn = Screen.SYSTEMS)
                    else -> s
                }
                Screen.GAME_LIBRARY -> when(button){
                    PocketButton.LEFT,PocketButton.RIGHT,PocketButton.L1,PocketButton.R1 -> switchLibraryTab(s)
                    PocketButton.UP,PocketButton.DOWN -> {
                        val count=s.historyEntries.size
                        if(count==0)s else s.copy(libraryIndex=Math.floorMod(s.libraryIndex+(if(button==PocketButton.UP)-1 else 1),count))
                    }
                    PocketButton.A -> openHistoryGame(s)
                    PocketButton.B,PocketButton.SELECT -> s.copy(screen=Screen.SYSTEMS,detailsReturn=Screen.HOME)
                    PocketButton.START,PocketButton.MENU,PocketButton.Y -> s.copy(screen=Screen.SETTINGS,settingsIndex=0,settingsReturn=Screen.GAME_LIBRARY)
                    else->s
                }
                Screen.SETTINGS -> when (button) {
                    PocketButton.UP, PocketButton.LEFT -> s.copy(settingsIndex = Math.floorMod(s.settingsIndex - 1, settingsItems.size))
                    PocketButton.DOWN, PocketButton.RIGHT -> s.copy(settingsIndex = (s.settingsIndex+1)%settingsItems.size)
                    PocketButton.A -> when(settingsItems[s.settingsIndex]){
                        "Controller diagnostics"->s.copy(screen=Screen.INPUT_TEST,currentlyHeld=emptySet(),inputEvents=emptyList())
                        "Appearance"->s.copy(screen=Screen.APPEARANCE,appearanceIndex=s.appearance.ordinal)
                        else->s.copy(screen=if(s.hasVisibleSystems)s.settingsReturn else Screen.SYSTEMS)
                    }
                    PocketButton.B, PocketButton.START -> s.copy(screen = if(s.hasVisibleSystems)s.settingsReturn else Screen.SYSTEMS)
                    else -> s
                }
                Screen.APPEARANCE -> when(button){
                    PocketButton.LEFT,PocketButton.UP->s.copy(appearanceIndex=Math.floorMod(s.appearanceIndex-1,PocketAppearance.entries.size))
                    PocketButton.RIGHT,PocketButton.DOWN->s.copy(appearanceIndex=(s.appearanceIndex+1)%PocketAppearance.entries.size)
                    PocketButton.B,PocketButton.START->s.copy(screen=Screen.SETTINGS)
                    else->s
                }
                Screen.INPUT_TEST -> if (button == PocketButton.B) s.copy(screen = Screen.SETTINGS, currentlyHeld = emptySet()) else s
                Screen.DETAILS -> when (button) {
                    PocketButton.B -> s.copy(screen = s.detailsReturn,detailsReturn=Screen.HOME)
                    PocketButton.LEFT -> s.copy(inspectYaw = s.inspectYaw - 15f)
                    PocketButton.RIGHT -> s.copy(inspectYaw = s.inspectYaw + 15f)
                    PocketButton.UP -> s.copy(inspectPitch = (s.inspectPitch + 10f).coerceAtMost(65f))
                    PocketButton.DOWN -> s.copy(inspectPitch = (s.inspectPitch - 10f).coerceAtLeast(-65f))
                    PocketButton.Y -> s.copy(inspectYaw = 22f, inspectPitch = 8f)
                    else -> s
                }
            }
        }
        return true
    }

    private fun moveGame(s: PocketUiState, delta: Int): PocketUiState {
        val count=s.systems[s.systemIndex].games.size
        if(count<=1)return s
        val index = Math.floorMod(s.menuIndex + delta, count)
        return s.copy(menuIndex = index, carouselPosition=s.carouselPosition+delta, rememberedGames = s.rememberedGames.mapIndexed { i, old -> if (i == s.systemIndex) index else old })
    }
    private fun moveSystem(s: PocketUiState, delta: Int): PocketUiState {
        val visible=s.visibleSystemIndices
        if(visible.size<=1)return s
        val index=visible[Math.floorMod(s.visibleIndex+delta,visible.size)]
        return s.copy(systemIndex=index,systemCarouselPosition=s.systemCarouselPosition+delta,menuIndex=s.rememberedGames[index],carouselPosition=s.rememberedGames[index].toLong())
    }
    fun restoreSelection(system: Int, games: List<Int>) {
        _uiState.update { s ->
            val visible=s.visibleSystemIndices
            val safeSystem=system.takeIf{it in visible}?:visible.firstOrNull()?:0
            val safeGames=s.systems.mapIndexed{i,entry->(games.getOrNull(i)?:0).coerceIn(0,(entry.games.size-1).coerceAtLeast(0))}
            s.copy(systemIndex=safeSystem,systemCarouselPosition=visible.indexOf(safeSystem).coerceAtLeast(0).toLong(),menuIndex=safeGames[safeSystem],rememberedGames=safeGames,carouselPosition=safeGames[safeSystem].toLong())
        }
    }
    fun setPinnedSystems(ids:Set<String>){
        _uiState.update{s->
            val next=s.copy(pinnedSystems=ids.intersect(emptySystems.map{it.shortName}.toSet()))
            val visible=next.visibleSystemIndices
            val index=s.systemIndex.takeIf{it in visible}?:visible.firstOrNull()?:0
            val position=if(visible==s.visibleSystemIndices&&index==s.systemIndex)s.systemCarouselPosition else visible.indexOf(index).coerceAtLeast(0).toLong()
            val screen=if((visible.isEmpty()||index!=s.systemIndex)&&s.screen in listOf(Screen.HOME,Screen.DETAILS))Screen.SYSTEMS else s.screen
            val menu=next.rememberedGames.getOrElse(index){0}
            next.copy(systemIndex=index,systemCarouselPosition=position,screen=screen,menuIndex=menu,
                carouselPosition=if(index==s.systemIndex)s.carouselPosition else menu.toLong(),
                settingsReturn=if(visible.isEmpty())Screen.SYSTEMS else s.settingsReturn)
        }
    }
    fun replaceLibrary(systems:List<SampleSystem>,status:String,online:Boolean=false,preserveSelection:Boolean=false) {
        _uiState.update { s ->
            // Merge storage snapshots by console ID, not filtered carousel position.
            val canonical=emptySystems.map{template->systems.firstOrNull{it.shortName==template.shortName}?:template}
            val remembered=canonical.mapIndexed { i,sys ->
                val old=s.systems.getOrNull(i)?.games?.getOrNull(s.rememberedGames.getOrElse(i){0})?.sha1
                val index=if(old.isNullOrBlank())-1 else sys.games.indexOfFirst{it.sha1==old}
                if(index>=0)index else s.rememberedGames.getOrElse(i){0}.coerceIn(0,(sys.games.size-1).coerceAtLeast(0))
            }
            val next=s.copy(systems=canonical)
            val visible=next.visibleSystemIndices
            val index=s.systemIndex.takeIf{it in visible}?:visible.firstOrNull()?:0
            val selected=remembered[index]
            val position=if(index==s.systemIndex&&selected==s.menuIndex&&preserveSelection)s.carouselPosition else selected.toLong()
            val systemPosition=if(visible==s.visibleSystemIndices&&index==s.systemIndex&&preserveSelection)s.systemCarouselPosition else visible.indexOf(index).coerceAtLeast(0).toLong()
            val screen=when{
                visible.isEmpty()&&s.screen in listOf(Screen.HOME,Screen.DETAILS)->Screen.SYSTEMS
                index!=s.systemIndex&&s.screen in listOf(Screen.HOME,Screen.DETAILS)->Screen.SYSTEMS
                s.screen==Screen.DETAILS&&canonical[index].games.isEmpty()->Screen.HOME
                else->s.screen
            }
            retainLibrarySelection(s,next.copy(systemIndex=index,systemCarouselPosition=systemPosition,menuIndex=selected,rememberedGames=remembered,carouselPosition=position,screen=screen,
                settingsReturn=if(visible.isEmpty())Screen.SYSTEMS else s.settingsReturn,
                scanning=online,onlineEnrichment=online,scanDone=if(online)s.scanDone else 0,scanTotal=if(online)s.scanTotal else 0,
                scanTitle=if(online)s.scanTitle else "",libraryStatus=status))
        }
    }
    fun libraryProgress(status:String,busy:Boolean=true){
        _uiState.update{it.copy(libraryStatus=status,scanning=busy,onlineEnrichment=false,scanDone=0,scanTotal=0,scanTitle=status)}
    }
    fun scrapeProgress(provider:String,index:Int,total:Int,title:String,online:Boolean=false){
        _uiState.update{it.copy(libraryStatus=provider+" • "+index+"/"+total,scanning=true,onlineEnrichment=online,scanDone=index,scanTotal=total,scanTitle=title)}
    }
    fun goHome(){_uiState.update{it.copy(screen=Screen.SYSTEMS,settingsReturn=Screen.SYSTEMS,detailsReturn=Screen.HOME,currentlyHeld=emptySet())}}
    fun rawInput(value:String){if(_uiState.value.screen==Screen.INPUT_TEST)_uiState.update{it.copy(rawInput=value)}}
    fun updateScrapedSystems(systems:List<SampleSystem>,status:String){replaceLibrary(systems,status,preserveSelection=true)}
    fun onEngineReady() { _uiState.update { it.copy(engineReady = true) } }
    fun clearHeld() { _uiState.update { it.copy(currentlyHeld = emptySet()) } }
}

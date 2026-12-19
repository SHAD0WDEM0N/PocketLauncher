package com.example.pocketlauncher

import android.view.KeyEvent
import androidx.lifecycle.ViewModel
import com.example.pocketlauncher.input.PocketButton
import com.example.pocketlauncher.input.PocketInputMapper
import com.example.pocketlauncher.ui.home.emptySystems
import com.example.pocketlauncher.ui.home.SampleSystem
import com.example.pocketlauncher.ui.home.settingsItems
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import com.example.pocketlauncher.ui.input.ButtonEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class LibraryAction { PICK, RESCAN, SCRAPER, MANUAL, CORE_DIAGNOSTIC, HOTKEYS, UPDATE, BIOS, STOP_ENRICHMENT }
enum class Screen { HOME, SYSTEMS, SETTINGS, INPUT_TEST, DETAILS }
data class PocketUiState(
    val screen: Screen = Screen.SYSTEMS,
    val menuIndex: Int = 0,
    val systemIndex: Int = 0,
    val settingsIndex: Int = 0,
    val inspectYaw: Float = 22f,
    val inspectPitch: Float = 8f,
    val systems: List<SampleSystem> = emptySystems,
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
)
class MainViewModel : ViewModel() {
    private val actionsChannel = Channel<LibraryAction>(Channel.BUFFERED)
    val actions = actionsChannel.receiveAsFlow()
    private val _uiState = MutableStateFlow(PocketUiState())
    val uiState: StateFlow<PocketUiState> = _uiState.asStateFlow()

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
        if(current.screen==Screen.DETAILS && button==PocketButton.A){actionsChannel.trySend(LibraryAction.CORE_DIAGNOSTIC);return true}
        if(current.screen==Screen.DETAILS && button==PocketButton.X){if(!current.scanning)actionsChannel.trySend(LibraryAction.MANUAL);return true}
        _uiState.update { s ->
            when (s.screen) {
                Screen.HOME -> when (button) {
                    PocketButton.LEFT -> moveGame(s, -1)
                    PocketButton.RIGHT -> moveGame(s, 1)
                    PocketButton.L1, PocketButton.UP -> moveSystem(s, -1)
                    PocketButton.R1, PocketButton.DOWN -> moveSystem(s, 1)
                    PocketButton.A, PocketButton.X -> s.copy(screen = Screen.DETAILS, inspectYaw = 22f, inspectPitch = 8f)
                    PocketButton.B, PocketButton.SELECT -> s.copy(screen = Screen.SYSTEMS)
                    PocketButton.START, PocketButton.MENU, PocketButton.Y -> s.copy(screen = Screen.SETTINGS, settingsIndex = 0, settingsReturn = Screen.HOME)
                    else -> s
                }
                Screen.SYSTEMS -> when (button) {
                    PocketButton.LEFT, PocketButton.UP, PocketButton.L1 -> moveSystem(s, -1)
                    PocketButton.RIGHT, PocketButton.DOWN, PocketButton.R1 -> moveSystem(s, 1)
                    PocketButton.A -> s.copy(screen = Screen.HOME)
                    PocketButton.B, PocketButton.SELECT -> s
                    PocketButton.START, PocketButton.MENU, PocketButton.Y -> s.copy(screen = Screen.SETTINGS, settingsIndex = 0, settingsReturn = Screen.SYSTEMS)
                    else -> s
                }
                Screen.SETTINGS -> when (button) {
                    PocketButton.UP, PocketButton.LEFT -> s.copy(settingsIndex = Math.floorMod(s.settingsIndex - 1, settingsItems.size))
                    PocketButton.DOWN, PocketButton.RIGHT -> s.copy(settingsIndex = (s.settingsIndex+1)%settingsItems.size)
                    PocketButton.A -> if (s.settingsIndex == 2) s.copy(screen = Screen.INPUT_TEST, currentlyHeld = emptySet(), inputEvents = emptyList()) else s.copy(screen = s.settingsReturn)
                    PocketButton.B, PocketButton.START -> s.copy(screen = s.settingsReturn)
                    else -> s
                }
                Screen.INPUT_TEST -> if (button == PocketButton.B) s.copy(screen = Screen.SETTINGS, currentlyHeld = emptySet()) else s
                Screen.DETAILS -> when (button) {
                    PocketButton.B -> s.copy(screen = Screen.HOME)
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
        val index = Math.floorMod(s.systemIndex + delta, s.systems.size)
        return s.copy(systemIndex = index, systemCarouselPosition=s.systemCarouselPosition+delta, menuIndex = s.rememberedGames[index],carouselPosition=s.rememberedGames[index].toLong())
    }
    fun restoreSelection(system: Int, games: List<Int>) {
        _uiState.update { s ->
            val safeSystem = system.coerceIn(s.systems.indices)
            val safeGames = s.systems.mapIndexed { i, entry -> (games.getOrNull(i) ?: 0).coerceIn(0,(entry.games.size-1).coerceAtLeast(0)) }
            s.copy(systemIndex = safeSystem, systemCarouselPosition=safeSystem.toLong(), menuIndex = safeGames[safeSystem], rememberedGames = safeGames,carouselPosition=safeGames[safeSystem].toLong())
        }
    }
    fun replaceLibrary(systems:List<SampleSystem>,status:String,online:Boolean=false,preserveSelection:Boolean=false) {
        _uiState.update { s ->
            val remembered=systems.mapIndexed { i,sys ->
                val old=s.systems[i].games.getOrNull(s.rememberedGames[i])?.sha1
                val index=sys.games.indexOfFirst{it.sha1==old}
                if(index>=0)index else s.rememberedGames[i].coerceIn(0,(sys.games.size-1).coerceAtLeast(0))
            }
            val index=if(preserveSelection||systems[s.systemIndex].games.isNotEmpty())s.systemIndex else systems.indexOfFirst{it.games.isNotEmpty()}.coerceAtLeast(0)
            val selected=remembered[index]
            val position=if(index==s.systemIndex && selected==s.menuIndex)s.carouselPosition else selected.toLong()
            val systemPosition=if(index==s.systemIndex)s.systemCarouselPosition else index.toLong()
            s.copy(systems=systems,systemIndex=index,systemCarouselPosition=systemPosition,menuIndex=selected,rememberedGames=remembered,carouselPosition=position,
                screen=if(s.screen==Screen.DETAILS&&systems[index].games.isEmpty())Screen.HOME else s.screen,
                scanning=online,onlineEnrichment=online,scanDone=if(online)s.scanDone else 0,scanTotal=if(online)s.scanTotal else 0,
                scanTitle=if(online)s.scanTitle else "",libraryStatus=status)
        }
    }
    fun libraryProgress(status:String,busy:Boolean=true){
        _uiState.update{it.copy(libraryStatus=status,scanning=busy,onlineEnrichment=false,scanDone=0,scanTotal=0,scanTitle=status)}
    }
    fun scrapeProgress(provider:String,index:Int,total:Int,title:String,online:Boolean=false){
        _uiState.update{it.copy(libraryStatus=provider+" • "+index+"/"+total,scanning=true,onlineEnrichment=online,scanDone=index,scanTotal=total,scanTitle=title)}
    }
    fun goHome(){_uiState.update{it.copy(screen=Screen.SYSTEMS,settingsReturn=Screen.SYSTEMS,currentlyHeld=emptySet())}}
    fun rawInput(value:String){if(_uiState.value.screen==Screen.INPUT_TEST)_uiState.update{it.copy(rawInput=value)}}
    fun updateScrapedSystems(systems:List<SampleSystem>,status:String){_uiState.update{it.copy(systems=systems,libraryStatus=status,scanning=false,onlineEnrichment=false,scanDone=0,scanTotal=0,scanTitle="")}}
    fun onEngineReady() { _uiState.update { it.copy(engineReady = true) } }
    fun clearHeld() { _uiState.update { it.copy(currentlyHeld = emptySet()) } }
}

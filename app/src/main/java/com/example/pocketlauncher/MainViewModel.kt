package com.example.pocketlauncher

import android.view.KeyEvent
import androidx.lifecycle.ViewModel
import com.example.pocketlauncher.input.PocketButton
import com.example.pocketlauncher.input.PocketInputMapper
import com.example.pocketlauncher.ui.home.emptySystems
import com.example.pocketlauncher.ui.home.SampleSystem
import com.example.pocketlauncher.ui.home.SampleGame
import com.example.pocketlauncher.library.GameHistory
import com.example.pocketlauncher.apps.AndroidApp
import com.example.pocketlauncher.apps.AndroidAppLibrary
import com.example.pocketlauncher.apps.AndroidAction
import com.example.pocketlauncher.apps.AppPreferences
import com.example.pocketlauncher.apps.AppOption
import com.example.pocketlauncher.apps.AppTab
import com.example.pocketlauncher.apps.DashboardItem
import com.example.pocketlauncher.quick.*
import com.example.pocketlauncher.personalisation.*
import com.example.pocketlauncher.theme.PocketAppearance
import com.example.pocketlauncher.ui.home.settingsItems
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import com.example.pocketlauncher.ui.input.ButtonEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class LibraryAction { PICK, RESCAN, SCRAPER, MANUAL, CORE_DIAGNOSTIC, HOTKEYS, UPDATE, BIOS, MANAGE_SYSTEMS, STOP_ENRICHMENT, PERSONALISATION, GPU_DIAGNOSTIC, TESTER_DIAGNOSTICS, LICENCES, MENU_SOUNDS, BACKGROUND_MUSIC }
enum class Screen { DASHBOARD, ANDROID_APPS, HOME, SYSTEMS, SETTINGS, INPUT_TEST, DETAILS, APPEARANCE, QUICK_LIST }
data class PocketUiState(
    val screen: Screen = Screen.DASHBOARD,
    val menuIndex: Int = 0,
    val systemIndex: Int = 0,
    val settingsIndex: Int = 0,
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
    val settingsReturn: Screen = Screen.DASHBOARD,
    val engineReady: Boolean = false,
    val inputEvents: List<ButtonEvent> = emptyList(),
    val currentlyHeld: Set<PocketButton> = emptySet(),
    val gameHistory:Map<String,GameHistory> = emptyMap(),
    val detailsReturn:Screen = Screen.HOME,
    val appearance:PocketAppearance=PocketAppearance.BLACK,
    val appearanceIndex:Int=0,
    val dashboardItem:DashboardItem=DashboardItem.RETRO,
    val dashboardPinnedId:String?=null,
    val personalisation:Personalisation=Personalisation(),
    val androidApps:List<AndroidApp> = emptyList(),
    val appPreferences:AppPreferences=AppPreferences(),
    val appTab:AppTab=AppTab.ALL,
    val appIndex:Int=0,
    val appsLoading:Boolean=true,
    val appsError:Boolean=false,
    val nativeUsage:Map<String,NativeUsage> = emptyMap(),
    val resumeStates:Map<String,ResumeSlot> = emptyMap(),
    val quickCategory:QuickCategory=QuickCategory.RECENT,
    val quickSort:QuickSort=QuickSort.DEFAULT,
    val quickQuery:String="",
    val quickSelectedId:String?=null,
    val menuSounds:Boolean=true,
    val backgroundMusic:Boolean=true,
) {
    val quickAllEntries:List<QuickEntry> get()=QuickLibrary.collect(systems,gameHistory,androidApps,appPreferences,nativeUsage,resumeStates)
    val quickEntries:List<QuickEntry> get()=QuickLibrary.filter(quickAllEntries,quickCategory,quickQuery,quickSort)
    val recentEntries:List<QuickEntry> get()=QuickLibrary.filter(quickAllEntries,QuickCategory.RECENT,"",QuickSort.DEFAULT)
    val dashboardCards:List<HomeCard> get()=personalisation.home.visible(androidApps,appPreferences.hidden)
    val dashboardItems:List<DashboardItem> get()=dashboardCards.mapNotNull{(it as? HomeCard.Builtin)?.item}
    val dashboardSelection:DashboardItem get()=dashboardItem.takeIf{it in dashboardItems}?:dashboardItems.firstOrNull()?:DashboardItem.RETRO
    val homeSelection:HomeCard get()=dashboardCards.firstOrNull{it is HomeCard.Shortcut&&it.app.id==dashboardPinnedId}
        ?:HomeCard.Builtin(dashboardSelection)
    val visibleAndroidApps:List<AndroidApp> get()=AndroidAppLibrary.filter(androidApps,appPreferences,appTab)
    val selectedAndroidApp:AndroidApp? get()=visibleAndroidApps.getOrNull(appIndex)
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

}
class MainViewModel : ViewModel() {
    private val actionsChannel = Channel<LibraryAction>(Channel.BUFFERED)
    val actions = actionsChannel.receiveAsFlow()
    // Independent from ROM loading and enrichment; native launches never wait for a scraper.
    private val androidActionsChannel=Channel<AndroidAction>(Channel.BUFFERED)
    val androidActions=androidActionsChannel.receiveAsFlow()
    private val quickActionsChannel=Channel<QuickAction>(Channel.BUFFERED)
    val quickActions=quickActionsChannel.receiveAsFlow()
    private val _uiState = MutableStateFlow(PocketUiState())
    val uiState: StateFlow<PocketUiState> = _uiState.asStateFlow()
    private var persistPersonalisation:(Personalisation)->Unit={}
    private var preferredStorePackage:String?=null
    private var appDiscoveryReady=false
    private fun reconcileStores(value:Personalisation,apps:List<AndroidApp>,hidden:Set<String>):Personalisation{
        val safe=value.copy(home=value.home.normalised())
        if(!appDiscoveryReady&&safe.storeMode!=StoreMode.OFF)return safe
        return StoreShortcuts.reconcile(safe,apps,hidden,preferredStorePackage)
    }
    fun attachPersonalisation(value:Personalisation,persist:(Personalisation)->Unit){
        persistPersonalisation=persist
        _uiState.update{it.copy(personalisation=value.copy(home=value.home.normalised()))}
    }
    fun updatePersonalisation(value:Personalisation){
        val state=_uiState.value
        val safe=reconcileStores(value,state.androidApps,state.appPreferences.hidden)
        persistPersonalisation(safe)
        _uiState.update{it.copy(personalisation=safe)}
    }
    fun toggleHomePin(id:String):Boolean{
        val s=_uiState.value
        val layout=s.personalisation.home
        if(id !in layout.pins&&(id in s.appPreferences.hidden||s.androidApps.none{it.id==id}))return false
        val next=layout.togglePin(id)
        if(next==layout)return false
        val value=if(id in layout.pins)StoreShortcuts.unpin(s.personalisation,id,s.androidApps,s.appPreferences.hidden,preferredStorePackage)
            else s.personalisation.copy(home=next)
        updatePersonalisation(value)
        return true
    }
    private var saveAppPreferences:(AppPreferences)->Unit={}
    fun attachAppPreferences(preferences:AppPreferences,persist:(AppPreferences)->Unit){
        saveAppPreferences=persist
        _uiState.update{s->retainAppSelection(s,s.copy(appPreferences=preferences))}
    }
    fun appsLoading(){_uiState.update{it.copy(appsLoading=true,appsError=false)}}
    fun appsFailed(){_uiState.update{it.copy(appsLoading=false,appsError=true)}}
    fun replaceAndroidApps(apps:List<AndroidApp>,preferredStore:String?=null){
        val ordered=AndroidAppLibrary.ordered(apps)
        appDiscoveryReady=true
        preferredStorePackage=preferredStore
        val current=_uiState.value
        val value=reconcileStores(current.personalisation,ordered,current.appPreferences.hidden)
        if(value!=current.personalisation)persistPersonalisation(value)
        _uiState.update{s->retainAppSelection(s,s.copy(androidApps=ordered,appsLoading=false,appsError=false,personalisation=value))}
    }
    private fun retainAppSelection(old:PocketUiState,next:PocketUiState)=next.copy(
        appIndex=AndroidAppLibrary.retain(old.visibleAndroidApps,old.appIndex,next.visibleAndroidApps))
    fun selectAppTab(tab:AppTab){
        _uiState.update{s->if(s.screen==Screen.ANDROID_APPS&&tab!=s.appTab)s.copy(appTab=tab,appIndex=0) else s}
    }
    fun refreshNativeUsage(records:Map<String,NativeUsage>){
        _uiState.update{it.copy(nativeUsage=records)}
    }
    fun refreshResumeStates(states:Map<String,ResumeSlot>){
        _uiState.update{it.copy(resumeStates=states)}
    }
    fun requestQuickSearch(){
        if(_uiState.value.screen in listOf(Screen.DASHBOARD,Screen.QUICK_LIST))quickActionsChannel.trySend(QuickAction.Search)
    }
    fun searchQuick(query:String){
        _uiState.update{s->if(s.screen in listOf(Screen.DASHBOARD,Screen.QUICK_LIST))
            s.copy(screen=Screen.QUICK_LIST,quickCategory=QuickCategory.SEARCH,quickSort=QuickSort.DEFAULT,
                quickQuery=query.trim().take(120),quickSelectedId=null) else s}
    }
    fun cycleQuickSort(){
        _uiState.update{s->if(s.screen==Screen.QUICK_LIST)
            s.copy(quickSort=QuickSort.entries[(s.quickSort.ordinal+1)%QuickSort.entries.size]) else s}
    }
    fun focusQuickEntry(id:String){
        _uiState.update{s->if(s.screen==Screen.QUICK_LIST&&s.quickEntries.any{it.id==id})s.copy(quickSelectedId=id) else s}
    }
    fun openQuickEntry(id:String){
        val s=_uiState.value
        if(s.screen!=Screen.QUICK_LIST)return
        val entry=s.quickEntries.firstOrNull{it.id==id}?:return
        _uiState.update{it.copy(quickSelectedId=id)}
        when(entry){
            is QuickEntry.Retro->quickActionsChannel.trySend(QuickAction.Play(entry.system.shortName,entry.game.sha1,
                if(s.quickCategory==QuickCategory.RECENT) entry.resume else null))
            is QuickEntry.Native->androidActionsChannel.trySend(AndroidAction.Launch(entry.app))
        }
    }
    fun selectDashboard(item:DashboardItem){
        val current=_uiState.value
        if(current.screen!=Screen.DASHBOARD||item !in current.dashboardItems)return
        _uiState.update{s->s.copy(dashboardItem=item,dashboardPinnedId=null,screen=when(item){
            DashboardItem.RETRO->Screen.SYSTEMS
            DashboardItem.APPS->Screen.ANDROID_APPS
            DashboardItem.SETTINGS->Screen.DASHBOARD
            DashboardItem.RECENT->Screen.QUICK_LIST
        },quickCategory=QuickCategory.RECENT,quickSort=QuickSort.DEFAULT,quickQuery="",quickSelectedId=null)}
        when(item){
            DashboardItem.SETTINGS->androidActionsChannel.trySend(AndroidAction.Settings)
            DashboardItem.APPS->androidActionsChannel.trySend(AndroidAction.Refresh)
            DashboardItem.RECENT->quickActionsChannel.trySend(QuickAction.Refresh)
            else->Unit
        }
    }
    fun focusDashboard(item:DashboardItem){
        _uiState.update{s->if(s.screen==Screen.DASHBOARD&&item in s.dashboardItems)s.copy(dashboardItem=item,dashboardPinnedId=null) else s}
    }
    fun selectPinnedApp(id:String){
        val s=_uiState.value
        if(s.screen!=Screen.DASHBOARD)return
        val app=s.dashboardCards.filterIsInstance<HomeCard.Shortcut>().firstOrNull{it.app.id==id}?.app?:return
        _uiState.update{it.copy(dashboardPinnedId=id)}
        androidActionsChannel.trySend(AndroidAction.Launch(app))
    }
    fun focusPinnedApp(id:String){
        _uiState.update{s->if(s.screen==Screen.DASHBOARD&&s.dashboardCards.any{it is HomeCard.Shortcut&&it.app.id==id})
            s.copy(dashboardPinnedId=id) else s}
    }
    private fun moveDashboard(s:PocketUiState,delta:Int):PocketUiState{
        val cards=s.dashboardCards
        val index=cards.indexOfFirst{it.key==s.homeSelection.key}.coerceAtLeast(0)
        return when(val next=cards[Math.floorMod(index+delta,cards.size)]){
            is HomeCard.Builtin->s.copy(dashboardItem=next.item,dashboardPinnedId=null)
            is HomeCard.Shortcut->s.copy(dashboardPinnedId=next.app.id)
        }
    }
    /** Touch scrolling updates focus without launching or modifying the app. */
    fun focusAndroidApp(id:String){
        _uiState.update{s->
            if(s.screen!=Screen.ANDROID_APPS)s
            else s.visibleAndroidApps.indexOfFirst{it.id==id}.let{index->
                if(index<0||index==s.appIndex)s else s.copy(appIndex=index)
            }
        }
    }
    fun launchAndroidApp(id:String){
        val s=_uiState.value
        if(s.screen!=Screen.ANDROID_APPS)return
        val index=s.visibleAndroidApps.indexOfFirst{it.id==id}
        if(index<0)return
        val app=s.visibleAndroidApps[index]
        _uiState.update{it.copy(appIndex=index)}
        androidActionsChannel.trySend(AndroidAction.Launch(app))
    }
    fun manageAndroidApp(id:String){
        val s=_uiState.value
        if(s.screen!=Screen.ANDROID_APPS)return
        val index=s.visibleAndroidApps.indexOfFirst{it.id==id}
        if(index<0)return
        val app=s.visibleAndroidApps[index]
        _uiState.update{it.copy(appIndex=index)}
        androidActionsChannel.trySend(AndroidAction.Manage(app))
    }
    fun updateAppOption(id:String,option:AppOption){
        val s=_uiState.value
        if(s.androidApps.none{it.id==id})return
        val next=when(option){
            AppOption.FAVOURITE->s.appPreferences.toggleFavourite(id)
            AppOption.HIDE->s.appPreferences.toggleHidden(id)
            AppOption.MARK_GAME->s.appPreferences.classify(id,true)
            AppOption.MARK_APP->s.appPreferences.classify(id,false)
            AppOption.AUTO_CATEGORY->s.appPreferences.classify(id,null)
        }
        saveAppPreferences(next)
        val value=reconcileStores(s.personalisation,s.androidApps,next.hidden)
        if(value!=s.personalisation)persistPersonalisation(value)
        _uiState.update{current->retainAppSelection(current,current.copy(appPreferences=next,personalisation=value))}
    }
    private fun settingsBack(s:PocketUiState)=if(s.settingsReturn==Screen.HOME&&!s.hasVisibleSystems)Screen.SYSTEMS else s.settingsReturn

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
        _uiState.update{s->s.copy(gameHistory=records)}
    }
    private fun toggleFavourite(key:String?){
        if(key==null)return
        val old=_uiState.value.gameHistory[key]?:GameHistory()
        val next=old.copy(favourite=!old.favourite)
        saveFavourite(key,next.favourite)
        _uiState.update{s->
            val records=if(next==GameHistory())s.gameHistory-key else s.gameHistory+(key to next)
            s.copy(gameHistory=records)
        }
    }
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
        if(current.onlineEnrichment && button==PocketButton.Y && current.screen in listOf(Screen.SYSTEMS,Screen.HOME,Screen.DASHBOARD)){
            actionsChannel.trySend(LibraryAction.STOP_ENRICHMENT);return true
        }
        if(current.screen==Screen.DASHBOARD&&button==PocketButton.A){when(val card=current.homeSelection){
            is HomeCard.Builtin->selectDashboard(card.item)
            is HomeCard.Shortcut->selectPinnedApp(card.app.id)
        };return true}
        if(current.screen==Screen.DASHBOARD&&button==PocketButton.SELECT){requestQuickSearch();return true}
        if(current.screen==Screen.QUICK_LIST){
            when(button){
                PocketButton.A->{QuickLibrary.selected(current.quickEntries,current.quickSelectedId)?.let{openQuickEntry(it.id)};return true}
                PocketButton.Y->{if(current.quickCategory==QuickCategory.SEARCH)cycleQuickSort();return true}
                PocketButton.SELECT->{requestQuickSearch();return true}
                else->Unit
            }
        }
        if(current.screen==Screen.ANDROID_APPS){
            when(button){
                PocketButton.A->{current.selectedAndroidApp?.let{launchAndroidApp(it.id)};return true}
                PocketButton.X->{current.selectedAndroidApp?.let{updateAppOption(it.id,AppOption.FAVOURITE)};return true}
                PocketButton.Y->{current.selectedAndroidApp?.let{manageAndroidApp(it.id)};return true}
                else->Unit
            }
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
        if(current.screen==Screen.SETTINGS && button==PocketButton.A && settingsItems.getOrNull(current.settingsIndex)=="Default home app"){
            androidActionsChannel.trySend(AndroidAction.HomeRole);return true
        }
        if(current.screen==Screen.SETTINGS&&button==PocketButton.A&&settingsItems.getOrNull(current.settingsIndex)=="Personalisation"){
            actionsChannel.trySend(LibraryAction.PERSONALISATION);return true
        }
        if(current.screen==Screen.SETTINGS&&button==PocketButton.A&&settingsItems.getOrNull(current.settingsIndex)=="GPU diagnostics"){
            actionsChannel.trySend(LibraryAction.GPU_DIAGNOSTIC);return true
        }
        if(current.screen==Screen.SETTINGS&&button==PocketButton.A&&settingsItems.getOrNull(current.settingsIndex)=="Tester diagnostics"){
            actionsChannel.trySend(LibraryAction.TESTER_DIAGNOSTICS);return true
        }
        if(current.screen==Screen.SETTINGS&&button==PocketButton.A&&settingsItems.getOrNull(current.settingsIndex)=="Licences"){
            actionsChannel.trySend(LibraryAction.LICENCES);return true
        }
        if(current.screen==Screen.SETTINGS&&button==PocketButton.A&&settingsItems.getOrNull(current.settingsIndex)=="Menu sounds"){
            actionsChannel.trySend(LibraryAction.MENU_SOUNDS);return true
        }
        if(current.screen==Screen.SETTINGS&&button==PocketButton.A&&settingsItems.getOrNull(current.settingsIndex)=="Background music"){
            actionsChannel.trySend(LibraryAction.BACKGROUND_MUSIC);return true
        }
        if(current.screen==Screen.APPEARANCE&&button==PocketButton.A){applyAppearance();return true}
        if(current.screen==Screen.DETAILS && button==PocketButton.SELECT){toggleFavourite(current.currentGameHistoryKey);return true}
        if(current.screen==Screen.HOME && button==PocketButton.X){toggleFavourite(current.currentGameHistoryKey);return true}
        if(current.screen==Screen.DETAILS && button==PocketButton.A){actionsChannel.trySend(LibraryAction.CORE_DIAGNOSTIC);return true}
        if(current.screen==Screen.DETAILS && button==PocketButton.X){if(!current.scanning)actionsChannel.trySend(LibraryAction.MANUAL);return true}
        _uiState.update { s ->
            when (s.screen) {
                Screen.DASHBOARD -> when(button){
                    PocketButton.LEFT,PocketButton.UP,PocketButton.L1 -> moveDashboard(s,-1)
                    PocketButton.RIGHT,PocketButton.DOWN,PocketButton.R1 -> moveDashboard(s,1)
                    PocketButton.START,PocketButton.MENU -> s.copy(screen=Screen.SETTINGS,settingsIndex=0,settingsReturn=Screen.DASHBOARD)
                    else->s
                }
                Screen.QUICK_LIST -> when(button){
                    PocketButton.UP,PocketButton.LEFT -> s.copy(quickSelectedId=QuickLibrary.move(s.quickEntries,s.quickSelectedId,-1))
                    PocketButton.DOWN,PocketButton.RIGHT -> s.copy(quickSelectedId=QuickLibrary.move(s.quickEntries,s.quickSelectedId,1))
                    PocketButton.B -> s.copy(screen=Screen.DASHBOARD,dashboardItem=s.dashboardSelection)
                    else->s
                }
                Screen.ANDROID_APPS -> when(button){
                    PocketButton.LEFT,PocketButton.RIGHT,PocketButton.UP,PocketButton.DOWN -> s.copy(appIndex=AndroidAppLibrary.move(s.appIndex,s.visibleAndroidApps.size,
                        when(button){PocketButton.LEFT->-1;PocketButton.RIGHT->1;else->0},
                        when(button){PocketButton.UP->-1;PocketButton.DOWN->1;else->0}))
                    PocketButton.L1,PocketButton.R1 -> s.copy(appTab=AppTab.entries[Math.floorMod(s.appTab.ordinal+(if(button==PocketButton.L1)-1 else 1),AppTab.entries.size)],appIndex=0)
                    PocketButton.B -> s.copy(screen=Screen.DASHBOARD,dashboardItem=DashboardItem.APPS,dashboardPinnedId=null)
                    PocketButton.START,PocketButton.MENU -> s.copy(screen=Screen.SETTINGS,settingsIndex=0,settingsReturn=Screen.ANDROID_APPS)
                    else->s
                }
                Screen.HOME -> when (button) {
                    PocketButton.LEFT -> moveGame(s, -1)
                    PocketButton.RIGHT -> moveGame(s, 1)
                    PocketButton.L1, PocketButton.UP -> moveSystem(s, -1)
                    PocketButton.R1, PocketButton.DOWN -> moveSystem(s, 1)
                    PocketButton.A -> s.copy(screen = Screen.DETAILS, detailsReturn=Screen.HOME)
                    PocketButton.B, PocketButton.SELECT -> s.copy(screen = Screen.SYSTEMS)
                    PocketButton.START, PocketButton.MENU, PocketButton.Y -> s.copy(screen = Screen.SETTINGS, settingsIndex = 0, settingsReturn = Screen.HOME)
                    else -> s
                }
                Screen.SYSTEMS -> when (button) {
                    PocketButton.LEFT, PocketButton.UP, PocketButton.L1 -> moveSystem(s, -1)
                    PocketButton.RIGHT, PocketButton.DOWN, PocketButton.R1 -> moveSystem(s, 1)
                    PocketButton.A -> s.copy(screen = Screen.HOME)
                    PocketButton.B -> s.copy(screen=Screen.DASHBOARD,dashboardItem=DashboardItem.RETRO,dashboardPinnedId=null)
                    PocketButton.START, PocketButton.MENU, PocketButton.Y -> s.copy(screen = Screen.SETTINGS, settingsIndex = 0, settingsReturn = Screen.SYSTEMS)
                    else -> s
                }
                Screen.SETTINGS -> when (button) {
                    PocketButton.UP, PocketButton.LEFT -> s.copy(settingsIndex = Math.floorMod(s.settingsIndex - 1, settingsItems.size))
                    PocketButton.DOWN, PocketButton.RIGHT -> s.copy(settingsIndex = (s.settingsIndex+1)%settingsItems.size)
                    PocketButton.A -> when(settingsItems[s.settingsIndex]){
                        "Controller diagnostics"->s.copy(screen=Screen.INPUT_TEST,currentlyHeld=emptySet(),inputEvents=emptyList())
                        "Appearance"->s.copy(screen=Screen.APPEARANCE,appearanceIndex=s.appearance.ordinal)
                        else->s.copy(screen=settingsBack(s))
                    }
                    PocketButton.B, PocketButton.START -> s.copy(screen = settingsBack(s))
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
                settingsReturn=if(visible.isEmpty()&&s.settingsReturn==Screen.HOME)Screen.SYSTEMS else s.settingsReturn)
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
            next.copy(systemIndex=index,systemCarouselPosition=systemPosition,menuIndex=selected,rememberedGames=remembered,carouselPosition=position,screen=screen,
                settingsReturn=if(visible.isEmpty()&&s.settingsReturn==Screen.HOME)Screen.SYSTEMS else s.settingsReturn,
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
    fun goHome(){_uiState.update{it.copy(screen=Screen.DASHBOARD,dashboardItem=DashboardItem.RETRO,dashboardPinnedId=null,settingsReturn=Screen.DASHBOARD,detailsReturn=Screen.HOME,currentlyHeld=emptySet())}}
    fun audioSettings(sounds:Boolean,music:Boolean){_uiState.update{it.copy(menuSounds=sounds,backgroundMusic=music)}}
    fun rawInput(value:String){if(_uiState.value.screen==Screen.INPUT_TEST)_uiState.update{it.copy(rawInput=value)}}
    fun updateScrapedSystems(systems:List<SampleSystem>,status:String){replaceLibrary(systems,status,preserveSelection=true)}
    fun onEngineReady() { _uiState.update { it.copy(engineReady = true) } }
    fun clearHeld() { _uiState.update { it.copy(currentlyHeld = emptySet()) } }
}

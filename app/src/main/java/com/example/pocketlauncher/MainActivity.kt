package com.example.pocketlauncher

import android.os.Bundle
import android.os.Build
import android.app.role.RoleManager
import android.content.pm.PackageManager
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.InputDevice
import android.os.Handler
import android.os.Looper
import com.example.pocketlauncher.input.PocketButton
import com.example.pocketlauncher.input.StickDirection
import com.example.pocketlauncher.ui.home.emptySystems
import com.example.pocketlauncher.library.RomLibrary
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import android.content.Intent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.provider.Settings
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import com.example.pocketlauncher.apps.AndroidApp
import com.example.pocketlauncher.apps.AndroidAppCatalog
import com.example.pocketlauncher.apps.AndroidAction
import com.example.pocketlauncher.apps.AppPreferences
import com.example.pocketlauncher.apps.AppOption
import com.example.pocketlauncher.personalisation.*
import com.example.pocketlauncher.quick.*
import com.example.pocketlauncher.ui.home.SampleGame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.example.pocketlauncher.theme.PocketLauncherTheme
import com.example.pocketlauncher.theme.AppearancePreferences

/**
 * MainActivity — single-activity host for PocketLauncher.
 *
 * Responsibilities:
 *   1. Full-screen immersive mode (edge-to-edge, no system chrome).
 *   2. Route all hardware [KeyEvent]s through [MainViewModel.onKeyEvent].
 *   3. Host the Compose navigation graph.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private val library by lazy { RomLibrary(applicationContext) }
    private val launcherAudio by lazy{com.example.pocketlauncher.audio.LauncherAudio(applicationContext)}
    private val historyStore by lazy{com.example.pocketlauncher.library.GameHistoryStore(applicationContext)}
    private val appCatalog by lazy{AndroidAppCatalog(applicationContext)}
    private val nativeUsageStore by lazy{NativeUsageStore(applicationContext)}
    private var resumeIndexJob:kotlinx.coroutines.Job?=null
    private fun refreshQuickStates(){
        resumeIndexJob?.cancel()
        resumeIndexJob=lifecycleScope.launch{
            try{
                viewModel.refreshResumeStates(withContext(Dispatchers.IO){
                    ResumeIndex.scan(java.io.File(filesDir,"libretro/states"))
                })
            }catch(e:CancellationException){throw e}
             catch(_:Exception){viewModel.refreshResumeStates(emptyMap())}
        }
    }
    private val appPreferences by lazy{getSharedPreferences("android_collection",MODE_PRIVATE)}
    private var appsJob:kotlinx.coroutines.Job?=null
    private var appsReceiverRegistered=false
    private var nativeLaunching=false
    private val appChanges=object:BroadcastReceiver(){
        override fun onReceive(context:Context?,intent:Intent?){refreshAndroidApps()}
    }
    private fun refreshAndroidApps(){
        appsJob?.cancel()
        viewModel.appsLoading()
        appsJob=lifecycleScope.launch {
            try{
                val (apps,preferred)=withContext(Dispatchers.IO){appCatalog.discover() to appCatalog.preferredStorePackage()}
                viewModel.replaceAndroidApps(apps,preferred)
            }catch(e:CancellationException){throw e}
            catch(_:Exception){viewModel.appsFailed()}
        }
    }
    private fun readAppPreferences()=AppPreferences(
        favourites=appPreferences.getStringSet("favourites",emptySet()).orEmpty().toSet(),
        hidden=appPreferences.getStringSet("hidden",emptySet()).orEmpty().toSet(),
        markedGames=appPreferences.getStringSet("marked_games",emptySet()).orEmpty().toSet(),
        markedApps=appPreferences.getStringSet("marked_apps",emptySet()).orEmpty().toSet())
    private fun persistAppPreferences(prefs:AppPreferences){
        appPreferences.edit().putStringSet("favourites",prefs.favourites.toSet())
            .putStringSet("hidden",prefs.hidden.toSet()).putStringSet("marked_games",prefs.markedGames.toSet())
            .putStringSet("marked_apps",prefs.markedApps.toSet()).apply()
    }
    private fun launchNative(intent:Intent):Boolean{
        if(nativeLaunching||gameRunning||pickingFolder||isFinishing||isDestroyed)return false
        nativeLaunching=true
        try{startActivity(intent);return true}
        catch(_:android.content.ActivityNotFoundException){
            nativeLaunching=false
            Toast.makeText(this,"Application is no longer available.",Toast.LENGTH_SHORT).show()
            refreshAndroidApps()
        }catch(_:SecurityException){
            nativeLaunching=false
            Toast.makeText(this,"Android blocked access to this application.",Toast.LENGTH_SHORT).show()
            refreshAndroidApps()
        }
        return false
    }
    private fun launchNativeApp(app:AndroidApp){
        // Never record a rejected or blocked launch.
        if(launchNative(appCatalog.launchIntent(app))){
            launcherAudio.launch()
            try{
                val record=nativeUsageStore.record(app.id)
                viewModel.refreshNativeUsage(viewModel.uiState.value.nativeUsage+(app.id to record))
            }catch(e:Exception){android.util.Log.w("PocketLauncher","Could not record native launch",e)}
        }
    }
    private fun quickSearchDialog(){
        if(isFinishing||isDestroyed||gameRunning||nativeLaunching||pickingFolder)return
        val themed=android.view.ContextThemeWrapper(this,AppearancePreferences.dialogStyle(this))
        val input=android.widget.EditText(themed).apply{
            hint="Game or app name"
            setSingleLine(true)
            inputType=android.text.InputType.TYPE_CLASS_TEXT
            imeOptions=android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            filters=arrayOf(android.text.InputFilter.LengthFilter(120))
            setText(viewModel.uiState.value.quickQuery)
            setSelection(text.length)
        }
        val inset=(20*resources.displayMetrics.density).toInt()
        val frame=android.widget.FrameLayout(themed).apply{
            setPadding(inset,0,inset,0)
            addView(input,android.widget.FrameLayout.LayoutParams(-1,-2))
        }
        val dialog=android.app.AlertDialog.Builder(themed).setTitle("Search games & apps")
            .setView(frame).setPositiveButton("Search"){_,_->viewModel.searchQuick(input.text.toString())}
            .setNegativeButton("Cancel",null).create()
        input.setOnEditorActionListener{_,action,_->
            if(action==android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH){
                dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick();true
            }else false
        }
        showControllerDialog(dialog)
        dialog.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE or android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        input.requestFocus()
        input.post{
            if(dialog.isShowing)(getSystemService(Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager)
                .showSoftInput(input,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
        }
    }
    // Home is always user-controlled. Older Android and firmware without the role UI
    // can use the standard Default apps / Home app settings instead.
    @Suppress("DEPRECATION")
    private fun isDefaultHome():Boolean {
        if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.Q){
            val roles=getSystemService(RoleManager::class.java)
            if(roles!=null && roles.isRoleAvailable(RoleManager.ROLE_HOME))
                return roles.isRoleHeld(RoleManager.ROLE_HOME)
        }
        val home=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return packageManager.resolveActivity(home,PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName==packageName
    }
    private var homeRolePending=false
    private val homeRoleLauncher=registerForActivityResult(ActivityResultContracts.StartActivityForResult()){
        homeRolePending=false
        if(isDefaultHome()){
            viewModel.goHome()
            Toast.makeText(this,"PocketLauncher is your home app.",Toast.LENGTH_SHORT).show()
        }
    }
    private fun openHomeSettings(){
        if(nativeLaunching||gameRunning||pickingFolder||homeRolePending)return
        nativeLaunching=true
        try{
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        }catch(_:RuntimeException){
            nativeLaunching=false
            launchNative(Intent(Settings.ACTION_SETTINGS))
        }
    }
    private fun requestHomeRole(){
        if(nativeLaunching||gameRunning||pickingFolder||homeRolePending)return
        if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.Q){
            val roles=getSystemService(RoleManager::class.java)
            if(roles!=null&&roles.isRoleAvailable(RoleManager.ROLE_HOME)&&!roles.isRoleHeld(RoleManager.ROLE_HOME)){
                try{
                    homeRolePending=true
                    homeRoleLauncher.launch(roles.createRequestRoleIntent(RoleManager.ROLE_HOME))
                    return
                }catch(_:RuntimeException){homeRolePending=false}
            }
        }
        openHomeSettings()
    }
    private fun homeRoleMenu(){
        if(isFinishing||isDestroyed||gameRunning||nativeLaunching||pickingFolder||homeRolePending)return
        val active=isDefaultHome()
        val dialog=android.app.AlertDialog.Builder(this,AppearancePreferences.dialogStyle(this))
            .setTitle("Default home app")
            .setMessage(if(active)"PocketLauncher is currently your home app. Press the system Home button to return to the dashboard. You can switch launchers at any time."
                else "Make PocketLauncher your Android home app. Android will ask you to confirm. You can switch back at any time.")
            .setPositiveButton(if(active)"Change home app" else "Set as home"){_,_->if(active)openHomeSettings() else requestHomeRole()}
            .setNeutralButton(if(active)"Android settings" else "Home settings"){_,_->if(active)launchNative(Intent(Settings.ACTION_SETTINGS)) else openHomeSettings()}
            .setNegativeButton("Back",null).create()
        showControllerDialog(dialog)
    }
    private fun androidAppOptions(app:AndroidApp){
        if(isFinishing||isDestroyed||gameRunning||nativeLaunching||pickingFolder)return
        val state=viewModel.uiState.value
        if(state.androidApps.none{it.id==app.id})return
        val prefs=state.appPreferences
        val options=mutableListOf(
            (if(app.id in prefs.favourites)"Remove favourite" else "Add to favourites") to AppOption.FAVOURITE,
            (if(app.id in prefs.hidden)"Show in library" else "Hide from library") to AppOption.HIDE,
            (if(prefs.isGame(app))"Mark as app" else "Mark as game") to (if(prefs.isGame(app))AppOption.MARK_APP else AppOption.MARK_GAME)
        )
        if(app.id in prefs.markedGames||app.id in prefs.markedApps)options.add("Automatic category" to AppOption.AUTO_CATEGORY)
        val pinned=app.id in state.personalisation.home.pins
        val labels=options.map{it.first}.toMutableList()
        if(pinned||app.id !in prefs.hidden)labels.add(if(pinned)"Unpin from home" else "Pin to home")
        val uninstall=if(canUninstall(app.packageName))labels.size else -1
        if(uninstall>=0)labels.add("Uninstall")
        val dialog=android.app.AlertDialog.Builder(this,AppearancePreferences.dialogStyle(this))
            .setTitle(app.label).setItems(labels.toTypedArray()){_,i->
                // Android shows its own confirmation; the package receiver refreshes the library.
                if(i==uninstall)keepPlaceOnResume=launchNative(Intent(Intent.ACTION_DELETE,android.net.Uri.fromParts("package",app.packageName,null)))
                else if(i<options.size)viewModel.updateAppOption(app.id,options[i].second)
                else if(!viewModel.toggleHomePin(app.id))Toast.makeText(this,"Unable to pin app (limit ${HomeLayout.MAX_PINS})",Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Back",null).create()
        showControllerDialog(dialog)
    }

    /** User-installed apps only: system apps cannot be removed, and never offer to remove ourselves. */
    private fun canUninstall(target:String):Boolean {
        if(target==packageName)return false
        val info=try{packageManager.getApplicationInfo(target,0)}
            catch(_:android.content.pm.PackageManager.NameNotFoundException){return false}
        return info.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM==0
    }

    private fun changePersonalisation(change:(Personalisation)->Personalisation){
        viewModel.updatePersonalisation(change(viewModel.uiState.value.personalisation))
    }
    private fun personalisationMenu(){
        if(isFinishing||isDestroyed||gameRunning||nativeLaunching||pickingFolder)return
        val value=viewModel.uiState.value.personalisation
        val rows=arrayOf("Home layout","Pin application","Accent colour • "+value.accent.label,
            "Navigation animations • "+if(value.animate)"On" else "Off",
            "System icons • "+value.systemArt.label,
            "App Store shortcut • "+value.storeMode.label)
        val dialog=android.app.AlertDialog.Builder(this,AppearancePreferences.dialogStyle(this))
            .setTitle("Personalisation").setItems(rows){_,i->
                when(i){
                    0->homeLayoutMenu()
                    1->pinPicker()
                    2->accentMenu()
                    3->{changePersonalisation{it.copy(animate=!it.animate)};personalisationMenu()}
                    4->systemArtMenu()
                    5->storeShortcutMenu()
                }
            }.setNegativeButton("Back",null).create()
        showControllerDialog(dialog)
    }
    private fun accentMenu(){
        val current=viewModel.uiState.value.personalisation.accent
        showControllerDialog(android.app.AlertDialog.Builder(this,AppearancePreferences.dialogStyle(this))
            .setTitle("Accent colour").setItems(PocketAccent.entries.map{it.label+if(it==current)" • Selected" else ""}.toTypedArray()){_,i->
                changePersonalisation{it.copy(accent=PocketAccent.entries[i])};personalisationMenu()
            }.setNegativeButton("Back"){_,_->personalisationMenu()}.setOnCancelListener{personalisationMenu()}.create())
    }
    private fun storeShortcutMenu(){
        val state=viewModel.uiState.value
        val current=state.personalisation.storeMode
        val modes=StoreMode.entries.filter{mode->mode.packageName==null||
            state.androidApps.any{it.packageName==mode.packageName&&it.id !in state.appPreferences.hidden}}
        showControllerDialog(android.app.AlertDialog.Builder(this,AppearancePreferences.dialogStyle(this))
            .setTitle("App Store shortcut").setItems(modes.map{it.label+if(it==current)" • Selected" else ""}.toTypedArray()){_,i->
                changePersonalisation{it.copy(storeMode=modes[i])};personalisationMenu()
            }.setNegativeButton("Back"){_,_->personalisationMenu()}.setOnCancelListener{personalisationMenu()}.create())
    }
    private fun systemArtMenu(){
        val current=viewModel.uiState.value.personalisation.systemArt
        showControllerDialog(android.app.AlertDialog.Builder(this,AppearancePreferences.dialogStyle(this))
            .setTitle("System icons").setItems(SystemArtStyle.entries.map{it.label+if(it==current)" • Selected" else ""}.toTypedArray()){_,i->
                changePersonalisation{it.copy(systemArt=SystemArtStyle.entries[i])};personalisationMenu()
            }.setNegativeButton("Back"){_,_->personalisationMenu()}.setOnCancelListener{personalisationMenu()}.create())
    }
    private fun cardLabel(key:String,state:PocketUiState):String{
        val builtin=HomeLayout.builtin(key)
        if(builtin!=null)return builtin.title+if(builtin in state.personalisation.home.hidden)" • Hidden" else ""
        val id=HomeLayout.pinId(key).orEmpty()
        val app=state.androidApps.firstOrNull{it.id==id}
        return (app?.label?:id.substringBefore('/'))+when{
            app==null->" • Not installed"
            id in state.appPreferences.hidden->" • Hidden in library"
            id==state.personalisation.managedStoreId->" • Automatic store"
            else->" • Shortcut"
        }
    }
    private fun homeLayoutMenu(){
        val state=viewModel.uiState.value
        val order=state.personalisation.home.normalised().order
        val rows=order.map{cardLabel(it,state)}+"Reset order & visibility"
        val dialog=android.app.AlertDialog.Builder(this,AppearancePreferences.dialogStyle(this))
            .setTitle("Home layout").setItems(rows.toTypedArray()){_,i->
                if(i==order.size){changePersonalisation{it.copy(home=it.home.resetOrder())};homeLayoutMenu()}
                else homeCardMenu(order[i])
            }.setNegativeButton("Back"){_,_->personalisationMenu()}.setOnCancelListener{personalisationMenu()}.create()
        showControllerDialog(dialog)
    }
    private fun homeCardMenu(key:String){
        val state=viewModel.uiState.value
        val layout=state.personalisation.home.normalised()
        val index=layout.order.indexOf(key)
        if(index<0){homeLayoutMenu();return}
        val options=mutableListOf<Pair<String,(HomeLayout)->HomeLayout>>()
        if(index>0)options.add("Move earlier" to {it.move(key,-1)})
        if(index<layout.order.lastIndex)options.add("Move later" to {it.move(key,1)})
        val item=HomeLayout.builtin(key)
        if(item!=null&&item in HomeLayout.optional){
            options.add((if(item in layout.hidden)"Show on home" else "Hide from home") to {it.toggleBuiltin(item)})
        }
        val pinId=HomeLayout.pinId(key)
        val labels=options.map{it.first}.toMutableList()
        if(pinId!=null)labels.add("Unpin from home")
        showControllerDialog(android.app.AlertDialog.Builder(this,AppearancePreferences.dialogStyle(this))
            .setTitle(cardLabel(key,state)).setItems(labels.toTypedArray()){_,i->
                if(i<options.size)changePersonalisation{it.copy(home=options[i].second(it.home))}
                else if(pinId!=null)viewModel.toggleHomePin(pinId)
                homeLayoutMenu()
            }.setNegativeButton("Back"){_,_->homeLayoutMenu()}.setOnCancelListener{homeLayoutMenu()}.create())
    }
    private fun pinPicker(){
        val state=viewModel.uiState.value
        val pins=state.personalisation.home.pins
        val apps=state.androidApps.filter{it.id !in pins&&it.id !in state.appPreferences.hidden}
        val builder=android.app.AlertDialog.Builder(this,AppearancePreferences.dialogStyle(this)).setTitle("Pin application")
            .setNegativeButton("Back"){_,_->personalisationMenu()}.setOnCancelListener{personalisationMenu()}
        if(pins.size>=HomeLayout.MAX_PINS)builder.setMessage("Home shortcut limit reached. Unpin an app in Home layout.")
        else if(apps.isEmpty())builder.setMessage("No additional apps available to pin.")
        else builder.setItems(apps.map{it.label}.toTypedArray()){_,i->
            if(!viewModel.toggleHomePin(apps[i].id))Toast.makeText(this,"Unable to pin app",Toast.LENGTH_SHORT).show()
            homeLayoutMenu()
        }
        showControllerDialog(builder.create())
    }

    private var libraryRoot: Uri? = null
    private val systemPreferences by lazy{getSharedPreferences("system_visibility",MODE_PRIVATE)}
    private fun pinnedSystems()=systemPreferences.getStringSet("pinned",emptySet()).orEmpty().toSet()
    private fun manualFolders()=emptySystems.mapNotNull{sys->
        systemPreferences.getString("folder_"+sys.shortName,null)?.let{sys.shortName to Uri.parse(it)}
    }.toMap()
    private fun pinSystem(id:String,pinned:Boolean){
        val next=if(pinned)pinnedSystems()+id else pinnedSystems()-id
        systemPreferences.edit().putStringSet("pinned",next).apply()
        viewModel.setPinnedSystems(next)
    }
    private var manualTarget:String?=null
    private var pickingFolder=false
    private var resetOnResume=false
    // Android's uninstall prompt pauses us; returning from it should not jump to Home.
    private var keepPlaceOnResume=false
    private var gameRunning=false
    private var scanJob:kotlinx.coroutines.Job?=null
    private val updater by lazy{com.example.pocketlauncher.update.UpdateManager(this)}
    private var transferBusy=false
    private fun transferMessage(message:String){
        if(!isFinishing&&!isDestroyed)android.app.AlertDialog.Builder(this,AppearancePreferences.dialogStyle(this))
            .setTitle("Game save backup").setMessage(message).setPositiveButton("OK",null).show()
    }
    private val exportPicker=registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")){uri->
        if(uri!=null){
            transferBusy=true
            lifecycleScope.launch{
                try{val count=withContext(Dispatchers.IO){com.example.pocketlauncher.update.SaveTransfer.export(this@MainActivity,uri)}
                    transferMessage("Exported "+count+" backup entries (saves, states and game history). Keep this ZIP somewhere safe.")
                }catch(e:CancellationException){throw e}catch(e:Exception){transferMessage("Export failed: "+e.message)}
                finally{transferBusy=false}
            }
        }
    }
    private val importPicker=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null){
            transferBusy=true
            lifecycleScope.launch{
                try{val counts=withContext(Dispatchers.IO){com.example.pocketlauncher.update.SaveTransfer.importBackup(this@MainActivity,uri)}
                    viewModel.refreshHistory(historyStore.snapshot())
                    transferMessage("Imported "+counts.first+" backup entries; "+counts.second+" existing entries kept.")
                }catch(e:CancellationException){throw e}catch(e:Exception){viewModel.refreshHistory(historyStore.snapshot());transferMessage("Import stopped: "+e.message+"; previously imported entries were kept.")}
                finally{transferBusy=false;refreshQuickStates()}
            }
        }
    }
    fun exportGameSaves(){if(!transferBusy&&!gameRunning)exportPicker.launch("PocketLauncher-saves.zip")}
    fun importGameSaves(){if(!transferBusy&&!gameRunning)importPicker.launch(arrayOf("application/zip","application/octet-stream"))}
    // Register only platforms with implemented, validated BIOS importers.
    // This catalog is independent of the visible ROM collection.
    private enum class BiosPlatform(
        val title:String,
        val instructions:String,
        val emptyStatus:String,
        val installed:(android.content.Context)->List<String>,
        val importBios:(android.content.Context,Uri)->String
    ){
        PS1("PlayStation",
            "Import your own verified SCPH-5500, 5501, 5502 or 1001 BIOS dump. No BIOS is bundled.",
            "No BIOS installed. HLE fallback may have limited compatibility.",
            com.example.pocketlauncher.engine.PsxBios::installed,
            com.example.pocketlauncher.engine.PsxBios::import),
        DC("Dreamcast", "Import your own verified retail dc_boot.bin (2 MiB). No firmware is bundled.",
            "No BIOS installed. Dreamcast requires a real BIOS.",
            com.example.pocketlauncher.engine.DreamcastBios::installed,
            com.example.pocketlauncher.engine.DreamcastBios::import),
        SATURN("Saturn", "Import your own 512 KiB Saturn BIOS (sega_101.bin for Japan, mpr-17933.bin for US and Europe). No firmware is bundled.",
            "No BIOS installed. Saturn requires a real BIOS.",
            com.example.pocketlauncher.engine.SaturnBios::installed,
            com.example.pocketlauncher.engine.SaturnBios::import),
        SNES("SNES",
            "Some cartridges need their chip firmware. Import your own dumps one file at a time: dsp1b.rom (Super Mario Kart, Pilotwings), dsp2.rom, dsp3.rom, dsp4.rom, cx4.rom (Mega Man X2 and X3), st010.rom, st011.rom or st018.rom. Separate .program.rom and .data.rom files also work. Files are checked by name and size. No firmware is bundled.",
            "No chip firmware installed. Most games do not need it.",
            com.example.pocketlauncher.engine.SnesFirmware::installed,
            com.example.pocketlauncher.engine.SnesFirmware::import)
    }
    private var pendingBiosPlatform:BiosPlatform?=null
    private val biosPicker=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        val platform=pendingBiosPlatform
        pendingBiosPlatform=null
        if(platform==null){
            pickingFolder=false
        }else if(uri==null){
            pickingFolder=false
            biosPlatformMenu(platform)
        }else lifecycleScope.launch{
            val message=try{
                val name=withContext(Dispatchers.IO){platform.importBios(this@MainActivity,uri)}
                "Imported $name"
            }catch(e:CancellationException){throw e}catch(e:Exception){"Import failed: "+e.message}
            finally{pickingFolder=false}
            biosPlatformMenu(platform,message)
        }
    }
    private fun biosMenu(){
        if(isFinishing||isDestroyed||gameRunning)return
        val platforms=BiosPlatform.entries
        val rows=platforms.map{platform->
            val count=platform.installed(this).size
            platform.title+"  •  "+(if(count==0)"Not installed" else "$count installed")
        }
        val dialog=android.app.AlertDialog.Builder(this,AppearancePreferences.dialogStyle(this)).setTitle("BIOS")
            .setItems(rows.toTypedArray()){_,index->biosPlatformMenu(platforms[index])}
            .setNegativeButton("Back",null).create()
        showControllerDialog(dialog)
    }
    private fun biosPlatformMenu(platform:BiosPlatform,message:String?=null){
        if(isFinishing||isDestroyed||gameRunning)return
        val installed=platform.installed(this)
        val status=if(installed.isEmpty())platform.emptyStatus else "Installed: "+installed.joinToString(", ")
        val dialog=android.app.AlertDialog.Builder(this,AppearancePreferences.dialogStyle(this)).setTitle(platform.title+" BIOS")
            .setMessage(listOfNotNull(message,status,platform.instructions).joinToString("\n\n"))
            .setPositiveButton("Import BIOS"){_,_->
                pendingBiosPlatform=platform
                pickingFolder=true
                biosPicker.launch(arrayOf("*/*"))
            }
            .setNegativeButton("Back"){_,_->biosMenu()}
            .setOnCancelListener{biosMenu()}.create()
        showControllerDialog(dialog)
    }
    private var activeControllerDialog:android.app.AlertDialog?=null
    private fun showControllerDialog(dialog:android.app.AlertDialog){
        activeControllerDialog=dialog
        dialog.setOnDismissListener{if(activeControllerDialog===dialog)activeControllerDialog=null}
        // Keep hardware B as Back, and A as the focused row/button's confirmation.
        var aPressed=false
        var bPressed=false
        dialog.setOnKeyListener{_,key,event->
            when(key){
                KeyEvent.KEYCODE_BUTTON_B->{
                    if(event.action==KeyEvent.ACTION_DOWN&&event.repeatCount==0)bPressed=true
                    if(event.action==KeyEvent.ACTION_UP&&bPressed){bPressed=false;dialog.cancel()}
                    true
                }
                KeyEvent.KEYCODE_BUTTON_A->{
                    if(event.action==KeyEvent.ACTION_DOWN&&event.repeatCount==0)aPressed=true
                    if(event.action==KeyEvent.ACTION_UP&&aPressed){
                        aPressed=false
                        val focused=dialog.currentFocus
                        val list=dialog.listView
                        if(focused is android.widget.Button)focused.performClick()
                        else if(list!=null&&list.count>0){
                            val index=list.selectedItemPosition.takeIf{it in 0 until list.count}?:0
                            list.performItemClick(list.getChildAt(index-list.firstVisiblePosition),index,list.getItemIdAtPosition(index))
                        }else dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE)?.performClick()
                    }
                    true
                }
                else->false
            }
        }
        dialog.show()
        dialog.listView?.let{list->list.requestFocus();list.setSelection(0)}
            ?:dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE)?.requestFocus()
    }
    private val gameLauncher=registerForActivityResult(ActivityResultContracts.StartActivityForResult()){
        gameRunning=false;resetOnResume=false
        viewModel.refreshHistory(historyStore.snapshot())
        refreshQuickStates()
    }
    private fun launchRetro(system:String,game:SampleGame,resume:ResumeSlot?=null){
        if(pickingFolder||nativeLaunching||isFinishing||isDestroyed)return
        if(gameRunning||com.example.pocketlauncher.engine.CoreDiagnosticActivity.isSessionActive()){
            Toast.makeText(this,"Previous game is closing. Try again in a moment.",Toast.LENGTH_SHORT).show();return
        }
        if(transferBusy){transferMessage("Wait for save transfer to finish before playing.");return}
        gameRunning=true
        try{
            gameLauncher.launch(Intent(this,com.example.pocketlauncher.engine.CoreDiagnosticActivity::class.java)
                .putExtra("uri",game.uri).putExtra("fileName",game.fileName).putExtra("gameSha",game.sha1)
                .putExtra("title",game.title).putExtra("system",system).apply{
                    resume?.let{putExtra("resumeSlot",it.slot)}
                })
            launcherAudio.launch()
        }catch(e:RuntimeException){
            gameRunning=false
            Toast.makeText(this,"Unable to open game: "+(e.message?:"Launch failed"),Toast.LENGTH_SHORT).show()
        }
    }
    private val manualFolderPicker=registerForActivityResult(ActivityResultContracts.OpenDocumentTree()){uri->
        pickingFolder=false
        val id=manualTarget;manualTarget=null
        if(uri!=null&&id!=null){
            try{
                if(manualFolders().any{it.key!=id&&it.value==uri}){
                    android.app.AlertDialog.Builder(this,AppearancePreferences.dialogStyle(this)).setTitle("Folder already linked")
                        .setMessage("Unlink this folder from its other system first.").setPositiveButton("OK",null).show()
                }else{
                    contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    systemPreferences.edit().putString("folder_"+id,uri.toString()).apply()
                    pinSystem(id,true)
                    scanLibrary(libraryRoot)
                }
            }catch(e:SecurityException){viewModel.libraryProgress("Folder access denied; choose it again",false)}
        }
    }
    private fun manageSystems(){
        if(viewModel.uiState.value.scanning)return
        val systems=viewModel.uiState.value.systems
        val pinned=pinnedSystems();val folders=manualFolders()
        val labels=systems.map{sys->
            val mode=when{sys.shortName in folders->"Folder linked";sys.shortName in pinned->"Pinned";sys.games.isNotEmpty()->"Detected";else->"Hidden"}
            sys.name+"  •  "+mode+"  •  "+sys.games.size+" games"
        }
        android.app.AlertDialog.Builder(this,AppearancePreferences.dialogStyle(this)).setTitle("Manage systems")
            .setItems(labels.toTypedArray()){_,index->systemOptions(systems[index])}
            .setNegativeButton("Done",null).show()
    }
    private fun systemOptions(system:com.example.pocketlauncher.ui.home.SampleSystem){
        val id=system.shortName
        val pinned=id in pinnedSystems()
        val folder=manualFolders()[id]
        val labels=mutableListOf(if(pinned)"Automatic visibility" else "Always show system",if(folder==null)"Link ROM folder" else "Change linked ROM folder")
        if(folder!=null)labels.add("Unlink ROM folder")
        android.app.AlertDialog.Builder(this,AppearancePreferences.dialogStyle(this)).setTitle(system.name)
            .setItems(labels.toTypedArray()){_,index->when(index){
                0->{pinSystem(id,!pinned);manageSystems()}
                1->{manualTarget=id;pickingFolder=true;manualFolderPicker.launch(folder)}
                2->android.app.AlertDialog.Builder(this,AppearancePreferences.dialogStyle(this)).setTitle("Unlink ROM folder?")
                    .setMessage("The next scan removes games not found in another library folder. ROM files, cached artwork and saves are not deleted.")
                    .setNegativeButton("Cancel"){_,_->systemOptions(system)}.setPositiveButton("Unlink"){_,_->
                        systemPreferences.edit().remove("folder_"+id).apply();scanLibrary(libraryRoot)
                    }.show()
            }}.setNegativeButton("Back"){_,_->manageSystems()}.show()
    }
    private val folderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        pickingFolder=false
        if(uri!=null){
            try {
                contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)
                scanLibrary(uri)
            }catch(e:SecurityException){viewModel.libraryProgress("Folder access denied; choose it again",false)}
        }
    }
    private fun scanLibrary(uri:Uri?){
        if(viewModel.uiState.value.scanning)return
        viewModel.libraryProgress("Starting library scan…")
        scanJob=lifecycleScope.launch {
            var imported=false
            try {
                val linked=manualFolders()
                val local=withContext(Dispatchers.IO){library.scanLocal(uri,linked){message->viewModel.libraryProgress(message)}}
                libraryRoot=uri
                imported=true
                val count=local.snapshot.systems.sumOf{it.games.size}
                // Local results are durable and immediately browsable/playable.
                viewModel.replaceLibrary(local.snapshot.systems,"$count games imported",online=count>0,preserveSelection=true)
                if(count==0){viewModel.libraryProgress("No supported ROMs found • ${local.skipped} skipped",false);return@launch}
                viewModel.scrapeProgress("Matching metadata",0,1,"Checking online catalogs…",online=true)
                val result=withContext(Dispatchers.IO){
                    library.enrichImported(local,
                        onProgress={stage,index,total,title->viewModel.scrapeProgress(stage,index,total,title,online=true)},
                        onSnapshot={snapshot->viewModel.replaceLibrary(snapshot.systems,viewModel.uiState.value.libraryStatus,online=true,preserveSelection=true)})
                }
                val remaining=(count-result.covers).coerceAtLeast(0)
                val summary=if(library.artworkOffline)"$count games • Couldn't reach the artwork servers. Check Wi-Fi, then use Scraper settings" else "$count games • ${result.identified} matched • ${result.covers} covers"+if(result.deferredCovers>0)" • ${result.deferredCovers} deferred" else if(remaining>0)" • Scraper settings for missing art" else ""
                viewModel.replaceLibrary(result.snapshot.systems,summary,preserveSelection=true)
            }catch(e:CancellationException){
                if(imported&&!isDestroyed)viewModel.libraryProgress("Online matching stopped • imported games kept",false)
                throw e
            }catch(e:Exception){
                viewModel.libraryProgress(if(imported)"Online matching unavailable • imported games kept" else "Scan failed: "+(e.message?:"folder inaccessible"),false)
            }finally{scanJob=null}
        }
    }

    private val stickHandler = Handler(Looper.getMainLooper())
    private var stickButton: PocketButton? = null
    private var stickDevice = -1
    private var analogButton: PocketButton? = null
    private var hatButton: PocketButton? = null
    private val directionKeys=linkedSetOf<PocketButton>()
    private fun updateDirection(){setStick(directionKeys.lastOrNull()?:hatButton?:analogButton)}
    private fun clearDirection(){directionKeys.clear();hatButton=null;analogButton=null;setStick(null)}
    private val scraper by lazy { ScraperDialogs(this,viewModel,library,{libraryRoot}) }
    private val repeatStick = object : Runnable {
        override fun run() {
            val button = stickButton ?: return
            // Diagnostics show physical transitions rather than synthetic repeats.
            if (viewModel.uiState.value.screen != Screen.INPUT_TEST) viewModel.onButton(button)
            stickHandler.postDelayed(this, 150)
        }
    }

    private fun setStick(button: PocketButton?) {
        if (button == stickButton) return
        stickHandler.removeCallbacks(repeatStick)
        stickButton?.let { viewModel.onButton(it, false) }
        stickButton = button
        if (button != null) {
            viewModel.onButton(button)
            stickHandler.postDelayed(repeatStick, 360)
        }
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if ((event.isFromSource(InputDevice.SOURCE_JOYSTICK) || event.isFromSource(InputDevice.SOURCE_GAMEPAD) || event.isFromSource(InputDevice.SOURCE_DPAD)) && event.action == MotionEvent.ACTION_MOVE) {
            val device = event.device
            if (stickDevice != event.deviceId) { analogButton=null;hatButton=null;stickDevice = event.deviceId }
            val deadzone = maxOf(.55f, (device?.getMotionRange(MotionEvent.AXIS_X, event.source)?.flat ?: 0f) + .1f,
                (device?.getMotionRange(MotionEvent.AXIS_Y, event.source)?.flat ?: 0f) + .1f)
            val x=event.getAxisValue(MotionEvent.AXIS_X);val y=event.getAxisValue(MotionEvent.AXIS_Y)
            val hx=event.getAxisValue(MotionEvent.AXIS_HAT_X);val hy=event.getAxisValue(MotionEvent.AXIS_HAT_Y)
            analogButton=StickDirection.resolve(x,y,analogButton,deadzone)
            hatButton=StickDirection.resolve(hx,hy,hatButton,.55f)
            viewModel.rawInput("X="+x+" Y="+y+" HAT_X="+hx+" HAT_Y="+hy+" device="+event.deviceId)
            updateDirection()
            return true
        }
        return super.dispatchGenericMotionEvent(event)
    }

    override fun onPause() {
        launcherAudio.pause()
        clearDirection()
        viewModel.clearHeld()
        if(!gameRunning&&!pickingFolder&&!homeRolePending&&!keepPlaceOnResume)resetOnResume=true
        super.onPause()
    }
    override fun onNewIntent(intent:Intent){
        super.onNewIntent(intent)
        setIntent(intent)
        if(intent.action==Intent.ACTION_MAIN){
            // A singleTask Home entry brings the root back and closes activities above it.
            // The core keeps its own session lock until battery-save and native cleanup finish.
            activeControllerDialog?.dismiss()
            clearDirection()
            viewModel.clearHeld()
            resetOnResume=false
            nativeLaunching=false
            gameRunning=false
            viewModel.goHome()
        }
    }
    override fun onResume(){
        super.onResume()
        nativeLaunching=false
        keepPlaceOnResume=false
        if(resetOnResume&&!gameRunning&&!pickingFolder){viewModel.goHome();resetOnResume=false}
        refreshAndroidApps()
        refreshQuickStates()
        launcherAudio.resume()
    }

    override fun onSaveInstanceState(outState:Bundle){
        super.onSaveInstanceState(outState)
        pendingBiosPlatform?.let{outState.putString("pending_bios_platform",it.name)}
    }

    override fun onDestroy() {
        stickHandler.removeCallbacksAndMessages(null)
        appsJob?.cancel()
        resumeIndexJob?.cancel()
        launcherAudio.release()
        if(appsReceiverRegistered){unregisterReceiver(appChanges);appsReceiverRegistered=false}
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingBiosPlatform=BiosPlatform.entries.firstOrNull{it.name==savedInstanceState?.getString("pending_bios_platform")}
        if(pendingBiosPlatform!=null)pickingFolder=true
        enableEdgeToEdge()
        hideSystemUI()
        if (com.example.pocketlauncher.engine.PocketEngine.getStatus() == "READY") viewModel.onEngineReady()

        val preferences = getSharedPreferences("collection_selection", MODE_PRIVATE)
        val appearanceContext=applicationContext
        viewModel.attachAppearance(AppearancePreferences.load(appearanceContext)){AppearancePreferences.save(appearanceContext,it)}
        viewModel.attachPersonalisation(PersonalisationPreferences.load(appearanceContext)){PersonalisationPreferences.save(appearanceContext,it)}
        viewModel.setPinnedSystems(pinnedSystems())
        viewModel.attachHistory(historyStore.snapshot(),historyStore::setFavourite)
        viewModel.attachAppPreferences(readAppPreferences(),::persistAppPreferences)
        viewModel.refreshNativeUsage(nativeUsageStore.snapshot())
        val filter=IntentFilter().apply{
            addAction(Intent.ACTION_PACKAGE_ADDED);addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED);addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(this,appChanges,filter,ContextCompat.RECEIVER_EXPORTED)
        appsReceiverRegistered=true
        viewModel.audioSettings(launcherAudio.sounds,launcherAudio.music)
        lifecycleScope.launch{
            repeatOnLifecycle(Lifecycle.State.RESUMED){
                // Screens settle for a moment after returning; that is not the user moving.
                val settled=android.os.SystemClock.uptimeMillis()+700
                var previous:PocketUiState?=null
                viewModel.uiState.collect{state->
                    val old=previous;previous=state
                    if(old!=null&&android.os.SystemClock.uptimeMillis()>settled)
                        com.example.pocketlauncher.audio.MenuCue.between(old,state)?.let(launcherAudio::cue)
                }
            }
        }
        // Run native actions independently of any ROM scan, metadata load or scraper.
        lifecycleScope.launch {
            viewModel.androidActions.collect { action ->
                if(!isFinishing&&!isDestroyed){
                    when(action){
                        AndroidAction.Refresh->refreshAndroidApps()
                        AndroidAction.Settings->if(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))launchNative(Intent(Settings.ACTION_SETTINGS))
                        AndroidAction.HomeRole->if(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))homeRoleMenu()
                        is AndroidAction.Launch->if(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))launchNativeApp(action.app)
                        is AndroidAction.Manage->if(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))androidAppOptions(action.app)
                    }
                }
            }
        }
        lifecycleScope.launch{
            viewModel.quickActions.collect{action->
                when(action){
                    QuickAction.Refresh->{
                        viewModel.refreshHistory(historyStore.snapshot())
                        refreshAndroidApps();refreshQuickStates()
                    }
                    QuickAction.Search->if(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))quickSearchDialog()
                    is QuickAction.Play->if(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)){
                        // Resolve immutable identity again rather than trusting a stale carousel index.
                        val state=viewModel.uiState.value
                        val game=state.systems.firstOrNull{it.shortName==action.system}?.games
                            ?.firstOrNull{it.sha1.equals(action.sha,true)}
                        if(game!=null)launchRetro(action.system,game,action.resume)
                        else Toast.makeText(this@MainActivity,"Game no longer in the library.",Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
        onBackPressedDispatcher.addCallback(this,object:OnBackPressedCallback(true){
            override fun handleOnBackPressed(){
                if(viewModel.uiState.value.screen==Screen.DASHBOARD){
                    if(isDefaultHome()){viewModel.goHome();return}
                    isEnabled=false
                    onBackPressedDispatcher.onBackPressed()
                    isEnabled=true
                }else viewModel.onButton(PocketButton.B)
            }
        })

        viewModel.libraryProgress("Loading saved library…")
        lifecycleScope.launch {
            try {
                val saved=withContext(Dispatchers.IO){library.load()}
                libraryRoot=saved.root.takeIf{it.isNotBlank()}?.let{Uri.parse(it)}
                val count=saved.systems.sumOf{it.games.size}
                viewModel.replaceLibrary(saved.systems,if(count==0)"Choose your ROM folder to get started" else "$count games • Saved library")
                viewModel.restoreSelection(preferences.getInt("system",0),emptySystems.indices.map{preferences.getInt("game_"+it,0)})
            }catch(e:CancellationException){throw e}catch(e:Exception){viewModel.libraryProgress("Saved library unreadable; choose ROM folder again",false)}
            launch {
                viewModel.actions.collect { action ->
                    if(!pickingFolder && (!viewModel.uiState.value.scanning || action in listOf(LibraryAction.CORE_DIAGNOSTIC,LibraryAction.HOTKEYS,LibraryAction.UPDATE,LibraryAction.BIOS,LibraryAction.STOP_ENRICHMENT,LibraryAction.PERSONALISATION,LibraryAction.GPU_DIAGNOSTIC,LibraryAction.TESTER_DIAGNOSTICS,LibraryAction.LICENCES,LibraryAction.MENU_SOUNDS,LibraryAction.BACKGROUND_MUSIC))) {
                        if(action==LibraryAction.STOP_ENRICHMENT){
                            if(viewModel.uiState.value.onlineEnrichment){
                                viewModel.scrapeProgress("Stopping online matching",0,1,"Keeping imported games…",online=true)
                                scanJob?.cancel()
                            }
                        }
                        else if(action==LibraryAction.CORE_DIAGNOSTIC){
                            val state=viewModel.uiState.value
                            state.systems[state.systemIndex].games.getOrNull(state.menuIndex)?.let{game->
                                launchRetro(state.systems[state.systemIndex].shortName,game)
                            }
                        }
                        else if(action==LibraryAction.GPU_DIAGNOSTIC){
                            if(!gameRunning&&!com.example.pocketlauncher.engine.CoreDiagnosticActivity.isSessionActive()){
                                startActivity(Intent(this@MainActivity,com.example.pocketlauncher.engine.GpuDiagnosticActivity::class.java))
                            }
                        }
                        else if(action==LibraryAction.TESTER_DIAGNOSTICS){com.example.pocketlauncher.engine.TesterReportDialog.show(this@MainActivity)}
                        else if(action==LibraryAction.LICENCES){com.example.pocketlauncher.ui.LicencesDialog.show(this@MainActivity)}
                        else if(action==LibraryAction.UPDATE){updater.show()}
                        else if(action==LibraryAction.MENU_SOUNDS||action==LibraryAction.BACKGROUND_MUSIC){
                            if(action==LibraryAction.MENU_SOUNDS)launcherAudio.sounds=!launcherAudio.sounds
                            else launcherAudio.music=!launcherAudio.music
                            viewModel.audioSettings(launcherAudio.sounds,launcherAudio.music)
                        }
                        else if(action==LibraryAction.BIOS){biosMenu()}
                        else if(action==LibraryAction.PERSONALISATION){personalisationMenu()}
                        else if(action==LibraryAction.MANAGE_SYSTEMS){manageSystems()}
                        else if(action==LibraryAction.HOTKEYS){com.example.pocketlauncher.engine.HotkeyDialogs(this@MainActivity).show()}
                        else if(action==LibraryAction.SCRAPER){scraper.menu()}
                        else if(action==LibraryAction.MANUAL){scraper.manual()}
                        else if(action==LibraryAction.PICK || (libraryRoot==null&&manualFolders().isEmpty())) {
                            pickingFolder=true
                            folderPicker.launch(libraryRoot)
                        } else scanLibrary(libraryRoot)
                    }
                }
            }
            var previous: Pair<Int, List<Int>>? = null
            viewModel.uiState.collect { state ->
                val current = state.systemIndex to state.rememberedGames
                if (previous != current) {
                    previous = current
                    val edit = preferences.edit().putInt("system", state.systemIndex)
                    state.rememberedGames.forEachIndexed { i, game -> edit.putInt("game_" + i, game) }
                    edit.apply()
                }
            }
        }

        setContent {
            val uiState by viewModel.uiState.collectAsState()
            PocketLauncherTheme(uiState.appearance,uiState.personalisation) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color    = MaterialTheme.colorScheme.background,
                ) {
                    MainNavigation(
                        uiState   = uiState,
                        viewModel = viewModel,
                    )
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Controller input — all raw KeyEvents flow here before Compose sees them
    // -------------------------------------------------------------------------

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN || event.action == KeyEvent.ACTION_UP) {
            val direction=when(event.keyCode){KeyEvent.KEYCODE_DPAD_LEFT->PocketButton.LEFT;KeyEvent.KEYCODE_DPAD_RIGHT->PocketButton.RIGHT;KeyEvent.KEYCODE_DPAD_UP->PocketButton.UP;KeyEvent.KEYCODE_DPAD_DOWN->PocketButton.DOWN;else->null}
            viewModel.rawInput("Key "+event.keyCode+" scan "+event.scanCode+" action "+event.action)
            if(direction!=null){
                if(event.action==KeyEvent.ACTION_DOWN)directionKeys.add(direction) else directionKeys.remove(direction)
                updateDirection();return true
            }
            if (viewModel.onKeyEvent(event, event.action == KeyEvent.ACTION_DOWN)) return true
        }
        return super.dispatchKeyEvent(event)
    }

    // -------------------------------------------------------------------------
    // Immersive full-screen — critical for a launcher / console feel
    // -------------------------------------------------------------------------

    private fun hideSystemUI() {
        window.decorView.systemUiVisibility = (
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            or android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            or android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            or android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or android.view.View.SYSTEM_UI_FLAG_FULLSCREEN
            or android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        )
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemUI() else { clearDirection(); viewModel.clearHeld() }
    }
}

package com.example.pocketlauncher

import android.app.AlertDialog
import com.example.pocketlauncher.theme.AppearancePreferences
import android.net.Uri
import android.text.InputType
import android.widget.EditText
import android.widget.Toast
import android.view.WindowManager
import androidx.lifecycle.lifecycleScope
import com.example.pocketlauncher.library.*
import com.example.pocketlauncher.ui.home.SampleGame
import com.example.pocketlauncher.ui.home.SampleSystem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/** Native settings dialogs keep credential entry and manual matching separate from game navigation. */
class ScraperDialogs(private val activity:MainActivity,private val vm:MainViewModel,
    private val library:RomLibrary,private val root:()->Uri?) {
    private val keys=ScraperKey(activity)
    private val prefs=activity.getSharedPreferences("scraper_report",0)
    private fun message(title:String,text:String){
        if(activity.isFinishing || activity.isDestroyed)return
        AlertDialog.Builder(activity,AppearancePreferences.dialogStyle(activity)).setTitle(title).setMessage(text).setPositiveButton("OK",null).show()
    }
    private fun input(title:String,hint:String,initial:String,secret:Boolean,submit:(String)->Unit){
        val edit=EditText(android.view.ContextThemeWrapper(activity,AppearancePreferences.dialogStyle(activity))).apply{
            inputType=InputType.TYPE_CLASS_TEXT or if(secret) InputType.TYPE_TEXT_VARIATION_PASSWORD else InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            setSingleLine(true);this.hint=hint;setText(initial);selectAll()
        }
        val dialog=AlertDialog.Builder(activity,AppearancePreferences.dialogStyle(activity)).setTitle(title).setView(edit)
            .setNegativeButton("Cancel",null).setPositiveButton("Save"){_,_->submit(edit.text.toString().trim())}.create()
        if(secret)dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        dialog.show()
        if(secret)dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
    }
    fun menu(){
        val configured=keys.get().isNotBlank()
        AlertDialog.Builder(activity,AppearancePreferences.dialogStyle(activity)).setTitle("Artwork & metadata")
            .setItems(arrayOf("Libretro  •  Free artwork","TwilightBoxart  •  Free artwork",
                "TheGamesDB  •  "+if(configured)"Key saved" else "Optional API key",
                "Last scraper report")){_,i->when(i){
                    0->libretroMenu()
                    1->AlertDialog.Builder(activity,AppearancePreferences.dialogStyle(activity)).setTitle("TwilightBoxart")
                        .setMessage("Find missing covers using game filenames and existing CRC32/SHA1 fingerprints. No ROM data or local paths are uploaded. Existing artwork and metadata are kept.")
                        .setNegativeButton("Back"){_,_->menu()}.setPositiveButton("Scan"){_,_->libretro(false,true)}.show()
                    2->gamesDbMenu()
                    3->message("Scraper report",prefs.getString("report","No scrape attempted yet.")!!)
                }}.setNegativeButton("Back",null).show()
    }
    private fun libretroMenu(){
        AlertDialog.Builder(activity,AppearancePreferences.dialogStyle(activity)).setTitle("Libretro • Free artwork")
            .setItems(arrayOf("Fill missing covers","Replace existing covers","Fill missing PSP box covers")){_,i->
                if(i==0)libretro(false) else if(i==2)libretro(false,onlySystem="PSP") else AlertDialog.Builder(activity,AppearancePreferences.dialogStyle(activity)).setTitle("Replace covers with Libretro?")
                    .setMessage("Only successful replacements change the existing cover. Metadata is retained.")
                    .setNegativeButton("Cancel"){_,_->libretroMenu()}.setPositiveButton("Replace"){_,_->libretro(true)}.show()
            }.setNegativeButton("Back"){_,_->menu()}.show()
    }
    private fun gamesDbMenu(){
        val configured=keys.get().isNotBlank()
        AlertDialog.Builder(activity,AppearancePreferences.dialogStyle(activity)).setTitle(if(configured)"TheGamesDB • Key saved" else "TheGamesDB • API key needed")
            .setItems(arrayOf("Enter / replace API key","Test API connection","Scrape missing covers / matches","Manually match selected game","Remove saved API key")){_,i->when(i){
                0->input("TheGamesDB API key","Paste key from api.thegamesdb.net","",true){key->
                    if(key.isNotBlank())try{keys.set(key);message("API key","Saved encrypted on this device. Test connection next.")}
                    catch(e:Exception){message("API key","Could not securely store key.")}
                }
                1->test()
                2->scrape()
                3->manual()
                4->AlertDialog.Builder(activity,AppearancePreferences.dialogStyle(activity)).setTitle("Remove API key?")
                    .setMessage("Your library and cached covers will remain.")
                    .setNegativeButton("Cancel"){_,_->gamesDbMenu()}.setPositiveButton("Remove"){_,_->keys.set("");message("API key","Removed.")}.show()
            }}.setNegativeButton("Back"){_,_->menu()}.show()
    }
    fun libretro(replace:Boolean,twilight:Boolean=false,onlySystem:String?=null){
        if(vm.uiState.value.scanning)return
        val rootPath=root()?.toString().orEmpty()
        val original=vm.uiState.value.systems
        val count=original.filter{onlySystem==null||it.shortName==onlySystem}.sumOf{it.games.size}
        if(count==0){message("Libretro","No games imported for this selection.");return}
        val provider=if(twilight)"TwilightBoxart" else if(onlySystem=="PSP")"Libretro • PSP" else "Libretro"
        vm.scrapeProgress(provider,0,count,"Preparing artwork search…")
        activity.lifecycleScope.launch{
            val logs=mutableListOf<String>()
            try{
                val systems=withContext(Dispatchers.IO){
                    var done=0
                    val twilightClient=TwilightClient()
                    library.beginArtworkScan()
                    val working=original.toMutableList()
                    for(index in working.indices){
                        val sys=working[index]
                        if(onlySystem!=null&&sys.shortName!=onlySystem)continue
                        val games=sys.games.toMutableList()
                        for(i in games.indices){
                            val game=games[i]
                            done++;vm.scrapeProgress(provider,done,count,game.title)
                            games[i]=try{if(twilight)library.twilightArtwork(sys.shortName,game,twilightClient){logs.add(sys.shortName+" / "+game.title+": "+it)} else library.libretroArtwork(sys.shortName,game,replace){logs.add(sys.shortName+" / "+game.title+": "+it)}}
                            catch(e:IOException){logs.add(game.title+": "+safeError(e));game}
                            // Save as we go, so closing the app keeps the covers already found.
                            if(done%10==0){working[index]=sys.copy(games=games.toList());library.save(LibrarySnapshot(rootPath,working.toList()))}
                        }
                        working[index]=sys.copy(games=games.toList())
                    }
                    working.toList().also{library.save(LibrarySnapshot(rootPath,it))}
                }
                val covers=systems.filter{onlySystem==null||it.shortName==onlySystem}.sumOf{it.games.count{g->g.hasCoverArt}}
                val summary="$covers/$count box covers • $provider"
                val full=summary+"\n\n"+logs.joinToString("\n")
                report(full);vm.updateScrapedSystems(systems,summary)
            }catch(e:CancellationException){throw e}catch(e:Exception){
                val error=safeError(e);report(error);vm.libraryProgress(error,false)
            }
        }
    }
    private fun configured():String? {
        val key=keys.get()
        if(key.isBlank()){message("TheGamesDB","Enter your API key in Scraper settings first.");return null}
        return key
    }
    private fun report(text:String){prefs.edit().putString("report",text.take(20000)).apply()}
    private fun safeError(e:Exception)=if(e is ScraperException)e.message.orEmpty() else "Operation failed; check connection and library access"
    private fun test(){
        val key=configured()?:return
        if(vm.uiState.value.scanning)return
        vm.libraryProgress("Testing TheGamesDB…")
        activity.lifecycleScope.launch{
            try{
                val result=withContext(Dispatchers.IO){TgdbClient(key).test()}
                vm.libraryProgress(result,false);message("Connection test",result)
            }catch(e:CancellationException){throw e}catch(e:Exception){
                val error=safeError(e);vm.libraryProgress(error,false);message("Connection failed",error)
            }
        }
    }
    fun scrape(showResult:Boolean=true){
        if(vm.uiState.value.scanning)return
        val key=if(showResult)configured()?:return else keys.get().ifBlank{return}
        val rootPath=root()?.toString().orEmpty()
        val original=vm.uiState.value.systems
        val count=original.sumOf{it.games.size}
        if(count==0){if(showResult)message("Scraper","No games imported.");return}
        vm.scrapeProgress("TheGamesDB",0,count,"Preparing metadata search…")
        activity.lifecycleScope.launch {
            val logs=mutableListOf<String>()
            try{
                val systems=withContext(Dispatchers.IO){
                    val client=TgdbClient(key)
                    library.beginArtworkScan()
                    var done=0
                    var blocked=false
                    original.map{system->
                        system.copy(games=system.games.map{game->
                            done++;vm.scrapeProgress("TheGamesDB",done,count,game.title)
                            if(game.tgdbId>0&&game.hasCoverArt){logs.add(game.title+": cached");return@map game}
                            if(blocked){logs.add(game.title+": skipped after API error");return@map game}
                            try{
                                val resolved=if(system.shortName=="PSP")library.resolvePspGame(game) else game
                                val query=ScraperMatching.clean(if(resolved.tgdbId>0||system.shortName=="DC")resolved.title else if(system.shortName=="PSP")resolved.canonicalName.ifBlank{resolved.headerTitle.ifBlank{resolved.fileName.ifBlank{resolved.title}}} else resolved.fileName.ifBlank{resolved.title})
                                val result=client.search(system.shortName,query)
                                val exact=result.games.filter{ScraperMatching.normalized(it.title)==ScraperMatching.normalized(query)}
                                val match=if(game.tgdbId>0)result.games.firstOrNull{it.id==game.tgdbId} else exact.singleOrNull()
                                if(match==null){
                                    logs.add(game.title+": "+if(result.games.isEmpty())"no results" else "manual match needed ("+result.games.size+" results)")
                                    resolved
                                }else{
                                    val warnings=mutableListOf<String>()
                                    val updated=library.applyTgdb(resolved,match,client){warnings.add(it)}
                                    logs.add(game.title+": matched "+match.title+" (#"+match.id+") • "+if(warnings.isEmpty())"OK" else warnings.joinToString("; "))
                                    updated
                                }
                            }catch(e:IOException){
                                val error=safeError(e);logs.add(game.title+": "+error)
                                if(error.contains("HTTP 403")||error.contains("HTTP 401")||error.contains("HTTP 429")||error.contains("Network"))blocked=true
                                game
                            }
                        })
                    }.also{library.save(LibrarySnapshot(rootPath,it))}
                }
                val covers=systems.sumOf{it.games.count{g->g.hasCoverArt}}
                val matched=systems.sumOf{it.games.count{g->g.matched}}
                val summary="$matched/$count matched • $covers/$count covers"
                val full=summary+"\n\n"+logs.joinToString("\n")
                report(full);vm.updateScrapedSystems(systems,summary)
                // Report remains available in settings; do not interrupt browsing.
            }catch(e:CancellationException){throw e}catch(e:Exception){
                val error=safeError(e);report(error+"\n"+logs.joinToString("\n"));vm.libraryProgress(error,false)
                // Background errors remain in the report/status.
            }
        }
    }
    fun manual(){
        if(vm.uiState.value.scanning)return
        val key=configured()?:return
        val state=vm.uiState.value
        val system=state.systems.getOrNull(state.systemIndex)?:return
        val game=system.games.getOrNull(state.menuIndex)?:run{message("Manual match","Select a game first.");return}
        input("Search TheGamesDB • "+system.name,"Game title",ScraperMatching.clean(game.title),false){query->
            if(query.isNotBlank())searchManual(system,game,key,query)
        }
    }
    private fun searchManual(system:SampleSystem,game:SampleGame,key:String,query:String){
        vm.libraryProgress("Searching TheGamesDB…")
        activity.lifecycleScope.launch{
            try{
                val result=withContext(Dispatchers.IO){TgdbClient(key).search(system.shortName,query)}
                vm.libraryProgress(result.games.size.toString()+" search results",false)
                val games=result.games.take(50)
                if(games.isEmpty()){message("No matches","Try a different title using X in case inspection.");return@launch}
                AlertDialog.Builder(activity,AppearancePreferences.dialogStyle(activity)).setTitle("Choose exact game • "+system.name)
                    .setItems(games.map{it.title+" • "+it.release.take(4)+" • #"+it.id}.toTypedArray()){_,i->
                        applyManual(game,games[i],key)
                    }.setNegativeButton("Cancel",null).show()
            }catch(e:CancellationException){throw e}catch(e:Exception){
                val error=safeError(e);report(error);vm.libraryProgress(error,false);message("Search failed",error)
            }
        }
    }
    private fun applyManual(game:SampleGame,match:TgdbGame,key:String){
        val rootPath=root()?.toString().orEmpty()
        val original=vm.uiState.value.systems
        vm.libraryProgress("Applying match…")
        activity.lifecycleScope.launch{
            try{
                val warnings=mutableListOf<String>()
                val systems=withContext(Dispatchers.IO){
                    val updated=library.applyTgdb(game,match,TgdbClient(key)){warnings.add(it)}
                    original.map{sys->sys.copy(games=sys.games.map{if(it.sha1==game.sha1)updated else it})}
                        .also{library.save(LibrarySnapshot(rootPath,it))}
                }
                val summary="Matched "+match.title+if(warnings.isEmpty())"" else " • "+warnings.joinToString("; ")
                report(summary);vm.updateScrapedSystems(systems,summary);message("Manual match",summary)
            }catch(e:CancellationException){throw e}catch(e:Exception){
                val error=safeError(e);report(error);vm.libraryProgress(error,false);message("Match failed",error)
            }
        }
    }
}

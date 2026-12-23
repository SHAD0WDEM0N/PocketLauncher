package com.example.pocketlauncher.library

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract as Docs
import android.util.AtomicFile
import android.graphics.BitmapFactory
import com.example.pocketlauncher.ui.home.*
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.CRC32

data class LibrarySnapshot(val root:String="",val systems:List<SampleSystem> = emptySystems)
data class ScanResult(val snapshot:LibrarySnapshot,val duplicates:Int,val skipped:Int,val covers:Int,val identified:Int,val deferredCovers:Int=0)

class RomLibrary(private val context:Context) {
    private val resolver=context.contentResolver
    private val base=File(context.filesDir,"rom_library").apply{mkdirs()}
    private val database=AtomicFile(File(base,"library.json"))
    private val catalogs=File(base,"catalogs").apply{mkdirs()}
    private val artwork=File(base,"artwork").apply{mkdirs()}
    private val colors=listOf(0xFF687C51,0xFF518D81,0xFF467E9D,0xFFAD5147,0xFF8D78B9,0xFF476B85,0xFFAC6251,0xFF566F93,0xFF929AA3,0xFF687B95,0xFFB87950,0xFF686E83,0xFF665C96,0xFFB5653F,0xFF536C9E,0xFF6E7C86,0xFF8A93A6,0xFF4F5D7A)
    private fun atomicWrite(file:AtomicFile,bytes:ByteArray) {
        val stream=file.startWrite()
        try {stream.write(bytes);file.finishWrite(stream)}catch(e:Exception){file.failWrite(stream);throw e}
    }
    fun load(): LibrarySnapshot {
        if(!database.baseFile.exists())return LibrarySnapshot()
        val json=JSONObject(database.readFully().toString(Charsets.UTF_8))
        val games=json.getJSONArray("games")
        val groups=emptySystems.associate{it.shortName to mutableListOf<SampleGame>()}
        for(i in 0 until games.length()){
            val j=games.getJSONObject(i)
            val system=j.getString("system")
            val sha=j.getString("sha1")
            val savedArt=File(artwork,j.optString("artFile",sha+".png").substringAfterLast('/'))
            val art=if(system=="PSP"&&!savedArt.name.endsWith("_psp_icon.png")&&!validPspCover(savedArt))
                File(artwork,sha+"_psp_icon.png").takeIf{it.isFile}?.absolutePath.orEmpty()
            else savedArt.takeIf{it.isFile}?.absolutePath.orEmpty()
            val dcInfo=if(system=="DC")DreamcastNames.parse(j.getString("fileName")) else null
            val savedTitle=j.getString("title")
            val title=if(dcInfo!=null&&!j.optBoolean("matched")&&j.optInt("tgdbId")==0)dcInfo.title else savedTitle
            groups[system]?.add(SampleGame(title,j.optString("subtitle"),j.getLong("color"),
                j.getString("uri"),j.getString("fileName"),sha,j.getString("crc"),j.optString("headerTitle"),
                j.optString("region").ifBlank{dcInfo?.region.orEmpty()},j.optString("year"),j.optString("developer"),j.optString("publisher"),art,
                j.optBoolean("matched"),j.optString("canonicalName"),j.optString("language"),j.optInt("tgdbId"),j.optString("overview"),
                j.optJSONObject("discPlan")?.let{runCatching{DiscStorage.decode(it)}.getOrNull()},j.optString("discId")))
        }
        return LibrarySnapshot(json.getString("root"),emptySystems.map{it.copy(games=groups[it.shortName].orEmpty())})
    }
    fun save(snapshot:LibrarySnapshot) {
        val array=JSONArray()
        snapshot.systems.forEach { system -> system.games.forEach { g ->
            array.put(JSONObject().put("system",system.shortName).put("title",g.title).put("subtitle",g.subtitle)
                .put("color",g.color).put("uri",g.uri).put("fileName",g.fileName).put("sha1",g.sha1).put("crc",g.crc)
                .put("headerTitle",g.headerTitle).put("region",g.region).put("year",g.year).put("developer",g.developer)
                .put("publisher",g.publisher).put("matched",g.matched).put("canonicalName",g.canonicalName).put("language",g.language).put("tgdbId",g.tgdbId).put("overview",g.overview)
                .put("artFile",File(g.artPath).name.ifBlank{g.sha1+".png"}).put("discId",g.discId)
                .apply{g.discPlan?.let{put("discPlan",DiscStorage.encode(it))}})
        }}
        atomicWrite(database,JSONObject().put("root",snapshot.root).put("games",array).toString().toByteArray())
    }
    private data class Candidate(val uri:Uri,val name:String,val path:String,val size:Long)
    private suspend fun walk(root:Uri): List<Candidate> {
        val results=mutableListOf<Candidate>()
        val pending=ArrayDeque<Pair<String,String>>()
        val seen=mutableSetOf<String>()
        pending.add(Docs.getTreeDocumentId(root) to "")
        val columns=arrayOf(Docs.Document.COLUMN_DOCUMENT_ID,Docs.Document.COLUMN_DISPLAY_NAME,Docs.Document.COLUMN_MIME_TYPE,Docs.Document.COLUMN_SIZE)
        while(pending.isNotEmpty()){
            coroutineContext.ensureActive()
            val (id,parent)=pending.removeFirst()
            if(!seen.add(id))continue
            val children=Docs.buildChildDocumentsUriUsingTree(root,id)
            val cursor=resolver.query(children,columns,null,null,null)?:throw IOException("Cannot read selected folder")
            cursor.use {
                while(it.moveToNext()){
                    val child=it.getString(0);val name=it.getString(1);val mime=it.getString(2)
                    if(name.isBlank()||name.contains('/')||name.contains('\\'))continue
                    val path=if(parent.isEmpty())name else "$parent/$name"
                    if(mime==Docs.Document.MIME_TYPE_DIR)pending.add(child to path)
                    else if(DiscLayout.extension(name) in RomIdentity.extensions+DiscLayout.extensions+PspImage.extensions+DreamcastFormats.extensions+N64Cartridge.extensions+GameCubeImage.extensions)
                        results.add(Candidate(Docs.buildDocumentUriUsingTree(root,child),name,path,if(it.isNull(3))-1 else it.getLong(3)))
                }
            }
        }
        return results.sortedBy{it.name.lowercase(Locale.ROOT)}
    }
    private suspend fun fingerprint(candidate:Candidate,forcedSystem:String?=null): Pair<RomHeader,Pair<String,String>>? {
        val probeName=if(forcedSystem==null)candidate.name else RomIdentity.manualFileName(candidate.name,forcedSystem)?:return null
        val sha=MessageDigest.getInstance("SHA-1");val crc=CRC32()
        val stream=resolver.openInputStream(candidate.uri)?:throw IOException("Cannot read "+candidate.name)
        stream.use {
            val header=ByteArray(RomIdentity.headerBytes(probeName));var n=0
            while(n<header.size){val count=it.read(header,n,header.size-n);if(count<0)break;if(count==0)continue;n+=count}
            val info=(if(forcedSystem==null)RomIdentity.read(candidate.name,header.copyOf(n)) else RomIdentity.readManual(candidate.name,header.copyOf(n),forcedSystem))?:return null
            sha.update(header,0,n);crc.update(header,0,n)
            val buffer=ByteArray(65536);var total=n.toLong()
            while(true){
                coroutineContext.ensureActive()
                val count=it.read(buffer);if(count<0)break
                total+=count;if(total>RomIdentity.maxBytes(info.system))return null
                sha.update(buffer,0,count);crc.update(buffer,0,count)
            }
            return info to (sha.digest().joinToString(""){b->"%02X".format(Locale.ROOT,b.toInt() and 255)} to "%08X".format(Locale.ROOT,crc.value))
        }
    }
    private fun segment(text:String)=Uri.encode(text)
    private suspend fun download(url:String,limit:Int,timeoutMs:Int=30000): ByteArray? {
        if(timeoutMs<=0)return null
        coroutineContext.ensureActive()
        val deadline=android.os.SystemClock.elapsedRealtime()+timeoutMs
        val connection=URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout=minOf(5000,timeoutMs);connection.readTimeout=minOf(10000,timeoutMs)
        connection.setRequestProperty("User-Agent","PocketLauncher/0.7.0")
        try {
            val status=connection.responseCode
            serverAnswered=true
            if(status!=200 || android.os.SystemClock.elapsedRealtime()>=deadline)return null
            if(connection.contentLengthLong>limit)return null
            return connection.inputStream.use { stream ->
                val out=java.io.ByteArrayOutputStream();val buf=ByteArray(16384)
                while(true){
                    coroutineContext.ensureActive()
                    if(android.os.SystemClock.elapsedRealtime()>=deadline)return null
                    val count=stream.read(buf);if(count<0)break
                    if(out.size()+count>limit)return null;out.write(buf,0,count)
                }
                out.toByteArray()
            }
        }catch(e:IOException){requestFailed=true;return null}finally{connection.disconnect()}
    }
    private fun catalogName(system:String)=when(system){
        "NES"->"Nintendo - Nintendo Entertainment System"
        "SNES"->"Nintendo - Super Nintendo Entertainment System"
        "MD"->"Sega - Mega Drive - Genesis"
        "SMS"->"Sega - Master System - Mark III"
        "GG"->"Sega - Game Gear"
        "PS1"->"Sony - PlayStation"
        "PSP"->"Sony - PlayStation Portable"
        "DC"->"Sega - Dreamcast"
        "N64"->"Nintendo - Nintendo 64"
        "GC"->"Nintendo - GameCube"
        "PCE"->"NEC - PC Engine - TurboGrafx 16"
        "NDS"->"Nintendo - Nintendo DS"
        "SAT"->"Sega - Saturn"
        "NGPC"->"SNK - Neo Geo Pocket Color"
        "NGP"->"SNK - Neo Geo Pocket"
        "WS"->"Bandai - WonderSwan"
        "WSC"->"Bandai - WonderSwan Color"
        else->"Nintendo - "+emptySystems.first{it.shortName==system}.name
    }
    /** Monochrome and colour cartridges are listed in separate Libretro collections. */
    private fun artSystem(system:String,fileName:String):String{
        val ext=fileName.substringAfterLast('.',"").lowercase(Locale.ROOT)
        return if(system=="NGPC"&&ext=="ngp")"NGP" else if(system=="WS"&&ext=="wsc")"WSC" else system
    }
    private suspend fun dat(system:String,category:String,allowNetwork:Boolean=true):List<DatRecord>{
        val file=File(catalogs,system+"_"+category+".dat")
        val name=catalogName(system)
        if(allowNetwork && (!file.isFile || System.currentTimeMillis()-file.lastModified()>7L*24*60*60*1000)){
            val data=download("https://raw.githubusercontent.com/libretro/libretro-database/master/metadat/"+category+"/"+segment(name+".dat"),12*1024*1024,12000)
            if(data!=null && data.toString(Charsets.UTF_8).startsWith("clrmamepro"))
                atomicWrite(AtomicFile(file),data)
        }
        return if(file.isFile)LibretroDat.parse(file.readText(),if(category=="no-intro"||category=="redump") "" else category) else emptyList()
    }
    // Parse the on-disk Redump catalog once per scrape, including failed network attempts.
    private var pspSerialIndex:Map<String,List<DatRecord>>?=null
    private suspend fun pspIndex():Map<String,List<DatRecord>> {
        pspSerialIndex?.let{return it}
        return PspCatalog.index(dat("PSP","redump")).also{pspSerialIndex=it}
    }
    /** Upgrade older library entries in place. Only a few sectors are read from the SD card;
     * verify the sampled identity before trusting a disc moved or replaced since scanning. */
    suspend fun resolvePspGame(original:SampleGame):SampleGame {
        var game=original
        if(game.discId.isBlank()){
            val info=try{PspStorage.inspect(context,Uri.parse(game.uri),DiscLayout.extension(game.fileName))}
                catch(_:IOException){null}catch(_:SecurityException){null}
            if(info!=null&&info.hash.equals(game.sha1,true))game=game.copy(
                discId=info.metadata.discId,headerTitle=info.metadata.title.ifBlank{game.headerTitle},
                region=info.metadata.region.ifBlank{game.region})
        }
        if(game.discId.isBlank())return game
        val record=try{PspCatalog.match(pspIndex(),game.discId,game.fileName,game.headerTitle,game.region)}
            catch(_:IOException){null}?:return game
        // Keep deliberate TheGamesDB names and metadata, but recover the boxart canonical name.
        return if(game.tgdbId>0)game.copy(canonicalName=record.name,region=game.region.ifBlank{record.region})
        else game.copy(title=RomIdentity.displayName(record.name+".rom"),canonicalName=record.name,
            matched=true,region=record.region.ifBlank{game.region},language=record.language.ifBlank{game.language})
    }
    private suspend fun image(url:String,timeoutMs:Int=30000):ByteArray? {
        val bytes=download(url,6*1024*1024,timeoutMs)?:return null
        val target=ArtworkMatch.linkTarget(bytes)?:return bytes
        return download(url.substringBeforeLast('/')+"/"+segment(target),6*1024*1024,timeoutMs)
    }
    /** Fetch exact cover names before needing GitHub's rate-limited tree API. */
    private suspend fun exactCover(system:String,game:SampleGame,file:File,timeoutMs:Int=12000):String {
        val deadline=android.os.SystemClock.elapsedRealtime()+timeoutMs
        val playlist=catalogName(artSystem(system,game.fileName))
        val title=game.canonicalName.ifBlank{game.headerTitle}
        val guesses=if(system=="DC")ArtworkMatch.dreamcastCandidates(game.fileName,game.canonicalName,game.title,game.region)
        else if(system=="PSP"&&game.canonicalName.isNotBlank())
            ArtworkMatch.exactCandidates("",game.canonicalName,"")
        else ArtworkMatch.exactCandidates(game.fileName,title,game.title)+
            (if(system=="PSP") (if(game.region.isNotBlank()) ArtworkMatch.exactCandidates("", "", game.title+" ("+game.region+")") else emptyList())
            else ArtworkMatch.regionalCandidates(game.fileName,game.title,game.region))
        for(name in guesses.distinct()){
            val remaining=deadline-android.os.SystemClock.elapsedRealtime()
            if(remaining<=0)return ""
            val path="/Named_Boxarts/"+segment(name)
            val sources=listOf("https://thumbnails.libretro.com/"+segment(playlist)+path,
                "https://raw.githubusercontent.com/libretro-thumbnails/"+playlist.replace(' ','_')+"/master"+path)
                .let{if(system=="PSP")it.reversed() else it}
            for(url in sources){
                val budget=deadline-android.os.SystemClock.elapsedRealtime()
                if(budget<=0)return ""
                val bytes=image(url,minOf(4000L,budget).toInt())?:continue
                if(storeCover(file,bytes,portrait=system=="PSP"))return file.absolutePath
            }
        }
        return ""
    }
    private fun validPspCover(file:File):Boolean {
        if(!file.isFile)return false
        val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
        BitmapFactory.decodeFile(file.absolutePath,bounds)
        return bounds.outWidth in 1..4096&&bounds.outHeight in 1..4096&&bounds.outWidth<bounds.outHeight
    }
    private fun storeCover(file:File,bytes:ByteArray,maxWidth:Int=4096,maxHeight:Int=4096,portrait:Boolean=false):Boolean{
        val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
        BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
        if(bounds.outWidth !in 1..maxWidth||bounds.outHeight !in 1..maxHeight)return false
        if(portrait&&bounds.outWidth>=bounds.outHeight)return false
        atomicWrite(AtomicFile(file),bytes)
        return true
    }
    private suspend fun cover(system:String,game:SampleGame,timeoutMs:Int=12000):String {
        val file=File(artwork,game.sha1+".png")
        if(file.isFile)return file.absolutePath
        // Metadata matching is optional: NES headers, copier headers and disc formats often
        // produce hashes different from the catalog even for correctly named games.
        return exactCover(system,game,file,timeoutMs)
    }
    /** Query only Named_Boxarts, not the entire repo (which also contains snaps and titles). */
    private val coverIndexes=mutableMapOf<String,List<String>>()
    fun beginArtworkScan(){coverIndexes.clear();pspSerialIndex=null;serverAnswered=false;requestFailed=false}
    @Volatile private var serverAnswered=false
    @Volatile private var requestFailed=false
    /** True when this pass tried the network and no server answered at all. */
    val artworkOffline:Boolean get()=requestFailed&&!serverAnswered
    private suspend fun coverIndex(system:String):List<String>{
        coverIndexes[system]?.let{return it}
        val repo=catalogName(system).replace(' ','_')
        val cache=File(catalogs,system+"_boxart_index.txt")
        if(!cache.isFile||System.currentTimeMillis()-cache.lastModified()>7L*24*60*60*1000){
            val base="https://api.github.com/repos/libretro-thumbnails/"+repo+"/git/trees/"
            suspend fun tree(ref:String):JSONArray?{
                val bytes=download(base+ref,12*1024*1024,15000)?:return null
                return try{
                    val obj=JSONObject(bytes.toString(Charsets.UTF_8))
                    if(obj.optBoolean("truncated"))null else obj.optJSONArray("tree")
                }catch(e:org.json.JSONException){null}
            }
            val root=tree("master")
            val sha=(0 until (root?.length()?:0)).mapNotNull{root?.optJSONObject(it)}
                .firstOrNull{it.optString("path")=="Named_Boxarts"&&it.optString("type")=="tree"}
                ?.optString("sha").orEmpty()
            val entries=if(sha.matches(Regex("[0-9a-fA-F]{40}")))tree(sha) else null
            val names=(0 until (entries?.length()?:0)).mapNotNull{entries?.optJSONObject(it)}
                .filter{it.optString("type")=="blob"}.map{it.optString("path")}
                .filter{it.endsWith(".png",true)&&!it.contains('/')&&!it.contains('\\')}
            if(names.isNotEmpty())atomicWrite(AtomicFile(cache),names.joinToString("\n").toByteArray())
        }
        val result=if(cache.isFile)cache.readLines().filter{it.isNotBlank()} else emptyList()
        coverIndexes[system]=result
        return result
    }
    suspend fun libretroArtwork(system:String,original:SampleGame,replace:Boolean,report:(String)->Unit):SampleGame{
        val resolved=if(system=="PSP")resolvePspGame(original) else original
        val game=if(system=="PSP"&&resolved.hasCoverArt&&!validPspCover(File(resolved.artPath)))
            resolved.copy(artPath=File(artwork,resolved.sha1+"_psp_icon.png").takeIf{it.isFile}?.absolutePath.orEmpty()) else resolved
        if(!replace&&game.hasCoverArt&&File(game.artPath).isFile)return game
        val art=artSystem(system,game.fileName)
        val repo=catalogName(art).replace(' ','_')
        val file=File(artwork,game.sha1+"_libretro.png")
        if(file.isFile&&!replace&&(system!="PSP"||validPspCover(file))){report("Libretro cached");return game.copy(artPath=file.absolutePath)}
        val direct=exactCover(system,game,file)
        if(direct.isNotBlank()){report("Libretro exact filename");return game.copy(artPath=direct)}
        val names=coverIndex(art)
        if(names.isEmpty()){report("Libretro: exact cover not found; index unavailable (network or quota)");return game}
        val chosen=if(system=="PSP")ArtworkMatch.choosePsp(names,game.fileName,game.canonicalName,
            game.headerTitle.ifBlank{game.title},game.region)
            else if(system=="DC")ArtworkMatch.chooseDreamcast(names,game.fileName,game.canonicalName,game.title,game.region)
            else ArtworkMatch.choose(names,game.fileName,game.canonicalName.ifBlank{game.headerTitle},game.title,game.region)
        if(chosen==null){report("No unambiguous Libretro cover");return game}
        val bytes=image("https://raw.githubusercontent.com/libretro-thumbnails/"+repo+"/master/Named_Boxarts/"+segment(chosen))
            ?:image("https://thumbnails.libretro.com/"+segment(catalogName(art))+"/Named_Boxarts/"+segment(chosen))
        if(bytes==null){report("Libretro image download failed");return game}
        if(!storeCover(file,bytes,portrait=system=="PSP")){report("Invalid Libretro box cover");return game}
        report("Libretro: "+chosen)
        return game.copy(artPath=file.absolutePath)
    }
    suspend fun twilightArtwork(system:String,game:SampleGame,client:TwilightClient,report:(String)->Unit):SampleGame{
        if(system=="PSP"||system=="DC"||system=="SAT"||system=="N64"||system=="GC"){report("$system: Libretro artwork");return libretroArtwork(system,game,false,report)}
        if(game.hasCoverArt&&File(game.artPath).isFile)return game
        val file=File(artwork,game.sha1+"_twilight.png")
        if(file.isFile){report("Twilight cached");return game.copy(artPath=file.absolutePath)}
        val match=client.identify(system,game)
        if(match==null){report("Twilight: no compatible identity");return game}
        // Reuse a recovered canonical name to try the original-resolution Libretro image first.
        if(match.canonical.isNotBlank()){
            val recovered=libretroArtwork(system,game.copy(canonicalName=match.canonical),false,report)
            if(recovered.artPath.isNotBlank()){report("Twilight identity / Libretro original");return game.copy(artPath=recovered.artPath)}
        }
        val bytes=client.artwork(match)
        if(bytes==null){report("Twilight: identified but no cover available");return game}
        val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
        BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
        if(bounds.outWidth !in 1..256||bounds.outHeight !in 1..192){report("Twilight: invalid image");return game}
        atomicWrite(AtomicFile(file),bytes)
        report("Twilight cover • "+match.method)
        return game.copy(artPath=file.absolutePath)
    }
    suspend fun applyTgdb(game:SampleGame,match:TgdbGame,client:TgdbClient,report:(String)->Unit):SampleGame {
        var path=game.artPath.takeIf{game.tgdbId==match.id || game.tgdbId==0}.orEmpty()
        if(match.cover.isNotBlank()){
            try{
                val bytes=client.image(match.cover)
                val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
                BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
                if(bounds.outWidth !in 1..4096 || bounds.outHeight !in 1..4096)throw ScraperException("Invalid artwork image")
                val file=File(artwork,game.sha1+"_tgdb_"+match.id+".img")
                atomicWrite(AtomicFile(file),bytes);path=file.absolutePath
            }catch(e:IOException){report("Cover: "+(e.message?:"download failed"))}
        }else report("No front cover returned")
        suspend fun names(category:String,ids:List<Int>,fallback:String):String = try{client.names(category,ids).ifBlank{fallback}}catch(e:IOException){report(category+": "+(e.message?:"unavailable"));fallback}
        return game.copy(title=match.title,subtitle=names("Genres",match.genres,game.subtitle),
            developer=names("Developers",match.developers,game.developer),publisher=names("Publishers",match.publishers,game.publisher),
            year=match.release.take(4).takeIf{it.length==4&&it.all(Char::isDigit)}?:game.year,
            artPath=path,matched=true,tgdbId=match.id,overview=match.overview)
    }
    /** Discover and save complete playable local library before any online request. */
    suspend fun scanLocal(root:Uri?,manualFolders:Map<String,Uri> = emptyMap(),onProgress:suspend(String)->Unit):ScanResult{
        onProgress("Finding ROMs…")
        val previous=try{load().systems.flatMap{sys->sys.games.map{(sys.shortName to it.sha1) to it}}.toMap()}catch(e:Exception){emptyMap()}
        // Explicit folder mappings take priority over the main auto-detected root.
        // Each root gets its own disc reference index so duplicate filenames in other folders cannot clash.
        val roots:List<Pair<String?,Uri>> = emptySystems.mapNotNull{sys->manualFolders[sys.shortName]?.let{sys.shortName to it}}+
            listOfNotNull(root?.let{null to it})
        val batches=roots.map{(forced,uri)->
            onProgress("Finding "+(forced?:"automatic")+" ROMs…")
            forced to walk(uri)
        }
        val total=batches.sumOf{it.second.size}
        val contextJob=coroutineContext
        val grouped=emptySystems.associate{it.shortName to mutableListOf<SampleGame>()}
        var duplicates=0;var skipped=0;var done=0
        val seen=mutableSetOf<String>()
        for((forced,candidates) in batches){
            val discSources=candidates.filter{DiscLayout.extension(it.name) in DiscLayout.extensions+DreamcastFormats.extensions}.map{DiscSource(it.path,it.uri.toString(),it.size)}
            val sources=DiscLayout.index(discSources)
            val usedDiscFiles=mutableSetOf<String>()
            // Playlists first, then CUEs, then single discs. Valid playlists hide their component discs.
            val ordered=candidates.sortedBy{when(DiscLayout.extension(it.name)){"gdi"->0;"m3u"->1;"cue"->2;"chd","pbp","cdi"->3;else->4}}
            for(candidate in ordered){
                coroutineContext.ensureActive()
                onProgress("Reading "+(++done)+"/"+total+": "+candidate.name)
                if(candidate.path in usedDiscFiles)continue
                val extension=DiscLayout.extension(candidate.name)
                if(extension in N64Cartridge.extensions){
                    if(forced!=null&&forced!="N64"){skipped++;continue}
                    val identity=try{
                        resolver.openInputStream(candidate.uri)?.use{N64Cartridge.identity(candidate.name,it){contextJob.ensureActive()}}
                    }catch(_:IOException){null}
                    if(identity==null){skipped++;continue}
                    if(!seen.add(identity.sha1)){duplicates++;continue}
                    val fresh=SampleGame(ScraperMatching.clean(candidate.name).ifBlank{identity.header.title},"Nintendo 64 cartridge",colors[11],
                        candidate.uri.toString(),candidate.name,identity.sha1,identity.crc,identity.header.title,identity.header.region)
                    val old=previous["N64" to fresh.sha1]
                    grouped.getValue("N64").add(old?.copy(uri=fresh.uri,fileName=fresh.fileName,headerTitle=fresh.headerTitle,
                        title=if(old.matched||old.tgdbId>0)old.title else fresh.title,region=fresh.region.ifBlank{old.region})?:fresh)
                    continue
                }
                if(forced=="N64"){skipped++;continue}
                // Checked before PSP and PS1: all three can use .iso, and only the header tells them apart.
                if(extension in GameCubeImage.extensions&&(forced==null||forced=="GC")){
                    val inspected=try{GameCubeStorage.inspect(context,candidate.uri,extension)}catch(_:IOException){null}
                    if(inspected!=null){
                        if(!seen.add(inspected.hash)){duplicates++;continue}
                        val disc=inspected.disc
                        val name=RomIdentity.displayName(candidate.name)
                        val fresh=SampleGame(ScraperMatching.clean(candidate.name).ifBlank{disc.title.ifBlank{name}},
                            if(disc.discNumber>1)"GameCube disc ${disc.discNumber}" else "GameCube disc",colors[12],
                            candidate.uri.toString(),candidate.name,inspected.hash,"",headerTitle=disc.title,region=disc.region,discId=disc.gameId)
                        val old=previous["GC" to inspected.hash]
                        grouped.getValue("GC").add(old?.copy(uri=fresh.uri,fileName=fresh.fileName,headerTitle=fresh.headerTitle,
                            title=if(old.matched||old.tgdbId>0)old.title else fresh.title,region=fresh.region.ifBlank{old.region},discId=fresh.discId)?:fresh)
                        continue
                    }
                }
                if(forced=="GC"){skipped++;continue}
                if(DreamcastFormats.isEntry(forced,candidate.path)){
                    try{
                        val source=DiscSource(candidate.path,candidate.uri.toString(),candidate.size)
                        val plan=when(extension){
                            "gdi"->GdiLayout.plan(source,discSources){DiscStorage.descriptor(context,it,GdiLayout.MAX_DESCRIPTOR_BYTES)}
                            "cdi"->CdiLayout.plan(source)
                            else->DiscLayout.plan(source,sources){DiscStorage.descriptor(context,it)}
                        }
                        val identity=DiscStorage.identity(context,plan){contextJob.ensureActive()}
                        usedDiscFiles.addAll(plan.members.map{it.source.path})
                        if(!seen.add(identity)){duplicates++;continue}
                        val info=DreamcastNames.parse(candidate.name)
                        val fresh=SampleGame(info.title,"Dreamcast disc",colors[10],
                            candidate.uri.toString(),candidate.name,identity,"",region=info.region,discPlan=plan)
                        val old=previous["DC" to identity]
                        grouped.getValue("DC").add(old?.copy(uri=fresh.uri,fileName=fresh.fileName,discPlan=plan,title=if(old.matched||old.tgdbId>0)old.title else fresh.title,region=old.region.ifBlank{info.region})?:fresh)
                    }catch(e:IOException){skipped++}
                    continue
                }
                if(forced=="DC"||(forced==null&&DreamcastFormats.inDreamcastFolder(candidate.path))){skipped++;continue}
                if(extension in PspImage.extensions){
                    if(forced!=null&&forced!="PSP"){skipped++;continue}
                    val inspected=try{PspStorage.inspect(context,candidate.uri,extension)}catch(_:IOException){null}
                    if(inspected==null){skipped++;continue}
                    val identity=inspected.hash
                    val meta=inspected.metadata
                    if(!seen.add(identity)){duplicates++;continue}
                    val iconFile=File(artwork,identity+"_psp_icon.png")
                    val embedded=meta.icon
                    if(embedded!=null&&!iconFile.isFile)storeCover(iconFile,embedded,512,512)
                    val icon=iconFile.takeIf{it.isFile}?.absolutePath.orEmpty()
                    val fresh=SampleGame(meta.title.ifBlank{RomIdentity.displayName(candidate.name)},"PSP disc image",colors[9],
                        candidate.uri.toString(),candidate.name,identity,"",headerTitle=meta.title,region=meta.region,artPath=icon,discId=meta.discId)
                    val old=previous["PSP" to identity]
                    // An unchanged fingerprint preserves history, states, and covers, not an obsolete unverified filename/title.
                    val merged=old?.copy(uri=fresh.uri,fileName=fresh.fileName,headerTitle=fresh.headerTitle,
                        title=if(old.matched||old.tgdbId>0)old.title else fresh.title,
                        region=fresh.region.ifBlank{old.region},artPath=old.artPath.ifBlank{icon},discId=fresh.discId.ifBlank{old.discId})?:fresh
                    grouped.getValue("PSP").add(merged)
                    continue
                }
                if(forced=="PSP"){skipped++;continue}
                if(extension=="cue"||extension=="chd"){
                    val inFolder=forced=="SAT"||(forced==null&&SaturnFormats.inSaturnFolder(candidate.path))
                    if(inFolder||(extension=="cue"&&(forced==null))){
                        val source=DiscSource(candidate.path,candidate.uri.toString(),candidate.size)
                        val plan=try{DiscLayout.plan(source,sources){DiscStorage.descriptor(context,it)}}catch(_:IOException){null}
                        // A .chd is compressed, so only its folder can say it is a Saturn disc.
                        val saturn=plan!=null&&(inFolder||plan.members.firstOrNull{it.text==null}?.let{track->
                            try{resolver.openInputStream(android.net.Uri.parse(track.source.uri))?.use{input->
                                val head=ByteArray(32);var n=0
                                while(n<head.size){val read=input.read(head,n,head.size-n);if(read<0)break;n+=read}
                                SaturnFormats.isHeader(head)
                            }}catch(_:IOException){false}
                        }==true)
                        if(saturn&&plan!=null){
                            val identity=try{DiscStorage.identity(context,plan){contextJob.ensureActive()}}catch(_:IOException){null}
                            if(identity==null){skipped++;continue}
                            usedDiscFiles.addAll(plan.members.map{it.source.path})
                            if(!seen.add(identity)){duplicates++;continue}
                            val fresh=SampleGame(RomIdentity.displayName(candidate.name),"Saturn disc",colors[17],
                                candidate.uri.toString(),candidate.name,identity,"",discPlan=plan)
                            val old=previous["SAT" to identity]
                            grouped.getValue("SAT").add(old?.copy(uri=fresh.uri,fileName=fresh.fileName,discPlan=plan,title=if(old.matched||old.tgdbId>0)old.title else fresh.title)?:fresh)
                            continue
                        }
                        if(inFolder){skipped++;continue}
                    }
                }
                if(forced=="SAT"){skipped++;continue}
                if(extension in DiscLayout.entryExtensions){
                    if(forced!=null&&forced!="PS1"){skipped++;continue}
                    try{
                        val source=DiscSource(candidate.path,candidate.uri.toString(),candidate.size)
                        val plan=DiscLayout.plan(source,sources){DiscStorage.descriptor(context,it)}
                        val identity=DiscStorage.identity(context,plan){contextJob.ensureActive()}
                        usedDiscFiles.addAll(plan.members.map{it.source.path})
                        if(!seen.add(identity)){duplicates++;continue}
                        val fresh=SampleGame(RomIdentity.displayName(candidate.name),"PlayStation disc",colors[8],
                            candidate.uri.toString(),candidate.name,identity,"",discPlan=plan)
                        val old=previous["PS1" to identity]
                        grouped.getValue("PS1").add(old?.copy(uri=fresh.uri,fileName=fresh.fileName,discPlan=plan,title=if(old.matched||old.tgdbId>0)old.title else fresh.title)?:fresh)
                    }catch(e:IOException){skipped++}
                    continue
                }
                if(forced=="PS1"){skipped++;continue}
                val info=try{fingerprint(candidate,forced)}catch(e:IOException){null}
                if(info==null){skipped++;continue}
                val (header,hashes)=info
                if(!seen.add(hashes.first)){duplicates++;continue}
                val system=header.system
                val fresh=SampleGame(RomIdentity.displayName(candidate.name),"Local ROM",colors[emptySystems.indexOfFirst{it.shortName==system}],
                    candidate.uri.toString(),candidate.name,hashes.first,hashes.second,header.title)
                val old=previous[system to fresh.sha1]
                grouped.getValue(system).add(old?.copy(uri=fresh.uri,fileName=fresh.fileName,headerTitle=fresh.headerTitle,title=if(old.matched||old.tgdbId>0)old.title else fresh.title)?:fresh)
            }
        }
        val snapshot=LibrarySnapshot(root?.toString().orEmpty(),emptySystems.map{it.copy(games=grouped.getValue(it.shortName).sortedBy{g->g.title.lowercase(Locale.ROOT)})})
        coroutineContext.ensureActive()
        save(snapshot)
        return ScanResult(snapshot,duplicates,skipped,snapshot.systems.sumOf{it.games.count{g->g.hasCoverArt}},
            snapshot.systems.sumOf{it.games.count{g->g.matched}})
    }

    /** Optional online pass. Persist each platform and incremental covers; users can play during it. */
    suspend fun enrichImported(local:ScanResult,onProgress:suspend(String,Int,Int,String)->Unit,
        onSnapshot:suspend(LibrarySnapshot)->Unit):ScanResult{
        beginArtworkScan()
        var snapshot=local.snapshot
        val systems=snapshot.systems.toMutableList()
        suspend fun checkpoint(){
            coroutineContext.ensureActive()
            snapshot=snapshot.copy(systems=systems.toList())
            save(snapshot)
            onSnapshot(snapshot)
        }
        val nonEmpty=systems.count{it.games.isNotEmpty()}
        var platformDone=0
        for(index in systems.indices){
            val system=systems[index]
            if(system.games.isEmpty())continue
            platformDone++
            if(system.shortName=="PSP"){
                onProgress("Matching PSP disc IDs",platformDone,nonEmpty,system.name)
                systems[index]=system.copy(games=system.games.map{g->
                    coroutineContext.ensureActive()
                    resolvePspGame(g)
                })
                checkpoint()
                continue
            }
            if(system.shortName=="DC"||system.shortName=="SAT"||system.games.all{it.matched||it.tgdbId>0})continue
            onProgress("Matching metadata",platformDone,nonEmpty,system.name)
            coroutineContext.ensureActive()
            // Only the essential No-Intro catalog is fetched automatically.
            // Optional fields use any already-cached catalogs, avoiding four extra slow network requests.
            val companion=when(system.shortName){"NGPC"->"NGP";"WS"->"WSC";else->null}
            val catalog=try{(dat(system.shortName,if(system.shortName=="PS1")"redump" else "no-intro")+
                companion?.let{dat(it,"no-intro")}.orEmpty()).filter{if(system.shortName=="PS1")it.name.isNotBlank() else it.sha1.isNotEmpty()}}catch(e:IOException){emptyList()}
            coroutineContext.ensureActive()
            if(catalog.isEmpty())continue
            val records=catalog.associateBy{it.sha1}
            val byName=catalog.groupBy{ScraperMatching.normalized(it.name)}
            val fields=listOf("genre","releaseyear","developer","publisher").associateWith{field->
                try{dat(system.shortName,field,false).filter{it.crc.isNotEmpty()}.associate{it.crc to it.extra}}catch(e:IOException){emptyMap()}
            }
            val updated=system.games.map{g->
                coroutineContext.ensureActive()
                if(g.tgdbId>0 || g.matched)return@map g
                val exact=if(system.shortName=="PS1")null else records[g.sha1]
                val named=byName[ScraperMatching.normalized(g.fileName)].orEmpty()
                val match=exact ?: named.firstOrNull{it.name.equals(g.fileName.substringBeforeLast('.'),true)} ?: named.singleOrNull()
                if(match==null)g else g.copy(title=RomIdentity.displayName(match.name+".rom"),
                    subtitle=fields["genre"]?.get(match.crc).orEmpty().ifBlank{"ROM identified"},
                    canonicalName=match.name,matched=true,region=match.region.ifBlank{g.region},language=match.language,
                    year=fields["releaseyear"]?.get(match.crc).orEmpty(),developer=fields["developer"]?.get(match.crc).orEmpty(),
                    publisher=fields["publisher"]?.get(match.crc).orEmpty())
            }
            systems[index]=system.copy(games=updated)
            checkpoint()
        }
        // Prioritize metadata for every system before fetching covers. Limit automatic network work
        // to 60 seconds; a subsequent manual scraper operation can fill any remaining covers.
        val deadline=android.os.SystemClock.elapsedRealtime()+60_000L
        val missing=systems.map{system->system.games.indices.filter{!system.games[it].hasCoverArt}}
        val pending=missing.sumOf{it.size}
        val rounds=missing.maxOfOrNull{it.size}?:0
        var done=0
        var deferred=0
        // Round-robin so large Game Boy libraries cannot consume the entire cover budget.
        for(round in 0 until rounds){
            for(index in systems.indices){
                val i=missing[index].getOrNull(round)?:continue
                val system=systems[index]
                val g=system.games[i]
                coroutineContext.ensureActive()
                val remaining=deadline-android.os.SystemClock.elapsedRealtime()
                if(remaining<=0){deferred++;continue}
                done++
                onProgress("Downloading artwork",done,pending,g.title)
                val updated=try{
                    if(system.shortName=="PSP"||system.shortName=="DC"||system.shortName=="SAT"||system.shortName=="N64"||system.shortName=="GC")libretroArtwork(system.shortName,g,false,{})
                    else cover(system.shortName,g,minOf(6000L,remaining).toInt()).takeIf{it.isNotBlank()}?.let{g.copy(artPath=it)}?:g
                }catch(e:IOException){g}
                if(updated!=g){
                    val games=system.games.toMutableList()
                    games[i]=updated
                    systems[index]=system.copy(games=games.toList())
                    checkpoint()
                }
            }
        }
        return local.copy(snapshot=snapshot,covers=snapshot.systems.sumOf{it.games.count{g->g.hasCoverArt}},
            identified=snapshot.systems.sumOf{it.games.count{g->g.matched}},deferredCovers=deferred)
    }
}

package com.example.pocketlauncher.library

import android.net.Uri
import android.os.SystemClock
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.Locale
import com.example.pocketlauncher.ui.home.SampleGame

/** Documented public TwilightBoxart v2 client protocol; no account or ROM bytes. */
class TwilightClient {
    companion object {
        private const val BASE="https://boxart.kirovair.com"
        // Public, non-secret protocol marker documented in TwilightBoxart.Core/ApiKey.cs.
        private const val PROTOCOL_KEY="tb2_9f4c1d7a3e8b5062"
    }
    data class Match(val canonical:String,val artPath:String,val method:String)
    private var lastRequest=0L
    var blocked=false
        private set
    private suspend fun request(path:String,body:ByteArray?=null,limit:Int=1024*1024):ByteArray?{
        if(blocked)throw ScraperException("Twilight unavailable for this scan")
        val wait=1100L-(SystemClock.elapsedRealtime()-lastRequest)
        if(wait>0)delay(wait)
        coroutineContext.ensureActive()
        lastRequest=SystemClock.elapsedRealtime()
        val connection=URL(BASE+path).openConnection() as HttpURLConnection
        connection.instanceFollowRedirects=false
        connection.connectTimeout=8000;connection.readTimeout=15000
        connection.setRequestProperty("User-Agent","PocketLauncher/0.12.1")
        connection.setRequestProperty("X-Twilight-Client","PocketLauncher")
        connection.setRequestProperty("X-Twilight-Key",PROTOCOL_KEY)
        try{
            if(body!=null){
                connection.requestMethod="POST";connection.doOutput=true
                connection.setRequestProperty("Content-Type","application/json")
                connection.setFixedLengthStreamingMode(body.size)
                connection.outputStream.use{it.write(body)}
            }
            val status=connection.responseCode
            if(status==404)return null
            if(status!=200){
                if(status in listOf(401,403,429)||status>=500)blocked=true
                throw ScraperException("Twilight HTTP "+status)
            }
            if(connection.contentLengthLong>limit)throw ScraperException("Twilight response too large")
            return connection.inputStream.use{stream->
                val out=ByteArrayOutputStream();val buffer=ByteArray(8192)
                while(true){coroutineContext.ensureActive();val count=stream.read(buffer);if(count<0)break
                    if(out.size()+count>limit)throw ScraperException("Twilight response too large")
                    out.write(buffer,0,count)
                }
                out.toByteArray()
            }
        }catch(e:ScraperException){throw e}catch(e:IOException){blocked=true;throw ScraperException("Twilight network error or timeout")}
        finally{connection.disconnect()}
    }
    suspend fun identify(system:String,game:SampleGame):Match?{
        val item=JSONObject().put("fileName",game.fileName.substringAfterLast('/').substringAfterLast('\\')).put("tag","1")
        game.crc.toLongOrNull(16)?.takeIf{it>0}?.let{item.put("crc32",it)}
        if(system!="PS1"&&system!="DC"&&system!="SAT"&&game.sha1.matches(Regex("[0-9a-fA-F]{40}")))item.put("sha1",game.sha1)
        val payload=JSONObject().put("items",JSONArray().put(item)).toString().toByteArray(Charsets.UTF_8)
        val bytes=request("/v2/identify",payload)?:return null
        val result=try{JSONObject(bytes.toString(Charsets.UTF_8)).optJSONArray("items")?.optJSONObject(0)}
            catch(e:org.json.JSONException){throw ScraperException("Twilight invalid response")}
            ?:return null
        val path=result.optString("artPath")
        val expected=system.lowercase(Locale.ROOT)
        val safe=Regex("^/v2/art/([A-Za-z0-9]+)/[A-Za-z0-9_-]{1,64}(?:\\.png)?$").matchEntire(path)?:return null
        val slug=safe.groupValues[1].lowercase(Locale.ROOT)
        val aliases=when(expected){
            "gb"->setOf("gameboy")
            "gbc"->setOf("gameboycolor")
            "gba"->setOf("gameboyadvance")
            "nes"->setOf("nintendoentertainmentsystem")
            "snes"->setOf("supernintendoentertainmentsystem")
            "md"->setOf("genesis","megadrive","segagenesis","segamegadrive")
            "sms"->setOf("mastersystem","segamastersystem","markiii","segamarkiii")
            "gg"->setOf("gamegear","segagamegear")
            "ps1"->setOf("psx","ps","playstation","sonyplaystation")
            else->emptySet()
        }
        if(slug!=expected&&slug !in aliases)return null
        return Match(result.optString("canonicalName"),path,result.optString("matchMethod"))
    }
    suspend fun artwork(match:Match):ByteArray?=request(match.artPath+"?w=256&h=192&ar=true&b=None",limit=256*1024)
}

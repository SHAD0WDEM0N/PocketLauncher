package com.example.pocketlauncher.library

import android.net.Uri
import org.json.JSONObject
import org.json.JSONArray
import java.net.URL
import java.net.HttpURLConnection
import java.io.IOException
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

data class TgdbGame(val id:Int,val title:String,val release:String,val overview:String,val cover:String,
    val genres:List<Int>,val publishers:List<Int>,val developers:List<Int>)
data class TgdbSearch(val games:List<TgdbGame>,val allowance:Int)
class ScraperException(message:String):IOException(message)

class TgdbClient(private val key:String) {
    private suspend fun json(path:String,params:Map<String,String> = emptyMap()):JSONObject {
        if(key.isBlank())throw ScraperException("Enter a TheGamesDB API key first")
        val uri=Uri.parse("https://api.thegamesdb.net/v1/"+path).buildUpon().appendQueryParameter("apikey",key)
        params.forEach{(k,v)->uri.appendQueryParameter(k,v)}
        val data=read(uri.build().toString(),4*1024*1024)
        val obj=try{JSONObject(data.toString(Charsets.UTF_8))}catch(e:Exception){throw ScraperException("Invalid JSON response")}
        val code=obj.optInt("code",200)
        if(code!=200)throw ScraperException("TheGamesDB API code "+code)
        return obj
    }
    suspend fun test():String {
        val response=json("Platforms")
        if(response.optJSONObject("data")==null)throw ScraperException("Missing platform data")
        return "Connection OK • remaining allowance: "+response.optInt("remaining_monthly_allowance",-1)
    }
    suspend fun search(system:String,query:String):TgdbSearch {
        val platform=ScraperMatching.platform(system)
        val response=json("Games/ByGameName",mapOf("name" to query,"filter[platform]" to platform.toString(),
            "fields" to "overview,genres,publishers,developers","include" to "boxart"))
        val data=response.optJSONObject("data")?:throw ScraperException("Missing game data")
        val list=data.optJSONArray("games")?:JSONArray()
        val art=response.optJSONObject("include")?.optJSONObject("boxart")
        val base=art?.optJSONObject("base_url")?.let{it.optString("medium").ifBlank{it.optString("original")}}.orEmpty()
        fun ids(o:JSONObject,field:String):List<Int>{
            val arr=o.optJSONArray(field)?:return emptyList()
            return (0 until arr.length()).map{arr.optInt(it,-1)}.filter{it>0}
        }
        fun str(o:JSONObject,field:String)=if(o.isNull(field))"" else o.optString(field)
        val games=(0 until list.length()).mapNotNull { i ->
            val o=list.optJSONObject(i)?:return@mapNotNull null
            if(o.optInt("platform")!=platform)return@mapNotNull null
            val id=o.optInt("id");val title=str(o,"game_title")
            if(id<=0||title.isBlank())return@mapNotNull null
            val images=art?.optJSONObject("data")?.optJSONArray(id.toString())?:JSONArray()
            val front=(0 until images.length()).mapNotNull{images.optJSONObject(it)}.firstOrNull{it.optString("side")=="front"}
            val file=front?.optString("filename").orEmpty()
            val cover=if(base.isNotBlank()&&file.isNotBlank())base.trimEnd('/')+"/"+file.trimStart('/') else ""
            TgdbGame(id,title,str(o,"release_date"),str(o,"overview"),cover,ids(o,"genres"),ids(o,"publishers"),ids(o,"developers"))
        }
        return TgdbSearch(games,response.optInt("remaining_monthly_allowance",-1))
    }
    private val lookups=mutableMapOf<String,Map<Int,String>>()
    suspend fun names(category:String,ids:List<Int>):String {
        if(ids.isEmpty())return ""
        val map=lookups[category]?:run{
            val field=category.lowercase(java.util.Locale.ROOT)
            val obj=json(category).optJSONObject("data")?.optJSONObject(field)?:JSONObject()
            val values=obj.keys().asSequence().mapNotNull{k->val item=obj.optJSONObject(k)?:return@mapNotNull null
                val id=item.optInt("id",k.toIntOrNull()?:-1);if(id<0)null else id to item.optString("name")}.toMap()
            lookups[category]=values;values
        }
        return ids.mapNotNull{map[it]}.filter{it.isNotBlank()}.joinToString(", ")
    }
    suspend fun image(url:String):ByteArray {
        val parsed=Uri.parse(url)
        if(parsed.scheme!="https" || parsed.host !in setOf("cdn.thegamesdb.net","thegamesdb.net","www.thegamesdb.net","api.thegamesdb.net"))throw ScraperException("Unsupported artwork host")
        return read(url,6*1024*1024)
    }
    private suspend fun read(url:String,max:Int):ByteArray {
        val connection=try{URL(url).openConnection() as HttpURLConnection}catch(e:Exception){throw ScraperException("Invalid service URL")}
        connection.instanceFollowRedirects=false
        connection.connectTimeout=10000;connection.readTimeout=15000
        connection.setRequestProperty("User-Agent","PocketLauncher/0.9.0")
        try{
            val status=connection.responseCode
            if(status!=200)throw ScraperException(when(status){401,403->"HTTP "+status+" • key rejected or quota exhausted";429->"HTTP 429 • rate limit";else->"HTTP "+status})
            if(connection.contentLengthLong>max)throw ScraperException("Response too large")
            return connection.inputStream.use{stream->
                val output=java.io.ByteArrayOutputStream();val buf=ByteArray(16384)
                while(true){coroutineContext.ensureActive();val n=stream.read(buf);if(n<0)break
                    if(output.size()+n>max)throw ScraperException("Response too large")
                    output.write(buf,0,n)}
                output.toByteArray()
            }
        }catch(e:ScraperException){throw e}catch(e:IOException){throw ScraperException("Network connection failed or timed out")}finally{connection.disconnect()}
    }
}

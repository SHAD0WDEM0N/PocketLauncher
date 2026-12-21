package com.example.pocketlauncher.update

import android.app.AlertDialog
import com.example.pocketlauncher.theme.AppearancePreferences
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.example.pocketlauncher.BuildConfig
import com.example.pocketlauncher.MainActivity
import com.example.pocketlauncher.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.ByteArrayOutputStream
import java.net.URL
import java.net.HttpURLConnection
import java.security.MessageDigest

/** Fetch public stable release assets only. Never installs without Android confirmation. */
class UpdateManager(private val activity:MainActivity){
    companion object{
        private const val API="https://api.github.com/repos/SHAD0WDEM0N/PocketLauncher/releases/latest"
        private const val RELEASES="https://github.com/SHAD0WDEM0N/PocketLauncher/releases/download/"
        private const val APK="PocketLauncher-ARM64.apk"
        private const val LIMIT=200L*1024*1024
    }
    private data class Release(val tag:String,val url:String,val size:Long,val digest:String)
    private val folder=File(activity.cacheDir,"updates").apply{mkdirs()}
    private val pending=File(folder,APK)
    private var busy=false
    private fun dialog()=AlertDialog.Builder(activity,AppearancePreferences.dialogStyle(activity))
    private fun message(title:String,text:String){
        if(!activity.isFinishing&&!activity.isDestroyed)dialog().setTitle(title).setMessage(text).setPositiveButton("OK",null).show()
    }
    fun show(){
        if(busy){message("PocketLauncher update","An update operation is already in progress.");return}
        val rows=mutableListOf<String>()
        if(!BuildConfig.DEBUG){
            rows.add("Check GitHub for updates")
            if(pending.isFile)rows.add("Install downloaded update")
        }
        rows.add("Export game saves / states")
        rows.add("Import game saves / states")
        dialog().setTitle("PocketLauncher • "+BuildConfig.VERSION_NAME).setItems(rows.toTypedArray()){_,i->
            when(rows[i]){
                "Check GitHub for updates"->check()
                "Install downloaded update"->install()
                "Export game saves / states"->activity.exportGameSaves()
                "Import game saves / states"->activity.importGameSaves()
            }
        }.setNegativeButton("Back",null).show()
    }
    private fun connection(url:String):HttpURLConnection{
        val parsed=URL(url)
        if(parsed.protocol!="https"||parsed.host !in setOf("api.github.com","github.com","release-assets.githubusercontent.com","objects.githubusercontent.com"))throw IOException("Untrusted download address")
        return (parsed.openConnection() as HttpURLConnection).apply{
            instanceFollowRedirects=false;connectTimeout=12000;readTimeout=20000
            setRequestProperty("User-Agent","PocketLauncher/"+BuildConfig.VERSION_NAME)
        }
    }
    private suspend fun release():Release?{
        val c=connection(API)
        c.setRequestProperty("Accept","application/vnd.github+json")
        try{
            if(c.responseCode==404)return null
            if(c.responseCode!=200)throw IOException("GitHub HTTP "+c.responseCode)
            val bytes=c.inputStream.use{input->
                val out=ByteArrayOutputStream();val buffer=ByteArray(8192)
                while(true){coroutineContext.ensureActive();val n=input.read(buffer);if(n<0)break;if(out.size()+n>1024*1024)throw IOException("Release metadata too large");out.write(buffer,0,n)}
                out.toByteArray()
            }
            val json=JSONObject(bytes.toString(Charsets.UTF_8))
            val tag=json.getString("tag_name")
            if(!tag.matches(Regex("v[0-9]{1,6}\\.[0-9]{1,6}\\.[0-9]{1,6}"))||json.optBoolean("draft")||json.optBoolean("prerelease"))throw IOException("Not a stable PocketLauncher release")
            val assets=json.getJSONArray("assets")
            for(i in 0 until assets.length()){
                val asset=assets.getJSONObject(i)
                if(asset.optString("name")!=APK)continue
                val url=asset.getString("browser_download_url")
                if(url!=RELEASES+tag+"/"+APK)throw IOException("Unexpected release asset URL")
                val size=asset.optLong("size",-1)
                if(size !in 1L..LIMIT)throw IOException("Invalid APK size")
                return Release(tag,url,size,asset.optString("digest"))
            }
            throw IOException("Release has no signed ARM64 APK")
        }finally{c.disconnect()}
    }
    private fun newer(tag:String):Boolean{
        val remote=tag.removePrefix("v").split('.').map{it.toInt()}
        val local=BuildConfig.VERSION_NAME.split('.').map{it.toIntOrNull()?:0}
        for(i in 0..2){val a=remote[i];val b=local.getOrElse(i){0};if(a!=b)return a>b}
        return false
    }
    private fun check(){
        busy=true
        activity.lifecycleScope.launch{
            try{
                val result=withContext(Dispatchers.IO){release()}
                if(result==null){message("PocketLauncher update","No signed stable release is published yet.");return@launch}
                if(!newer(result.tag)){message("PocketLauncher update","You already have the latest stable version ("+BuildConfig.VERSION_NAME+").");return@launch}
                dialog().setTitle("Update available • "+result.tag)
                    .setMessage("Download the signed ARM64 APK from GitHub? Android will ask you to confirm installation.")
                    .setPositiveButton("Download"){_,_->download(result)}.setNegativeButton("Later",null).show()
            }catch(e:CancellationException){throw e}catch(e:Exception){message("Update check failed",e.message?:"Unable to contact GitHub")}
            finally{busy=false}
        }
    }
    private suspend fun downloadFile(release:Release,progress:(Int)->Unit){
        val tmp=File(folder,"download.tmp.apk")
        var next=release.url
        try{
            repeat(6){
                val c=connection(next)
                try{
                    val status=c.responseCode
                    if(status in listOf(301,302,303,307,308)){
                        next=URL(URL(next),c.getHeaderField("Location")?:throw IOException("Invalid redirect")).toString()
                        return@repeat
                    }
                    if(status!=200)throw IOException("Download HTTP "+status)
                    val digest=MessageDigest.getInstance("SHA-256")
                    var total=0L;var last=-1
                    c.inputStream.use{input->tmp.outputStream().use{output->
                        val buffer=ByteArray(65536)
                        while(true){coroutineContext.ensureActive();val n=input.read(buffer);if(n<0)break
                            total+=n;if(total>release.size||total>LIMIT)throw IOException("Download exceeds expected size")
                            output.write(buffer,0,n);digest.update(buffer,0,n)
                            val percent=(total*100/release.size).toInt()
                            if(percent!=last){last=percent;progress(percent)}
                        }
                    }}
                    if(total!=release.size)throw IOException("Incomplete APK")
                    val hash=digest.digest().joinToString(""){"%02x".format(it.toInt() and 255)}
                    if(release.digest.startsWith("sha256:")&&!release.digest.substringAfter(':').equals(hash,true))throw IOException("APK checksum mismatch")
                    verify(tmp,release.tag.removePrefix("v"))
                    if(pending.exists()&&!pending.delete())throw IOException("Cannot replace cached update")
                    if(!tmp.renameTo(pending))throw IOException("Cannot retain update")
                    return
                }finally{c.disconnect()}
            }
            throw IOException("Too many redirects")
        }finally{tmp.delete()}
    }
    @Suppress("DEPRECATION")
    private fun certs(info:PackageInfo):Set<String>{
        val signatures=if(Build.VERSION.SDK_INT>=28)info.signingInfo?.apkContentsSigners else info.signatures
        return signatures.orEmpty().map{sig->MessageDigest.getInstance("SHA-256").digest(sig.toByteArray()).joinToString(""){"%02x".format(it.toInt() and 255)}}.toSet()
    }
    @Suppress("DEPRECATION")
    private fun version(info:PackageInfo):Long=if(Build.VERSION.SDK_INT>=28)info.longVersionCode else info.versionCode.toLong()
    @Suppress("DEPRECATION")
    private fun verify(file:File,expectedVersion:String?=null){
        val pm=activity.packageManager
        val flags=if(Build.VERSION.SDK_INT>=28)PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val installed=pm.getPackageInfo(activity.packageName,flags)
        val archive=pm.getPackageArchiveInfo(file.absolutePath,flags)?:throw IOException("Invalid APK")
        if(archive.packageName!=activity.packageName)throw IOException("Wrong app package")
        if(version(archive)<=version(installed))throw IOException("APK is not a newer version")
        if(expectedVersion!=null&&archive.versionName!=expectedVersion)throw IOException("Release version mismatch")
        val current=certs(installed)
        if(current.isEmpty()||certs(archive)!=current)throw IOException("Signing certificate differs. Back up saves before migrating to the permanent signing key.")
    }
    private fun download(release:Release){
        if(busy)return
        busy=true
        val progress=android.widget.ProgressBar(android.view.ContextThemeWrapper(activity,AppearancePreferences.dialogStyle(activity)),null,android.R.attr.progressBarStyleHorizontal).apply{max=100}
        val box=dialog().setTitle("Downloading "+release.tag).setView(progress).setCancelable(false).create()
        box.show()
        activity.lifecycleScope.launch{
            try{
                withContext(Dispatchers.IO){downloadFile(release){value->activity.runOnUiThread{progress.progress=value}}}
                box.dismiss();install()
            }catch(e:CancellationException){throw e}catch(e:Exception){message("Update download failed",e.message?:"Download failed")}
            finally{busy=false;box.dismiss()}
        }
    }
    private fun install(){
        try{
            verify(pending)
            if(!activity.packageManager.canRequestPackageInstalls()){
                dialog().setTitle("Allow app updates").setMessage("Allow PocketLauncher to install apps, then return to Settings > PocketLauncher update > Install downloaded update.")
                    .setPositiveButton("Open Android settings"){_,_->activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+activity.packageName)))}
                    .setNegativeButton("Later",null).show()
                return
            }
            val uri=FileProvider.getUriForFile(activity,activity.packageName+".updates",pending)
            activity.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        }catch(e:Exception){message("Cannot install update",e.message?:"Android installer unavailable")}
    }
}

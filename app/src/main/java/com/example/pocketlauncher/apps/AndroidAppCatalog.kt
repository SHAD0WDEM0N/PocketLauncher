package com.example.pocketlauncher.apps

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.LruCache

/** Only normal launchable activities visible in the current Android profile. */
class AndroidAppCatalog(private val context:Context) {
    @Suppress("DEPRECATION")
    fun discover():List<AndroidApp>{
        val pm=context.packageManager
        val intent=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val revisions=mutableMapOf<String,Long>()
        val entries=pm.queryIntentActivities(intent,0).mapNotNull{resolved->
            val activity=resolved.activityInfo?:return@mapNotNull null
            if(activity.packageName==context.packageName||!activity.exported||!activity.enabled||!activity.applicationInfo.enabled)return@mapNotNull null
            val label=runCatching{resolved.loadLabel(pm).toString().trim()}.getOrDefault("").ifBlank{activity.packageName}
            val info=activity.applicationInfo
            val game=info.category==ApplicationInfo.CATEGORY_GAME||(info.flags and ApplicationInfo.FLAG_IS_GAME)!=0
            val version=revisions.getOrPut(activity.packageName){
                runCatching{pm.getPackageInfo(activity.packageName,0).lastUpdateTime}.getOrDefault(0L)
            }
            AndroidApp(activity.packageName,activity.name,label,game,version)
        }
        return AndroidAppLibrary.ordered(entries)
    }
    /** Resolve the marketplace link without starting any app or making a network request.
     * A chooser/system resolver is not a store; the policy then uses its installed fallback. */
    @Suppress("DEPRECATION")
    fun preferredStorePackage():String?=runCatching{
        context.packageManager.resolveActivity(
            Intent(Intent.ACTION_VIEW,android.net.Uri.parse("market://details?id="+context.packageName)),
            PackageManager.MATCH_DEFAULT_ONLY
        )?.activityInfo?.packageName
    }.getOrNull()

    fun launchIntent(app:AndroidApp)=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        .setComponent(ComponentName(app.packageName,app.activityName))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)

    companion object {
        // 96x96 RGBA, bounded to 8 MiB. Keep neighbouring rows warm and reuse immediately on re-entry.
        private val icons=object:LruCache<String,Bitmap>(8*1024*1024){
            override fun sizeOf(key:String,value:Bitmap)=value.byteCount
        }
        private fun iconKey(app:AndroidApp)=app.id+":"+app.revision
        fun cachedIcon(app:AndroidApp):Bitmap?=icons.get(iconKey(app))
        fun icon(context:Context,app:AndroidApp):Bitmap?{
            val key=iconKey(app)
            cachedIcon(app)?.let{return it}
            return try{
                val drawable=context.packageManager.getActivityIcon(ComponentName(app.packageName,app.activityName)).mutate()
                val bitmap=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888)
                drawable.setBounds(0,0,96,96)
                drawable.draw(Canvas(bitmap))
                icons.put(key,bitmap)
                bitmap
            }catch(_:PackageManager.NameNotFoundException){null}
             catch(_:RuntimeException){null}
        }
    }
}

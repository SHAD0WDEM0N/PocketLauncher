package com.example.pocketlauncher.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.pocketlauncher.R

/**
 * Menu sounds and a quiet background loop for the launcher screens. Music only runs while the
 * launcher is in front and never starts over audio another app is already playing.
 */
class LauncherAudio(private val context:Context){
    private val preferences=context.getSharedPreferences("launcher_audio",Context.MODE_PRIVATE)
    private val attributes=AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    private val pool=SoundPool.Builder().setMaxStreams(3).setAudioAttributes(attributes).build()
    private val move=pool.load(context,R.raw.ui_move,1)
    private val select=pool.load(context,R.raw.ui_select,1)
    private val start=pool.load(context,R.raw.ui_launch,1)
    private val handler=Handler(Looper.getMainLooper())
    private var player:MediaPlayer?=null
    private var inFront=false

    var sounds:Boolean
        get()=preferences.getBoolean("sounds",true)
        set(value){preferences.edit().putBoolean("sounds",value).apply()}
    var music:Boolean
        get()=preferences.getBoolean("music",true)
        set(value){preferences.edit().putBoolean("music",value).apply();if(value)startMusic() else stopMusic()}

    fun cue(value:MenuCue){play(if(value==MenuCue.MOVE)move else select)}
    fun launch(){play(start)}
    private fun play(id:Int){if(sounds)pool.play(id,.6f,.6f,1,0,1f)}

    // A short delay lets a closing game release the audio output first.
    private val begin=Runnable{startMusic()}
    fun resume(){inFront=true;handler.removeCallbacks(begin);handler.postDelayed(begin,700)}
    fun pause(){inFront=false;handler.removeCallbacks(begin);player?.takeIf{it.isPlaying}?.pause()}
    private fun startMusic(){
        if(!inFront||!music)return
        try{
            val existing=player
            if(existing?.isPlaying==true)return
            if((context.getSystemService(Context.AUDIO_SERVICE) as AudioManager).isMusicActive)return
            val ready=existing?:MediaPlayer.create(context,R.raw.ui_music,attributes,0)?.also{
                it.isLooping=true;it.setVolume(.22f,.22f);player=it
            }
            ready?.start()
        }catch(e:IllegalStateException){Log.w("PocketLauncher","Background music unavailable",e);stopMusic()}
    }
    private fun stopMusic(){player?.release();player=null}
    fun release(){handler.removeCallbacks(begin);stopMusic();pool.release()}
}

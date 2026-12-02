package com.example.pocketlauncher.library

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class ScraperKey(context:Context) {
    private val prefs=context.getSharedPreferences("scraper_credentials",Context.MODE_PRIVATE)
    private val alias="pocketlauncher_tgdb_v1"
    private fun key():SecretKey {
        val store=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
        (store.getKey(alias,null) as? SecretKey)?.let{return it}
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply{
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    fun get():String {
        val value=prefs.getString("ciphertext",null)?:return ""
        val iv=prefs.getString("iv",null)?:return ""
        return try{
            val cipher=Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,Base64.decode(iv,Base64.NO_WRAP)))
            cipher.doFinal(Base64.decode(value,Base64.NO_WRAP)).toString(Charsets.UTF_8)
        }catch(e:Exception){""}
    }
    fun set(value:String) {
        if(value.isBlank()){prefs.edit().clear().apply();return}
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,key())
        val bytes=cipher.doFinal(value.trim().toByteArray(Charsets.UTF_8))
        prefs.edit().putString("ciphertext",Base64.encodeToString(bytes,Base64.NO_WRAP))
            .putString("iv",Base64.encodeToString(cipher.iv,Base64.NO_WRAP)).apply()
    }
}

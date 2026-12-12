package com.garmentiva.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** QA/LAT package-bound encrypted storage. No plaintext fallback or garment-data access. */
internal class QaEncryptedStore(context: Context, namespace: String) {
    init { require(namespace in setOf("oauth", "billing", "billing_test", "premium_delivery", "premium_delivery_test")) }
    private val preferences = context.applicationContext.getSharedPreferences("qa_${namespace}_encrypted", Context.MODE_PRIVATE)
    private val aad = (context.packageName + ":$namespace:v1").toByteArray()
    private val alias = context.packageName + ".$namespace.v1"
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    fun read(): JSONObject? {
        val saved = preferences.getString("session", null) ?: return null
        check(saved.length <= 524_288)
        val envelope = JSONObject(saved)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(envelope.getString("iv"), Base64.NO_WRAP)))
        cipher.updateAAD(aad)
        return JSONObject(String(cipher.doFinal(Base64.decode(envelope.getString("data"), Base64.NO_WRAP)), Charsets.UTF_8))
    }
    fun write(value: JSONObject) {
        val bytes = value.toString().toByteArray(Charsets.UTF_8)
        require(bytes.size <= 262_144)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key()); cipher.updateAAD(aad)
        val encoded = JSONObject().put("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .put("data", Base64.encodeToString(cipher.doFinal(bytes), Base64.NO_WRAP))
        check(preferences.edit().putString("session", encoded.toString()).commit())
    }
    fun clear() { check(preferences.edit().clear().commit()) }
}

/** Keep the existing OAuth preference, key alias and AAD unchanged. */
internal class OAuthVault(context: Context) {
    private val store = QaEncryptedStore(context, "oauth")
    fun read() = store.read()
    fun write(value: JSONObject) = store.write(value)
    fun clear() = store.clear()
}

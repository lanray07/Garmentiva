package com.garmentiva.core

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Versioned, purpose-bound AES-256-GCM envelope; no device-bound key or account token. */
object PortableVault {
    const val MAX_PLAIN = 128 * 1024 * 1024
    const val OVERHEAD = 53 // 8 magic + 1 purpose + 16 salt + 12 nonce + 16 tag
    private val magic = "GARMVLT1".toByteArray(Charsets.US_ASCII)
    private const val ITERATIONS = 600_000
    fun validPassword(password: CharArray): Boolean {
        if (password.size !in 20..128 || password.any { it.isISOControl() }) return false
        var i = 0
        while (i < password.size) {
            if (Character.isHighSurrogate(password[i])) {
                if (i + 1 >= password.size || !Character.isLowSurrogate(password[i + 1])) return false
                i += 2
            } else { if (Character.isLowSurrogate(password[i])) return false; i++ }
        }
        return true
    }
    private fun key(password: CharArray, salt: ByteArray): SecretKeySpec {
        require(validPassword(password))
        val spec = PBEKeySpec(password, salt, ITERATIONS, 256)
        return try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            try { SecretKeySpec(bytes, "AES") } finally { bytes.fill(0) }
        } finally { spec.clearPassword() }
    }
    fun encrypt(plain: ByteArray, password: CharArray, purpose: Char = 'D'): ByteArray {
        require(plain.size in 1..MAX_PLAIN && purpose in listOf('D', 'S', 'R'))
        val random = SecureRandom()
        val salt = ByteArray(16).also(random::nextBytes)
        val nonce = ByteArray(12).also(random::nextBytes)
        val header = magic + byteArrayOf(purpose.code.toByte()) + salt + nonce
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(password, salt), GCMParameterSpec(128, nonce))
        cipher.updateAAD(header)
        return header + cipher.doFinal(plain)
    }
    fun decrypt(sealed: ByteArray, password: CharArray, purpose: Char = 'D'): ByteArray {
        require(sealed.size in (OVERHEAD + 1)..(MAX_PLAIN + OVERHEAD))
        require(purpose in listOf('D', 'S', 'R') && sealed.copyOfRange(0, 8).contentEquals(magic) && sealed[8] == purpose.code.toByte())
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(password, sealed.copyOfRange(9, 25)), GCMParameterSpec(128, sealed.copyOfRange(25, 37)))
        cipher.updateAAD(sealed.copyOfRange(0, 37))
        return cipher.doFinal(sealed, 37, sealed.size - 37)
    }
}

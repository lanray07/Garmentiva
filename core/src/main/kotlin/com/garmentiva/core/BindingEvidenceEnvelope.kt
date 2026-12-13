package com.garmentiva.core

import java.nio.ByteBuffer
import java.security.KeyFactory
import java.security.SecureRandom
import java.security.spec.X509EncodedKeySpec
import java.security.spec.MGF1ParameterSpec
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.OAEPParameterSpec
import javax.crypto.spec.PSource

/** Outbound, local-only diagnostics. No password, token, receipt or clothing record belongs here. */
object BindingEvidenceEnvelope {
    private val magic = "GARMBND1".toByteArray(Charsets.US_ASCII)
    fun encrypt(plain: ByteArray, recipientDer: ByteArray): ByteArray {
        require(plain.size in 1..16_384 && recipientDer.size in 256..1024)
        val recipient = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(recipientDer))
        require((recipient as java.security.interfaces.RSAPublicKey).modulus.bitLength() == 3072)
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val rsa = Cipher.getInstance("RSA/ECB/OAEPPadding")
        rsa.init(Cipher.ENCRYPT_MODE, recipient, OAEPParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT))
        val wrapped = rsa.doFinal(key.encoded)
        val nonce = ByteArray(12).also(SecureRandom()::nextBytes)
        val header = magic + ByteBuffer.allocate(2).putShort(wrapped.size.toShort()).array() + wrapped + nonce
        val aes = Cipher.getInstance("AES/GCM/NoPadding")
        aes.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, nonce)); aes.updateAAD(header)
        return header + aes.doFinal(plain)
    }
}

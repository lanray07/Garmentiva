package com.garmentiva.core

import org.junit.Assert.*
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.spec.MGF1ParameterSpec
import javax.crypto.Cipher
import javax.crypto.spec.*

class BindingEvidenceEnvelopeTest {
    @Test fun onlyRecipientCanDecryptAndTamperingFails() {
        val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(3072) }.generateKeyPair()
        val plain = "synthetic private customer evidence".toByteArray()
        val sealed = BindingEvidenceEnvelope.encrypt(plain, pair.public.encoded)
        assertEquals("GARMBND1", String(sealed,0,8))
        assertFalse(String(sealed,Charsets.ISO_8859_1).contains(String(plain)))
        val size = java.nio.ByteBuffer.wrap(sealed,8,2).short.toInt()
        val end = 10 + size + 12
        val rsa = Cipher.getInstance("RSA/ECB/OAEPPadding")
        rsa.init(Cipher.DECRYPT_MODE,pair.private,OAEPParameterSpec("SHA-256","MGF1",MGF1ParameterSpec.SHA256,PSource.PSpecified.DEFAULT))
        val key = SecretKeySpec(rsa.doFinal(sealed.copyOfRange(10,10+size)),"AES")
        fun decode(bytes: ByteArray): ByteArray {
            val aes = Cipher.getInstance("AES/GCM/NoPadding")
            aes.init(Cipher.DECRYPT_MODE,key,GCMParameterSpec(128,bytes.copyOfRange(10+size,end)))
            aes.updateAAD(bytes.copyOfRange(0,end)); return aes.doFinal(bytes.copyOfRange(end,bytes.size))
        }
        assertArrayEquals(plain,decode(sealed))
        sealed[sealed.lastIndex] = (sealed.last().toInt() xor 1).toByte()
        assertThrows(Exception::class.java) { decode(sealed) }
    }
    @Test fun invalidRecipientAndPayloadAreRejected() {
        assertThrows(IllegalArgumentException::class.java) { BindingEvidenceEnvelope.encrypt(byteArrayOf(),ByteArray(400)) }
        val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        assertThrows(IllegalArgumentException::class.java) { BindingEvidenceEnvelope.encrypt(byteArrayOf(1),pair.public.encoded) }
    }
}

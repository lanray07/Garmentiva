package com.garmentiva.core

import org.junit.Assert.*
import org.junit.Test
import java.util.Base64
import java.util.Properties

class PortableVaultTest {
    private val password = "Synthetic recovery phrase 2026 é".toCharArray()
    private val plain = "Synthetic records: garments, labels, العربية".toByteArray(Charsets.UTF_8)
    @Test fun pythonUnicodeFixtureDecryptsInJvm() {
        val fixture = Properties().apply { PortableVaultTest::class.java.getResourceAsStream("/portable-vault-fixture.properties")!!.use { load(it) } }
        val sealed = fixture.getProperty("sealed_hex").chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val pass = String(Base64.getDecoder().decode(fixture.getProperty("pass_utf8_b64")), Charsets.UTF_8).toCharArray()
        assertArrayEquals(Base64.getDecoder().decode(fixture.getProperty("plain_b64")), PortableVault.decrypt(sealed, pass))
    }
    @Test fun roundTripUsesFreshSaltAndNonce() {
        val first = PortableVault.encrypt(plain, password); val second = PortableVault.encrypt(plain, password)
        assertFalse(first.contentEquals(second)); assertArrayEquals(plain, PortableVault.decrypt(first, password))
    }
    @Test fun wrongPassphraseNeverReturnsPlaintext() {
        val sealed = PortableVault.encrypt(plain, password)
        assertThrows(Exception::class.java) { PortableVault.decrypt(sealed, "Different synthetic phrase 2026".toCharArray()) }
    }
    @Test fun tamperedSaltNonceAndTagAreRejected() {
        val sealed = PortableVault.encrypt(plain, password)
        for (index in listOf(9, 25, sealed.lastIndex)) {
            val corrupted = sealed.copyOf(); corrupted[index] = (corrupted[index].toInt() xor 1).toByte()
            assertThrows(Exception::class.java) { PortableVault.decrypt(corrupted, password) }
        }
    }
    @Test fun signingVaultCannotBeUsedAsADataBackup() {
        val sealed = PortableVault.encrypt(plain, password, 'S')
        assertThrows(Exception::class.java) { PortableVault.decrypt(sealed, password) }
        assertArrayEquals(plain, PortableVault.decrypt(sealed, password, 'S'))
    }
    @Test fun malformedVersionLengthAndPassphraseFailClosed() {
        assertThrows(Exception::class.java) { PortableVault.decrypt(ByteArray(53), password) }
        assertThrows(Exception::class.java) { PortableVault.encrypt(byteArrayOf(), password) }
        assertFalse(PortableVault.validPassword("short".toCharArray()))
        assertFalse(PortableVault.validPassword(("x".repeat(20) + '\uD800').toCharArray()))
        assertFalse(PortableVault.validPassword(("x".repeat(20) + '\n').toCharArray()))
        val sealed = PortableVault.encrypt(plain, password); sealed[7] = '2'.code.toByte()
        assertThrows(Exception::class.java) { PortableVault.decrypt(sealed, password) }
    }
}

// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.app.Application
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.Base64
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37], application = Application::class)
class EncryptedAnnotationBackupTest {
    @Test
    fun independentUnicodeFixtureOpensAndAuthenticatesBeforeBundleParsing() {
        val plaintext = EncryptedAnnotationBackup.parse(compact.bytes()).decrypt(passphrase())
        val bundle = AnnotationBundleCodec.decode(plaintext)
        assertEquals(0L, bundle.exportedAtMilliseconds)
        assertTrue(bundle.records.isEmpty())
    }

    @Test
    fun exportsUseFreshSaltWrappedKeyAndIvAndRespectBothSizeLimits() {
        val input = ByteArray(AnnotationBundleCodec.MAX_BYTES) { (it and 255).toByte() }
        val maximum = EncryptedAnnotationBackup.encrypt(input, passphrase())
        assertTrue(maximum.size <= EncryptedAnnotationBackup.MAX_DOCUMENT_BYTES)
        assertArrayEquals(input, EncryptedAnnotationBackup.parse(maximum).decrypt(passphrase()))
        val first = exportEmptyBundle()
        val second = exportEmptyBundle()
        assertNotEquals(header(first).getString("p2s"), header(second).getString("p2s"))
        assertNotEquals(first[1], second[1])
        assertNotEquals(first[2], second[2])
        assertEquals(300_000, header(second).getInt("p2c"))
        assertThrows(IllegalArgumentException::class.java) {
            EncryptedAnnotationBackup.encrypt(
                ByteArray(AnnotationBundleCodec.MAX_BYTES + 1),
                passphrase(),
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            EncryptedAnnotationBackup.parse(
                ByteArray(EncryptedAnnotationBackup.MAX_DOCUMENT_BYTES + 1),
            )
        }
    }

    @Test
    fun malformedHeadersAndNoncanonicalSegmentsFailAtPreflight() {
        val segments = compact.split('.')
        val header = String(Base64.getUrlDecoder().decode(segments[0]), StandardCharsets.UTF_8)
        val unsupported =
            listOf(
                header.replace("PBES2-HS512+A256KW", "PBES2-HS256+A128KW"),
                header.replace("A256GCM", "A128GCM"),
                header.replace("-v1+jwe", "-v2+jwe"),
                header.replace("300000", "1000001"),
                header.replace("300000", "219999"),
                header.replace("300000", "3e5"),
                header.replace("300000", "\"300000\""),
                header.dropLast(1) + ",\"p2c\":300000}",
                header.dropLast(1) + ",\"zip\":\"DEF\"}",
                header.dropLast(1) + ",\"jku\":\"https://fixture.invalid/keys\"}",
                header.replace("AAECAwQFBgcICQoLDA0ODw", "AAECAwQFBgcICQoLDA0ODx"),
            )
        unsupported.forEach { changed ->
            assertThrows(IllegalArgumentException::class.java) {
                EncryptedAnnotationBackup.parse(withHeader(changed, segments))
            }
        }
        for (invalid in listOf(compact.dropLast(1), "$compact=", "$compact.extra", "$compact\n")) {
            assertThrows(IllegalArgumentException::class.java) {
                EncryptedAnnotationBackup.parse(invalid.bytes())
            }
        }
    }

    @Test
    fun wrongPassphraseAndChangesToEachAuthenticatedPartAreRejected() {
        assertThrows(IOException::class.java) {
            EncryptedAnnotationBackup.parse(compact.bytes())
                .decrypt("synthetic wrong passphrase".toCharArray())
        }
        val segments = compact.split('.')
        val header = String(Base64.getUrlDecoder().decode(segments[0]), StandardCharsets.UTF_8)
        rejectsAuthentication(withHeader(header.replace("300000", "300001"), segments))
        for (index in 1..4) {
            val mutated = segments.toMutableList()
            val content = Base64.getUrlDecoder().decode(mutated[index])
            content[0] = (content[0].toInt() xor 1).toByte()
            mutated[index] = Base64.getUrlEncoder().withoutPadding().encodeToString(content)
            rejectsAuthentication(mutated.joinToString(".").bytes())
        }
    }

    @Test
    fun shortOversizedOrMalformedPassphrasesAreRejected() {
        val buffer = byteArrayOf(1)
        assertThrows(IllegalArgumentException::class.java) {
            EncryptedAnnotationBackup.encrypt(buffer, "short fixture".toCharArray())
        }
        assertThrows(IllegalArgumentException::class.java) {
            EncryptedAnnotationBackup.encrypt(buffer, CharArray(129) { 'a' })
        }
        assertThrows(IOException::class.java) {
            val broken = CharArray(18) { 'a' }.apply { this[0] = '\uD800' }
            EncryptedAnnotationBackup.encrypt(buffer, broken)
        }
    }

    private fun rejectsAuthentication(input: ByteArray) {
        val archive = EncryptedAnnotationBackup.parse(input)
        assertThrows(IOException::class.java) { archive.decrypt(passphrase()) }
    }

    private fun exportEmptyBundle(): List<String> {
        val payload = AnnotationBundleCodec.encode(emptyList(), 0)
        return String(
                EncryptedAnnotationBackup.encrypt(payload, passphrase()),
                StandardCharsets.US_ASCII,
            )
            .split('.')
    }

    private fun header(segments: List<String>): JSONObject =
        JSONObject(String(Base64.getUrlDecoder().decode(segments[0]), StandardCharsets.UTF_8))

    private fun withHeader(header: String, segments: List<String>): ByteArray {
        val encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(header.bytes())
        return (listOf(encoded) + segments.drop(1)).joinToString(".").bytes()
    }

    private fun String.bytes() = toByteArray(StandardCharsets.UTF_8)

    private fun passphrase() = fixture.getString("password").toCharArray()

    private val fixture =
        checkNotNull(javaClass.getResourceAsStream("/synthetic-jwe-v1.json")).bufferedReader().use {
            JSONObject(it.readText())
        }
    private val compact = fixture.getString("compact_jwe")
}

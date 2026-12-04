// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.util.JsonReader
import android.util.JsonToken
import com.nimbusds.jose.EncryptionMethod
import com.nimbusds.jose.JOSEException
import com.nimbusds.jose.JOSEObjectType
import com.nimbusds.jose.JWEAlgorithm
import com.nimbusds.jose.JWEHeader
import com.nimbusds.jose.JWEObject
import com.nimbusds.jose.Payload
import com.nimbusds.jose.crypto.PasswordBasedDecrypter
import com.nimbusds.jose.crypto.PasswordBasedEncrypter
import java.io.IOException
import java.io.StringReader
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.StandardCharsets
import java.text.ParseException
import java.util.Base64

internal enum class PortableBackupKind(val mediaType: String, val maximumPlaintext: Int) {
    ANNOTATIONS("calltrack-annotations-v1+jwe", AnnotationBundleCodec.MAX_BYTES),
    CALLBACKS("calltrack-callbacks-v1+jwe", CallbackBundleCodec.MAX_BYTES),
}

/** Only a validated compact JWE can reach password derivation. */
internal class EncryptedAnnotationBackup private constructor(private val archive: JWEObject) {
    fun decrypt(passphrase: CharArray): ByteArray =
        withBackupPassword(passphrase) { password ->
            archive.decrypt(PasswordBasedDecrypter(password))
            archive.payload.toBytes()
        }

    companion object {
        const val MIME_TYPE = "application/jose"
        const val FILE_NAME = "calltrack-annotations.jwe"
        const val MIN_PASSPHRASE_LENGTH = 16
        const val MAX_PASSPHRASE_LENGTH = 128
        const val MAX_DOCUMENT_BYTES =
            MAX_HEADER_LENGTH +
                WRAPPED_KEY_LENGTH +
                NONCE_LENGTH +
                TAG_LENGTH +
                MAX_CIPHERTEXT_LENGTH +
                4

        fun strongEnough(passphrase: CharSequence): Boolean =
            passphrase.length in 1..MAX_PASSPHRASE_LENGTH &&
                Character.codePointCount(passphrase, 0, passphrase.length) >=
                    MIN_PASSPHRASE_LENGTH &&
                passphrase.any { !it.isWhitespace() }

        fun documentLimit(kind: PortableBackupKind): Int =
            MAX_DOCUMENT_BYTES - MAX_CIPHERTEXT_LENGTH + ciphertextLimit(kind.maximumPlaintext)

        fun encrypt(
            plaintext: ByteArray,
            passphrase: CharArray,
            kind: PortableBackupKind = PortableBackupKind.ANNOTATIONS,
        ): ByteArray {
            require(plaintext.size in 1..kind.maximumPlaintext) {
                "Bundle exceeds the encrypted backup limit"
            }
            require(strongEnough(CharBuffer.wrap(passphrase))) { "Invalid backup passphrase" }
            return withBackupPassword(passphrase) { password ->
                val header =
                    JWEHeader.Builder(JWEAlgorithm.PBES2_HS512_A256KW, EncryptionMethod.A256GCM)
                        .type(JOSEObjectType(kind.mediaType))
                        .contentType(AnnotationBundleCodec.MIME_TYPE)
                        .build()
                val archive = JWEObject(header, Payload(plaintext))
                archive.encrypt(PasswordBasedEncrypter(password, SALT_BYTES, EXPORT_ITERATIONS))
                archive.serialize().toByteArray(StandardCharsets.US_ASCII)
            }
        }

        fun parse(
            bytes: ByteArray,
            kind: PortableBackupKind = PortableBackupKind.ANNOTATIONS,
        ): EncryptedAnnotationBackup {
            require(bytes.size in 1..documentLimit(kind)) { "Encrypted backup exceeds size limit" }
            val compact = String(bytes, StandardCharsets.US_ASCII)
            val segments = compact.split('.', limit = COMPACT_SEGMENT_COUNT + 1)
            validateSegments(segments, ciphertextLimit(kind.maximumPlaintext))
            validateHeader(segments[0], kind)
            val archive =
                try {
                    JWEObject.parse(compact)
                } catch (_: ParseException) {
                    throw IOException("Invalid encrypted backup")
                }
            return EncryptedAnnotationBackup(archive)
        }
    }
}

internal inline fun <T> withBackupPassword(passphrase: CharArray, operation: (ByteArray) -> T): T {
    require(passphrase.size in 1..EncryptedAnnotationBackup.MAX_PASSPHRASE_LENGTH) {
        "Invalid backup passphrase"
    }
    val buffer = StandardCharsets.UTF_8.newEncoder().encode(CharBuffer.wrap(passphrase))
    val password = ByteArray(buffer.remaining())
    try {
        buffer.get(password)
        return operation(password)
    } catch (_: JOSEException) {
        throw IOException("Encrypted backup could not be processed")
    } finally {
        password.fill(0)
        if (buffer.hasArray()) buffer.array().fill(0)
    }
}

private fun validateSegments(segments: List<String>, maxCiphertext: Int) {
    require(segments.size == COMPACT_SEGMENT_COUNT) { "Invalid compact backup" }
    require(segments.first().length in 1..MAX_HEADER_LENGTH) { "Invalid backup header length" }
    require(
        segments[WRAPPED_KEY_INDEX].length == WRAPPED_KEY_LENGTH &&
            segments[NONCE_INDEX].length == NONCE_LENGTH,
    ) {
        "Invalid backup key or nonce length"
    }
    require(
        segments[CIPHERTEXT_INDEX].length in 1..maxCiphertext &&
            segments.last().length == TAG_LENGTH,
    ) {
        "Invalid backup ciphertext or tag length"
    }
    require(segments.all(String::canonicalBase64Url)) { "Invalid backup encoding" }
}

private fun validateHeader(segment: String, kind: PortableBackupKind) {
    val header =
        StandardCharsets.UTF_8.newDecoder()
            .decode(ByteBuffer.wrap(Base64.getUrlDecoder().decode(segment)))
    JsonReader(StringReader(header.toString())).use { reader ->
        val seen = HashSet<String>()
        reader.beginObject()
        while (reader.hasNext()) {
            val field = reader.nextName()
            require(seen.add(field)) { "Duplicate backup header field" }
            validateHeaderField(reader, field, kind)
        }
        reader.endObject()
        require(seen.size == BACKUP_HEADER_FIELD_COUNT && reader.peek() == JsonToken.END_DOCUMENT) {
            "Incomplete backup header"
        }
    }
}

private fun validateHeaderField(reader: JsonReader, field: String, kind: PortableBackupKind) {
    if (field == "p2c") {
        require(reader.peek() == JsonToken.NUMBER) { "Invalid backup work factor" }
        val literal = reader.nextString()
        require(
            literal.matches(ITERATION_COUNT) && literal.toInt() in MIN_ITERATIONS..MAX_ITERATIONS,
        ) {
            "Unsupported backup work factor"
        }
        return
    }
    require(reader.peek() == JsonToken.STRING) { "Invalid backup header value" }
    val value = reader.nextString()
    val allowed =
        when (field) {
            "alg" -> value == JWEAlgorithm.PBES2_HS512_A256KW.name
            "enc" -> value == EncryptionMethod.A256GCM.name
            "typ" -> value == kind.mediaType
            "cty" -> value == AnnotationBundleCodec.MIME_TYPE
            "p2s" -> value.length == SALT_LENGTH && value.canonicalBase64Url()
            else -> false
        }
    require(allowed) { "Unsupported backup header" }
}

/** Check unused final bits as well as the unpadded alphabet, without decoding the ciphertext. */
private fun String.canonicalBase64Url(): Boolean {
    if (!matches(BASE64URL_TEXT)) return false
    val lastValue = BASE64URL.indexOf(last())
    return when (length % BASE64_GROUP_LENGTH) {
        0 -> true
        SINGLE_BYTE_TAIL_LENGTH -> lastValue and SINGLE_BYTE_UNUSED_BITS == 0
        TWO_BYTE_TAIL_LENGTH -> lastValue and TWO_BYTE_UNUSED_BITS == 0
        else -> false
    }
}

private fun ciphertextLimit(plaintextBytes: Int): Int =
    (plaintextBytes * BASE64_GROUP_LENGTH + TWO_BYTE_TAIL_LENGTH) / BASE64_DATA_BYTES

private const val BASE64_DATA_BYTES = 3
private const val BACKUP_HEADER_FIELD_COUNT = 6
private const val COMPACT_SEGMENT_COUNT = 5
private const val WRAPPED_KEY_INDEX = 1
private const val NONCE_INDEX = 2
private const val CIPHERTEXT_INDEX = 3
private const val SALT_BYTES = 16
private const val MIN_ITERATIONS = 220_000
private const val EXPORT_ITERATIONS = 300_000
private const val MAX_ITERATIONS = 1_000_000
private val ITERATION_COUNT = Regex("[1-9][0-9]{0,6}")
private const val MAX_HEADER_LENGTH = 512
private const val SALT_LENGTH = 22
private const val WRAPPED_KEY_LENGTH = 54
private const val NONCE_LENGTH = 16
private const val TAG_LENGTH = 22
private const val MAX_CIPHERTEXT_LENGTH = (AnnotationBundleCodec.MAX_BYTES * 4 + 2) / 3
private const val BASE64URL = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
private val BASE64URL_TEXT = Regex("[A-Za-z0-9_-]+")
private const val BASE64_GROUP_LENGTH = 4
private const val SINGLE_BYTE_TAIL_LENGTH = 2
private const val TWO_BYTE_TAIL_LENGTH = 3
private const val SINGLE_BYTE_UNUSED_BITS = 0b1111
private const val TWO_BYTE_UNUSED_BITS = 0b0011

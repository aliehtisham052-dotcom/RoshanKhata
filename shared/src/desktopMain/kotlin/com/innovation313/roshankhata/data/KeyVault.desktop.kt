package com.innovation313.roshankhata.data

import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.Structure
import com.sun.jna.WString

/**
 * The computer's lock: Windows' own DPAPI (CryptProtectData), which seals
 * for the signed-in Windows user — another user on the same computer, or a
 * copy of the file elsewhere, cannot open it, and no key of ours is kept
 * anywhere. Reached through JNA; nothing but Crypt32 and Kernel32, which
 * every Windows has. On a computer that is not Windows
 * (the tests on Linux) there is no lock: null, and the key stays plain.
 */
actual object KeyVault {
    private val windows = System.getProperty("os.name").orEmpty().lowercase().startsWith("windows")

    /**
     * A fixed label for this app's blobs, NOT a secret: it is in the public source, so a program running as the same
     * Windows user can open the key by passing the same label. DPAPI keeps the key from other users and from a copied
     * file; it does not keep it from this user's own programs (8 Nov review m29).
     */
    private val ENTROPY = "roshan-khata-sync-key-v1".toByteArray(Charsets.US_ASCII)

    /**
     * The description DPAPI keeps beside every blob this lock seals: the sync key, and since 17 Nov 2026 the backup
     * password too, so it names neither (the review: the password's blob said "sync key"). Only a description — DPAPI
     * opens a blob without it, so blobs sealed under the old words still open. [ENTROPY] keeps its old words: it is
     * part of every blob's key, and new words would leave every key sealed before unreadable.
     */
    internal const val DESCRIPTION = "Roshan Khata protected data"
    private const val CRYPTPROTECT_UI_FORBIDDEN = 0x1

    @Structure.FieldOrder("cbData", "pbData")
    class DataBlob : Structure() {
        @JvmField var cbData: Int = 0
        @JvmField var pbData: Pointer? = null

        companion object {
            fun of(bytes: ByteArray): DataBlob = DataBlob().apply {
                val m = Memory(maxOf(1, bytes.size).toLong())
                m.write(0, bytes, 0, bytes.size)
                pbData = m
                cbData = bytes.size
                write()
            }
        }

        fun bytes(): ByteArray = pbData?.getByteArray(0, cbData) ?: ByteArray(0)
    }

    private interface Crypt32 : com.sun.jna.Library {
        fun CryptProtectData(
            pDataIn: DataBlob, szDataDescr: WString?, pOptionalEntropy: DataBlob?, pvReserved: Pointer?,
            pPromptStruct: Pointer?, dwFlags: Int, pDataOut: DataBlob
        ): Boolean
        fun CryptUnprotectData(
            pDataIn: DataBlob, ppszDataDescr: Pointer?, pOptionalEntropy: DataBlob?, pvReserved: Pointer?,
            pPromptStruct: Pointer?, dwFlags: Int, pDataOut: DataBlob
        ): Boolean
    }

    private interface Kernel32 : com.sun.jna.Library {
        fun LocalFree(hMem: Pointer?): Pointer?
    }

    private val crypt32: Crypt32 by lazy { Native.load("Crypt32", Crypt32::class.java) }
    private val kernel32: Kernel32 by lazy { Native.load("Kernel32", Kernel32::class.java) }

    /** JNA's library or Windows' call not reachable (quarantined, a locked TEMP): the lock did not answer. */
    private fun <T> withLock(block: () -> T): T = try {
        block()
    } catch (e: KeyLockUnavailable) {
        throw e
    } catch (e: Throwable) {
        // UnsatisfiedLinkError, NoClassDefFoundError, a JNA Error: never a reason to keep the key plain.
        throw KeyLockUnavailable("dpapi: " + (e.message ?: e.javaClass.simpleName), e)
    }

    /** On Windows the lock is always there: a refusal to seal is [KeyLockUnavailable], never a plain key. */
    actual fun wrap(plain: ByteArray): ByteArray? {
        if (!windows) return null
        return withLock {
            val out = DataBlob()
            if (!crypt32.CryptProtectData(DataBlob.of(plain), WString(DESCRIPTION), DataBlob.of(ENTROPY), null, null, CRYPTPROTECT_UI_FORBIDDEN, out)) {
                throw KeyLockUnavailable("dpapi: CryptProtectData refused")
            }
            out.read()
            try { out.bytes() } finally { kernel32.LocalFree(out.pbData) }
        }
    }

    /*
     * For the reader only; the code asks [NOT_NOW] and takes every other refusal as final. DPAPI's answers that mean
     * "this blob is not for this Windows user", for good: 13, 0x80090005, 0x80090003, 0x8009000B. Not ours or damaged
     * (ERROR_INVALID_DATA, NTE_BAD_DATA, NTE_BAD_KEY), and NTE_BAD_KEY_STATE — sealed by another user or
     * another computer, or a master key gone for good after an administrator reset the password (Microsoft's
     * KB 904800: "Key not valid for use in specified state" for another user's data). Waiting cannot open those.
     */

    /**
     * The refusals that only mean "not now": the protection service (RPC) not answering, memory or resources
     * short, the profile's disk not ready. Only these wait ([KeyLockUnavailable]); every other refusal is read
     * as not this device's key, as before. Listing the transient ones (not the final ones) is the safe way round:
     * the Windows runner showed that a damaged blob comes back with a code outside those four (CI, 23 Oct
     * 2026), and such a book must turn sync off, not wait for ever.
     */
    private val NOT_NOW = setOf(
        8, 14, 21, 1450, 1722, 1726, 1727,                       // ERROR_NOT_ENOUGH_MEMORY, _OUTOFMEMORY, _NOT_READY, _NO_SYSTEM_RESOURCES, RPC_S_*
        0x8007000E.toInt(), 0x800706BA.toInt(), 0x800706BE.toInt(), 0x800706BF.toInt()
    )

    /**
     * Null when Windows will not open it for this user (another user's, another computer's — not this device's).
     * Any other refusal — the profile's key files not reachable yet, the protection service not answering — is the
     * lock not answering ([KeyLockUnavailable]): a null there turned live sync off and un-paired the shop
     * (23 Oct 2026, the review's R97; lesson 48).
     */
    actual fun unwrap(wrapped: ByteArray): ByteArray? {
        if (!windows) return null
        return withLock {
            val out = DataBlob()
            if (!crypt32.CryptUnprotectData(DataBlob.of(wrapped), null, DataBlob.of(ENTROPY), null, null, CRYPTPROTECT_UI_FORBIDDEN, out)) {
                // Read at once: JNA keeps the call's GetLastError for this thread until the next native call.
                val err = Native.getLastError()
                if (err in NOT_NOW) throw KeyLockUnavailable("dpapi: CryptUnprotectData error " + Integer.toHexString(err))
                return@withLock null
            }
            out.read()
            try { out.bytes() } finally { kernel32.LocalFree(out.pbData) }
        }
    }
}

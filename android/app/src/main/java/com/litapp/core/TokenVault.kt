package com.litapp.core

import android.annotation.SuppressLint
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import com.litapp.account.APPROVED_IDENTITY_VERIFIER_INSTALLED
import com.litapp.account.APPROVED_RESTART_PROOF_INSTALLED
import com.litapp.account.MemberVaultBackend
import com.litapp.account.identityContractAvailability
import com.litapp.account.memberTokenSaveAllowed
import com.litapp.account.VAULT_SESSION_STATE_KEY
import com.litapp.account.VAULT_SESSION_STATE_SIGNED_OUT
import com.litapp.account.VaultClearOutcome
import com.litapp.account.VaultFailureReason
import com.litapp.account.VaultReadOutcome
import com.litapp.account.VaultWriteOutcome
import com.litapp.account.classifyVaultRecord
import com.litapp.account.isPendingCleanupState
import com.litapp.account.isSignedOutMarker
import com.litapp.account.isValidGcmIvSize
import com.litapp.account.vaultClearOutcome
import com.litapp.account.vaultSessionOutcome
import com.litapp.account.vaultWriteOutcome
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.nio.channels.CancelledKeyException
import java.security.GeneralSecurityException
import java.security.InvalidKeyException
import java.security.KeyStore
import java.security.KeyStoreException
import java.security.ProviderException
import java.security.UnrecoverableKeyException
import java.security.cert.CertificateException
import javax.crypto.AEADBadTagException
import javax.crypto.BadPaddingException
import javax.crypto.Cipher
import javax.crypto.IllegalBlockSizeException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class MemberSession(
    val jwt: String,
    val userId: Long,
    val username: String,
    val expiresAtEpochSeconds: Long,
) {
    fun isExpired(nowEpochSeconds: Long = System.currentTimeMillis() / 1000L): Boolean =
        expiresAtEpochSeconds > 0L && nowEpochSeconds >= expiresAtEpochSeconds
}

/**
 * Persists only the session JWT and user handle using AndroidKeyStore AES-GCM.
 * Passwords are never saved to disk.
 */
class TokenVault(context: Context) : MemberVaultBackend {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    override fun save(session: MemberSession): VaultWriteOutcome = synchronized(lock) {
        saveLocked(session)
    }

    // Synchronous commits are required so a reported save or rollback is durable before returning.
    @SuppressLint("ApplySharedPref")
    private fun saveLocked(session: MemberSession): VaultWriteOutcome {
        // A-02 defense in depth: no approved verifier means no credential persistence.
        if (!memberTokenSaveAllowed(
                identityContractAvailability(),
                verifierInstalled = APPROVED_IDENTITY_VERIFIER_INSTALLED,
                restartProofApproved = APPROVED_RESTART_PROOF_INSTALLED,
            )
        ) {
            return VaultWriteOutcome.Failed(VaultFailureReason.EncryptionFailed)
        }
        val payload = try {
            JSONObject()
                .put("jwt", session.jwt)
                .put("userId", session.userId)
                .put("username", session.username)
                .put("exp", session.expiresAtEpochSeconds)
                .toString()
                .toByteArray(Charsets.UTF_8)
        } catch (e: Exception) {
            return VaultWriteOutcome.Failed(VaultFailureReason.Unknown)
        }
        val key = try {
            getOrCreateKey()
        } catch (e: IOException) {
            return VaultWriteOutcome.Failed(VaultFailureReason.StorageInaccessible)
        } catch (e: GeneralSecurityException) {
            return VaultWriteOutcome.Failed(VaultFailureReason.KeyStoreUnavailable)
        } catch (e: SecurityException) {
            return VaultWriteOutcome.Failed(VaultFailureReason.StorageInaccessible)
        } catch (e: ProviderException) {
            return VaultWriteOutcome.Failed(VaultFailureReason.KeyStoreUnavailable)
        } catch (e: Exception) {
            return VaultWriteOutcome.Failed(VaultFailureReason.Unknown)
        }
        val encryptedPair = try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            cipher.iv to cipher.doFinal(payload)
        } catch (e: GeneralSecurityException) {
            return VaultWriteOutcome.Failed(VaultFailureReason.EncryptionFailed)
        } catch (e: ProviderException) {
            return VaultWriteOutcome.Failed(VaultFailureReason.EncryptionFailed)
        } catch (e: Exception) {
            return VaultWriteOutcome.Failed(VaultFailureReason.EncryptionFailed)
        }
        val (iv, encrypted) = encryptedPair
        val previousIv = try { prefs.getString(KEY_IV, null) } catch (e: Exception) { null }
        val previousBlob = try { prefs.getString(KEY_BLOB, null) } catch (e: Exception) { null }
        val previousState = try { prefs.getString(VAULT_SESSION_STATE_KEY, null) } catch (e: Exception) { null }
        val committed = try {
            prefs.edit()
                .putString(KEY_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
                .putString(KEY_BLOB, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                .remove(VAULT_SESSION_STATE_KEY)
                .commit()
        } catch (e: Exception) {
            false
        }
        if (committed) return vaultWriteOutcome(true)
        // Best-effort rollback keeps an existing valid record or clears an uncommitted write.
        try {
            val rollback = prefs.edit()
            if (previousIv != null && previousBlob != null) {
                rollback.putString(KEY_IV, previousIv).putString(KEY_BLOB, previousBlob)
            } else {
                rollback.remove(KEY_IV).remove(KEY_BLOB)
            }
            if (previousState != null) {
                rollback.putString(VAULT_SESSION_STATE_KEY, previousState)
            } else {
                rollback.remove(VAULT_SESSION_STATE_KEY)
            }
            rollback.commit()
        } catch (ignored: Exception) {
        }
        return vaultWriteOutcome(false)
    }

    override fun read(): VaultReadOutcome = synchronized(lock) {
        try {
            readInternal()
        } catch (e: Exception) {
            VaultReadOutcome.TransientFailure(VaultFailureReason.Unknown)
        }
    }

    private fun readInternal(): VaultReadOutcome {
        val marker = try { prefs.getString(VAULT_SESSION_STATE_KEY, null) } catch (e: Exception) { null }
        if (isSignedOutMarker(marker)) return VaultReadOutcome.Absent
        val ivB64 = prefs.getString(KEY_IV, null)
        val blobB64 = prefs.getString(KEY_BLOB, null)
        val recordOutcome = classifyVaultRecord(ivB64, blobB64)
        if (recordOutcome != null) return recordOutcome

        val key = try {
            getExistingKey()
        } catch (e: UnrecoverableKeyException) {
            return VaultReadOutcome.Unrecoverable(VaultFailureReason.KeyMissing)
        } catch (e: KeyPermanentlyInvalidatedException) {
            return VaultReadOutcome.Unrecoverable(VaultFailureReason.KeyMissing)
        } catch (e: CancelledKeyException) {
            return VaultReadOutcome.Unrecoverable(VaultFailureReason.KeyMissing)
        } catch (e: KeyStoreException) {
            return VaultReadOutcome.TransientFailure(VaultFailureReason.StorageInaccessible)
        } catch (e: IOException) {
            return VaultReadOutcome.TransientFailure(VaultFailureReason.StorageInaccessible)
        } catch (e: CertificateException) {
            return VaultReadOutcome.TransientFailure(VaultFailureReason.StorageInaccessible)
        } catch (e: GeneralSecurityException) {
            return VaultReadOutcome.TransientFailure(VaultFailureReason.StorageInaccessible)
        } catch (e: SecurityException) {
            return VaultReadOutcome.TransientFailure(VaultFailureReason.StorageInaccessible)
        } catch (e: ProviderException) {
            return VaultReadOutcome.TransientFailure(VaultFailureReason.StorageInaccessible)
        } catch (e: Exception) {
            return VaultReadOutcome.TransientFailure(VaultFailureReason.Unknown)
        }
        if (key == null) {
            return VaultReadOutcome.Unrecoverable(VaultFailureReason.KeyMissing)
        }

        val iv = try {
            Base64.decode(ivB64.orEmpty(), Base64.NO_WRAP)
        } catch (e: IllegalArgumentException) {
            return VaultReadOutcome.Unrecoverable(VaultFailureReason.CorruptRecord)
        }
        val blob = try {
            Base64.decode(blobB64.orEmpty(), Base64.NO_WRAP)
        } catch (e: IllegalArgumentException) {
            return VaultReadOutcome.Unrecoverable(VaultFailureReason.CorruptRecord)
        }
        if (!isValidGcmIvSize(iv.size)) {
            return VaultReadOutcome.Unrecoverable(VaultFailureReason.CorruptRecord)
        }

        val plain = try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(blob), Charsets.UTF_8)
        } catch (e: AEADBadTagException) {
            return VaultReadOutcome.Unrecoverable(VaultFailureReason.CorruptRecord)
        } catch (e: BadPaddingException) {
            return VaultReadOutcome.Unrecoverable(VaultFailureReason.CorruptRecord)
        } catch (e: IllegalBlockSizeException) {
            return VaultReadOutcome.Unrecoverable(VaultFailureReason.CorruptRecord)
        } catch (e: KeyPermanentlyInvalidatedException) {
            return VaultReadOutcome.Unrecoverable(VaultFailureReason.KeyMissing)
        } catch (e: CancelledKeyException) {
            return VaultReadOutcome.Unrecoverable(VaultFailureReason.KeyMissing)
        } catch (e: UnrecoverableKeyException) {
            return VaultReadOutcome.Unrecoverable(VaultFailureReason.KeyMissing)
        } catch (e: InvalidKeyException) {
            return VaultReadOutcome.Unrecoverable(VaultFailureReason.KeyMissing)
        } catch (e: IllegalArgumentException) {
            return VaultReadOutcome.Unrecoverable(VaultFailureReason.CorruptRecord)
        } catch (e: KeyStoreException) {
            return VaultReadOutcome.TransientFailure(VaultFailureReason.StorageInaccessible)
        } catch (e: IOException) {
            return VaultReadOutcome.TransientFailure(VaultFailureReason.StorageInaccessible)
        } catch (e: SecurityException) {
            return VaultReadOutcome.TransientFailure(VaultFailureReason.StorageInaccessible)
        } catch (e: ProviderException) {
            return VaultReadOutcome.TransientFailure(VaultFailureReason.KeyStoreUnavailable)
        } catch (e: GeneralSecurityException) {
            return VaultReadOutcome.TransientFailure(VaultFailureReason.KeyStoreUnavailable)
        } catch (e: Exception) {
            return VaultReadOutcome.TransientFailure(VaultFailureReason.Unknown)
        }

        return try {
            val json = JSONObject(plain)
            vaultSessionOutcome(
                jwt = json.optString("jwt", ""),
                userId = json.optLong("userId", 0L),
                username = json.optString("username", ""),
                expiresAtEpochSeconds = json.optLong("exp", 0L),
            )
        } catch (e: JSONException) {
            VaultReadOutcome.Unrecoverable(VaultFailureReason.CorruptRecord)
        } catch (e: IllegalArgumentException) {
            VaultReadOutcome.Unrecoverable(VaultFailureReason.CorruptRecord)
        }
    }

    private fun getExistingKey(): SecretKey? = synchronized(lock) {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        keyStore.getKey(KEY_ALIAS, null) as? SecretKey
    }

    /**
     * Removes the encrypted record and writes the signed-out marker in one commit.
     * If that commit fails, a marker-only fallback is attempted so a stale record
     * cannot restore after restart. Never throws.
     *
     * `Cleared` means the IV/blob keys and marker committed together (physical deletion).
     * `Durable` means only the signed-out marker committed; the stale blob is unreadable
     * but its keys are still stored, so [hasPendingCleanup] reports true after restart.
     */
    // Synchronous commit keeps the signed-out marker durable before returning.
    @SuppressLint("ApplySharedPref")
    override fun clearDurably(): VaultClearOutcome = synchronized(lock) {
        if (removeRecordAndMarkSignedOut()) return@synchronized VaultClearOutcome.Cleared
        val marked = try {
            prefs.edit()
                .putString(VAULT_SESSION_STATE_KEY, VAULT_SESSION_STATE_SIGNED_OUT)
                .commit()
        } catch (e: Exception) {
            false
        }
        vaultClearOutcome(removalCommitted = false, markerCommitted = marked)
    }

    /**
     * True when a signed-out marker coexists with leftover IV/blob keys, meaning
     * physical cleanup is still owed after a `Durable` fallback. A missing or
     * unreadable prefs entry is treated as no pending cleanup.
     */
    override fun hasPendingCleanup(): Boolean = synchronized(lock) {
        try {
            val marker = prefs.getString(VAULT_SESSION_STATE_KEY, null)
            isPendingCleanupState(marker, prefs.contains(KEY_IV), prefs.contains(KEY_BLOB))
        } catch (e: Exception) {
            false
        }
    }

    // Synchronous commit keeps deletion and marker atomic and durable.
    @SuppressLint("ApplySharedPref")
    private fun removeRecordAndMarkSignedOut(): Boolean = try {
        prefs.edit()
            .remove(KEY_IV)
            .remove(KEY_BLOB)
            .putString(VAULT_SESSION_STATE_KEY, VAULT_SESSION_STATE_SIGNED_OUT)
            .commit()
    } catch (e: Exception) {
        false
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "litapp_member_jwt_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PREFS_NAME = "litapp_member_vault"
        private const val KEY_IV = "session_iv"
        private const val KEY_BLOB = "session_blob"
        private const val GCM_TAG_BITS = 128
    }
}

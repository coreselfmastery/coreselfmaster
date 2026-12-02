package com.core.selfmastery.core.data

import com.core.selfmastery.core.database.entity.VaultEntry
import com.core.selfmastery.core.database.dao.VaultDao
import com.core.selfmastery.core.security.VaultCrypto
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.crypto.spec.SecretKeySpec

/** A decrypted view of one vault item, only for the unlocked session. */
data class VaultItem(
    val id: Long,
    val category: String,
    val title: String,
    val username: String,
    val secret: String,
    val url: String,
    val notes: String,
    val favorite: Boolean,
    val updatedAt: Long,
)

sealed interface VaultState {
    data object NotSetUp : VaultState
    data object Locked : VaultState
    data class Unlocked(val items: Flow<List<VaultItem>>) : VaultState
}

/**
 * The secure vault: passwords, bank accounts, email logins, website
 * credentials and secret notes — all AES-256-GCM encrypted with a key
 * derived from the owner's passphrase (PBKDF2, 150k iterations).
 *
 * Design contract:
 *  - The passphrase exists only in volatile memory while the vault is
 *    unlocked. It is never written to disk, never logged, never sent
 *    anywhere (no network).
 *  - Auto-lock: any inactivity for [LOCK_AFTER_MINUTES] minutes locks the
 *    vault and zeroes the key reference; the UI observes this.
 *  - Only items the owner imports are stored. Nothing is scanned or copied
 *    from anywhere on the device.
 */
class VaultRepository(
    private val dao: VaultDao,
    private val container: AppContainer,
) {
    companion object {
        const val LOCK_AFTER_MINUTES = 3L
    }

    @Volatile
    private var key: SecretKeySpec? = null

    @Volatile
    private var lastActivity: Long = 0L

    suspend fun isSetUp(): Boolean = container.settingsRepository.settingsFlow.first().vaultSaltB64.isNotBlank()
    val isUnlocked: Boolean get() = key != null

    fun touch() {
        lastActivity = System.currentTimeMillis()
    }

    /** True when the vault has been idle long enough to auto-lock. */
    fun shouldAutoLock(now: Long = System.currentTimeMillis()): Boolean =
        key != null && now - lastActivity > LOCK_AFTER_MINUTES * 60_000L

    /**
     * First-time setup: creates the salt + verifier from the passphrase.
     * Returns false when a vault already exists (call [unlock] instead).
     */
    suspend fun setUp(passphrase: String): Boolean {
        val repo = container.settingsRepository
        if (repo.settingsFlow.first().vaultSaltB64.isNotBlank()) return false
        val salt = VaultCrypto.newSalt()
        val verify = VaultCrypto.makeVerifier(VaultCrypto.deriveKey(passphrase, salt))
        repo.setVaultMaterial(salt, verify)
        return true
    }

    /** True when the passphrase matches. Unlocks the vault on success. */
    suspend fun unlock(passphrase: String): Boolean {
        val material = container.settingsRepository.settingsFlow.first()
        val salt = material.vaultSaltB64
        if (salt.isBlank() || material.vaultCheckB64.isBlank()) return false
        if (!VaultCrypto.verifyPassphrase(passphrase, salt, material.vaultCheckB64)) return false
        key = VaultCrypto.deriveKey(passphrase, salt)
        touch()
        return true
    }

    /** Locks the vault; the derived key goes out of scope. */
    fun lock() {
        key = null
    }

    /** Generates a strong passphrase-style password for new entries. */
    fun generateSecret(length: Int = 20): String = VaultCrypto.generatePassword(length)

    private fun requireKey(): SecretKeySpec =
        key ?: error("Vault is locked")

    /** All decrypted items (only valid while unlocked). */
    fun observeItems(): Flow<List<VaultItem>> =
        dao.observeAll().map { rows -> rows.map { decrypt(it) } }

    private fun decrypt(row: VaultEntry): VaultItem {
        val k = requireKey()
        return VaultItem(
            id = row.id,
            category = row.category,
            title = row.title,
            username = row.username,
            secret = runCatching { VaultCrypto.decrypt(k, row.secretEnc) }.getOrDefault(""),
            url = row.url,
            notes = runCatching { VaultCrypto.decrypt(k, row.notesEnc) }.getOrDefault(""),
            favorite = row.favorite,
            updatedAt = row.updatedAt,
        )
    }

    /** Saves a new item (or updates an existing one when [id] > 0). */
    suspend fun save(
        id: Long,
        category: String,
        title: String,
        username: String,
        secret: String,
        url: String,
        notes: String,
        favorite: Boolean,
    ): Long {
        val k = requireKey()
        val now = System.currentTimeMillis()
        val existing = if (id > 0) dao.findById(id) else null
        val entry = VaultEntry(
            id = if (id > 0) id else 0,
            category = category,
            title = title.trim().ifBlank { "Untitled" },
            username = username.trim(),
            secretEnc = VaultCrypto.encrypt(k, secret),
            url = url.trim(),
            notesEnc = if (notes.isBlank()) "" else VaultCrypto.encrypt(k, notes),
            favorite = favorite,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
        )
        touch()
        return dao.upsert(entry)
    }

    suspend fun delete(id: Long) {
        touch()
        dao.delete(id)
    }

    /** Search titles, usernames and urls (secret text is searched only on exact match). */
    suspend fun search(query: String): List<VaultItem> {
        val q = query.trim().lowercase()
        val all = observeItems().first()
        if (q.isBlank()) return all
        return all.filter {
            it.title.lowercase().contains(q) ||
                it.username.lowercase().contains(q) ||
                it.url.lowercase().contains(q) ||
                it.category.lowercase().contains(q)
        }
    }
}

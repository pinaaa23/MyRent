package com.myrent.app.data.settings

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Repository pengelola Profil Toko terisolasi per akun di path "toko/{uid}/pengaturan/profil"
 * Mendukung pembacaan & penyimpanan link Google Spreadsheet & Webhook URL per toko
 */
class StoreProfileRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    companion object {
        const val DEFAULT_WEBHOOK_URL = "https://script.google.com/macros/s/AKfycbwHsXKZuyl_2s69rS8RwdKWHRO5Ba4oXA7zzQj1noRciZHy31Om-HPe42QqgKhS8m8K/exec"
        const val DEFAULT_SPREADSHEET_URL = "https://docs.google.com/spreadsheets/d/11yxn-9fb5Iav0HOHxq_aPgvQD5NPJdehiTzy5SqgG5Y/edit?usp=sharing"
    }

    private val currentUid: String
        get() = auth.currentUser?.uid ?: ""

    private val isEmailVerified: Boolean
        get() = auth.currentUser?.isEmailVerified == true

    private val userEmail: String
        get() = auth.currentUser?.email?.lowercase() ?: ""

    private fun getProfilDocRef(uid: String = currentUid): DocumentReference {
        require(uid.isNotEmpty()) { "UID tidak boleh kosong." }
        return firestore.collection("toko").document(uid).collection("pengaturan").document("profil")
    }

    /**
     * Aliran data realtime StoreProfileDoc via Flow dari toko/{uid}/pengaturan/profil
     */
    fun getStoreProfileFlow(): Flow<StoreProfileDoc> = callbackFlow {
        val uid = currentUid
        if (uid.isEmpty() || !isEmailVerified) {
            trySend(StoreProfileDoc(spreadsheetUrl = DEFAULT_SPREADSHEET_URL, webhookUrl = DEFAULT_WEBHOOK_URL))
            awaitClose { }
            return@callbackFlow
        }

        val listener = getProfilDocRef(uid).addSnapshotListener { snapshot, error ->
            if (error != null || snapshot == null || !snapshot.exists()) {
                val defaultDoc = StoreProfileDoc(spreadsheetUrl = DEFAULT_SPREADSHEET_URL, webhookUrl = DEFAULT_WEBHOOK_URL)
                trySend(defaultDoc)
                return@addSnapshotListener
            }

            val savedUrl = snapshot.getString("spreadsheetUrl") ?: ""
            val finalSpreadsheetUrl = savedUrl.ifEmpty { DEFAULT_SPREADSHEET_URL }

            val savedWebhook = snapshot.getString("webhookUrl") ?: ""
            val finalWebhookUrl = savedWebhook.ifEmpty { DEFAULT_WEBHOOK_URL }

            val doc = StoreProfileDoc(
                nama = snapshot.getString("nama") ?: "",
                noTelp = snapshot.getString("noTelp") ?: "",
                alamat = snapshot.getString("alamat") ?: "",
                fotoBase64 = snapshot.getString("fotoBase64") ?: "",
                qrisBase64 = snapshot.getString("qrisBase64") ?: "",
                jamMaksimalPengembalian = snapshot.getString("jamMaksimalPengembalian") ?: "19.00",
                spreadsheetUrl = finalSpreadsheetUrl,
                webhookUrl = finalWebhookUrl,
                updatedAt = snapshot.getLong("updatedAt") ?: System.currentTimeMillis()
            )

            trySend(doc)
        }

        awaitClose { listener.remove() }
    }

    /**
     * Membaca StoreProfileDoc sekali dari toko/{uid}/pengaturan/profil
     */
    suspend fun getStoreProfile(): Result<StoreProfileDoc> = runCatching {
        val uid = currentUid
        if (uid.isEmpty() || !isEmailVerified) return Result.success(StoreProfileDoc(spreadsheetUrl = DEFAULT_SPREADSHEET_URL, webhookUrl = DEFAULT_WEBHOOK_URL))

        val snapshot = getProfilDocRef(uid).get().await()
        if (!snapshot.exists()) {
            return Result.success(StoreProfileDoc(spreadsheetUrl = DEFAULT_SPREADSHEET_URL, webhookUrl = DEFAULT_WEBHOOK_URL))
        }

        val savedUrl = snapshot.getString("spreadsheetUrl") ?: ""
        val finalSpreadsheetUrl = savedUrl.ifEmpty { DEFAULT_SPREADSHEET_URL }

        val savedWebhook = snapshot.getString("webhookUrl") ?: ""
        val finalWebhookUrl = savedWebhook.ifEmpty { DEFAULT_WEBHOOK_URL }

        StoreProfileDoc(
            nama = snapshot.getString("nama") ?: "",
            noTelp = snapshot.getString("noTelp") ?: "",
            alamat = snapshot.getString("alamat") ?: "",
            fotoBase64 = snapshot.getString("fotoBase64") ?: "",
            qrisBase64 = snapshot.getString("qrisBase64") ?: "",
            jamMaksimalPengembalian = snapshot.getString("jamMaksimalPengembalian") ?: "19.00",
            spreadsheetUrl = finalSpreadsheetUrl,
            webhookUrl = finalWebhookUrl,
            updatedAt = snapshot.getLong("updatedAt") ?: System.currentTimeMillis()
        )
    }

    /**
     * Menyimpan atau memperbarui profil toko di toko/{uid}/pengaturan/profil
     */
    suspend fun saveStoreProfile(profile: StoreProfileDoc): Result<Unit> = runCatching {
        val uid = currentUid
        require(uid.isNotEmpty() && isEmailVerified) { "Pengguna belum login atau email belum diverifikasi" }

        val finalNama = profile.nama.trim().ifEmpty { "MyRent Store" }

        val map = mapOf(
            "nama" to finalNama,
            "noTelp" to profile.noTelp.trim(),
            "alamat" to profile.alamat.trim(),
            "fotoBase64" to profile.fotoBase64,
            "qrisBase64" to profile.qrisBase64,
            "jamMaksimalPengembalian" to profile.jamMaksimalPengembalian.ifEmpty { "19.00" }.trim(),
            "spreadsheetUrl" to profile.spreadsheetUrl.trim(),
            "webhookUrl" to profile.webhookUrl.trim(),
            "updatedAt" to System.currentTimeMillis()
        )
        getProfilDocRef(uid).set(map, SetOptions.merge()).await()
    }
}

package com.myrent.app.data.customer

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class CustomerRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val currentUid: String
        get() = auth.currentUser?.uid ?: ""

    private val isEmailVerified: Boolean
        get() = auth.currentUser?.isEmailVerified == true

    private fun getCustomersCollection(uid: String = currentUid): CollectionReference {
        require(uid.isNotEmpty()) { "UID tidak boleh kosong." }
        return firestore.collection("toko").document(uid).collection("customers")
    }

    fun getCustomersFlow(): Flow<List<Customer>> = callbackFlow {
        val uid = currentUid
        if (uid.isEmpty() || !isEmailVerified) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }

        val listener = getCustomersCollection(uid).addSnapshotListener { snapshot, error ->
            if (error != null) {
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snapshot?.documents?.mapNotNull { doc ->
                Customer(
                    id = doc.id,
                    cabangId = doc.getString("cabangId") ?: "",
                    nama = doc.getString("nama") ?: "",
                    noWa = doc.getString("noWa") ?: "",
                    dibuatPada = doc.getLong("dibuatPada") ?: System.currentTimeMillis(),
                    diubahPada = doc.getLong("diubahPada") ?: System.currentTimeMillis()
                )
            }?.sortedByDescending { it.diubahPada } ?: emptyList()

            trySend(list)
        }
        awaitClose { listener.remove() }
    }

    suspend fun upsertCustomer(nama: String, noWaRaw: String): Result<Customer> = runCatching {
        val uid = currentUid
        require(uid.isNotEmpty() && isEmailVerified) { "Pengguna belum login atau email belum diverifikasi" }

        val noWaNorm = normalizeNoWa(noWaRaw)
        require(noWaNorm.isNotEmpty()) { "Nomor WA tidak valid" }

        val docRef = getCustomersCollection(uid).document(noWaNorm)
        val snapshot = docRef.get().await()

        val now = System.currentTimeMillis()

        if (snapshot.exists()) {
            val oldNama = snapshot.getString("nama") ?: ""
            val finalNama = if (nama.trim().isNotEmpty()) nama.trim() else oldNama

            val updateMap = mapOf(
                "nama" to finalNama,
                "diubahPada" to now
            )
            docRef.set(updateMap, SetOptions.merge()).await()

            Customer(
                id = noWaNorm,
                nama = finalNama,
                noWa = noWaNorm,
                diubahPada = now
            )
        } else {
            val finalNama = nama.trim().ifEmpty { "Pelanggan $noWaNorm" }
            val newCustomerMap = mapOf(
                "nama" to finalNama,
                "noWa" to noWaNorm,
                "dibuatPada" to now,
                "diubahPada" to now
            )
            docRef.set(newCustomerMap, SetOptions.merge()).await()

            Customer(
                id = noWaNorm,
                nama = finalNama,
                noWa = noWaNorm,
                dibuatPada = now,
                diubahPada = now
            )
        }
    }
}

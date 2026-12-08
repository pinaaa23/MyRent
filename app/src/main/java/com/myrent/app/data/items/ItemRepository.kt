package com.myrent.app.data.items

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Repository pengelola koleksi "items" terisolasi per akun toko (toko/{uid}/items)
 * Mendukung Backward Compatibility data lama & struktur hargaDurasi, daftarUkuran, serta stok per ukuran
 */
class ItemRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val currentUid: String
        get() = auth.currentUser?.uid ?: ""

    private val isEmailVerified: Boolean
        get() = auth.currentUser?.isEmailVerified == true

    private fun getItemCollection(uid: String = currentUid) =
        firestore.collection("toko").document(uid.ifEmpty { "global" }).collection("items")

    /**
     * Mendapatkan semua daftar items milik akun terisolasi toko/{uid}/items secara realtime via Flow.
     * Mengkonversi data lama secara otomatis jika belum memiliki field baru.
     */
    fun getItemsFlow(): Flow<List<Item>> = callbackFlow {
        val uid = currentUid
        if (uid.isEmpty() || !isEmailVerified) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }

        val userItemsRef = getItemCollection(uid)

        val listener = userItemsRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snapshot?.documents?.map { doc ->
                val stok = (doc.getLong("stok") ?: 1L).toInt()
                val stokTersedia = (doc.getLong("stokTersedia") ?: stok.toLong()).toInt()

                @Suppress("UNCHECKED_CAST")
                val rawHargaDurasi = doc.get("hargaDurasi") as? Map<String, Map<String, Any>>
                val hargaDurasiMap = rawHargaDurasi?.mapValues { (_, v) ->
                    HargaDurasiItem(
                        saja = (v["saja"] as? Number)?.toLong() ?: 0L,
                        paket = (v["paket"] as? Number)?.toLong()
                    )
                } ?: emptyMap()

                @Suppress("UNCHECKED_CAST")
                val rawDaftarUkuran = doc.get("daftarUkuran") as? List<String>
                val ukuranOld = doc.getString("ukuran") ?: ""
                val daftarUkuranVal = rawDaftarUkuran ?: if (ukuranOld.isNotEmpty()) listOf(ukuranOld) else emptyList()

                val hasHitungStok = doc.contains("hitungStok")
                val hitungStokVal = if (hasHitungStok) (doc.getBoolean("hitungStok") ?: false) else true // Barang lama = true

                @Suppress("UNCHECKED_CAST")
                val rawStokUkuran = doc.get("stokUkuran") as? Map<String, Number>
                val stokUkuranMap = rawStokUkuran?.mapValues { it.value.toInt() }
                    ?: if (daftarUkuranVal.isNotEmpty()) daftarUkuranVal.associateWith { stok } else mapOf("-" to stok)

                @Suppress("UNCHECKED_CAST")
                val rawStokTersediaUkuran = doc.get("stokTersediaUkuran") as? Map<String, Number>
                val stokTersediaUkuranMap = rawStokTersediaUkuran?.mapValues { it.value.toInt() }
                    ?: if (daftarUkuranVal.isNotEmpty()) daftarUkuranVal.associateWith { stokTersedia } else mapOf("-" to stokTersedia)

                Item(
                    id = doc.id,
                    cabangId = doc.getString("cabangId") ?: "",
                    nama = doc.getString("nama") ?: "",
                    kategori = doc.getString("kategori") ?: "",
                    kode = doc.getString("kode") ?: "",
                    hargaSewa = doc.getLong("hargaSewa") ?: 0L,
                    hargaDurasi = hargaDurasiMap,
                    adaPaketCelana = doc.getBoolean("adaPaketCelana") ?: false,
                    ukuran = ukuranOld,
                    daftarUkuran = daftarUkuranVal,
                    hitungStok = hitungStokVal,
                    stok = stok,
                    stokTersedia = stokTersedia,
                    stokUkuran = stokUkuranMap,
                    stokTersediaUkuran = stokTersediaUkuranMap,
                    fotoBase64 = doc.getString("fotoBase64") ?: "",
                    status = doc.getString("status") ?: "tersedia",
                    catatan = doc.getString("catatan") ?: "",
                    dibuatPada = doc.getLong("dibuatPada") ?: 0L
                )
            }?.sortedByDescending { it.dibuatPada } ?: emptyList()

            trySend(list)
        }
        awaitClose { listener.remove() }
    }

    suspend fun tambahItem(item: Item): Result<Unit> = runCatching {
        val uid = currentUid
        require(uid.isNotEmpty() && isEmailVerified) { "Pengguna belum login atau email belum diverifikasi" }

        val hargaDurasiMap = item.hargaDurasi.mapValues { (_, v) ->
            val map = mutableMapOf<String, Any?>("saja" to v.saja)
            if (v.paket != null) map["paket"] = v.paket
            map
        }

        val computedStokTotal = if (item.hitungStok) {
            if (item.stokUkuran.isNotEmpty()) item.stokUkuran.values.sum() else item.stok
        } else 999999

        val computedStokTersedia = if (item.hitungStok) {
            if (item.stokTersediaUkuran.isNotEmpty()) item.stokTersediaUkuran.values.sum() else item.stokTersedia
        } else 999999

        val map = mapOf(
            "cabangId" to item.cabangId,
            "nama" to item.nama,
            "kategori" to item.kategori,
            "kode" to item.kode,
            "hargaSewa" to item.hargaSewa,
            "hargaDurasi" to hargaDurasiMap,
            "adaPaketCelana" to item.adaPaketCelana,
            "ukuran" to item.ukuran,
            "daftarUkuran" to item.daftarUkuran,
            "hitungStok" to item.hitungStok,
            "stok" to computedStokTotal,
            "stokTersedia" to computedStokTersedia,
            "stokUkuran" to item.stokUkuran,
            "stokTersediaUkuran" to item.stokTersediaUkuran,
            "fotoBase64" to item.fotoBase64,
            "status" to item.status,
            "catatan" to item.catatan,
            "dibuatPada" to item.dibuatPada
        )
        getItemCollection(uid).add(map).await()
    }

    /**
     * Memperbarui item katalog dengan harga per durasi, daftar ukuran, & stok
     */
    suspend fun updateItem(item: Item): Result<Unit> = runCatching {
        val uid = currentUid
        require(uid.isNotEmpty() && isEmailVerified) { "Pengguna belum login atau email belum diverifikasi" }

        val hargaDurasiMap = item.hargaDurasi.mapValues { (_, v) ->
            val map = mutableMapOf<String, Any?>("saja" to v.saja)
            if (v.paket != null) map["paket"] = v.paket
            map
        }

        val computedStokTotal = if (item.hitungStok) {
            if (item.stokUkuran.isNotEmpty()) item.stokUkuran.values.sum() else item.stok
        } else 999999

        val computedStokTersedia = if (item.hitungStok) {
            if (item.stokTersediaUkuran.isNotEmpty()) item.stokTersediaUkuran.values.sum() else item.stokTersedia
        } else 999999

        val statusBaru = if (item.hitungStok && computedStokTersedia == 0) "disewa" else item.status

        val map = mapOf(
            "nama" to item.nama,
            "kategori" to item.kategori,
            "kode" to item.kode,
            "hargaSewa" to item.hargaSewa,
            "hargaDurasi" to hargaDurasiMap,
            "adaPaketCelana" to item.adaPaketCelana,
            "ukuran" to item.ukuran,
            "daftarUkuran" to item.daftarUkuran,
            "hitungStok" to item.hitungStok,
            "stok" to computedStokTotal,
            "stokTersedia" to computedStokTersedia,
            "stokUkuran" to item.stokUkuran,
            "stokTersediaUkuran" to item.stokTersediaUkuran,
            "fotoBase64" to item.fotoBase64,
            "status" to statusBaru,
            "catatan" to item.catatan
        )
        getItemCollection(uid).document(item.id).update(map).await()
    }

    suspend fun hapusItem(id: String): Result<Unit> = runCatching {
        val uid = currentUid
        require(uid.isNotEmpty() && isEmailVerified) { "Pengguna belum login atau email belum diverifikasi" }

        getItemCollection(uid).document(id).delete().await()
    }
}

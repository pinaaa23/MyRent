package com.myrent.app.data.rentals

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import com.myrent.app.data.customer.CustomerRepository
import com.myrent.app.data.customer.normalizeNoWa
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Repository pengelola koleksi "rentals" terisolasi per akun toko (toko/{uid}/rentals)
 * Mendukung Status "dipesan" (booking), "berjalan", "selesai", "terlambat"
 */
class RentalRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val customerRepository: CustomerRepository = CustomerRepository()
) {
    private val currentUid: String
        get() = auth.currentUser?.uid ?: ""

    private val isEmailVerified: Boolean
        get() = auth.currentUser?.isEmailVerified == true

    private fun getRentalsCollection(uid: String = currentUid): CollectionReference {
        require(uid.isNotEmpty()) { "UID tidak boleh kosong." }
        return firestore.collection("toko").document(uid).collection("rentals")
    }

    private fun getItemsCollection(uid: String = currentUid): CollectionReference {
        require(uid.isNotEmpty()) { "UID tidak boleh kosong." }
        return firestore.collection("toko").document(uid).collection("items")
    }

    fun getRentalsFlow(): Flow<List<Rental>> = callbackFlow {
        val uid = currentUid
        if (uid.isEmpty() || !isEmailVerified) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }

        val userRentalsRef = getRentalsCollection(uid)

        val listener = userRentalsRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snapshot?.documents?.mapNotNull { doc ->
                try {
                    @Suppress("UNCHECKED_CAST")
                    val rawItems = doc.get("items") as? List<Map<String, Any>>
                    val itemsList = rawItems?.mapNotNull { iMap ->
                        RentalItem(
                            itemId = iMap["itemId"] as? String ?: "",
                            nama = iMap["nama"] as? String ?: "",
                            kode = iMap["kode"] as? String ?: "",
                            kategori = iMap["kategori"] as? String ?: "",
                            ukuran = iMap["ukuran"] as? String ?: "",
                            varian = iMap["varian"] as? String ?: "saja",
                            ukuranCelana = iMap["ukuranCelana"] as? String ?: "",
                            hargaSatuan = (iMap["hargaSatuan"] as? Number)?.toLong() ?: 0L,
                            jumlah = (iMap["jumlah"] as? Number)?.toInt() ?: 1,
                            fotoBase64 = iMap["fotoBase64"] as? String ?: ""
                        )
                    } ?: emptyList()

                    @Suppress("UNCHECKED_CAST")
                    val rawPayments = doc.get("payments") as? List<Map<String, Any>>
                    val paymentsList = rawPayments?.mapNotNull { pMap ->
                        val metRaw = pMap["metode"] as? String ?: ""
                        val metStr = metRaw.ifEmpty { "Tidak diketahui" }
                        PaymentRecord(
                            id = pMap["id"] as? String ?: "",
                            rentalId = pMap["rentalId"] as? String ?: doc.id,
                            jumlah = (pMap["jumlah"] as? Number)?.toLong() ?: 0L,
                            jenis = pMap["jenis"] as? String ?: "DP",
                            metode = metStr,
                            jenisMetode = pMap["jenisMetode"] as? String ?: mapJenisMetode(metRaw),
                            tanggal = (pMap["tanggal"] as? Number)?.toLong() ?: System.currentTimeMillis()
                        )
                    } ?: emptyList()

                    Rental(
                        id = doc.id,
                        cabangId = doc.getString("cabangId") ?: "",
                        itemId = doc.getString("itemId") ?: "",
                        namaBarang = doc.getString("namaBarang") ?: "",
                        customerId = doc.getString("customerId") ?: "",
                        namaPenyewa = doc.getString("namaPenyewa") ?: "",
                        noWa = doc.getString("noWa") ?: "",
                        medsosPenyewa = doc.getString("medsosPenyewa") ?: "",
                        durasi = (doc.getLong("durasi") ?: 1L).toInt(),
                        tanggalMulai = doc.getLong("tanggalMulai") ?: System.currentTimeMillis(),
                        tanggalKembali = doc.getLong("tanggalKembali") ?: System.currentTimeMillis(),
                        lamaHari = (doc.getLong("lamaHari") ?: 1L).toInt(),
                        jumlah = (doc.getLong("jumlah") ?: 1L).toInt(),
                        hargaTotal = doc.getLong("hargaTotal") ?: 0L,
                        dp = doc.getLong("dp") ?: 0L,
                        sisaBayar = doc.getLong("sisaBayar") ?: 0L,
                        statusPembayaran = doc.getString("statusPembayaran") ?: "lunas",
                        status = doc.getString("status") ?: "berjalan",
                        sudahFollowUpH1 = doc.getBoolean("sudahFollowUpH1") ?: false,
                        sudahFollowUpH = doc.getBoolean("sudahFollowUpH") ?: false,
                        dibuatOleh = doc.getString("dibuatOleh") ?: "",
                        dibuatPada = doc.getLong("dibuatPada") ?: System.currentTimeMillis(),
                        dikembalikanPada = doc.getLong("dikembalikanPada"),
                        catatan = doc.getString("catatan") ?: "",
                        invoiceId = doc.getString("invoiceId") ?: "",
                        metodePembayaran = doc.getString("metodePembayaran") ?: "",
                        pelunasanPada = doc.getLong("pelunasanPada"),
                        jumlahPelunasan = doc.getLong("jumlahPelunasan") ?: 0L,
                        items = itemsList,
                        payments = paymentsList
                    )
                } catch (e: Exception) {
                    null
                }
            }?.sortedByDescending { it.dibuatPada } ?: emptyList()

            trySend(list)
        }
        awaitClose { listener.remove() }
    }

    /**
     * Menyimpan transaksi sewa baru dan mengurangi stok per ukuran secara atomic (jika hitungStok = true)
     */
    suspend fun tambahSewa(rental: Rental, singleItemId: String = ""): Result<Rental> = runCatching {
        val uid = currentUid
        require(uid.isNotEmpty() && isEmailVerified) { "Pengguna belum login atau email belum diverifikasi" }

        val noWaNorm = normalizeNoWa(rental.noWa)
        val customerRes = customerRepository.upsertCustomer(
            nama = rental.namaPenyewa,
            noWaRaw = rental.noWa
        )
        val customerId = customerRes.getOrNull()?.id ?: noWaNorm

        val itemList = rental.getItemsList()
        require(itemList.isNotEmpty()) { "Daftar barang yang disewa tidak boleh kosong." }

        val itemsCollectionRef = getItemsCollection(uid)

        val initialPayments = mutableListOf<PaymentRecord>()
        if (rental.dp > 0L) {
            val met = rental.metodePembayaran.ifEmpty { "Tidak diketahui" }
            initialPayments.add(
                PaymentRecord(
                    id = "pay_dp_${System.currentTimeMillis()}",
                    rentalId = "",
                    jumlah = rental.dp,
                    jenis = "DP",
                    metode = met,
                    jenisMetode = mapJenisMetode(rental.metodePembayaran),
                    tanggal = rental.dibuatPada
                )
            )
        }

        val itemsMapList = itemList.map {
            mapOf(
                "itemId" to it.itemId,
                "nama" to it.nama,
                "kode" to it.kode,
                "kategori" to it.kategori,
                "ukuran" to it.ukuran,
                "varian" to it.varian,
                "ukuranCelana" to it.ukuranCelana,
                "hargaSatuan" to it.hargaSatuan,
                "jumlah" to it.jumlah,
                "fotoBase64" to it.fotoBase64
            )
        }

        val paymentsMapList = initialPayments.map {
            mapOf(
                "id" to it.id,
                "rentalId" to it.rentalId,
                "jumlah" to it.jumlah,
                "jenis" to it.jenis,
                "metode" to it.metode,
                "jenisMetode" to it.jenisMetode,
                "tanggal" to it.tanggal
            )
        }

        val primaryItem = itemList.first()
        val firstItemId = primaryItem.itemId.ifEmpty { singleItemId }

        val map = mapOf(
            "cabangId" to rental.cabangId,
            "itemId" to firstItemId,
            "namaBarang" to rental.getNamaDisplay(),
            "customerId" to customerId,
            "namaPenyewa" to rental.namaPenyewa.trim(),
            "noWa" to noWaNorm,
            "medsosPenyewa" to rental.medsosPenyewa.trim(),
            "durasi" to rental.durasi,
            "tanggalMulai" to rental.tanggalMulai,
            "tanggalKembali" to rental.tanggalKembali,
            "lamaHari" to rental.lamaHari,
            "jumlah" to rental.getTotalUnitCount(),
            "hargaTotal" to rental.hargaTotal,
            "dp" to rental.dp,
            "sisaBayar" to rental.sisaBayar,
            "statusPembayaran" to rental.statusPembayaran,
            "status" to rental.status,
            "sudahFollowUpH1" to false,
            "sudahFollowUpH" to false,
            "dibuatOleh" to rental.dibuatOleh,
            "dibuatPada" to rental.dibuatPada,
            "catatan" to rental.catatan,
            "invoiceId" to rental.invoiceId,
            "metodePembayaran" to rental.metodePembayaran,
            "pelunasanPada" to rental.pelunasanPada,
            "jumlahPelunasan" to rental.jumlahPelunasan,
            "items" to itemsMapList,
            "payments" to paymentsMapList
        )

        // Verifikasi & Pengurangan stok per ukuran secara atomic (HANYA untuk hitungStok = true)
        for (rItem in itemList) {
            if (rItem.itemId.isNotEmpty()) {
                val itemDocRef = itemsCollectionRef.document(rItem.itemId)
                val itemDoc = itemDocRef.get().await()
                if (itemDoc.exists()) {
                    val hitungStok = itemDoc.getBoolean("hitungStok") ?: true
                    if (hitungStok) {
                        val uKey = rItem.ukuran.trim().ifEmpty { "-" }
                        @Suppress("UNCHECKED_CAST")
                        val rawStokUkuran = itemDoc.get("stokTersediaUkuran") as? Map<String, Number>
                        val stokMap = rawStokUkuran?.mapValues { it.value.toInt() }?.toMutableMap() ?: mutableMapOf("-" to 1)

                        val currentQty = stokMap[uKey] ?: stokMap["-"] ?: 1
                        if (currentQty < rItem.jumlah) {
                            error("Stok barang \"${rItem.nama}\" ukuran $uKey tidak mencukupi (tersisa $currentQty, dibutuhkan ${rItem.jumlah}).")
                        }

                        val newQty = (currentQty - rItem.jumlah).coerceAtLeast(0)
                        stokMap[uKey] = newQty

                        val newTotalTersedia = stokMap.values.sum()
                        val statusBaru = if (newTotalTersedia == 0) "disewa" else "tersedia"

                        itemDocRef.update(
                            mapOf(
                                "stokTersedia" to newTotalTersedia,
                                "stokTersediaUkuran" to stokMap,
                                "status" to statusBaru
                            )
                        ).await()
                    }
                }
            }
        }

        val docRef = getRentalsCollection(uid).add(map).await()

        rental.copy(
            id = docRef.id,
            customerId = customerId,
            noWa = noWaNorm,
            itemId = firstItemId,
            namaBarang = rental.getNamaDisplay(),
            payments = initialPayments.map { it.copy(rentalId = docRef.id) }
        )
    }

    /**
     * Memulai sewa: Mengubah status dari "dipesan" (booking) menjadi "berjalan"
     */
    suspend fun mulaiSewa(rental: Rental): Result<Unit> = runCatching {
        val uid = currentUid
        require(uid.isNotEmpty() && isEmailVerified) { "Pengguna belum login atau email belum diverifikasi" }

        getRentalsCollection(uid).document(rental.id).update(
            mapOf("status" to "berjalan")
        ).await()
    }

    suspend fun updateSewa(rental: Rental): Result<Unit> = runCatching {
        val uid = currentUid
        require(uid.isNotEmpty() && isEmailVerified) { "Pengguna belum login atau email belum diverifikasi" }

        val noWaNorm = normalizeNoWa(rental.noWa)
        if (rental.namaPenyewa.isNotEmpty()) {
            customerRepository.upsertCustomer(rental.namaPenyewa, rental.noWa)
        }

        val currentPayments = rental.getAllPaymentRecords().toMutableList()
        val dpIndex = currentPayments.indexOfFirst { it.jenis == "DP" }
        if (dpIndex >= 0) {
            if (rental.dp > 0L) {
                currentPayments[dpIndex] = currentPayments[dpIndex].copy(jumlah = rental.dp)
            } else {
                currentPayments.removeAt(dpIndex)
            }
        } else if (rental.dp > 0L) {
            currentPayments.add(
                0,
                PaymentRecord(
                    id = "pay_dp_${System.currentTimeMillis()}",
                    rentalId = rental.id,
                    jumlah = rental.dp,
                    jenis = "DP",
                    metode = rental.metodePembayaran.ifEmpty { "Tidak diketahui" },
                    jenisMetode = mapJenisMetode(rental.metodePembayaran),
                    tanggal = rental.dibuatPada
                )
            )
        }

        val itemList = rental.getItemsList()
        val itemsMapList = itemList.map {
            mapOf(
                "itemId" to it.itemId,
                "nama" to it.nama,
                "kode" to it.kode,
                "kategori" to it.kategori,
                "ukuran" to it.ukuran,
                "varian" to it.varian,
                "ukuranCelana" to it.ukuranCelana,
                "hargaSatuan" to it.hargaSatuan,
                "jumlah" to it.jumlah,
                "fotoBase64" to it.fotoBase64
            )
        }

        val paymentsMapList = currentPayments.map {
            mapOf(
                "id" to it.id,
                "rentalId" to rental.id,
                "jumlah" to it.jumlah,
                "jenis" to it.jenis,
                "metode" to it.metode,
                "jenisMetode" to it.jenisMetode,
                "tanggal" to it.tanggal
            )
        }

        val map = mapOf(
            "namaPenyewa" to rental.namaPenyewa.trim(),
            "noWa" to noWaNorm,
            "medsosPenyewa" to rental.medsosPenyewa.trim(),
            "durasi" to rental.durasi,
            "tanggalMulai" to rental.tanggalMulai,
            "tanggalKembali" to rental.tanggalKembali,
            "lamaHari" to rental.lamaHari,
            "jumlah" to rental.getTotalUnitCount(),
            "hargaTotal" to rental.hargaTotal,
            "dp" to rental.dp,
            "sisaBayar" to rental.sisaBayar,
            "statusPembayaran" to rental.statusPembayaran,
            "status" to rental.status,
            "catatan" to rental.catatan,
            "invoiceId" to rental.invoiceId,
            "metodePembayaran" to rental.metodePembayaran,
            "pelunasanPada" to rental.pelunasanPada,
            "jumlahPelunasan" to rental.jumlahPelunasan,
            "items" to itemsMapList,
            "payments" to paymentsMapList
        )
        getRentalsCollection(uid).document(rental.id).update(map).await()
    }

    /**
     * Tandai sewa dikembalikan: Mengembalikan stok SEMUA barang per ukuran yang ada di dalam transaksi ini
     */
    suspend fun tandaiDikembalikan(rental: Rental): Result<Unit> = runCatching {
        val uid = currentUid
        require(uid.isNotEmpty() && isEmailVerified) { "Pengguna belum login atau email belum diverifikasi" }

        val now = System.currentTimeMillis()
        getRentalsCollection(uid).document(rental.id).update(
            mapOf(
                "status" to "selesai",
                "dikembalikanPada" to now
            )
        ).await()

        val itemsCollectionRef = getItemsCollection(uid)
        for (rItem in rental.getItemsList()) {
            if (rItem.itemId.isNotEmpty()) {
                val itemDocRef = itemsCollectionRef.document(rItem.itemId)
                val itemDoc = itemDocRef.get().await()
                if (itemDoc.exists()) {
                    val hitungStok = itemDoc.getBoolean("hitungStok") ?: true
                    if (hitungStok) {
                        val uKey = rItem.ukuran.trim().ifEmpty { "-" }
                        @Suppress("UNCHECKED_CAST")
                        val rawStokTersedia = itemDoc.get("stokTersediaUkuran") as? Map<String, Number>
                        val stokTersediaMap = rawStokTersedia?.mapValues { it.value.toInt() }?.toMutableMap() ?: mutableMapOf("-" to 1)

                        @Suppress("UNCHECKED_CAST")
                        val rawStokTotal = itemDoc.get("stokUkuran") as? Map<String, Number>
                        val stokTotalMap = rawStokTotal?.mapValues { it.value.toInt() } ?: mapOf("-" to 1)

                        val maxCap = stokTotalMap[uKey] ?: stokTotalMap["-"] ?: 9999
                        val currentQty = stokTersediaMap[uKey] ?: 0
                        val newQty = (currentQty + rItem.jumlah).coerceAtMost(maxCap)
                        stokTersediaMap[uKey] = newQty

                        val newTotalTersedia = stokTersediaMap.values.sum()

                        itemDocRef.update(
                            mapOf(
                                "stokTersedia" to newTotalTersedia,
                                "stokTersediaUkuran" to stokTersediaMap,
                                "status" to "tersedia"
                            )
                        ).await()
                    }
                }
            }
        }
    }

    suspend fun hapusSewa(rental: Rental): Result<Unit> = runCatching {
        val uid = currentUid
        require(uid.isNotEmpty() && isEmailVerified) { "Pengguna belum login atau email belum diverifikasi" }

        getRentalsCollection(uid).document(rental.id).delete().await()

        if (rental.status == "berjalan" || rental.status == "dipesan") {
            val itemsCollectionRef = getItemsCollection(uid)
            for (rItem in rental.getItemsList()) {
                if (rItem.itemId.isNotEmpty()) {
                    val itemDocRef = itemsCollectionRef.document(rItem.itemId)
                    val itemDoc = itemDocRef.get().await()
                    if (itemDoc.exists()) {
                        val hitungStok = itemDoc.getBoolean("hitungStok") ?: true
                        if (hitungStok) {
                            val uKey = rItem.ukuran.trim().ifEmpty { "-" }
                            @Suppress("UNCHECKED_CAST")
                            val rawStokTersedia = itemDoc.get("stokTersediaUkuran") as? Map<String, Number>
                            val stokTersediaMap = rawStokTersedia?.mapValues { it.value.toInt() }?.toMutableMap() ?: mutableMapOf("-" to 1)

                            @Suppress("UNCHECKED_CAST")
                            val rawStokTotal = itemDoc.get("stokUkuran") as? Map<String, Number>
                            val stokTotalMap = rawStokTotal?.mapValues { it.value.toInt() } ?: mapOf("-" to 1)

                            val maxCap = stokTotalMap[uKey] ?: stokTotalMap["-"] ?: 9999
                            val currentQty = stokTersediaMap[uKey] ?: 0
                            val newQty = (currentQty + rItem.jumlah).coerceAtMost(maxCap)
                            stokTersediaMap[uKey] = newQty

                            val newTotalTersedia = stokTersediaMap.values.sum()

                            itemDocRef.update(
                                mapOf(
                                    "stokTersedia" to newTotalTersedia,
                                    "stokTersediaUkuran" to stokTersediaMap,
                                    "status" to "tersedia"
                                )
                            ).await()
                        }
                    }
                }
            }
        }
    }
}

package com.myrent.app.data.rentals

/**
 * Model data Rincian Barang yang Disewa di dalam Satu Transaksi (Multi-Item Rental)
 */
data class RentalItem(
    val itemId: String = "",
    val nama: String = "",
    val kode: String = "",
    val kategori: String = "",
    val ukuran: String = "",
    val varian: String = "saja",      // "saja" ("Jas saja" / unit biasa) atau "paket" ("Jas + Celana")
    val ukuranCelana: String = "",   // Ukuran celana jika varian "paket"
    val hargaSatuan: Long = 0L,
    val jumlah: Int = 1,
    val fotoBase64: String = ""
) {
    /**
     * Teks rincian baris barang untuk Nota & WA:
     * "{nama} [{kode}] - {ukuran} - {Jas + Celana (celana {ukuranCelana})} x{jumlah}"
     * Label varian Jas + Celana hanya muncul untuk paket. Barang lain seperti sepatu/kemeja tidak menampilkan "Jas saja".
     */
    fun getFormattedItemLine(): String {
        val sb = StringBuilder(nama)

        if (kode.trim().isNotEmpty()) {
            sb.append(" [${kode.trim()}]")
        }

        if (ukuran.trim().isNotEmpty()) {
            sb.append(" - ${ukuran.trim()}")
        }

        if (varian == "paket") {
            val celanaStr = if (ukuranCelana.trim().isNotEmpty()) " (celana ${ukuranCelana.trim()})" else ""
            sb.append(" - Jas + Celana$celanaStr")
        }

        sb.append(" x$jumlah")
        return sb.toString()
    }
}

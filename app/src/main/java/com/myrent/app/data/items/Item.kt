package com.myrent.app.data.items

import com.myrent.app.ui.screens.formatRupiah
import java.util.Locale

/**
 * Model data Harga per Durasi Sewa
 * Durasi "1": Ambil & Kembali hari yang sama (pagi - malam)
 * Durasi "2": Ambil H-1, kembali hari H
 * Durasi "3": Ambil H-1, kembali H+1
 */
data class HargaDurasiItem(
    val saja: Long = 0L,        // Harga "Jas Saja" / "Unit Biasa"
    val paket: Long? = null     // Harga "Jas + Celana" (Opsional / Boleh null)
)

/**
 * Model data untuk Barang Sewa ("items") dengan Paket Harga per Durasi, Kode, Ukuran, & Stok Opsional
 */
data class Item(
    val id: String = "",
    val cabangId: String = "",
    val nama: String = "",
    val kategori: String = "",
    val kode: String = "",                                // Kode barang opsional, cth "JAS-01" atau auto JS-001
    val hargaSewa: Long = 0L,                             // Fallback harga lama
    val hargaDurasi: Map<String, HargaDurasiItem> = emptyMap(), // Map durasi "1", "2", "3" -> HargaDurasiItem
    val adaPaketCelana: Boolean = false,                  // True jika punya varian harga "Jas + Celana"
    val ukuran: String = "",                              // Fallback ukuran lama
    val daftarUkuran: List<String> = emptyList(),        // List ukuran cth ["S", "M", "L"] atau ["39", "40"]
    val hitungStok: Boolean = false,                       // Default barang baru = false (stok tidak dihitung / selalu tersedia)
    val stok: Int = 1,                                    // Total stok barang (sum dari stokUkuran)
    val stokTersedia: Int = 1,                            // Stok tersedia (sum dari stokTersediaUkuran)
    val stokUkuran: Map<String, Int> = emptyMap(),         // Map ukuran -> total stok
    val stokTersediaUkuran: Map<String, Int> = emptyMap(), // Map ukuran -> stok tersedia
    val fotoBase64: String = "",
    val status: String = "tersedia",                      // "tersedia", "disewa", "perbaikan"
    val catatan: String = "",
    val dibuatPada: Long = System.currentTimeMillis()
) {
    /**
     * Mendapatkan harga mulai / terendah dari Durasi 1 untuk tampilan Kartu Katalog
     * Contoh: "Mulai Rp40.000"
     */
    fun getHargaStartDisplay(): String {
        if (hargaDurasi.isNotEmpty()) {
            val d1 = hargaDurasi["1"]
            if (d1 != null && d1.saja > 0L) {
                return "Mulai ${formatRupiah(d1.saja)}"
            }
            val minPrice = hargaDurasi.values.mapNotNull {
                val prices = mutableListOf<Long>()
                if (it.saja > 0L) prices.add(it.saja)
                if (it.paket != null && it.paket > 0L) prices.add(it.paket)
                prices.minOrNull()
            }.minOrNull()
            if (minPrice != null && minPrice > 0L) {
                return "Mulai ${formatRupiah(minPrice)}"
            }
        }
        if (hargaSewa > 0L) {
            return formatRupiah(hargaSewa)
        }
        return "Harga durasi belum diatur"
    }

    /**
     * Menghitung total stok dari map stokUkuran
     */
    fun getComputedStokTotal(): Int {
        if (!hitungStok) return 999999
        if (stokUkuran.isNotEmpty()) return stokUkuran.values.sum()
        return stok
    }

    /**
     * Menghitung total stok tersedia dari map stokTersediaUkuran
     */
    fun getComputedStokTersedia(): Int {
        if (!hitungStok) return 999999
        if (stokTersediaUkuran.isNotEmpty()) return stokTersediaUkuran.values.sum()
        return stokTersedia
    }

    /**
     * Memeriksa apakah barang tersedia untuk disewa
     */
    fun isAvailable(): Boolean {
        if (status == "perbaikan") return false
        if (!hitungStok) return true
        return getComputedStokTersedia() > 0
    }

    companion object {
        /**
         * Menghasilkan kode barang otomatis berdasarkan awalan kategori jika kode dikosongkan.
         * Contoh: Jas -> JS-001, Sepatu -> SPT-001, Kemeja -> KMJ-001, Celana -> CLN-001
         */
        fun generateAutoCode(kategori: String, existingCodes: List<String>): String {
            val cleanKat = kategori.trim().uppercase()
            val prefix = when {
                cleanKat.contains("JAS") -> "JS"
                cleanKat.contains("SEPATU") -> "SPT"
                cleanKat.contains("KEMEJA") -> "KMJ"
                cleanKat.contains("CELANA") -> "CLN"
                cleanKat.contains("VEST") -> "VST"
                cleanKat.contains("TOPI") -> "TPI"
                cleanKat.contains("DASI") -> "DSI"
                cleanKat.contains("GAUN") -> "GN"
                cleanKat.contains("KAMERA") -> "CAM"
                else -> {
                    val words = cleanKat.split(" ").filter { it.isNotBlank() }
                    if (words.size >= 2) {
                        "${words[0].take(1)}${words[1].take(2)}"
                    } else {
                        cleanKat.take(3).ifEmpty { "BRG" }
                    }
                }
            }

            var nextNum = 1
            val regex = Regex("^${prefix}-(\\d+)$")
            existingCodes.forEach { code ->
                val match = regex.find(code.uppercase())
                if (match != null) {
                    val num = match.groupValues[1].toIntOrNull() ?: 0
                    if (num >= nextNum) {
                        nextNum = num + 1
                    }
                }
            }

            val numStr = String.format(Locale.US, "%03d", nextNum)
            return "$prefix-$numStr"
        }
    }
}

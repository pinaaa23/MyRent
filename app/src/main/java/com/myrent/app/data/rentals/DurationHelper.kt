package com.myrent.app.data.rentals

import com.myrent.app.data.items.Item
import java.util.Calendar
import java.util.TimeZone

/**
 * Helper Fungsi Murni untuk Perhitungan Harga & Tanggal berdasarkan Durasi Sewa (Durasi 1 s/d 6)
 * Menggunakan Waktu Indonesia Barat (Asia/Jakarta)
 */
object DurationHelper {

    val JAKARTA_TIME_ZONE: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")

    /**
     * Mendapatkan timestamp hari ini (pukul 00:00:00.000 WIB)
     */
    fun getTodayMsAsiaJakarta(): Long {
        val cal = Calendar.getInstance(JAKARTA_TIME_ZONE).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    /**
     * Menghitung tanggal kembali dari tanggal ambil dan durasi (1 s/d 6)
     * Durasi 1: Tanggal Kembali = Tanggal Mulai (+0 hari)
     * Durasi 2: Tanggal Kembali = Tanggal Mulai + 1 hari
     * Durasi 3: Tanggal Kembali = Tanggal Mulai + 2 hari
     * Durasi 4: Tanggal Kembali = Tanggal Mulai + 3 hari
     * Durasi 5: Tanggal Kembali = Tanggal Mulai + 4 hari
     * Durasi 6: Tanggal Kembali = Tanggal Mulai + 5 hari
     */
    fun tanggalKembaliDariDurasi(tanggalAmbil: Long, durasi: Int): Long {
        val cal = Calendar.getInstance(JAKARTA_TIME_ZONE).apply {
            timeInMillis = tanggalAmbil
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val addDays = (durasi - 1).coerceAtLeast(0)

        if (addDays > 0) {
            cal.add(Calendar.DAY_OF_MONTH, addDays)
        }

        return cal.timeInMillis
    }

    /**
     * Menghitung harga barang untuk durasi (1 s/d 6) dan varian ("saja" atau "paket")
     * Rumus Otomatis Durasi Lanjutan:
     * - Durasi 4 = (Harga Durasi 3) + (Harga Durasi 1)
     * - Durasi 5 = (Harga Durasi 3) + (Harga Durasi 2)
     * - Durasi 6 = (Harga Durasi 3) + (Harga Durasi 3)
     */
    fun hargaUntukDurasi(item: Item, durasi: Int, varian: String = "saja"): Long {
        when (durasi) {
            1, 2, 3 -> {
                val key = durasi.toString()
                val hDurasi = item.hargaDurasi[key]

                if (hDurasi != null) {
                    if (varian == "paket" && hDurasi.paket != null && hDurasi.paket > 0L) {
                        return hDurasi.paket
                    }
                    if (hDurasi.saja > 0L) {
                        return hDurasi.saja
                    }
                }

                // Fallback untuk barang lama (tanpa hargaDurasi sama sekali)
                if (item.hargaDurasi.isEmpty() && item.hargaSewa > 0L) {
                    return item.hargaSewa * durasi.toLong()
                }

                return 0L
            }
            4 -> {
                val p3 = hargaUntukDurasi(item, 3, varian)
                val p1 = hargaUntukDurasi(item, 1, varian)
                if (p3 > 0L && p1 > 0L) return p3 + p1
                return 0L
            }
            5 -> {
                val p3 = hargaUntukDurasi(item, 3, varian)
                val p2 = hargaUntukDurasi(item, 2, varian)
                if (p3 > 0L && p2 > 0L) return p3 + p2
                return 0L
            }
            6 -> {
                val p3 = hargaUntukDurasi(item, 3, varian)
                if (p3 > 0L) return p3 + p3
                return 0L
            }
            else -> {
                if (item.hargaSewa > 0L) return item.hargaSewa * durasi.toLong()
                return 0L
            }
        }
    }

    /**
     * Teks deskripsi keterangan untuk tiap durasi
     */
    fun getDeskripsiDurasi(durasi: Int, jamBatas: String = "19.00"): String {
        val jamStr = jamBatas.ifEmpty { "19.00" }
        return when (durasi) {
            1 -> "Durasi 1: Ambil & kembali di hari yang sama (pagi - malam), maks jam $jamStr WIB"
            2 -> "Durasi 2: Ambil H-1, kembali hari H, maksimal jam $jamStr WIB"
            3 -> "Durasi 3: Ambil H-1, kembali H+1, maksimal jam $jamStr WIB"
            4 -> "Durasi 4: Ambil H-1, kembali H+2, maks jam $jamStr WIB (Harga = Durasi 3 + Durasi 1)"
            5 -> "Durasi 5: Ambil H-1, kembali H+3, maks jam $jamStr WIB (Harga = Durasi 3 + Durasi 2)"
            6 -> "Durasi 6: Ambil H-1, kembali H+4, maks jam $jamStr WIB (Harga = Durasi 3 + Durasi 3)"
            else -> "Durasi $durasi: Pengembalian maksimal jam $jamStr WIB"
        }
    }
}

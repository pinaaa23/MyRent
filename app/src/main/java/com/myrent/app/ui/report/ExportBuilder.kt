package com.myrent.app.ui.report

import com.myrent.app.data.customer.normalizeNoWa
import com.myrent.app.data.rentals.Rental
import com.myrent.app.ui.screens.formatDate
import com.myrent.app.ui.screens.formatRupiah

/**
 * Data Transformer & Builder Laporan Excel (.xlsx) Murni 1 Sheet Tunggal
 * Mengikuti Struktur Format Referensi Klien (Nama, Kode Barang, item sewa, no Hp, tgl Ambil, tgl kembali, Ket, identitas, income, Terbayar, belum terbayar, Metode)
 */
object ExportBuilder {

    /**
     * Membangun file XLSX Laporan Murni 1 Sheet Tunggal yang Identik dengan Google Spreadsheet
     */
    fun buildLaporanPeriodeIniXlsx(
        namaToko: String,
        periodRangeText: String,
        exportDateStr: String,
        omzetKotor: Long,
        totalTransaksi: Int,
        sudahDiterima: Long,
        sudahDiterimaTunai: Long,
        sudahDiterimaNonTunai: Long,
        belumDibayar: Long,
        rentals: List<Rental>
    ): ByteArray {
        val writer = XlsxWriter()

        val sRows = mutableListOf<List<String>>()

        // Baris 1: Catatan Pengembalian Singkat / Kop Laporan
        sRows.add(listOf("LAPORAN SEWA MYRENT", "", "", "", "", "halo kak..., untuk *Pengembalian jas maksimal pukul 19.30 ya* Karena kami tutup jam *20.00*"))
        
        // Baris 2: Judul Toko & Periode
        val tokoTitle = "${namaToko.ifEmpty { "Jass Armeck" }} $periodRangeText"
        sRows.add(listOf(tokoTitle, "", "", "", "", ""))

        // Baris 3: Header Tabel Kuning Emas 12 Kolom Resmi
        sRows.add(
            listOf(
                "Nama", "Kode Barang", "item sewa", "no Hp", "tgl Ambil", "tgl kembali",
                "Ket", "identitas", "income", "Terbayar", "belum terbayar", "Metode"
            )
        )

        // Baris 4+: Data Transaksi Sewa
        rentals.forEach { r ->
            val penyewa = r.namaPenyewa
            val kodeBarang = r.getItemsList().mapNotNull { it.kode.ifEmpty { null } }.distinct().joinToString(", ").ifEmpty { "-" }
            val itemSewaSummary = r.getItemsList().joinToString(", ") { item ->
                val kodeStr = if (item.kode.isNotEmpty()) " [${item.kode}]" else ""
                val ukStr = if (item.ukuran.isNotEmpty()) " (${item.ukuran})" else ""
                val varStr = if (item.varian == "paket") " Jas+Celana" else ""
                "${item.nama}$kodeStr$ukStr$varStr x${item.jumlah}"
            }
            val noHp = if (r.noWa.startsWith("'")) r.noWa else "'${r.noWa}"
            val tglAmbil = formatDate(r.tanggalMulai)
            val tglKembali = formatDate(r.tanggalKembali)
            val ketStatus = when (r.status) {
                "dipesan" -> "DIPESAN"
                "selesai" -> "KEMBALI"
                else -> "BERJALAN"
            }
            val identitas = r.catatan.ifEmpty { "-" }
            val income = formatRupiah(r.hargaTotal)
            val totalTerbayar = r.dp + r.jumlahPelunasan
            val terbayar = formatRupiah(totalTerbayar)
            val belumTerbayar = formatRupiah(r.sisaBayar)
            val metodeStr = if (totalTerbayar == 0L) "-" else r.metodePembayaran.ifEmpty { "Tunai" }

            sRows.add(
                listOf(
                    penyewa, kodeBarang, itemSewaSummary, noHp, tglAmbil, tglKembali,
                    ketStatus, identitas, income, terbayar, belumTerbayar, metodeStr
                )
            )
        }

        writer.addSheet("Laporan", sRows, enableFreezeHeader = true, autoFilterRef = "A3:L3")

        return writer.buildXlsxBytes()
    }

    /**
     * Membangun file XLSX Arsip Riwayat Semua Sewa (Murni 1 Sheet Tunggal "Arsip Riwayat")
     */
    fun buildArsipRiwayatXlsx(
        rentalsAllTime: List<Rental>
    ): ByteArray {
        val writer = XlsxWriter()
        val sortedRentals = rentalsAllTime.sortedByDescending { it.tanggalMulai }

        val s1Rows = mutableListOf<List<String>>()
        s1Rows.add(listOf("ARSIP RIWAYAT TRANSAKSI", "", "", "", "", ""))
        s1Rows.add(listOf("Jass Armeck Arsip Riwayat", "", "", "", "", ""))
        s1Rows.add(
            listOf(
                "Nama", "Kode Barang", "item sewa", "no Hp", "tgl Ambil", "tgl kembali",
                "Ket", "identitas", "income", "Terbayar", "belum terbayar", "Metode"
            )
        )

        sortedRentals.forEach { r ->
            val penyewa = r.namaPenyewa
            val kodeBarang = r.getItemsList().mapNotNull { it.kode.ifEmpty { null } }.distinct().joinToString(", ").ifEmpty { "-" }
            val itemSewaSummary = r.getItemsList().joinToString(", ") { item ->
                val kodeStr = if (item.kode.isNotEmpty()) " [${item.kode}]" else ""
                val ukStr = if (item.ukuran.isNotEmpty()) " (${item.ukuran})" else ""
                val varStr = if (item.varian == "paket") " Jas+Celana" else ""
                "${item.nama}$kodeStr$ukStr$varStr x${item.jumlah}"
            }
            val noHp = if (r.noWa.startsWith("'")) r.noWa else "'${r.noWa}"
            val tglAmbil = formatDate(r.tanggalMulai)
            val tglKembali = formatDate(r.tanggalKembali)
            val ketStatus = when (r.status) {
                "dipesan" -> "DIPESAN"
                "selesai" -> "KEMBALI"
                else -> "BERJALAN"
            }
            val identitas = r.catatan.ifEmpty { "-" }
            val income = formatRupiah(r.hargaTotal)
            val totalTerbayar = r.dp + r.jumlahPelunasan
            val terbayar = formatRupiah(totalTerbayar)
            val belumTerbayar = formatRupiah(r.sisaBayar)
            val metodeStr = if (totalTerbayar == 0L) "-" else r.metodePembayaran.ifEmpty { "Tunai" }

            s1Rows.add(
                listOf(
                    penyewa, kodeBarang, itemSewaSummary, noHp, tglAmbil, tglKembali,
                    ketStatus, identitas, income, terbayar, belumTerbayar, metodeStr
                )
            )
        }

        writer.addSheet("Arsip Riwayat", s1Rows, enableFreezeHeader = true, autoFilterRef = "A3:L3")

        return writer.buildXlsxBytes()
    }
}

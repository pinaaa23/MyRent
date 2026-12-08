package com.myrent.app.data.settings

import com.myrent.app.ui.screens.formatRupiah

/**
 * Model data konfigurasi kustom nota & template pesan WA toko
 * Disimpan di Firestore "toko/{uid}/settings/config"
 */
data class StoreConfigDoc(
    val notaHeader: String = "",
    val notaFooter: String = "",
    val templatePesanNota: String = "",
    val templatePesanH1: String = "",
    val templatePesanH: String = "",
    val templatePesanTelat: String = ""
)

/**
 * Helper untuk penggantian variabel template pesan WhatsApp & Nota
 */
object TemplateReplacer {

    val KNOWN_PLACEHOLDERS = setOf(
        "nama_penyewa", "nama",
        "barang",
        "tanggal_sewa",
        "tanggal_kembali", "tanggal",
        "hari_telat", "telat",
        "nama_toko", "toko",
        "telp_toko", "telp",
        "alamat_toko", "alamat",
        "jam_batas", "jam_maksimal", "jamBatas",
        "total", "dp", "pelunasan", "sisa", "invoice", "nota", "catatan"
    )

    fun replaceVariables(
        template: String,
        nama: String = "",
        barang: String = "",
        tanggal: String = "",
        total: String = "",
        dp: String = "",
        sisa: String = "",
        invoice: String = "",
        toko: String = "",
        catatan: String = "-",
        telat: String = "0",
        tanggalSewa: String = "",
        telpToko: String = "",
        alamatToko: String = "",
        jamBatas: String = "19.00",
        jumlahPelunasan: Long = 0L,
        pelunasanMetode: String = "",
        pelunasanTanggalStr: String = ""
    ): String {
        if (template.isEmpty()) return ""

        val namaVal = nama
        val tglKembaliVal = tanggal
        val tglSewaVal = tanggalSewa.ifEmpty { tglKembaliVal }
        val jamVal = jamBatas.ifEmpty { "19.00" }

        val pelunasanLine = if (jumlahPelunasan > 0L) {
            val met = pelunasanMetode.ifEmpty { "Tidak diketahui" }.lowercase()
            val tglStr = if (pelunasanTanggalStr.isNotEmpty()) " ($pelunasanTanggalStr)" else ""
            "Pelunasan ($met)$tglStr: ${formatRupiah(jumlahPelunasan)}"
        } else ""

        var processedTemplate = template
        if (!processedTemplate.contains("{jam_batas}") && !processedTemplate.contains("{jamBatas}") && !processedTemplate.contains("{jam_maksimal}")) {
            if (processedTemplate.contains("dijadwalkan dikembalikan", ignoreCase = true) || processedTemplate.contains("jadwal pengembalian", ignoreCase = true)) {
                if (processedTemplate.contains("Terima kasih", ignoreCase = true)) {
                    val idx = processedTemplate.indexOf("Terima kasih", ignoreCase = true)
                    val prefix = processedTemplate.substring(0, idx).trimEnd()
                    val suffix = processedTemplate.substring(idx)
                    val periodCheck = if (prefix.endsWith(".")) "" else "."
                    processedTemplate = "$prefix$periodCheck Maksimal pengembalian pada pukul {jam_batas} WIB.\n\n$suffix"
                } else {
                    processedTemplate = "$processedTemplate Maksimal pengembalian pada pukul {jam_batas} WIB."
                }
            }
        }

        var result = processedTemplate
            .replace("{nama_penyewa}", namaVal)
            .replace("{nama}", namaVal)
            .replace("{barang}", barang)
            .replace("{tanggal_sewa}", tglSewaVal)
            .replace("{tanggal_kembali}", tglKembaliVal)
            .replace("{tanggal}", tglKembaliVal)
            .replace("{hari_telat}", telat)
            .replace("{telat}", telat)
            .replace("{nama_toko}", toko)
            .replace("{toko}", toko)
            .replace("{telp_toko}", telpToko)
            .replace("{telp}", telpToko)
            .replace("{alamat_toko}", alamatToko)
            .replace("{alamat}", alamatToko)
            .replace("{jam_batas}", jamVal)
            .replace("{jam_maksimal}", jamVal)
            .replace("{jamBatas}", jamVal)
            .replace("{total}", total)
            .replace("{dp}", dp)
            .replace("{pelunasan}", pelunasanLine)
            .replace("{sisa}", sisa)
            .replace("{invoice}", invoice)
            .replace("{nota}", invoice)
            .replace("{catatan}", catatan.ifEmpty { "-" })

        if (pelunasanLine.isEmpty()) {
            result = result.replace("• Pelunasan   : {pelunasan}\n", "")
                .replace("Pelunasan   : {pelunasan}\n", "")
                .replace("• {pelunasan}\n", "")
                .replace("{pelunasan}\n", "")
        }

        if (telpToko.isBlank()) {
            result = result.replace("Telp/WA: \n", "").replace("Telp/WA: ", "").replace("WA: ", "")
        }
        if (alamatToko.isBlank()) {
            result = result.replace("\n\n", "\n")
        }

        return result
    }

    /**
     * Memeriksa variabel yang tidak dikenal di dalam template
     */
    fun findUnknownVariables(template: String): List<String> {
        val regex = Regex("\\{([a-zA-Z0-9_]+)\\}")
        val matches = regex.findAll(template)
        return matches.map { it.groupValues[1] }
            .filter { it !in KNOWN_PLACEHOLDERS }
            .distinct()
            .toList()
    }
}

/**
 * Teks Bawaan (Default Fallback) untuk Template Pesan WhatsApp & Nota
 */
object DefaultStoreConfig {
    const val NOTA_JUDUL_DEFAULT = "NOTA"
    const val NOTA_HEADER_DEFAULT = ""
    const val NOTA_FOOTER_DEFAULT = "* Mohon tunjukkan nota ini saat pengembalian barang. Maksimal pengembalian pukul {jam_batas} WIB.\nTerima kasih telah menyewa di {nama_toko}."

    val TEMPLATE_NOTA_DEFAULT = """
*NOTA TRANSAKSI SEWA - {nama_toko}*
------------------------------------
*No. Nota*    : {invoice}
*Waktu*       : {tanggal_sewa}
*Pelanggan*   : {nama_penyewa} ({telp_toko})

*RINCIAN SEWA*:
• Barang      : {barang}
• Periode     : {tanggal_kembali}
• Total Biaya : {total}
• Uang Muka   : {dp}
• {pelunasan}
• Sisa Bayar  : {sisa}
• Jaminan/Note: {catatan}

------------------------------------
*Catatan*: Mohon tunjukkan nota / pesan ini saat melakukan pengembalian barang. Maksimal pengembalian pukul {jam_batas} WIB.

Terima kasih telah menyewa di {nama_toko}!
    """.trimIndent()

    val TEMPLATE_H1_DEFAULT = "Halo {nama_penyewa}, kami dari toko {nama_toko} mengingatkan bahwa {barang} dijadwalkan dikembalikan besok, {tanggal_kembali}. Maksimal pengembalian pada pukul {jam_batas} WIB. Terima kasih."

    val TEMPLATE_H_DEFAULT = "Halo {nama_penyewa}, hari ini jadwal pengembalian {barang}. Maksimal pengembalian pada pukul {jam_batas} WIB. Mohon dikembalikan hari ini ya. Terima kasih."

    val TEMPLATE_TELAT_DEFAULT = "Halo {nama_penyewa}, kami dari toko {nama_toko} mengingatkan bahwa {barang} yang disewa seharusnya dikembalikan pada {tanggal_kembali} (terlambat {hari_telat} hari). Mohon segera dikembalikan. Terima kasih."
}

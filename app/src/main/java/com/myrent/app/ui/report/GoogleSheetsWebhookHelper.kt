package com.myrent.app.ui.report

import com.myrent.app.data.rentals.Rental
import com.myrent.app.ui.screens.formatDate
import com.myrent.app.ui.screens.formatRupiah
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Helper untuk mengirimkan data transaksi sewa secara realtime ke Google Apps Script Webhook
 * Jika Terbayar = Rp0 (Belum DP), Kolom Metode Otomatis Berisi "-" (Strip)
 */
object GoogleSheetsWebhookHelper {

    const val DEFAULT_WEBHOOK = "https://script.google.com/macros/s/AKfycbwHsXKZuyl_2s69rS8RwdKWHRO5Ba4oXA7zzQj1noRciZHy31Om-HPe42QqgKhS8m8K/exec"

    fun formatDateWithTime(timestamp: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy HH:mm", Locale("id", "ID"))
        return sdf.format(Date(timestamp))
    }

    suspend fun postRentalToGoogleSheets(webhookUrl: String, rental: Rental, namaToko: String = "Jass Armeck"): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            var urlStr = webhookUrl.trim()
            if (urlStr.isEmpty() || !urlStr.startsWith("http")) {
                urlStr = DEFAULT_WEBHOOK
            }

            val kodeBarang = rental.getItemsList().mapNotNull { it.kode.ifEmpty { null } }.distinct().joinToString(", ").ifEmpty { "-" }

            val itemSummary = rental.getItemsList().joinToString(", ") { item ->
                val kodeStr = if (item.kode.isNotEmpty()) " [${item.kode}]" else ""
                val ukStr = if (item.ukuran.isNotEmpty()) " (${item.ukuran})" else ""
                val varStr = if (item.varian == "paket") " Jas+Celana" else ""
                "${item.nama}$kodeStr$ukStr$varStr x${item.jumlah}"
            }

            val statusKet = when (rental.status) {
                "dipesan" -> "DIPESAN"
                "selesai" -> "KEMBALI"
                else -> "BERJALAN"
            }

            // Tanggal & Jam Realtime Ambil
            val tglAmbilStr = formatDateWithTime(if (rental.dibuatPada > 0L) rental.dibuatPada else rental.tanggalMulai)

            // Tanggal & Jam Realtime Kembali
            val tglKembaliStr = if (rental.status == "selesai" && rental.dikembalikanPada != null) {
                formatDateWithTime(rental.dikembalikanPada)
            } else {
                "${formatDate(rental.tanggalKembali)} 19:00"
            }

            val totalTerbayar = rental.dp + rental.jumlahPelunasan
            val metodeStr = if (totalTerbayar == 0L) "-" else rental.metodePembayaran.ifEmpty { "Tunai" }

            val jsonPayload = JSONObject().apply {
                put("namaToko", namaToko.ifEmpty { "Jass Armeck" })
                put("invoiceId", rental.invoiceId)
                put("namaPenyewa", rental.namaPenyewa)
                put("kodeBarang", kodeBarang)
                put("itemSewa", itemSummary)
                put("noWa", rental.noWa)
                put("tglAmbil", tglAmbilStr)
                put("tglKembali", tglKembaliStr)
                put("ketStatus", statusKet)
                put("identitas", rental.catatan.ifEmpty { "-" })
                put("income", formatRupiah(rental.hargaTotal))
                put("terbayar", formatRupiah(totalTerbayar))
                put("belumTerbayar", formatRupiah(rental.sisaBayar))
                put("metodePembayaran", metodeStr)
                put("metode", metodeStr)
            }.toString()

            // 1. Coba kirim via HTTP POST
            val connection = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                doOutput = true
                instanceFollowRedirects = true
                connectTimeout = 15000
                readTimeout = 15000
            }

            OutputStreamWriter(connection.outputStream, "UTF-8").use { writer ->
                writer.write(jsonPayload)
                writer.flush()
            }

            var responseCode = connection.responseCode

            // 2. Tangani HTTP Redirect 302 / 307 khas Google Apps Script secara manual
            if (responseCode == HttpURLConnection.HTTP_MOVED_TEMP || responseCode == HttpURLConnection.HTTP_MOVED_PERM || responseCode == 307 || responseCode == 308) {
                val redirectUrl = connection.getHeaderField("Location")
                if (!redirectUrl.isNullOrEmpty()) {
                    connection.disconnect()
                    val redirectConn = (URL(redirectUrl).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 15000
                        readTimeout = 15000
                    }
                    responseCode = redirectConn.responseCode
                    redirectConn.disconnect()
                }
            } else {
                connection.disconnect()
            }

            // 3. Fallback alternatif via GET Query Parameters jika POST butuh pengiriman langsung
            if (responseCode !in 200..299) {
                val queryParams = "namaToko=" + URLEncoder.encode(namaToko.ifEmpty { "Jass Armeck" }, "UTF-8") +
                        "&invoiceId=" + URLEncoder.encode(rental.invoiceId, "UTF-8") +
                        "&namaPenyewa=" + URLEncoder.encode(rental.namaPenyewa, "UTF-8") +
                        "&kodeBarang=" + URLEncoder.encode(kodeBarang, "UTF-8") +
                        "&itemSewa=" + URLEncoder.encode(itemSummary, "UTF-8") +
                        "&noWa=" + URLEncoder.encode(rental.noWa, "UTF-8") +
                        "&tglAmbil=" + URLEncoder.encode(tglAmbilStr, "UTF-8") +
                        "&tglKembali=" + URLEncoder.encode(tglKembaliStr, "UTF-8") +
                        "&ketStatus=" + URLEncoder.encode(statusKet, "UTF-8") +
                        "&identitas=" + URLEncoder.encode(rental.catatan.ifEmpty { "-" }, "UTF-8") +
                        "&income=" + URLEncoder.encode(formatRupiah(rental.hargaTotal), "UTF-8") +
                        "&terbayar=" + URLEncoder.encode(formatRupiah(totalTerbayar), "UTF-8") +
                        "&belumTerbayar=" + URLEncoder.encode(formatRupiah(rental.sisaBayar), "UTF-8") +
                        "&metodePembayaran=" + URLEncoder.encode(metodeStr, "UTF-8") +
                        "&metode=" + URLEncoder.encode(metodeStr, "UTF-8")

                val getUrl = if (urlStr.contains("?")) "$urlStr&$queryParams" else "$urlStr?$queryParams"
                val getConn = (URL(getUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15000
                    readTimeout = 15000
                }
                getConn.responseCode
                getConn.disconnect()
            }
        }
    }
}

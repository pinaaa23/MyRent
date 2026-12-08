package com.myrent.app.ui.report

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.content.FileProvider
import com.myrent.app.data.rentals.Rental
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Helper pengelola ekspor Laporan Periode & Arsip Riwayat ke file Excel (.xlsx) murni
 */
object ReportExporter {

    fun exportLaporanPeriodeIni(
        context: Context,
        namaToko: String,
        periodType: PeriodType,
        periodRangeText: String,
        omzetKotor: Long,
        totalTransaksi: Int,
        sudahDiterima: Long,
        sudahDiterimaTunai: Long,
        sudahDiterimaNonTunai: Long,
        belumDibayar: Long,
        rentals: List<Rental>
    ) {
        try {
            val sdfDate = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
            val nowStr = sdfDate.format(Date())
            val periodName = periodType.name.lowercase()

            val fileName = "MyRent-Laporan-$periodName-$nowStr.xlsx"
            val exportDateStr = SimpleDateFormat("dd MMM yyyy HH:mm", Locale("id", "ID")).format(Date())

            val xlsxBytes = ExportBuilder.buildLaporanPeriodeIniXlsx(
                namaToko = namaToko.ifEmpty { "MYRENT STORE" },
                periodRangeText = periodRangeText,
                exportDateStr = exportDateStr,
                omzetKotor = omzetKotor,
                totalTransaksi = totalTransaksi,
                sudahDiterima = sudahDiterima,
                sudahDiterimaTunai = sudahDiterimaTunai,
                sudahDiterimaNonTunai = sudahDiterimaNonTunai,
                belumDibayar = belumDibayar,
                rentals = rentals
            )

            saveAndShareXlsx(context, fileName, xlsxBytes)
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Gagal mengekspor laporan: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    fun exportArsipRiwayat(
        context: Context,
        rentalsAllTime: List<Rental>
    ) {
        try {
            val sdfDate = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
            val nowStr = sdfDate.format(Date())

            val fileName = "MyRent-Arsip-$nowStr.xlsx"

            val xlsxBytes = ExportBuilder.buildArsipRiwayatXlsx(rentalsAllTime)

            saveAndShareXlsx(context, fileName, xlsxBytes)
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Gagal mengekspor arsip riwayat: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveAndShareXlsx(context: Context, fileName: String, bytes: ByteArray) {
        // Simpan langsung ke folder Downloads publik tanpa membuka dialog bagikan/share
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { os ->
                    os.write(bytes)
                }
            }
        } else {
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!downloadsDir.exists()) downloadsDir.mkdirs()
            val file = File(downloadsDir, fileName)
            FileOutputStream(file).use { fos ->
                fos.write(bytes)
            }
        }

        Toast.makeText(context, "File $fileName berhasil diunduh ke folder Download", Toast.LENGTH_LONG).show()
    }
}

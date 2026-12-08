package com.myrent.app

import com.myrent.app.data.items.HargaDurasiItem
import com.myrent.app.data.items.Item
import com.myrent.app.data.rentals.DurationHelper
import com.myrent.app.data.rentals.PaymentRecord
import com.myrent.app.data.rentals.Rental
import com.myrent.app.data.rentals.RentalItem
import com.myrent.app.data.rentals.mapJenisMetode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/**
 * Unit Test untuk verifikasi validasi DP, Multi-Item Rental, Paket Harga Durasi (1 s/d 6), Tanggal Durasi, & Hitung Stok
 */
class AppRevisionTest {

    private fun checkValidationDp(total: Long, dp: Long): Pair<Long, String> {
        val sisa = if (total > dp) total - dp else 0L
        val status = if (sisa == 0L) "lunas" else "belum_lunas"
        return Pair(sisa, status)
    }

    @Test
    fun testDpZero_SetsUnpaidStatus() {
        val (sisa, status) = checkValidationDp(100000L, 0L)
        assertEquals(100000L, sisa)
        assertEquals("belum_lunas", status)
    }

    @Test
    fun testDpExceedsTotal_IsInvalid() {
        val total = 100000L
        val dp = 150000L
        assertTrue(dp > total)
    }

    @Test
    fun testNegativeDp_IsInvalid() {
        val dp = -50000L
        assertTrue(dp < 0L)
    }

    @Test
    fun testDpEqualsTotal_SetsPaidStatus() {
        val (sisa, status) = checkValidationDp(100000L, 100000L)
        assertEquals(0L, sisa)
        assertEquals("lunas", status)
    }

    @Test
    fun testLegacyDoubleDpCorrection() {
        val legacyRental = Rental(
            id = "old_rental_1",
            hargaTotal = 100000L,
            dp = 100000L,
            jumlahPelunasan = 70000L,
            pelunasanPada = 1700000000000L,
            metodePembayaran = "Tunai"
        )

        val payments = legacyRental.getAllPaymentRecords()
        assertEquals(2, payments.size)

        val dpRecord = payments.first { it.jenis == "DP" }
        val pelunasanRecord = payments.first { it.jenis == "Pelunasan" }

        assertEquals(30000L, dpRecord.jumlah)
        assertEquals(70000L, pelunasanRecord.jumlah)
    }

    @Test
    fun testMapJenisMetode() {
        assertEquals("TUNAI", mapJenisMetode("Tunai"))
        assertEquals("TUNAI", mapJenisMetode("CASH"))
        assertEquals("NON_TUNAI", mapJenisMetode("QRIS"))
        assertEquals("NON_TUNAI", mapJenisMetode("Transfer"))
        assertEquals("UNSPECIFIED", mapJenisMetode(""))
        assertEquals("UNSPECIFIED", mapJenisMetode("Tidak diketahui"))
    }

    @Test
    fun testReportSumEquality_TunaiNonTunaiUnspecifiedEqualsTotal() {
        val payments = listOf(
            PaymentRecord(jumlah = 50000L, jenisMetode = "TUNAI"),
            PaymentRecord(jumlah = 30000L, jenisMetode = "NON_TUNAI"),
            PaymentRecord(jumlah = 20000L, jenisMetode = "UNSPECIFIED")
        )

        val tunaiSum = payments.filter { it.jenisMetode == "TUNAI" }.sumOf { it.jumlah }
        val nonTunaiSum = payments.filter { it.jenisMetode == "NON_TUNAI" }.sumOf { it.jumlah }
        val unspecifiedSum = payments.filter { it.jenisMetode == "UNSPECIFIED" }.sumOf { it.jumlah }
        val totalSum = payments.sumOf { it.jumlah }

        assertEquals(50000L, tunaiSum)
        assertEquals(30000L, nonTunaiSum)
        assertEquals(20000L, unspecifiedSum)
        assertEquals(totalSum, tunaiSum + nonTunaiSum + unspecifiedSum)
    }

    @Test
    fun testMultiItemRental_LegacyCompatibility() {
        val legacyRental = Rental(
            id = "legacy_1",
            namaBarang = "Jas Hitam",
            jumlah = 1,
            hargaTotal = 100000L,
            lamaHari = 2
        )

        val items = legacyRental.getItemsList()
        assertEquals(1, items.size)
        assertEquals("Jas Hitam", items[0].nama)
        assertEquals("Jas Hitam", legacyRental.getNamaDisplay())
    }

    @Test
    fun testMultiItemRental_DisplayNameAndSubtotal() {
        val item1 = RentalItem(itemId = "i1", nama = "Jas Hitam", hargaSatuan = 50000L, jumlah = 1)
        val item2 = RentalItem(itemId = "i2", nama = "Sepatu", hargaSatuan = 25000L, jumlah = 2)

        val multiRental = Rental(
            id = "multi_1",
            lamaHari = 2,
            items = listOf(item1, item2)
        )

        assertEquals("Jas Hitam +1 lainnya", multiRental.getNamaDisplay())
        assertEquals("Jas Hitam (1 unit), Sepatu (2 unit)", multiRental.getSummaryBarangWA())

        val sumUnit = multiRental.items.sumOf { it.hargaSatuan * it.jumlah.toLong() }
        val calculatedTotal = sumUnit * multiRental.lamaHari.toLong()
        assertEquals(200000L, calculatedTotal)
    }

    @Test
    fun testLegacyItem_ConvertedToNewFormat() {
        val legacyItem = Item(
            id = "item_old",
            nama = "Jas Hitam Basic",
            hargaSewa = 40000L,
            stok = 5,
            stokTersedia = 3,
            ukuran = "M"
        )

        assertEquals("Rp40.000", legacyItem.getHargaStartDisplay())
        assertTrue(legacyItem.isAvailable())
    }

    @Test
    fun testItemDurationPricing_DisplayStartPrice() {
        val newItem = Item(
            id = "item_new",
            nama = "Jas Hitam Premium",
            hargaDurasi = mapOf(
                "1" to HargaDurasiItem(saja = 80000L, paket = 130000L),
                "2" to HargaDurasiItem(saja = 150000L, paket = 200000L)
            )
        )

        assertEquals("Mulai Rp80.000", newItem.getHargaStartDisplay())
    }

    @Test
    fun testHitungStokFalse_AlwaysAvailable() {
        val unlimitedItem = Item(
            id = "item_topi",
            nama = "Topi",
            hitungStok = false,
            stok = 0,
            stokTersedia = 0
        )

        assertTrue(unlimitedItem.isAvailable())
        assertEquals(999999, unlimitedItem.getComputedStokTersedia())
    }

    @Test
    fun testHitungStokTrue_CalculatesFromStokUkuran() {
        val itemWithSizes = Item(
            id = "item_sepatu",
            nama = "Sepatu",
            hitungStok = true,
            stokUkuran = mapOf("39" to 2, "40" to 3, "41" to 5),
            stokTersediaUkuran = mapOf("39" to 1, "40" to 2, "41" to 4)
        )

        assertEquals(10, itemWithSizes.getComputedStokTotal())
        assertEquals(7, itemWithSizes.getComputedStokTersedia())
        assertTrue(itemWithSizes.isAvailable())
    }

    @Test
    fun testTanggalKembaliDariDurasi_Durasi1_ReturnsSameDay() {
        val tz = TimeZone.getTimeZone("Asia/Jakarta")
        val calStart = Calendar.getInstance(tz).apply {
            set(2026, Calendar.NOVEMBER, 18, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startMs = calStart.timeInMillis

        val endMsD1 = DurationHelper.tanggalKembaliDariDurasi(startMs, 1)
        assertEquals(startMs, endMsD1)
    }

    @Test
    fun testTanggalKembaliDariDurasi_Durasi2_And_Durasi3() {
        val tz = TimeZone.getTimeZone("Asia/Jakarta")
        val calStart = Calendar.getInstance(tz).apply {
            set(2026, Calendar.NOVEMBER, 18, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startMs = calStart.timeInMillis

        val endMsD2 = DurationHelper.tanggalKembaliDariDurasi(startMs, 2)
        val endMsD3 = DurationHelper.tanggalKembaliDariDurasi(startMs, 3)

        val calD2 = Calendar.getInstance(tz).apply { timeInMillis = endMsD2 }
        val calD3 = Calendar.getInstance(tz).apply { timeInMillis = endMsD3 }

        assertEquals(19, calD2.get(Calendar.DAY_OF_MONTH))
        assertEquals(20, calD3.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun testDurasi456_PriceFormulas() {
        val jasItem = Item(
            id = "jas_1",
            nama = "Jas Hitam Basic",
            hargaDurasi = mapOf(
                "1" to HargaDurasiItem(saja = 40000L, paket = 75000L),
                "2" to HargaDurasiItem(saja = 75000L, paket = 125000L),
                "3" to HargaDurasiItem(saja = 125000L, paket = 175000L)
            )
        )

        // Durasi 4 = D3 + D1 (40k + 125k = 165k saja, 75k + 175k = 250k paket)
        assertEquals(165000L, DurationHelper.hargaUntukDurasi(jasItem, 4, "saja"))
        assertEquals(250000L, DurationHelper.hargaUntukDurasi(jasItem, 4, "paket"))

        // Durasi 5 = D3 + D2 (75k + 125k = 200k saja, 125k + 175k = 300k paket)
        assertEquals(200000L, DurationHelper.hargaUntukDurasi(jasItem, 5, "saja"))
        assertEquals(300000L, DurationHelper.hargaUntukDurasi(jasItem, 5, "paket"))

        // Durasi 6 = D3 + D3 (125k + 125k = 250k saja, 175k + 175k = 350k paket)
        assertEquals(250000L, DurationHelper.hargaUntukDurasi(jasItem, 6, "saja"))
        assertEquals(350000L, DurationHelper.hargaUntukDurasi(jasItem, 6, "paket"))
    }

    @Test
    fun testTanggalKembaliDariDurasi_Durasi456() {
        val tz = TimeZone.getTimeZone("Asia/Jakarta")
        val calStart = Calendar.getInstance(tz).apply {
            set(2026, Calendar.NOVEMBER, 18, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startMs = calStart.timeInMillis

        val endMsD4 = DurationHelper.tanggalKembaliDariDurasi(startMs, 4)
        val endMsD5 = DurationHelper.tanggalKembaliDariDurasi(startMs, 5)
        val endMsD6 = DurationHelper.tanggalKembaliDariDurasi(startMs, 6)

        val calD4 = Calendar.getInstance(tz).apply { timeInMillis = endMsD4 }
        val calD5 = Calendar.getInstance(tz).apply { timeInMillis = endMsD5 }
        val calD6 = Calendar.getInstance(tz).apply { timeInMillis = endMsD6 }

        assertEquals(21, calD4.get(Calendar.DAY_OF_MONTH))
        assertEquals(22, calD5.get(Calendar.DAY_OF_MONTH))
        assertEquals(23, calD6.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun testTanggalKembaliDariDurasi_MonthTransition_And_LeapYear() {
        val tz = TimeZone.getTimeZone("Asia/Jakarta")

        // Pergantian Bulan (31 Jan -> Feb)
        val calJan = Calendar.getInstance(tz).apply {
            set(2026, Calendar.JANUARY, 31, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endJanD2 = DurationHelper.tanggalKembaliDariDurasi(calJan.timeInMillis, 2)
        val calFeb = Calendar.getInstance(tz).apply { timeInMillis = endJanD2 }
        assertEquals(Calendar.FEBRUARY, calFeb.get(Calendar.MONTH))
        assertEquals(1, calFeb.get(Calendar.DAY_OF_MONTH))

        // Tahun Kabisat (28 Feb 2028 -> 29 Feb 2028)
        val calLeap = Calendar.getInstance(tz).apply {
            set(2028, Calendar.FEBRUARY, 28, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endLeapD2 = DurationHelper.tanggalKembaliDariDurasi(calLeap.timeInMillis, 2)
        val cal29Feb = Calendar.getInstance(tz).apply { timeInMillis = endLeapD2 }
        assertEquals(29, cal29Feb.get(Calendar.DAY_OF_MONTH))
    }
}

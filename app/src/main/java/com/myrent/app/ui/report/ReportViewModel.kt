package com.myrent.app.ui.report

import android.content.Context
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.myrent.app.data.auth.AuthRepository
import com.myrent.app.data.auth.UserDoc
import com.myrent.app.data.items.Item
import com.myrent.app.data.items.ItemRepository
import com.myrent.app.data.rentals.DurationHelper
import com.myrent.app.data.rentals.Rental
import com.myrent.app.data.rentals.RentalRepository
import com.myrent.app.ui.screens.formatDate
import java.util.Calendar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TopItemStat(
    val namaBarang: String,
    val jumlahSewaCount: Int
)

data class CategoryStat(
    val namaKategori: String,
    val totalOmzet: Long,
    val proportion: Float
)

data class ReportUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val selectedPeriodType: PeriodType = PeriodType.HARI,
    val periodOffset: Int = 0,
    val selectedMethodFilter: String = "Semua", // "Semua", "TUNAI", "NON_TUNAI"
    val periodRange: PeriodRange? = null,
    val omzetKotor: Long = 0L,
    val sudahDiterima: Long = 0L,
    val sudahDiterimaTunai: Long = 0L,
    val sudahDiterimaNonTunai: Long = 0L,
    val belumDibayar: Long = 0L,
    val totalTransaksi: Int = 0,
    val chartBars: List<BarChartItem> = emptyList(),
    val selectedBarIndex: Int? = null,
    val topItems: List<TopItemStat> = emptyList(),
    val categoryStats: List<CategoryStat> = emptyList(),
    val recentRentals: List<Rental> = emptyList(),
    val allRentalsInPeriod: List<Rental> = emptyList(),
    val showAllRentalsDialog: Boolean = false
)

/**
 * ViewModel pengelola Data Laporan Omzet Realtime dengan Filter Metode & Export Periode (Harian/Bulanan/Tahunan)
 */
class ReportViewModel(
    private val rentalRepository: RentalRepository = RentalRepository(),
    private val itemRepository: ItemRepository = ItemRepository(),
    private val authRepository: AuthRepository = AuthRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReportUiState(isLoading = true))
    val uiState: StateFlow<ReportUiState> = _uiState.asStateFlow()

    val userDocState: StateFlow<UserDoc> = authRepository.getUserProfileFlow()
        .stateIn(viewModelScope, SharingStarted.Lazily, UserDoc())

    private var allRawRentals: List<Rental> = emptyList()
    private var cachedItems: List<Item> = emptyList()

    init {
        initInitialState()
        observeDataRealtime()
    }

    private fun initInitialState() {
        val periodRange = ReportPeriodHelper.calculatePeriodRange(PeriodType.HARI, 0)
        _uiState.value = _uiState.value.copy(
            selectedPeriodType = PeriodType.HARI,
            periodOffset = 0,
            selectedMethodFilter = "Semua",
            periodRange = periodRange
        )
    }

    private fun observeDataRealtime() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)

            launch {
                itemRepository.getItemsFlow().collect { itemList ->
                    cachedItems = itemList
                    recalculateReportData()
                }
            }

            launch {
                rentalRepository.getRentalsFlow().collect { rentalList ->
                    allRawRentals = rentalList
                    recalculateReportData()
                }
            }
        }
    }

    fun loadReportData() {
        recalculateReportData()
    }

    private fun recalculateReportData() {
        val state = _uiState.value
        val periodType = state.selectedPeriodType
        val offset = state.periodOffset
        val methodFilter = state.selectedMethodFilter

        val range = ReportPeriodHelper.calculatePeriodRange(periodType, offset)

        val rentalsInPeriod = allRawRentals.filter { it.dibuatPada in range.startMs..range.endMs }

        val omzetKotor = rentalsInPeriod.sumOf { it.hargaTotal }
        val belumDibayar = rentalsInPeriod.sumOf { it.sisaBayar }
        val totalTransaksi = rentalsInPeriod.size

        val allPaymentsInPeriod = allRawRentals.flatMap { it.getAllPaymentRecords() }
            .filter { it.tanggal in range.startMs..range.endMs }

        val diterimaTunai = allPaymentsInPeriod.filter { it.jenisMetode == "TUNAI" }.sumOf { it.jumlah }
        val diterimaNonTunai = allPaymentsInPeriod.filter { it.jenisMetode == "NON_TUNAI" }.sumOf { it.jumlah }
        val totalDiterima = allPaymentsInPeriod.sumOf { it.jumlah }

        val filteredDiterima = when (methodFilter) {
            "TUNAI" -> diterimaTunai
            "NON_TUNAI" -> diterimaNonTunai
            else -> totalDiterima
        }

        val initialBars = ReportPeriodHelper.generateChartBars(periodType, range)
        val populatedBars = initialBars.map { bar ->
            val barPayments = allRawRentals.flatMap { it.getAllPaymentRecords() }
                .filter { it.tanggal in bar.startMs..bar.endMs }
            val barAmount = when (methodFilter) {
                "TUNAI" -> barPayments.filter { it.jenisMetode == "TUNAI" }.sumOf { it.jumlah }
                "NON_TUNAI" -> barPayments.filter { it.jenisMetode == "NON_TUNAI" }.sumOf { it.jumlah }
                else -> barPayments.sumOf { it.jumlah }
            }
            bar.copy(value = barAmount)
        }

        val topItems = rentalsInPeriod
            .flatMap { it.getItemsList() }
            .groupBy { it.nama }
            .map { (nama, list) ->
                TopItemStat(
                    namaBarang = nama,
                    jumlahSewaCount = list.sumOf { it.jumlah }
                )
            }
            .sortedByDescending { it.jumlahSewaCount }
            .take(5)

        val itemCategoryMap = cachedItems.associate { it.id to it.kategori }
        val categoryTotalMap = mutableMapOf<String, Long>()

        rentalsInPeriod.forEach { rental ->
            val itemsList = rental.getItemsList()
            val itemSubtotals = itemsList.map { rItem ->
                val katFromItem = itemCategoryMap[rItem.itemId]
                val kat = if (!katFromItem.isNullOrEmpty()) katFromItem else rItem.kategori.ifEmpty { "Tanpa kategori" }
                val subtotal = rItem.hargaSatuan * rItem.jumlah.toLong()
                kat to subtotal
            }
            val calculatedTotal = itemSubtotals.sumOf { it.second }
            itemSubtotals.forEach { (kat, subtotal) ->
                val portion = if (calculatedTotal > 0L) {
                    (subtotal.toDouble() / calculatedTotal.toDouble() * rental.hargaTotal.toDouble()).toLong()
                } else {
                    0L
                }
                categoryTotalMap[kat] = (categoryTotalMap[kat] ?: 0L) + portion
            }
        }

        val categoryStats = categoryTotalMap
            .map { (kat, catTotal) ->
                val prop = if (omzetKotor > 0) catTotal.toFloat() / omzetKotor.toFloat() else 0f
                CategoryStat(
                    namaKategori = kat,
                    totalOmzet = catTotal,
                    proportion = prop
                )
            }
            .sortedByDescending { it.totalOmzet }

        val recent10 = rentalsInPeriod.sortedByDescending { it.dibuatPada }.take(10)

        _uiState.value = _uiState.value.copy(
            isLoading = false,
            errorMessage = null,
            periodRange = range,
            omzetKotor = omzetKotor,
            sudahDiterima = filteredDiterima,
            sudahDiterimaTunai = diterimaTunai,
            sudahDiterimaNonTunai = diterimaNonTunai,
            belumDibayar = belumDibayar,
            totalTransaksi = totalTransaksi,
            chartBars = populatedBars,
            selectedBarIndex = if (populatedBars.isNotEmpty()) populatedBars.lastIndex else null,
            topItems = topItems,
            categoryStats = categoryStats,
            recentRentals = recent10,
            allRentalsInPeriod = rentalsInPeriod.sortedByDescending { it.dibuatPada }
        )
    }

    /**
     * Mengekspor laporan periode spesifik (Harian, Bulanan, atau Tahunan) ke folder Download
     */
    fun exportReportForPeriod(context: Context, periodType: PeriodType) {
        val storeName = userDocState.value.namaToko.ifEmpty { "MYRENT STORE" }
        val range = ReportPeriodHelper.calculatePeriodRange(periodType, 0)

        val rentalsInPeriod = allRawRentals.filter { it.dibuatPada in range.startMs..range.endMs }

        if (rentalsInPeriod.isEmpty()) {
            Toast.makeText(context, "Tidak ada data transaksi pada periode ${range.displayText} untuk diexport.", Toast.LENGTH_SHORT).show()
            return
        }

        val omzetKotor = rentalsInPeriod.sumOf { it.hargaTotal }
        val belumDibayar = rentalsInPeriod.sumOf { it.sisaBayar }
        val totalTransaksi = rentalsInPeriod.size

        val allPaymentsInPeriod = allRawRentals.flatMap { it.getAllPaymentRecords() }
            .filter { it.tanggal in range.startMs..range.endMs }

        val diterimaTunai = allPaymentsInPeriod.filter { it.jenisMetode == "TUNAI" }.sumOf { it.jumlah }
        val diterimaNonTunai = allPaymentsInPeriod.filter { it.jenisMetode == "NON_TUNAI" }.sumOf { it.jumlah }
        val totalDiterima = allPaymentsInPeriod.sumOf { it.jumlah }

        ReportExporter.exportLaporanPeriodeIni(
            context = context,
            namaToko = storeName,
            periodType = periodType,
            periodRangeText = range.displayText,
            omzetKotor = omzetKotor,
            totalTransaksi = totalTransaksi,
            sudahDiterima = totalDiterima,
            sudahDiterimaTunai = diterimaTunai,
            sudahDiterimaNonTunai = diterimaNonTunai,
            belumDibayar = belumDibayar,
            rentals = rentalsInPeriod.sortedByDescending { it.dibuatPada }
        )
    }

    /**
     * Mengekspor laporan harian untuk Hari Kemarin
     */
    fun exportReportForYesterday(context: Context) {
        val storeName = userDocState.value.namaToko.ifEmpty { "MYRENT STORE" }
        val range = ReportPeriodHelper.calculatePeriodRange(PeriodType.HARI, -1)

        val rentalsInPeriod = allRawRentals.filter { it.dibuatPada in range.startMs..range.endMs }

        if (rentalsInPeriod.isEmpty()) {
            Toast.makeText(context, "Tidak ada data transaksi pada periode ${range.displayText} (Kemarin) untuk diexport.", Toast.LENGTH_SHORT).show()
            return
        }

        val omzetKotor = rentalsInPeriod.sumOf { it.hargaTotal }
        val belumDibayar = rentalsInPeriod.sumOf { it.sisaBayar }
        val totalTransaksi = rentalsInPeriod.size

        val allPaymentsInPeriod = allRawRentals.flatMap { it.getAllPaymentRecords() }
            .filter { it.tanggal in range.startMs..range.endMs }

        val diterimaTunai = allPaymentsInPeriod.filter { it.jenisMetode == "TUNAI" }.sumOf { it.jumlah }
        val diterimaNonTunai = allPaymentsInPeriod.filter { it.jenisMetode == "NON_TUNAI" }.sumOf { it.jumlah }
        val totalDiterima = allPaymentsInPeriod.sumOf { it.jumlah }

        ReportExporter.exportLaporanPeriodeIni(
            context = context,
            namaToko = storeName,
            periodType = PeriodType.HARI,
            periodRangeText = range.displayText,
            omzetKotor = omzetKotor,
            totalTransaksi = totalTransaksi,
            sudahDiterima = totalDiterima,
            sudahDiterimaTunai = diterimaTunai,
            sudahDiterimaNonTunai = diterimaNonTunai,
            belumDibayar = belumDibayar,
            rentals = rentalsInPeriod.sortedByDescending { it.dibuatPada }
        )
    }

    /**
     * Mengekspor laporan harian untuk Tanggal Kustom pilihan dari Kalender
     */
    fun exportReportForCustomDate(context: Context, customDateMs: Long) {
        val storeName = userDocState.value.namaToko.ifEmpty { "MYRENT STORE" }

        val calStart = Calendar.getInstance(DurationHelper.JAKARTA_TIME_ZONE).apply {
            timeInMillis = customDateMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startMs = calStart.timeInMillis

        val calEnd = Calendar.getInstance(DurationHelper.JAKARTA_TIME_ZONE).apply {
            timeInMillis = customDateMs
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        val endMs = calEnd.timeInMillis

        val dateStr = formatDate(startMs)

        val rentalsInPeriod = allRawRentals.filter { it.dibuatPada in startMs..endMs }

        if (rentalsInPeriod.isEmpty()) {
            Toast.makeText(context, "Tidak ada data transaksi pada tanggal $dateStr untuk diexport.", Toast.LENGTH_SHORT).show()
            return
        }

        val omzetKotor = rentalsInPeriod.sumOf { it.hargaTotal }
        val belumDibayar = rentalsInPeriod.sumOf { it.sisaBayar }
        val totalTransaksi = rentalsInPeriod.size

        val allPaymentsInPeriod = allRawRentals.flatMap { it.getAllPaymentRecords() }
            .filter { it.tanggal in startMs..endMs }

        val diterimaTunai = allPaymentsInPeriod.filter { it.jenisMetode == "TUNAI" }.sumOf { it.jumlah }
        val diterimaNonTunai = allPaymentsInPeriod.filter { it.jenisMetode == "NON_TUNAI" }.sumOf { it.jumlah }
        val totalDiterima = allPaymentsInPeriod.sumOf { it.jumlah }

        ReportExporter.exportLaporanPeriodeIni(
            context = context,
            namaToko = storeName,
            periodType = PeriodType.HARI,
            periodRangeText = dateStr,
            omzetKotor = omzetKotor,
            totalTransaksi = totalTransaksi,
            sudahDiterima = totalDiterima,
            sudahDiterimaTunai = diterimaTunai,
            sudahDiterimaNonTunai = diterimaNonTunai,
            belumDibayar = belumDibayar,
            rentals = rentalsInPeriod.sortedByDescending { it.dibuatPada }
        )
    }

    fun exportArsipRiwayat(context: Context) {
        if (allRawRentals.isEmpty()) {
            Toast.makeText(context, "Belum ada riwayat transaksi sewa untuk diexport.", Toast.LENGTH_SHORT).show()
            return
        }

        ReportExporter.exportArsipRiwayat(
            context = context,
            rentalsAllTime = allRawRentals.sortedByDescending { it.tanggalMulai }
        )
    }

    fun selectMethodFilter(filter: String) {
        _uiState.value = _uiState.value.copy(selectedMethodFilter = filter)
        recalculateReportData()
    }

    fun selectPeriodType(periodType: PeriodType) {
        val range = ReportPeriodHelper.calculatePeriodRange(periodType, 0)
        _uiState.value = _uiState.value.copy(
            selectedPeriodType = periodType,
            periodOffset = 0,
            periodRange = range
        )
        recalculateReportData()
    }

    fun navigatePeriodOffset(delta: Int) {
        val newOffset = _uiState.value.periodOffset + delta
        if (newOffset > 0) return

        val periodType = _uiState.value.selectedPeriodType
        val range = ReportPeriodHelper.calculatePeriodRange(periodType, newOffset)

        _uiState.value = _uiState.value.copy(
            periodOffset = newOffset,
            periodRange = range
        )
        recalculateReportData()
    }

    fun resetToCurrentPeriod() {
        val periodType = _uiState.value.selectedPeriodType
        val range = ReportPeriodHelper.calculatePeriodRange(periodType, 0)

        _uiState.value = _uiState.value.copy(
            periodOffset = 0,
            periodRange = range
        )
        recalculateReportData()
    }

    fun selectBar(index: Int) {
        _uiState.value = _uiState.value.copy(selectedBarIndex = index)
    }

    fun setShowAllRentalsDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showAllRentalsDialog = show)
    }
}

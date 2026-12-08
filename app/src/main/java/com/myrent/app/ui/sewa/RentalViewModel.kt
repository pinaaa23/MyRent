package com.myrent.app.ui.sewa

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.myrent.app.data.auth.AuthRepository
import com.myrent.app.data.auth.UserDoc
import com.myrent.app.data.customer.CustomerRepository
import com.myrent.app.data.items.Item
import com.myrent.app.data.items.ItemRepository
import com.myrent.app.data.rentals.PaymentRecord
import com.myrent.app.data.rentals.Rental
import com.myrent.app.data.rentals.RentalItem
import com.myrent.app.data.rentals.RentalRepository
import com.myrent.app.data.rentals.mapJenisMetode
import com.myrent.app.data.settings.StoreConfigDoc
import com.myrent.app.data.settings.StoreConfigRepository
import com.myrent.app.data.settings.StoreProfileDoc
import com.myrent.app.data.settings.StoreProfileRepository
import com.myrent.app.data.settings.WaTemplates
import com.myrent.app.ui.report.GoogleSheetsWebhookHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

sealed class RentalUiState {
    object Idle : RentalUiState()
    object Loading : RentalUiState()
    data class Error(val message: String) : RentalUiState()
}

/**
 * State Sementara untuk Menyimpan Isian Form Sewa Baru saat Mengubah Pilihan Barang
 */
data class DraftRentalForm(
    val namaPenyewa: String = "",
    val noWa: String = "",
    val medsosPenyewa: String = "",
    val tglMulaiMs: Long = 0L,
    val tglKembaliMs: Long = 0L,
    val dpText: String = "",
    val catatan: String = ""
)

/**
 * ViewModel pengelola Transaksi Sewa, Pencarian, Filter Status, Pelunasan, & Otomatisasi Google Sheets
 */
class RentalViewModel(
    private val rentalRepository: RentalRepository = RentalRepository(),
    private val itemRepository: ItemRepository = ItemRepository(),
    private val customerRepository: CustomerRepository = CustomerRepository(),
    private val authRepository: AuthRepository = AuthRepository(),
    private val storeProfileRepository: StoreProfileRepository = StoreProfileRepository(),
    private val storeConfigRepository: StoreConfigRepository = StoreConfigRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow<RentalUiState>(RentalUiState.Idle)
    val uiState: StateFlow<RentalUiState> = _uiState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow("Semua")
    val selectedFilter: StateFlow<String> = _selectedFilter.asStateFlow()

    private val _allRentals = MutableStateFlow<List<Rental>>(emptyList())

    val customerList = customerRepository.getCustomersFlow()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _userDocState = MutableStateFlow(UserDoc())
    val userDocState: StateFlow<UserDoc> = _userDocState.asStateFlow()

    private val _draftForm = MutableStateFlow(DraftRentalForm())
    val draftForm: StateFlow<DraftRentalForm> = _draftForm.asStateFlow()

    val availableItems: StateFlow<List<Item>> = itemRepository.getItemsFlow()
        .map { items -> items.filter { it.stokTersedia > 0 && it.status != "perbaikan" } }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val filteredRentals: StateFlow<List<Rental>> = combine(_allRentals, _searchQuery, _selectedFilter) { rentals, query, filter ->
        val q = query.trim().lowercase()
        rentals.filter { r ->
            val matchQuery = q.isEmpty() || r.namaPenyewa.lowercase().contains(q) || r.noWa.contains(q) || r.namaBarang.lowercase().contains(q)
            val matchFilter = when (filter) {
                "Dipesan" -> r.status == "dipesan"
                "Berjalan" -> r.status == "berjalan"
                "Hampir Jatuh Tempo" -> (r.status == "berjalan" || r.status == "dipesan") && isSameDay(r.tanggalKembali, System.currentTimeMillis())
                "Terlambat" -> r.status == "terlambat"
                "Selesai" -> r.status == "selesai"
                else -> true
            }
            matchQuery && matchFilter
        }
    }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    init {
        loadRentals()
        loadUserProfile()
    }

    private fun loadUserProfile() {
        viewModelScope.launch {
            authRepository.getUserProfileFlow().collect { doc ->
                _userDocState.value = doc
            }
        }
    }

    private fun loadRentals() {
        viewModelScope.launch {
            rentalRepository.getRentalsFlow().collect { rentals ->
                _allRentals.value = rentals
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun onFilterSelected(filter: String) {
        _selectedFilter.value = filter
    }

    fun updateDraftForm(
        namaPenyewa: String,
        noWa: String,
        medsosPenyewa: String,
        tglMulaiMs: Long,
        tglKembaliMs: Long,
        dpText: String,
        catatan: String
    ) {
        _draftForm.value = DraftRentalForm(
            namaPenyewa = namaPenyewa,
            noWa = noWa,
            medsosPenyewa = medsosPenyewa,
            tglMulaiMs = tglMulaiMs,
            tglKembaliMs = tglKembaliMs,
            dpText = dpText,
            catatan = catatan
        )
    }

    fun clearDraftForm() {
        _draftForm.value = DraftRentalForm()
    }

    private fun triggerWebhookIfAvailable(rental: Rental) {
        viewModelScope.launch {
            val userToko = _userDocState.value.namaToko.ifEmpty { "Jass Armeck" }
            GoogleSheetsWebhookHelper.postRentalToGoogleSheets(
                webhookUrl = GoogleSheetsWebhookHelper.DEFAULT_WEBHOOK,
                rental = rental,
                namaToko = userToko
            )
        }
    }

    /**
     * Menyimpan transaksi sewa baru dan memproses catatan pembayaran DP pertama.
     */
    fun prosesPembayaranDanSimpanSewa(
        selectedItem: Item?,
        namaPenyewa: String,
        noWa: String,
        medsosPenyewa: String = "",
        durasi: Int = 1,
        statusSewa: String = "berjalan",
        tanggalMulai: Long,
        tanggalKembali: Long,
        lamaHari: Int,
        jumlah: Int,
        hargaTotal: Long,
        dp: Long,
        metodePembayaran: String,
        catatan: String,
        rentedItems: List<RentalItem> = emptyList(),
        onSuccess: (Rental) -> Unit
    ) {
        if (selectedItem == null && rentedItems.isEmpty()) {
            _uiState.value = RentalUiState.Error("Silakan pilih barang terlebih dahulu.")
            return
        }
        if (namaPenyewa.trim().isEmpty()) {
            _uiState.value = RentalUiState.Error("Nama penyewa wajib diisi.")
            return
        }
        if (noWa.trim().isEmpty()) {
            _uiState.value = RentalUiState.Error("Nomor WA penyewa wajib diisi.")
            return
        }
        if (dp < 0L) {
            _uiState.value = RentalUiState.Error("Uang muka / DP tidak boleh negatif.")
            return
        }
        if (dp > hargaTotal) {
            _uiState.value = RentalUiState.Error("Uang Muka / DP tidak boleh melebihi Total Biaya Sewa.")
            return
        }

        viewModelScope.launch {
            _uiState.value = RentalUiState.Loading

            val now = System.currentTimeMillis()
            val sisaAmount = if (hargaTotal > dp) hargaTotal - dp else 0L
            val statusBayar = if (sisaAmount == 0L) "lunas" else "belum_lunas"

            val sdfId = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.getDefault())
            val invoiceId = "INV-${sdfId.format(Date(now))}"

            val finalItemList = if (rentedItems.isNotEmpty()) {
                rentedItems
            } else if (selectedItem != null) {
                listOf(
                    RentalItem(
                        itemId = selectedItem.id,
                        nama = selectedItem.nama,
                        kategori = selectedItem.kategori,
                        hargaSatuan = selectedItem.hargaSewa,
                        jumlah = jumlah,
                        fotoBase64 = selectedItem.fotoBase64
                    )
                )
            } else emptyList()

            val primaryItem = finalItemList.firstOrNull()
            val firstItemId = primaryItem?.itemId ?: (selectedItem?.id ?: "")

            val rentalToCreate = Rental(
                cabangId = "",
                itemId = firstItemId,
                namaBarang = primaryItem?.nama ?: (selectedItem?.nama ?: "Barang Sewa"),
                namaPenyewa = namaPenyewa.trim(),
                noWa = noWa.trim(),
                medsosPenyewa = medsosPenyewa.trim(),
                durasi = durasi,
                tanggalMulai = tanggalMulai,
                tanggalKembali = tanggalKembali,
                lamaHari = lamaHari,
                jumlah = jumlah,
                hargaTotal = hargaTotal,
                dp = dp,
                sisaBayar = sisaAmount,
                statusPembayaran = statusBayar,
                status = statusSewa,
                dibuatOleh = authRepository.currentUser?.uid ?: "",
                dibuatPada = now,
                catatan = catatan.trim(),
                invoiceId = invoiceId,
                metodePembayaran = metodePembayaran,
                items = finalItemList
            )

            val result = rentalRepository.tambahSewa(rentalToCreate, firstItemId)
            result.onSuccess { savedRental ->
                _uiState.value = RentalUiState.Idle
                triggerWebhookIfAvailable(savedRental)
                onSuccess(savedRental)
            }.onFailure { e ->
                _uiState.value = RentalUiState.Error(e.message ?: "Gagal menyimpan transaksi sewa.")
            }
        }
    }

    fun lunasiPembayaran(
        rental: Rental,
        metodePembayaran: String,
        onSuccess: (Rental) -> Unit
    ) {
        if (rental.sisaBayar == 0L) {
            _uiState.value = RentalUiState.Error("Transaksi ini sudah lunas.")
            return
        }

        viewModelScope.launch {
            _uiState.value = RentalUiState.Loading

            val now = System.currentTimeMillis()
            val sisaAmount = rental.sisaBayar

            val newPayment = PaymentRecord(
                id = "pay_pelunasan_${now}",
                rentalId = rental.id,
                jumlah = sisaAmount,
                jenis = "Pelunasan",
                metode = metodePembayaran.ifEmpty { "Tidak diketahui" },
                jenisMetode = mapJenisMetode(metodePembayaran),
                tanggal = now
            )

            val currentPayments = rental.getAllPaymentRecords().toMutableList()
            currentPayments.add(newPayment)

            val updatedRental = rental.copy(
                statusPembayaran = "lunas",
                sisaBayar = 0L,
                metodePembayaran = metodePembayaran,
                pelunasanPada = now,
                jumlahPelunasan = sisaAmount,
                payments = currentPayments
            )

            val result = rentalRepository.updateSewa(updatedRental)
            result.onSuccess {
                _uiState.value = RentalUiState.Idle
                triggerWebhookIfAvailable(updatedRental)
                onSuccess(updatedRental)
            }.onFailure {
                _uiState.value = RentalUiState.Error("Gagal memproses pelunasan pembayaran.")
            }
        }
    }

    fun tandaiDikembalikan(rental: Rental, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.value = RentalUiState.Loading
            val res = rentalRepository.tandaiDikembalikan(rental)
            res.onSuccess {
                _uiState.value = RentalUiState.Idle
                triggerWebhookIfAvailable(rental.copy(status = "selesai"))
                onSuccess()
            }.onFailure {
                _uiState.value = RentalUiState.Error("Gagal memperbarui status sewa.")
            }
        }
    }

    fun mulaiSewa(rental: Rental, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.value = RentalUiState.Loading
            val res = rentalRepository.mulaiSewa(rental)
            res.onSuccess {
                _uiState.value = RentalUiState.Idle
                triggerWebhookIfAvailable(rental.copy(status = "berjalan"))
                onSuccess()
            }.onFailure {
                _uiState.value = RentalUiState.Error("Gagal memperbarui status menjadi Berjalan.")
            }
        }
    }

    fun updateSewa(
        rental: Rental,
        namaPenyewa: String,
        noWa: String,
        medsosPenyewa: String = "",
        tanggalMulai: Long,
        tanggalKembali: Long,
        lamaHari: Int,
        jumlah: Int,
        hargaTotal: Long,
        dp: Long,
        metodePembayaran: String,
        catatan: String,
        onSuccess: () -> Unit
    ) {
        if (namaPenyewa.trim().isEmpty() || noWa.trim().isEmpty()) {
            _uiState.value = RentalUiState.Error("Nama dan Nomor WA penyewa wajib diisi.")
            return
        }
        if (dp < 0L) {
            _uiState.value = RentalUiState.Error("Uang muka / DP tidak boleh negatif.")
            return
        }
        if (dp > hargaTotal) {
            _uiState.value = RentalUiState.Error("Uang Muka / DP tidak boleh melebihi Total Biaya Sewa.")
            return
        }

        viewModelScope.launch {
            _uiState.value = RentalUiState.Loading
            val sisa = if (hargaTotal > dp) hargaTotal - dp else 0L
            val statusBayar = if (sisa == 0L) "lunas" else "belum_lunas"

            val updated = rental.copy(
                namaPenyewa = namaPenyewa.trim(),
                noWa = noWa.trim(),
                medsosPenyewa = medsosPenyewa.trim(),
                tanggalMulai = tanggalMulai,
                tanggalKembali = tanggalKembali,
                lamaHari = lamaHari,
                jumlah = jumlah,
                hargaTotal = hargaTotal,
                dp = dp,
                sisaBayar = sisa,
                statusPembayaran = statusBayar,
                catatan = catatan.trim(),
                metodePembayaran = metodePembayaran
            )

            val result = rentalRepository.updateSewa(updated)
            result.onSuccess {
                _uiState.value = RentalUiState.Idle
                triggerWebhookIfAvailable(updated)
                onSuccess()
            }.onFailure {
                _uiState.value = RentalUiState.Error("Gagal memperbarui transaksi sewa.")
            }
        }
    }

    fun hapusSewa(rental: Rental, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.value = RentalUiState.Loading
            val res = rentalRepository.hapusSewa(rental)
            res.onSuccess {
                _uiState.value = RentalUiState.Idle
                onSuccess()
            }.onFailure {
                _uiState.value = RentalUiState.Error("Gagal menghapus transaksi sewa.")
            }
        }
    }

    fun kirimWhatsAppNota(
        context: Context,
        rental: Rental
    ) {
        viewModelScope.launch {
            var formattedNo = rental.noWa.replace("[^0-9]".toRegex(), "")
            if (formattedNo.startsWith("0")) {
                formattedNo = "62" + formattedNo.substring(1)
            }

            val userDoc = authRepository.getUserProfile().getOrDefault(UserDoc())
            val storeProfileDoc = storeProfileRepository.getStoreProfile().getOrDefault(StoreProfileDoc())
            val storeConfigDoc = storeConfigRepository.getStoreConfig().getOrDefault(StoreConfigDoc())

            val tokoNama = storeProfileDoc.nama.ifEmpty { userDoc.namaToko.ifEmpty { "MYRENT STORE" } }
            val telpStr = storeProfileDoc.noTelp.ifEmpty { userDoc.noWaToko }
            val jamBatas = storeProfileDoc.jamMaksimalPengembalian.ifEmpty { "19.00" }

            val pesan = WaTemplates.buildNotaMessage(
                rental = rental,
                namaToko = tokoNama,
                noWaToko = telpStr,
                jamBatas = jamBatas,
                customTemplate = storeConfigDoc.templatePesanNota
            )

            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$formattedNo?text=${Uri.encode(pesan)}"))
                context.startActivity(intent)
            } catch (e: Exception) {
                _uiState.value = RentalUiState.Error("Gagal membuka WhatsApp. Pastikan WhatsApp terpasang.")
            }
        }
    }

    fun setErrorMessage(msg: String) {
        _uiState.value = RentalUiState.Error(msg)
    }

    fun resetUiState() {
        _uiState.value = RentalUiState.Idle
    }

    private fun isSameDay(ms1: Long, ms2: Long): Boolean {
        val c1 = Calendar.getInstance().apply { timeInMillis = ms1 }
        val c2 = Calendar.getInstance().apply { timeInMillis = ms2 }
        return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
                c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
    }
}

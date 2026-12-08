package com.myrent.app.ui.katalog

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.myrent.app.data.foto.FotoRepository
import com.myrent.app.data.items.HargaDurasiItem
import com.myrent.app.data.items.Item
import com.myrent.app.data.items.ItemRepository
import com.myrent.app.data.kategori.Kategori
import com.myrent.app.data.kategori.KategoriRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed class CatalogUiState {
    object Idle : CatalogUiState()
    object Loading : CatalogUiState()
    data class Success(val message: String? = null) : CatalogUiState()
    data class Error(val message: String) : CatalogUiState()
}

/**
 * ViewModel untuk mengelola data Katalog, Stok Barang, Paket Harga Durasi, & Formulir Tambah/Edit Barang
 */
class CatalogViewModel(
    private val itemRepository: ItemRepository = ItemRepository(),
    private val kategoriRepository: KategoriRepository = KategoriRepository(),
    private val fotoRepository: FotoRepository = FotoRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow<CatalogUiState>(CatalogUiState.Idle)
    val uiState: StateFlow<CatalogUiState> = _uiState.asStateFlow()

    private val _selectedKategori = MutableStateFlow("Semua")
    val selectedKategori: StateFlow<String> = _selectedKategori.asStateFlow()

    private val _allItems = MutableStateFlow<List<Item>>(emptyList())

    val kategoriList: StateFlow<List<Kategori>> = kategoriRepository.getKategoriFlow()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // List barang yang difilter berdasarkan chip kategori terpilih
    val filteredItems: StateFlow<List<Item>> = combine(_allItems, _selectedKategori) { items, filter ->
        if (filter == "Semua") items else items.filter { it.kategori == filter }
    }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    init {
        loadItems()
    }

    private fun loadItems() {
        viewModelScope.launch {
            itemRepository.getItemsFlow().collect { itemList ->
                _allItems.value = itemList
            }
        }
    }

    fun selectKategori(nama: String) {
        _selectedKategori.value = nama
    }

    /**
     * Menambah kategori baru secara langsung dari formulir Tambah Barang (Inline)
     */
    fun tambahKategoriInline(nama: String, onSuccess: (String) -> Unit) {
        val trimmed = nama.trim()
        if (trimmed.isEmpty()) {
            _uiState.value = CatalogUiState.Error("Nama kategori tidak boleh kosong.")
            return
        }

        viewModelScope.launch {
            _uiState.value = CatalogUiState.Loading
            val result = kategoriRepository.tambahKategori(trimmed)
            result.onSuccess {
                _uiState.value = CatalogUiState.Idle
                onSuccess(trimmed)
            }.onFailure { e ->
                _uiState.value = CatalogUiState.Error(e.message ?: "Gagal menambah kategori.")
            }
        }
    }

    /**
     * Menyimpan barang sewa baru atau memperbarui barang sewa yang ada
     */
    fun simpanItem(
        id: String = "",
        nama: String,
        kategori: String,
        kode: String = "",
        hargaDurasi: Map<String, HargaDurasiItem> = emptyMap(),
        adaPaketCelana: Boolean = false,
        daftarUkuran: List<String> = emptyList(),
        hitungStok: Boolean = false,
        stokUkuran: Map<String, Int> = emptyMap(),
        hargaSewaLegacy: Long = 0L,
        fotoBase64Existing: String = "",
        newPhotoUri: Uri? = null,
        status: String = "tersedia",
        catatan: String = "",
        context: Context,
        onSuccess: () -> Unit
    ) {
        if (nama.trim().isEmpty()) {
            _uiState.value = CatalogUiState.Error("Nama barang tidak boleh kosong.")
            return
        }
        if (kategori.trim().isEmpty()) {
            _uiState.value = CatalogUiState.Error("Kategori barang wajib dipilih.")
            return
        }

        val totalStokFromMap = if (stokUkuran.isNotEmpty()) stokUkuran.values.sum() else 0
        if (hitungStok && totalStokFromMap <= 0) {
            _uiState.value = CatalogUiState.Error("Jumlah stok minimal 1 jika hitung stok aktif.")
            return
        }

        viewModelScope.launch {
            _uiState.value = CatalogUiState.Loading

            val finalBase64 = if (newPhotoUri != null) {
                fotoRepository.compressUriToBase64(context, newPhotoUri) ?: fotoBase64Existing
            } else {
                fotoBase64Existing
            }

            val fallbackHarga = hargaDurasi["1"]?.saja ?: hargaSewaLegacy

            val finalKode = if (kode.trim().isNotEmpty()) {
                kode.trim().uppercase()
            } else if (id.isEmpty()) {
                Item.generateAutoCode(kategori, _allItems.value.map { it.kode })
            } else {
                ""
            }

            val itemToSave = Item(
                id = id,
                cabangId = "",
                nama = nama.trim(),
                kategori = kategori.trim(),
                kode = finalKode,
                hargaSewa = fallbackHarga,
                hargaDurasi = hargaDurasi,
                adaPaketCelana = adaPaketCelana,
                ukuran = daftarUkuran.joinToString(", "),
                daftarUkuran = daftarUkuran,
                hitungStok = hitungStok,
                stok = if (hitungStok) totalStokFromMap else 999999,
                stokTersedia = if (hitungStok) totalStokFromMap else 999999,
                stokUkuran = stokUkuran,
                stokTersediaUkuran = stokUkuran,
                fotoBase64 = finalBase64,
                status = status,
                catatan = catatan.trim(),
                dibuatPada = System.currentTimeMillis()
            )

            val result = if (id.isEmpty()) {
                itemRepository.tambahItem(itemToSave)
            } else {
                itemRepository.updateItem(itemToSave)
            }

            result.onSuccess {
                _uiState.value = CatalogUiState.Idle
                onSuccess()
            }.onFailure {
                _uiState.value = CatalogUiState.Error("Gagal menyimpan barang, periksa koneksi internet.")
            }
        }
    }

    fun hapusItem(item: Item, onSuccess: () -> Unit) {
        if (item.status == "disewa") {
            _uiState.value = CatalogUiState.Error("Barang yang sedang disewa tidak dapat dihapus.")
            return
        }

        viewModelScope.launch {
            _uiState.value = CatalogUiState.Loading
            val result = itemRepository.hapusItem(item.id)
            result.onSuccess {
                _uiState.value = CatalogUiState.Idle
                onSuccess()
            }.onFailure {
                _uiState.value = CatalogUiState.Error("Gagal menghapus barang, periksa koneksi internet.")
            }
        }
    }

    fun resetUiState() {
        _uiState.value = CatalogUiState.Idle
    }

    fun getFotoRepository(): FotoRepository = fotoRepository
}

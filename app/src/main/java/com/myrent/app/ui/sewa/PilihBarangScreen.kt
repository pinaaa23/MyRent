package com.myrent.app.ui.sewa

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myrent.app.data.items.Item
import com.myrent.app.data.rentals.DurationHelper
import com.myrent.app.data.rentals.RentalItem
import com.myrent.app.data.settings.StoreProfileDoc
import com.myrent.app.data.settings.StoreProfileRepository
import com.myrent.app.ui.components.AppBackground
import com.myrent.app.ui.katalog.CatalogContent
import com.myrent.app.ui.katalog.CatalogViewModel
import com.myrent.app.ui.screens.formatRupiah
import com.myrent.app.ui.theme.AccentGold
import com.myrent.app.ui.theme.DarkSurface
import com.myrent.app.ui.theme.DarkSurfaceVariant
import com.myrent.app.ui.theme.GoldBorderColor
import com.myrent.app.ui.theme.OnAccentGold
import com.myrent.app.ui.theme.TextPrimary
import com.myrent.app.ui.theme.TextSecondary

/**
 * Layar Penuh "Pilih Barang" dengan Chip Pilihan Durasi 1, 2, 3 & Pop-Up "Pilih Detail" (Ukuran, Varian, Jumlah)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PilihBarangScreen(
    catalogViewModel: CatalogViewModel,
    initialSelectedDurasi: Int = 1,
    initialSelectedRentalItems: List<RentalItem> = emptyList(),
    onBack: () -> Unit,
    onBarangDipilih: (selectedDurasi: Int, items: List<RentalItem>) -> Unit
) {
    val context = LocalContext.current
    val items by catalogViewModel.filteredItems.collectAsState()
    val kategoriList by catalogViewModel.kategoriList.collectAsState()
    val selectedKategori by catalogViewModel.selectedKategori.collectAsState()

    val storeProfileRepo = remember { StoreProfileRepository() }
    val storeProfile by storeProfileRepo.getStoreProfileFlow().collectAsState(StoreProfileDoc())
    val jamBatas = storeProfile.jamMaksimalPengembalian.ifEmpty { "18.30" }

    var selectedDurasi by remember { mutableIntStateOf(initialSelectedDurasi) }
    var searchQuery by remember { mutableStateOf("") }

    val selectedRentalItems = remember { mutableStateListOf<RentalItem>().apply { addAll(initialSelectedRentalItems) } }

    var itemForDetailSheet by remember { mutableStateOf<Item?>(null) }
    val detailSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Dapatkan harga sesuai durasi untuk setiap item
    val displayedItems = remember(items, searchQuery, selectedDurasi) {
        if (searchQuery.trim().isEmpty()) {
            items
        } else {
            val q = searchQuery.trim().lowercase()
            items.filter { it.nama.lowercase().contains(q) || it.kode.lowercase().contains(q) }
        }
    }

    AppBackground {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Pilih Barang (${selectedRentalItems.size}/10)", color = TextPrimary, fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = TextPrimary)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            },
            containerColor = Color.Transparent,
            bottomBar = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Button(
                        onClick = {
                            if (selectedRentalItems.isNotEmpty()) {
                                onBarangDipilih(selectedDurasi, selectedRentalItems.toList())
                            }
                        },
                        enabled = selectedRentalItems.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .height(52.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentGold,
                            contentColor = OnAccentGold,
                            disabledContainerColor = DarkSurfaceVariant,
                            disabledContentColor = TextSecondary
                        )
                    ) {
                        Text(
                            text = if (selectedRentalItems.isNotEmpty()) "Pilih (${selectedRentalItems.size} barang)" else "Pilih Barang",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selectedRentalItems.isNotEmpty()) OnAccentGold else TextSecondary
                        )
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // CHIP PILIHAN DURASI (Durasi 1 | Durasi 2 | Durasi 3)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Pilih Durasi Sewa:",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = AccentGold
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(1, 2, 3, 4, 5, 6)) { d ->
                            val isSelected = selectedDurasi == d
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedDurasi = d
                                    // Recalculate prices of selected items for new duration
                                    for (i in selectedRentalItems.indices) {
                                        val rItem = selectedRentalItems[i]
                                        val sourceItem = items.find { it.id == rItem.itemId }
                                        if (sourceItem != null) {
                                            val newPrice = DurationHelper.hargaUntukDurasi(sourceItem, d, rItem.varian)
                                            selectedRentalItems[i] = rItem.copy(hargaSatuan = newPrice)
                                        }
                                    }
                                },
                                label = { Text("Durasi $d") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AccentGold,
                                    selectedLabelColor = OnAccentGold,
                                    containerColor = DarkSurfaceVariant,
                                    labelColor = TextSecondary
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = DurationHelper.getDeskripsiDurasi(selectedDurasi, jamBatas),
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                CatalogContent(
                    items = displayedItems,
                    kategoriList = kategoriList,
                    selectedKategori = selectedKategori,
                    searchQuery = searchQuery,
                    onSearchQueryChanged = { searchQuery = it },
                    onKategoriSelected = { catalogViewModel.selectKategori(it) },
                    fotoRepository = catalogViewModel.getFotoRepository(),
                    isSelectMode = true,
                    selectedItemIds = selectedRentalItems.map { it.itemId }.toSet(),
                    onItemClick = { item ->
                        if (item.daftarUkuran.isNotEmpty() || item.adaPaketCelana) {
                            if (selectedRentalItems.size >= 10) {
                                Toast.makeText(context, "Maksimal 10 barang per transaksi sewa.", Toast.LENGTH_SHORT).show()
                            } else {
                                itemForDetailSheet = item
                            }
                        } else {
                            val existingIdx = selectedRentalItems.indexOfFirst { it.itemId == item.id }
                            if (existingIdx >= 0) {
                                selectedRentalItems.removeAt(existingIdx)
                            } else {
                                if (selectedRentalItems.size >= 10) {
                                    Toast.makeText(context, "Maksimal 10 barang per transaksi sewa.", Toast.LENGTH_SHORT).show()
                                } else {
                                    val price = DurationHelper.hargaUntukDurasi(item, selectedDurasi, "saja")
                                    val rentalItem = RentalItem(
                                        itemId = item.id,
                                        nama = item.nama,
                                        kode = item.kode,
                                        kategori = item.kategori,
                                        ukuran = "",
                                        varian = "saja",
                                        ukuranCelana = "",
                                        hargaSatuan = price,
                                        jumlah = 1,
                                        fotoBase64 = item.fotoBase64
                                    )
                                    selectedRentalItems.add(rentalItem)
                                }
                            }
                        }
                    }
                )
            }
        }
    }

    // POP-UP BOTTOM SHEET "PILIH DETAIL"
    if (itemForDetailSheet != null) {
        PilihDetailBottomSheet(
            sheetState = detailSheetState,
            item = itemForDetailSheet!!,
            selectedDurasi = selectedDurasi,
            onDismiss = { itemForDetailSheet = null },
            onAdd = { rentalItem ->
                selectedRentalItems.add(rentalItem)
                itemForDetailSheet = null
            }
        )
    }
}

/**
 * Bottom Sheet Pop-Up "Pilih Detail" (Ukuran, Varian, Ukuran Celana, & Stepper Jumlah)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PilihDetailBottomSheet(
    sheetState: SheetState,
    item: Item,
    selectedDurasi: Int,
    onDismiss: () -> Unit,
    onAdd: (RentalItem) -> Unit
) {
    var selectedUkuran by remember { mutableStateOf(item.daftarUkuran.firstOrNull() ?: "") }
    var selectedVarian by remember { mutableStateOf("saja") } // "saja" atau "paket"
    var inputUkuranCelana by remember { mutableStateOf("") }

    // Hitung sisa stok untuk ukuran terpilih jika hitungStok = true
    val currentMaxStok = remember(selectedUkuran, item) {
        if (!item.hitungStok) 999
        else if (selectedUkuran.isNotEmpty()) item.stokTersediaUkuran[selectedUkuran] ?: item.stokTersedia
        else item.stokTersedia
    }

    var jumlah by remember(currentMaxStok) { mutableIntStateOf(if (currentMaxStok > 0) 1 else 0) }

    val calculatedPrice = remember(selectedDurasi, selectedVarian, item) {
        DurationHelper.hargaUntukDurasi(item, selectedDurasi, selectedVarian)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = DarkSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            Text(
                text = "Pilih Detail - ${item.nama}",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )

            if (item.kode.isNotEmpty()) {
                Text("Kode: [${item.kode}]", fontSize = 12.sp, color = AccentGold, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 1. Pilihan Varian (Jas Saja vs Jas + Celana)
            if (item.adaPaketCelana) {
                Text("Pilih Paket / Varian:", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Spacer(modifier = Modifier.height(6.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val pSaja = DurationHelper.hargaUntukDurasi(item, selectedDurasi, "saja")
                    val pPaket = DurationHelper.hargaUntukDurasi(item, selectedDurasi, "paket")

                    FilterChip(
                        selected = selectedVarian == "saja",
                        onClick = { selectedVarian = "saja" },
                        label = { Text("Jas Saja (${formatRupiah(pSaja)})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentGold,
                            selectedLabelColor = OnAccentGold,
                            containerColor = DarkSurfaceVariant,
                            labelColor = TextSecondary
                        )
                    )

                    FilterChip(
                        selected = selectedVarian == "paket",
                        onClick = { selectedVarian = "paket" },
                        label = { Text("Jas + Celana (${formatRupiah(pPaket)})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentGold,
                            selectedLabelColor = OnAccentGold,
                            containerColor = DarkSurfaceVariant,
                            labelColor = TextSecondary
                        )
                    )
                }

                if (selectedVarian == "paket") {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = inputUkuranCelana,
                        onValueChange = { inputUkuranCelana = it },
                        label = { Text("Ukuran Celana (misal: 32)") },
                        placeholder = { Text("30 / 32 / 34") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AccentGold, unfocusedBorderColor = DarkSurfaceVariant,
                            focusedLabelColor = AccentGold, unfocusedLabelColor = TextSecondary,
                            focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
                        )
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
            }

            // 2. Chip Pilihan Ukuran
            if (item.daftarUkuran.isNotEmpty()) {
                Text("Pilih Ukuran:", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Spacer(modifier = Modifier.height(6.dp))

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(item.daftarUkuran) { u ->
                        val stokU = item.stokTersediaUkuran[u] ?: item.stokTersedia
                        val isAvailable = !item.hitungStok || stokU > 0
                        val isSelected = selectedUkuran == u

                        val labelText = if (item.hitungStok) "$u (sisa $stokU)" else u

                        FilterChip(
                            selected = isSelected,
                            enabled = isAvailable,
                            onClick = {
                                selectedUkuran = u
                                jumlah = 1
                            },
                            label = { Text(labelText) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentGold,
                                selectedLabelColor = OnAccentGold,
                                containerColor = DarkSurfaceVariant,
                                labelColor = TextSecondary,
                                disabledContainerColor = DarkSurfaceVariant,
                                disabledLabelColor = TextSecondary.copy(alpha = 0.4f)
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
            }

            // 3. Stepper Jumlah & Total Harga
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Jumlah Unit:", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Text(
                        text = "Harga: ${formatRupiah(calculatedPrice * jumlah)}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = AccentGold
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { if (jumlah > 1) jumlah-- },
                        enabled = jumlah > 1,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Filled.RemoveCircleOutline, contentDescription = "Kurangi", tint = if (jumlah > 1) AccentGold else TextSecondary)
                    }

                    Text("$jumlah", fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 16.sp, modifier = Modifier.padding(horizontal = 12.dp))

                    IconButton(
                        onClick = { if (jumlah < currentMaxStok) jumlah++ },
                        enabled = jumlah < currentMaxStok,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Filled.AddCircleOutline, contentDescription = "Tambah", tint = if (jumlah < currentMaxStok) AccentGold else TextSecondary)
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Tombol Tambahkan
            Button(
                onClick = {
                    val rentalItem = RentalItem(
                        itemId = item.id,
                        nama = item.nama,
                        kode = item.kode,
                        kategori = item.kategori,
                        ukuran = selectedUkuran,
                        varian = selectedVarian,
                        ukuranCelana = inputUkuranCelana.trim(),
                        hargaSatuan = calculatedPrice,
                        jumlah = jumlah,
                        fotoBase64 = item.fotoBase64
                    )
                    onAdd(rentalItem)
                },
                enabled = jumlah > 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = OnAccentGold)
            ) {
                Text("Tambahkan Ke Sewa", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = OnAccentGold)
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

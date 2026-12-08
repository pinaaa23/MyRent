package com.myrent.app.ui.sewa

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myrent.app.R
import com.myrent.app.data.customer.normalizeNoWa
import com.myrent.app.data.foto.FotoRepository
import com.myrent.app.data.items.ItemRepository
import com.myrent.app.data.rentals.DurationHelper
import com.myrent.app.data.rentals.Rental
import com.myrent.app.data.rentals.RentalItem
import com.myrent.app.data.settings.StoreProfileDoc
import com.myrent.app.data.settings.StoreProfileRepository
import com.myrent.app.ui.screens.formatDate
import com.myrent.app.ui.screens.formatRupiah
import com.myrent.app.ui.theme.AccentGold
import com.myrent.app.ui.theme.DarkSurface
import com.myrent.app.ui.theme.DarkSurfaceVariant
import com.myrent.app.ui.theme.GoldBorderColor
import com.myrent.app.ui.theme.OnAccentGold
import com.myrent.app.ui.theme.StatusRed
import com.myrent.app.ui.theme.TextPrimary
import com.myrent.app.ui.theme.TextSecondary
import java.util.Calendar

/**
 * Bottom Sheet Formulir "Sewa Baru" dengan Presisi Tanggal Otomatis & Hitung Ulang Harga per Durasi
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SewaBaruBottomSheet(
    sheetState: SheetState,
    viewModel: RentalViewModel,
    selectedDurasi: Int = 1,
    selectedRentalItems: List<RentalItem> = emptyList(),
    rentalToEdit: Rental? = null,
    fotoRepository: FotoRepository = FotoRepository(),
    onChangeItemRequested: (List<RentalItem>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isEditMode = rentalToEdit != null
    val uiState by viewModel.uiState.collectAsState()
    val isLoading = uiState is RentalUiState.Loading

    val customerList by viewModel.customerList.collectAsState()
    val draftForm by viewModel.draftForm.collectAsState()

    val itemRepo = remember { ItemRepository() }
    val catalogItems by itemRepo.getItemsFlow().collectAsState(initial = emptyList())

    val storeProfileRepo = remember { StoreProfileRepository() }
    val storeProfile by storeProfileRepo.getStoreProfileFlow().collectAsState(StoreProfileDoc())
    val jamBatas = storeProfile.jamMaksimalPengembalian.ifEmpty { "18.30" }

    val userDoc by viewModel.userDocState.collectAsState()
    val kasirNama = userDoc.nama.ifEmpty { "Admin MyRent" }

    // State Durasi (1, 2, atau 3)
    var durasi by remember(rentalToEdit) { mutableIntStateOf(rentalToEdit?.durasi ?: selectedDurasi) }

    var namaPenyewa by remember(rentalToEdit) { mutableStateOf(rentalToEdit?.namaPenyewa ?: draftForm.namaPenyewa) }
    var noWa by remember(rentalToEdit) { mutableStateOf(rentalToEdit?.noWa ?: draftForm.noWa) }
    var medsosPenyewa by remember(rentalToEdit) { mutableStateOf(rentalToEdit?.medsosPenyewa ?: draftForm.medsosPenyewa) }

    var showNamaSuggestions by remember { mutableStateOf(false) }
    var showWaSuggestions by remember { mutableStateOf(false) }

    // Aturan Tanggal Mulai: Selalu gunakan HARI INI (WIB 00:00) saat membuka form baru
    val initialStartMs = remember(rentalToEdit) {
        rentalToEdit?.tanggalMulai ?: DurationHelper.getTodayMsAsiaJakarta()
    }

    var tglMulaiMs by remember(rentalToEdit) { mutableStateOf(initialStartMs) }

    var statusSewa by remember(rentalToEdit, tglMulaiMs) {
        mutableStateOf(rentalToEdit?.status ?: if (tglMulaiMs > DurationHelper.getTodayMsAsiaJakarta() + (12 * 60 * 60 * 1000L)) "dipesan" else "berjalan")
    }

    // Tanggal kembali dihitung otomatis murni dari durasi (Durasi 1 = hari yang sama)
    val tglKembaliMs = remember(tglMulaiMs, durasi) {
        DurationHelper.tanggalKembaliDariDurasi(tglMulaiMs, durasi)
    }

    val lamaHariCalendar = remember(durasi) {
        if (durasi == 1) 1 else durasi
    }

    // Inisialisasi daftar barang yang disewa
    val rentedItemsList = remember(rentalToEdit, selectedRentalItems) {
        val list = mutableStateListOf<RentalItem>()
        if (rentalToEdit != null) {
            list.addAll(rentalToEdit.getItemsList())
        } else if (selectedRentalItems.isNotEmpty()) {
            list.addAll(selectedRentalItems)
        }
        list
    }

    // Hitung ulang harga satuan seluruh barang ketika durasi diganti
    LaunchedEffect(durasi, catalogItems) {
        if (!isEditMode && catalogItems.isNotEmpty()) {
            for (i in rentedItemsList.indices) {
                val rItem = rentedItemsList[i]
                val sourceItem = catalogItems.find { it.id == rItem.itemId }
                if (sourceItem != null) {
                    val newPrice = DurationHelper.hargaUntukDurasi(sourceItem, durasi, rItem.varian)
                    rentedItemsList[i] = rItem.copy(hargaSatuan = newPrice)
                }
            }
        }
    }

    // Hitung otomatis total biaya dari sum(hargaSatuan * jumlah)
    val calculatedTotal = remember(rentedItemsList.map { it.jumlah }, rentedItemsList.map { it.hargaSatuan }) {
        rentedItemsList.sumOf { it.hargaSatuan * it.jumlah.toLong() }
    }

    var hargaTotalText by remember(calculatedTotal, rentalToEdit) {
        mutableStateOf(if (rentalToEdit != null) rentalToEdit.hargaTotal.toString() else calculatedTotal.toString())
    }

    LaunchedEffect(calculatedTotal) {
        if (!isEditMode) {
            hargaTotalText = calculatedTotal.toString()
        }
    }

    var dpText by remember(rentalToEdit) {
        mutableStateOf(if (rentalToEdit != null && rentalToEdit.dp > 0L) rentalToEdit.dp.toString() else draftForm.dpText)
    }

    var catatan by remember(rentalToEdit) { mutableStateOf(rentalToEdit?.catatan ?: draftForm.catatan) }

    var showPaymentScreen by remember(rentalToEdit) { mutableStateOf(false) }
    var createdRentalForNota by remember(rentalToEdit) { mutableStateOf<Rental?>(null) }

    LaunchedEffect(Unit) {
        showPaymentScreen = false
        createdRentalForNota = null
    }

    fun saveFormToDraft() {
        viewModel.updateDraftForm(
            namaPenyewa = namaPenyewa,
            noWa = noWa,
            medsosPenyewa = medsosPenyewa,
            tglMulaiMs = tglMulaiMs,
            tglKembaliMs = tglKembaliMs,
            dpText = dpText,
            catatan = catatan
        )
    }

    val totalLong = hargaTotalText.toLongOrNull() ?: 0L
    val dpLong = dpText.toLongOrNull() ?: 0L
    val sisaLong = if (totalLong > dpLong) totalLong - dpLong else 0L

    val hasUnsetPriceItem = rentedItemsList.any { it.hargaSatuan <= 0L }

    val scrollState = rememberScrollState()

    val nameSuggestions = remember(namaPenyewa, customerList, showNamaSuggestions) {
        if (showNamaSuggestions && namaPenyewa.trim().isNotEmpty()) {
            customerList
                .filter { it.nama.contains(namaPenyewa, ignoreCase = true) }
                .distinctBy { it.nama.trim().lowercase() }
                .take(5)
        } else emptyList()
    }

    val waSuggestions = remember(noWa, customerList, showWaSuggestions) {
        if (showWaSuggestions && noWa.trim().isNotEmpty()) {
            val normInput = normalizeNoWa(noWa)
            customerList
                .filter { normalizeNoWa(it.noWa).contains(normInput) || it.noWa.contains(noWa) }
                .distinctBy { normalizeNoWa(it.noWa) }
                .take(5)
        } else emptyList()
    }

    if (createdRentalForNota != null) {
        NotaTransaksiDialog(
            rental = createdRentalForNota!!,
            kasirNama = kasirNama,
            cabangNama = userDoc.namaToko,
            cabangAlamat = userDoc.alamatToko,
            cabangNoWa = userDoc.noWaToko,
            viewModel = viewModel,
            onClose = {
                createdRentalForNota = null
                viewModel.clearDraftForm()
                onDismiss()
            }
        )
        return
    }

    if (showPaymentScreen) {
        val primaryName = rentedItemsList.firstOrNull()?.nama ?: "Barang Sewa"
        val displayName = if (rentedItemsList.size > 1) "$primaryName +${rentedItemsList.size - 1} lainnya" else primaryName
        val totalUnits = rentedItemsList.sumOf { it.jumlah }

        PembayaranScreen(
            totalBayar = dpLong,
            namaPenyewa = namaPenyewa,
            namaBarang = displayName,
            jumlahUnit = totalUnits,
            cabangNama = userDoc.namaToko.ifEmpty { "MYRENT STORE" },
            onBack = { showPaymentScreen = false },
            onKonfirmasiPembayaran = { metode ->
                if (isEditMode) {
                    viewModel.updateSewa(
                        rental = rentalToEdit!!.copy(durasi = durasi, items = rentedItemsList.toList()),
                        namaPenyewa = namaPenyewa,
                        noWa = noWa,
                        medsosPenyewa = medsosPenyewa,
                        tanggalMulai = tglMulaiMs,
                        tanggalKembali = tglKembaliMs,
                        lamaHari = lamaHariCalendar,
                        jumlah = totalUnits,
                        hargaTotal = totalLong,
                        dp = dpLong,
                        metodePembayaran = metode,
                        catatan = catatan,
                        onSuccess = {
                            showPaymentScreen = false
                            viewModel.clearDraftForm()
                            onDismiss()
                        }
                    )
                } else {
                    viewModel.prosesPembayaranDanSimpanSewa(
                        selectedItem = null,
                        namaPenyewa = namaPenyewa,
                        noWa = noWa,
                        medsosPenyewa = medsosPenyewa,
                        durasi = durasi,
                        statusSewa = statusSewa,
                        tanggalMulai = tglMulaiMs,
                        tanggalKembali = tglKembaliMs,
                        lamaHari = lamaHariCalendar,
                        jumlah = totalUnits,
                        hargaTotal = totalLong,
                        dp = dpLong,
                        metodePembayaran = metode,
                        catatan = catatan,
                        rentedItems = rentedItemsList.toList(),
                        onSuccess = { savedRental ->
                            showPaymentScreen = false
                            viewModel.clearDraftForm()
                            createdRentalForNota = savedRental
                        }
                    )
                }
            }
        )
        return
    }

    ModalBottomSheet(
        onDismissRequest = {
            viewModel.clearDraftForm()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = DarkSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            Text(
                text = if (isEditMode) stringResource(R.string.btn_edit_rental) else stringResource(R.string.title_add_rental),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (uiState is RentalUiState.Error) {
                Text(
                    text = (uiState as RentalUiState.Error).message,
                    color = StatusRed,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .padding(bottom = 12.dp)
                        .align(Alignment.CenterHorizontally)
                )
            }

            // CHIP PILIHAN DURASI DI ATAS FORM
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, GoldBorderColor),
                colors = CardDefaults.cardColors(containerColor = DarkSurfaceVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Durasi Sewa Terpilih:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = AccentGold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(1, 2, 3, 4, 5, 6)) { d ->
                            FilterChip(
                                selected = durasi == d,
                                onClick = { durasi = d },
                                label = { Text("Durasi $d") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AccentGold,
                                    selectedLabelColor = OnAccentGold,
                                    containerColor = DarkSurface,
                                    labelColor = TextSecondary
                                )
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = DurationHelper.getDeskripsiDurasi(durasi, jamBatas),
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // CHIP PILIHAN STATUS AWAL (Dipesan vs Berjalan)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, GoldBorderColor),
                colors = CardDefaults.cardColors(containerColor = DarkSurfaceVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Status Transaksi:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentGold
                        )
                        Text(
                            text = if (statusSewa == "dipesan") "Dipesan (Booking / Reservasi)" else "Berjalan (Langsung Ambil)",
                            fontSize = 11.sp,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = statusSewa == "dipesan",
                            onClick = { statusSewa = "dipesan" },
                            label = { Text("Dipesan") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentGold,
                                selectedLabelColor = OnAccentGold,
                                containerColor = DarkSurface,
                                labelColor = TextSecondary
                            )
                        )

                        FilterChip(
                            selected = statusSewa == "berjalan",
                            onClick = { statusSewa = "berjalan" },
                            label = { Text("Berjalan") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentGold,
                                selectedLabelColor = OnAccentGold,
                                containerColor = DarkSurface,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // BAGIAN "Barang yang disewa"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Barang yang disewa (${rentedItemsList.size})",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                if (!isEditMode) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                saveFormToDraft()
                                onChangeItemRequested(rentedItemsList.toList())
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("+ Tambah Barang", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AccentGold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (rentedItemsList.isEmpty()) {
                Text("Belum ada barang dipilih", fontSize = 13.sp, color = StatusRed)
            } else {
                rentedItemsList.forEachIndexed { index, rItem ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (rItem.hargaSatuan <= 0L) StatusRed else GoldBorderColor),
                        colors = CardDefaults.cardColors(containerColor = DarkSurfaceVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val bitmap = remember(rItem.fotoBase64) {
                                if (rItem.fotoBase64.isNotEmpty()) fotoRepository.base64ToBitmap(rItem.fotoBase64) else null
                            }
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(DarkSurface),
                                contentAlignment = Alignment.Center
                            ) {
                                if (bitmap != null) {
                                    Image(bitmap = bitmap.asImageBitmap(), contentDescription = rItem.nama, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                } else {
                                    Icon(Icons.Filled.Checkroom, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(24.dp))
                                }
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(rItem.getFormattedItemLine(), fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 13.sp, maxLines = 2)

                                if (rItem.hargaSatuan <= 0L) {
                                    Text("Harga durasi ini belum diatur", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StatusRed)
                                } else {
                                    Text("${formatRupiah(rItem.hargaSatuan)} / unit", fontSize = 11.sp, color = TextSecondary)
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        if (rItem.jumlah > 1) {
                                            rentedItemsList[index] = rItem.copy(jumlah = rItem.jumlah - 1)
                                        }
                                    },
                                    enabled = rItem.jumlah > 1,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Filled.RemoveCircleOutline, contentDescription = "Kurangi", tint = if (rItem.jumlah > 1) AccentGold else TextSecondary)
                                }

                                Text("${rItem.jumlah}", fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 6.dp))

                                IconButton(
                                    onClick = {
                                        rentedItemsList[index] = rItem.copy(jumlah = rItem.jumlah + 1)
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Filled.AddCircleOutline, contentDescription = "Tambah", tint = AccentGold)
                                }

                                if (!isEditMode) {
                                    IconButton(
                                        onClick = { rentedItemsList.removeAt(index) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Hapus", tint = StatusRed, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Nama Penyewa
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = namaPenyewa,
                    onValueChange = { input ->
                        namaPenyewa = input
                        saveFormToDraft()
                        showNamaSuggestions = true
                        viewModel.resetUiState()
                    },
                    label = { Text(stringResource(R.string.label_tenant_name)) },
                    placeholder = { Text("misal: Budi Santoso") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AccentGold, unfocusedBorderColor = DarkSurfaceVariant,
                        focusedLabelColor = AccentGold, unfocusedLabelColor = TextSecondary,
                        focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
                    )
                )

                if (nameSuggestions.isNotEmpty()) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 60.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurfaceVariant)
                    ) {
                        Column {
                            nameSuggestions.forEach { customer ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            namaPenyewa = customer.nama
                                            noWa = customer.noWa
                                            saveFormToDraft()
                                            showNamaSuggestions = false
                                        }
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.Person, contentDescription = null, tint = AccentGold, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(text = "${customer.nama} (${customer.noWa})", color = TextPrimary, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Nomor WA Penyewa
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = noWa,
                    onValueChange = { input ->
                        noWa = input.filter { it.isDigit() || it == '+' }
                        saveFormToDraft()
                        showWaSuggestions = true
                        viewModel.resetUiState()
                    },
                    label = { Text(stringResource(R.string.label_tenant_phone)) },
                    placeholder = { Text("08123456789") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AccentGold, unfocusedBorderColor = DarkSurfaceVariant,
                        focusedLabelColor = AccentGold, unfocusedLabelColor = TextSecondary,
                        focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
                    )
                )

                if (waSuggestions.isNotEmpty()) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 60.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurfaceVariant)
                    ) {
                        Column {
                            waSuggestions.forEach { customer ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            namaPenyewa = customer.nama
                                            noWa = customer.noWa
                                            saveFormToDraft()
                                            showWaSuggestions = false
                                        }
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.Person, contentDescription = null, tint = AccentGold, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(text = "${customer.nama} (${customer.noWa})", color = TextPrimary, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Media Sosial Konsumen (IG / TikTok / FB) (Opsional)
            OutlinedTextField(
                value = medsosPenyewa,
                onValueChange = { input ->
                    medsosPenyewa = input
                    saveFormToDraft()
                    viewModel.resetUiState()
                },
                label = { Text("Media Sosial Konsumen (IG / TikTok / FB) (opsional)") },
                placeholder = { Text("misal: @budi_santoso") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AccentGold, unfocusedBorderColor = DarkSurfaceVariant,
                    focusedLabelColor = AccentGold, unfocusedLabelColor = TextSecondary,
                    focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
                )
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Pemilih Tanggal Mulai & Kembali (Kembali otomatis murni dari durasi)
            Row(modifier = Modifier.fillMaxWidth()) {
                val calStartPicker = Calendar.getInstance().apply { timeInMillis = tglMulaiMs }
                val startDatePicker = DatePickerDialog(
                    context,
                    { _, y, m, d ->
                        val cal = Calendar.getInstance().apply {
                            set(y, m, d, 0, 0, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        tglMulaiMs = cal.timeInMillis
                        saveFormToDraft()
                    },
                    calStartPicker.get(Calendar.YEAR), calStartPicker.get(Calendar.MONTH), calStartPicker.get(Calendar.DAY_OF_MONTH)
                )

                OutlinedTextField(
                    value = formatDate(tglMulaiMs),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.label_start_date)) },
                    trailingIcon = {
                        IconButton(onClick = { startDatePicker.show() }) {
                            Icon(Icons.Filled.CalendarToday, contentDescription = "Tgl Mulai", tint = AccentGold)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp)
                        .clickable { startDatePicker.show() },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AccentGold, unfocusedBorderColor = DarkSurfaceVariant,
                        focusedLabelColor = AccentGold, unfocusedLabelColor = TextSecondary,
                        focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
                    )
                )

                OutlinedTextField(
                    value = formatDate(tglKembaliMs),
                    onValueChange = {},
                    readOnly = true,
                    enabled = false,
                    label = { Text("Tgl Kembali (Otomatis)") },
                    supportingText = { Text("Otomatis dari durasi", fontSize = 10.sp, color = AccentGold) },
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 6.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        disabledBorderColor = DarkSurfaceVariant,
                        disabledLabelColor = AccentGold,
                        disabledTextColor = AccentGold
                    )
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Total Biaya Sewa (Terhitung Otomatis / Read-Only)
            OutlinedTextField(
                value = formatRupiah(calculatedTotal),
                onValueChange = {},
                readOnly = true,
                enabled = false,
                label = { Text(stringResource(R.string.label_total_price)) },
                supportingText = { Text("Terhitung otomatis dari paket durasi barang", fontSize = 10.sp, color = AccentGold) },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    disabledBorderColor = DarkSurfaceVariant,
                    disabledLabelColor = AccentGold,
                    disabledTextColor = AccentGold
                )
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Input Uang Muka / DP
            OutlinedTextField(
                value = dpText,
                onValueChange = { input ->
                    dpText = input.filter { it.isDigit() }
                    saveFormToDraft()
                    viewModel.resetUiState()
                },
                label = { Text(stringResource(R.string.label_dp)) },
                placeholder = { Text("0") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AccentGold, unfocusedBorderColor = DarkSurfaceVariant,
                    focusedLabelColor = AccentGold, unfocusedLabelColor = TextSecondary,
                    focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
                )
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Sisa Pembayaran
            OutlinedTextField(
                value = formatRupiah(sisaLong),
                onValueChange = {},
                readOnly = true,
                enabled = false,
                label = { Text(stringResource(R.string.label_remaining_payment)) },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    disabledBorderColor = DarkSurfaceVariant,
                    disabledLabelColor = if (sisaLong == 0L) Color(0xFF6BCB77) else StatusRed,
                    disabledTextColor = if (sisaLong == 0L) Color(0xFF6BCB77) else StatusRed
                )
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Catatan / Jaminan Teks
            OutlinedTextField(
                value = catatan,
                onValueChange = { input ->
                    catatan = input
                    saveFormToDraft()
                },
                label = { Text("Catatan / Jaminan (Ukuran/KTP/dll)") },
                placeholder = { Text("misal: KTP / SIM / Kartu Pelajar") },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AccentGold, unfocusedBorderColor = DarkSurfaceVariant,
                    focusedLabelColor = AccentGold, unfocusedLabelColor = TextSecondary,
                    focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
                )
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Tombol Lanjut ke Pembayaran / Simpan
            Button(
                onClick = {
                    val dpVal = dpText.toLongOrNull() ?: 0L
                    val totalVal = calculatedTotal

                    if (rentedItemsList.isEmpty()) {
                        viewModel.setErrorMessage("Daftar barang yang disewa tidak boleh kosong.")
                        return@Button
                    }
                    if (hasUnsetPriceItem) {
                        viewModel.setErrorMessage("Terdapat barang yang harganya belum diatur untuk durasi ini. Silakan hapus barang tersebut atau ganti durasi.")
                        return@Button
                    }
                    if (namaPenyewa.trim().isEmpty() || noWa.trim().isEmpty()) {
                        viewModel.setErrorMessage("Nama dan Nomor WA penyewa wajib diisi.")
                        return@Button
                    }
                    if (dpVal < 0L) {
                        viewModel.setErrorMessage("Uang muka / DP tidak boleh negatif.")
                        return@Button
                    }
                    if (dpVal > totalVal) {
                        viewModel.setErrorMessage("Uang Muka / DP tidak boleh melebihi Total Biaya Sewa.")
                        return@Button
                    }

                    // Jika DP = 0: langsung simpan tanpa masuk ke layar pembayaran/QRIS
                    if (dpVal == 0L && !isEditMode) {
                        val totalUnits = rentedItemsList.sumOf { it.jumlah }

                        viewModel.prosesPembayaranDanSimpanSewa(
                            selectedItem = null,
                            namaPenyewa = namaPenyewa,
                            noWa = noWa,
                            medsosPenyewa = medsosPenyewa,
                            durasi = durasi,
                            tanggalMulai = tglMulaiMs,
                            tanggalKembali = tglKembaliMs,
                            lamaHari = lamaHariCalendar,
                            jumlah = totalUnits,
                            hargaTotal = totalVal,
                            dp = 0L,
                            metodePembayaran = "-",
                            catatan = catatan,
                            rentedItems = rentedItemsList.toList(),
                            onSuccess = { savedRental ->
                                viewModel.clearDraftForm()
                                createdRentalForNota = savedRental
                            }
                        )
                        return@Button
                    }

                    showPaymentScreen = true
                },
                enabled = !isLoading && !hasUnsetPriceItem,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentGold, contentColor = OnAccentGold,
                    disabledContainerColor = DarkSurfaceVariant, disabledContentColor = TextSecondary
                )
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), color = OnAccentGold, strokeWidth = 2.dp)
                } else {
                    Text(
                        text = if (dpLong > 0L) stringResource(R.string.btn_pay) else stringResource(R.string.btn_save),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnAccentGold
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

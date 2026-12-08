package com.myrent.app.ui.katalog

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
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
import com.myrent.app.data.items.HargaDurasiItem
import com.myrent.app.data.items.Item
import com.myrent.app.ui.theme.AccentGold
import com.myrent.app.ui.theme.DarkBackground
import com.myrent.app.ui.theme.DarkSurface
import com.myrent.app.ui.theme.DarkSurfaceVariant
import com.myrent.app.ui.theme.GoldBorderColor
import com.myrent.app.ui.theme.OnAccentGold
import com.myrent.app.ui.theme.TextPrimary
import com.myrent.app.ui.theme.TextSecondary

/**
 * Bottom Sheet Formulir Tambah dan Edit Barang
 * Urutan: foto, nama, kategori, kode, harga per durasi, ukuran, hitung stok, catatan, status.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemBottomSheet(
    sheetState: SheetState,
    viewModel: CatalogViewModel,
    itemToEdit: Item?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isEditMode = itemToEdit != null

    var nama by remember { mutableStateOf(itemToEdit?.nama ?: "") }
    var selectedKategoriNama by remember { mutableStateOf(itemToEdit?.kategori ?: "") }
    var kode by remember { mutableStateOf(itemToEdit?.kode ?: "") }

    // State Paket Harga per Durasi (Durasi 1, 2, 3)
    var adaPaketCelana by remember { mutableStateOf(itemToEdit?.adaPaketCelana ?: false) }

    var d1SajaText by remember { mutableStateOf(itemToEdit?.hargaDurasi?.get("1")?.saja?.let { if (it > 0) it.toString() else "" } ?: if (isEditMode && itemToEdit?.hargaSewa != null && itemToEdit.hargaSewa > 0) itemToEdit.hargaSewa.toString() else "") }
    var d1PaketText by remember { mutableStateOf(itemToEdit?.hargaDurasi?.get("1")?.paket?.toString() ?: "") }

    var d2SajaText by remember { mutableStateOf(itemToEdit?.hargaDurasi?.get("2")?.saja?.let { if (it > 0) it.toString() else "" } ?: "") }
    var d2PaketText by remember { mutableStateOf(itemToEdit?.hargaDurasi?.get("2")?.paket?.toString() ?: "") }

    var d3SajaText by remember { mutableStateOf(itemToEdit?.hargaDurasi?.get("3")?.saja?.let { if (it > 0) it.toString() else "" } ?: "") }
    var d3PaketText by remember { mutableStateOf(itemToEdit?.hargaDurasi?.get("3")?.paket?.toString() ?: "") }

    // State Ukuran
    val daftarUkuran = remember { mutableStateListOf<String>().apply { addAll(itemToEdit?.daftarUkuran ?: emptyList()) } }
    var inputUkuranBaru by remember { mutableStateOf("") }

    // State Hitung Stok (Default Bawaan BARU = False / Mati)
    var hitungStok by remember { mutableStateOf(itemToEdit?.hitungStok ?: false) }
    val stokUkuranMap = remember {
        mutableStateMapOf<String, String>().apply {
            if (itemToEdit?.stokUkuran?.isNotEmpty() == true) {
                itemToEdit.stokUkuran.forEach { (k, v) -> put(k, v.toString()) }
            } else if (isEditMode) {
                put("-", itemToEdit?.stok?.toString() ?: "1")
            }
        }
    }

    var catatan by remember { mutableStateOf(itemToEdit?.catatan ?: "") }
    var status by remember { mutableStateOf(itemToEdit?.status ?: "tersedia") }

    var selectedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var isKategoriDropdownExpanded by remember { mutableStateOf(false) }
    var isStatusDropdownExpanded by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showAddCategoryInlineDialog by remember { mutableStateOf(false) }
    var newCategoryInlineInput by remember { mutableStateOf("") }

    val kategoriList by viewModel.kategoriList.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    val isLoading = uiState is CatalogUiState.Loading

    LaunchedEffect(kategoriList) {
        if (selectedKategoriNama.isEmpty() && kategoriList.isNotEmpty()) {
            selectedKategoriNama = kategoriList.first().nama
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedPhotoUri = uri
        }
    }

    val scrollState = rememberScrollState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = DarkSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (isEditMode) stringResource(R.string.title_edit_item) else stringResource(R.string.title_add_item),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (uiState is CatalogUiState.Error) {
                Text(
                    text = (uiState as CatalogUiState.Error).message,
                    color = Color(0xFFFF6B6B),
                    fontSize = 14.sp,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }

            // 1. Pratinjau Foto & Photo Picker
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(DarkSurfaceVariant)
                    .clickable {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                val fotoRepo = viewModel.getFotoRepository()
                val bitmapFromBase64 = remember(itemToEdit?.fotoBase64) {
                    if (itemToEdit?.fotoBase64?.isNotEmpty() == true) {
                        fotoRepo.base64ToBitmap(itemToEdit.fotoBase64)
                    } else null
                }

                if (selectedPhotoUri != null) {
                    AsyncImageUriPreview(uri = selectedPhotoUri!!)
                } else if (bitmapFromBase64 != null) {
                    Image(
                        bitmap = bitmapFromBase64.asImageBitmap(),
                        contentDescription = "Foto Barang",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.PhotoCamera,
                            contentDescription = "Pilih Foto",
                            tint = AccentGold,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.btn_select_photo),
                            color = TextSecondary,
                            fontSize = 14.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 2. Nama Barang (Wajib)
            OutlinedTextField(
                value = nama,
                onValueChange = {
                    nama = it
                    viewModel.resetUiState()
                },
                label = { Text("Nama Barang *") },
                placeholder = { Text("misal: Jas Hitam Basic / Kamera DSLR") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AccentGold, unfocusedBorderColor = DarkSurfaceVariant,
                    focusedLabelColor = AccentGold, unfocusedLabelColor = TextSecondary,
                    focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
                )
            )

            Spacer(modifier = Modifier.height(12.dp))

            // 3. Kategori Barang (Dropdown + Inline Tambah)
            Box(modifier = Modifier.fillMaxWidth()) {
                val displayKategoriText = selectedKategoriNama.ifEmpty {
                    if (kategoriList.isEmpty()) "Belum ada kategori (Ketuk untuk tambah)" else "Pilih Kategori *"
                }

                OutlinedTextField(
                    value = displayKategoriText,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Kategori Barang *") },
                    trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = "Dropdown Kategori", tint = TextSecondary) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AccentGold, unfocusedBorderColor = DarkSurfaceVariant,
                        focusedLabelColor = AccentGold, unfocusedLabelColor = TextSecondary,
                        focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
                    )
                )

                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable {
                            if (kategoriList.isEmpty()) {
                                showAddCategoryInlineDialog = true
                            } else {
                                isKategoriDropdownExpanded = true
                            }
                        }
                )

                DropdownMenu(
                    expanded = isKategoriDropdownExpanded,
                    onDismissRequest = { isKategoriDropdownExpanded = false },
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .background(DarkSurface)
                ) {
                    kategoriList.forEach { kat ->
                        DropdownMenuItem(
                            text = { Text(text = kat.nama, color = TextPrimary) },
                            onClick = {
                                selectedKategoriNama = kat.nama
                                isKategoriDropdownExpanded = false
                                viewModel.resetUiState()
                            }
                        )
                    }

                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(imageVector = Icons.Filled.Add, contentDescription = "Tambah", tint = AccentGold, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(text = "+ Tambah Kategori Baru", color = AccentGold, fontWeight = FontWeight.Bold)
                            }
                        },
                        onClick = {
                            isKategoriDropdownExpanded = false
                            showAddCategoryInlineDialog = true
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 4. Kode Barang (Opsional)
            OutlinedTextField(
                value = kode,
                onValueChange = {
                    kode = it.uppercase()
                    viewModel.resetUiState()
                },
                label = { Text("Kode Barang (opsional)") },
                placeholder = { Text("misal: JAS-01 / CAM-02") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AccentGold, unfocusedBorderColor = DarkSurfaceVariant,
                    focusedLabelColor = AccentGold, unfocusedLabelColor = TextSecondary,
                    focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
                )
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 5. SEKSI HARGA SEWA PER DURASI (UI Intuitif & Jelas)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, GoldBorderColor),
                colors = CardDefaults.cardColors(containerColor = DarkSurfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Harga Sewa per Durasi",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )

                        Text(
                            text = "*Isi nominal Rp",
                            fontSize = 11.sp,
                            color = AccentGold,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Isi nominal harga sewa sesuai paket durasi. Kosongkan kolom jika durasi tidak tersedia.",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Saklar Paket Jas + Celana
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurface)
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
                                    text = "Barang ini memiliki varian paket (Jas + Celana)",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Nyalakan jika ada opsi harga khusus paket Jas + Celana",
                                    fontSize = 11.sp,
                                    color = TextSecondary
                                )
                            }

                            Switch(
                                checked = adaPaketCelana,
                                onCheckedChange = { adaPaketCelana = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = AccentGold, checkedTrackColor = DarkSurfaceVariant)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Block Durasi 1
                    DurasiPriceCard(
                        durasiBadge = "DURASI 1",
                        title = "Ambil & Kembali Hari yang Sama",
                        subtitle = "Pagi s/d Malam (maks 19.00 WIB)",
                        hasPaket = adaPaketCelana,
                        sajaValue = d1SajaText,
                        onSajaChange = { d1SajaText = it.filter { c -> c.isDigit() } },
                        paketValue = d1PaketText,
                        onPaketChange = { d1PaketText = it.filter { c -> c.isDigit() } }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Block Durasi 2
                    DurasiPriceCard(
                        durasiBadge = "DURASI 2",
                        title = "Ambil H-1, Kembali Hari H",
                        subtitle = "Maksimal pengembalian jam 19.00 WIB",
                        hasPaket = adaPaketCelana,
                        sajaValue = d2SajaText,
                        onSajaChange = { d2SajaText = it.filter { c -> c.isDigit() } },
                        paketValue = d2PaketText,
                        onPaketChange = { d2PaketText = it.filter { c -> c.isDigit() } }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Block Durasi 3
                    DurasiPriceCard(
                        durasiBadge = "DURASI 3",
                        title = "Ambil H-1, Kembali H+1",
                        subtitle = "Maksimal pengembalian jam 19.00 WIB",
                        hasPaket = adaPaketCelana,
                        sajaValue = d3SajaText,
                        onSajaChange = { d3SajaText = it.filter { c -> c.isDigit() } },
                        paketValue = d3PaketText,
                        onPaketChange = { d3PaketText = it.filter { c -> c.isDigit() } }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 6. SEKSI UKURAN (Opsional)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, GoldBorderColor),
                colors = CardDefaults.cardColors(containerColor = DarkSurfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Daftar Ukuran Barang (opsional)",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = inputUkuranBaru,
                            onValueChange = { inputUkuranBaru = it.uppercase() },
                            label = { Text("Tambah Ukuran") },
                            placeholder = { Text("S, M, 39, XL") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = AccentGold, unfocusedBorderColor = DarkSurface,
                                focusedLabelColor = AccentGold, unfocusedLabelColor = TextSecondary,
                                focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
                            )
                        )

                        Button(
                            onClick = {
                                val u = inputUkuranBaru.trim().uppercase()
                                if (u.isNotEmpty() && !daftarUkuran.contains(u)) {
                                    daftarUkuran.add(u)
                                    inputUkuranBaru = ""
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = OnAccentGold)
                        ) {
                            Text("+ Tambah")
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Tombol Cepat S, M, L, XL
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(onClick = {
                            listOf("S", "M", "L", "XL").forEach {
                                if (!daftarUkuran.contains(it)) daftarUkuran.add(it)
                            }
                        }) {
                            Text("+ Tambah S, M, L, XL", fontSize = 12.sp, color = AccentGold, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (daftarUkuran.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            daftarUkuran.forEachIndexed { idx, u ->
                                Card(
                                    shape = RoundedCornerShape(20.dp),
                                    colors = CardDefaults.cardColors(containerColor = DarkSurface)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(u, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Hapus Ukuran",
                                            tint = Color(0xFFFF6B6B),
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clickable {
                                                    daftarUkuran.removeAt(idx)
                                                    stokUkuranMap.remove(u)
                                                }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 7. SEKSI SAKLAR "HITUNG STOK" (Default Bawaan = False)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, GoldBorderColor),
                colors = CardDefaults.cardColors(containerColor = DarkSurfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Hitung stok barang",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            Text(
                                text = if (hitungStok) "Stok dihitung per ukuran/unit" else "Barang selalu tersedia, stok tidak dihitung.",
                                fontSize = 12.sp,
                                color = TextSecondary
                            )
                        }

                        Switch(
                            checked = hitungStok,
                            onCheckedChange = { hitungStok = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = AccentGold, checkedTrackColor = DarkSurface)
                        )
                    }

                    if (hitungStok) {
                        Spacer(modifier = Modifier.height(12.dp))

                        if (daftarUkuran.isEmpty()) {
                            // Single Stok Input tanpa ukuran
                            val singleVal = stokUkuranMap["-"] ?: "1"
                            OutlinedTextField(
                                value = singleVal,
                                onValueChange = { input ->
                                    stokUkuranMap["-"] = input.filter { it.isDigit() }
                                },
                                label = { Text("Jumlah Total Stok") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = AccentGold, unfocusedBorderColor = DarkSurface,
                                    focusedLabelColor = AccentGold, unfocusedLabelColor = TextSecondary,
                                    focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
                                )
                            )
                        } else {
                            // Input stok per ukuran
                            Text("Jumlah Stok per Ukuran:", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                            Spacer(modifier = Modifier.height(6.dp))
                            daftarUkuran.forEach { u ->
                                val uVal = stokUkuranMap[u] ?: "1"
                                OutlinedTextField(
                                    value = uVal,
                                    onValueChange = { input ->
                                        stokUkuranMap[u] = input.filter { it.isDigit() }
                                    },
                                    label = { Text("Stok Ukuran $u") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = AccentGold, unfocusedBorderColor = DarkSurface,
                                        focusedLabelColor = AccentGold, unfocusedLabelColor = TextSecondary,
                                        focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
                                    )
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 8. Status Barang
            if (status == "disewa") {
                OutlinedTextField(
                    value = stringResource(R.string.rented_status_warning),
                    onValueChange = {},
                    readOnly = true,
                    enabled = false,
                    label = { Text(stringResource(R.string.label_item_status)) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        disabledBorderColor = DarkSurfaceVariant,
                        disabledLabelColor = AccentGold,
                        disabledTextColor = AccentGold
                    )
                )
            } else {
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = if (status == "perbaikan") stringResource(R.string.status_maintenance) else stringResource(R.string.status_available),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.label_item_status)) },
                        trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = "Dropdown Status", tint = TextSecondary) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AccentGold, unfocusedBorderColor = DarkSurfaceVariant,
                            focusedLabelColor = AccentGold, unfocusedLabelColor = TextSecondary,
                            focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
                        )
                    )

                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable { isStatusDropdownExpanded = true }
                    )

                    DropdownMenu(
                        expanded = isStatusDropdownExpanded,
                        onDismissRequest = { isStatusDropdownExpanded = false },
                        modifier = Modifier.background(DarkSurface)
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.status_available), color = TextPrimary) },
                            onClick = {
                                status = "tersedia"
                                isStatusDropdownExpanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.status_maintenance), color = TextPrimary) },
                            onClick = {
                                status = "perbaikan"
                                isStatusDropdownExpanded = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 9. Catatan / Deskripsi Barang
            OutlinedTextField(
                value = catatan,
                onValueChange = { catatan = it },
                label = { Text("Catatan / Syarat Sewa (opsional)") },
                placeholder = { Text("misal: KTP / SIM / Kartu Pelajar") },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AccentGold, unfocusedBorderColor = DarkSurfaceVariant,
                    focusedLabelColor = AccentGold, unfocusedLabelColor = TextSecondary,
                    focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
                )
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Tombol Simpan
            Button(
                onClick = {
                    val d1Saja = d1SajaText.toLongOrNull() ?: 0L
                    val d1Paket = d1PaketText.toLongOrNull()

                    val d2Saja = d2SajaText.toLongOrNull() ?: 0L
                    val d2Paket = d2PaketText.toLongOrNull()

                    val d3Saja = d3SajaText.toLongOrNull() ?: 0L
                    val d3Paket = d3PaketText.toLongOrNull()

                    val durasiMap = mutableMapOf<String, HargaDurasiItem>()
                    if (d1Saja > 0L || (d1Paket != null && d1Paket > 0L)) {
                        durasiMap["1"] = HargaDurasiItem(saja = d1Saja, paket = if (adaPaketCelana) d1Paket else null)
                    }
                    if (d2Saja > 0L || (d2Paket != null && d2Paket > 0L)) {
                        durasiMap["2"] = HargaDurasiItem(saja = d2Saja, paket = if (adaPaketCelana) d2Paket else null)
                    }
                    if (d3Saja > 0L || (d3Paket != null && d3Paket > 0L)) {
                        durasiMap["3"] = HargaDurasiItem(saja = d3Saja, paket = if (adaPaketCelana) d3Paket else null)
                    }

                    val finalStokMap = mutableMapOf<String, Int>()
                    if (hitungStok) {
                        if (daftarUkuran.isEmpty()) {
                            finalStokMap["-"] = stokUkuranMap["-"]?.toIntOrNull() ?: 1
                        } else {
                            daftarUkuran.forEach { u ->
                                finalStokMap[u] = stokUkuranMap[u]?.toIntOrNull() ?: 1
                            }
                        }
                    }

                    viewModel.simpanItem(
                        id = itemToEdit?.id ?: "",
                        nama = nama,
                        kategori = selectedKategoriNama,
                        kode = kode,
                        hargaDurasi = durasiMap,
                        adaPaketCelana = adaPaketCelana,
                        daftarUkuran = daftarUkuran.toList(),
                        hitungStok = hitungStok,
                        stokUkuran = finalStokMap,
                        hargaSewaLegacy = d1Saja,
                        fotoBase64Existing = itemToEdit?.fotoBase64 ?: "",
                        newPhotoUri = selectedPhotoUri,
                        status = status,
                        catatan = catatan,
                        context = context,
                        onSuccess = onDismiss
                    )
                },
                enabled = !isLoading,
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
                        text = stringResource(R.string.btn_save),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnAccentGold
                    )
                }
            }

            // Tombol Hapus saat mode edit
            if (isEditMode) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { showDeleteConfirmDialog = true },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFFFF6B6B)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF6B6B))
                ) {
                    Icon(imageVector = Icons.Filled.Delete, contentDescription = "Hapus", modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.btn_delete), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }

    // Dialog Tambah Kategori Langsung (Inline)
    if (showAddCategoryInlineDialog) {
        AlertDialog(
            onDismissRequest = { showAddCategoryInlineDialog = false },
            title = { Text("Tambah Kategori Baru", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Masukkan nama kategori barang baru yang ingin ditambahkan:", color = TextSecondary, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = newCategoryInlineInput,
                        onValueChange = { newCategoryInlineInput = it },
                        label = { Text("Nama Kategori Baru") },
                        placeholder = { Text("misal: Kamera, Gaun, Camp") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AccentGold, unfocusedBorderColor = DarkSurfaceVariant,
                            focusedLabelColor = AccentGold, unfocusedLabelColor = TextSecondary,
                            focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val input = newCategoryInlineInput.trim()
                        if (input.isNotEmpty()) {
                            viewModel.tambahKategoriInline(input) { addedCat ->
                                selectedKategoriNama = addedCat
                                newCategoryInlineInput = ""
                                showAddCategoryInlineDialog = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = OnAccentGold)
                ) {
                    Text("Tambah", fontWeight = FontWeight.Bold, color = OnAccentGold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddCategoryInlineDialog = false }) {
                    Text("Batal", color = TextSecondary)
                }
            },
            containerColor = DarkSurface
        )
    }

    // Dialog Konfirmasi Hapus Barang
    if (showDeleteConfirmDialog && itemToEdit != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text(stringResource(R.string.confirm_delete_item_title), color = TextPrimary) },
            text = { Text(text = stringResource(R.string.confirm_delete_item_msg, itemToEdit.nama), color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirmDialog = false
                    viewModel.hapusItem(itemToEdit, onSuccess = onDismiss)
                }) {
                    Text(stringResource(R.string.btn_delete), color = Color(0xFFFF6B6B), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text(stringResource(R.string.btn_cancel), color = TextSecondary)
                }
            },
            containerColor = DarkSurface
        )
    }
}

/**
 * Kartu Input Harga per Durasi yang Sangat Intuitif
 */
@Composable
fun DurasiPriceCard(
    durasiBadge: String,
    title: String,
    subtitle: String,
    hasPaket: Boolean,
    sajaValue: String,
    onSajaChange: (String) -> Unit,
    paketValue: String,
    onPaketChange: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        border = BorderStroke(1.dp, GoldBorderColor)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(AccentGold)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(durasiBadge, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = OnAccentGold)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Text(subtitle, fontSize = 10.sp, color = TextSecondary)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = sajaValue,
                    onValueChange = onSajaChange,
                    label = { Text(if (hasPaket) "Jas Saja (Rp)" else "Harga Sewa (Rp)") },
                    placeholder = { Text("cth: 40000") },
                    prefix = { Text("Rp ", color = AccentGold, fontWeight = FontWeight.Bold) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f).padding(end = if (hasPaket) 4.dp else 0.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AccentGold, unfocusedBorderColor = DarkSurfaceVariant,
                        focusedLabelColor = AccentGold, unfocusedLabelColor = TextSecondary,
                        focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
                    )
                )

                if (hasPaket) {
                    OutlinedTextField(
                        value = paketValue,
                        onValueChange = onPaketChange,
                        label = { Text("Jas + Celana (Rp)") },
                        placeholder = { Text("cth: 75000") },
                        prefix = { Text("Rp ", color = AccentGold, fontWeight = FontWeight.Bold) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f).padding(start = 4.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AccentGold, unfocusedBorderColor = DarkSurfaceVariant,
                            focusedLabelColor = AccentGold, unfocusedLabelColor = TextSecondary,
                            focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
                        )
                    )
                }
            }
        }
    }
}

/**
 * Komponen pembantu untuk menampilkan preview gambar dari Local Uri
 */
@Composable
fun AsyncImageUriPreview(uri: Uri) {
    val context = LocalContext.current
    val bitmap = remember(uri) {
        try {
            val inputStream = context.contentResolver.openInputStream(uri)
            val b = BitmapFactory.decodeStream(inputStream)
            inputStream?.close()
            b
        } catch (e: Exception) {
            null
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "Foto Barang Baru",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

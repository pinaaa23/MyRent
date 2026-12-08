package com.myrent.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.myrent.app.R
import com.myrent.app.data.rentals.Rental
import com.myrent.app.data.settings.StoreProfileDoc
import com.myrent.app.data.settings.StoreProfileRepository
import com.myrent.app.ui.components.AppBackground
import com.myrent.app.ui.report.PeriodType
import com.myrent.app.ui.report.ReportBarChart
import com.myrent.app.ui.report.ReportViewModel
import com.myrent.app.ui.theme.AccentGold
import com.myrent.app.ui.theme.DarkSurface
import com.myrent.app.ui.theme.DarkSurfaceVariant
import com.myrent.app.ui.theme.GoldBorderColor
import com.myrent.app.ui.theme.OnAccentGold
import com.myrent.app.ui.theme.StatusGreen
import com.myrent.app.ui.theme.StatusRed
import com.myrent.app.ui.theme.TextPrimary
import com.myrent.app.ui.theme.TextSecondary

/**
 * Layar Laporan Omzet & Statistik dengan 1 Tombol Utama "Laporan & Spreadsheet" dan Kalender Kustom
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen(
    reportViewModel: ReportViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by reportViewModel.uiState.collectAsState()
    val userDoc by reportViewModel.userDocState.collectAsState()
    val scrollState = rememberScrollState()

    val storeProfileRepo = remember { StoreProfileRepository() }
    val storeProfile by storeProfileRepo.getStoreProfileFlow().collectAsState(StoreProfileDoc())

    var showMainOptionsDialog by remember { mutableStateOf(false) }
    var showExportMainDialog by remember { mutableStateOf(false) }
    var showExportPeriodDialog by remember { mutableStateOf(false) }
    var showDatePickerDialog by remember { mutableStateOf(false) }
    var showNoSpreadsheetDialog by remember { mutableStateOf(false) }

    fun openSpreadsheetOrShowDialog() {
        val url = storeProfile.spreadsheetUrl.trim()
        if (url.isNotEmpty()) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                context.startActivity(intent)
            } catch (e: Exception) {
                Toast.makeText(context, "Gagal membuka tautan Spreadsheet", Toast.LENGTH_SHORT).show()
            }
        } else {
            showNoSpreadsheetDialog = true
        }
    }

    AppBackground {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent
        ) { innerPadding ->
            if (uiState.isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = AccentGold)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Memuat data laporan...", color = TextSecondary, fontSize = 14.sp)
                    }
                }
                return@Scaffold
            }

            if (uiState.errorMessage != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = uiState.errorMessage!!,
                            color = StatusRed,
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = { reportViewModel.loadReportData() },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = OnAccentGold)
                        ) {
                            Icon(imageVector = Icons.Filled.Refresh, contentDescription = "Coba lagi")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Coba lagi", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                return@Scaffold
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(scrollState)
                    .padding(bottom = 80.dp)
            ) {
                // Header Baris Judul & 1 Tombol Utama Rapi "Laporan & Spreadsheet"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(id = R.string.nav_report),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )

                    Button(
                        onClick = { showMainOptionsDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = OnAccentGold)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.TableChart,
                            contentDescription = "Laporan & Spreadsheet",
                            tint = OnAccentGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Laporan & Spreadsheet",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnAccentGold
                        )
                    }
                }

                // Filter Periode (Hari, Minggu, Bulan, Tahun)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val periodOptions = listOf(
                        PeriodType.HARI to "Hari",
                        PeriodType.MINGGU to "Minggu",
                        PeriodType.BULAN to "Bulan",
                        PeriodType.TAHUN to "Tahun"
                    )

                    items(periodOptions) { (pType, pLabel) ->
                        val isSelected = uiState.selectedPeriodType == pType
                        FilterChip(
                            selected = isSelected,
                            onClick = { reportViewModel.selectPeriodType(pType) },
                            label = { Text(pLabel) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentGold,
                                selectedLabelColor = OnAccentGold,
                                containerColor = DarkSurfaceVariant,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Filter Metode Pembayaran (Semua, Tunai, Non-Tunai)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val methodOptions = listOf(
                        "Semua" to "Semua Metode",
                        "TUNAI" to "Tunai",
                        "NON_TUNAI" to "Non-Tunai"
                    )

                    items(methodOptions) { (mValue, mLabel) ->
                        val isSelected = uiState.selectedMethodFilter == mValue
                        FilterChip(
                            selected = isSelected,
                            onClick = { reportViewModel.selectMethodFilter(mValue) },
                            label = { Text(mLabel) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentGold,
                                selectedLabelColor = OnAccentGold,
                                containerColor = DarkSurfaceVariant,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, GoldBorderColor),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { reportViewModel.navigatePeriodOffset(-1) }) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Sebelumnya", tint = TextPrimary)
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = uiState.periodRange?.displayText ?: "",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )

                            if (uiState.periodRange != null && !uiState.periodRange!!.isCurrentPeriod) {
                                Text(
                                    text = uiState.periodRange!!.currentButtonText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AccentGold,
                                    modifier = Modifier
                                        .clickable { reportViewModel.resetToCurrentPeriod() }
                                        .padding(top = 2.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = { reportViewModel.navigatePeriodOffset(1) },
                            enabled = uiState.periodRange != null && !uiState.periodRange!!.isCurrentPeriod
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Berikutnya",
                                tint = if (uiState.periodRange != null && !uiState.periodRange!!.isCurrentPeriod) TextPrimary else TextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Kartu Utama Omzet Kotor (Dapat diketuk untuk membuka Google Spreadsheet)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable { openSpreadsheetOrShowDialog() },
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, GoldBorderColor),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.TableChart, contentDescription = "Spreadsheet", tint = Color(0xFF2E7D32), modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Omzet Kotor (Ketuk untuk buka Spreadsheet Toko)", fontSize = 13.sp, color = TextSecondary)
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = formatRupiah(uiState.omzetKotor),
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentGold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Total biaya sewa transaksi pada periode ini",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatSubCard(
                                label = "Transaksi",
                                value = "${uiState.totalTransaksi}",
                                valueColor = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )

                            StatSubCard(
                                label = "Sudah Diterima",
                                value = formatRupiah(uiState.sudahDiterima),
                                valueColor = StatusGreen,
                                modifier = Modifier.weight(1.2f)
                            )

                            StatSubCard(
                                label = "Belum Dibayar",
                                value = formatRupiah(uiState.belumDibayar),
                                valueColor = StatusRed,
                                modifier = Modifier.weight(1.2f)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Rincian Kecil Tunai vs Non-Tunai Diterima
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(DarkSurfaceVariant)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Tunai: ${formatRupiah(uiState.sudahDiterimaTunai)}",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                            Text(
                                text = "Non-Tunai: ${formatRupiah(uiState.sudahDiterimaNonTunai)}",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                            Text(
                                text = "Total: ${formatRupiah(uiState.sudahDiterimaTunai + uiState.sudahDiterimaNonTunai)}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = AccentGold
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "*Keterangan: Belum dibayar tidak dipengaruhi filter metode karena belum ada pembayaran.",
                            fontSize = 10.sp,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    ReportBarChart(
                        bars = uiState.chartBars,
                        selectedIndex = uiState.selectedBarIndex,
                        onBarSelected = { reportViewModel.selectBar(it) }
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                SectionTitle("Barang Paling Sering Disewa (Top 5)")

                if (uiState.topItems.isEmpty()) {
                    EmptySectionMessage("Belum ada transaksi pada periode ini.")
                } else {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, GoldBorderColor),
                        colors = CardDefaults.cardColors(containerColor = DarkSurface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            uiState.topItems.forEachIndexed { index, item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${index + 1}. ${item.namaBarang}",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "${item.jumlahSewaCount}x disewa",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AccentGold
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                SectionTitle("Omzet per Kategori")

                if (uiState.categoryStats.isEmpty()) {
                    EmptySectionMessage("Belum ada transaksi pada periode ini.")
                } else {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, GoldBorderColor),
                        colors = CardDefaults.cardColors(containerColor = DarkSurface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            uiState.categoryStats.forEach { cat ->
                                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(cat.namaKategori, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                                        Text(formatRupiah(cat.totalOmzet), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AccentGold)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    LinearProgressIndicator(
                                        progress = { cat.proportion },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp)),
                                        color = AccentGold,
                                        trackColor = DarkSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Daftar Transaksi (${uiState.allRentalsInPeriod.size})",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )

                    if (uiState.allRentalsInPeriod.size > 10) {
                        TextButton(onClick = { reportViewModel.setShowAllRentalsDialog(true) }) {
                            Text("Lihat semua", color = AccentGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (uiState.recentRentals.isEmpty()) {
                    EmptySectionMessage("Belum ada transaksi pada periode ini.")
                } else {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.recentRentals.forEach { rental ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, GoldBorderColor),
                                colors = CardDefaults.cardColors(containerColor = DarkSurface)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rental.getNamaDisplay(), fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 14.sp)
                                        Text("${rental.namaPenyewa} • ${formatDate(rental.dibuatPada)}", color = TextSecondary, fontSize = 12.sp)
                                    }
                                    Text(formatRupiah(rental.hargaTotal), fontWeight = FontWeight.Bold, color = AccentGold, fontSize = 14.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // DIALOG UTAMA: Akses Laporan & Spreadsheet
    if (showMainOptionsDialog) {
        AlertDialog(
            onDismissRequest = { showMainOptionsDialog = false },
            title = { Text("Akses Laporan & Spreadsheet", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Pilih jenis laporan yang ingin dibuka atau diunduh:", color = TextSecondary, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = {
                            showMainOptionsDialog = false
                            openSpreadsheetOrShowDialog()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32), contentColor = Color.White)
                    ) {
                        Icon(imageVector = Icons.Filled.TableChart, contentDescription = "Spreadsheet", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("1. Buka Google Spreadsheet (Cloud)", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            showMainOptionsDialog = false
                            showExportMainDialog = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant, contentColor = TextPrimary)
                    ) {
                        Icon(imageVector = Icons.Filled.FileDownload, contentDescription = "Excel", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("2. Unduh File Excel (.xlsx)", fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showMainOptionsDialog = false }) {
                    Text("Batal", color = TextSecondary)
                }
            },
            containerColor = DarkSurface
        )
    }

    // DIALOG PEMBERITAHUAN JIKA SPREADSHEET BELUM DIKONFIGURASI OLEH ADMIN
    if (showNoSpreadsheetDialog) {
        AlertDialog(
            onDismissRequest = { showNoSpreadsheetDialog = false },
            title = { Text("Link Spreadsheet Belum Dikonfigurasi", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "Link Google Spreadsheet resmi untuk toko Anda belum dibuat atau dimasukkan ke database. Silakan hubungi Admin MyRent agar dibuatkan link dan dimasukkan ke database toko Anda.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showNoSpreadsheetDialog = false
                        try {
                            val adminWa = "6285174457210"
                            val msg = "Halo Admin MyRent, saya mau minta pembuatan/konfigurasi link Google Spreadsheet resmi untuk toko saya (${userDoc.namaToko}). Terima kasih."
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$adminWa?text=${Uri.encode(msg)}"))
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            Toast.makeText(context, "Gagal membuka WhatsApp Admin", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = OnAccentGold)
                ) {
                    Text("Hubungi Admin WA", fontWeight = FontWeight.Bold, color = OnAccentGold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNoSpreadsheetDialog = false }) {
                    Text("Batal", color = TextSecondary)
                }
            },
            containerColor = DarkSurface
        )
    }

    // DIALOG 1: Pilihan Jenis Export (Laporan Periode Ini vs Arsip Riwayat)
    if (showExportMainDialog) {
        AlertDialog(
            onDismissRequest = { showExportMainDialog = false },
            title = { Text("Unduh File Excel Laporan", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Pilih jenis file Excel (.xlsx) yang ingin diunduh:", color = TextSecondary, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = {
                            showExportMainDialog = false
                            showExportPeriodDialog = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant, contentColor = TextPrimary)
                    ) {
                        Text("1. Laporan Periode / Tanggal Spesifik", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            showExportMainDialog = false
                            reportViewModel.exportArsipRiwayat(context)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant, contentColor = TextPrimary)
                    ) {
                        Text("2. Arsip Riwayat (Semua Sewa)", fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showExportMainDialog = false }) {
                    Text("Batal", color = TextSecondary)
                }
            },
            containerColor = DarkSurface
        )
    }

    // DIALOG 2: Pilihan Jenis Periode Laporan (Hari Ini, Kemarin, Bulan Ini, Kalender Kustom)
    if (showExportPeriodDialog) {
        AlertDialog(
            onDismissRequest = { showExportPeriodDialog = false },
            title = { Text("Pilih Periode Export Excel", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Pilih tanggal laporan yang ingin diunduh:", color = TextSecondary, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = {
                            showExportPeriodDialog = false
                            reportViewModel.exportReportForPeriod(context, PeriodType.HARI)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = OnAccentGold)
                    ) {
                        Text("Hari Ini (${formatDate(System.currentTimeMillis())})", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            showExportPeriodDialog = false
                            reportViewModel.exportReportForYesterday(context)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant, contentColor = TextPrimary)
                    ) {
                        Text("Kemarin", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            showExportPeriodDialog = false
                            reportViewModel.exportReportForPeriod(context, PeriodType.BULAN)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant, contentColor = TextPrimary)
                    ) {
                        Text("Bulan Ini", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            showExportPeriodDialog = false
                            showDatePickerDialog = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, GoldBorderColor),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AccentGold)
                    ) {
                        Text("Pilih Tanggal dari Kalender...", fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showExportPeriodDialog = false }) {
                    Text("Batal", color = TextSecondary)
                }
            },
            containerColor = DarkSurface
        )
    }

    // DIALOG KALENDER KUSTOM: Pilihan Tanggal Bebas
    if (showDatePickerDialog) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePickerDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedMs = datePickerState.selectedDateMillis
                        if (selectedMs != null) {
                            showDatePickerDialog = false
                            reportViewModel.exportReportForCustomDate(context, selectedMs)
                        }
                    }
                ) {
                    Text("Unduh Excel 1 Sheet", color = AccentGold, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePickerDialog = false }) {
                    Text("Batal", color = TextSecondary)
                }
            },
            colors = DatePickerDefaults.colors(containerColor = DarkSurface)
        ) {
            DatePicker(
                state = datePickerState,
                colors = DatePickerDefaults.colors(
                    containerColor = DarkSurface,
                    selectedDayContainerColor = AccentGold,
                    selectedDayContentColor = OnAccentGold,
                    todayDateBorderColor = AccentGold
                )
            )
        }
    }

    if (uiState.showAllRentalsDialog) {
        AllRentalsDialog(
            rentals = uiState.allRentalsInPeriod,
            onDismiss = { reportViewModel.setShowAllRentalsDialog(false) }
        )
    }
}

@Composable
fun StatSubCard(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(DarkSurfaceVariant)
            .padding(10.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, fontSize = 11.sp, color = TextSecondary, textAlign = TextAlign.Center)
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = valueColor, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun SectionTitle(title: String) {
    Text(
        text = title,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        color = TextPrimary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
    )
}

@Composable
fun EmptySectionMessage(msg: String) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, GoldBorderColor),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(msg, color = TextSecondary, fontSize = 14.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun AllRentalsDialog(
    rentals: List<Rental>,
    onDismiss: () -> Unit
) {
    val scrollState = rememberScrollState()

    Card(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, GoldBorderColor),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Semua Transaksi (${rentals.size})",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                TextButton(onClick = onDismiss) {
                    Text("Tutup", color = AccentGold, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rentals.forEach { rental ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, GoldBorderColor),
                        colors = CardDefaults.cardColors(containerColor = DarkSurfaceVariant)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(rental.getNamaDisplay(), fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 14.sp)
                                Text(formatRupiah(rental.hargaTotal), fontWeight = FontWeight.Bold, color = AccentGold, fontSize = 14.sp)
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text("${rental.namaPenyewa} (${rental.noWa})", color = TextSecondary, fontSize = 12.sp)
                            Text("${formatDate(rental.dibuatPada)} • ${rental.lamaHari} Hari", color = TextSecondary, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

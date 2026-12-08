package com.myrent.app.data.settings

/**
 * Model data profil toko yang disimpan di Firestore ("toko/{uid}/pengaturan/profil")
 * Mendukung Link Google Spreadsheet Resmi Per Toko (spreadsheetUrl) & Google Apps Script Webhook (webhookUrl)
 */
data class StoreProfileDoc(
    val nama: String = "",
    val noTelp: String = "",
    val alamat: String = "",
    val fotoBase64: String = "",
    val qrisBase64: String = "", // Barcode QRIS resmi toko
    val jamMaksimalPengembalian: String = "19.00",
    val spreadsheetUrl: String = "", // Link Google Spreadsheet resmi per toko
    val webhookUrl: String = "",    // Web App URL dari Google Apps Script untuk otomatisasi realtime
    val updatedAt: Long = System.currentTimeMillis()
)

package com.example.ihc_proyecto1theme

import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

/** El QR no se guarda en la base de datos: es solo la imagen de un texto (el código). */
fun generarQr(texto: String, tamano: Int = 640): Bitmap {
    val matriz = QRCodeWriter().encode(
        texto,
        BarcodeFormat.QR_CODE,
        tamano,
        tamano,
        mapOf(EncodeHintType.MARGIN to 1)
    )
    val pixeles = IntArray(tamano * tamano) { i ->
        if (matriz.get(i % tamano, i / tamano)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
    }
    return Bitmap.createBitmap(pixeles, tamano, tamano, Bitmap.Config.ARGB_8888)
}

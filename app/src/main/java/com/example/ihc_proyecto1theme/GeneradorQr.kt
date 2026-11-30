package com.example.ihc_proyecto1theme

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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

/** Dibuja el QR de un código sobre fondo blanco (siempre legible para el escáner). */
@Composable
fun ImagenQr(codigo: String, modifier: Modifier = Modifier, tamano: Dp = 200.dp) {
    val bitmap = remember(codigo) { generarQr(codigo) }
    Box(modifier = modifier.background(Color.White, RoundedCornerShape(16.dp)).padding(10.dp)) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "Código QR $codigo",
            modifier = Modifier.size(tamano)
        )
    }
}

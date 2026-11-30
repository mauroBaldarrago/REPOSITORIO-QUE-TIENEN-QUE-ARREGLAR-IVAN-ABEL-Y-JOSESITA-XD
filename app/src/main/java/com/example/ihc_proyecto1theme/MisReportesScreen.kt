package com.example.ihc_proyecto1theme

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** "Mis reportes": lo que yo encontré y reporté, con su estado y, si lo rechazaron, el motivo. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MisReportesScreen(onVolver: () -> Unit) {
    val repo = remember { ObjetosRepository() }
    val scope = rememberCoroutineScope()

    var lista by remember { mutableStateOf<List<ReporteMio>>(emptyList()) }
    var cargando by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }

    fun cargar() {
        cargando = true
        error = ""
        scope.launch {
            try {
                lista = repo.misReportes()
            } catch (e: Exception) {
                error = "No se pudieron cargar tus reportes."
            } finally {
                cargando = false
            }
        }
    }

    LaunchedEffect(Unit) { cargar() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mis reportes", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    IconButton(onClick = { cargar() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Actualizar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Fondo)
            )
        },
        containerColor = Fondo
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                cargando -> CircularProgressIndicator(
                    color = Primario,
                    modifier = Modifier.align(Alignment.Center)
                )

                error.isNotEmpty() -> Box(modifier = Modifier.padding(24.dp).align(Alignment.Center)) {
                    Banner(texto = error, color = ErrorRojo, icono = "⚠")
                }

                lista.isEmpty() -> Column(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Inventory2,
                        contentDescription = null,
                        tint = Neutro.copy(alpha = 0.5f),
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        "Aún no has reportado objetos",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Cuando encuentres algo y lo reportes, aquí verás en qué va: " +
                            "si ya está publicado, si lo reclamaron o si ya volvió a su dueño.",
                        color = Neutro,
                        textAlign = TextAlign.Center
                    )
                }

                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(lista, key = { it.objeto.id }) { reporte -> TarjetaReporte(reporte) }
                }
            }
        }
    }
}

@Composable
private fun TarjetaReporte(reporte: ReporteMio) {
    val objeto = reporte.objeto
    val estado = EstadoObjeto.desde(objeto.estado)
    val categoria = CategoriaObjeto.desde(objeto.categoria)

    val explicacion = when (estado) {
        EstadoObjeto.PENDIENTE_ENTREGA ->
            "Lleva el objeto a vigilancia y muestra este código para que lo reciban."
        EstadoObjeto.SIN_RECLAMAR ->
            "Ya está publicado en el tablón. Espera a que su dueño lo reclame."
        EstadoObjeto.RECLAMADO ->
            "Alguien demostró que es suyo y vendrá a recogerlo a vigilancia."
        EstadoObjeto.ENTREGADO ->
            "Volvió a su dueño. ¡Gracias por reportarlo!"
        EstadoObjeto.RECHAZADO -> {
            val motivo = MotivoRechazo.entries.firstOrNull { it.codigo == objeto.motivoRechazo }
            "Vigilancia lo rechazó" +
                (motivo?.let { ": ${it.texto.lowercase()}. ${it.ayuda}" } ?: ".") +
                " Puedes reportarlo de nuevo."
        }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = objeto.titulo,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(estado.icono, contentDescription = null, tint = estado.color, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                    Text(estado.texto, color = estado.color, fontWeight = FontWeight.SemiBold)
                }
            }
            Text(categoria.texto, style = MaterialTheme.typography.bodySmall, color = Neutro)
            Text(explicacion, style = MaterialTheme.typography.bodyMedium)

            if (estado == EstadoObjeto.PENDIENTE_ENTREGA) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        reporte.codigoTicket,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleLarge,
                        color = Primario
                    )
                    ImagenQr(reporte.codigoTicket, tamano = 160.dp)
                }
            }
        }
    }
}

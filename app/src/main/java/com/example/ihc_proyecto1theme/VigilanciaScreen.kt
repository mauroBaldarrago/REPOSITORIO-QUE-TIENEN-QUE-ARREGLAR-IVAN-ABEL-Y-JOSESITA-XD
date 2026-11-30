package com.example.ihc_proyecto1theme

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.SubcomposeAsyncImage
import com.example.ihc_proyecto1theme.model.PerfilModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// =====================================================================
//  ESTADO Y VIEWMODEL
// =====================================================================
data class EstadoVigilancia(
    val cargando: Boolean = true,
    val errorCarga: String? = null,
    val pendientes: List<PendienteRecibir> = emptyList(),
    /** Código que se está recibiendo ahora mismo (para deshabilitar botones). */
    val recibiendo: String? = null,
    val mensajeExito: String? = null,
    val mensajeError: String? = null
)

class VigilanciaViewModel : ViewModel() {

    private val repo = ObjetosRepository()

    private val _estado = MutableStateFlow(EstadoVigilancia())
    val estado: StateFlow<EstadoVigilancia> = _estado.asStateFlow()

    init {
        cargar()
    }

    fun cargar() {
        _estado.update { it.copy(cargando = true, errorCarga = null) }
        viewModelScope.launch {
            try {
                val lista = repo.pendientesDeRecibir()
                _estado.update { it.copy(cargando = false, pendientes = lista) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Vigilancia", "Error al cargar pendientes", e)
                _estado.update { it.copy(cargando = false, errorCarga = mensajeDeError(e)) }
            }
        }
    }

    fun recibir(codigo: String) {
        val limpio = codigo.trim()
        if (limpio.isEmpty() || _estado.value.recibiendo != null) return

        _estado.update { it.copy(recibiendo = limpio, mensajeExito = null, mensajeError = null) }
        viewModelScope.launch {
            try {
                val recibido = repo.recibirObjeto(limpio)
                _estado.update {
                    it.copy(
                        recibiendo = null,
                        mensajeExito = "\"${recibido.titulo}\" ya está publicado en el tablón. " +
                            "Guárdalo en el casillero ${recibido.casillero}."
                    )
                }
                cargar()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Vigilancia", "Error al recibir objeto", e)
                _estado.update { it.copy(recibiendo = null, mensajeError = mensajeDeError(e)) }
            }
        }
    }
}

// =====================================================================
//  PANTALLA
// =====================================================================
@Composable
fun VigilanciaScreen(
    titulo: String,
    perfil: PerfilModel,
    onVerTablon: () -> Unit,
    onSalir: () -> Unit,
    vm: VigilanciaViewModel = viewModel()
) {
    val estado by vm.estado.collectAsState()
    var codigoManual by rememberSaveable { mutableStateOf("") }

    FondoDecorado {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ---- Encabezado ----
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = titulo,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF1F2937)
                    )
                    Text(
                        text = "${Rol.desde(perfil.rol).texto} · ${perfil.email}",
                        color = Primario,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onVerTablon,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Ver tablón") }
                        OutlinedButton(
                            onClick = onSalir,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Cerrar sesión", color = ErrorRojo) }
                    }
                }
            }

            // ---- Recibir con código (manual; el escáner QR llega en la siguiente fase) ----
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Recibir objeto", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(
                            "Escribe el código del ticket que muestra el estudiante.",
                            color = Neutro
                        )
                        OutlinedTextField(
                            value = codigoManual,
                            onValueChange = { codigoManual = it.uppercase() },
                            label = { Text("Código del reporte") },
                            placeholder = { Text("REP-123456") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                vm.recibir(codigoManual)
                                codigoManual = ""
                            },
                            enabled = codigoManual.isNotBlank() && estado.recibiendo == null,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Primario),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        ) {
                            Text(
                                "Recibir y publicar",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // ---- Mensajes de resultado ----
            estado.mensajeExito?.let { mensaje ->
                item { Banner(texto = mensaje, color = Exito, icono = "✓") }
            }
            estado.mensajeError?.let { mensaje ->
                item { Banner(texto = mensaje, color = ErrorRojo, icono = "⚠") }
            }

            // ---- Lista "Por recibir" ----
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Por recibir (${estado.pendientes.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = Color(0xFF1F2937)
                    )
                    IconButton(onClick = { vm.cargar() }) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "Actualizar lista",
                            tint = Primario
                        )
                    }
                }
            }

            when {
                estado.cargando -> item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) { CircularProgressIndicator(color = Primario) }
                }

                estado.errorCarga != null -> item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Banner(texto = estado.errorCarga.orEmpty(), color = ErrorRojo, icono = "⚠")
                        Button(
                            onClick = { vm.cargar() },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Primario),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Reintentar", color = Color.White) }
                    }
                }

                estado.pendientes.isEmpty() -> item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Exito,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("No hay objetos por recibir", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Cuando un estudiante reporte un objeto aparecerá aquí.",
                            color = Neutro
                        )
                    }
                }

                else -> items(estado.pendientes, key = { it.objeto.id }) { pendiente ->
                    TarjetaPendiente(
                        pendiente = pendiente,
                        ocupado = estado.recibiendo != null,
                        recibiendoEste = estado.recibiendo == pendiente.codigoTicket,
                        onRecibir = { vm.recibir(pendiente.codigoTicket) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TarjetaPendiente(
    pendiente: PendienteRecibir,
    ocupado: Boolean,
    recibiendoEste: Boolean,
    onRecibir: () -> Unit
) {
    val objeto = pendiente.objeto
    val categoria = CategoriaObjeto.desde(objeto.categoria)

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Primario.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    val foto = objeto.fotos.firstOrNull()
                    if (foto != null) {
                        SubcomposeAsyncImage(
                            model = urlFoto(foto),
                            contentDescription = "Foto de ${objeto.titulo}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            loading = {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        strokeWidth = 2.dp,
                                        color = Primario
                                    )
                                }
                            },
                            error = {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    Icon(categoria.icono, contentDescription = null, tint = Primario)
                                }
                            }
                        )
                    } else {
                        Icon(categoria.icono, contentDescription = null, tint = Primario)
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = objeto.titulo,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${categoria.texto} · ${fechaRelativa(objeto.fechaRegistro)}",
                        color = Neutro,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Inventory2,
                            contentDescription = null,
                            tint = Primario,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = pendiente.codigoTicket,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = Primario
                        )
                    }
                }
            }

            Button(
                onClick = onRecibir,
                enabled = !ocupado,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Primario),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                if (recibiendoEste) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Recibiendo...", color = Color.White, fontWeight = FontWeight.SemiBold)
                } else {
                    Text(
                        "Recibir y publicar",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

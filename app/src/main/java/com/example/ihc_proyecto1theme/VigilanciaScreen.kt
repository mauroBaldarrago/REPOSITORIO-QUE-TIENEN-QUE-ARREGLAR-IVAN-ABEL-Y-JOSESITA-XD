package com.example.ihc_proyecto1theme

import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.SubcomposeAsyncImage
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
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
    /** Objeto que el vigilante está revisando (llegó por QR, código escrito o lista). */
    val enRevision: PendienteRecibir? = null,
    /** Entregas con código vigente (pestaña "Por entregar"). */
    val entregas: List<EntregaPendiente> = emptyList(),
    /** Entrega que el vigilante está confirmando ahora. */
    val enEntrega: EntregaPendiente? = null,
    /** 0 = Por recibir, 1 = Por entregar. */
    val pestana: Int = 0,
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
                val entregas = repo.porEntregar()
                _estado.update { it.copy(cargando = false, pendientes = lista, entregas = entregas) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Vigilancia", "Error al cargar pendientes", e)
                _estado.update { it.copy(cargando = false, errorCarga = mensajeDeError(e)) }
            }
        }
    }

    fun seleccionarPestana(indice: Int) {
        _estado.update { it.copy(pestana = indice) }
    }

    /** REP-xxxxxx = objeto nuevo por recibir; UNSA-xxxx = estudiante que viene a recoger. */
    fun procesarCodigo(codigo: String) {
        val limpio = codigo.trim().uppercase()
        when {
            limpio.isEmpty() -> return
            limpio.startsWith("UNSA-") -> buscarEntrega(limpio)
            limpio.startsWith("REP-") -> revisar(limpio)
            else -> _estado.update {
                it.copy(
                    mensajeExito = null,
                    mensajeError = "No reconozco ese código. Debe empezar con REP- (reporte) o UNSA- (recojo)."
                )
            }
        }
    }

    private fun buscarEntrega(codigo: String) {
        _estado.update { it.copy(mensajeExito = null, mensajeError = null) }
        viewModelScope.launch {
            try {
                val entrega = repo.buscarEntrega(codigo)
                _estado.update { it.copy(enEntrega = entrega, pestana = 1) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Vigilancia", "Error al buscar entrega", e)
                _estado.update { it.copy(mensajeError = mensajeDeError(e)) }
            }
        }
    }

    fun abrirEntrega(entrega: EntregaPendiente) {
        _estado.update { it.copy(enEntrega = entrega, mensajeExito = null, mensajeError = null) }
    }

    fun cerrarEntrega() {
        _estado.update { it.copy(enEntrega = null) }
    }

    fun confirmarEntrega(codigo: String) {
        if (_estado.value.recibiendo != null) return
        _estado.update { it.copy(recibiendo = codigo, mensajeExito = null, mensajeError = null) }
        viewModelScope.launch {
            try {
                val hecha = repo.confirmarEntrega(codigo)
                _estado.update {
                    it.copy(
                        recibiendo = null,
                        enEntrega = null,
                        mensajeExito = "Entrega registrada: \"${hecha.titulo}\"." +
                            (hecha.casillero?.let { c -> " El casillero $c quedó libre." } ?: "")
                    )
                }
                cargar()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Vigilancia", "Error al confirmar entrega", e)
                _estado.update { it.copy(recibiendo = null, mensajeError = mensajeDeError(e)) }
            }
        }
    }

    /**
     * Busca el código (QR o escrito) entre los objetos por recibir y abre la revisión,
     * para que el vigilante compare la foto con el objeto real antes de decidir.
     */
    fun revisar(codigo: String) {
        val limpio = codigo.trim().uppercase()
        if (limpio.isEmpty()) return
        val pendiente = _estado.value.pendientes.firstOrNull { it.codigoTicket.uppercase() == limpio }
        if (pendiente != null) {
            _estado.update { it.copy(enRevision = pendiente, mensajeExito = null, mensajeError = null) }
        } else {
            _estado.update {
                it.copy(
                    enRevision = null,
                    mensajeExito = null,
                    mensajeError = "El código $limpio no está en la lista por recibir. " +
                        "Puede que ya se haya procesado, que sea de otra sede o que esté mal escrito."
                )
            }
        }
    }

    fun cerrarRevision() {
        _estado.update { it.copy(enRevision = null) }
    }

    fun rechazar(codigo: String, motivo: MotivoRechazo) {
        val limpio = codigo.trim()
        if (limpio.isEmpty() || _estado.value.recibiendo != null) return

        _estado.update { it.copy(recibiendo = limpio, mensajeExito = null, mensajeError = null) }
        viewModelScope.launch {
            try {
                val rechazado = repo.rechazarObjeto(limpio, motivo)
                _estado.update {
                    it.copy(
                        recibiendo = null,
                        enRevision = null,
                        mensajeExito = "\"${rechazado.titulo}\" fue rechazado (${motivo.texto.lowercase()}). " +
                            "No se publicará en el tablón."
                    )
                }
                cargar()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Vigilancia", "Error al rechazar objeto", e)
                _estado.update { it.copy(recibiendo = null, mensajeError = mensajeDeError(e)) }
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
                        enRevision = null,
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

    val lanzadorEscaner = rememberLauncherForActivityResult(ScanContract()) { resultado ->
        val texto = resultado.contents
        if (!texto.isNullOrBlank()) vm.procesarCodigo(texto)
    }
    val abrirEscaner = {
        lanzadorEscaner.launch(
            ScanOptions().apply {
                setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                setPrompt("Apunta al QR del estudiante")
                setBeepEnabled(false)
                setOrientationLocked(false)
            }
        )
    }

    estado.enRevision?.let { pendiente ->
        DialogoRevision(
            pendiente = pendiente,
            ocupado = estado.recibiendo != null,
            onRecibir = { vm.recibir(pendiente.codigoTicket) },
            onRechazar = { motivo -> vm.rechazar(pendiente.codigoTicket, motivo) },
            onCerrar = { vm.cerrarRevision() }
        )
    }

    estado.enEntrega?.let { entrega ->
        DialogoEntrega(
            entrega = entrega,
            ocupado = estado.recibiendo != null,
            onConfirmar = { vm.confirmarEntrega(entrega.codigoRecojo) },
            onCerrar = { vm.cerrarEntrega() }
        )
    }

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

            // ---- Recibir: escanear QR o escribir el código ----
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
                        Text("Recibir o entregar un objeto", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(
                            "Escanea el QR del estudiante o escribe el código. REP-… para recibir un objeto nuevo, " +
                                "UNSA-… para entregárselo a su dueño.",
                            color = Neutro
                        )
                        Button(
                            onClick = abrirEscaner,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Primario),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Escanear QR", color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedTextField(
                            value = codigoManual,
                            onValueChange = { codigoManual = it.uppercase() },
                            label = { Text("Código") },
                            placeholder = { Text("REP-123456 o UNSA-4821") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(
                            onClick = {
                                vm.procesarCodigo(codigoManual)
                                codigoManual = ""
                            },
                            enabled = codigoManual.isNotBlank() && estado.recibiendo == null,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        ) {
                            Text("Buscar código", color = Primario, fontWeight = FontWeight.SemiBold)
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

            // ---- Pestañas: Por recibir / Por entregar ----
            item {
                TabRow(
                    selectedTabIndex = estado.pestana,
                    containerColor = Color.Transparent
                ) {
                    Tab(
                        selected = estado.pestana == 0,
                        onClick = { vm.seleccionarPestana(0) },
                        text = { Text("Por recibir (${estado.pendientes.size})", fontWeight = FontWeight.SemiBold) }
                    )
                    Tab(
                        selected = estado.pestana == 1,
                        onClick = { vm.seleccionarPestana(1) },
                        text = { Text("Por entregar (${estado.entregas.size})", fontWeight = FontWeight.SemiBold) }
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (estado.pestana == 0) {
                            "Objetos que esperan ser recibidos"
                        } else {
                            "Estudiantes con código de recojo vigente"
                        },
                        color = Neutro,
                        modifier = Modifier.weight(1f)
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

                estado.pestana == 0 && estado.pendientes.isEmpty() -> item {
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

                estado.pestana == 0 -> items(estado.pendientes, key = { it.objeto.id }) { pendiente ->
                    TarjetaPendiente(
                        pendiente = pendiente,
                        onRevisar = { vm.revisar(pendiente.codigoTicket) }
                    )
                }

                estado.entregas.isEmpty() -> item {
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
                        Text("No hay entregas pendientes", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Cuando un estudiante verifique que un objeto es suyo aparecerá aquí.",
                            color = Neutro
                        )
                    }
                }

                else -> items(estado.entregas, key = { it.solicitudId }) { entrega ->
                    TarjetaEntrega(
                        entrega = entrega,
                        onEntregar = { vm.abrirEntrega(entrega) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TarjetaPendiente(
    pendiente: PendienteRecibir,
    onRevisar: () -> Unit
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
                onClick = onRevisar,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Primario),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text("Revisar", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// =====================================================================
//  REVISIÓN: el vigilante compara la foto con el objeto real y decide
// =====================================================================
@Composable
private fun DialogoRevision(
    pendiente: PendienteRecibir,
    ocupado: Boolean,
    onRecibir: () -> Unit,
    onRechazar: (MotivoRechazo) -> Unit,
    onCerrar: () -> Unit
) {
    val objeto = pendiente.objeto
    val categoria = CategoriaObjeto.desde(objeto.categoria)
    var eligiendoMotivo by rememberSaveable { mutableStateOf(false) }
    var motivoCodigo by rememberSaveable { mutableStateOf<String?>(null) }
    val motivo = MotivoRechazo.entries.firstOrNull { it.codigo == motivoCodigo }

    AlertDialog(
        onDismissRequest = { if (!ocupado) onCerrar() },
        title = {
            Text(
                if (eligiendoMotivo) "Motivo del rechazo" else "Revisar objeto",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!eligiendoMotivo) {
                    Text(
                        "Compara la foto con el objeto que tienes en la mano.",
                        color = Neutro
                    )
                    val fotos = objeto.fotos
                    if (fotos.isEmpty()) {
                        Text("Este reporte no tiene fotos.", color = ErrorRojo)
                    }
                    fotos.forEach { foto ->
                        SubcomposeAsyncImage(
                            model = urlFoto(foto),
                            contentDescription = "Foto de ${objeto.titulo}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Primario.copy(alpha = 0.08f)),
                            loading = {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxWidth().height(160.dp)
                                ) { CircularProgressIndicator(color = Primario) }
                            },
                            error = {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxWidth().height(160.dp)
                                ) { Text("No se pudo cargar la foto", color = Neutro) }
                            }
                        )
                    }
                    Text(objeto.titulo, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(categoria.texto, color = Neutro)
                    objeto.descripcion?.takeIf { it.isNotBlank() }?.let { Text(it) }
                    Text(
                        pendiente.codigoTicket,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = Primario
                    )
                } else {
                    MotivoRechazo.entries.forEach { opcion ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = motivoCodigo == opcion.codigo,
                                    role = Role.RadioButton,
                                    onClick = { motivoCodigo = opcion.codigo }
                                )
                                .heightIn(min = 56.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = motivoCodigo == opcion.codigo, onClick = null)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(opcion.texto, fontWeight = FontWeight.SemiBold)
                                Text(opcion.ayuda, color = Neutro, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!eligiendoMotivo) {
                Button(
                    onClick = onRecibir,
                    enabled = !ocupado,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Primario),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    if (ocupado) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                    } else {
                        Text("Recibir y publicar", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                Button(
                    onClick = { motivo?.let(onRechazar) },
                    enabled = motivo != null && !ocupado,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRojo),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    if (ocupado) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                    } else {
                        Text("Confirmar rechazo", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
        dismissButton = {
            if (!eligiendoMotivo) {
                Row {
                    TextButton(onClick = { eligiendoMotivo = true }, enabled = !ocupado) {
                        Text("Rechazar", color = ErrorRojo, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(onClick = onCerrar, enabled = !ocupado) { Text("Cancelar") }
                }
            } else {
                TextButton(onClick = { eligiendoMotivo = false }, enabled = !ocupado) { Text("Atrás") }
            }
        }
    )
}

// =====================================================================
//  ENTREGAS: tarjeta de la lista y diálogo de confirmación
// =====================================================================
@Composable
private fun TarjetaEntrega(
    entrega: EntregaPendiente,
    onEntregar: () -> Unit
) {
    val categoria = CategoriaObjeto.desde(entrega.categoria)

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Primario.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    val foto = entrega.fotos.firstOrNull()
                    if (foto != null) {
                        SubcomposeAsyncImage(
                            model = urlFoto(foto),
                            contentDescription = "Foto de ${entrega.titulo}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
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
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = entrega.titulo,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = entrega.codigoRecojo,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = Primario
                    )
                    Text(
                        text = "Casillero: ${entrega.casillero ?: "sin asignar"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Neutro
                    )
                }
            }
            entrega.estudianteEmail?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = Neutro)
            }
            textoVencimiento(entrega.expiraEn)?.let {
                Text(it, style = MaterialTheme.typography.labelMedium, color = Alerta)
            }
            Button(
                onClick = onEntregar,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Primario),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text("Entregar", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun DialogoEntrega(
    entrega: EntregaPendiente,
    ocupado: Boolean,
    onConfirmar: () -> Unit,
    onCerrar: () -> Unit
) {
    var documentoVerificado by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!ocupado) onCerrar() },
        title = { Text("Entregar objeto", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                entrega.fotos.firstOrNull()?.let { foto ->
                    SubcomposeAsyncImage(
                        model = urlFoto(foto),
                        contentDescription = "Foto de ${entrega.titulo}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Primario.copy(alpha = 0.08f))
                    )
                }
                Text(entrega.titulo, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    "Casillero: ${entrega.casillero ?: "sin asignar"}",
                    fontWeight = FontWeight.SemiBold,
                    color = Primario
                )
                Text(
                    entrega.codigoRecojo,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                entrega.estudianteEmail?.let { Text("Cuenta: $it", color = Neutro) }
                textoVencimiento(entrega.expiraEn)?.let { Text(it, color = Alerta) }
                Text(
                    "Pide el carné o DNI de la persona antes de entregar el objeto.",
                    color = Neutro
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = documentoVerificado,
                            role = Role.Checkbox,
                            onValueChange = { documentoVerificado = it }
                        )
                        .heightIn(min = 56.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = documentoVerificado, onCheckedChange = null)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Verifiqué su carné o DNI", fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmar,
                enabled = documentoVerificado && !ocupado,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Primario),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                if (ocupado) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                } else {
                    Text("Confirmar entrega", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onCerrar, enabled = !ocupado) { Text("Cancelar") }
        }
    )
}

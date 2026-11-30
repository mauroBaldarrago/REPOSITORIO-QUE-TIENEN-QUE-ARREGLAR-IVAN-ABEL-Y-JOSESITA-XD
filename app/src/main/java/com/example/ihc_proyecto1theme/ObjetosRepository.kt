package com.example.ihc_proyecto1theme

import com.example.ihc_proyecto1theme.model.FacultadModel
import com.example.ihc_proyecto1theme.model.ObjetoModel
import com.example.ihc_proyecto1theme.model.PabellonModel
import com.example.ihc_proyecto1theme.model.PerfilModel
import com.example.ihc_proyecto1theme.model.SedeModel
import com.example.ihc_proyecto1theme.model.SolicitudModel
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Count
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.query.filter.PostgrestFilterBuilder
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.util.UUID

class ObjetosRepository {

    private val db get() = SupabaseClient.client

    companion object {
        private const val BUCKET_FOTOS = "fotos-objetos"
        @Volatile private var ultimaExpiracion = 0L
    }

    private fun PostgrestFilterBuilder.aplicar(f: FiltrosTablon, ahora: Long) {
        isIn("estado", listOf("sin_reclamar", "reclamado"))
        f.facultadId?.let { eq("facultad_id", it) }
        f.sedeId?.let { eq("sede_id", it) }
        if (f.categorias.isNotEmpty()) {
            isIn("categoria", f.categorias.map { it.codigo })
        }
        val (desde, hasta) = rangoFechas(f, ahora)
        desde?.let { gte("fecha_hallazgo", isoUtc(it)) }
        hasta?.let { lte("fecha_hallazgo", isoUtc(it)) }
    }

    suspend fun listarTablon(f: FiltrosTablon): List<ObjetoModel> = withContext(Dispatchers.IO) {
        expirarSolicitudes()
        val ahora = System.currentTimeMillis()
        db.from("objetos").select {
            filter { aplicar(f, ahora) }
            if (f.orden == OrdenTablon.GENERAL) order("categoria", Order.ASCENDING)
            order("fecha_hallazgo", Order.DESCENDING)
            limit(100)
        }.decodeList<ObjetoModel>()
    }

    suspend fun contarTablon(f: FiltrosTablon): Long = withContext(Dispatchers.IO) {
        val ahora = System.currentTimeMillis()
        db.from("objetos").select {
            count(Count.EXACT)
            head = true
            filter { aplicar(f, ahora) }
        }.countOrNull() ?: 0L
    }

    suspend fun sedes(): List<SedeModel> = withContext(Dispatchers.IO) {
        db.from("sedes").select { order("nombre", Order.ASCENDING) }.decodeList<SedeModel>()
    }

    suspend fun facultades(): List<FacultadModel> = withContext(Dispatchers.IO) {
        db.from("facultades").select { order("nombre", Order.ASCENDING) }.decodeList<FacultadModel>()
    }

    suspend fun pabellones(): List<PabellonModel> = withContext(Dispatchers.IO) {
        db.from("pabellones").select { order("nombre", Order.ASCENDING) }.decodeList<PabellonModel>()
    }

    suspend fun subirFotoObjeto(
        bytes: ByteArray,
        mimeType: String = "image/jpeg"
    ): String = withContext(Dispatchers.IO) {
        val extension = when (mimeType) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            else -> "jpg"
        }
        val userId = db.auth.currentUserOrNull()?.id ?: "anonimo"
        val ruta = "$userId/${UUID.randomUUID()}.$extension"
        val bucket = db.storage.from(BUCKET_FOTOS)

        bucket.upload(ruta, bytes) {
            contentType = ContentType.parse(mimeType)
        }
        bucket.publicUrl(ruta)
    }

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Crea el reporte con la función SQL crear_reporte (el insert directo en "objetos"
     * está bloqueado por seguridad). Devuelve el código del ticket (REP-xxxxxx).
     */
    suspend fun crearReporte(
        titulo: String,
        descripcion: String?,
        categoria: String,
        facultadId: Int?,
        sedeId: Int?,
        pabellonId: Int?,
        lugarDetalle: String?,
        lat: Double?,
        lng: Double?,
        fotos: List<String>,
        pregunta: String,
        respuesta: String
    ): ReporteCreado = withContext(Dispatchers.IO) {
        val parametros = buildJsonObject {
            put("p_titulo", titulo)
            put("p_descripcion", descripcion)
            put("p_categoria", categoria)
            put("p_facultad_id", facultadId)
            put("p_sede_id", sedeId)
            put("p_pabellon_id", pabellonId)
            put("p_lugar_detalle", lugarDetalle)
            put("p_lat", lat)
            put("p_lng", lng)
            put("p_fecha_hallazgo", JsonNull)
            putJsonArray("p_fotos") { fotos.forEach { add(it) } }
            put("p_pregunta", pregunta)
            put("p_respuesta", respuesta)
        }
        val resultado = db.postgrest.rpc("crear_reporte", parametros)
        json.decodeFromString<ReporteCreado>(resultado.data)
    }

    /** Vigilancia recibe el objeto: lo publica en el tablón y le asigna un casillero. */
    suspend fun recibirObjeto(codigo: String): ObjetoRecibido = withContext(Dispatchers.IO) {
        val parametros = buildJsonObject { put("p_codigo", codigo.trim().uppercase()) }
        val resultado = db.postgrest.rpc("recibir_objeto", parametros)
        json.decodeFromString<ObjetoRecibido>(resultado.data)
    }

    /** Vigilancia rechaza el reporte (foto inadecuada o no corresponde al objeto). */
    suspend fun rechazarObjeto(codigo: String, motivo: MotivoRechazo): ObjetoRechazado =
        withContext(Dispatchers.IO) {
            val parametros = buildJsonObject {
                put("p_codigo", codigo.trim().uppercase())
                put("p_motivo", motivo.codigo)
            }
            val resultado = db.postgrest.rpc("rechazar_objeto", parametros)
            json.decodeFromString<ObjetoRechazado>(resultado.data)
        }

    /** Entregas con código de recojo vigente (solo personal; un vigilante ve su sede). */
    suspend fun porEntregar(): List<EntregaPendiente> = withContext(Dispatchers.IO) {
        val resultado = db.postgrest.rpc("por_entregar")
        json.decodeFromString<List<EntregaPendiente>>(resultado.data)
    }

    /** Datos de una entrega a partir del código UNSA-xxxx (o del QR del estudiante). */
    suspend fun buscarEntrega(codigo: String): EntregaPendiente = withContext(Dispatchers.IO) {
        val parametros = buildJsonObject { put("p_codigo", codigo.trim().uppercase()) }
        val resultado = db.postgrest.rpc("buscar_entrega", parametros)
        json.decodeFromString<EntregaPendiente>(resultado.data)
    }

    /** Confirma la entrega (el vigilante ya revisó carné o DNI). Libera el casillero. */
    suspend fun confirmarEntrega(codigo: String): EntregaConfirmada = withContext(Dispatchers.IO) {
        val parametros = buildJsonObject {
            put("p_codigo", codigo.trim().uppercase())
            put("p_documento_verificado", true)
        }
        val resultado = db.postgrest.rpc("confirmar_entrega", parametros)
        json.decodeFromString<EntregaConfirmada>(resultado.data)
    }

    /** Reportes que hice yo (con su estado: pendiente, publicado, reclamado, entregado o rechazado). */
    suspend fun misReportes(): List<ReporteMio> = withContext(Dispatchers.IO) {
        val userId = db.auth.currentUserOrNull()?.id ?: return@withContext emptyList()
        val tickets = db.from("objetos_privados")
            .select(Columns.list("objeto_id", "codigo_ticket")) {
                filter { eq("reportado_por", userId) }
                order("creado", Order.DESCENDING)
            }.decodeList<TicketModel>()
        if (tickets.isEmpty()) return@withContext emptyList()

        val objetos = db.from("objetos").select {
            filter { isIn("id", tickets.map { it.objetoId }) }
        }.decodeList<ObjetoModel>().associateBy { it.id }

        tickets.mapNotNull { t -> objetos[t.objetoId]?.let { ReporteMio(it, t.codigoTicket) } }
    }

    /** Objetos reportados que aún no se entregaron en vigilancia (solo staff). */
    suspend fun pendientesDeRecibir(): List<PendienteRecibir> = withContext(Dispatchers.IO) {
        val objetos = db.from("objetos").select {
            filter { eq("estado", "pendiente_entrega") }
            order("fecha_registro", Order.DESCENDING)
        }.decodeList<ObjetoModel>()
        if (objetos.isEmpty()) return@withContext emptyList()

        val tickets = db.from("objetos_privados")
            .select(Columns.list("objeto_id", "codigo_ticket")) {
                filter { isIn("objeto_id", objetos.map { it.id }) }
            }.decodeList<TicketModel>().associateBy { it.objetoId }

        objetos.mapNotNull { objeto ->
            tickets[objeto.id]?.let { PendienteRecibir(objeto, it.codigoTicket) }
        }
    }

    /**
     * Paso 1 del reclamo: el servidor valida (objeto disponible, no es tu reporte, sin bloqueos)
     * y devuelve la pregunta de verificación. La respuesta nunca sale del servidor.
     */
    suspend fun iniciarReclamo(objetoId: String): ReclamoIniciado = withContext(Dispatchers.IO) {
        val parametros = buildJsonObject { put("p_objeto_id", objetoId) }
        val resultado = db.postgrest.rpc("iniciar_reclamo", parametros)
        json.decodeFromString<ReclamoIniciado>(resultado.data)
    }

    /**
     * Paso 2: el servidor compara la respuesta. Una respuesta incorrecta NO es un error:
     * vuelve como resultado "incorrecto" o "bloqueado" (así el intento queda contado).
     */
    suspend fun responderVerificacion(solicitudId: String, respuesta: String): ResultadoVerificacion =
        withContext(Dispatchers.IO) {
            val parametros = buildJsonObject {
                put("p_solicitud_id", solicitudId)
                put("p_respuesta", respuesta.trim())
            }
            val resultado = db.postgrest.rpc("responder_verificacion", parametros)
            json.decodeFromString<ResultadoVerificacion>(resultado.data)
        }

    /** Vence las solicitudes de más de 72 h y libera el objeto. Si falla, no molesta a la pantalla. */
    suspend fun expirarSolicitudes(forzar: Boolean = false): Unit = withContext(Dispatchers.IO) {
        val ahora = System.currentTimeMillis()
        if (!forzar && ahora - ultimaExpiracion < 60_000L) return@withContext
        ultimaExpiracion = ahora
        try {
            db.postgrest.rpc("expirar_solicitudes")
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    suspend fun misSolicitudes(): List<SolicitudConObjeto> = withContext(Dispatchers.IO) {
        val userId = db.auth.currentUserOrNull()?.id ?: return@withContext emptyList()
        expirarSolicitudes(forzar = true)
        val solicitudes = db.from("solicitudes").select {
            filter { eq("usuario_id", userId) }
            order("creado", Order.DESCENDING)
        }.decodeList<SolicitudModel>()

        if (solicitudes.isEmpty()) return@withContext emptyList()

        val objetoIds = solicitudes.map { it.objetoId }.distinct()
        val objetos = db.from("objetos").select {
            filter { isIn("id", objetoIds) }
        }.decodeList<ObjetoModel>().associateBy { it.id }

        solicitudes.map { sol ->
            SolicitudConObjeto(
                solicitud = sol,
                objeto = objetos[sol.objetoId]
            )
        }
    }
}

class PerfilRepository {

    suspend fun miPerfil(): PerfilModel? = withContext(Dispatchers.IO) {
        val id = SupabaseClient.client.auth.currentUserOrNull()?.id ?: return@withContext null
        SupabaseClient.client.from("perfiles").select {
            filter { eq("id", id) }
        }.decodeSingleOrNull<PerfilModel>()
    }
}

data class SolicitudConObjeto(
    val solicitud: SolicitudModel,
    val objeto: ObjetoModel?
)

@Serializable
data class ReporteCreado(
    @SerialName("objeto_id") val objetoId: String,
    @SerialName("codigo_ticket") val codigoTicket: String
)

@Serializable
data class ObjetoRecibido(
    val titulo: String,
    val casillero: String
)

@Serializable
data class ReclamoIniciado(
    @SerialName("solicitud_id") val solicitudId: String,
    val pregunta: String,
    @SerialName("intentos_restantes") val intentosRestantes: Int
)

/** resultado: "correcto" | "incorrecto" | "bloqueado" | "no_disponible" */
@Serializable
data class ResultadoVerificacion(
    val resultado: String,
    @SerialName("intentos_restantes") val intentosRestantes: Int? = null,
    val titulo: String? = null,
    @SerialName("codigo_recojo") val codigoRecojo: String? = null,
    @SerialName("lugar_recojo") val lugarRecojo: String? = null,
    @SerialName("expira_en") val expiraEn: String? = null,
    val hasta: String? = null,
    val global: Boolean? = null
)

@Serializable
data class EntregaPendiente(
    @SerialName("solicitud_id") val solicitudId: String,
    @SerialName("codigo_recojo") val codigoRecojo: String,
    val titulo: String,
    val descripcion: String? = null,
    val categoria: String? = null,
    val fotos: List<String> = emptyList(),
    val casillero: String? = null,
    @SerialName("estudiante_email") val estudianteEmail: String? = null,
    @SerialName("expira_en") val expiraEn: String? = null
)

@Serializable
data class EntregaConfirmada(
    val titulo: String,
    val casillero: String? = null,
    @SerialName("estudiante_email") val estudianteEmail: String? = null
)

data class ReporteMio(
    val objeto: ObjetoModel,
    val codigoTicket: String
)

@Serializable
data class ObjetoRechazado(
    val titulo: String,
    val motivo: String
)

@Serializable
data class TicketModel(
    @SerialName("objeto_id") val objetoId: String,
    @SerialName("codigo_ticket") val codigoTicket: String
)

data class PendienteRecibir(
    val objeto: ObjetoModel,
    val codigoTicket: String
)

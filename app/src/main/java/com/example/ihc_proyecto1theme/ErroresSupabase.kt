package com.example.ihc_proyecto1theme

/**
 * Traduce los errores de Supabase (los códigos que lanzan las funciones SQL)
 * a mensajes claros: qué pasó y qué hacer.
 */
fun mensajeDeError(e: Throwable): String {
    val t = e.message.orEmpty()
    return when {
        t.contains("LIMITE_DIARIO") ->
            "Llegaste al límite de 5 reportes por día. Podrás reportar de nuevo mañana."
        t.contains("FOTOS_INVALIDAS") ->
            "Agrega entre 1 y 3 fotografías del objeto."
        t.contains("FALTA_VERIFICACION") ->
            "Completa la pregunta de verificación y su respuesta."
        t.contains("CODIGO_INVALIDO") ->
            "Ese código no existe. Revisa que esté bien escrito (por ejemplo REP-123456)."
        t.contains("YA_RECIBIDO") ->
            "Este objeto ya fue recibido y está publicado en el tablón."
        t.contains("SIN_CASILLEROS") ->
            "No hay casilleros libres en tu sede. Libera uno o pide a un administrador que agregue más."
        t.contains("NO_AUTORIZADO") ->
            "Tu cuenta no tiene permiso para esta acción. Cierra sesión y vuelve a entrar."
        t.contains("row-level security", ignoreCase = true) ||
            t.contains("permission denied", ignoreCase = true) ->
            "No tienes permiso para realizar esta acción."
        t.contains("Payload too large", ignoreCase = true) ->
            "La imagen es demasiado pesada (máximo 5 MB)."
        t.contains("Unable to resolve host", ignoreCase = true) ||
            t.contains("timeout", ignoreCase = true) ||
            t.contains("UnknownHost", ignoreCase = true) ->
            "No hay conexión a internet. Revisa tu red e inténtalo de nuevo."
        else ->
            "Algo salió mal. Revisa tu conexión e inténtalo de nuevo."
    }
}

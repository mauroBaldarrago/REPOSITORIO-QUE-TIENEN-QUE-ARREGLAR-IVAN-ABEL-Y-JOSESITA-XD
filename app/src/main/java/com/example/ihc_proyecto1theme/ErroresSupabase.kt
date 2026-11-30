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
        t.contains("YA_PROCESADO") ->
            "Este objeto ya fue recibido o rechazado. Actualiza la lista."
        t.contains("MOTIVO_INVALIDO") ->
            "Elige un motivo de rechazo."
        t.contains("CORREO_INVALIDO") ->
            "Escribe un correo institucional válido (@unsa.edu.pe)."
        t.contains("ROL_INVALIDO") ->
            "Ese rol no existe."
        t.contains("SEDE_REQUERIDA") ->
            "Un vigilante necesita una sede asignada."
        t.contains("NO_PUEDES_QUITARTE_ADMIN") ->
            "No puedes quitarte tu propio rol de administrador."
        t.contains("YA_ENTREGADO") ->
            "Este código ya se usó: el objeto ya fue entregado."
        t.contains("CODIGO_VENCIDO") ->
            "Este código de recojo venció (pasaron 72 horas). El estudiante debe reclamar el objeto de nuevo."
        t.contains("OTRA_SEDE") ->
            "Este objeto pertenece a otra sede."
        t.contains("DOCUMENTO_NO_VERIFICADO") ->
            "Confirma que verificaste el carné o DNI de la persona."
        t.contains("BLOQUEADO_GLOBAL") ->
            "Tu cuenta no puede reclamar objetos por 7 días por demasiados intentos fallidos."
        t.contains("BLOQUEADO_OBJETO") ->
            "Agotaste tus intentos para este objeto. Podrás intentarlo de nuevo en 24 horas."
        t.contains("ES_TU_REPORTE") ->
            "Tú reportaste este objeto, no puedes reclamarlo."
        t.contains("YA_RECLAMADO") ->
            "Alguien ya reclamó este objeto."
        t.contains("NO_DISPONIBLE") ->
            "Este objeto ya no está disponible para reclamar."
        t.contains("LIMITE_RECLAMOS") ->
            "Ya tienes 3 códigos de recojo vigentes. Recoge uno de tus objetos antes de reclamar otro."
        t.contains("SOLICITUD_INVALIDA") ->
            "Esta solicitud ya no es válida. Vuelve a tocar «¡Es mío!»."
        t.contains("RESPUESTA_INVALIDA") ->
            "Escribe tu respuesta (máximo 200 caracteres)."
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

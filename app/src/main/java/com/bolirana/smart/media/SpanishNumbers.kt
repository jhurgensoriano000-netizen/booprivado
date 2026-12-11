package com.bolirana.smart.media

/** Números a palabras para el respaldo de voz: 250 -> "doscientos cincuenta". */
object SpanishNumbers {
    private val units = arrayOf(
        "cero", "uno", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve", "diez",
        "once", "doce", "trece", "catorce", "quince", "dieciséis", "diecisiete", "dieciocho", "diecinueve",
        "veinte", "veintiuno", "veintidós", "veintitrés", "veinticuatro", "veinticinco", "veintiséis",
        "veintisiete", "veintiocho", "veintinueve"
    )
    private val tens = arrayOf("", "", "", "treinta", "cuarenta", "cincuenta", "sesenta", "setenta", "ochenta", "noventa")
    private val hundreds = arrayOf(
        "", "ciento", "doscientos", "trescientos", "cuatrocientos", "quinientos",
        "seiscientos", "setecientos", "ochocientos", "novecientos"
    )

    fun words(n: Int): String = when {
        n < 0 -> "menos " + words(-n)
        n < 30 -> units[n]
        n < 100 -> tens[n / 10] + if (n % 10 > 0) " y " + units[n % 10] else ""
        n == 100 -> "cien"
        n < 1000 -> hundreds[n / 100] + if (n % 100 > 0) " " + words(n % 100) else ""
        n < 1_000_000 -> {
            val th = n / 1000
            (if (th == 1) "mil" else words(th) + " mil") + if (n % 1000 > 0) " " + words(n % 1000) else ""
        }
        else -> n.toString()
    }
}

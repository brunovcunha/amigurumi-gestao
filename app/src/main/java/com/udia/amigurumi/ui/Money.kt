package com.udia.amigurumi.ui

import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

private val brasil = Locale("pt", "BR")

/** 1250 -> "R$ 12,50" */
fun formatMoney(cents: Long): String = NumberFormat.getCurrencyInstance(brasil).format(cents / 100.0)

/** 1250 -> "12,50" (para preencher o campo de texto) */
fun moneyInput(cents: Long): String = "%d,%02d".format(cents / 100, cents % 100)

/** "12,50" ou "12.5" -> 1250. Devolve null se for inválido ou negativo. */
fun parseMoney(text: String): Long? = try {
    val v = BigDecimal(text.trim().replace(',', '.'))
    if (v.signum() < 0) null else v.setScale(2, java.math.RoundingMode.HALF_UP).movePointRight(2).toLong()
} catch (e: NumberFormatException) { null }

/** Data e hora para exibir: 15/12/2026 14:30 */
fun formatDateTime(millis: Long): String =
    java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", brasil).format(java.util.Date(millis))

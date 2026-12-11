package com.bolirana.smart.ui

fun displayName(names: List<String>, i: Int): String = names.getOrNull(i) ?: "JUGADOR ${i + 1}"

package io.lokki.it.mockable

fun season(): String = "autumn"

fun forecast(): String = "cold ${season()}"

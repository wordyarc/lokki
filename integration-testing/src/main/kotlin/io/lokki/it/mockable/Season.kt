package io.lokki.it.mockable

fun season(): String = "autumn"

fun forecast(): String = "cold ${season()}"

fun weeksOf(days: Int, week: Int = 7): Int = if (days < week) 0 else 1 + weeksOf(days - week)

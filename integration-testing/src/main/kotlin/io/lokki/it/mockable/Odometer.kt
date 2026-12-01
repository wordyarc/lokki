package io.lokki.it.mockable

class Odometer(private val start: Int) {
    fun read(): Int = start

    fun trip(previous: Int): Int = read() - previous

    tailrec fun rollover(distance: Int, limit: Int = 1000): Int =
        if (distance < limit) distance else rollover(distance - limit, limit)

    fun digits(): Int = digits(read())

    private fun digits(value: Int, count: Int = 1): Int = if (value < 10) count else digits(value / 10) + 1
}

package ru.rashody.app.util

/** «1 операция», «2 операции», «5 операций». */
fun operationsPlural(count: Int): String = when {
    count % 10 == 1 && count % 100 != 11 -> "$count операция"
    count % 10 in 2..4 && count % 100 !in 12..14 -> "$count операции"
    else -> "$count операций"
}

package com.asdamp.x_day.model

enum class SortMode {
    TIME,
    ALPHABETICAL,
    COLOR,
    ;

    companion object {
        fun fromOrdinal(ordinal: Int): SortMode = entries[ordinal.coerceIn(0, entries.lastIndex)]
    }
}

/** The order the list screen and the list widget both show. */
fun List<DateModel>.sortedFor(mode: SortMode, reversed: Boolean): List<DateModel> {
    val sorted = when (mode) {
        SortMode.TIME -> sortedBy { it.targetMs }
        SortMode.ALPHABETICAL -> sortedBy { it.description.lowercase() }
        SortMode.COLOR -> sortedBy { it.color }
    }
    return if (reversed) sorted.reversed() else sorted
}

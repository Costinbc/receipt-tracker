package com.example.receipttracker.data.local

import androidx.room.TypeConverter
import com.example.receipttracker.domain.model.Category
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate

class Converters {

    /**
     * Epoch day rather than text: the list is ordered by date and the summary filters by month,
     * and both are integer comparisons SQLite can do on an index without parsing anything.
     */
    @TypeConverter
    fun fromDate(date: LocalDate): Long = date.toEpochDay()

    @TypeConverter
    fun toDate(epochDay: Long): LocalDate = LocalDate.ofEpochDay(epochDay)

    /** By name, not ordinal: reordering the enum must not silently rewrite stored history. */
    @TypeConverter
    fun fromCategory(category: Category): String = category.name

    @TypeConverter
    fun toCategory(name: String): Category =
        Category.entries.firstOrNull { it.name == name } ?: Category.OTHER

    /** Plain string, so 0.18691 is stored as 0.18691 and not as the nearest double. */
    @TypeConverter
    fun fromDecimal(value: BigDecimal): String = value.toPlainString()

    @TypeConverter
    fun toDecimal(value: String): BigDecimal = BigDecimal(value)

    @TypeConverter
    fun fromInstant(instant: Instant): Long = instant.toEpochMilli()

    @TypeConverter
    fun toInstant(epochMilli: Long): Instant = Instant.ofEpochMilli(epochMilli)
}

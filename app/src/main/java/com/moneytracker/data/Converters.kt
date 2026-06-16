package com.moneytracker.data

import androidx.room.TypeConverter
import com.moneytracker.data.entity.Direction

class Converters {
    @TypeConverter
    fun fromDirection(direction: Direction): String = direction.name

    @TypeConverter
    fun toDirection(value: String): Direction = Direction.valueOf(value)
}

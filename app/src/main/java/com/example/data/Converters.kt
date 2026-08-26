package com.example.data

import androidx.room.TypeConverter
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

class Converters {

    companion object {
        private val moshi: Moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()

        private val stringListType = Types.newParameterizedType(List::class.java, String::class.java)
        private val stringListAdapter: JsonAdapter<List<String>> = moshi.adapter(stringListType)

        private val longListType = Types.newParameterizedType(List::class.java, Long::class.javaObjectType)
        private val longListAdapter: JsonAdapter<List<Long>> = moshi.adapter(longListType)

        private val intListType = Types.newParameterizedType(List::class.java, Int::class.javaObjectType)
        private val intListAdapter: JsonAdapter<List<Int>> = moshi.adapter(intListType)
    }

    @TypeConverter
    fun fromStringList(list: List<String>?): String {
        return if (list == null) "[]" else stringListAdapter.toJson(list)
    }

    @TypeConverter
    fun toStringList(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            stringListAdapter.fromJson(json) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    @TypeConverter
    fun fromLongList(list: List<Long>?): String {
        return if (list == null) "[]" else longListAdapter.toJson(list)
    }

    @TypeConverter
    fun toLongList(json: String?): List<Long> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            longListAdapter.fromJson(json) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    @TypeConverter
    fun fromIntList(list: List<Int>?): String {
        return if (list == null) "[]" else intListAdapter.toJson(list)
    }

    @TypeConverter
    fun toIntList(json: String?): List<Int> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            intListAdapter.fromJson(json) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }
}

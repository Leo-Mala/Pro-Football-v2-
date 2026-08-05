package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@Entity(tableName = "leagues")
@JsonClass(generateAdapter = true)
data class League(
    @PrimaryKey val id: String,
    val name: String,
    val sport: String = "Football",
    val country: String = "Brasil"
)

@JsonClass(generateAdapter = true)
data class ApiLeague(
    @Json(name = "idLeague") val idLeague: String,
    @Json(name = "strLeague") val strLeague: String,
    @Json(name = "strSport") val strSport: String? = null,
    @Json(name = "strCountry") val strCountry: String? = null
)

@JsonClass(generateAdapter = true)
data class LeaguesResponse(
    @Json(name = "leagues") val leagues: List<ApiLeague>?
)

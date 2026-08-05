package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "leagues_settings")

@Singleton
class LeaguesRepository @Inject constructor(
    private val apiService: TheSportsDbService,
    private val dataStore: DataStore<Preferences>
) {
    companion object {
        private val SELECTED_LEAGUES_KEY = stringSetPreferencesKey("selected_leagues_set")
        private val SELECTED_LEAGUE_KEY = stringPreferencesKey("selected_league_id")
    }

    val selectedLeagueId: Flow<String?> = dataStore.data.map { preferences ->
        preferences[SELECTED_LEAGUE_KEY]
    }

    suspend fun fetchAllLeagues(): Result<List<League>> = withContext(Dispatchers.IO) {
        runCatching {
            val response = apiService.getAllLeagues()
            if (response.isSuccessful) {
                val apiLeagues = response.body()?.leagues ?: emptyList()
                apiLeagues.map { api ->
                    League(
                        id = api.idLeague,
                        name = api.strLeague,
                        sport = api.strSport ?: "",
                        country = api.strCountry ?: ""
                    )
                }
            } else {
                throw HttpException(response)
            }
        }.recoverCatching { throwable ->
            when (throwable) {
                is IOException -> throw throwable
                is HttpException -> throw throwable
                else -> throw throwable
            }
        }
    }

    suspend fun getSelectedLeagues(): List<String> = withContext(Dispatchers.IO) {
        val prefs = dataStore.data.firstOrNull()
        prefs?.get(SELECTED_LEAGUES_KEY)?.toList() ?: emptyList()
    }

    suspend fun saveSelectedLeagues(leagues: List<String>) = withContext(Dispatchers.IO) {
        dataStore.edit { preferences ->
            preferences[SELECTED_LEAGUES_KEY] = leagues.toSet()
        }
    }

    suspend fun saveSelectedLeague(leagueId: String) = withContext(Dispatchers.IO) {
        dataStore.edit { preferences ->
            preferences[SELECTED_LEAGUE_KEY] = leagueId
        }
    }

    suspend fun getSelectedLeagueSync(): String? = withContext(Dispatchers.IO) {
        dataStore.data.map { it[SELECTED_LEAGUE_KEY] }.firstOrNull()
    }
}

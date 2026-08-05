package com.example.data

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

interface TheSportsDbService {
    @GET("all_leagues.php")
    suspend fun getAllLeagues(): Response<LeaguesResponse>

    @GET("lookup_all_players.php")
    suspend fun getPlayersByTeam(@Query("id") teamId: String): Response<SportsDbPlayersResponse>

    @GET("searchplayers.php")
    suspend fun searchPlayers(@Query("p") playerName: String): Response<SportsDbPlayersResponse>

    companion object {
        private const val BASE_URL = "https://www.thesportsdb.com/api/v1/json/3/"

        fun create(): TheSportsDbService {
            val moshi = Moshi.Builder()
                .add(PlayerMoshiAdapter())
                .addLast(KotlinJsonAdapterFactory())
                .build()

            val client = OkHttpClient.Builder()
                .addInterceptor { chain ->
                    val request = chain.request().newBuilder()
                        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/114.0.0.0 Safari/537.36")
                        .build()
                    chain.proceed(request)
                }
                .build()

            return Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(TheSportsDbService::class.java)
        }
    }
}

package com.example.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.example.data.AppDatabase
import com.example.data.ClubLegendDao
import com.example.data.CoachOfferDao
import com.example.data.FixtureDao
import com.example.data.GameRepository
import com.example.data.GamePreferencesRepository
import com.example.data.GameSaveDao
import com.example.data.HistoricalRecordDao
import com.example.data.LeaguesRepository
import com.example.data.PlayerDao
import com.example.data.TeamDao
import com.example.data.TheSportsDbService
import com.example.data.TransactionRecordDao
import com.example.data.TransferOrderDao
import com.example.data.dataStore
import com.example.data.PlayerMoshiAdapter
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase {
        return AppDatabase.getDatabaseWithName(context, "brasfut_retro_database")
    }

    @Provides
    fun provideGameSaveDao(db: AppDatabase): GameSaveDao = db.gameSaveDao()

    @Provides
    fun provideTeamDao(db: AppDatabase): TeamDao = db.teamDao()

    @Provides
    fun providePlayerDao(db: AppDatabase): PlayerDao = db.playerDao()

    @Provides
    fun provideLeagueDao(db: AppDatabase): com.example.data.LeagueDao = db.leagueDao()

    @Provides
    fun provideFixtureDao(db: AppDatabase): FixtureDao = db.fixtureDao()

    @Provides
    fun provideHistoricalRecordDao(db: AppDatabase): HistoricalRecordDao = db.historicalRecordDao()

    @Provides
    fun provideClubLegendDao(db: AppDatabase): ClubLegendDao = db.clubLegendDao()

    @Provides
    fun provideCoachOfferDao(db: AppDatabase): CoachOfferDao = db.coachOfferDao()

    @Provides
    fun provideTransactionRecordDao(db: AppDatabase): TransactionRecordDao = db.transactionRecordDao()

    @Provides
    fun provideTransferOrderDao(db: AppDatabase): TransferOrderDao = db.transferOrderDao()
}

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    private const val BASE_URL = "https://www.thesportsdb.com/api/v1/json/3/"

    @Provides
    @Singleton
    fun provideMoshi(): Moshi {
        return Moshi.Builder()
            .add(PlayerMoshiAdapter())
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/114.0.0.0 Safari/537.36"
                    )
                    .build()
                chain.proceed(request)
            }
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient, moshi: Moshi): Retrofit {
        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
    }

    @Provides
    @Singleton
    fun provideTheSportsDbService(retrofit: Retrofit): TheSportsDbService {
        return retrofit.create(TheSportsDbService::class.java)
    }
}

@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {

    @Provides
    @Singleton
    fun provideGameRepository(db: AppDatabase): GameRepository {
        return GameRepository(db)
    }

    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> {
        return context.dataStore
    }

    @Provides
    @Singleton
    fun provideLeaguesRepository(
        apiService: TheSportsDbService,
        dataStore: DataStore<Preferences>
    ): LeaguesRepository {
        return LeaguesRepository(apiService, dataStore)
    }

    @Provides
    @Singleton
    fun provideGamePreferencesRepository(
        dataStore: DataStore<Preferences>,
        @ApplicationContext context: Context
    ): GamePreferencesRepository {
        return GamePreferencesRepository(dataStore, context)
    }
}

package com.example.di

import com.example.data.GameRepository
import com.example.usecase.DatabaseIntegrityUseCase
import com.example.usecase.FinanceUseCase
import com.example.usecase.GenerateCalendarUseCase
import com.example.usecase.PlayerEvolutionUseCase
import com.example.usecase.ProcessTransfersUseCase
import com.example.usecase.ScoutingUseCase
import com.example.usecase.SimulateWeekUseCase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideFinanceUseCase(repository: GameRepository): FinanceUseCase {
        return FinanceUseCase(repository)
    }

    @Provides
    @Singleton
    fun providePlayerEvolutionUseCase(repository: GameRepository): PlayerEvolutionUseCase {
        return PlayerEvolutionUseCase(repository)
    }

    @Provides
    @Singleton
    fun provideScoutingUseCase(repository: GameRepository): ScoutingUseCase {
        return ScoutingUseCase(repository)
    }

    @Provides
    @Singleton
    fun provideDatabaseIntegrityUseCase(repository: GameRepository): DatabaseIntegrityUseCase {
        return DatabaseIntegrityUseCase(repository)
    }

    @Provides
    @Singleton
    fun provideProcessTransfersUseCase(repository: GameRepository): ProcessTransfersUseCase {
        return ProcessTransfersUseCase(repository)
    }

    @Provides
    @Singleton
    fun provideSimulateWeekUseCase(repository: GameRepository): SimulateWeekUseCase {
        return SimulateWeekUseCase(repository)
    }

    @Provides
    @Singleton
    fun provideGenerateCalendarUseCase(repository: GameRepository): GenerateCalendarUseCase {
        return GenerateCalendarUseCase(repository)
    }

    @Provides
    @Singleton
    fun provideSeasonTransitionUseCase(
        repository: GameRepository,
        generateCalendarUseCase: GenerateCalendarUseCase,
        databaseIntegrityUseCase: DatabaseIntegrityUseCase
    ): com.example.usecase.SeasonTransitionUseCase {
        return com.example.usecase.SeasonTransitionUseCase(repository, generateCalendarUseCase, databaseIntegrityUseCase)
    }

    @Provides
    @Singleton
    fun provideYouthAcademyUseCase(): com.example.usecase.YouthAcademyUseCase {
        return com.example.usecase.YouthAcademyUseCase()
    }

    @Provides
    @Singleton
    fun provideTacticsUseCase(): com.example.usecase.TacticsUseCase {
        return com.example.usecase.TacticsUseCase()
    }
}

package com.example.usecase

import com.example.data.DefaultData
import com.example.data.GameRepository
import com.example.data.GameSave
import com.example.data.Player
import com.example.data.TransactionRecord
import com.google.gson.Gson
import org.json.JSONArray
import com.example.ui.viewmodel.GameViewModel.AcademyProspect
import kotlin.random.Random

class YouthAcademyUseCase {
    companion object {
        const val PROMOTION_COST = 50_000L
        const val REVEAL_COST = 250_000L
    }


    fun generateInitialProspects(country: String): String {
        return try {
            val countryInfo = DefaultData.getCountryInfo(country)
            val positions = listOf("GOL", "ZAG", "LAT", "VOL", "MEI", "ATA")

            val p1Name = "${countryInfo.firstNames.random()} ${countryInfo.lastNames.random()}"
            val p1Pos = positions.random()
            val p1Age = Random.nextInt(15, 17)
            val p1Force = Random.nextInt(38, 48)
            val p1Pot = Random.nextInt(68, 78)

            val p2Name = "${countryInfo.firstNames.random()} ${countryInfo.lastNames.random()}"
            val p2Pos = positions.random()
            val p2Age = Random.nextInt(15, 17)
            val p2Force = Random.nextInt(40, 50)
            val p2Pot = Random.nextInt(72, 82)

            "$p1Name;$p1Age;$p1Pos;$p1Force;$p1Pot|$p2Name;$p2Age;$p2Pos;$p2Force;$p2Pot"
        } catch (e: Exception) {
            "Bruno Mendes;15;ZAG;40;75|Rodrigo Silva;16;ATA;44;82"
        }
    }

    fun parseProspects(rawString: String): List<AcademyProspect> {
        val raw = rawString.trim()
        if (raw.isEmpty()) return emptyList()
        if (raw.startsWith("[")) {
            val array = JSONArray(raw)
            return List(array.length()) { index ->
                val item = array.getJSONObject(index)
                AcademyProspect(
                    name = item.getString("name"), age = item.getInt("age"),
                    position = item.getString("position"), force = item.getInt("force"),
                    potential = item.getInt("potential")
                )
            }
        }

        return raw.split("|").map { entry ->
            val parts = entry.split(";")
            require(parts.size == 5) { "Registro inválido na base." }
            AcademyProspect(parts[0], parts[1].toInt(), parts[2], parts[3].toInt(), parts[4].toInt())
        }
    }

    internal suspend fun updateProspect(
        repository: GameRepository,
        expected: GameSave,
        prospect: AcademyProspect,
        promote: Boolean
    ): String = repository.withTransaction {
        val save = repository.getGameSave() ?: return@withTransaction "Carreira indisponível."
        if (save.playerTeamId != expected.playerTeamId || save.academyProspects != expected.academyProspects) {
            return@withTransaction "A lista da base mudou. Selecione a promessa novamente."
        }
        val prospects = parseProspects(save.academyProspects).toMutableList()
        if (!prospects.remove(prospect)) return@withTransaction "Promessa indisponível na base."
        val updated = save.copy(academyProspects = Gson().toJson(prospects))
        if (!promote) {
            repository.saveGameSave(updated)
            return@withTransaction "Promessa dispensada."
        }
        registerPromotion(repository, updated, prospect, PROMOTION_COST)
    }

    internal suspend fun revealProspect(repository: GameRepository, expected: GameSave): String =
        repository.withTransaction {
            val save = repository.getGameSave() ?: return@withTransaction "Carreira indisponível."
            if (save != expected) return@withTransaction "A carreira mudou. Abra novamente a confirmação."
            val club = repository.getTeam(save.playerTeamId) ?: return@withTransaction "Clube indisponível."
            val prospect = parseProspects(generateInitialProspects(club.country)).first()
            registerPromotion(repository, save, prospect, REVEAL_COST)
        }

    private suspend fun registerPromotion(
        repository: GameRepository,
        save: GameSave,
        prospect: AcademyProspect,
        cost: Long
    ): String {
        if (save.bankBalance < cost) return "Saldo insuficiente para promover a promessa."
        if (repository.getPlayerCountByTeam(save.playerTeamId) >= ProcessTransfersUseCase.MAX_ROSTER_SIZE) {
            return "Elenco principal cheio."
        }
        require(prospect.name.isNotBlank() && prospect.age > 0 && prospect.position.isNotBlank() &&
            prospect.force in 1..99 && prospect.potential in 1..99) { "Dados inválidos na promessa da base." }

        repository.savePlayers(listOf(Player(
            teamId = save.playerTeamId, name = prospect.name, position = prospect.position,
            force = prospect.force, potential = prospect.potential, age = prospect.age,
            salary = prospect.force * 100L
        )))
        repository.saveGameSave(save.copy(bankBalance = save.bankBalance - cost))
        repository.saveTransaction(TransactionRecord(
            week = save.currentWeek, season = save.currentSeason, type = "PROMOCAO_BASE",
            description = "Promoção de ${prospect.name}", amount = cost, isIncome = false
        ))
        return "${prospect.name} promovido ao elenco profissional."
    }
}

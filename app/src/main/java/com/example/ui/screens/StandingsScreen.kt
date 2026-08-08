package com.example.ui.screens

import com.example.ui.viewmodel.*

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.example.ui.theme.*
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.data.PlayerDataParser
import com.example.data.ParsedJsonResult
import com.example.R
import com.example.data.*
import com.example.ui.viewmodel.GameViewModel
import com.example.ui.viewmodel.MatchViewModel
import com.example.ui.viewmodel.TransfersViewModel
import com.example.ui.viewmodel.SquadViewModel
import com.example.ui.viewmodel.SaveManagerViewModel
import com.example.ui.viewmodel.AppViewModelFactory
import coil.compose.rememberAsyncImagePainter


@Composable
fun StandingsTab(viewModel: GameViewModel) {
    val allTeams by viewModel.allTeams.collectAsStateWithLifecycle()
    val allPlayers by viewModel.allPlayers.collectAsStateWithLifecycle()
    val allFixtures by viewModel.allFixtures.collectAsStateWithLifecycle()
    val selectedCountry by viewModel.selectedCountry.collectAsStateWithLifecycle()

    var selectedLeague by remember { mutableStateOf("SERIE_A") }
    var selectedSubTab by remember { mutableStateOf("grupos") }
    var selectedGroupLetter by remember { mutableStateOf("A") }
    var mainViewMode by remember { mutableStateOf("CLASSIFICACAO") }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CardSurfaceDark, RoundedCornerShape(10.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                Pair("CLASSIFICACAO", "🏆 Classificação"),
                Pair("ARTILHARIA", "⚽ Artilharia")
            ).forEach { (mode, title) ->
                val isActive = mainViewMode == mode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isActive) TurfDeepGreen else Color.Transparent)
                        .clickable { mainViewMode = mode }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        title,
                        fontSize = 12.sp,
                        color = if (isActive) AccentLime else Color.Gray,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        if (mainViewMode == "ARTILHARIA") {
            TopScorersView(allPlayers = allPlayers, allTeams = allTeams)
        } else {

        val hierarchy = remember(selectedCountry) { LeagueHierarchyLoader.getHierarchyForCountry(selectedCountry) }
        val labels = remember(hierarchy, selectedCountry) {
            val list = mutableListOf<Pair<String, String>>()
            list.addAll(listOf(
                Pair("SERIE_A", hierarchy.divisions.find { it.code == "SERIE_A" }?.name ?: "Série A"),
                Pair("SERIE_B", hierarchy.divisions.find { it.code == "SERIE_B" }?.name ?: "Série B"),
                Pair("SERIE_C", hierarchy.divisions.find { it.code == "SERIE_C" }?.name ?: "Série C")
            ))
            if (selectedCountry == "Brasil") {
                list.add(Pair("SERIE_C_PH2_A", "Série C - Gp A"))
                list.add(Pair("SERIE_C_PH2_B", "Série C - Gp B"))
            }
            list.addAll(listOf(
                Pair("SERIE_D", hierarchy.divisions.find { it.code == "SERIE_D" }?.name ?: "Série D"),
                Pair("COPA", DefaultData.getCompetitionName("COPA", selectedCountry)),
                Pair("CONTINENTAL_T1", DefaultData.getCompetitionName("CONTINENTAL_T1", selectedCountry)),
                Pair("CONTINENTAL_T2", DefaultData.getCompetitionName("CONTINENTAL_T2", selectedCountry)),
                Pair("CONTINENTAL_T3", DefaultData.getCompetitionName("CONTINENTAL_T3", selectedCountry)),
                Pair("WORLD_CUP", DefaultData.getCompetitionName("WORLD_CUP", selectedCountry))
            ))
            list
        }

        // Standings Filter
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .background(CardSurfaceDark, RoundedCornerShape(8.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            labels.forEach { (code, label) ->
                val isActive = selectedLeague == code
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isActive) TurfDeepGreen else Color.Transparent)
                        .clickable { selectedLeague = code }
                        .padding(vertical = 10.dp, horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        fontSize = 11.sp,
                        color = if (isActive) Color.White else Color.Gray,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        val isContinentalWithGroups = selectedLeague in listOf("CONTINENTAL_T1", "CONTINENTAL_T2", "WORLD_CUP")

        if (isContinentalWithGroups) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    Pair("grupos", "Fase de Grupos"),
                    Pair("eliminatoria", "Fase Final")
                ).forEach { (subCode, title) ->
                    val isSubActive = selectedSubTab == subCode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSubActive) TurfDeepGreen else CardSurfaceDark)
                            .clickable { selectedSubTab = subCode }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(title, color = if (isSubActive) Color.White else Color.Gray, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        val isKnockout = if (isContinentalWithGroups) {
            selectedSubTab == "eliminatoria"
        } else {
            selectedLeague in listOf("COPA", "CONTINENTAL_T3")
        }

        if (isContinentalWithGroups && selectedSubTab == "grupos") {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ('A'..'H').forEach { char ->
                    val letter = char.toString()
                    val isLetterActive = selectedGroupLetter == letter
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isLetterActive) TurfDeepGreen else CardSurfaceDark)
                            .clickable { selectedGroupLetter = letter }
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Grupo $letter", color = if (isLetterActive) Color.White else Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            val groupCode = selectedLeague + "_GP_" + selectedGroupLetter
            val groupFixtures = allFixtures.filter { it.competitionType == groupCode }
            val groupTeamIds = groupFixtures.flatMap { listOf(it.homeTeamId, it.awayTeamId) }.distinct().filter { it != -1L && it != 0L }
            val groupTeams = groupTeamIds.map { id ->
                allTeams.find { it.id == id } ?: GlobalFootballSystem.getVirtualTeam(id)
            }

            val groupStandings = remember(groupCode, allFixtures, groupTeams) {
                val map = groupTeams.associateWith { StandingRow(it.name) }.toMutableMap()
                val playedFixtures = groupFixtures.filter { it.isPlayed }

                for (f in playedFixtures) {
                    val homeT = groupTeams.find { it.id == f.homeTeamId }
                    val awayT = groupTeams.find { it.id == f.awayTeamId }
                    val hG = f.homeScore ?: 0
                    val aG = f.awayScore ?: 0

                    if (homeT != null && awayT != null) {
                        val hRow = map[homeT] ?: continue
                        val aRow = map[awayT] ?: continue

                        hRow.gf += hG
                        hRow.ga += aG
                        aRow.gf += aG
                        aRow.ga += hG

                        hRow.gp += 1
                        aRow.gp += 1

                        when {
                            hG > aG -> {
                                hRow.pts += 3
                                hRow.w += 1
                                aRow.l += 1
                            }
                            aG > hG -> {
                                aRow.pts += 3
                                aRow.w += 1
                                hRow.l += 1
                            }
                            else -> {
                                hRow.pts += 1
                                aRow.pts += 1
                                hRow.d += 1
                                aRow.d += 1
                            }
                        }
                    }
                }

                map.entries.sortedWith(
                    compareByDescending<Map.Entry<Team, StandingRow>> { it.value.pts }
                        .thenByDescending { it.value.w }
                        .thenByDescending { it.value.gf - it.value.ga }
                        .thenByDescending { it.value.gf }
                ).map { it.key to it.value }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("#", modifier = Modifier.width(18.dp), color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text("Clube", modifier = Modifier.weight(1f), color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text("PTS", modifier = Modifier.width(32.dp), color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            Text("J", modifier = Modifier.width(20.dp), color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            Text("V", modifier = Modifier.width(20.dp), color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            Text("E", modifier = Modifier.width(20.dp), color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            Text("D", modifier = Modifier.width(20.dp), color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            Text("GP", modifier = Modifier.width(22.dp), color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            Text("GC", modifier = Modifier.width(22.dp), color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            Text("SG", modifier = Modifier.width(24.dp), color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        }
                    }
                }

                items(groupStandings.size) { index ->
                    val (team, row) = groupStandings[index]
                    val pos = index + 1
                    val isPlayer = team.isPlayerControlled
                    val isQualified = pos <= 2
                    val posColor = if (isQualified) AccentLime else Color.White

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = if (isPlayer) TurfDeepGreen.copy(alpha = 0.5f) else CardSurfaceDark),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "$pos",
                                modifier = Modifier.width(18.dp),
                                color = posColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            TeamBadge(logoUrl = team.logoUrl, teamName = team.name, size = 16.dp)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${team.name} (${team.country.take(3).uppercase()})",
                                modifier = Modifier.weight(1f),
                                color = if (isPlayer) AccentLime else Color.White,
                                fontSize = 11.sp,
                                fontWeight = if (isPlayer) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text("${row.pts}", modifier = Modifier.width(32.dp), color = MaterialTheme.colorScheme.onBackground, fontSize = 12.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                            Text("${row.gp}", modifier = Modifier.width(20.dp), color = Color.Gray, fontSize = 11.sp, textAlign = TextAlign.Center)
                            Text("${row.w}", modifier = Modifier.width(20.dp), color = Color.Gray, fontSize = 11.sp, textAlign = TextAlign.Center)
                            Text("${row.d}", modifier = Modifier.width(20.dp), color = Color.Gray, fontSize = 11.sp, textAlign = TextAlign.Center)
                            Text("${row.l}", modifier = Modifier.width(20.dp), color = Color.Gray, fontSize = 11.sp, textAlign = TextAlign.Center)
                            Text("${row.gf}", modifier = Modifier.width(22.dp), color = Color.Gray, fontSize = 11.sp, textAlign = TextAlign.Center)
                            Text("${row.ga}", modifier = Modifier.width(22.dp), color = Color.Gray, fontSize = 11.sp, textAlign = TextAlign.Center)
                            Text("${row.gf - row.ga}", modifier = Modifier.width(24.dp), color = if (row.gf - row.ga >= 0) AccentLime else Color.Red, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        }
                    }
                }

                item {
                    Text(
                        text = "Partidas do Grupo",
                        color = AccentGold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }

                items(groupFixtures.size) { matchIdx ->
                    val f = groupFixtures[matchIdx]
                    val homeTeam = allTeams.find { it.id == f.homeTeamId } ?: GlobalFootballSystem.getVirtualTeam(f.homeTeamId)
                    val awayTeam = allTeams.find { it.id == f.awayTeamId } ?: GlobalFootballSystem.getVirtualTeam(f.awayTeamId)

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1.2f)
                            ) {
                                TeamBadge(logoUrl = homeTeam.logoUrl, teamName = homeTeam.name, size = 24.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    homeTeam.name,
                                    color = if (homeTeam.isPlayerControlled) AccentLime else MaterialTheme.colorScheme.onBackground,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.weight(0.8f)
                            ) {
                                if (f.isPlayed) {
                                    Text(
                                        "${f.homeScore} - ${f.awayScore}",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                } else {
                                    Text(
                                        "VS (Sem ${f.week})",
                                        color = Color.Gray,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier.weight(1.2f)
                            ) {
                                Text(
                                    awayTeam.name,
                                    color = if (awayTeam.isPlayerControlled) AccentLime else MaterialTheme.colorScheme.onBackground,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                TeamBadge(logoUrl = awayTeam.logoUrl, teamName = awayTeam.name, size = 24.dp)
                            }
                        }
                    }
                }
            }
        } else if (isKnockout) {
            val compFixtures = allFixtures.filter { it.competitionType == selectedLeague }
            if (compFixtures.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("Nenhuma partida agendada para este torneio.", color = Color.Gray, fontSize = 13.sp)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Group fixtures by week
                    val grouped = compFixtures.groupBy { it.week }.toSortedMap()
                    grouped.forEach { (weekNum, matches) ->
                        val phaseTitle = when {
                            selectedLeague.contains("CONTINENTAL_T1") || selectedLeague.contains("CONTINENTAL_T2") || selectedLeague == "LIBERTADORES" || selectedLeague == "SULAMERICANA" -> {
                                when (weekNum) {
                                    in 1..18 -> "Fase de Grupos (Semana $weekNum)"
                                    21, 22 -> "Play-Offs de Acesso"
                                    26, 27 -> "Oitavas de Final (${if (weekNum == 26) "Jogo de Ida" else "Jogo de Volta"})"
                                    30, 31 -> "Quartas de Final (${if (weekNum == 30) "Jogo de Ida" else "Jogo de Volta"})"
                                    34, 35 -> "Semifinais (${if (weekNum == 34) "Jogo de Ida" else "Jogo de Volta"})"
                                    36 -> "🏆 GRANDE FINAL (Jogo Único)"
                                    else -> "Fase Eliminatória (Semana $weekNum)"
                                }
                            }
                            selectedLeague == "COPA" -> {
                                when (weekNum) {
                                    3 -> "1ª Fase"
                                    7 -> "2ª Fase"
                                    11 -> "3ª Fase"
                                    15 -> "4ª Fase"
                                    19, 20 -> "Oitavas de Final (${if (weekNum == 19) "Ida" else "Volta"})"
                                    24, 25 -> "Quartas de Final (${if (weekNum == 24) "Ida" else "Volta"})"
                                    29, 30 -> "Semifinais (${if (weekNum == 29) "Ida" else "Volta"})"
                                    34, 35 -> "🏆 GRANDE FINAL (${if (weekNum == 34) "Jogo 1" else "Jogo 2"})"
                                    else -> "Copa do Brasil (Semana $weekNum)"
                                }
                            }
                            selectedLeague == "WORLD" || selectedLeague == "WORLD_CUP" -> {
                                when (weekNum) {
                                    37 -> "Oitavas de Final"
                                    38 -> "Quartas de Final"
                                    39 -> "Semifinais"
                                    40 -> "🏆 GRANDE FINAL DO SUPER MUNDIAL DE CLUBES 🌍"
                                    else -> "Super Mundial de Clubes (Semana $weekNum)"
                                }
                            }
                            selectedLeague.startsWith("SERIE_D_") -> {
                                when (selectedLeague) {
                                    "SERIE_D_O64" -> "Segunda Fase (64 Avos)"
                                    "SERIE_D_O32" -> "Terceira Fase (32 Avos)"
                                    "SERIE_D_O16" -> "Oitavas de Final"
                                    "SERIE_D_QF" -> "Quartas de Final (Acesso)"
                                    "SERIE_D_SF" -> "Semifinais"
                                    "SERIE_D_F" -> "🏆 GRANDE FINAL"
                                    "SERIE_D_PE" -> "Repescagem de Acesso"
                                    else -> "Série D - Fase Eliminatória"
                                }
                            }
                            else -> "Rodada / Fase (Semana $weekNum)"
                        }

                        item {
                            Text(
                                text = phaseTitle,
                                color = AccentGold,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        }
                        items(matches.size) { matchIdx ->
                            val f = matches[matchIdx]
                            val homeTeam = allTeams.find { it.id == f.homeTeamId } ?: GlobalFootballSystem.getVirtualTeam(f.homeTeamId)
                            val awayTeam = allTeams.find { it.id == f.awayTeamId } ?: GlobalFootballSystem.getVirtualTeam(f.awayTeamId)

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        // Home Team Name + Badge
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1.2f)
                                        ) {
                                            TeamBadge(logoUrl = homeTeam.logoUrl, teamName = homeTeam.name, size = 24.dp)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                homeTeam.name,
                                                color = if (homeTeam.isPlayerControlled) AccentLime else MaterialTheme.colorScheme.onBackground,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                fontWeight = if (homeTeam.isPlayerControlled) FontWeight.Bold else FontWeight.Normal
                                            )
                                        }

                                        // Score / VS
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center,
                                            modifier = Modifier.weight(1.0f)
                                        ) {
                                            if (f.isPlayed) {
                                                val scoreText = if (f.homePenalties != null && f.awayPenalties != null) {
                                                    "${f.homeScore} - ${f.awayScore} (${f.homePenalties}x${f.awayPenalties} pen)"
                                                } else {
                                                    "${f.homeScore} - ${f.awayScore}"
                                                }
                                                Text(
                                                    scoreText,
                                                    color = Color.White,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            } else {
                                                Text(
                                                    "VS",
                                                    color = Color.Gray,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }

                                        // Away Team Name + Badge
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.End,
                                            modifier = Modifier.weight(1.2f)
                                        ) {
                                            Text(
                                                awayTeam.name,
                                                color = if (awayTeam.isPlayerControlled) AccentLime else MaterialTheme.colorScheme.onBackground,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                fontWeight = if (awayTeam.isPlayerControlled) FontWeight.Bold else FontWeight.Normal
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            TeamBadge(logoUrl = awayTeam.logoUrl, teamName = awayTeam.name, size = 24.dp)
                                        }
                                    }

                                    // Champion banner if final played
                                    val isFinal = weekNum == 36 || (selectedLeague == "COPA" && weekNum == 35) || (selectedLeague == "WORLD" && weekNum == 38)
                                    if (f.isPlayed && isFinal && f.homeScore != null && f.awayScore != null) {
                                        val winnerId = when {
                                            f.homeScore > f.awayScore -> f.homeTeamId
                                            f.awayScore > f.homeScore -> f.awayTeamId
                                            (f.homePenalties ?: 0) > (f.awayPenalties ?: 0) -> f.homeTeamId
                                            else -> f.awayTeamId
                                        }
                                        val champTeam = if (winnerId == homeTeam.id) homeTeam else awayTeam
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Surface(
                                            color = AccentGold.copy(alpha = 0.15f),
                                            shape = RoundedCornerShape(4.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "🏆 CAMPEÃO: ${champTeam.name.uppercase()}",
                                                color = AccentGold,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Black,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Standard standings rendering
            val leagueTeams = allTeams.filter {
                if (it.id <= 0L) return@filter false
                if (selectedLeague == "SERIE_C_PH2_A" || selectedLeague == "SERIE_C_PH2_B") {
                    val teamIds = allFixtures.filter { it.competitionType == selectedLeague }.flatMap { listOf(it.homeTeamId, it.awayTeamId) }.distinct()
                    teamIds.contains(it.id)
                } else {
                    it.country == selectedCountry && it.division == when (selectedLeague) {
                        "SERIE_A" -> 1
                        "SERIE_B" -> 2
                        "SERIE_C" -> 3
                        else -> 4
                    }
                }
            }

            val standings = remember(selectedLeague, allFixtures, leagueTeams) {
                val map = leagueTeams.associateWith { StandingRow(it.name) }.toMutableMap()
                val playedFixtures = allFixtures.filter { it.competitionType == selectedLeague && it.isPlayed }

                for (f in playedFixtures) {
                    val homeT = leagueTeams.find { it.id == f.homeTeamId }
                    val awayT = leagueTeams.find { it.id == f.awayTeamId }
                    val hG = f.homeScore ?: 0
                    val aG = f.awayScore ?: 0

                    if (homeT != null && awayT != null) {
                        val hRow = map[homeT] ?: continue
                        val aRow = map[awayT] ?: continue

                        hRow.gf += hG
                        hRow.ga += aG
                        aRow.gf += aG
                        aRow.ga += hG

                        hRow.gp += 1
                        aRow.gp += 1

                        when {
                            hG > aG -> {
                                hRow.pts += 3
                                hRow.w += 1
                                aRow.l += 1
                            }
                            aG > hG -> {
                                aRow.pts += 3
                                aRow.w += 1
                                hRow.l += 1
                            }
                            else -> {
                                hRow.pts += 1
                                aRow.pts += 1
                                hRow.d += 1
                                aRow.d += 1
                            }
                        }
                    }
                }

                map.entries.sortedWith(
                    compareByDescending<Map.Entry<Team, StandingRow>> { it.value.pts }
                        .thenByDescending { it.value.w }
                        .thenByDescending { it.value.gf - it.value.ga }
                        .thenByDescending { it.value.gf }
                ).map { Pair(it.key, it.value) }
            }

            // Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CardSurfaceDark, RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("#", modifier = Modifier.width(18.dp), color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("Clube", modifier = Modifier.weight(1f), color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("PTS", modifier = Modifier.width(32.dp), color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text("J", modifier = Modifier.width(20.dp), color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text("V", modifier = Modifier.width(20.dp), color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text("E", modifier = Modifier.width(20.dp), color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text("D", modifier = Modifier.width(20.dp), color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text("GP", modifier = Modifier.width(22.dp), color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text("GC", modifier = Modifier.width(22.dp), color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text("SG", modifier = Modifier.width(24.dp), color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) {
                items(standings.size) { idx ->
                    val (team, sRow) = standings[idx]
                    val rank = idx + 1
                    val isPlayer = team.isPlayerControlled

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isPlayer) TurfDeepGreen.copy(alpha = 0.5f) else Color.Transparent)
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "$rank",
                            modifier = Modifier.width(18.dp),
                            color = when (rank) {
                                1 -> AccentGold
                                2, 3, 4 -> AccentLime
                                else -> Color.White
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        TeamBadge(logoUrl = team.logoUrl, teamName = team.name, size = 16.dp)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            team.name,
                            modifier = Modifier.weight(1f),
                            color = if (isPlayer) AccentLime else Color.White,
                            fontSize = 12.sp,
                            fontWeight = if (isPlayer) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text("${sRow.pts}", modifier = Modifier.width(32.dp), color = MaterialTheme.colorScheme.onBackground, fontSize = 12.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                        Text("${sRow.gp}", modifier = Modifier.width(20.dp), color = Color.Gray, fontSize = 11.sp, textAlign = TextAlign.Center)
                        Text("${sRow.w}", modifier = Modifier.width(20.dp), color = Color.Gray, fontSize = 11.sp, textAlign = TextAlign.Center)
                        Text("${sRow.d}", modifier = Modifier.width(20.dp), color = Color.Gray, fontSize = 11.sp, textAlign = TextAlign.Center)
                        Text("${sRow.l}", modifier = Modifier.width(20.dp), color = Color.Gray, fontSize = 11.sp, textAlign = TextAlign.Center)
                        Text("${sRow.gf}", modifier = Modifier.width(22.dp), color = Color.Gray, fontSize = 11.sp, textAlign = TextAlign.Center)
                        Text("${sRow.ga}", modifier = Modifier.width(22.dp), color = Color.Gray, fontSize = 11.sp, textAlign = TextAlign.Center)
                        Text("${sRow.gf - sRow.ga}", modifier = Modifier.width(24.dp), color = if (sRow.gf - sRow.ga >= 0) AccentLime else Color.Red, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.05f))
                }
            }
        }
        }
    }
}

@Composable
fun TopScorersView(allPlayers: List<Player>, allTeams: List<Team>) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedPosFilter by remember { mutableStateOf("TODOS") }

    val filteredScorers = remember(allPlayers, searchQuery, selectedPosFilter) {
        allPlayers
            .filter { it.careerGoals > 0 }
            .filter { player ->
                if (searchQuery.isBlank()) true
                else {
                    val teamName = allTeams.find { it.id == player.teamId }?.name ?: ""
                    player.name.contains(searchQuery, ignoreCase = true) || teamName.contains(searchQuery, ignoreCase = true)
                }
            }
            .filter { player ->
                when (selectedPosFilter) {
                    "ATA" -> player.position in listOf("ST", "CF", "RW", "LW", "ATA", "PTE", "PTD")
                    "MEI" -> player.position in listOf("CAM", "CM", "CDM", "LM", "RM", "MEI", "VOL")
                    "DEF" -> player.position in listOf("CB", "LB", "RB", "LWB", "RWB", "ZAG", "LD", "LE")
                    else -> true
                }
            }
            .sortedByDescending { it.careerGoals }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Search & Filter Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Buscar jogador ou clube...", color = Color.Gray, fontSize = 12.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = AccentLime) },
            trailingIcon = if (searchQuery.isNotEmpty()) {
                { IconButton(onClick = { searchQuery = "" }) { Icon(Icons.Default.Clear, contentDescription = null, tint = Color.Gray) } }
            } else null,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = TurfDeepGreen,
                unfocusedBorderColor = CardSurfaceDark,
                focusedContainerColor = CardSurfaceDark,
                unfocusedContainerColor = CardSurfaceDark,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White
            ),
            shape = RoundedCornerShape(10.dp),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Position Filter Pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("TODOS" to "Todas Posições", "ATA" to "Atacantes", "MEI" to "Meias", "DEF" to "Defensores").forEach { (code, label) ->
                val isActive = selectedPosFilter == code
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isActive) TurfDeepGreen else CardSurfaceDark)
                        .clickable { selectedPosFilter = code }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        color = if (isActive) AccentLime else Color.Gray,
                        fontSize = 11.sp,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (filteredScorers.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.SportsSoccer, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        if (searchQuery.isNotEmpty()) "Nenhum artilheiro encontrado para '$searchQuery'."
                        else "Nenhum gol registrado na temporada até o momento.",
                        color = Color.Gray,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Top 3 Podium if not searching
                if (searchQuery.isEmpty() && selectedPosFilter == "TODOS" && filteredScorers.size >= 3) {
                    item {
                        TopScorersPodium(top3 = filteredScorers.take(3), allTeams = allTeams)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            "CLASSIFICAÇÃO GERAL DE ARTILHEIROS",
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }

                itemsIndexed(filteredScorers) { index, player ->
                    val team = allTeams.find { it.id == player.teamId }
                    val teamName = team?.name ?: "Sem Clube"
                    val isTop3 = index < 3 && searchQuery.isEmpty() && selectedPosFilter == "TODOS"
                    
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isTop3) TurfDeepGreen.copy(alpha = 0.2f) else CardSurfaceDark
                        ),
                        shape = RoundedCornerShape(10.dp),
                        border = if (isTop3) BorderStroke(1.dp, AccentGold.copy(alpha = 0.4f)) else null
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Rank Number / Badge
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when (index) {
                                            0 -> AccentGold
                                            1 -> Color(0xFFC0C0C0)
                                            2 -> Color(0xFFCD7F32)
                                            else -> CardSurfaceDark
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "#${index + 1}",
                                    color = if (index < 3) Color.Black else Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            // Team Badge
                            if (team != null) {
                                TeamBadge(logoUrl = team.logoUrl, teamName = team.name, size = 28.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                            }

                            // Player Name & Info
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    player.name,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        player.position,
                                        color = AccentLime,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text("•", color = Color.Gray, fontSize = 10.sp)
                                    Text(
                                        teamName,
                                        color = Color.Gray,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text("•", color = Color.Gray, fontSize = 10.sp)
                                    Text(
                                        "FORÇA ${player.force}",
                                        color = Color.LightGray,
                                        fontSize = 11.sp
                                    )
                                }
                            }

                            // Goals Count Badge
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(TurfDeepGreen)
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("⚽", fontSize = 12.sp)
                                    Text(
                                        "${player.careerGoals}",
                                        color = AccentGold,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TopScorersPodium(top3: List<Player>, allTeams: List<Team>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, AccentGold.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = AccentGold, modifier = Modifier.size(18.dp))
                Text("PÓDIO DE ARTILHEIROS", color = AccentGold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                // 2nd Place
                if (top3.size > 1) {
                    PodiumCard(player = top3[1], rank = 2, badgeColor = Color(0xFFC0C0C0), allTeams = allTeams, modifier = Modifier.weight(1f))
                }
                // 1st Place
                if (top3.isNotEmpty()) {
                    PodiumCard(player = top3[0], rank = 1, badgeColor = AccentGold, allTeams = allTeams, modifier = Modifier.weight(1.1f))
                }
                // 3rd Place
                if (top3.size > 2) {
                    PodiumCard(player = top3[2], rank = 3, badgeColor = Color(0xFFCD7F32), allTeams = allTeams, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun PodiumCard(player: Player, rank: Int, badgeColor: Color, allTeams: List<Team>, modifier: Modifier = Modifier) {
    val team = allTeams.find { it.id == player.teamId }
    Column(
        modifier = modifier.padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(if (rank == 1) 32.dp else 26.dp)
                .clip(CircleShape)
                .background(badgeColor),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "#$rank",
                color = Color.Black,
                fontWeight = FontWeight.Black,
                fontSize = if (rank == 1) 13.sp else 11.sp
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        if (team != null) {
            TeamBadge(logoUrl = team.logoUrl, teamName = team.name, size = if (rank == 1) 28.dp else 22.dp)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            player.name,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = if (rank == 1) 12.sp else 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            "${player.careerGoals} gols",
            color = AccentLime,
            fontWeight = FontWeight.Black,
            fontSize = if (rank == 1) 12.sp else 10.sp
        )
    }
}

class StandingRow(val teamName: String) {
    var pts = 0
    var gp = 0
    var w = 0
    var d = 0
    var l = 0
    var gf = 0
    var ga = 0
}


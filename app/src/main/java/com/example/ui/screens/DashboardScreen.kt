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
import com.example.ui.viewmodel.LeagueSelectionViewModel
import com.example.ui.viewmodel.AppViewModelFactory
import coil.compose.rememberAsyncImagePainter


@Composable
fun CareerDashboardScreen(viewModel: GameViewModel) {
    val gameSave by viewModel.gameSave.collectAsStateWithLifecycle()
    val playerTeam by viewModel.playerTeam.collectAsStateWithLifecycle()
    val playerRoster by viewModel.playerRoster.collectAsStateWithLifecycle()
    val selectedCountry by viewModel.selectedCountry.collectAsStateWithLifecycle()
    val nextFixture by viewModel.playerNextFixture.collectAsStateWithLifecycle()

    val hierarchy = remember(selectedCountry) { LeagueHierarchyLoader.getHierarchyForCountry(selectedCountry) }
    val divisionName = remember(hierarchy, playerTeam, nextFixture, selectedCountry) {
        nextFixture?.let { fix ->
            DefaultData.getCompetitionName(fix.competitionType, selectedCountry)
        } ?: run {
            val divLevel = playerTeam?.division ?: 1
            hierarchy.divisions.find { it.divisionLevel == divLevel }?.name ?: "Série A"
        }
    }

    var activeTabIndex by remember { mutableIntStateOf(0) }

    val tabs = listOf(
        Quadruple(0, "Painel", Icons.Default.Home, "dashboard_tab"),
        Quadruple(1, "Elenco", Icons.Default.Groups, "squad_tab"),
        Quadruple(2, "Tática", Icons.Default.Assessment, "tactics_tab"),
        Quadruple(3, "Treino", Icons.Default.Build, "training_tab"),
        Quadruple(4, "Mercado", Icons.Default.Storefront, "market_tab"),
        Quadruple(5, "Finanças", Icons.Default.AttachMoney, "finance_tab"),
        Quadruple(6, "Tabelas", Icons.Default.Leaderboard, "standings_tab"),
        Quadruple(7, "Técnico", Icons.Default.AccountBox, "coach_tab"),
        Quadruple(8, "Galeria", Icons.Default.EmojiEvents, "history_tab")
    )

    val saveStatus by viewModel.saveStatus.collectAsStateWithLifecycle()
    val evolutionSummary by viewModel.monthlyEvolutionSummary.collectAsStateWithLifecycle()

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(NeonMidnightBg, NeonMidnightSurface)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left Column: Coach Profile Icon & Info
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(AccentLime.copy(alpha = 0.1f), CircleShape)
                                .border(1.5.dp, AccentLime.copy(alpha = 0.3f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Person,
                                contentDescription = null,
                                tint = AccentLime,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = gameSave?.coachName ?: "Técnico",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Star,
                                    contentDescription = null,
                                    tint = AccentGold,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Reputação: ${gameSave?.coachReputation}/100",
                                    color = Color.White.copy(alpha = 0.6f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    // Right Badge: Beautiful Bank Balance Badge
                    Surface(
                        color = NeonGreenAccent.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, NeonGreenAccent.copy(alpha = 0.3f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                Icons.Default.AttachMoney,
                                contentDescription = null,
                                tint = NeonGreenAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = "R$ %,d".format(gameSave?.bankBalance ?: 0L),
                                color = NeonGreenAccent,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Bento-like mini row with club name and scheduling details
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CardSurfaceDark.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .border(1.5.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Shield,
                            contentDescription = null,
                            tint = AccentLime,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${playerTeam?.name ?: "Sem Clube"} • $divisionName",
                            color = Color.White.copy(alpha = 0.9f),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }

                    val calDate = gameSave?.let { GameCalendar.getFormattedDate(it.currentSeason, it.currentWeek) } ?: ""
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.CalendarToday,
                            contentDescription = null,
                            tint = AccentGold,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = calDate.uppercase(),
                            color = AccentGold,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 0.5.sp
                        )
                    }
                }
            }
        },
        bottomBar = {
            Column(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)
                ScrollableTabRow(
                    selectedTabIndex = activeTabIndex,
                    containerColor = NeonMidnightSurface,
                    contentColor = NeonCyanAccent,
                    edgePadding = 12.dp
                ) {
                    tabs.forEach { (index, title, icon, tag) ->
                        Tab(
                            selected = activeTabIndex == index,
                            onClick = { activeTabIndex = index },
                            modifier = Modifier.testTag(tag),
                            text = { Text(title, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            icon = { Icon(icon, contentDescription = title, modifier = Modifier.size(18.dp)) },
                            selectedContentColor = NeonCyanAccent,
                            unselectedContentColor = TextMutedBlue
                        )
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            AnimatedContent(
                targetState = activeTabIndex,
                transitionSpec = {
                    fadeIn(animationSpec = androidx.compose.animation.core.tween(200)) togetherWith fadeOut(animationSpec = androidx.compose.animation.core.tween(200))
                },
                label = "tab_transition",
                modifier = Modifier.fillMaxSize()
            ) { targetIndex ->
                when (targetIndex) {
                    0 -> DashboardTab(
                        viewModel = viewModel,
                        onNavigateToSquad = { activeTabIndex = 1 },
                        onNavigateToTactics = { activeTabIndex = 2 }
                    )
                    1 -> SquadTab(viewModel)
                    2 -> TacticsTab(viewModel)
                    3 -> TrainingScreen(
                        userTeam = playerTeam,
                        players = playerRoster,
                        onUpdateTrainingFocus = { p, focus -> viewModel.updatePlayerTrainingFocus(p, focus) },
                        onUpgradeCT = { viewModel.upgradeTrainingCenter() },
                        onAdvanceMonth = { viewModel.advanceMonthAndRunEvolution() },
                        onBack = { activeTabIndex = 0 }
                    )
                    4 -> MarketTab(viewModel)
                    5 -> FinanceTab(viewModel)
                    6 -> StandingsTab(viewModel)
                    7 -> CoachTab(viewModel)
                    8 -> HistoryTab(viewModel)
                }
            }
        }
    }

    evolutionSummary?.let { summaryList ->
        MonthlyEvolutionSummaryModal(
            summaryList = summaryList,
            onDismiss = { viewModel.dismissMonthlyEvolutionSummary() }
        )
    }

    // Overlay save feedback notification
    saveStatus?.let { message ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 100.dp, start = 24.dp, end = 24.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                tonalElevation = 6.dp,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .testTag("save_status_notification")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Save,
                        contentDescription = "Salvar",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = message,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
}

data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

data class DashboardNewsItem(
    val id: String,
    val title: String,
    val category: String, // "RESULTADOS", "TRANSFERÊNCIAS", "CLUBE"
    val description: String,
    val icon: ImageVector,
    val tag: String,
    val isHot: Boolean = false
)

@Composable
fun DashboardNewsFeedSection(
    save: GameSave,
    playerTeam: Team,
    allTeams: List<Team>,
    allFixtures: List<Fixture>,
    transactions: List<TransactionRecord>
) {
    var selectedFilter by remember { mutableStateOf("TODAS") }

    val newsList = remember(save, playerTeam, allTeams, allFixtures, transactions) {
        val items = mutableListOf<DashboardNewsItem>()

        // 1. Club specific news (if active)
        if (!save.activeNewsTitle.isNullOrBlank()) {
            items.add(
                DashboardNewsItem(
                    id = "club_news",
                    title = save.activeNewsTitle,
                    category = "CLUBE",
                    description = save.activeNewsDesc ?: "Atualização interna no clube.",
                    icon = Icons.Default.Campaign,
                    tag = "Notícia do Clube",
                    isHot = true
                )
            )
        }

        // 2. Round Results Summary
        val playedFixtures = allFixtures.filter { it.isPlayed }
        val maxWeek = playedFixtures.maxOfOrNull { it.week }

        if (maxWeek != null) {
            val roundFixtures = playedFixtures.filter { it.week == maxWeek }

            // Player team's fixture
            val playerFix = roundFixtures.find { it.homeTeamId == playerTeam.id || it.awayTeamId == playerTeam.id }
            if (playerFix != null) {
                val isHome = playerFix.homeTeamId == playerTeam.id
                val myScore = if (isHome) playerFix.homeScore ?: 0 else playerFix.awayScore ?: 0
                val oppScore = if (isHome) playerFix.awayScore ?: 0 else playerFix.homeScore ?: 0
                val oppId = if (isHome) playerFix.awayTeamId else playerFix.homeTeamId
                val oppName = allTeams.find { it.id == oppId }?.name ?: "Adversário"

                val title = when {
                    myScore > oppScore -> "VITÓRIA EXPRESSIVA DO ${playerTeam.name.uppercase()}!"
                    myScore < oppScore -> "TROPEÇO DO ${playerTeam.name.uppercase()} NA RODADA"
                    else -> "EMPATE EQUILIBRADO DO ${playerTeam.name.uppercase()}"
                }
                val desc = "${playerTeam.name} $myScore x $oppScore $oppName na ${maxWeek}ª rodada."

                items.add(
                    DashboardNewsItem(
                        id = "player_result_$maxWeek",
                        title = title,
                        category = "RESULTADOS",
                        description = desc,
                        icon = Icons.Default.SportsSoccer,
                        tag = "Rodada $maxWeek",
                        isHot = true
                    )
                )
            }

            // Top highlight match of the round
            val topMatch = roundFixtures.filter { it != playerFix }.maxByOrNull { (it.homeScore ?: 0) + (it.awayScore ?: 0) }
            if (topMatch != null) {
                val hName = allTeams.find { it.id == topMatch.homeTeamId }?.name ?: GlobalFootballSystem.getVirtualTeam(topMatch.homeTeamId).name
                val aName = allTeams.find { it.id == topMatch.awayTeamId }?.name ?: GlobalFootballSystem.getVirtualTeam(topMatch.awayTeamId).name
                val hG = topMatch.homeScore ?: 0
                val aG = topMatch.awayScore ?: 0

                items.add(
                    DashboardNewsItem(
                        id = "top_match_$maxWeek",
                        title = "DESTAQUE DA ${maxWeek}ª RODADA",
                        category = "RESULTADOS",
                        description = "$hName $hG x $aG $aName — confronto movimentado agitou os torcedores.",
                        icon = Icons.Default.SportsSoccer,
                        tag = "Rodada $maxWeek",
                        isHot = (hG + aG) >= 4
                    )
                )
            }

            // Round goals summary
            val totalGoals = roundFixtures.sumOf { (it.homeScore ?: 0) + (it.awayScore ?: 0) }
            items.add(
                DashboardNewsItem(
                    id = "round_summary_$maxWeek",
                    title = "BALANÇO DA ${maxWeek}ª RODADA",
                    category = "RESULTADOS",
                    description = "A ${maxWeek}ª rodada encerrou com $totalGoals gols anotados nos gramados.",
                    icon = Icons.Default.Assessment,
                    tag = "Rodada $maxWeek"
                )
            )
        } else {
            // Pre-season / Round 1 upcoming
            items.add(
                DashboardNewsItem(
                    id = "preseason_news",
                    title = "PRÉ-TEMPORADA E LARGADA DO CAMPEONATO",
                    category = "RESULTADOS",
                    description = "As equipes alinham a formação tática para a 1ª rodada. A expectativa é alta para a estreia!",
                    icon = Icons.Default.SportsSoccer,
                    tag = "Temporada ${save.currentSeason}",
                    isHot = true
                )
            )
        }

        // 3. Blockbuster Market Transfers
        val transferRecords = transactions.filter { it.type in listOf("COMPRA", "VENDA", "EMPRESTIMO_TOMAR") }
            .sortedByDescending { it.amount }

        if (transferRecords.isNotEmpty()) {
            val topTransfers = transferRecords.take(3)
            topTransfers.forEachIndexed { index, tx ->
                val isHighValue = tx.amount >= 3_000_000L
                val title = if (isHighValue) "TRANSFERÊNCIA BOMBÁSTICA NO MERCADO 💥" else "NEGOCIAÇÃO CONFIRMADA 📝"
                val valueFormatted = "R$ %,d".format(tx.amount)
                val desc = "${tx.description} — valor acertado de $valueFormatted."

                items.add(
                    DashboardNewsItem(
                        id = "tx_${tx.id}_$index",
                        title = title,
                        category = "TRANSFERÊNCIAS",
                        description = desc,
                        icon = Icons.Default.SwapHoriz,
                        tag = "Semana ${tx.week}",
                        isHot = isHighValue
                    )
                )
            }
        }

        // Supplementary market news
        val divName = when (playerTeam.division) {
            1 -> "Série A"
            2 -> "Série B"
            3 -> "Série C"
            else -> "Série D"
        }
        items.add(
            DashboardNewsItem(
                id = "market_gen_1",
                title = "JANELA DE TRANSFERÊNCIAS AQUECIDA 🔥",
                category = "TRANSFERÊNCIAS",
                description = "Clubes da $divName intensificam buscas por reforços e sondagens no mercado da bola.",
                icon = Icons.Default.Storefront,
                tag = "Mercado"
            )
        )

        items
    }

    val filteredNews = remember(newsList, selectedFilter) {
        when (selectedFilter) {
            "RESULTADOS" -> newsList.filter { it.category == "RESULTADOS" }
            "TRANSFERÊNCIAS" -> newsList.filter { it.category == "TRANSFERÊNCIAS" }
            else -> newsList
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(AccentGold.copy(alpha = 0.2f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Newspaper,
                        contentDescription = null,
                        tint = AccentGold,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = "FEED DE NOTÍCIAS & MERCADO",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    letterSpacing = 1.sp
                )
            }

            Surface(
                color = AccentGold.copy(alpha = 0.15f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "${filteredNews.size} NOTÍCIAS",
                    color = AccentGold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
            border = BorderStroke(
                width = 1.2.dp,
                brush = Brush.horizontalGradient(listOf(PolishSoftBlueBorder.copy(alpha = 0.4f), Color.Transparent))
            ),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Filter Tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(12.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("TODAS", "RESULTADOS", "TRANSFERÊNCIAS").forEach { filter ->
                        val isSelected = selectedFilter == filter
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) TurfDeepGreen else Color.Transparent)
                                .clickable { selectedFilter = filter }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = filter,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) AccentLime else Color.Gray
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (filteredNews.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Nenhuma notícia nesta categoria no momento.",
                            color = Color.Gray,
                            fontSize = 12.sp
                        )
                    }
                } else {
                    filteredNews.forEachIndexed { index, news ->
                        if (index > 0) {
                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.08f),
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                        }

                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val (catBg, catTxt) = when (news.category) {
                                        "RESULTADOS" -> Pair(Color(0xFFE8F5E9), Color(0xFF2E7D32))
                                        "TRANSFERÊNCIAS" -> Pair(Color(0xFFFFF3E0), Color(0xFFE65100))
                                        else -> Pair(PolishPurpleContainer, PolishOnPurpleContainer)
                                    }

                                    Surface(
                                        color = catBg,
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = news.category,
                                            color = catTxt,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Black,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }

                                    Text(
                                        text = "• ${news.tag}",
                                        color = Color.Gray,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                if (news.isHot) {
                                    Surface(
                                        color = Color(0xFFFFEBEE),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = "🔥 DESTAQUE",
                                            color = Color(0xFFC62828),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Black,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = news.icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .padding(top = 2.dp)
                                )

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = news.title,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        lineHeight = 16.sp
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = news.description,
                                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp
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
fun DashboardTab(
    viewModel: GameViewModel,
    onNavigateToSquad: () -> Unit,
    onNavigateToTactics: () -> Unit
) {
    val saveState by viewModel.gameSave.collectAsStateWithLifecycle()
    val nextFixture by viewModel.playerNextFixture.collectAsStateWithLifecycle()
    val playerTeam by viewModel.playerTeam.collectAsStateWithLifecycle()
    val allTeams by viewModel.allTeams.collectAsStateWithLifecycle()

    // Buscar times com fallback seguro para time virtual caso seja nulo ou carregando
    val homeTeam = remember(nextFixture, allTeams) {
        nextFixture?.let { fix ->
            allTeams.find { it.id == fix.homeTeamId } 
                ?: GlobalFootballSystem.getVirtualTeam(fix.homeTeamId)
        }
    }

    val awayTeam = remember(nextFixture, allTeams) {
        nextFixture?.let { fix ->
            allTeams.find { it.id == fix.awayTeamId } 
                ?: GlobalFootballSystem.getVirtualTeam(fix.awayTeamId)
        }
    }

    val roster by viewModel.playerRoster.collectAsStateWithLifecycle()
    val allFixtures by viewModel.allFixtures.collectAsStateWithLifecycle()
    val formation by viewModel.playerFormation.collectAsStateWithLifecycle()
    val style by viewModel.playerStyle.collectAsStateWithLifecycle()
    val selectedCountry by viewModel.selectedCountry.collectAsStateWithLifecycle()
    val transactionHistory by viewModel.transactionHistory.collectAsStateWithLifecycle()

    val isSimulatingSeason by viewModel.isSimulatingSeason.collectAsStateWithLifecycle()
    val simWeek by viewModel.simulationCurrentWeek.collectAsStateWithLifecycle()
    val simCompName by viewModel.simulationCompetitionName.collectAsStateWithLifecycle()
    val simMatchInfo by viewModel.simulationMatchInfo.collectAsStateWithLifecycle()
    val simLogs by viewModel.simulationLogs.collectAsStateWithLifecycle()

    val s = saveState
    val pTeam = playerTeam
    if (pTeam == null || s == null) return

    // Calculate dynamic team position
    val playerTeamPosition = remember(allFixtures, allTeams, pTeam) {
        val selectedLeague = when (pTeam.division) {
            1 -> "SERIE_A"
            2 -> "SERIE_B"
            3 -> "SERIE_C"
            else -> "SERIE_D"
        }
        val leagueTeams = allTeams.filter { it.country == pTeam.country && it.division == pTeam.division }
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

        val sorted = map.entries.sortedWith(
            compareByDescending<Map.Entry<Team, StandingRow>> { it.value.pts }
                .thenByDescending { it.value.w }
                .thenByDescending { it.value.gf - it.value.ga }
                .thenByDescending { it.value.gf }
        ).map { it.key }
        
        val idx = sorted.indexOfFirst { it.id == pTeam.id }
        if (idx != -1) idx + 1 else 1
    }

    // Calculate average energy
    val averageEnergy = remember(roster) {
        if (roster.isNotEmpty()) roster.sumOf { it.energy } / roster.size else 100
    }

    // Featured player
    val featuredPlayer = remember(roster) {
        roster.maxByOrNull { it.force }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Next opponent display / Active Simulation Header
        if (isSimulatingSeason) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.dp, AccentLime.copy(alpha = 0.6f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SIMULAÇÃO EM ANDAMENTO ⚡",
                            color = AccentLime,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        )
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = AccentLime,
                            strokeWidth = 2.dp
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Semana $simWeek de 45",
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = simCompName,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = simMatchInfo,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else if (nextFixture != null) {
            val fix = nextFixture!!
            val isHome = fix.homeTeamId == s.playerTeamId
            val opponentId = if (isHome) fix.awayTeamId else fix.homeTeamId
            val dbOpponent = allTeams.find { it.id == opponentId }
            val virtualOpponent = if (dbOpponent == null) GlobalFootballSystem.getVirtualTeam(opponentId) else null
            val opponentName = dbOpponent?.name ?: virtualOpponent?.name ?: "CPU"
            val opponentRating = dbOpponent?.rating ?: virtualOpponent?.rating ?: 50
            val opponentLogo = dbOpponent?.logoUrl ?: DefaultData.getLogoForTeam(opponentName, selectedCountry)

            val diff = opponentRating - pTeam.rating
            val (diffLabel, diffBg, diffText) = when {
                diff > 5 -> Triple("DIFÍCIL", PolishSoftPinkBg, PolishSoftPinkText)
                diff < -5 -> Triple("FÁCIL", Color(0xFFE8F5E9), Color(0xFF2E7D32))
                else -> Triple("MÉDIO", Color(0xFFFFF3E0), Color(0xFFE65100))
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PRÓXIMO COMPROMISSO",
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        )

                        Surface(
                            color = diffBg,
                            shape = RoundedCornerShape(4.dp),
                        ) {
                            Text(
                                text = diffLabel,
                                color = diffText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Player Team (Home or Away)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            TeamBadge(
                                teamName = pTeam.name,
                                logoUrl = pTeam.logoUrl,
                                size = 56.dp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                pTeam.name,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "FORÇA: ${pTeam.rating}",
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // VERSUS Central display
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "VS",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (isHome) pTeam.stadiumName.uppercase() else "FORA DE CASA",
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        }

                        // Opponent
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            TeamBadge(
                                teamName = opponentName,
                                logoUrl = opponentLogo,
                                size = 56.dp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                opponentName,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "FORÇA: $opponentRating",
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Match Details
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Estádio", fontSize = 10.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f))
                            Text(
                                if (isHome) pTeam.stadiumName else dbOpponent?.stadiumName ?: "Estádio Olímpico",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Campeonato", fontSize = 10.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f))
                            Text(
                                DefaultData.getCompetitionName(fix.competitionType, selectedCountry),
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Play Match CTA button
                    Button(
                        onClick = { viewModel.startLiveMatch(fix) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("play_match_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = CircleShape
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayCircle,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "INICIAR PARTIDA",
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        } else {
            // Free week / rest
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.Bed, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("SEM JOGO NESTA SEMANA", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("Seu clube está de folga nesta rodada do calendário.", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f), fontSize = 13.sp, textAlign = TextAlign.Center)
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = { viewModel.skipLiveMatch() },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                        shape = CircleShape
                    ) {
                        Text(
                            text = "AVANÇAR CALENDÁRIO",
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Season Simulator Panel on Painel (Dashboard) tab
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "SIMULADOR DE TEMPORADA",
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Simula as rodadas do calendário de forma acelerada.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (isSimulatingSeason) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, AccentLime.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Simulando Semana $simWeek de 45...",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = AccentLime
                                )
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = AccentLime,
                                    strokeWidth = 2.dp
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Campeonato: $simCompName",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Resultado: $simMatchInfo",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (simLogs.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Histórico Recente:",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = Color.Gray
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Column {
                                    simLogs.take(3).forEach { log ->
                                        Text(
                                            text = log,
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { viewModel.stopSeasonSimulation() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Red, contentColor = Color.White),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("stop_season_simulation_button"),
                        shape = CircleShape
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("PARAR SIMULAÇÃO", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                } else {
                    Button(
                        onClick = { viewModel.startSeasonSimulation() },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = TurfDeepGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("start_season_simulation_button"),
                        shape = CircleShape
                    ) {
                        Icon(Icons.Default.FastForward, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("SIMULAR TEMPORADA", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }

        // Quick Stats Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Position card
            Card(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "POSIÇÃO ATUAL",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${playerTeamPosition}º",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val hierarchy = remember(selectedCountry) { LeagueHierarchyLoader.getHierarchyForCountry(selectedCountry) }
                        val divName = remember(hierarchy, pTeam) {
                            hierarchy.divisions.find { it.divisionLevel == pTeam.division }?.name ?: "Série A"
                        }
                        Text(
                            text = if (playerTeamPosition <= 4) "▲ G4" else divName,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (playerTeamPosition <= 4) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                    Text(
                        text = if (playerTeamPosition <= 4) "Zona de Acesso" else "Meio da Tabela",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }

            // Average Energy Card
            Card(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "ENERGIA MÉDIA",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    // Linear progress bar
                    LinearProgressIndicator(
                        progress = averageEnergy.toFloat() / 100f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape),
                        color = if (averageEnergy > 75) Color(0xFF2E7D32) else if (averageEnergy > 55) Color(0xFFE65100) else Color.Red,
                        trackColor = Color.White.copy(alpha = 0.4f)
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${averageEnergy}% - ${if (averageEnergy > 75) "Elenco Pronto" else if (averageEnergy > 55) "Elenco Cansado" else "Exausto"}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Feed de Notícias & Mercado
        DashboardNewsFeedSection(
            save = s,
            playerTeam = pTeam,
            allTeams = allTeams,
            allFixtures = allFixtures,
            transactions = transactionHistory
        )

        // Current Tactics Section
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "TÁTICA ATUAL",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                letterSpacing = 1.sp
            )
            
            Spacer(modifier = Modifier.height(8.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
                border = BorderStroke(
                    width = 1.2.dp,
                    brush = Brush.horizontalGradient(listOf(PolishSoftBlueBorder.copy(alpha = 0.4f), Color.Transparent))
                ),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.clickable { onNavigateToTactics() }) {
                            Text(
                                text = "ESQUEMA",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "$formation • $style",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .background(PolishPurpleContainer, CircleShape)
                                    .clickable { onNavigateToTactics() },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("T", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PolishOnPurpleContainer)
                            }
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .background(PolishPurpleContainer, CircleShape)
                                    .clickable { onNavigateToSquad() },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("M", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PolishOnPurpleContainer)
                            }
                        }
                    }
                }
            }
        }
    }
}


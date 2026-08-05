package com.example.ui.screens

import com.example.ui.viewmodel.*

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.GlobalFootballSystem
import com.example.data.Player
import com.example.data.Team
import com.example.ui.theme.*
import com.example.ui.viewmodel.GameViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamAndPlayerEditorScreen(
    viewModel: GameViewModel,
    onBack: () -> Unit
) {
    // Ensure save slot is active for accessing database
    LaunchedEffect(Unit) {
        viewModel.ensureSaveActiveForEditor()
    }

    val allTeams by viewModel.allTeams.collectAsStateWithLifecycle()
    val allPlayers by viewModel.allPlayers.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0: Times, 1: Jogadores

    // Team Editor Filters & Dialog State
    var teamSearchQuery by remember { mutableStateOf("") }
    var selectedTeamCountryFilter by remember { mutableStateOf("Todos") }
    var selectedTeamDivisionFilter by remember { mutableIntStateOf(0) } // 0 = Todos
    var editingTeam by remember { mutableStateOf<Team?>(null) }
    var isCreatingTeam by remember { mutableStateOf(false) }
    var teamToDelete by remember { mutableStateOf<Team?>(null) }

    // Player Editor Filters & Dialog State
    var playerSearchQuery by remember { mutableStateOf("") }
    var selectedPlayerTeamFilter by remember { mutableStateOf<Long?>(null) } // null = Todos
    var selectedPositionFilter by remember { mutableStateOf("Todas") }
    var editingPlayer by remember { mutableStateOf<Player?>(null) }
    var isCreatingPlayer by remember { mutableStateOf(false) }
    var playerToDelete by remember { mutableStateOf<Player?>(null) }
    var playerToTransfer by remember { mutableStateOf<Player?>(null) }

    val countries = remember(allTeams) {
        listOf("Todos") + (GlobalFootballSystem.keys + allTeams.map { it.country }).distinct().sorted()
    }

    LaunchedEffect(selectedPlayerTeamFilter) {
        selectedPlayerTeamFilter?.let { teamId ->
            viewModel.ensureRosterForTeam(teamId)
        }
    }

    LaunchedEffect(editingTeam) {
        editingTeam?.let { team ->
            if (team.id != 0L) {
                viewModel.ensureRosterForTeam(team.id)
            }
        }
    }

    val teamMap = remember(allTeams) {
        allTeams.associateBy { it.id }
    }

    val positions = listOf("Todas", "GOL", "ZAG", "LAT", "VOL", "MEI", "ATA")

    val filteredTeams = remember(allTeams, teamSearchQuery, selectedTeamCountryFilter, selectedTeamDivisionFilter) {
        var seq = allTeams.asSequence()
        if (selectedTeamCountryFilter != "Todos") {
            seq = seq.filter { it.country.equals(selectedTeamCountryFilter, ignoreCase = true) }
        }
        if (selectedTeamDivisionFilter != 0) {
            seq = seq.filter { it.division == selectedTeamDivisionFilter }
        }
        if (teamSearchQuery.isNotBlank()) {
            val q = teamSearchQuery.trim()
            seq = seq.filter {
                it.name.contains(q, ignoreCase = true) || it.city.contains(q, ignoreCase = true)
            }
        }
        seq.toList()
    }

    val filteredPlayers = remember(allPlayers, selectedTab, playerSearchQuery, selectedPlayerTeamFilter, selectedPositionFilter) {
        if (selectedTab != 1) {
            emptyList()
        } else {
            var seq = allPlayers.asSequence()
            if (selectedPlayerTeamFilter != null) {
                seq = seq.filter { it.teamId == selectedPlayerTeamFilter }
            }
            if (selectedPositionFilter != "Todas") {
                seq = seq.filter { it.position.equals(selectedPositionFilter, ignoreCase = true) }
            }
            if (playerSearchQuery.isNotBlank()) {
                val q = playerSearchQuery.trim()
                seq = seq.filter { it.name.contains(q, ignoreCase = true) }
            }
            if (selectedPlayerTeamFilter == null && playerSearchQuery.isBlank()) {
                seq = seq.take(100)
            } else {
                seq = seq.take(300)
            }
            seq.toList()
        }
    }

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
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("back_from_editor_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar",
                            tint = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "EDITOR TÉCNICO",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                        Text(
                            text = "Edite times, nomes, forças, salários e elencos",
                            fontSize = 11.sp,
                            color = AccentLime,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Tab Switcher (Times vs Jogadores)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CardSurfaceDark, RoundedCornerShape(12.dp))
                        .padding(4.dp)
                ) {
                    TabButton(
                        text = "🛡️ TIMES (${filteredTeams.size})",
                        isSelected = selectedTab == 0,
                        modifier = Modifier.weight(1f),
                        onClick = { selectedTab = 0 }
                    )
                    TabButton(
                        text = "⚽ JOGADORES (${if (selectedPlayerTeamFilter != null) filteredPlayers.size else allPlayers.size})",
                        isSelected = selectedTab == 1,
                        modifier = Modifier.weight(1f),
                        onClick = { selectedTab = 1 }
                    )
                }
            }
        },
        containerColor = TurfPitchDark
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (selectedTab == 0) {
                // TIMES TAB
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                ) {
                    Spacer(modifier = Modifier.height(8.dp))

                    // Search & Action Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = teamSearchQuery,
                            onValueChange = { teamSearchQuery = it },
                            placeholder = { Text("Buscar time ou cidade...", color = Color.Gray, fontSize = 13.sp) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = AccentLime) },
                            trailingIcon = {
                                if (teamSearchQuery.isNotEmpty()) {
                                    IconButton(onClick = { teamSearchQuery = "" }) {
                                        Icon(Icons.Default.Clear, contentDescription = null, tint = Color.Gray)
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = CardSurfaceDark,
                                unfocusedContainerColor = CardSurfaceDark,
                                focusedBorderColor = AccentLime,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            )
                        )

                        Button(
                            onClick = {
                                editingTeam = Team(
                                    id = 0L,
                                    name = "",
                                    city = "São Paulo",
                                    state = "SP",
                                    country = if (selectedTeamCountryFilter != "Todos") selectedTeamCountryFilter else "Brasil",
                                    division = 1,
                                    rating = 60,
                                    stadiumName = "Estádio Municipal"
                                )
                                isCreatingTeam = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = TurfPitchDark),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(52.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("NOVO", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Country Filter Chips
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(countries) { country ->
                            FilterChip(
                                selected = selectedTeamCountryFilter == country,
                                onClick = { selectedTeamCountryFilter = country },
                                label = { Text(country, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AccentLime,
                                    selectedLabelColor = TurfPitchDark,
                                    containerColor = CardSurfaceDark,
                                    labelColor = Color.White
                                )
                            )
                        }
                    }

                    // Division Filter Chips
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        listOf(0 to "Todas Div.", 1 to "Série A", 2 to "Série B", 3 to "Série C", 4 to "Série D").forEach { (div, label) ->
                            FilterChip(
                                selected = selectedTeamDivisionFilter == div,
                                onClick = { selectedTeamDivisionFilter = div },
                                label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AccentGold,
                                    selectedLabelColor = TurfPitchDark,
                                    containerColor = CardSurfaceDark,
                                    labelColor = Color.White
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Teams List
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(filteredTeams, key = { it.id }) { team ->
                            TeamEditorCard(
                                team = team,
                                onEdit = { editingTeam = team; isCreatingTeam = false },
                                onDelete = { teamToDelete = team },
                                onViewSquad = {
                                    selectedPlayerTeamFilter = team.id
                                    selectedTab = 1
                                }
                            )
                        }
                    }
                }
            } else {
                // JOGADORES TAB
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                ) {
                    Spacer(modifier = Modifier.height(8.dp))

                    // Selected Team Banner Header (if filtered by a specific team)
                    val currentSelectedTeam = remember(selectedPlayerTeamFilter, allTeams) {
                        if (selectedPlayerTeamFilter != null) allTeams.find { it.id == selectedPlayerTeamFilter } else null
                    }

                    if (currentSelectedTeam != null) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, AccentLime)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TeamBadge(
                                        teamName = currentSelectedTeam.name,
                                        logoUrl = currentSelectedTeam.logoUrl,
                                        size = 46.dp,
                                        colorHex = currentSelectedTeam.colorHex
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = currentSelectedTeam.name,
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.Black,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                color = AccentGold.copy(alpha = 0.2f),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = "Série ${('A' + currentSelectedTeam.division - 1)}",
                                                    color = AccentGold,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                        Text(
                                            text = "Elenco (${filteredPlayers.size} jogadores) • ${currentSelectedTeam.city}, ${currentSelectedTeam.state}",
                                            fontSize = 11.sp,
                                            color = AccentLime,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    IconButton(onClick = { selectedPlayerTeamFilter = null }) {
                                        Icon(Icons.Default.Close, contentDescription = "Limpar Seleção", tint = Color.Gray)
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            editingPlayer = Player(
                                                id = 0L,
                                                teamId = currentSelectedTeam.id,
                                                name = "",
                                                age = 22,
                                                nationality = "Brasil",
                                                position = "MEI",
                                                force = 65,
                                                salary = 15000L,
                                                finishing = 65,
                                                passing = 65,
                                                pace = 65,
                                                strength = 65,
                                                vision = 65,
                                                defense = 65
                                            )
                                            isCreatingPlayer = true
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = TurfPitchDark),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("CRIAR JOGADOR", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            editingTeam = currentSelectedTeam
                                            isCreatingTeam = false
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("EDITAR TIME", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }

                    // Search & Action Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = playerSearchQuery,
                            onValueChange = { playerSearchQuery = it },
                            placeholder = { Text("Buscar nome do jogador...", color = Color.Gray, fontSize = 13.sp) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = AccentLime) },
                            trailingIcon = {
                                if (playerSearchQuery.isNotEmpty()) {
                                    IconButton(onClick = { playerSearchQuery = "" }) {
                                        Icon(Icons.Default.Clear, contentDescription = null, tint = Color.Gray)
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = CardSurfaceDark,
                                unfocusedContainerColor = CardSurfaceDark,
                                focusedBorderColor = AccentLime,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            )
                        )

                        if (currentSelectedTeam == null) {
                            Button(
                                onClick = {
                                    val targetTeamId = selectedPlayerTeamFilter ?: allTeams.firstOrNull()?.id ?: 1L
                                    editingPlayer = Player(
                                        id = 0L,
                                        teamId = targetTeamId,
                                        name = "",
                                        age = 22,
                                        nationality = "Brasil",
                                        position = "MEI",
                                        force = 65,
                                        salary = 15000L,
                                        finishing = 65,
                                        passing = 65,
                                        pace = 65,
                                        strength = 65,
                                        vision = 65,
                                        defense = 65
                                    )
                                    isCreatingPlayer = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = TurfPitchDark),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(52.dp)
                            ) {
                                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("NOVO", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Team Filter Bar
                    if (currentSelectedTeam == null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Exibindo: Todos os Jogadores",
                                fontSize = 12.sp,
                                color = AccentLime,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Position Chips
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        items(positions) { pos ->
                            FilterChip(
                                selected = selectedPositionFilter == pos,
                                onClick = { selectedPositionFilter = pos },
                                label = { Text(pos, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = getPositionBadgeColor(pos),
                                    selectedLabelColor = Color.White,
                                    containerColor = CardSurfaceDark,
                                    labelColor = Color.White
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Players List
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(filteredPlayers, key = { it.id }) { player ->
                            val playerTeam = teamMap[player.teamId]
                            PlayerEditorCard(
                                player = player,
                                teamName = playerTeam?.name ?: "Sem Time",
                                onEdit = { editingPlayer = player; isCreatingPlayer = false },
                                onTransfer = { playerToTransfer = player },
                                onDelete = { playerToDelete = player }
                            )
                        }
                    }
                }
            }
        }
    }

    // EDIT/CREATE TEAM DIALOG
    editingTeam?.let { team ->
        EditTeamDialog(
            team = team,
            isNew = isCreatingTeam,
            onDismiss = { editingTeam = null },
            onSave = { updatedTeam ->
                viewModel.saveTeamFromEditor(updatedTeam)
                editingTeam = null
            },
            onEditSquad = {
                selectedPlayerTeamFilter = team.id
                selectedTab = 1
            }
        )
    }

    // DELETE TEAM CONFIRMATION
    teamToDelete?.let { team ->
        AlertDialog(
            onDismissRequest = { teamToDelete = null },
            title = { Text("Excluir Time '${team.name}'?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = { Text("Esta ação removerá o time e todos os seus jogadores do banco de dados. Confirma?", color = Color.White.copy(alpha = 0.8f)) },
            containerColor = NeonMidnightSurface,
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteTeamFromEditor(team.id)
                        teamToDelete = null
                    }
                ) {
                    Text("EXCLUIR", color = NeonRedAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { teamToDelete = null }) {
                    Text("CANCELAR", color = Color.Gray)
                }
            }
        )
    }

    // EDIT/CREATE PLAYER DIALOG
    editingPlayer?.let { player ->
        EditPlayerDialog(
            player = player,
            allTeams = allTeams,
            isNew = isCreatingPlayer,
            onDismiss = { editingPlayer = null },
            onSave = { updatedPlayer ->
                viewModel.savePlayerFromEditor(updatedPlayer)
                editingPlayer = null
            }
        )
    }

    // DELETE PLAYER CONFIRMATION
    playerToDelete?.let { player ->
        AlertDialog(
            onDismissRequest = { playerToDelete = null },
            title = { Text("Excluir Jogador '${player.name}'?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = { Text("Esta ação removerá o jogador permanentemente. Confirma?", color = Color.White.copy(alpha = 0.8f)) },
            containerColor = NeonMidnightSurface,
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deletePlayerFromEditor(player.id)
                        playerToDelete = null
                    }
                ) {
                    Text("EXCLUIR", color = NeonRedAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { playerToDelete = null }) {
                    Text("CANCELAR", color = Color.Gray)
                }
            }
        )
    }

    // TRANSFER PLAYER DIALOG
    playerToTransfer?.let { player ->
        TransferPlayerDialog(
            player = player,
            allTeams = allTeams,
            onDismiss = { playerToTransfer = null },
            onConfirm = { newTeamId ->
                viewModel.transferPlayerFromEditor(player.id, newTeamId)
                playerToTransfer = null
            }
        )
    }
}

@Composable
private fun TabButton(
    text: String,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) AccentLime else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (isSelected) TurfPitchDark else Color.White.copy(alpha = 0.7f)
        )
    }
}

@Composable
fun TeamEditorCard(
    team: Team,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onViewSquad: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onViewSquad),
        colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TeamBadge(
                teamName = team.name,
                logoUrl = team.logoUrl,
                size = 46.dp,
                colorHex = team.colorHex
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = team.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        color = AccentGold.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "Série ${('A' + team.division - 1)}",
                            color = AccentGold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = "${team.city}, ${team.state} (${team.country}) • Estádio: ${team.stadiumName}",
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Force Badge
            Surface(
                color = AccentLime.copy(alpha = 0.15f),
                shape = CircleShape,
                border = BorderStroke(1.dp, AccentLime.copy(alpha = 0.4f))
            ) {
                Text(
                    text = "${team.rating}",
                    color = AccentLime,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Action Buttons
            IconButton(onClick = onViewSquad, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.Groups, contentDescription = "Ver Elenco", tint = AccentLime, modifier = Modifier.size(20.dp))
            }

            IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.Edit, contentDescription = "Editar", tint = Color.White, modifier = Modifier.size(20.dp))
            }

            IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.Delete, contentDescription = "Excluir", tint = NeonRedAccent, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
fun PlayerEditorCard(
    player: Player,
    teamName: String,
    onEdit: () -> Unit,
    onTransfer: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
        colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Position Badge
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(getPositionBadgeColor(player.position).copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                    .border(1.dp, getPositionBadgeColor(player.position), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = player.position,
                    color = getPositionBadgeColor(player.position),
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = player.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (player.isStarter) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = AccentLime.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "TITULAR",
                                color = AccentLime,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = "${player.age} anos • ${player.nationality} • $teamName",
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = "Salário: R$ %,d".format(player.salary),
                    fontSize = 10.sp,
                    color = AccentGold,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Force
            Surface(
                color = getForceBadgeColor(player.force).copy(alpha = 0.2f),
                shape = CircleShape,
                border = BorderStroke(1.dp, getForceBadgeColor(player.force))
            ) {
                Text(
                    text = "${player.force}",
                    color = getForceBadgeColor(player.force),
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            IconButton(onClick = onTransfer, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.SwapHoriz, contentDescription = "Transferir", tint = AccentLime, modifier = Modifier.size(18.dp))
            }

            IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.Edit, contentDescription = "Editar", tint = Color.White, modifier = Modifier.size(18.dp))
            }

            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.Delete, contentDescription = "Excluir", tint = NeonRedAccent, modifier = Modifier.size(18.dp))
            }
        }
    }
}

// EDIT TEAM DIALOG
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTeamDialog(
    team: Team,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (Team) -> Unit,
    onEditSquad: (() -> Unit)? = null
) {
    var name by remember { mutableStateOf(team.name) }
    var city by remember { mutableStateOf(team.city) }
    var state by remember { mutableStateOf(team.state) }
    var country by remember { mutableStateOf(team.country) }
    var division by remember { mutableIntStateOf(team.division) }
    var rating by remember { mutableIntStateOf(team.rating) }
    var stadiumName by remember { mutableStateOf(team.stadiumName) }
    var colorHex by remember { mutableStateOf(team.colorHex ?: "#1E88E5") }
    var logoUrl by remember { mutableStateOf(team.logoUrl ?: "") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = NeonMidnightSurface),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, AccentLime)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isNew) "➕ CADASTRAR NOVO TIME" else "✏️ EDITAR TIME",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome do Time") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it },
                        label = { Text("Cidade") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = state,
                        onValueChange = { state = it },
                        label = { Text("Estado") },
                        singleLine = true,
                        modifier = Modifier.width(90.dp)
                    )
                }

                OutlinedTextField(
                    value = country,
                    onValueChange = { country = it },
                    label = { Text("País") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Divisão: Série ${('A' + division - 1)}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Slider(
                    value = division.toFloat(),
                    onValueChange = { division = it.toInt() },
                    valueRange = 1f..4f,
                    steps = 2
                )

                Text("Força/Rating: $rating", color = AccentLime, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Slider(
                    value = rating.toFloat(),
                    onValueChange = { rating = it.toInt() },
                    valueRange = 20f..99f
                )

                OutlinedTextField(
                    value = stadiumName,
                    onValueChange = { stadiumName = it },
                    label = { Text("Estádio") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = colorHex,
                    onValueChange = { colorHex = it },
                    label = { Text("Cor Hex (ex: #0033A0)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = logoUrl,
                    onValueChange = { logoUrl = it },
                    label = { Text("URL do Logo/Escudo (Opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (!isNew && onEditSquad != null) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onEditSquad()
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AccentLime),
                        border = BorderStroke(1.dp, AccentLime),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("VER E EDITAR JOGADORES DO ELENCO", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("CANCELAR", color = Color.Gray)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (name.isNotBlank()) {
                                onSave(
                                    team.copy(
                                        name = name.trim(),
                                        city = city.trim(),
                                        state = state.trim(),
                                        country = country.trim(),
                                        division = division,
                                        rating = rating,
                                        stadiumName = stadiumName.trim(),
                                        colorHex = if (colorHex.isBlank()) null else colorHex.trim(),
                                        logoUrl = if (logoUrl.isBlank()) null else logoUrl.trim()
                                    )
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = TurfPitchDark)
                    ) {
                        Text("SALVAR", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// EDIT PLAYER DIALOG
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditPlayerDialog(
    player: Player,
    allTeams: List<Team>,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (Player) -> Unit
) {
    var name by remember { mutableStateOf(player.name) }
    var age by remember { mutableIntStateOf(player.age) }
    var nationality by remember { mutableStateOf(player.nationality) }
    var position by remember { mutableStateOf(player.position) }
    var force by remember { mutableIntStateOf(player.force) }
    var salaryText by remember { mutableStateOf(player.salary.toString()) }
    var selectedTeamId by remember { mutableStateOf(player.teamId) }
    var isStarter by remember { mutableStateOf(player.isStarter) }

    // Detailed Attributes
    var finishing by remember { mutableIntStateOf(player.finishing) }
    var passing by remember { mutableIntStateOf(player.passing) }
    var pace by remember { mutableIntStateOf(player.pace) }
    var strength by remember { mutableIntStateOf(player.strength) }
    var vision by remember { mutableIntStateOf(player.vision) }
    var defense by remember { mutableIntStateOf(player.defense) }

    val positions = listOf("GOL", "ZAG", "LAT", "VOL", "MEI", "ATA")

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = NeonMidnightSurface),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, AccentLime)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isNew) "➕ CADASTRAR JOGADOR" else "✏️ EDITAR JOGADOR",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome do Jogador") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = age.toString(),
                        onValueChange = { age = it.toIntOrNull() ?: age },
                        label = { Text("Idade") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = nationality,
                        onValueChange = { nationality = it },
                        label = { Text("Nacionalidade") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Posição", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    positions.forEach { pos ->
                        FilterChip(
                            selected = position == pos,
                            onClick = { position = pos },
                            label = { Text(pos, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = getPositionBadgeColor(pos),
                                selectedLabelColor = Color.White,
                                containerColor = CardSurfaceDark,
                                labelColor = Color.White
                            )
                        )
                    }
                }

                Text("Força Geral (Overall): $force", color = getForceBadgeColor(force), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Slider(
                    value = force.toFloat(),
                    onValueChange = {
                        force = it.toInt()
                        finishing = force
                        passing = force
                        pace = force
                        strength = force
                        vision = force
                        defense = force
                    },
                    valueRange = 20f..99f
                )

                OutlinedTextField(
                    value = salaryText,
                    onValueChange = { salaryText = it },
                    label = { Text("Salário Semanal (R$)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Escalado como Titular", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Switch(
                        checked = isStarter,
                        onCheckedChange = { isStarter = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = AccentLime, checkedTrackColor = CardSurfaceDark)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("CANCELAR", color = Color.Gray)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (name.isNotBlank()) {
                                val salaryValue = salaryText.toLongOrNull() ?: player.salary
                                onSave(
                                    player.copy(
                                        name = name.trim(),
                                        age = age,
                                        nationality = nationality.trim(),
                                        position = position,
                                        force = force,
                                        salary = salaryValue,
                                        teamId = selectedTeamId,
                                        isStarter = isStarter,
                                        finishing = finishing,
                                        passing = passing,
                                        pace = pace,
                                        strength = strength,
                                        vision = vision,
                                        defense = defense
                                    )
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = TurfPitchDark)
                    ) {
                        Text("SALVAR", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// TRANSFER PLAYER DIALOG
@Composable
fun TransferPlayerDialog(
    player: Player,
    allTeams: List<Team>,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    var selectedTeamId by remember { mutableStateOf(player.teamId) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = NeonMidnightSurface),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, AccentLime)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "🔄 TRANSFERIR JOGADOR",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )

                Text(
                    text = "Selecione o novo clube para ${player.name}:",
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.8f)
                )

                LazyColumn(
                    modifier = Modifier.height(260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(allTeams) { team ->
                        val isSelected = team.id == selectedTeamId
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedTeamId = team.id },
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) AccentLime.copy(alpha = 0.2f) else CardSurfaceDark
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) AccentLime else Color.White.copy(alpha = 0.08f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TeamBadge(teamName = team.name, logoUrl = team.logoUrl, size = 30.dp, colorHex = team.colorHex)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = team.name,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "Série ${('A' + team.division - 1)}",
                                    fontSize = 11.sp,
                                    color = AccentGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("CANCELAR", color = Color.Gray)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onConfirm(selectedTeamId) },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = TurfPitchDark)
                    ) {
                        Text("CONFIRMAR TRANSFERÊNCIA", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

fun getPositionBadgeColor(position: String): Color {
    return when (position.uppercase()) {
        "GOL" -> Color(0xFFFFB300) // Gold/Amber
        "ZAG", "LAT" -> Color(0xFF1E88E5) // Blue
        "VOL", "MEI" -> Color(0xFF43A047) // Green
        "ATA" -> Color(0xFFE53935) // Red
        else -> Color(0xFF00E5FF) // Cyan
    }
}

fun getForceBadgeColor(force: Int): Color {
    return when {
        force >= 85 -> Color(0xFFFFD700) // Gold
        force >= 75 -> AccentLime // Neon Cyan/Green
        force >= 65 -> Color(0xFF2196F3) // Blue
        else -> Color.White
    }
}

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
fun SavesScreen(viewModel: GameViewModel, onBack: () -> Unit) {
    val saveSlots by viewModel.saveSlots.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(TurfDeepGreen, TurfPitchDark)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(24.dp))

        // Futuristic Glowing Icon Logo Container
        Box(
            modifier = Modifier
                .size(80.dp)
                .background(AccentLime.copy(alpha = 0.05f), CircleShape)
                .border(2.dp, Brush.radialGradient(listOf(AccentLime, Color.Transparent)), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.SportsSoccer,
                contentDescription = "Soccer Ball",
                tint = AccentLime,
                modifier = Modifier.size(44.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "PRO FOOTBALL",
            fontSize = 36.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
            color = Color.White,
            textAlign = TextAlign.Center,
            letterSpacing = 4.sp,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Text(
            text = "PRO FOOTBALL MANAGER 2026",
            fontSize = 12.sp,
            color = AccentLime,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )

        Spacer(modifier = Modifier.height(36.dp))

        // Bento grid header description
        Text(
            text = "Selecione seu Perfil de Carreira",
            fontSize = 15.sp,
            color = Color.White.copy(alpha = 0.7f),
            fontWeight = FontWeight.Medium,
            modifier = Modifier.align(Alignment.Start).padding(bottom = 12.dp)
        )

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(saveSlots) { slot ->
                // Custom glassy card with neon outline
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.selectSaveSlot(slot.id) },
                    colors = CardDefaults.cardColors(
                        containerColor = if (slot.exists) CardSurfaceDark.copy(alpha = 0.85f) else CardSurfaceDark.copy(alpha = 0.4f)
                    ),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(
                        width = 1.2.dp,
                        brush = Brush.horizontalGradient(
                            colors = if (slot.exists) listOf(AccentGold.copy(alpha = 0.4f), Color.Transparent)
                            else listOf(Color.White.copy(alpha = 0.12f), Color.Transparent)
                        )
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left status indicator
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .background(
                                    if (slot.exists) AccentGold.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.05f),
                                    RoundedCornerShape(14.dp)
                                )
                                .border(
                                    1.dp,
                                    if (slot.exists) AccentGold.copy(alpha = 0.3f) else Color.White.copy(alpha = 0.1f),
                                    RoundedCornerShape(14.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (slot.exists) Icons.Default.AccountBox else Icons.Default.Add,
                                contentDescription = null,
                                tint = if (slot.exists) AccentGold else Color.Gray.copy(alpha = 0.7f),
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "CARREIRA SLOT ${slot.id}".uppercase(),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (slot.exists) AccentGold else Color.Gray,
                                letterSpacing = 1.5.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            if (slot.exists) {
                                Text(
                                    text = slot.coachName,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${slot.teamName} • Temp. ${slot.season} (Sem. ${slot.week})",
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.6f),
                                    fontWeight = FontWeight.Medium
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Saldo: R$ %,d".format(slot.balance),
                                    fontSize = 12.sp,
                                    color = AccentLime,
                                    fontWeight = FontWeight.Bold
                                )
                            } else {
                                Text(
                                    text = "Novo Perfil",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White.copy(alpha = 0.4f)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Toque para iniciar do zero",
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.3f)
                                )
                            }
                        }

                        if (slot.exists) {
                            var showDeleteConfirm by remember { mutableStateOf(false) }

                            IconButton(
                                onClick = { showDeleteConfirm = true },
                                modifier = Modifier.testTag("delete_slot_${slot.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Deletar Save",
                                    tint = NeonRedAccent.copy(alpha = 0.8f)
                                )
                            }

                            if (showDeleteConfirm) {
                                AlertDialog(
                                    onDismissRequest = { showDeleteConfirm = false },
                                    title = { Text("Apagar Slot de Carreira ${slot.id}?", fontWeight = FontWeight.Bold, color = Color.White) },
                                    text = { Text("Isso apagará permanentemente todos os seus dados e conquistas. Deseja prosseguir?", color = Color.White.copy(alpha = 0.8f)) },
                                    containerColor = NeonMidnightSurface,
                                    confirmButton = {
                                        TextButton(
                                            onClick = {
                                                viewModel.deleteSaveSlot(slot.id)
                                                showDeleteConfirm = false
                                            }
                                        ) {
                                            Text("EXCLUIR", color = NeonRedAccent, fontWeight = FontWeight.Bold)
                                        }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { showDeleteConfirm = false }) {
                                            Text("CANCELAR", color = Color.Gray)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedButton(
            onClick = onBack,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("back_to_menu_button"),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
            border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = Color.White.copy(alpha = 0.6f)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text("VOLTAR AO MENU", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White, letterSpacing = 0.5.sp)
        }
    }
}

@Composable
fun MainMenuScreen(
    viewModel: GameViewModel,
    onNewGame: () -> Unit,
    onOpenSaves: () -> Unit,
    onConfigureLeagues: () -> Unit,
    onOpenEditor: () -> Unit
) {
    val gameSave by viewModel.gameSave.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(TurfDeepGreen, TurfPitchDark)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(24.dp))

        // Futuristic Glowing Icon Logo Container
        Box(
            modifier = Modifier
                .size(110.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(AccentLime.copy(alpha = 0.25f), Color.Transparent)
                    ),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_launcher_foreground),
                contentDescription = "PF Logo Crest",
                modifier = Modifier.size(96.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "PRO FOOTBALL",
            fontSize = 38.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
            color = Color.White,
            textAlign = TextAlign.Center,
            letterSpacing = 4.sp
        )

        Text(
            text = "PRO FOOTBALL MANAGER 2026",
            fontSize = 12.sp,
            color = AccentLime,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )

        Spacer(modifier = Modifier.height(32.dp))

        // Stadium Hero Graphic with dynamic dark gloss overlay
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
            border = BorderStroke(1.2.dp, Brush.verticalGradient(listOf(Color.White.copy(0.12f), Color.Transparent))),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Image(
                    painter = painterResource(id = R.drawable.stadium_banner_1783311196063),
                    contentDescription = "Stadium Banner",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                            )
                        )
                )
                
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "GERENCIE O SEU TIME RUMO À GLÓRIA",
                        color = AccentLime,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Monte seu elenco. Defina táticas. Conquiste o país!",
                        color = Color.White.copy(alpha = 0.85f),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Actions List - Re-styled with premium tactile feedback and subtle borders
        Button(
            onClick = onNewGame,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("new_game_button"),
            colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = TurfPitchDark),
            shape = RoundedCornerShape(16.dp),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp, pressedElevation = 1.dp)
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Text("NOVO JOGO (CARREIRA)", fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
        }

        Spacer(modifier = Modifier.height(14.dp))

        Button(
            onClick = onOpenSaves,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("open_saves_button"),
            colors = ButtonDefaults.buttonColors(
                containerColor = AccentGold,
                contentColor = TurfPitchDark
            ),
            shape = RoundedCornerShape(16.dp),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp, pressedElevation = 1.dp)
        ) {
            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "ACESSAR SAVES / SLOTS",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Button(
            onClick = onOpenEditor,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("open_editor_button"),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF1E88E5),
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(16.dp),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp, pressedElevation = 1.dp)
        ) {
            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "EDITOR TÉCNICO",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            )
        }



        Spacer(modifier = Modifier.height(30.dp))

        val isSyncing = viewModel.isSyncing.value
        val syncProgress = viewModel.syncProgress.value

        if (isSyncing) {
            Dialog(onDismissRequest = {}) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = NeonMidnightSurface),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.5.dp, NeonCyanAccent),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        CircularProgressIndicator(
                            color = NeonCyanAccent,
                            strokeWidth = 4.dp
                        )
                        Text(
                            text = syncProgress ?: "Sincronizando...",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamSelectionScreen(
    viewModel: GameViewModel,
    coachName: String,
    onBack: () -> Unit
) {
    var nameInput by remember { mutableStateOf(coachName) }
    val teams by viewModel.allTeams.collectAsStateWithLifecycle()
    val selectedTeamId by viewModel.selectedTeamId.collectAsStateWithLifecycle()
    val isStartingNewGame by viewModel.isStartingNewGame.collectAsStateWithLifecycle()

    var activeTab by remember { mutableIntStateOf(1) } // 1: Serie A, 2: Serie B, 3: Serie C, 4: Serie D / Regional
    val selectedCountry by viewModel.selectedCountry.collectAsStateWithLifecycle()
    var selectedContinent by remember { mutableStateOf("América do Sul") }

    // Synchronize continent and reset division when country changes
    LaunchedEffect(selectedCountry) {
        val conf = GlobalFootballSystem.countries.find { it.name == selectedCountry }?.confederation
        if (conf != null) {
            selectedContinent = when (conf) {
                "CONMEBOL" -> "América do Sul"
                "UEFA" -> "Europa"
                "CONCACAF" -> "América do Norte"
                "CAF" -> "África"
                "AFC" -> "Ásia"
                "OFC" -> "Oceania"
                else -> "América do Sul"
            }
        }
        activeTab = 1
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Escolha seu Clube", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = TurfDeepGreen,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        },
        containerColor = TurfPitchDark
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            // Coach Name input card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Nome do Técnico:",
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        modifier = Modifier.fillMaxWidth().testTag("coach_name_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedTextColor = Color.White,
                            focusedTextColor = Color.White,
                            focusedBorderColor = AccentLime,
                            unfocusedBorderColor = Color.Gray
                        ),
                        placeholder = { Text("Insira o seu nome", color = Color.Gray) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 1. Choose Continent Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        "1. Selecione o Continente:",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(listOf(
                            Pair("América do Sul", "🌎 América do Sul"),
                            Pair("Europa", "🇪🇺 Europa"),
                            Pair("América do Norte", "🇺🇸 Amér. do Norte"),
                            Pair("África", "🌍 África"),
                            Pair("Ásia", "🌏 Ásia"),
                            Pair("Oceania", "🏝️ Oceania")
                        )) { (code, label) ->
                            val isSelected = selectedContinent == code
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(if (isSelected) AccentLime else Color.White.copy(alpha = 0.05f))
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) AccentLime else Color.White.copy(alpha = 0.15f),
                                        shape = RoundedCornerShape(20.dp)
                                    )
                                    .clickable {
                                        selectedContinent = code
                                        val conf = when (code) {
                                            "América do Sul" -> "CONMEBOL"
                                            "Europa" -> "UEFA"
                                            "América do Norte" -> "CONCACAF"
                                            "África" -> "CAF"
                                            "Ásia" -> "AFC"
                                            "Oceania" -> "OFC"
                                            else -> "CONMEBOL"
                                        }
                                        val firstCountry = GlobalFootballSystem.countries.firstOrNull { it.confederation == conf }
                                        if (firstCountry != null) {
                                            viewModel.selectCountry(firstCountry.name)
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = label,
                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.75f),
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val availableCountries = remember(selectedContinent) {
                val conf = when (selectedContinent) {
                    "América do Sul" -> "CONMEBOL"
                    "Europa" -> "UEFA"
                    "América do Norte" -> "CONCACAF"
                    "África" -> "CAF"
                    "Ásia" -> "AFC"
                    "Oceania" -> "OFC"
                    else -> "CONMEBOL"
                }
                GlobalFootballSystem.countries.filter { it.confederation == conf }
            }

            // 2. Choose Country Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        "2. Selecione o País:",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (availableCountries.isEmpty()) {
                        Text(
                            "Nenhum país disponível neste continente.",
                            color = Color.Gray,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    } else {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(availableCountries) { country ->
                                val isSelected = selectedCountry == country.name
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(if (isSelected) AccentLime else Color.White.copy(alpha = 0.05f))
                                        .border(
                                            width = 1.dp,
                                            color = if (isSelected) AccentLime else Color.White.copy(alpha = 0.15f),
                                            shape = RoundedCornerShape(20.dp)
                                        )
                                        .clickable {
                                            viewModel.selectCountry(country.name)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = country.flag,
                                            fontSize = 14.sp,
                                            modifier = Modifier.padding(end = 6.dp)
                                        )
                                        Text(
                                            text = country.name,
                                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.75f),
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val hierarchy = remember(selectedCountry) { LeagueHierarchyLoader.getHierarchyForCountry(selectedCountry) }
            val divTabs = remember(hierarchy) {
                listOf(
                    Triple(1, hierarchy.divisions.find { it.divisionLevel == 1 }?.name ?: "Série A", Icons.Default.Shield),
                    Triple(2, hierarchy.divisions.find { it.divisionLevel == 2 }?.name ?: "Série B", Icons.Default.Shield),
                    Triple(3, hierarchy.divisions.find { it.divisionLevel == 3 }?.name ?: "Série C", Icons.Default.Shield),
                    Triple(4, hierarchy.divisions.find { it.divisionLevel == 4 }?.name ?: "Série D", Icons.Default.Shield)
                )
            }

            // Tab rows for division filter
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CardSurfaceDark, RoundedCornerShape(8.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                divTabs.forEach { (div, label, icon) ->
                    val isActive = activeTab == div
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isActive) TurfDeepGreen else Color.Transparent)
                            .clickable { activeTab = div }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (isActive) AccentLime else Color.Gray,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                label,
                                fontSize = 11.sp,
                                color = if (isActive) Color.White else Color.Gray,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Teams list with fallback resolution
            val filteredTeams = remember(teams, selectedCountry, activeTab) {
                val dbMatches = teams.filter {
                    it.country.equals(selectedCountry, ignoreCase = true) && it.division == activeTab
                }
                if (dbMatches.isNotEmpty()) {
                    dbMatches
                } else {
                    val templates = DefaultData.getTeamsForCountry(selectedCountry).filter { it.division == activeTab }
                    templates.map { t ->
                        val globalId = GlobalFootballSystem.getGlobalId(selectedCountry, t.name)
                        Team(
                            id = globalId,
                            name = t.name,
                            city = t.city,
                            state = t.state,
                            country = selectedCountry,
                            division = t.division,
                            rating = t.rating,
                            stadiumName = t.stadium,
                            logoUrl = DefaultData.getLogoForTeam(t.name, selectedCountry),
                            isPlayerControlled = false
                        )
                    }
                }
            }

            if (filteredTeams.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Icon(
                            Icons.Default.SportsSoccer,
                            contentDescription = null,
                            tint = Color.Gray,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            "Nenhum clube encontrado nesta divisão.",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { viewModel.selectCountry(selectedCountry) },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentLime)
                        ) {
                            Text("Recarregar Clubes", color = TurfDeepGreen, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredTeams) { team ->
                        val isSelected = selectedTeamId == team.id
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.selectTeamForNewGame(team.id) }
                                .border(
                                    width = if (isSelected) 2.dp else 0.dp,
                                    color = if (isSelected) AccentLime else Color.Transparent,
                                    shape = RoundedCornerShape(12.dp)
                                ),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) TurfDeepGreen else CardSurfaceDark
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Emblem placeholder or Url image
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.1f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (team.logoUrl != null) {
                                        val resolvedLogo = remember(team.logoUrl) { resolveLogoUrl(team.logoUrl) }
                                        Image(
                                            painter = rememberAsyncImagePainter(resolvedLogo),
                                            contentDescription = team.name,
                                            modifier = Modifier.size(36.dp)
                                        )
                                    } else {
                                        Icon(
                                            Icons.Default.SportsSoccer,
                                            contentDescription = null,
                                            tint = AccentLime,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(16.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = team.name,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                    Text(
                                        text = "${team.city} - ${team.state}",
                                        color = Color.Gray,
                                        fontSize = 12.sp
                                    )
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "FORÇA",
                                        color = Color.Gray,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${team.rating}",
                                        color = AccentGold,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Bottom CTA
            Button(
                onClick = {
                    selectedTeamId?.let { id ->
                        viewModel.startNewGame(nameInput.trim().ifEmpty { "Técnico" }, id)
                    }
                },
                enabled = selectedTeamId != null && nameInput.isNotEmpty() && !isStartingNewGame,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("start_career_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentLime,
                    contentColor = TurfDeepGreen
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (isStartingNewGame) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = TurfDeepGreen,
                            strokeWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("INICIANDO CARREIRA...", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                } else {
                    Text("INICIAR CARREIRA COMO TÉCNICO", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }

            if (isStartingNewGame) {
                Dialog(onDismissRequest = {}) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(color = AccentLime)
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                "Criando sua carreira...",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "Gerando elencos e calendário da temporada",
                                color = Color.Gray,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
}


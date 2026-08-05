package com.example.ui.screens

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
import com.aistudio.brasfutretro.R
import com.example.data.*
import com.example.ui.viewmodel.GameViewModel
import com.example.ui.viewmodel.MatchViewModel
import com.example.ui.viewmodel.TransfersViewModel
import com.example.ui.viewmodel.SquadViewModel
import com.example.ui.viewmodel.SaveManagerViewModel
import com.example.ui.viewmodel.LeagueSelectionViewModel
import com.example.ui.viewmodel.AppViewModelFactory
import coil.compose.rememberAsyncImagePainter

fun resolveLogoUrl(url: String?): String? {
    if (url.isNullOrBlank()) return null
    // First, decode the URL to avoid double-encoding issues
    val decoded = try {
        java.net.URLDecoder.decode(url, "UTF-8")
    } catch (e: Exception) {
        url
    }
    
    // Convert to a 240px PNG thumbnail if it's a Wikimedia SVG
    if (decoded.startsWith("https://upload.wikimedia.org/wikipedia/") && decoded.endsWith(".svg")) {
        val lastSlash = decoded.lastIndexOf('/')
        if (lastSlash != -1) {
            val fileName = decoded.substring(lastSlash + 1)
            val basePath = decoded.substring(0, lastSlash)
            val thumbPath = basePath.replace("/wikipedia/commons", "/wikipedia/commons/thumb")
                                    .replace("/wikipedia/en", "/wikipedia/en/thumb")
            return "$thumbPath/$fileName/240px-$fileName.png"
        }
    }
    return decoded
}

// Theme colors are imported from com.example.ui.theme.*

val ShieldColors = listOf(
    Color(0xFF1E88E5), // Blue
    Color(0xFFE53935), // Red
    Color(0xFF43A047), // Green
    Color(0xFFFDD835), // Yellow
    Color(0xFF8E24AA), // Purple
    Color(0xFFF4511E), // Deep Orange
    Color(0xFF00ACC1), // Cyan
    Color(0xFFD81B60), // Pink
    Color(0xFFFB8C00), // Orange
    Color(0xFF546E7A), // Blue Grey
    Color(0xFF3949AB), // Indigo
    Color(0xFF00897B), // Teal
)

fun getTeamColor(teamName: String, colorHex: String? = null): Color {
    if (!colorHex.isNullOrBlank()) {
        try {
            return Color(android.graphics.Color.parseColor(colorHex))
        } catch (e: Exception) {
            // ignore fallback
        }
    }
    val nameLower = teamName.lowercase()
    return when {
        nameLower.contains("flamengo") -> Color(0xFFC4122C)
        nameLower.contains("palmeiras") -> Color(0xFF006437)
        nameLower.contains("atlético mineiro") || nameLower.contains("atletico mineiro") || nameLower.contains("atletico-mg") -> Color(0xFF111111)
        nameLower.contains("cruzeiro") -> Color(0xFF0033A0)
        nameLower.contains("são paulo") || nameLower.contains("sao paulo") -> Color(0xFFE20E0E)
        nameLower.contains("fluminense") -> Color(0xFF800830)
        nameLower.contains("grêmio") || nameLower.contains("gremio") -> Color(0xFF0D80E3)
        nameLower.contains("internacional") -> Color(0xFFE31C24)
        nameLower.contains("botafogo") -> Color(0xFF111111)
        nameLower.contains("corinthians") -> Color(0xFF222222)
        nameLower.contains("vasco") -> Color(0xFF111111)
        nameLower.contains("santos") -> Color(0xFF333333)
        nameLower.contains("bahia") -> Color(0xFF0045A5)
        nameLower.contains("fortaleza") -> Color(0xFF002F93)
        nameLower.contains("real madrid") -> Color(0xFF00529F)
        nameLower.contains("barcelona") -> Color(0xFF004D98)
        nameLower.contains("atlético de madrid") || nameLower.contains("atletico de madrid") -> Color(0xFFCB3524)
        nameLower.contains("girona") -> Color(0xFFE2231A)
        nameLower.contains("arsenal") -> Color(0xFFEF0107)
        nameLower.contains("chelsea") -> Color(0xFF034694)
        nameLower.contains("liverpool") -> Color(0xFFC8102E)
        nameLower.contains("manchester city") -> Color(0xFF6CABDD)
        nameLower.contains("manchester united") -> Color(0xFFDA291C)
        nameLower.contains("tottenham") -> Color(0xFF132257)
        else -> {
            val hash = teamName.hashCode()
            val index = kotlin.math.abs(hash) % ShieldColors.size
            ShieldColors[index]
        }
    }
}

@Composable
fun TeamBadge(
    teamName: String,
    logoUrl: String?,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 44.dp,
    colorHex: String? = null
) {
    val badgeColor = getTeamColor(teamName, colorHex)
    var isSuccess by remember(logoUrl) { mutableStateOf(false) }

    Box(
        modifier = modifier
            .size(size)
            .background(
                brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                    colors = listOf(
                        badgeColor.copy(alpha = 0.85f),
                        badgeColor
                    )
                ),
                shape = CircleShape
            )
            .border(2.dp, Color.White.copy(alpha = 0.8f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        val abbrev = teamName.take(2).uppercase()

        val resolvedUrl = remember(logoUrl) { resolveLogoUrl(logoUrl) }
        val context = androidx.compose.ui.platform.LocalContext.current

        if (!resolvedUrl.isNullOrEmpty()) {
            val imageRequest = remember(resolvedUrl) {
                coil.request.ImageRequest.Builder(context)
                    .data(resolvedUrl)
                    .crossfade(true)
                    .diskCachePolicy(coil.request.CachePolicy.ENABLED)
                    .memoryCachePolicy(coil.request.CachePolicy.ENABLED)
                    .build()
            }

            val painter = rememberAsyncImagePainter(
                model = imageRequest,
                onSuccess = { isSuccess = true },
                onError = { isSuccess = false }
            )
            Image(
                painter = painter,
                contentDescription = teamName,
                modifier = Modifier
                    .size(size * 0.8f)
                    .clip(CircleShape)
            )
        }

        if (!isSuccess) {
            val isLightColor = badgeColor.red > 0.8f && badgeColor.green > 0.8f && badgeColor.blue > 0.8f
            val textColor = if (isLightColor) Color(0xFF111111) else Color.White
            Text(
                text = abbrev,
                color = textColor,
                fontWeight = FontWeight.Black,
                fontSize = (size.value * 0.35f).sp
            )
        }
    }
}

@Composable
fun GameApp(
    viewModel: GameViewModel,
    matchViewModel: MatchViewModel? = null,
    transfersViewModel: TransfersViewModel? = null,
    squadViewModel: SquadViewModel? = null,
    saveManagerViewModel: SaveManagerViewModel? = null
) {
    val currentSaveId by viewModel.currentSaveId.collectAsStateWithLifecycle()
    val gameSave by viewModel.gameSave.collectAsStateWithLifecycle()
    val matchState by viewModel.matchState.collectAsStateWithLifecycle()
    val saveSlots by viewModel.saveSlots.collectAsStateWithLifecycle()

    val context = LocalContext.current
    var activeToast by remember { mutableStateOf<Toast?>(null) }
    LaunchedEffect(viewModel) {
        viewModel.toastMessage.collect { message ->
            activeToast?.cancel()
            val toast = Toast.makeText(context, message, Toast.LENGTH_SHORT)
            activeToast = toast
            toast.show()
        }
    }

    var menuScreenState by remember { mutableStateOf("MAIN_MENU") }

    androidx.activity.compose.BackHandler(enabled = menuScreenState != "MAIN_MENU") {
        if (viewModel.gameSave.value == null) {
            viewModel.exitToSavesMenu()
        }
        menuScreenState = "MAIN_MENU"
    }

    LaunchedEffect(currentSaveId) {
        if (currentSaveId == null) {
            menuScreenState = "MAIN_MENU"
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = TurfPitchDark
    ) {
        val screenKey = remember(matchState, menuScreenState, currentSaveId, gameSave) {
            when {
                matchState != GameViewModel.MatchState.IDLE -> "LIVE_MATCH"
                menuScreenState == "EDITOR" -> "EDITOR"
                currentSaveId == null -> "MENU_$menuScreenState"
                gameSave == null -> "TEAM_SELECTION"
                else -> "CAREER_DASHBOARD"
            }
        }

        AnimatedContent(
            targetState = screenKey,
            transitionSpec = {
                fadeIn(animationSpec = androidx.compose.animation.core.tween(250)) togetherWith fadeOut(animationSpec = androidx.compose.animation.core.tween(250))
            },
            label = "main_screen_transition",
            modifier = Modifier.fillMaxSize()
        ) { key ->
            when {
                key == "LIVE_MATCH" -> {
                    LiveMatchScreen(viewModel)
                }
                key == "EDITOR" -> {
                    TeamAndPlayerEditorScreen(
                        viewModel = viewModel,
                        onBack = {
                            if (viewModel.gameSave.value == null) {
                                viewModel.exitToSavesMenu()
                            }
                            menuScreenState = "MAIN_MENU"
                        }
                    )
                }
                key.startsWith("MENU_") -> {
                    when (menuScreenState) {
                        "MAIN_MENU" -> {
                            MainMenuScreen(
                                viewModel = viewModel,
                                onNewGame = {
                                    val emptySlot = saveSlots.firstOrNull { !it.exists }
                                    if (emptySlot != null) {
                                        viewModel.selectSaveSlot(emptySlot.id)
                                    } else {
                                        menuScreenState = "SAVES"
                                    }
                                },
                                onOpenSaves = {
                                    menuScreenState = "SAVES"
                                },
                                onConfigureLeagues = {
                                    menuScreenState = "LEAGUE_SELECTION"
                                },
                                onOpenEditor = {
                                    viewModel.ensureSaveActiveForEditor()
                                    menuScreenState = "EDITOR"
                                }
                            )
                        }
                        "SAVES" -> {
                            SavesScreen(
                                viewModel = viewModel,
                                onBack = { menuScreenState = "MAIN_MENU" }
                            )
                        }
                        "LEAGUE_SELECTION" -> {
                            LeagueSelectionScreen(
                                gameViewModel = viewModel,
                                onBack = { menuScreenState = "MAIN_MENU" }
                            )
                        }
                        "EDITOR" -> {
                            TeamAndPlayerEditorScreen(
                                viewModel = viewModel,
                                onBack = { menuScreenState = "MAIN_MENU" }
                            )
                        }
                    }
                }
                key == "TEAM_SELECTION" -> {
                    TeamSelectionScreen(
                        viewModel = viewModel,
                        coachName = "Técnico",
                        onBack = {
                            viewModel.exitToSavesMenu()
                        }
                    )
                }
                else -> {
                    CareerDashboardScreen(viewModel)
                }
            }
        }
    }
}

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
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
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

            // Teams list
            val filteredTeams = teams.filter {
                it.country.equals(selectedCountry, ignoreCase = true) && it.division == activeTab
            }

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
                Divider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)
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
                            Divider(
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
                    Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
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

@Composable
fun SquadTab(viewModel: GameViewModel) {
    val roster by viewModel.playerRoster.collectAsStateWithLifecycle()
    val saveState by viewModel.gameSave.collectAsStateWithLifecycle()
    
    var activeSubTab by remember { mutableStateOf("PROFISSIONAL") }
    var selectedPlayerForDialog by remember { mutableStateOf<Player?>(null) }
    var showAcademyDialog by remember { mutableStateOf(false) }
    var showJsonImportDialog by remember { mutableStateOf(false) }

    val s = saveState
    if (s == null) return

    Column(modifier = Modifier.fillMaxSize()) {
        // Toggle Buttons at the Top
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CardSurfaceDark, RoundedCornerShape(8.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Button(
                onClick = { activeSubTab = "PROFISSIONAL" },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (activeSubTab == "PROFISSIONAL") TurfDeepGreen else Color.Transparent,
                    contentColor = if (activeSubTab == "PROFISSIONAL") AccentLime else Color.Gray
                ),
                contentPadding = PaddingValues(vertical = 8.dp),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text("PROFISSIONAL (${roster.size})", fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }

            Button(
                onClick = { activeSubTab = "BASE" },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (activeSubTab == "BASE") TurfDeepGreen else Color.Transparent,
                    contentColor = if (activeSubTab == "BASE") AccentLime else Color.Gray
                ),
                contentPadding = PaddingValues(vertical = 8.dp),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text("BASE", fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }

            Button(
                onClick = { activeSubTab = "CARDS_RETRO" },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (activeSubTab == "CARDS_RETRO") TurfDeepGreen else Color.Transparent,
                    contentColor = if (activeSubTab == "CARDS_RETRO") AccentLime else Color.Gray
                ),
                contentPadding = PaddingValues(vertical = 8.dp),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text("CARDS RETRÔ", fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (activeSubTab == "CARDS_RETRO") {
            val context = LocalContext.current
            val playerViewModel: com.example.ui.viewmodel.PlayerViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
                factory = AppViewModelFactory(context.applicationContext as android.app.Application)
            )
            PlayerListScreen(
                viewModel = playerViewModel,
                onImportJsonClick = { showJsonImportDialog = true }
            )
        } else if (activeSubTab == "PROFISSIONAL") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "ELENCO PRINCIPAL",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showJsonImportDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = CardSurfaceDark, contentColor = AccentLime),
                        border = BorderStroke(1.dp, AccentLime.copy(alpha = 0.5f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("import_json_squad_button")
                    ) {
                        Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("IMPORTAR JSON", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = { showAcademyDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = TurfDeepGreen, contentColor = AccentLime),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("REVELAR DA BASE", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val startersList = roster.filter { it.isStarter }.sortedWith(compareBy({ when(it.position) { "GOL" -> 1; "LAT" -> 2; "ZAG" -> 3; "VOL" -> 4; "MEI" -> 5; else -> 6 } }, { -it.force }))
            val reservesList = roster.filter { !it.isStarter }.sortedWith(compareBy({ when(it.position) { "GOL" -> 1; "LAT" -> 2; "ZAG" -> 3; "VOL" -> 4; "MEI" -> 5; else -> 6 } }, { -it.force }))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text(
                        text = "TITULARES (${startersList.size}/11)",
                        color = AccentLime,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }

                items(startersList) { player ->
                    PlayerCard(player = player) { selectedPlayerForDialog = player }
                }

                if (reservesList.isNotEmpty()) {
                    item {
                        Text(
                            text = "RESERVAS (${reservesList.size})",
                            color = Color.LightGray,
                            fontWeight = FontWeight.Black,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                        )
                    }

                    items(reservesList) { player ->
                        PlayerCard(player = player) { selectedPlayerForDialog = player }
                    }
                }
            }
        } else {
            // CATEGORIA DE BASE VIEW
            val prospects = viewModel.parseProspects(s.academyProspects)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header card with Academy Infrastructure
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Text("Centro de Treinamento", color = AccentGold, fontWeight = FontWeight.Black, fontSize = 12.sp)
                                Text("NÍVEL ${s.academyLevel} DE INFRAESTRUTURA", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                            Icon(Icons.Default.School, contentDescription = null, tint = AccentGold, modifier = Modifier.size(32.dp))
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = when (s.academyLevel) {
                                1 -> "Infraestrutura Básica. Capacidade para 2 jovens. Revelação com força modesta."
                                2 -> "Infraestrutura Moderna. Capacidade para 3 jovens. Força inicial e potencial aumentados."
                                else -> "Infraestrutura de Elite. Capacidade para 4 jovens. Alta probabilidade de revelar craques nacionais."
                            },
                            color = Color.Gray,
                            fontSize = 11.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        if (s.academyLevel < 3) {
                            val upgradeCost = if (s.academyLevel == 1) 500000L else 1200000L
                            Button(
                                onClick = { viewModel.upgradeAcademyLevel() },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = TurfDeepGreen, contentColor = AccentLime),
                                shape = RoundedCornerShape(6.dp),
                                enabled = s.bankBalance >= upgradeCost
                            ) {
                                Text("MELHORAR CT PARA NÍVEL ${s.academyLevel + 1} (R$ %,d)".format(upgradeCost), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(TurfDeepGreen.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                    .padding(8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("INFRAESTRUTURA DE BASE MÁXIMA ALCANÇADA 🎉", color = AccentLime, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Weekly Academy investment
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Aporte Semanal de Investimento", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Aumenta significativamente a evolução semanal dos atributos das promessas.", color = Color.Gray, fontSize = 11.sp)
                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val investments = listOf(10000L, 30000L, 70000L)
                            investments.forEach { inv ->
                                Button(
                                    onClick = { viewModel.adjustAcademyInvestment(inv) },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (s.academyWeeklyInvestment == inv) TurfDeepGreen else Color.Gray.copy(alpha = 0.1f),
                                        contentColor = if (s.academyWeeklyInvestment == inv) AccentLime else Color.White
                                    ),
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(vertical = 4.dp)
                                ) {
                                    Text("R$ %,d".format(inv), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Academy prospects list
                Text(
                    "JOVENS PROMESSAS EM FORMAÇÃO (${prospects.size})",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 8.dp)
                )

                if (prospects.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CardSurfaceDark, RoundedCornerShape(12.dp))
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Nenhum jovem em treinamento. Aguardando observador scout trazer promessas...", color = Color.Gray, fontSize = 11.sp, textAlign = TextAlign.Center)
                    }
                } else {
                    prospects.forEach { prospect ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .background(AccentGold.copy(alpha = 0.2f), RoundedCornerShape(6.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(prospect.position, color = AccentGold, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                }
                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(prospect.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("Idade: ${prospect.age} anos • Potencial: ~${prospect.potential}", color = Color.Gray, fontSize = 11.sp)
                                    Text("Força Atual: ${prospect.force}", color = AccentLime, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Button(
                                        onClick = { viewModel.promoteAcademyProspect(prospect) },
                                        colors = ButtonDefaults.buttonColors(containerColor = TurfDeepGreen, contentColor = AccentLime),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        shape = RoundedCornerShape(4.dp),
                                        enabled = s.bankBalance >= 50000L && roster.size < 30
                                    ) {
                                        Text(if (roster.size >= 30) "ELENCO CHEIO" else "SUBIR (R$ 50k)", fontSize = 9.sp, fontWeight = FontWeight.Black)
                                    }

                                    Button(
                                        onClick = { viewModel.dismissAcademyProspect(prospect) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.Red.copy(alpha = 0.15f), contentColor = Color.Red),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text("DISPENSAR", fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        selectedPlayerForDialog?.let { p ->
            val updatedPlayer = roster.find { it.id == p.id } ?: p
            PlayerActionDialog(
                player = updatedPlayer,
                onDismiss = { selectedPlayerForDialog = null },
                onRenew = {
                    viewModel.renewContract(updatedPlayer, 52)
                    selectedPlayerForDialog = null
                },
                onSell = {
                    viewModel.sellPlayer(updatedPlayer, updatedPlayer.calculateMarketValue())
                    selectedPlayerForDialog = null
                },
                onToggleStarter = { isStarter ->
                    viewModel.setPlayerStarter(updatedPlayer.id, isStarter)
                    selectedPlayerForDialog = null
                }
            )
        }

        if (showAcademyDialog) {
            YouthAcademyDialog(
                rosterSize = roster.size,
                onDismiss = { showAcademyDialog = false },
                onInvest = {
                    viewModel.promoteYouthAcademy()
                    showAcademyDialog = false
                }
            )
        }

        if (showJsonImportDialog) {
            JsonImportDialog(
                viewModel = viewModel,
                onDismiss = { showJsonImportDialog = false }
            )
        }
    }
}

@Composable
fun TacticsTab(viewModel: GameViewModel) {
    val playerTeam by viewModel.playerTeam.collectAsStateWithLifecycle()
    val formation by viewModel.playerFormation.collectAsStateWithLifecycle()
    val style by viewModel.playerStyle.collectAsStateWithLifecycle()
    val roster by viewModel.playerRoster.collectAsStateWithLifecycle()

    val calculatedRating = GameEngine.calculateTeamRating(roster)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Tática de Jogo", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("Configure sua escalação e modo de operar", color = Color.Gray, fontSize = 11.sp)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("AVALIAÇÃO GERAL", color = Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text("$calculatedRating", color = AccentGold, fontSize = 24.sp, fontWeight = FontWeight.Black)
                }
            }
        }

        // Dropdown configs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Formations selector
            Column(modifier = Modifier.weight(1f)) {
                Text("Esquema Tático", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CardSurfaceDark)
                ) {
                    var expanded by remember { mutableStateOf(false) }
                    Box {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expanded = true }
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(formation, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold)
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Color.White)
                        }
                        DropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false },
                            modifier = Modifier.background(CardSurfaceDark)
                        ) {
                            GameEngine.formations.forEach { form ->
                                DropdownMenuItem(
                                    text = { Text(form, color = MaterialTheme.colorScheme.onBackground) },
                                    onClick = {
                                        viewModel.setTactics(form, style)
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Play style selector
            Column(modifier = Modifier.weight(1f)) {
                Text("Estilo de Jogo", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CardSurfaceDark)
                ) {
                    var expanded by remember { mutableStateOf(false) }
                    Box {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expanded = true }
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(style, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold)
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Color.White)
                        }
                        DropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false },
                            modifier = Modifier.background(CardSurfaceDark)
                        ) {
                            GameEngine.playStyles.forEach { st ->
                                DropdownMenuItem(
                                    text = { Text(st, color = MaterialTheme.colorScheme.onBackground) },
                                    onClick = {
                                        viewModel.setTactics(formation, st)
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Tactical Roles Card
        val captainId by viewModel.captainPlayerId.collectAsStateWithLifecycle()
        val penaltyId by viewModel.penaltyPlayerId.collectAsStateWithLifecycle()
        val freekickId by viewModel.freekickPlayerId.collectAsStateWithLifecycle()
        val cornerId by viewModel.cornerPlayerId.collectAsStateWithLifecycle()

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Funções Táticas & Liderança", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("Defina as principais responsabilidades táticas do seu elenco.", color = Color.Gray, fontSize = 11.sp)
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        TacticalRoleSelector(
                            roleLabel = "Capitão",
                            roleIcon = "👑",
                            selectedPlayerId = captainId,
                            roster = roster,
                            onSelect = { viewModel.setTacticalRole("CAPTAIN", it) }
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        TacticalRoleSelector(
                            roleLabel = "Pênaltis",
                            roleIcon = "🎯",
                            selectedPlayerId = penaltyId,
                            roster = roster,
                            onSelect = { viewModel.setTacticalRole("PENALTY", it) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        TacticalRoleSelector(
                            roleLabel = "Faltas",
                            roleIcon = "☄️",
                            selectedPlayerId = freekickId,
                            roster = roster,
                            onSelect = { viewModel.setTacticalRole("FREEKICK", it) }
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        TacticalRoleSelector(
                            roleLabel = "Escanteios",
                            roleIcon = "📐",
                            selectedPlayerId = cornerId,
                            roster = roster,
                            onSelect = { viewModel.setTacticalRole("CORNER", it) }
                        )
                    }
                }
            }
        }

        // Football Pitch Visual Representation!
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .border(2.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(12.dp)),
            colors = CardDefaults.cardColors(containerColor = TurfDeepGreen),
            shape = RoundedCornerShape(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Tactical lines
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(1.5.dp, Color.White.copy(alpha = 0.4f))
                ) {
                    // Center line
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.5.dp)
                            .background(Color.White.copy(alpha = 0.4f))
                            .align(Alignment.Center)
                    )
                    // Center Circle
                    Box(
                        modifier = Modifier
                            .size(70.dp)
                            .border(1.5.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                            .align(Alignment.Center)
                    )
                }

                // Pitch Players arranged dynamically as 11 dots according to selected formation!
                val starters = roster.filter { it.isStarter }
                val goalkeeper = starters.find { it.position == "GOL" } ?: starters.lastOrNull()
                val outfieldPlayers = starters.filter { it != goalkeeper }

                val slots = getFormationSlots(formation)
                val mapped = mapPlayersToFormation(outfieldPlayers, slots)
                val adjustedMapped = resolveMiniPitchOverlaps(mapped, minDistance = 0.12f)

                val assignedOriginalSlots = mapped.map { it.second }.toSet()
                val unassignedSlots = slots.filter { it !in assignedOriginalSlots }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val w = maxWidth
                    val h = maxHeight

                    // 1. Render goalkeeper
                    val gkX = w * 0.5f - 27.5.dp
                    val gkY = h * 0.88f - 20.dp

                    Box(modifier = Modifier.offset(x = gkX, y = gkY)) {
                        SinglePitchPlayerDot(goalkeeper, "GOL", NeonGoldAccent)
                    }

                    // 2. Render assigned outfield players
                    for (pair in adjustedMapped) {
                        val player = pair.first
                        val slot = pair.second
                        val px = w * slot.x - 27.5.dp
                        val py = h * slot.y - 20.dp

                        val color = when (slot.role) {
                            "ZAG", "LAT" -> NeonBlueAccent
                            "VOL", "MEI" -> NeonGreenAccent
                            else -> NeonPurpleAccent
                        }

                        Box(modifier = Modifier.offset(x = px, y = py)) {
                            SinglePitchPlayerDot(player, slot.name, color)
                        }
                    }

                    // 3. Render unassigned slots as empty positions
                    for (slot in unassignedSlots) {
                        val px = w * slot.x - 27.5.dp
                        val py = h * slot.y - 20.dp

                        val color = when (slot.role) {
                            "ZAG", "LAT" -> NeonBlueAccent
                            "VOL", "MEI" -> NeonGreenAccent
                            else -> NeonPurpleAccent
                        }

                        Box(modifier = Modifier.offset(x = px, y = py)) {
                            SinglePitchPlayerDot(null, slot.name, color)
                        }
                    }
                }
            }
        }

        // Assistant Coach Suggestions Card
        val context = LocalContext.current
        val (recForm, recStyle, recAdvice) = remember(roster) {
            val rating = GameEngine.calculateTeamRating(roster)
            val forwards = roster.filter { it.position == "ATA" }
            if (rating < 65) {
                Triple("4-4-2", "Retranca", "Temos um elenco limitado técnica e fisicamente. Recomendo focar na defesa sólida e jogar fechado por uma bola rápida.")
            } else if (forwards.size >= 3 && forwards.any { it.force > 72 }) {
                Triple("4-3-3", "Ataque Total", "Nosso poder de fogo ofensivo é excelente! Recomendo pressionar alto e sobrecarregar o adversário no esquema 4-3-3.")
            } else {
                Triple("4-4-2", "Equilibrado", "Temos um elenco bem equilibrado. Recomendo manter a posse de bola firme e controlar o ritmo do jogo no meio-campo.")
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, AccentLime.copy(alpha = 0.3f))
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🧔", fontSize = 24.sp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("SUGESTÃO DO AUXILIAR TÉCNICO", color = AccentLime, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        Text(recAdvice, color = Color.White.copy(alpha = 0.9f), fontSize = 11.sp, lineHeight = 14.sp)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        SuggestionBadge(label = "Tática: $recForm")
                        SuggestionBadge(label = "Estilo: $recStyle")
                    }
                    Button(
                        onClick = {
                            viewModel.setTactics(recForm, recStyle)
                            Toast.makeText(context, "Sugestão do auxiliar aplicada!", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TurfDeepGreen),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text("Aplicar", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun TacticalRoleSelector(
    roleLabel: String,
    roleIcon: String,
    selectedPlayerId: Long?,
    roster: List<Player>,
    onSelect: (Long) -> Unit
) {
    val selectedPlayer = roster.find { it.id == selectedPlayerId }
    var expanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text("$roleIcon $roleLabel", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(4.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background)
        ) {
            Box {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expanded = true }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedPlayer?.let { "${it.name} (${it.position} - FOR ${it.force})" } ?: "Não Definido",
                        color = if (selectedPlayer != null) Color.White else Color.Gray,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Color.White)
                }
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    modifier = Modifier.background(CardSurfaceDark)
                ) {
                    roster.forEach { p ->
                        DropdownMenuItem(
                            text = { Text("${p.name} (${p.position} - FOR ${p.force})", color = Color.White, fontSize = 11.sp) },
                            onClick = {
                                onSelect(p.id)
                                expanded = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SuggestionBadge(label: String) {
    Box(
        modifier = Modifier
            .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(label, color = Color.LightGray, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SinglePitchPlayerDot(player: Player?, defaultPos: String, color: Color) {
    val displayName = player?.name?.split(" ")?.lastOrNull()?.take(10) ?: defaultPos
    val displayForce = player?.force?.toString() ?: defaultPos
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(55.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .background(if (player != null) color else Color.Gray.copy(alpha = 0.5f), CircleShape)
                .border(1.5.dp, if (player != null) Color.White else Color.White.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = displayForce,
                fontSize = if (player != null) 11.sp else 9.sp,
                fontWeight = FontWeight.Black,
                color = if (player != null) TurfPitchDark else Color.White
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = displayName,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            color = if (player != null) Color.White else Color.White.copy(alpha = 0.6f),
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun PitchPlayerNode(pos: String, count: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(AccentLime, CircleShape)
                .border(1.5.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(pos, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TurfDeepGreen)
        }
        Text("x$count", color = MaterialTheme.colorScheme.onBackground, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun MarketTab(viewModel: GameViewModel) {
    val allPlayers by viewModel.allPlayers.collectAsStateWithLifecycle()
    val allTeams by viewModel.allTeams.collectAsStateWithLifecycle()
    val save by viewModel.gameSave.collectAsStateWithLifecycle()
    val roster by viewModel.playerRoster.collectAsStateWithLifecycle()

    val searchPos by viewModel.transferSearchPos.collectAsStateWithLifecycle()
    val searchMinForce by viewModel.transferSearchMinForce.collectAsStateWithLifecycle()
    val searchMaxAge by viewModel.transferSearchMaxAge.collectAsStateWithLifecycle()
    val searchMaxPrice by viewModel.transferSearchMaxPrice.collectAsStateWithLifecycle()
    val searchSortBy by viewModel.transferSearchSortBy.collectAsStateWithLifecycle()
    val incomingOffers by viewModel.incomingOffers.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedPlayerForPurchase by remember { mutableStateOf<Player?>(null) }
    var selectedPlayerForScouting by remember { mutableStateOf<Player?>(null) }
    var currentSubTab by remember { mutableStateOf("MERCADO") } // "MERCADO" or "STAFF"

    val isWindowOpen = save?.let { GameCalendar.isTransferWindowOpen(it.currentSeason, it.currentWeek) } ?: false
    val currentDateStr = save?.let { GameCalendar.getLongFormattedDate(it.currentSeason, it.currentWeek) } ?: ""

    val availablePlayers = remember(allPlayers, searchQuery, searchPos, searchMinForce, searchMaxAge, searchMaxPrice, searchSortBy) {
        allPlayers.filter { player ->
            player.teamId != save?.playerTeamId &&
            (searchQuery.isBlank() || player.name.contains(searchQuery, ignoreCase = true)) &&
            (searchPos == "TODOS" || player.position == searchPos) &&
            player.force >= searchMinForce &&
            player.age <= searchMaxAge &&
            (searchMaxPrice >= 500_000_000L || viewModel.getDynamicPlayerPrice(player) <= searchMaxPrice)
        }.let { filtered ->
            when (searchSortBy) {
                "FORCA_DESC" -> filtered.sortedByDescending { it.force }
                "FORCA_ASC" -> filtered.sortedBy { it.force }
                "IDADE_ASC" -> filtered.sortedBy { it.age }
                "IDADE_DESC" -> filtered.sortedByDescending { it.age }
                "NOME" -> filtered.sortedBy { it.name }
                "VALOR_ASC" -> filtered.sortedBy { viewModel.getDynamicPlayerPrice(it) }
                "VALOR_DESC" -> filtered.sortedByDescending { viewModel.getDynamicPlayerPrice(it) }
                else -> filtered
            }
        }.take(80)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Sub-Tab Switcher
        Row(
            modifier = Modifier.fillMaxWidth().background(CardSurfaceDark).padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val subTabs = listOf(
                "MERCADO" to "MERCADO",
                "OLHEIRO" to "OLHEIRO",
                "STAFF" to "STAFF"
            )
            subTabs.forEach { tab ->
                val isSelected = currentSubTab == tab.first
                Card(
                    modifier = Modifier.weight(1f).clickable { currentSubTab = tab.first },
                    colors = CardDefaults.cardColors(containerColor = if (isSelected) AccentGold else Color.White.copy(alpha = 0.05f)),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Box(modifier = Modifier.padding(8.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            text = tab.second,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = if (isSelected) TurfDeepGreen else Color.LightGray
                        )
                    }
                }
            }
        }

        if (currentSubTab == "MERCADO") {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                // Header Info
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("MERCADO DE ATLETAS", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Black, fontSize = 16.sp)
                    Text("Negocie contratações dinâmicas de jogadores sob as leis da IA de mercado", color = Color.Gray, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(currentDateStr, color = AccentGold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Surface(
                            color = if (isWindowOpen) TurfDeepGreen else Color.Red.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = if (isWindowOpen) "JANELA ABERTA 🟢" else "JANELA FECHADA 🔴",
                                color = if (isWindowOpen) AccentLime else Color.Red,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                // Economic news drainage panel
                if (save?.activeNewsTitle != null) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color.Red.copy(alpha = 0.1f)),
                            border = BorderStroke(1.dp, Color.Red),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Warning, contentDescription = null, tint = Color.Red, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = save?.activeNewsTitle ?: "",
                                        color = Color.White,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 12.sp
                                    )
                                }
                                Text(
                                    text = save?.activeNewsDesc ?: "",
                                    color = Color.LightGray,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }

                // Incoming Offers Section
                if (isWindowOpen && incomingOffers.isNotEmpty()) {
                    item {
                        Text("📩 PROPOSTAS RECEBIDAS PELO SEU ELENCO (${incomingOffers.size})", color = AccentLime, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    items(incomingOffers) { offer ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, AccentLime.copy(alpha = 0.3f), RoundedCornerShape(8.dp)),
                            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = if (offer.offerType == "EMPRESTIMO") TurfDeepGreen else AccentGold.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(3.dp)
                                    ) {
                                        Text(
                                            text = offer.offerType,
                                            color = if (offer.offerType == "EMPRESTIMO") AccentLime else AccentGold,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Black,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                        )
                                    }
                                    Text("De: ${offer.buyerTeamName}", color = Color.Gray, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(offer.player.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("${offer.player.position} • FOR ${offer.player.force} • ${offer.player.age} anos", color = Color.LightGray, fontSize = 11.sp)
                                Spacer(modifier = Modifier.height(6.dp))
                                
                                val label = if (offer.offerType == "EMPRESTIMO") "Taxa / Período:" else "Valor da Proposta:"
                                val valueStr = if (offer.offerType == "EMPRESTIMO") "R$ %,d (%d sem.)".format(offer.price, offer.durationWeeks) else "R$ %,d".format(offer.price)
                                
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(label, color = Color.Gray, fontSize = 9.sp)
                                        Text(valueStr, color = AccentLime, fontSize = 13.sp, fontWeight = FontWeight.Black)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Button(
                                            onClick = { viewModel.declineIncomingOffer(offer) },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color.Red.copy(alpha = 0.2f), contentColor = Color.Red),
                                            shape = RoundedCornerShape(4.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier.height(28.dp)
                                        ) {
                                            Text("RECUSAR", fontSize = 9.sp, fontWeight = FontWeight.Black)
                                        }
                                        Button(
                                            onClick = { viewModel.acceptIncomingOffer(offer) },
                                            colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = TurfDeepGreen),
                                            shape = RoundedCornerShape(4.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier.height(28.dp)
                                        ) {
                                            Text("ACEITAR", fontSize = 9.sp, fontWeight = FontWeight.Black)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Filters Section
                item {
                    var filtersExpanded by remember { mutableStateOf(false) }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = CardSurfaceDark)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Filtros de Busca", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                TextButton(onClick = { filtersExpanded = !filtersExpanded }) {
                                    Text(if (filtersExpanded) "RECOLHER" else "EXPANDIR", color = AccentGold, fontSize = 11.sp)
                                }
                            }

                            // Name Search Input
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Buscar por nome do atleta...", color = Color.Gray, fontSize = 11.sp) },
                                singleLine = true,
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = AccentGold, modifier = Modifier.size(18.dp)) },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(Icons.Default.Clear, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = AccentGold,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                                    focusedContainerColor = CardSurfaceDark,
                                    unfocusedContainerColor = CardSurfaceDark,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                ),
                                shape = RoundedCornerShape(8.dp)
                            )

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val positions = listOf("TODOS", "GOL", "ZAG", "LAT", "VOL", "MEI", "ATA")
                                items(positions) { pos ->
                                    val isSelected = searchPos == pos
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { viewModel.setTransferFilters(pos, searchMinForce, searchMaxAge, searchMaxPrice, searchSortBy) },
                                        label = { Text(pos, fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = AccentLime,
                                            selectedLabelColor = TurfDeepGreen,
                                            containerColor = Color.White.copy(alpha = 0.05f),
                                            labelColor = Color.LightGray
                                        )
                                    )
                                }
                            }

                            if (filtersExpanded) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    // Min Force
                                    Column {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Força Mínima (OVR):", color = Color.Gray, fontSize = 11.sp)
                                            Text("${searchMinForce}", color = AccentGold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                        }
                                        Slider(
                                            value = searchMinForce.toFloat(),
                                            onValueChange = { viewModel.setTransferFilters(searchPos, it.toInt(), searchMaxAge, searchMaxPrice, searchSortBy) },
                                            valueRange = 30f..99f,
                                            colors = SliderDefaults.colors(activeTrackColor = AccentLime, thumbColor = AccentGold),
                                            modifier = Modifier.height(24.dp)
                                        )
                                    }

                                    // Max Age
                                    Column {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Idade Máxima:", color = Color.Gray, fontSize = 11.sp)
                                            Text("${searchMaxAge} anos", color = AccentGold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                        }
                                        Slider(
                                            value = searchMaxAge.toFloat(),
                                            onValueChange = { viewModel.setTransferFilters(searchPos, searchMinForce, it.toInt(), searchMaxPrice, searchSortBy) },
                                            valueRange = 15f..40f,
                                            colors = SliderDefaults.colors(activeTrackColor = AccentLime, thumbColor = AccentGold),
                                            modifier = Modifier.height(24.dp)
                                        )
                                    }

                                    // Max Price
                                    Column {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Preço Máximo:", color = Color.Gray, fontSize = 11.sp)
                                            val priceLabel = if (searchMaxPrice >= 500_000_000L) "Sem Limite" else "R$ %,d".format(searchMaxPrice)
                                            Text(priceLabel, color = AccentLime, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                        }
                                        Slider(
                                            value = searchMaxPrice.toFloat().coerceIn(1_000_000f, 500_000_000f),
                                            onValueChange = { viewModel.setTransferFilters(searchPos, searchMinForce, searchMaxAge, it.toLong(), searchSortBy) },
                                            valueRange = 1_000_000f..500_000_000f,
                                            colors = SliderDefaults.colors(activeTrackColor = AccentLime, thumbColor = AccentGold),
                                            modifier = Modifier.height(24.dp)
                                        )
                                    }

                                    // Sort Order
                                    Column {
                                        Text("Ordenar por:", color = Color.Gray, fontSize = 11.sp)
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            val sortOptions = listOf("FORCA_DESC" to "Força (Dec)", "VALOR_ASC" to "Preço (Cres)", "VALOR_DESC" to "Preço (Dec)", "IDADE_ASC" to "Idade (Cres)")
                                            sortOptions.forEach { opt ->
                                                val isSelected = searchSortBy == opt.first
                                                Card(
                                                    modifier = Modifier.weight(1f).clickable { viewModel.setTransferFilters(searchPos, searchMinForce, searchMaxAge, searchMaxPrice, opt.first) },
                                                    colors = CardDefaults.cardColors(containerColor = if (isSelected) AccentLime else Color.White.copy(alpha = 0.05f))
                                                ) {
                                                    Box(modifier = Modifier.padding(6.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                                        Text(opt.second, fontSize = 8.sp, fontWeight = FontWeight.Bold, color = if (isSelected) TurfDeepGreen else Color.LightGray)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Table Columns Headers
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = CardSurfaceDark.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("JOGADOR / IDADE", color = Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.5f))
                            Text("FOR", color = Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.4f), textAlign = TextAlign.Center)
                            Text("VALOR", color = Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.0f), textAlign = TextAlign.Center)
                            Text("AÇÃO", color = Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.0f), textAlign = TextAlign.Center)
                        }
                    }
                }

                if (availablePlayers.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark)
                        ) {
                            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                Text("Nenhum jogador encontrado com os filtros atuais.", color = Color.Gray, fontSize = 12.sp)
                            }
                        }
                    }
                } else {
                    items(availablePlayers) { player ->
                        val club = allTeams.find { it.id == player.teamId } ?: GlobalFootballSystem.getTeamByGlobalId(player.teamId)
                        val isGlobalReveal = save?.globalScoutRevealWeeksRemaining ?: 0 > 0
                        val scoutedLevel = player.scoutedLevel
                        val observedForce = player.getObservedForce(isGlobalReveal, player.teamId == save?.playerTeamId)

                        val dynamicPrice = viewModel.getDynamicPlayerPrice(player)

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { if (scoutedLevel >= 0) selectedPlayerForPurchase = player },
                            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1.5f)) {
                                    Text(player.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(player.position, color = AccentLime, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("•", color = Color.Gray, fontSize = 10.sp)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("${player.age}a", color = Color.LightGray, fontSize = 10.sp)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("•", color = Color.Gray, fontSize = 10.sp)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(club?.name ?: "Sem Clube", color = Color.Gray, fontSize = 10.sp, maxLines = 1)
                                    }
                                }

                                Text(
                                    text = observedForce,
                                    color = AccentGold,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.weight(0.4f),
                                    textAlign = TextAlign.Center
                                )

                                Text(
                                    text = "R$ %,d".format(dynamicPrice),
                                    color = AccentLime,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1.0f),
                                    textAlign = TextAlign.Center
                                )

                                Box(modifier = Modifier.weight(1.0f), contentAlignment = Alignment.Center) {
                                    if (scoutedLevel <= 0 && !isGlobalReveal) {
                                        if (scoutedLevel < 0) {
                                            Text("OBSERVANDO", color = AccentGold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                        } else {
                                            Button(
                                                onClick = { selectedPlayerForScouting = player },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = TurfDeepGreen),
                                                shape = RoundedCornerShape(4.dp),
                                                modifier = Modifier.height(26.dp)
                                            ) {
                                                Text("OBSERVAR", fontSize = 9.sp, fontWeight = FontWeight.Black)
                                            }
                                        }
                                    } else {
                                        Button(
                                            onClick = { if (isWindowOpen) selectedPlayerForPurchase = player },
                                            enabled = isWindowOpen,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = AccentLime,
                                                contentColor = TurfDeepGreen,
                                                disabledContainerColor = Color.White.copy(alpha = 0.08f),
                                                disabledContentColor = Color.Gray
                                            ),
                                            shape = RoundedCornerShape(4.dp),
                                            modifier = Modifier.height(26.dp)
                                        ) {
                                            Text(if (isWindowOpen) "NEGOCIAR" else "FECHADA", fontSize = 9.sp, fontWeight = FontWeight.Black)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else if (currentSubTab == "OLHEIRO") {
            // Olheiro (Monitorados) panel
            val watchlist by viewModel.watchlist.collectAsStateWithLifecycle()
            val watchedPlayers = allPlayers.filter { it.id in watchlist }

            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("OLHEIRO (ATLETAS MONITORADOS)", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
                    Text("Acompanhe em tempo real o desenvolvimento dos atletas sob monitoramento, mesmo que estejam em outros times.", color = Color.Gray, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(16.dp))
                }

                if (watchedPlayers.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.02f)),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.05f))
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp).fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.VisibilityOff, contentDescription = null, modifier = Modifier.size(48.dp), tint = Color.Gray)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("Nenhum atleta monitorado.", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Abra um atleta no mercado e clique em 'FICAR DE OLHO' para começar a monitorar o seu desenvolvimento.", color = Color.Gray, fontSize = 11.sp, textAlign = TextAlign.Center)
                            }
                        }
                    }
                } else {
                    items(watchedPlayers, key = { it.id }) { player ->
                        val currentTeam = allTeams.find { it.id == player.teamId }
                        val isGlobalReveal = save?.globalScoutRevealWeeksRemaining ?: 0 > 0
                        val observedForce = player.getObservedForce(isGlobalReveal, player.teamId == save?.playerTeamId)
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedPlayerForPurchase = player },
                            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
                            border = BorderStroke(1.dp, AccentGold.copy(alpha = 0.2f))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(AccentLime.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                                        .border(0.5.dp, AccentLime, RoundedCornerShape(8.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(player.position, color = AccentLime, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(player.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text(
                                        text = "Time: ${currentTeam?.name ?: "Sem Clube"} • Força: $observedForce • Idade: ${player.age} anos",
                                        color = Color.LightGray,
                                        fontSize = 11.sp
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    val dynamicPrice = viewModel.getDynamicPlayerPrice(player)
                                    Text("R$ %,d".format(dynamicPrice), color = AccentGold, fontWeight = FontWeight.Black, fontSize = 12.sp)
                                    Text("Monitorado", color = Color(0xFF8E24AA), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Staff Panel
            Box(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                StaffPanel(viewModel, save)
            }
        }
    }

    selectedPlayerForScouting?.let { p ->
        ScoutSelectionDialog(
            player = p,
            viewModel = viewModel,
            onDismiss = { selectedPlayerForScouting = null }
        )
    }

    selectedPlayerForPurchase?.let { p ->
        PurchaseNegotiationDialog(
            player = p,
            viewModel = viewModel,
            onDismiss = { selectedPlayerForPurchase = null }
        )
    }
}

@Composable
fun StaffPanel(viewModel: GameViewModel, save: GameSave?) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "GERENCIAMENTO DE COMISSÃO TÉCNICA (STAFF)",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
        Text(
            text = "Contrate profissionais especializados de nível mundial para elevar o desempenho técnico do clube.",
            color = Color.Gray,
            fontSize = 11.sp
        )

        // Treinador Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
            border = BorderStroke(1.dp, if (save?.hasHiredCoach == true) TurfDeepGreen else Color.White.copy(alpha = 0.1f)),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Treinador de Elite (OVR Máximo)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("Especialidade: Aceleração de Evolução de Jovens", color = Color.Gray, fontSize = 11.sp)
                    }
                    if (save?.hasHiredCoach == true) {
                        Surface(color = TurfDeepGreen, shape = RoundedCornerShape(4.dp)) {
                            Text("CONTRATADO • ATIVO", color = AccentLime, fontWeight = FontWeight.Bold, fontSize = 9.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                        }
                    } else {
                        Text("R$ 8.000.000", color = AccentGold, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                }
                Text(
                    text = "Aumenta em 10% a chance semanal de evolução dos atributos (+1 OVR) para todos os jogadores do elenco profissional com menos de 23 anos.",
                    color = Color.LightGray,
                    fontSize = 11.sp
                )
                if (save?.hasHiredCoach != true) {
                    Button(
                        onClick = { viewModel.hireStaff("COACH") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = TurfDeepGreen)
                    ) {
                        Text("CONTRATAR COMISSÃO DE TREINADORES", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Fisioterapeuta Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
            border = BorderStroke(1.dp, if (save?.hasHiredPhysio == true) TurfDeepGreen else Color.White.copy(alpha = 0.1f)),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Fisioterapeuta Chefe (Especialista)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("Especialidade: Redução e Prevenção de Lesões", color = Color.Gray, fontSize = 11.sp)
                    }
                    if (save?.hasHiredPhysio == true) {
                        Surface(color = TurfDeepGreen, shape = RoundedCornerShape(4.dp)) {
                            Text("CONTRATADO • ATIVO", color = AccentLime, fontWeight = FontWeight.Bold, fontSize = 9.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                        }
                    } else {
                        Text("R$ 5.000.000", color = AccentGold, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                }
                Text(
                    text = "Melhora as instalações médicas do clube reduzindo em 20% a duração média de todas as lesões graves sofridas durante as partidas profissionais.",
                    color = Color.LightGray,
                    fontSize = 11.sp
                )
                if (save?.hasHiredPhysio != true) {
                    Button(
                        onClick = { viewModel.hireStaff("PHYSIO") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = TurfDeepGreen)
                    ) {
                        Text("CONTRATAR DEPARTAMENTO DE FISIOTERAPIA", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun ScoutSelectionDialog(
    player: Player,
    viewModel: GameViewModel,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(2.dp, AccentGold)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = "CONTRATAR OLHEIRO",
                    color = AccentGold,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = "Escolha o nível de detalhamento do relatório técnico para ${player.name}:",
                    color = Color.LightGray,
                    fontSize = 12.sp
                )

                // Scout Level 1 option
                Card(
                    modifier = Modifier.fillMaxWidth().clickable {
                        viewModel.scoutPlayer(player, 1)
                        onDismiss()
                    },
                    colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.05f)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Olheiro Nível 1", color = Color.White, fontWeight = FontWeight.Bold)
                            Text("R$ 50.000", color = AccentLime, fontWeight = FontWeight.Black)
                        }
                        Text("Revela os atributos com margem de erro de ±5 após 1 rodada.", color = Color.Gray, fontSize = 11.sp)
                    }
                }

                // Scout Level 3 option
                Card(
                    modifier = Modifier.fillMaxWidth().clickable {
                        viewModel.scoutPlayer(player, 3)
                        onDismiss()
                    },
                    colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.05f)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Olheiro Nível 3", color = Color.White, fontWeight = FontWeight.Bold)
                            Text("R$ 150.000", color = AccentLime, fontWeight = FontWeight.Black)
                        }
                        Text("Revela os atributos com margem de erro de ±2 após 1 rodada.", color = Color.Gray, fontSize = 11.sp)
                    }
                }

                // Scout Level 5 option
                Card(
                    modifier = Modifier.fillMaxWidth().clickable {
                        viewModel.scoutPlayer(player, 5)
                        onDismiss()
                    },
                    colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.05f)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Olheiro Nível 5 (Exato)", color = Color.White, fontWeight = FontWeight.Bold)
                            Text("R$ 400.000", color = AccentLime, fontWeight = FontWeight.Black)
                        }
                        Text("Revela os atributos reais e exatos sem erros após 1 rodada.", color = Color.Gray, fontSize = 11.sp)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) {
                        Text("CANCELAR", color = Color.Gray)
                    }
                }
            }
        }
    }
}

@Composable
fun FinanceTab(viewModel: GameViewModel) {
    val saveState by viewModel.gameSave.collectAsStateWithLifecycle()
    val roster by viewModel.playerRoster.collectAsStateWithLifecycle()
    val playerTeam by viewModel.playerTeam.collectAsStateWithLifecycle()

    val s = saveState
    if (s == null) return

    val totalWage = (roster.sumOf { it.salary } * 0.18).toLong()
    val expectedRevenue = if (s.sponsorWeeksRemaining > 0) {
        (300000.0 + (s.coachReputation * 15000.0)).toLong()
    } else {
        s.sponsorWeekly
    }

    val academyMaintenance = when (s.academyLevel) {
        2 -> 25000L
        3 -> 50000L
        else -> 10000L
    }
    val totalAcademyCost = academyMaintenance + s.academyWeeklyInvestment

    // Sócio-Torcedores calculations
    val socioRevenue = (s.socioTorcedoresCount * 45.0).toLong()

    // Bilheteria calculations
    val baseAttendanceRate = 0.4 + (s.coachReputation / 200.0)
    val priceFactor = (1.5 - ((s.ticketPrice - 30.0) * 0.012)).coerceIn(0.35, 1.5)
    val maxCap = maxOf(1000, s.stadiumCapacity)
    val minCap = minOf(1000, maxCap)
    val estAttendance = (s.stadiumCapacity * baseAttendanceRate * priceFactor).toInt().coerceIn(minCap, maxCap)
    val estTicketRevenue = (estAttendance * s.ticketPrice * 2.0).toLong()

    val division = playerTeam?.division ?: 1
    val overheadCost = when (division) {
        1 -> 500000L
        2 -> 150000L
        3 -> 50000L
        else -> 15000L
    }
    val cap = ((expectedRevenue + socioRevenue + (estTicketRevenue / 2)) * 0.65).toLong()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Sponsorship Contract Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Handshake, contentDescription = null, tint = AccentGold, modifier = Modifier.size(20.dp))
                    Text("Contrato de Patrocínio Máster", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                Spacer(modifier = Modifier.height(12.dp))

                if (s.sponsorWeeksRemaining > 0) {
                    // Active sponsor info
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(TurfDeepGreen.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                            .border(1.dp, TurfDeepGreen.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                            .padding(12.dp)
                    ) {
                        Column {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                  Text(s.sponsorName, color = AccentLime, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Surface(color = TurfDeepGreen, shape = RoundedCornerShape(4.dp)) {
                                    Text("ATIVO", color = AccentLime, fontWeight = FontWeight.Black, fontSize = 9.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Aporte Semanal:", color = Color.Gray, fontSize = 12.sp)
                                Text("R$ %,d".format(s.sponsorWeekly), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Vigência Restante:", color = Color.Gray, fontSize = 12.sp)
                                Text("${s.sponsorWeeksRemaining} semanas", color = AccentGold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                } else {
                    // Choose a sponsor
                    Text("Escolha uma proposta comercial para assinar imediatamente:", color = Color.Gray, fontSize = 11.sp)
                    Spacer(modifier = Modifier.height(10.dp))

                    val baseSponsor = (300000.0 + (s.coachReputation * 15000.0)).toLong()
                    val offers = listOf(
                        Triple("Cervejaria \"Pilsen\"", Pair((baseSponsor * 0.9).toLong(), 38), 600000L),
                        Triple("Banco \"Econômico\"", Pair(baseSponsor, 38), 400000L),
                        Triple("Aero-Linhas \"Regional\"", Pair((baseSponsor * 0.8).toLong(), 38), 1000000L)
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        offers.forEach { (name, terms, bonus) ->
                            val weekly = terms.first
                            val weeks = terms.second
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text("R$ %,d/sem".format(weekly), color = AccentLime, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                            Text("•", color = Color.Gray, fontSize = 11.sp)
                                            Text("$weeks sem", color = AccentGold, fontSize = 11.sp)
                                        }
                                        Text("Bônus Assinatura: R$ %,d".format(bonus), color = Color.Gray, fontSize = 10.sp)
                                    }
                                    Button(
                                        onClick = { viewModel.signSponsorContract(name, weekly, weeks, bonus) },
                                        colors = ButtonDefaults.buttonColors(containerColor = TurfDeepGreen, contentColor = AccentLime),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text("ASSINAR", fontSize = 10.sp, fontWeight = FontWeight.Black)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sócio-Torcedores Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.People, contentDescription = null, tint = AccentLime, modifier = Modifier.size(20.dp))
                    Text("Programa Sócio-Torcedor", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AccentLime.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                        .border(1.dp, AccentLime.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                        .padding(12.dp)
                ) {
                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Sócios Ativos:", color = Color.Gray, fontSize = 13.sp)
                            Text("%,d membros".format(s.socioTorcedoresCount), color = AccentLime, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Receita Semanal:", color = Color.Gray, fontSize = 13.sp)
                            Text("R$ %,d".format(socioRevenue), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "O número de sócios aumenta com o desempenho do seu clube! Vitórias em partidas geram novos sócios rapidamente, enquanto empates e derrotas causam evasão.",
                            color = Color.LightGray,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                    }
                }
            }
        }

        // Finance card breakdown
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Demonstrativo Financeiro Semanal", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(modifier = Modifier.height(12.dp))

                // Total Arrecadado (Receitas) Summary Row
                val totalRevenue = expectedRevenue + socioRevenue + (estTicketRevenue / 2)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(TurfDeepGreen.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("TOTAL ARRECADADO (RECEITAS)", color = AccentLime, fontSize = 11.sp, fontWeight = FontWeight.Black)
                        Text("Soma de patrocínio, sócios e bilheteria média", color = Color.Gray, fontSize = 9.sp)
                    }
                    Text("R$ %,d".format(totalRevenue), color = AccentLime, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Detail of Revenues
                Column(modifier = Modifier.padding(horizontal = 8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("• Patrocínio Máster (+)", color = Color.Gray, fontSize = 12.sp)
                        Text("R$ %,d".format(expectedRevenue), color = Color.White, fontSize = 12.sp)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("• Sócios-Torcedores (+)", color = Color.Gray, fontSize = 12.sp)
                        Text("R$ %,d".format(socioRevenue), color = Color.White, fontSize = 12.sp)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("• Bilheteria Média Semanal (+)", color = Color.Gray, fontSize = 12.sp)
                        Text("R$ %,d".format(estTicketRevenue / 2), color = Color.White, fontSize = 12.sp)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("  └─ Bilheteria do Jogo em Casa", color = Color.Gray, fontSize = 11.sp)
                        Text("R$ %,d".format(estTicketRevenue), color = Color.Gray, fontSize = 11.sp)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Divider(color = Color.White.copy(alpha = 0.05f))
                Spacer(modifier = Modifier.height(12.dp))

                // Total Gasto (Despesas) Summary Row
                val loanCost = (s.loanAmount * 0.002).toLong()
                val installmentCost = if (s.installmentWeeksRemaining > 0) s.installmentWeeklyDeduction else 0L
                val totalExpense = totalWage + totalAcademyCost + overheadCost + loanCost + installmentCost
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Red.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("TOTAL GASTO (DESPESAS)", color = Color.Red, fontSize = 11.sp, fontWeight = FontWeight.Black)
                        Text("Soma de salários, base, overhead, parcelas e juros", color = Color.Gray, fontSize = 9.sp)
                    }
                    Text("R$ %,d".format(totalExpense), color = Color.Red, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Detail of Expenses
                Column(modifier = Modifier.padding(horizontal = 8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("• Despesa com Salários (-)", color = Color.Gray, fontSize = 12.sp)
                        Text("R$ %,d".format(totalWage), color = Color.White, fontSize = 12.sp)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("  └─ Limite de Folha da Divisão", color = Color.Gray, fontSize = 10.sp)
                        Text("R$ %,d".format(cap), color = Color.Gray, fontSize = 10.sp)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("• Despesa Categoria de Base (-)", color = Color.Gray, fontSize = 12.sp)
                        Text("R$ %,d".format(totalAcademyCost), color = Color.White, fontSize = 12.sp)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("• Custos Operacionais/Overhead (-)", color = Color.Gray, fontSize = 12.sp)
                        Text("R$ %,d".format(overheadCost), color = Color.White, fontSize = 12.sp)
                    }

                    if (s.installmentWeeksRemaining > 0) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("• Parcelas de Jogadores (${s.installmentWeeksRemaining} sem.) (-)", color = Color.Gray, fontSize = 12.sp)
                            Text("R$ %,d".format(installmentCost), color = Color.White, fontSize = 12.sp)
                        }
                    }

                    if (s.loanAmount > 0) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("• Juros de Empréstimo (-)", color = Color.Gray, fontSize = 12.sp)
                            Text("R$ %,d".format(loanCost), color = Color.White, fontSize = 12.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Divider(color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.1f))
                Spacer(modifier = Modifier.height(12.dp))

                // Estimate based on 1 home game every 2 weeks
                val weeklyResult = totalRevenue - totalExpense
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("RESULTADO SEMANAL MÉDIO EST.", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(
                        text = "R$ %,d".format(weeklyResult),
                        color = if (weeklyResult >= 0) AccentLime else Color.Red,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }

        // Stadium card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Infraestrutura & Estádio", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(modifier = Modifier.height(12.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Capacidade Atual:", color = Color.Gray, fontSize = 13.sp)
                    Text("%,d assentos".format(s.stadiumCapacity), color = MaterialTheme.colorScheme.onBackground, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Preço do Ingresso:", color = Color.Gray, fontSize = 13.sp)
                    Text("R$ %.2f".format(s.ticketPrice), color = MaterialTheme.colorScheme.onBackground, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(12.dp))
                
                // Adjust ticket price controls
                Text("Ajustar preço de ingresso:", color = Color.Gray, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IconButton(
                        onClick = { viewModel.adjustTicketPrice(s.ticketPrice - 0.50) },
                        modifier = Modifier
                            .size(36.dp)
                            .background(Color.Gray.copy(alpha = 0.15f), RoundedCornerShape(18.dp))
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Diminuir R$ 0.50", tint = Color.White, modifier = Modifier.size(18.dp))
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .background(CardSurfaceDark, RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "R$ %.2f".format(s.ticketPrice),
                            color = AccentLime,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    IconButton(
                        onClick = { viewModel.adjustTicketPrice(s.ticketPrice + 0.50) },
                        modifier = Modifier
                            .size(36.dp)
                            .background(Color.Gray.copy(alpha = 0.15f), RoundedCornerShape(18.dp))
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Aumentar R$ 0.50", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { viewModel.expandStadium(1000) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = TurfDeepGreen, contentColor = Color.White)
                    ) {
                        Text("+1,000 assentos (R$ 250k)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { viewModel.expandStadium(5000) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = TurfDeepGreen, contentColor = Color.White)
                    ) {
                        Text("+5,000 assentos (R$ 1.25M)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Loans Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Empréstimos Bancários", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Text("Caso as finanças fiquem no vermelho, faça um empréstimo. Taxa semanal de 0.2%", color = Color.Gray, fontSize = 11.sp)
                Spacer(modifier = Modifier.height(12.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Dívida Atual:", color = Color.Gray, fontSize = 13.sp)
                    Text("R$ %,d".format(s.loanAmount), color = if (s.loanAmount > 0) Color.Red else Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { viewModel.takeBankLoan(500000) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = TurfDeepGreen, contentColor = AccentLime)
                    ) {
                        Text("Pegar R$ 500k", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { viewModel.repayBankLoan(500000) },
                        enabled = s.loanAmount > 0,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = TurfDeepGreen, contentColor = AccentGold)
                    ) {
                        Text("Pagar R$ 500k", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun StandingsTab(viewModel: GameViewModel) {
    val allTeams by viewModel.allTeams.collectAsStateWithLifecycle()
    val allPlayers by viewModel.allPlayers.collectAsStateWithLifecycle()
    val allFixtures by viewModel.allFixtures.collectAsStateWithLifecycle()
    val selectedCountry by viewModel.selectedCountry.collectAsStateWithLifecycle()

    var selectedLeague by remember { mutableStateOf("SERIE_A") }
    var selectedSubTab by remember { mutableStateOf("grupos") }
    var selectedGroupLetter by remember { mutableStateOf("A") }

    Column(modifier = Modifier.fillMaxSize()) {
        Text("TABELAS DE CLASSIFICAÇÃO", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(modifier = Modifier.height(12.dp))

        val hierarchy = remember(selectedCountry) { LeagueHierarchyLoader.getHierarchyForCountry(selectedCountry) }
        val labels = remember(hierarchy, selectedCountry) {
            val list = mutableListOf<Pair<String, String>>()
            if (selectedCountry != "Brasil") {
                list.add(Pair("ESTADUAL", hierarchy.cupName))
            }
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

        val isContinentalWithGroups = selectedLeague in listOf("CONTINENTAL_T1", "CONTINENTAL_T2")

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
            selectedLeague in listOf("COPA", "CONTINENTAL_T3", "WORLD_CUP")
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
            val groupTeamIds = groupFixtures.flatMap { listOf(it.homeTeamId, it.awayTeamId) }.distinct()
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
                            selectedLeague == "ESTADUAL" -> {
                                when (weekNum) {
                                    2 -> "1ª Fase"
                                    5 -> "Oitavas de Final"
                                    8 -> "Quartas de Final"
                                    11 -> "Semifinais"
                                    14 -> "🏆 GRANDE FINAL"
                                    else -> "Fase Eliminatória (Semana $weekNum)"
                                }
                            }
                            selectedLeague == "WORLD" || selectedLeague == "WORLD_CUP" -> {
                                when (weekNum) {
                                    36 -> "Quartas de Final"
                                    37 -> "Semifinais"
                                    38 -> "🏆 GRANDE FINAL DO MUNDIAL"
                                    else -> "Mundial de Clubes"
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
                                    val isFinal = weekNum == 36 || (selectedLeague == "COPA" && weekNum == 35) || (selectedLeague == "ESTADUAL" && weekNum == 14) || (selectedLeague == "WORLD" && weekNum == 38)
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
                if (selectedLeague == "SERIE_C_PH2_A" || selectedLeague == "SERIE_C_PH2_B") {
                    val teamIds = allFixtures.filter { it.competitionType == selectedLeague }.flatMap { listOf(it.homeTeamId, it.awayTeamId) }.distinct()
                    teamIds.contains(it.id)
                } else if (selectedLeague == "ESTADUAL") {
                    it.country == selectedCountry && (it.state == "MG" || it.division == 1)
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
                    Divider(color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.05f))
                }
            }
        }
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

@Composable
fun CoachTab(viewModel: GameViewModel) {
    val saveState by viewModel.gameSave.collectAsStateWithLifecycle()
    val offers by viewModel.coachOffers.collectAsStateWithLifecycle()
    val allPlayers by viewModel.allPlayers.collectAsStateWithLifecycle()
    val allFixtures by viewModel.allFixtures.collectAsStateWithLifecycle()
    val allTeams by viewModel.allTeams.collectAsStateWithLifecycle()

    var showJsonImportDialog by remember { mutableStateOf(false) }
    var showEditorDialog by remember { mutableStateOf(false) }

    if (showEditorDialog) {
        Dialog(
            onDismissRequest = { showEditorDialog = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(modifier = Modifier.fillMaxSize()) {
                TeamAndPlayerEditorScreen(
                    viewModel = viewModel,
                    onBack = { showEditorDialog = false }
                )
            }
        }
    }

    val s = saveState
    if (s == null) return

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Data Base Tools Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, tint = AccentLime)
                    Text("Editor Técnico", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Edite nomes de times, escudos, cidades, salários, posições e atributos dos jogadores em tempo real.",
                    color = Color.Gray,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { showEditorDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E88E5), contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("ABRIR EDITOR TÉCNICO", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Perfil do Treinador", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(modifier = Modifier.height(12.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Nome:", color = Color.Gray, fontSize = 13.sp)
                    Text(s.coachName, color = MaterialTheme.colorScheme.onBackground, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Reputação:", color = Color.Gray, fontSize = 13.sp)
                    Text("${s.coachReputation}/100", color = AccentGold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Career Progress Dashboard Card
        val pTeamId = s.playerTeamId
        val playerFixtures = allFixtures.filter { it.isPlayed && (it.homeTeamId == pTeamId || it.awayTeamId == pTeamId) }
        
        var seasonWins = 0
        var seasonDraws = 0
        var seasonLosses = 0
        var seasonGS = 0
        var seasonGC = 0
        
        for (f in playerFixtures) {
            val isHome = f.homeTeamId == pTeamId
            val myScore = if (isHome) f.homeScore ?: 0 else f.awayScore ?: 0
            val oppScore = if (isHome) f.awayScore ?: 0 else f.homeScore ?: 0
            
            seasonGS += myScore
            seasonGC += oppScore
            
            when {
                myScore > oppScore -> seasonWins++
                myScore < oppScore -> seasonLosses++
                else -> seasonDraws++
            }
        }
        
        val wins = s.careerWins + seasonWins
        val draws = s.careerDraws + seasonDraws
        val losses = s.careerLosses + seasonLosses
        val totalMatches = s.careerMatches + playerFixtures.size
        val goalsScored = s.careerGoalsScored + seasonGS
        val goalsConceded = s.careerGoalsConceded + seasonGC
        val winRate = if (totalMatches > 0) (wins.toDouble() / totalMatches * 100).toInt() else 0

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Desempenho da Carreira", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(modifier = Modifier.height(12.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Total de Jogos:", color = Color.Gray, fontSize = 13.sp)
                    Text("$totalMatches", color = MaterialTheme.colorScheme.onBackground, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Vitórias:", color = Color.Gray, fontSize = 13.sp)
                    Text("$wins", color = Color(0xFF81C784), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Empates:", color = Color.Gray, fontSize = 13.sp)
                    Text("$draws", color = Color(0xFFFFD54F), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Derrotas:", color = Color.Gray, fontSize = 13.sp)
                    Text("$losses", color = Color(0xFFE57373), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Aproveitamento:", color = Color.Gray, fontSize = 13.sp)
                    Text("$winRate%", color = AccentGold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Gols Marcados / Sofridos:", color = Color.Gray, fontSize = 13.sp)
                    Text("$goalsScored / $goalsConceded (SG: ${goalsScored - goalsConceded})", color = MaterialTheme.colorScheme.onBackground, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Propostas de Trabalho (Job Offers)
        Text("PROPOSTAS DE TRABALHO RECEBIDAS", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        if (offers.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CardSurfaceDark)
            ) {
                Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "Nenhuma proposta no momento. Vença mais partidas para atrair o interesse de outros clubes!",
                        color = Color.Gray,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            offers.forEach { offer ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(offer.teamName, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("R$ %,d/sem".format(offer.weeklySalary), color = AccentLime, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(offer.description, color = Color.Gray, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { viewModel.acceptCoachOffer(offer) },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = TurfDeepGreen),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("ACEITAR PROPOSTA E ASSUMIR CLUBE", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Top Scorers Section
        Text("ARTILHARIA DA TEMPORADA", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        val topScorers = remember(allPlayers) {
            allPlayers.filter { it.careerGoals > 0 }.sortedByDescending { it.careerGoals }.take(5)
        }

        if (topScorers.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CardSurfaceDark)
            ) {
                Box(modifier = Modifier.padding(16.dp), contentAlignment = Alignment.Center) {
                    Text("Nenhum gol marcado na temporada ainda.", color = Color.Gray, fontSize = 12.sp)
                }
            }
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CardSurfaceDark)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    topScorers.forEachIndexed { index, player ->
                        val team = allTeams.find { it.id == player.teamId }
                        val teamName = team?.name ?: "Sem Clube"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${index+1}. ${player.name} (${player.position}) - $teamName",
                                color = MaterialTheme.colorScheme.onBackground,
                                fontSize = 13.sp
                            )
                            Text(
                                "${player.careerGoals} Gols",
                                color = AccentGold,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }

        // Opções da Carreira Section
        Spacer(modifier = Modifier.height(8.dp))
        Text("GERENCIAR CARREIRA", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                var showRestartConfirm by remember { mutableStateOf(false) }
                var showExitConfirm by remember { mutableStateOf(false) }

                Button(
                    onClick = { showRestartConfirm = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD81B60), contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("RECOMEÇAR TEMPORADA ATUAL", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = { showExitConfirm = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    border = BorderStroke(1.5.dp, Color.White),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("SALVAR E SAIR DA CARREIRA", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }

                if (showRestartConfirm) {
                    AlertDialog(
                        onDismissRequest = { showRestartConfirm = false },
                        title = { Text("Recomeçar temporada?", fontWeight = FontWeight.Bold) },
                        text = { Text("Isso reiniciará as semanas para a Semana 1, gerará novas tabelas de jogos e restaurará a energia de todos os atletas, mas mantendo seu clube, finanças e técnico. Deseja prosseguir?") },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    viewModel.restartCurrentSeason()
                                    showRestartConfirm = false
                                }
                            ) {
                                Text("RECOMEÇAR", color = Color(0xFFD81B60), fontWeight = FontWeight.Bold)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showRestartConfirm = false }) {
                                Text("CANCELAR", color = Color.Gray)
                            }
                        }
                    )
                }

                if (showExitConfirm) {
                    AlertDialog(
                        onDismissRequest = { showExitConfirm = false },
                        title = { Text("Salvar e sair?", fontWeight = FontWeight.Bold) },
                        text = { Text("Seu progresso atual foi salvo no banco de dados. Deseja sair desta carreira e retornar ao menu principal?") },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    viewModel.exitToSavesMenu()
                                    showExitConfirm = false
                                }
                            ) {
                                Text("SIM, SAIR", color = AccentLime, fontWeight = FontWeight.Bold)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showExitConfirm = false }) {
                                Text("CONTINUAR JOGANDO", color = Color.Gray)
                            }
                        }
                    )
                }
            }
        }

        // --- SISTEMA DE SALVAMENTO E INTEGRIDADE ---
        Spacer(modifier = Modifier.height(8.dp))
        Text("SISTEMA DE SALVAMENTO E INTEGRIDADE", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Save Manual Button
                Button(
                    onClick = { viewModel.saveGame(manual = true) },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = TurfDeepGreen),
                    modifier = Modifier.fillMaxWidth().testTag("save_manual_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("SALVAR JOGO MANUALMENTE", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }

                Spacer(modifier = Modifier.height(16.dp))
                Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(16.dp))

                // Autosave Toggle
                val autoSaveEnabled by viewModel.autoSaveEnabled.collectAsStateWithLifecycle()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Salvamento Automático",
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "Salva após cada rodada e negociações concluídas.",
                            color = Color.Gray,
                            fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = autoSaveEnabled,
                        onCheckedChange = { viewModel.setAutoSaveEnabled(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = TurfDeepGreen,
                            checkedTrackColor = AccentLime,
                            uncheckedThumbColor = Color.Gray,
                            uncheckedTrackColor = Color.DarkGray
                        ),
                        modifier = Modifier.testTag("autosave_toggle_switch")
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(16.dp))

                // Infinite Stamina Toggle
                val infiniteStaminaEnabled by viewModel.infiniteStaminaEnabled.collectAsStateWithLifecycle()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Atletas não Cansam (Estamina Infinita)",
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "Mantém a energia de todos os atletas do seu elenco em 100%.",
                            color = Color.Gray,
                            fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = infiniteStaminaEnabled,
                        onCheckedChange = { viewModel.setInfiniteStaminaEnabled(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = TurfDeepGreen,
                            checkedTrackColor = AccentLime,
                            uncheckedThumbColor = Color.Gray,
                            uncheckedTrackColor = Color.DarkGray
                        ),
                        modifier = Modifier.testTag("infinite_stamina_toggle_switch")
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(16.dp))

                // Escalação Automática Toggle
                val autoLineupEnabled by viewModel.autoLineupEnabled.collectAsStateWithLifecycle()
                val gameSaveState by viewModel.gameSave.collectAsStateWithLifecycle()
                val playerTeamId = gameSaveState?.playerTeamId ?: 0L

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Escalação Automática",
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "Escala automaticamente os melhores e mais descansados atletas de acordo com a tática escolhida.",
                            color = Color.Gray,
                            fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = autoLineupEnabled,
                        onCheckedChange = { viewModel.setAutoLineupEnabled(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = TurfDeepGreen,
                            checkedTrackColor = AccentLime,
                            uncheckedThumbColor = Color.Gray,
                            uncheckedTrackColor = Color.DarkGray
                        ),
                        modifier = Modifier.testTag("autolineup_toggle_switch")
                    )
                }

                if (playerTeamId != 0L) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = { viewModel.autoLineup(playerTeamId, showToast = true) },
                        colors = ButtonDefaults.buttonColors(containerColor = TurfDeepGreen, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().testTag("trigger_autolineup_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.SportsSoccer, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("ESCALAR AGORA AUTOMATICAMENTE", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(16.dp))

                // Simular Temporada Panel
                val isSimulatingSeason by viewModel.isSimulatingSeason.collectAsStateWithLifecycle()
                val simWeek by viewModel.simulationCurrentWeek.collectAsStateWithLifecycle()
                val simCompName by viewModel.simulationCompetitionName.collectAsStateWithLifecycle()
                val simMatchInfo by viewModel.simulationMatchInfo.collectAsStateWithLifecycle()
                val simLogs by viewModel.simulationLogs.collectAsStateWithLifecycle()

                Text(
                    text = "Simular Temporada Completa",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Simula as rodadas do calendário de forma acelerada até o final da temporada.",
                    color = Color.Gray,
                    fontSize = 11.sp
                )
                Spacer(modifier = Modifier.height(12.dp))

                if (isSimulatingSeason) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, AccentLime.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Simulando Semana $simWeek de 45...",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = AccentLime
                                )
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = AccentLime,
                                    strokeWidth = 2.dp
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Campeonato: $simCompName",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Resultado: $simMatchInfo",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (simLogs.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Histórico Recente:",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = Color.Gray
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Column {
                                    simLogs.take(5).forEach { log ->
                                        Text(
                                            text = log,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { viewModel.stopSeasonSimulation() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Red, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().testTag("stop_season_simulation_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("PARAR SIMULAÇÃO", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                } else {
                    Button(
                        onClick = { viewModel.startSeasonSimulation() },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = TurfDeepGreen),
                        modifier = Modifier.fillMaxWidth().testTag("start_season_simulation_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.FastForward, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("SIMULAR TEMPORADA", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(16.dp))

                // Database Validation Panel
                val validationResult by viewModel.validationResult.collectAsStateWithLifecycle()
                Text(
                    text = "Validação de Integridade de Dados",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Verifica se há times sem estádio, elencos incompletos ou atletas órfãos.",
                    color = Color.Gray,
                    fontSize = 11.sp
                )
                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = { viewModel.validateDatabase() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8E24AA), contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().testTag("validate_database_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("VERIFICAR INTEGRIDADE", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }

                validationResult?.let { result ->
                    Spacer(modifier = Modifier.height(16.dp))
                    Surface(
                        color = if (result.isValid()) Color(0xFF1B5E20).copy(alpha = 0.2f) else Color(0xFFB71C1C).copy(alpha = 0.15f),
                        border = BorderStroke(1.dp, if (result.isValid()) Color(0xFF4CAF50) else Color(0xFFF44336)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (result.isValid()) Icons.Default.CheckCircle else Icons.Default.Error,
                                    contentDescription = null,
                                    tint = if (result.isValid()) Color(0xFF4CAF50) else Color(0xFFF44336),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (result.isValid()) "Banco de dados íntegro e verificado!" else "Inconsistências Encontradas!",
                                    color = if (result.isValid()) Color(0xFF81C784) else Color(0xFFE57373),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            
                            if (!result.isValid()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Erros que serão reparados automaticamente pelo corretor dinâmico:", color = Color.Gray, fontSize = 11.sp)
                                
                                if (result.teamsWithoutCompleteRoster.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text("• Times sem elenco completo (mínimo 11 atletas):", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    Text(result.teamsWithoutCompleteRoster.joinToString(", "), color = Color.LightGray, fontSize = 10.sp)
                                }
                                if (result.teamsWithoutStadium.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text("• Times sem estádio definido:", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    Text(result.teamsWithoutStadium.joinToString(", "), color = Color.LightGray, fontSize = 10.sp)
                                }
                                if (result.teamsWithoutCityOrCountry.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text("• Times sem cidade ou país definido:", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    Text(result.teamsWithoutCityOrCountry.joinToString(", "), color = Color.LightGray, fontSize = 10.sp)
                                }
                                if (result.playersWithoutForce.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text("• Atletas sem força individual definida:", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    Text(result.playersWithoutForce.joinToString(", "), color = Color.LightGray, fontSize = 10.sp)
                                }
                                if (result.playersWithoutTeam.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text("• Atletas órfãos (sem clube):", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    Text(result.playersWithoutTeam.joinToString(", "), color = Color.LightGray, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Importação Externa de Jogadores (JSON)",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Importe plantéis customizados ou listas de jogadores via arquivo .JSON ou texto.",
                    color = Color.Gray,
                    fontSize = 11.sp
                )
                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = { showJsonImportDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = TurfDeepGreen, contentColor = AccentLime),
                    modifier = Modifier.fillMaxWidth().testTag("open_json_import_dialog_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("IMPORTAR JOGADORES (JSON)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }

        if (showJsonImportDialog) {
            JsonImportDialog(
                viewModel = viewModel,
                onDismiss = { showJsonImportDialog = false }
            )
        }
    }
}

@Composable
fun HistoryTab(viewModel: GameViewModel) {
    val historicalRecords by viewModel.historicalRecords.collectAsStateWithLifecycle()
    val clubLegends by viewModel.clubLegends.collectAsStateWithLifecycle()
    val playerTeam by viewModel.playerTeam.collectAsStateWithLifecycle()
    val selectedCountry by viewModel.selectedCountry.collectAsStateWithLifecycle()

    var selectedSubTab by remember { mutableStateOf(0) } // 0 = Troféus, 1 = Histórico, 2 = Hall da Fama

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "GALERIA DE HONRA E CONQUISTAS",
            color = Color.White,
            fontWeight = FontWeight.Black,
            fontSize = 16.sp,
            letterSpacing = 0.5.sp
        )
        Spacer(modifier = Modifier.height(14.dp))

        // Sub Tabs Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CardSurfaceDark, RoundedCornerShape(10.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val subTabs = listOf(
                Pair(0, "Troféus"),
                Pair(1, "Histórico da Liga"),
                Pair(2, "Hall da Fama")
            )
            subTabs.forEach { (index, label) ->
                val isActive = selectedSubTab == index
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isActive) TurfDeepGreen else Color.Transparent)
                        .clickable { selectedSubTab = index }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (isActive) Color.White else Color.Gray,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        when (selectedSubTab) {
            0 -> {
                // Trophy Room - Dynamic based on country
                val teamName = playerTeam?.name ?: ""

                val titleCont1 = DefaultData.getCompetitionName("CONTINENTAL_T1", selectedCountry)
                val titleCont2 = DefaultData.getCompetitionName("CONTINENTAL_T2", selectedCountry)
                val titleCopa = DefaultData.getCompetitionName("COPA", selectedCountry)
                val titleEstadual = DefaultData.getCompetitionName("ESTADUAL", selectedCountry)
                val titleMundial = DefaultData.getCompetitionName("WORLD_CUP", selectedCountry)
                val titleSerieA = DefaultData.getCompetitionName("SERIE_A", selectedCountry)
                val titleSerieB = DefaultData.getCompetitionName("SERIE_B", selectedCountry)
                val titleSerieC = DefaultData.getCompetitionName("SERIE_C", selectedCountry)
                val titleSerieD = DefaultData.getCompetitionName("SERIE_D", selectedCountry)

                val cont1Titles = historicalRecords.count { it.championTeamName == teamName && (it.competitionName == titleCont1 || it.competitionName.contains("Libertadores") || it.competitionName.contains("Champions") || it.competitionName.contains("CONCACAF") || it.competitionName.contains("CAF") || it.competitionName.contains("AFC")) }
                val cont2Titles = historicalRecords.count { it.championTeamName == teamName && (it.competitionName == titleCont2 || it.competitionName.contains("Sudamericana") || it.competitionName.contains("Europa") || it.competitionName.contains("Conference")) }
                val copaTitles = historicalRecords.count { it.championTeamName == teamName && (it.competitionName == titleCopa || it.competitionName.contains("Copa") || it.competitionName.contains("Cup") || it.competitionName.contains("Taça")) }
                val estadualTitles = historicalRecords.count { it.championTeamName == teamName && (it.competitionName == titleEstadual || it.competitionName.contains("Estadual") || it.competitionName.contains("Carabao") || it.competitionName.contains("Local")) }
                val mundialTitles = historicalRecords.count { it.championTeamName == teamName && (it.competitionName == titleMundial || it.competitionName.contains("Mundial") || it.competitionName.contains("World")) }
                val serieATitles = historicalRecords.count { it.championTeamName == teamName && (it.competitionName == titleSerieA || it.competitionName.contains("Série A") || it.competitionName.contains("1ª") || it.competitionName.contains("Premier") || it.competitionName.contains("La Liga") || it.competitionName.contains("Liga")) }
                val serieBTitles = historicalRecords.count { it.championTeamName == teamName && (it.competitionName == titleSerieB || it.competitionName.contains("Série B") || it.competitionName.contains("2ª") || it.competitionName.contains("Championship")) }
                val serieCTitles = historicalRecords.count { it.championTeamName == teamName && (it.competitionName == titleSerieC || it.competitionName.contains("Série C") || it.competitionName.contains("3ª") || it.competitionName.contains("League One")) }
                val serieDTitles = historicalRecords.count { it.championTeamName == teamName && (it.competitionName == titleSerieD || it.competitionName.contains("Série D") || it.competitionName.contains("4ª") || it.competitionName.contains("League Two")) }

                val totalTitles = cont1Titles + cont2Titles + copaTitles + estadualTitles + mundialTitles + serieATitles + serieBTitles + serieCTitles + serieDTitles

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Surface(
                            color = CardSurfaceDark,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    Icons.Default.EmojiEvents,
                                    contentDescription = null,
                                    tint = AccentGold,
                                    modifier = Modifier.size(52.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "SALA DE TROFÉUS DO ${teamName.uppercase()}",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Conquiste ligas e copas para se tornar uma lenda no futebol.",
                                    color = Color.LightGray,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceAround
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(text = "$totalTitles", color = AccentGold, fontWeight = FontWeight.Black, fontSize = 24.sp)
                                        Text(text = "TÍTULOS", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        val runCount = historicalRecords.count { it.runnerUpTeamName == teamName }
                                        Text(text = "$runCount", color = NeonCyanAccent, fontWeight = FontWeight.Black, fontSize = 24.sp)
                                        Text(text = "VICE-CAMPEONATOS", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "SUAS CONQUISTAS COLECIONADAS",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                        )
                    }

                    val trophies = listOf(
                        Triple(titleCont1, "A Glória Eterna! O torneio continental mais prestigiado.", cont1Titles),
                        Triple(titleCont2, "A grande conquista continental secundária.", cont2Titles),
                        Triple(titleCopa, "O torneio nacional eliminatório e mais democrático do país.", copaTitles),
                        Triple(titleEstadual, "O torneio regional/secundário de orgulho local.", estadualTitles),
                        Triple(titleMundial, "O topo absoluto do futebol mundial.", mundialTitles),
                        Triple(titleSerieA, "O ápice do futebol nacional. O campeonato de maior prestígio da divisão principal.", serieATitles),
                        Triple(titleSerieB, "A competitiva divisão de acesso para a elite.", serieBTitles),
                        Triple(titleSerieC, "Uma divisão desafiadora e cheia de rivalidades.", serieCTitles),
                        Triple(titleSerieD, "A base da escalada nacional rumo à glória.", serieDTitles)
                    )

                    items(trophies) { (title, desc, count) ->
                        val hasTrophy = count > 0
                        Surface(
                            color = if (hasTrophy) CardSurfaceDark else CardSurfaceDark.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (hasTrophy) AccentGold.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.05f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .background(
                                            if (hasTrophy) AccentGold.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.05f),
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.EmojiEvents,
                                        contentDescription = null,
                                        tint = if (hasTrophy) AccentGold else Color.Gray.copy(alpha = 0.6f),
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = title,
                                            color = if (hasTrophy) Color.White else Color.Gray,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                        if (hasTrophy) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                color = AccentGold.copy(alpha = 0.2f),
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text(
                                                    text = "x$count",
                                                    color = AccentGold,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = desc,
                                        color = if (hasTrophy) Color.LightGray else Color.Gray.copy(alpha = 0.8f),
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                // League History List
                if (historicalRecords.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Default.History,
                                contentDescription = null,
                                tint = Color.Gray.copy(alpha = 0.5f),
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Nenhum histórico registrado ainda",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "O histórico oficial das ligas começará a ser arquivado no final desta temporada (na semana 45).",
                                color = Color.Gray,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(historicalRecords) { record ->
                            Surface(
                                color = CardSurfaceDark,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = record.competitionName.uppercase(),
                                            color = AccentLime,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                        Text(
                                            text = "Temporada ${record.season}",
                                            color = Color.Gray,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        // Champion Column
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("CAMPEÃO", color = Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    Icons.Default.Star,
                                                    contentDescription = null,
                                                    tint = AccentGold,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = record.championTeamName,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        // Runner up Column
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("VICE-CAMPEÃO", color = Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = record.runnerUpTeamName,
                                                color = Color.LightGray,
                                                fontWeight = FontWeight.Medium,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Divider(
                                        color = Color.White.copy(alpha = 0.05f),
                                        thickness = 1.dp,
                                        modifier = Modifier.padding(vertical = 10.dp)
                                    )

                                    // Top Scorer details
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.SportsSoccer,
                                            contentDescription = null,
                                            tint = NeonGreenAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Column {
                                            Text(
                                                text = "ARTILHEIRO: ${record.topScorerName}",
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                            Text(
                                                text = "${record.topScorerTeam} • ${record.topScorerGoals} gols",
                                                color = Color.Gray,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                // Hall of Fame / Club Legends
                if (clubLegends.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Default.Groups,
                                contentDescription = null,
                                tint = Color.Gray.copy(alpha = 0.5f),
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Nenhuma lenda eternizada",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Quando jogadores fiéis ao seu clube completarem 42 anos e se aposentarem, seu legado e conquistas serão guardados para sempre aqui.",
                                color = Color.Gray,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(clubLegends) { legend ->
                            Surface(
                                color = CardSurfaceDark,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, AccentGold.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .background(AccentGold.copy(alpha = 0.12f), CircleShape)
                                            .border(1.dp, AccentGold.copy(alpha = 0.4f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = legend.position,
                                            color = AccentGold,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 12.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = legend.playerName,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Partidas: ${legend.apps}",
                                                color = Color.LightGray,
                                                fontSize = 11.sp
                                            )
                                            Text(
                                                text = "Gols: ${legend.goals}",
                                                color = AccentLime,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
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
    }
}

@Composable
fun ModsTab(viewModel: GameViewModel) {
    var jsonText by remember { mutableStateOf("") }
    var banText by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf(0) } // 0 = JSON, 1 = .BAN
    val context = LocalContext.current

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            try {
                val contentResolver = context.contentResolver
                contentResolver.openInputStream(it)?.use { stream ->
                    val content = stream.bufferedReader().readText()
                    viewModel.importBanData(
                        content,
                        onSuccess = { msg ->
                            statusText = msg
                            isError = false
                        },
                        onError = { err ->
                            statusText = err
                            isError = true
                        }
                    )
                }
            } catch (e: Exception) {
                statusText = "Erro ao carregar arquivo: ${e.message}"
                isError = true
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("PATCHS & COMUNIDADE BRASILEIRA", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        
        // Custom Styled Pill Tab Navigation
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(CardSurfaceDark)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (selectedTab == 0) AccentLime else Color.Transparent)
                    .clickable { selectedTab = 0; statusText = "" }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "PATCH EM JSON", 
                    color = if (selectedTab == 0) TurfDeepGreen else Color.White, 
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (selectedTab == 1) AccentLime else Color.Transparent)
                    .clickable { selectedTab = 1; statusText = "" }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "IMPORTAR TIME .BAN", 
                    color = if (selectedTab == 1) TurfDeepGreen else Color.White, 
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }

        if (selectedTab == 0) {
            Text(
                "Cole abaixo o JSON do patch para importar escudos, elencos reais, atributos personalizados e nomes de clubes.",
                color = Color.Gray,
                fontSize = 12.sp
            )

            OutlinedTextField(
                value = jsonText,
                onValueChange = { jsonText = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .testTag("patch_text_field"),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedTextColor = Color.White,
                    focusedTextColor = Color.White,
                    focusedBorderColor = AccentLime,
                    unfocusedBorderColor = Color.Gray
                ),
                placeholder = { Text("Cole o JSON do mod aqui...", color = Color.Gray) }
            )

            Button(
                onClick = {
                    if (jsonText.isNotEmpty()) {
                        viewModel.importCustomData(
                            jsonText,
                            onSuccess = {
                                statusText = "Patch importado com sucesso! Iniciando calendário..."
                                isError = false
                            },
                            onError = {
                                statusText = "Erro na importação: $it"
                                isError = true
                            }
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = TurfDeepGreen)
            ) {
                Text("IMPORTAR DADOS", fontWeight = FontWeight.Bold)
            }

            // Loader patch de exemplo
            Button(
                onClick = {
                    val sampleJson = """
                    {
                      "teams": [
                        {
                          "name": "Atlético Mineiro Real",
                          "city": "Belo Horizonte",
                          "state": "MG",
                          "division": 1,
                          "rating": 88,
                          "stadium": "Arena MRV",
                          "logoUrl": "https://upload.wikimedia.org/wikipedia/commons/2/2f/Clube_Atl%C3%A9tico_Mineiro_logo.svg",
                          "players": [
                            { "name": "Hulk Paraíba", "age": 37, "position": "ATA", "force": 89, "salary": 180000 },
                            { "name": "Paulisto", "age": 23, "position": "ATA", "force": 82, "salary": 90000 },
                            { "name": "Guilherme Arana", "age": 27, "position": "LAT", "force": 84, "salary": 110000 }
                          ]
                        },
                        {
                          "name": "Cruzeiro Cabuloso",
                          "city": "Belo Horizonte",
                          "state": "MG",
                          "division": 1,
                          "rating": 84,
                          "stadium": "Mineirão",
                          "players": [
                            { "name": "Matheus Pereira", "age": 28, "position": "MEI", "force": 85, "salary": 120000 }
                          ]
                        }
                      ]
                    }
                    """.trimIndent()
                    jsonText = sampleJson
                },
                colors = ButtonDefaults.buttonColors(containerColor = TurfDeepGreen, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("CARREGAR EXEMPLO DE PATCH REAL (MG)", fontWeight = FontWeight.Bold)
            }
        } else {
            Text(
                "Importe arquivos .BAN oficiais do Brasfoot/Elifoot! Selecione um arquivo .ban de seu celular ou cole o texto do elenco abaixo.",
                color = Color.Gray,
                fontSize = 12.sp
            )

            Button(
                onClick = {
                    filePickerLauncher.launch("*/*")
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = TurfDeepGreen)
            ) {
                Icon(Icons.Filled.Share, contentDescription = "Upload", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("SELECIONAR ARQUIVO .BAN", fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text("OU COLE O TEXTO DO ARQUIVO .BAN ABAIXO:", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)

            OutlinedTextField(
                value = banText,
                onValueChange = { banText = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .testTag("ban_text_field"),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedTextColor = Color.White,
                    focusedTextColor = Color.White,
                    focusedBorderColor = AccentLime,
                    unfocusedBorderColor = Color.Gray
                ),
                placeholder = { 
                    Text(
                        "Formato do arquivo:\nFlamengo\nTite\nMaracanã\n78838\n*****\nG, Rossi, 29, 81\nZ, Fabrício Bruno, 28, 80\nA, Gabigol, 27, 82\n...", 
                        color = Color.Gray
                    ) 
                }
            )

            Button(
                onClick = {
                    if (banText.isNotEmpty()) {
                        viewModel.importBanData(
                            banText,
                            onSuccess = { msg ->
                                statusText = msg
                                isError = false
                            },
                            onError = { err ->
                                statusText = err
                                isError = true
                            }
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = TurfDeepGreen, contentColor = Color.White)
            ) {
                Text("IMPORTAR TEXTO .BAN", fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = {
                    val sampleBan = """
                    Flamengo
                    Tite
                    Maracanã
                    78838
                    *****
                    G, Rossi, 29, 81
                    Z, Fabrício Bruno, 28, 80
                    Z, Léo Pereira, 28, 79
                    L, Varela, 31, 75
                    L, Ayrton Lucas, 26, 78
                    V, Pulgar, 30, 78
                    V, De La Cruz, 26, 82
                    M, Gerson, 27, 81
                    M, Arrascaeta, 29, 84
                    A, Everton Cebolinha, 28, 80
                    A, Pedro, 26, 83
                    A, Gabigol, 27, 82
                    """.trimIndent()
                    banText = sampleBan
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color.Gray),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("CARREGAR EXEMPLO BRASFOOT .BAN (FLAMENGO)", fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
        }

        if (statusText.isNotEmpty()) {
            Text(
                text = statusText,
                color = if (isError) Color.Red else AccentLime,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun LiveMatchScreen(viewModel: GameViewModel) {
    val minute by viewModel.matchMinute.collectAsStateWithLifecycle()
    val homeScore by viewModel.matchHomeScore.collectAsStateWithLifecycle()
    val awayScore by viewModel.matchAwayScore.collectAsStateWithLifecycle()
    val events by viewModel.matchEvents.collectAsStateWithLifecycle()
    val matchState by viewModel.matchState.collectAsStateWithLifecycle()
    val saveState by viewModel.gameSave.collectAsStateWithLifecycle()
    val selectedCountry by viewModel.selectedCountry.collectAsStateWithLifecycle()

    val liveHomeFormation by viewModel.liveHomeFormation.collectAsStateWithLifecycle()
    val liveHomeStyle by viewModel.liveHomeStyle.collectAsStateWithLifecycle()
    val liveMatchSpeed by viewModel.liveMatchSpeed.collectAsStateWithLifecycle()
    val liveTacticalFeedback by viewModel.liveTacticalFeedback.collectAsStateWithLifecycle()

    var showTacticalDialog by remember { mutableStateOf(false) }

    val hTeam = viewModel.liveMatchHomeTeam
    val aTeam = viewModel.liveMatchAwayTeam

    Box(modifier = Modifier.fillMaxSize().background(TurfPitchDark)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
        // Ticking Scoreboard
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = TurfDeepGreen),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "PARTIDA EM ANDAMENTO",
                    color = AccentGold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Home Team
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        TeamBadge(
                            teamName = hTeam?.name ?: "Home",
                            logoUrl = hTeam?.logoUrl,
                            size = 48.dp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = hTeam?.name ?: "Home",
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Score with Minute
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "$homeScore",
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontFamily = FontFamily.Monospace
                        )
                        Box(
                            modifier = Modifier
                                .background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "$minute'",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = AccentLime,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Text(
                            text = "$awayScore",
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    // Away Team
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        TeamBadge(
                            teamName = aTeam?.name ?: "Away",
                            logoUrl = aTeam?.logoUrl,
                            size = 48.dp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = aTeam?.name ?: "Away",
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Info notice for substitutions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(8.dp))
                .padding(vertical = 8.dp, horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = AccentGold,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "SUBSTITUIÇÕES AUTOMÁTICAS: O auxiliar técnico faz as trocas com base no cansaço e desempenho.",
                color = Color.LightGray,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )
        }

        // Active Tactics Summary Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White.copy(alpha = 0.03f), RoundedCornerShape(8.dp))
                .border(0.5.dp, AccentLime.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                .padding(vertical = 10.dp, horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("ESTRATÉGIA ATIVA", color = AccentLime, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(modifier = Modifier.height(2.dp))
                Text("$liveHomeFormation • ${liveHomeStyle.uppercase()}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black)
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("Tempo Real", "2x", "4x").forEach { speedItem ->
                    val isSelected = (liveMatchSpeed == speedItem)
                    val label = if (speedItem == "Tempo Real") "TR" else speedItem
                    Box(
                        modifier = Modifier
                            .size(width = 32.dp, height = 28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (isSelected) AccentGold else Color.White.copy(alpha = 0.05f)
                            )
                            .border(
                                width = 1.dp,
                                color = if (isSelected) AccentGold else Color.White.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(6.dp)
                            )
                            .clickable {
                                viewModel.changeLiveMatchSpeed(speedItem)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) TurfDeepGreen else Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Live Tactical Feedback Banner
        AnimatedVisibility(
            visible = liveTacticalFeedback != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            liveTacticalFeedback?.let { feedback ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AccentLime, RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = feedback,
                        color = TurfDeepGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }

        var selectedLiveTab by remember { mutableStateOf("LANCES") }
        LaunchedEffect(matchState) {
            if (matchState == GameViewModel.MatchState.FINISHED) {
                selectedLiveTab = "RELATORIO"
            } else {
                selectedLiveTab = "LANCES"
            }
        }

        // Live Ticker / Report Tabs
        if (matchState == GameViewModel.MatchState.FINISHED) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { selectedLiveTab = "LANCES" },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedLiveTab == "LANCES") AccentLime else Color.White.copy(alpha = 0.1f),
                        contentColor = if (selectedLiveTab == "LANCES") TurfDeepGreen else Color.White
                    ),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("LANCES", fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = { selectedLiveTab = "RELATORIO" },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedLiveTab == "RELATORIO") AccentLime else Color.White.copy(alpha = 0.1f),
                        contentColor = if (selectedLiveTab == "RELATORIO") TurfDeepGreen else Color.White
                    ),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("RELATÓRIO PÓS-JOGO", fontWeight = FontWeight.Bold)
                }
            }
        } else {
            Text(
                text = "HISTÓRICO DE LANCES",
                color = Color.Gray,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
            shape = RoundedCornerShape(12.dp)
        ) {
            if (selectedLiveTab == "LANCES") {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    reverseLayout = true // keeps latest events at top
                ) {
                    items(events.reversed()) { event ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${event.minute}'",
                                color = AccentLime,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                modifier = Modifier.width(32.dp),
                                fontFamily = FontFamily.Monospace
                            )

                            Icon(
                                imageVector = when (event.type) {
                                    "GOAL" -> Icons.Default.SportsSoccer
                                    "CARD_YELLOW" -> Icons.Default.Warning
                                    "CARD_RED" -> Icons.Default.Cancel
                                    "SUBSTITUTION" -> Icons.Default.Autorenew
                                    "INJURY" -> Icons.Default.Healing
                                    else -> Icons.Default.Announcement
                                },
                                contentDescription = null,
                                tint = when (event.type) {
                                    "GOAL" -> AccentGold
                                    "CARD_YELLOW" -> Color.Yellow
                                    "CARD_RED" -> Color.Red
                                    "SUBSTITUTION" -> AccentLime
                                    "INJURY" -> Color(0xFFFF5252)
                                    else -> Color.LightGray
                                },
                                modifier = Modifier.size(16.dp)
                            )

                            Spacer(modifier = Modifier.width(10.dp))

                            Text(
                                text = event.description,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            } else {
                val save = saveState
                val hTeamLocal = hTeam
                val aTeamLocal = aTeam
                val isHome = hTeamLocal?.isPlayerControlled == true
                val coachRep = save?.coachReputation ?: 30
                val ticketPrice = if (isHome) (save?.ticketPrice ?: 25.0) else 25.0
                val baseAttendanceRate = 0.4 + (coachRep / 200.0)
                val priceFactor = (1.5 - ((ticketPrice - 30.0) * 0.012)).coerceIn(0.35, 1.5)
                val stadiumCapacity = if (isHome) (save?.stadiumCapacity ?: 10000) else 15000
                val maxCap2 = maxOf(1000, stadiumCapacity)
                val minCap2 = minOf(1000, maxCap2)
                val attendanceValue = (stadiumCapacity * baseAttendanceRate * priceFactor).toInt().coerceIn(minCap2, maxCap2)
                val revenueValue = (attendanceValue * ticketPrice * 2.0).toLong()

                val goals = events.filter { it.type == "GOAL" }
                val cards = events.filter { it.type == "CARD_YELLOW" || it.type == "CARD_RED" }
                val substitutions = events.filter { it.type == "SUBSTITUTION" }
                val injuries = events.filter { it.type == "INJURY" }

                val compName = if (viewModel.liveMatchFixture != null) DefaultData.getCompetitionName(viewModel.liveMatchFixture!!.competitionType, selectedCountry) else "Campeonato"
                val roundLabel = if (viewModel.liveMatchFixture != null) "Rodada ${viewModel.liveMatchFixture!!.week}" else ""
                val dateLabel = if (saveState != null) "Ano ${saveState!!.currentSeason}" else "2026"

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 1. Info Header Row (Competition, Round, Date)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = AccentGold, modifier = Modifier.size(16.dp))
                            Text(compName.uppercase(), color = AccentGold, fontSize = 11.sp, fontWeight = FontWeight.Black)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.CalendarToday, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                            Text("$roundLabel • $dateLabel", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Divider(color = Color.White.copy(alpha = 0.1f))

                    // 2. Scoreboard / Scorers Block
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("AUTORES DOS GOLS", color = Color.Gray, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        if (goals.isEmpty()) {
                            Text("Nenhum gol na partida.", color = Color.LightGray, fontSize = 12.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                goals.forEach { g ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.SportsSoccer, contentDescription = null, tint = AccentGold, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = "${g.minute}' - ${g.description}",
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Divider(color = Color.White.copy(alpha = 0.1f))

                    // 3. Público e Renda Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.04f)),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.1f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Default.People, contentDescription = null, tint = AccentLime, modifier = Modifier.size(16.dp))
                                    Text("PÚBLICO", color = Color.Gray, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("%,d torcedores".format(attendanceValue), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Black)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Default.AttachMoney, contentDescription = null, tint = AccentGold, modifier = Modifier.size(16.dp))
                                    Text("RENDA BRUTA", color = Color.Gray, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("R$ %,d".format(revenueValue), color = AccentLime, fontSize = 14.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }

                    Divider(color = Color.White.copy(alpha = 0.1f))

                    // 4. Statistics Block
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("ESTATÍSTICAS COMPARATIVAS", color = Color.Gray, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        
                        val homeShots = 5 + homeScore * 3 + kotlin.random.Random(events.size).nextInt(1, 6)
                        val awayShots = 4 + awayScore * 3 + kotlin.random.Random(events.size + 1).nextInt(1, 6)
                        val homePossession = 40 + (homeScore - awayScore) * 3 + kotlin.random.Random(events.size + 2).nextInt(1, 10)
                        val homePossessionCoerced = homePossession.coerceIn(35, 65)
                        val awayPossessionCoerced = 100 - homePossessionCoerced

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatBar(label = "Posse de Bola", hVal = "$homePossessionCoerced%", aVal = "$awayPossessionCoerced%", hProgress = homePossessionCoerced / 100f)
                            val totalShots = (homeShots + awayShots).coerceAtLeast(1)
                            StatBar(label = "Finalizações", hVal = "$homeShots", aVal = "$awayShots", hProgress = homeShots.toFloat() / totalShots)
                            val hYellows = cards.count { it.type == "CARD_YELLOW" && it.isHomeEvent }
                            val aYellows = cards.count { it.type == "CARD_YELLOW" && !it.isHomeEvent }
                            val totalYellows = (hYellows + aYellows).coerceAtLeast(1)
                            StatBar(label = "Cartões Amarelos", hVal = "$hYellows", aVal = "$aYellows", hProgress = hYellows.toFloat() / totalYellows)
                            val hReds = cards.count { it.type == "CARD_RED" && it.isHomeEvent }
                            val aReds = cards.count { it.type == "CARD_RED" && !it.isHomeEvent }
                            val totalReds = (hReds + aReds).coerceAtLeast(1)
                            StatBar(label = "Cartões Vermelhos", hVal = "$hReds", aVal = "$aReds", hProgress = hReds.toFloat() / totalReds)
                        }
                    }

                    Divider(color = Color.White.copy(alpha = 0.1f))

                    // 5. Substituições, Lesões, Cartões
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("OCORRÊNCIAS", color = Color.Gray, fontSize = 10.sp, fontWeight = FontWeight.Bold)

                        if (substitutions.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Substituições:", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                substitutions.forEach { sub ->
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Default.Autorenew, contentDescription = null, tint = AccentLime, modifier = Modifier.size(12.dp))
                                        Text("${sub.minute}' - ${sub.description}", color = Color.LightGray, fontSize = 12.sp)
                                    }
                                }
                            }
                        }

                        if (cards.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Cartões Aplicados:", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                cards.forEach { card ->
                                    val isYellow = card.type == "CARD_YELLOW"
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(
                                            imageVector = if (isYellow) Icons.Default.Warning else Icons.Default.Cancel,
                                            contentDescription = null,
                                            tint = if (isYellow) Color.Yellow else Color.Red,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text("${card.minute}' - ${card.description}", color = Color.LightGray, fontSize = 12.sp)
                                    }
                                }
                            }
                        }

                        if (injuries.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Lesões na Partida:", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                injuries.forEach { inj ->
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Default.Healing, contentDescription = null, tint = Color.Red, modifier = Modifier.size(12.dp))
                                        Text("${inj.minute}' - ${inj.description}", color = Color.LightGray, fontSize = 12.sp)
                                    }
                                }
                            }
                        }

                        if (substitutions.isEmpty() && cards.isEmpty() && injuries.isEmpty()) {
                            Text("Nenhuma outra ocorrência digna de nota.", color = Color.LightGray, fontSize = 12.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
                        }
                    }
                }
            }
        }

        // Intercept back button/gesture to prevent app closing/crashing
        androidx.activity.compose.BackHandler {
            if (matchState == GameViewModel.MatchState.FINISHED) {
                viewModel.exitLiveMatch()
            } else {
                viewModel.pauseLiveMatch()
            }
        }

        // Control Panel
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (matchState == GameViewModel.MatchState.FINISHED) {
                Button(
                    onClick = { viewModel.exitLiveMatch() },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = TurfDeepGreen)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("VOLTAR À CENTRAL", fontWeight = FontWeight.Black)
                }
            } else {
                if (matchState == GameViewModel.MatchState.PLAYING) {
                    Button(
                        onClick = { viewModel.pauseLiveMatch() },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = TurfDeepGreen, contentColor = Color.White)
                    ) {
                        Icon(Icons.Default.Pause, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("PAUSAR", fontWeight = FontWeight.Bold)
                    }
                } else if (matchState == GameViewModel.MatchState.PAUSED) {
                    Button(
                        onClick = { viewModel.resumeLiveMatch() },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = TurfDeepGreen, contentColor = Color.White)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("RETOMAR", fontWeight = FontWeight.Bold)
                    }
                }

                // Dedicated live tactical panel button
                Button(
                    onClick = { showTacticalDialog = true },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = CardSurfaceDark, contentColor = AccentGold)
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("TÁTICA", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = { viewModel.skipLiveMatch() },
                    modifier = Modifier.weight(1.2f),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = TurfDeepGreen)
                ) {
                    Icon(Icons.Default.SkipNext, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("PULAR PARTIDA", fontWeight = FontWeight.Black)
                }
            }
        }

        if (showTacticalDialog) {
            TacticalControlDialog(
                viewModel = viewModel,
                onDismiss = { showTacticalDialog = false }
            )
        }
    }
}
}

data class FormationSlot(
    val name: String,
    val role: String,
    val x: Float, // 0 to 1 (horizontal)
    val y: Float  // 0 to 1 (vertical)
)

fun getFormationSlots(formation: String): List<FormationSlot> {
    return when (formation) {
        "4-4-2" -> listOf(
            FormationSlot("LE", "LAT", 0.15f, 0.70f),
            FormationSlot("ZAG", "ZAG", 0.38f, 0.72f),
            FormationSlot("ZAG", "ZAG", 0.62f, 0.72f),
            FormationSlot("LD", "LAT", 0.85f, 0.70f),
            FormationSlot("ME", "MEI", 0.15f, 0.45f),
            FormationSlot("MC", "VOL", 0.38f, 0.48f),
            FormationSlot("MC", "VOL", 0.62f, 0.48f),
            FormationSlot("MD", "MEI", 0.85f, 0.45f),
            FormationSlot("ATA", "ATA", 0.35f, 0.20f),
            FormationSlot("ATA", "ATA", 0.65f, 0.20f)
        )
        "4-4-1-1" -> listOf(
            FormationSlot("LE", "LAT", 0.15f, 0.70f),
            FormationSlot("ZAG", "ZAG", 0.38f, 0.72f),
            FormationSlot("ZAG", "ZAG", 0.62f, 0.72f),
            FormationSlot("LD", "LAT", 0.85f, 0.70f),
            FormationSlot("ME", "MEI", 0.15f, 0.45f),
            FormationSlot("MC", "VOL", 0.38f, 0.48f),
            FormationSlot("MC", "VOL", 0.62f, 0.48f),
            FormationSlot("MD", "MEI", 0.85f, 0.45f),
            FormationSlot("MEI", "MEI", 0.50f, 0.28f),
            FormationSlot("ATA", "ATA", 0.50f, 0.18f)
        )
        "4-5-1" -> listOf(
            FormationSlot("LE", "LAT", 0.15f, 0.70f),
            FormationSlot("ZAG", "ZAG", 0.38f, 0.72f),
            FormationSlot("ZAG", "ZAG", 0.62f, 0.72f),
            FormationSlot("LD", "LAT", 0.85f, 0.70f),
            FormationSlot("ME", "MEI", 0.15f, 0.45f),
            FormationSlot("MC", "VOL", 0.32f, 0.48f),
            FormationSlot("MC", "VOL", 0.50f, 0.50f),
            FormationSlot("MC", "VOL", 0.68f, 0.48f),
            FormationSlot("MD", "MEI", 0.85f, 0.45f),
            FormationSlot("ATA", "ATA", 0.50f, 0.20f)
        )
        "4-3-3" -> listOf(
            FormationSlot("LE", "LAT", 0.15f, 0.70f),
            FormationSlot("ZAG", "ZAG", 0.38f, 0.72f),
            FormationSlot("ZAG", "ZAG", 0.62f, 0.72f),
            FormationSlot("LD", "LAT", 0.85f, 0.70f),
            FormationSlot("MC", "VOL", 0.28f, 0.48f),
            FormationSlot("MC", "VOL", 0.50f, 0.52f),
            FormationSlot("MC", "VOL", 0.72f, 0.48f),
            FormationSlot("PE", "ATA", 0.20f, 0.22f),
            FormationSlot("ATA", "ATA", 0.50f, 0.18f),
            FormationSlot("PD", "ATA", 0.80f, 0.22f)
        )
        "4-3-2-1" -> listOf(
            FormationSlot("LE", "LAT", 0.15f, 0.70f),
            FormationSlot("ZAG", "ZAG", 0.38f, 0.72f),
            FormationSlot("ZAG", "ZAG", 0.62f, 0.72f),
            FormationSlot("LD", "LAT", 0.85f, 0.70f),
            FormationSlot("MC", "VOL", 0.28f, 0.52f),
            FormationSlot("MC", "VOL", 0.50f, 0.55f),
            FormationSlot("MC", "VOL", 0.72f, 0.52f),
            FormationSlot("MEI", "MEI", 0.35f, 0.32f),
            FormationSlot("MEI", "MEI", 0.65f, 0.32f),
            FormationSlot("ATA", "ATA", 0.50f, 0.18f)
        )
        "4-1-3-2" -> listOf(
            FormationSlot("LE", "LAT", 0.15f, 0.70f),
            FormationSlot("ZAG", "ZAG", 0.38f, 0.72f),
            FormationSlot("ZAG", "ZAG", 0.62f, 0.72f),
            FormationSlot("LD", "LAT", 0.85f, 0.70f),
            FormationSlot("VOL", "VOL", 0.50f, 0.58f),
            FormationSlot("ME", "MEI", 0.18f, 0.42f),
            FormationSlot("MC", "MEI", 0.50f, 0.40f),
            FormationSlot("MD", "MEI", 0.82f, 0.42f),
            FormationSlot("ATA", "ATA", 0.35f, 0.20f),
            FormationSlot("ATA", "ATA", 0.65f, 0.20f)
        )
        "5-4-1" -> listOf(
            FormationSlot("ALA", "LAT", 0.12f, 0.65f),
            FormationSlot("ZAG", "ZAG", 0.30f, 0.72f),
            FormationSlot("ZAG", "ZAG", 0.50f, 0.74f),
            FormationSlot("ZAG", "ZAG", 0.70f, 0.72f),
            FormationSlot("ALA", "LAT", 0.88f, 0.65f),
            FormationSlot("ME", "MEI", 0.20f, 0.45f),
            FormationSlot("MC", "VOL", 0.40f, 0.48f),
            FormationSlot("MC", "VOL", 0.60f, 0.48f),
            FormationSlot("MD", "MEI", 0.80f, 0.45f),
            FormationSlot("ATA", "ATA", 0.50f, 0.20f)
        )
        "4-1-2-1-2 Diamond" -> listOf(
            FormationSlot("LE", "LAT", 0.15f, 0.70f),
            FormationSlot("ZAG", "ZAG", 0.38f, 0.72f),
            FormationSlot("ZAG", "ZAG", 0.62f, 0.72f),
            FormationSlot("LD", "LAT", 0.85f, 0.70f),
            FormationSlot("VOL", "VOL", 0.50f, 0.58f),
            FormationSlot("MC", "VOL", 0.30f, 0.46f),
            FormationSlot("MC", "VOL", 0.70f, 0.46f),
            FormationSlot("MEI", "MEI", 0.50f, 0.32f),
            FormationSlot("ATA", "ATA", 0.35f, 0.18f),
            FormationSlot("ATA", "ATA", 0.65f, 0.18f)
        )
        "3-5-2" -> listOf(
            FormationSlot("ZAG", "ZAG", 0.25f, 0.72f),
            FormationSlot("ZAG", "ZAG", 0.50f, 0.75f),
            FormationSlot("ZAG", "ZAG", 0.75f, 0.72f),
            FormationSlot("ALA", "LAT", 0.12f, 0.50f),
            FormationSlot("MC", "VOL", 0.35f, 0.48f),
            FormationSlot("MC", "VOL", 0.50f, 0.52f),
            FormationSlot("MC", "VOL", 0.65f, 0.48f),
            FormationSlot("ALA", "LAT", 0.88f, 0.50f),
            FormationSlot("ATA", "ATA", 0.35f, 0.20f),
            FormationSlot("ATA", "ATA", 0.65f, 0.20f)
        )
        "5-3-2" -> listOf(
            FormationSlot("ALA", "LAT", 0.12f, 0.65f),
            FormationSlot("ZAG", "ZAG", 0.30f, 0.72f),
            FormationSlot("ZAG", "ZAG", 0.50f, 0.74f),
            FormationSlot("ZAG", "ZAG", 0.70f, 0.72f),
            FormationSlot("ALA", "LAT", 0.88f, 0.65f),
            FormationSlot("MC", "VOL", 0.30f, 0.48f),
            FormationSlot("MC", "VOL", 0.50f, 0.50f),
            FormationSlot("MC", "VOL", 0.70f, 0.48f),
            FormationSlot("ATA", "ATA", 0.35f, 0.20f),
            FormationSlot("ATA", "ATA", 0.65f, 0.20f)
        )
        "4-2-3-1" -> listOf(
            FormationSlot("LE", "LAT", 0.15f, 0.70f),
            FormationSlot("ZAG", "ZAG", 0.38f, 0.72f),
            FormationSlot("ZAG", "ZAG", 0.62f, 0.72f),
            FormationSlot("LD", "LAT", 0.85f, 0.70f),
            FormationSlot("VOL", "VOL", 0.35f, 0.58f),
            FormationSlot("VOL", "VOL", 0.65f, 0.58f),
            FormationSlot("PE", "MEI", 0.20f, 0.35f),
            FormationSlot("MEI", "MEI", 0.50f, 0.32f),
            FormationSlot("PD", "MEI", 0.80f, 0.35f),
            FormationSlot("ATA", "ATA", 0.50f, 0.18f)
        )
        "3-4-3" -> listOf(
            FormationSlot("ZAG", "ZAG", 0.25f, 0.72f),
            FormationSlot("ZAG", "ZAG", 0.50f, 0.75f),
            FormationSlot("ZAG", "ZAG", 0.75f, 0.72f),
            FormationSlot("ME", "MEI", 0.15f, 0.48f),
            FormationSlot("MC", "VOL", 0.38f, 0.50f),
            FormationSlot("MC", "VOL", 0.62f, 0.50f),
            FormationSlot("MD", "MEI", 0.85f, 0.48f),
            FormationSlot("PE", "ATA", 0.20f, 0.22f),
            FormationSlot("ATA", "ATA", 0.50f, 0.18f),
            FormationSlot("PD", "ATA", 0.80f, 0.22f)
        )
        "3-2-4-1" -> listOf(
            FormationSlot("ZAG", "ZAG", 0.25f, 0.72f),
            FormationSlot("ZAG", "ZAG", 0.50f, 0.75f),
            FormationSlot("ZAG", "ZAG", 0.75f, 0.72f),
            FormationSlot("VOL", "VOL", 0.35f, 0.58f),
            FormationSlot("VOL", "VOL", 0.65f, 0.58f),
            FormationSlot("ME", "MEI", 0.15f, 0.38f),
            FormationSlot("MEI", "MEI", 0.38f, 0.36f),
            FormationSlot("MEI", "MEI", 0.62f, 0.36f),
            FormationSlot("MD", "MEI", 0.85f, 0.38f),
            FormationSlot("ATA", "ATA", 0.50f, 0.18f)
        )
        "3-2-5", "3-2-5 (W-M)" -> listOf(
            FormationSlot("ZAG", "ZAG", 0.25f, 0.72f),
            FormationSlot("ZAG", "ZAG", 0.50f, 0.75f),
            FormationSlot("ZAG", "ZAG", 0.75f, 0.72f),
            FormationSlot("VOL", "VOL", 0.38f, 0.58f),
            FormationSlot("VOL", "VOL", 0.62f, 0.58f),
            FormationSlot("MEI", "MEI", 0.35f, 0.40f),
            FormationSlot("MEI", "MEI", 0.65f, 0.40f),
            FormationSlot("PE", "ATA", 0.15f, 0.22f),
            FormationSlot("ATA", "ATA", 0.50f, 0.18f),
            FormationSlot("PD", "ATA", 0.85f, 0.22f)
        )
        "2-3-2-3" -> listOf(
            FormationSlot("ZAG", "ZAG", 0.35f, 0.72f),
            FormationSlot("ZAG", "ZAG", 0.65f, 0.72f),
            FormationSlot("ME", "LAT", 0.22f, 0.58f),
            FormationSlot("VOL", "VOL", 0.50f, 0.60f),
            FormationSlot("MD", "LAT", 0.78f, 0.58f),
            FormationSlot("MC", "MEI", 0.35f, 0.42f),
            FormationSlot("MC", "MEI", 0.65f, 0.42f),
            FormationSlot("PE", "ATA", 0.15f, 0.22f),
            FormationSlot("ATA", "ATA", 0.50f, 0.18f),
            FormationSlot("PD", "ATA", 0.85f, 0.22f)
        )
        "4-2-4" -> listOf(
            FormationSlot("LE", "LAT", 0.15f, 0.70f),
            FormationSlot("ZAG", "ZAG", 0.38f, 0.72f),
            FormationSlot("ZAG", "ZAG", 0.62f, 0.72f),
            FormationSlot("LD", "LAT", 0.85f, 0.70f),
            FormationSlot("MC", "VOL", 0.38f, 0.48f),
            FormationSlot("MC", "VOL", 0.62f, 0.48f),
            FormationSlot("PE", "ATA", 0.15f, 0.22f),
            FormationSlot("ATA", "ATA", 0.38f, 0.18f),
            FormationSlot("ATA", "ATA", 0.62f, 0.18f),
            FormationSlot("PD", "ATA", 0.85f, 0.22f)
        )
        else -> emptyList()
    }
}

fun calculatePlayerSlotScore(player: com.example.data.Player, slot: FormationSlot): Double {
    val baseScore = player.force.toDouble()
    val matchScore = when (slot.role) {
        "ZAG" -> when (player.position) {
            "ZAG" -> 100.0
            "VOL" -> 50.0
            "LAT" -> 40.0
            else -> 10.0
        }
        "LAT" -> when (player.position) {
            "LAT" -> 100.0
            "ZAG" -> 40.0
            "VOL" -> 40.0
            "MEI" -> 30.0
            else -> 10.0
        }
        "VOL" -> when (player.position) {
            "VOL" -> 100.0
            "ZAG" -> 60.0
            "MEI" -> 50.0
            else -> 10.0
        }
        "MEI" -> when (player.position) {
            "MEI" -> 100.0
            "VOL" -> 60.0
            "ATA" -> 50.0
            "LAT" -> 40.0
            else -> 10.0
        }
        "ATA" -> when (player.position) {
            "ATA" -> 100.0
            "MEI" -> 60.0
            else -> 10.0
        }
        else -> 10.0
    }
    return baseScore + matchScore
}

fun mapPlayersToFormation(
    players: List<com.example.data.Player>,
    slots: List<FormationSlot>
): List<Pair<com.example.data.Player, FormationSlot>> {
    val unassignedPlayers = players.toMutableList()
    val assignments = mutableListOf<Pair<com.example.data.Player, FormationSlot>>()
    
    val sortedSlots = slots.sortedBy { slot ->
        when (slot.role) {
            "ATA", "ZAG" -> 1
            "GOL" -> 0
            else -> 2
        }
    }
    
    for (slot in sortedSlots) {
        if (unassignedPlayers.isEmpty()) break
        val bestPlayer = unassignedPlayers.maxByOrNull { player ->
            calculatePlayerSlotScore(player, slot)
        }
        if (bestPlayer != null) {
            assignments.add(Pair(bestPlayer, slot))
            unassignedPlayers.remove(bestPlayer)
        }
    }
    return assignments
}

fun resolveMiniPitchOverlaps(
    mapped: List<Pair<com.example.data.Player, FormationSlot>>,
    minDistance: Float = 0.09f
): List<Pair<com.example.data.Player, FormationSlot>> {
    val adjusted = mapped.map { Pair(it.first, it.second.copy()) }.toMutableList()
    
    // Repel each other if too close
    repeat(5) {
        for (i in adjusted.indices) {
            for (j in adjusted.indices) {
                if (i != j) {
                    val p1 = adjusted[i].second
                    val p2 = adjusted[j].second
                    val dx = p1.x - p2.x
                    val dy = p1.y - p2.y
                    val dist = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
                    if (dist < minDistance && dist > 0.001f) {
                        val force = (minDistance - dist) / 2f
                        val rx = (dx / dist) * force
                        val ry = (dy / dist) * force
                        
                        adjusted[i] = Pair(adjusted[i].first, p1.copy(
                            x = (p1.x + rx).coerceIn(0.12f, 0.88f),
                            y = (p1.y + ry).coerceIn(0.15f, 0.80f)
                        ))
                        adjusted[j] = Pair(adjusted[j].first, p2.copy(
                            x = (p2.x - rx).coerceIn(0.12f, 0.88f),
                            y = (p2.y - ry).coerceIn(0.15f, 0.80f)
                        ))
                    }
                }
            }
        }
    }
    return adjusted
}

@Composable
fun TacticalControlDialog(
    viewModel: GameViewModel,
    onDismiss: () -> Unit
) {
    val liveHomeFormation by viewModel.liveHomeFormation.collectAsStateWithLifecycle()
    val liveHomeStyle by viewModel.liveHomeStyle.collectAsStateWithLifecycle()
    val liveMatchSpeed by viewModel.liveMatchSpeed.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf("FORMAÇÃO") }

    Dialog(
        onDismissRequest = onDismiss
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f),
            colors = CardDefaults.cardColors(containerColor = TurfPitchDark),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(2.dp, AccentGold)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "GERENCIADOR TÁTICO",
                        color = AccentGold,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val tabs = listOf("FORMAÇÃO", "MENTALIDADE", "OPÇÕES")
                    tabs.forEach { tab ->
                        Button(
                            onClick = { activeTab = tab },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (activeTab == tab) AccentLime else CardSurfaceDark,
                                contentColor = if (activeTab == tab) TurfDeepGreen else Color.White
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            Text(tab, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    when (activeTab) {
                        "FORMAÇÃO" -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Formação Ativa: $liveHomeFormation",
                                    color = Color.LightGray,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1.3f)
                                            .background(TurfDeepGreen, shape = RoundedCornerShape(12.dp))
                                            .padding(8.dp)
                                    ) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            val w = size.width
                                            val h = size.height
                                            
                                            drawRect(
                                                color = Color.White.copy(alpha = 0.25f),
                                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
                                            )
                                            
                                            drawLine(
                                                color = Color.White.copy(alpha = 0.25f),
                                                start = androidx.compose.ui.geometry.Offset(0f, h / 2),
                                                end = androidx.compose.ui.geometry.Offset(w, h / 2),
                                                strokeWidth = 2.dp.toPx()
                                            )
                                            
                                            drawCircle(
                                                color = Color.White.copy(alpha = 0.25f),
                                                radius = (w * 0.12f).coerceAtMost(h * 0.12f),
                                                center = androidx.compose.ui.geometry.Offset(w / 2, h / 2),
                                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
                                            )
                                            
                                            drawRect(
                                                color = Color.White.copy(alpha = 0.25f),
                                                topLeft = androidx.compose.ui.geometry.Offset(w * 0.25f, 0f),
                                                size = androidx.compose.ui.geometry.Size(w * 0.5f, h * 0.16f),
                                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
                                            )
                                            
                                            drawRect(
                                                color = Color.White.copy(alpha = 0.25f),
                                                topLeft = androidx.compose.ui.geometry.Offset(w * 0.25f, h * 0.84f),
                                                size = androidx.compose.ui.geometry.Size(w * 0.5f, h * 0.16f),
                                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
                                            )
                                        }

                                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                            val w = maxWidth
                                            val h = maxHeight
                                            
                                            // 1. Separate goalkeeper from starting XI to position them correctly
                                             val homePlayers = viewModel.liveMatchHomePlayers
                                             val goalkeeper = homePlayers.find { it.position == "GOL" } ?: homePlayers.lastOrNull()
                                             val outfieldPlayers = homePlayers.filter { it != goalkeeper }

                                             // 2. Map field players to their 10 formation slots
                                             val slots = getFormationSlots(liveHomeFormation)
                                             val mapped = mapPlayersToFormation(outfieldPlayers, slots)
                                            
                                            // 3. Resolve overlaps and prevent players from going out-of-bounds
                                            val adjustedMapped = resolveMiniPitchOverlaps(mapped)

                                            // Render the goalkeeper at (w * 0.5f, h * 0.90f)
                                            if (goalkeeper != null) {
                                                Box(
                                                    modifier = Modifier
                                                        .offset(x = w * 0.5f - 18.dp, y = h * 0.90f - 18.dp)
                                                        .size(width = 36.dp, height = 40.dp),
                                                    contentAlignment = Alignment.TopCenter
                                                ) {
                                                    Column(
                                                        horizontalAlignment = Alignment.CenterHorizontally
                                                     ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(24.dp)
                                                                .background(Color(0xFFFFA726), CircleShape)
                                                                .border(1.dp, Color.White, CircleShape),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text(
                                                                text = goalkeeper.name.split(" ").lastOrNull()?.take(3)?.uppercase() ?: goalkeeper.name.take(3),
                                                                color = Color.White,
                                                                fontSize = 7.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                maxLines = 1
                                                            )
                                                        }
                                                        Spacer(modifier = Modifier.height(1.dp))
                                                        Text(
                                                            text = "GOL",
                                                            color = Color.White,
                                                            fontSize = 7.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier
                                                                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(2.dp))
                                                                .padding(horizontal = 2.dp)
                                                        )
                                                     }
                                                }
                                            }
                                            
                                            // Render the 10 outfield players in their adjusted coordinates
                                            for (pair in adjustedMapped) {
                                                val player = pair.first
                                                val slot = pair.second
                                                
                                                Box(
                                                    modifier = Modifier
                                                        .offset(x = w * slot.x - 18.dp, y = h * slot.y - 18.dp)
                                                        .size(width = 36.dp, height = 40.dp),
                                                    contentAlignment = Alignment.TopCenter
                                                ) {
                                                    Column(
                                                        horizontalAlignment = Alignment.CenterHorizontally
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(24.dp)
                                                                .background(Color(0xFF0D47A1), CircleShape)
                                                                .border(1.dp, AccentGold, CircleShape),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text(
                                                                text = player.name.split(" ").lastOrNull()?.take(3)?.uppercase() ?: player.name.take(3),
                                                                color = Color.White,
                                                                fontSize = 7.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                maxLines = 1
                                                            )
                                                        }
                                                        Spacer(modifier = Modifier.height(1.dp))
                                                        Text(
                                                            text = slot.name,
                                                            color = AccentGold,
                                                            fontSize = 7.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier
                                                                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(2.dp))
                                                                .padding(horizontal = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val formationsList = listOf(
                                        "4-4-2", "4-4-1-1", "4-5-1", "4-3-3", "4-3-2-1", "4-1-3-2", "5-4-1", 
                                        "4-1-2-1-2 Diamond", "3-5-2", "5-3-2", "4-2-3-1", "3-4-3", "3-2-4-1", 
                                        "3-2-5 (W-M)", "2-3-2-3", "4-2-4"
                                    )
                                    
                                    val rows = formationsList.chunked(3)
                                    items(rows) { rowItems ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            rowItems.forEach { item ->
                                                val isSelected = (liveHomeFormation == item)
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .background(
                                                            if (isSelected) AccentLime.copy(alpha = 0.2f) else CardSurfaceDark,
                                                            RoundedCornerShape(8.dp)
                                                        )
                                                        .border(
                                                            width = 1.dp,
                                                            color = if (isSelected) AccentLime else Color.Transparent,
                                                            shape = RoundedCornerShape(8.dp)
                                                        )
                                                        .clickable {
                                                            viewModel.changeLiveHomeFormation(item)
                                                        }
                                                        .padding(vertical = 12.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = item,
                                                        color = if (isSelected) AccentLime else Color.White,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                            if (rowItems.size < 3) {
                                                repeat(3 - rowItems.size) {
                                                    Spacer(modifier = Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        "OPÇÕES" -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Text(
                                    text = "Ajustes e Preferências da Partida",
                                    color = Color.LightGray,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                val infiniteStaminaEnabled by viewModel.infiniteStaminaEnabled.collectAsStateWithLifecycle()
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .padding(16.dp)
                                            .fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Atletas não Cansam",
                                                color = Color.White,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = "Mantém a energia de todos os seus jogadores em 100%.",
                                                color = Color.LightGray,
                                                fontSize = 11.sp,
                                                lineHeight = 15.sp
                                            )
                                        }
                                        Switch(
                                            checked = infiniteStaminaEnabled,
                                            onCheckedChange = { viewModel.setInfiniteStaminaEnabled(it) },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = TurfDeepGreen,
                                                checkedTrackColor = AccentLime,
                                                uncheckedThumbColor = Color.Gray,
                                                uncheckedTrackColor = Color.DarkGray
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        "MENTALIDADE" -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Text(
                                    text = "Selecione a Mentalidade de Jogo",
                                    color = Color.LightGray,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                val mentalities = listOf(
                                    Triple("Ofensiva", "Ataque Total", "Linha alta, pressão intensa pós-perda, transições rápidas e alta frequência de infiltração na área."),
                                    Triple("Equilibrada", "Equilibrada", "Distribuição estável, preservação da compactação tática, ritmo controlado sem exposição excessiva."),
                                    Triple("Defensiva", "Defensiva", "Bloco baixo, proteção da área, risco de passe reduzido, foco em contra-ataques e recomposição.")
                                )

                                mentalities.forEach { (name, label, desc) ->
                                    val isSelected = (liveHomeStyle == name)
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { viewModel.changeLiveHomeStyle(name) },
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (isSelected) TurfDeepGreen else CardSurfaceDark
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(
                                            width = 1.dp,
                                            color = if (isSelected) AccentGold else Color.White.copy(alpha = 0.1f)
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .padding(16.dp)
                                                .fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            RadioButton(
                                                selected = isSelected,
                                                onClick = { viewModel.changeLiveHomeStyle(name) },
                                                colors = RadioButtonDefaults.colors(
                                                    selectedColor = AccentGold,
                                                    unselectedColor = Color.LightGray
                                                )
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = label,
                                                    color = if (isSelected) AccentGold else Color.White,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = desc,
                                                    color = Color.LightGray,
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

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = TurfDeepGreen),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("CONFIRMAR AJUSTES", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun ImportPatchDialog(viewModel: GameViewModel, onDismiss: () -> Unit) {
    var banText by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            viewModel.importModFile(
                uri = it,
                context = context,
                onSuccess = { msg ->
                    statusText = msg
                    isError = false
                },
                onError = { err ->
                    statusText = err
                    isError = true
                }
            )
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Importar Elenco (.BAN / .ZIP)",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )

                Text(
                    "Importe arquivos .BAN oficiais do Brasfoot/Elifoot de times individuais, ou envie um pacote .ZIP completo contendo arquivos .ban e escudos em formato .png!",
                    color = Color.Gray,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )

                Button(
                    onClick = {
                        filePickerLauncher.launch("*/*")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentLime,
                        contentColor = TurfDeepGreen
                    )
                ) {
                    Icon(Icons.Default.CloudUpload, contentDescription = "Upload", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("SELECIONAR ARQUIVO (.BAN / .ZIP)", fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(4.dp))
                Divider(color = Color.Gray.copy(alpha = 0.2f))

                Text(
                    "OU COLE O TEXTO DO ARQUIVO .BAN ABAIXO:",
                    color = Color.Gray,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = banText,
                    onValueChange = { banText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedTextColor = Color.White,
                        focusedTextColor = Color.White,
                        focusedBorderColor = AccentLime,
                        unfocusedBorderColor = Color.Gray
                    ),
                    placeholder = {
                        Text(
                            "Formato do arquivo:\nFlamengo\nTite\nMaracanã\n78838\n*****\nG, Rossi, 29, 81\nZ, Fabrício Bruno, 28, 80\n...",
                            color = Color.Gray,
                            fontSize = 10.sp
                        )
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val sampleBan = """
                            Flamengo
                            Tite
                            Maracanã
                            78838
                            *****
                            G, Rossi, 29, 81
                            Z, Fabrício Bruno, 28, 80
                            Z, Léo Pereira, 28, 79
                            L, Varela, 31, 75
                            L, Ayrton Lucas, 26, 78
                            V, Pulgar, 30, 78
                            V, De La Cruz, 26, 82
                            M, Gerson, 27, 81
                            M, Arrascaeta, 29, 84
                            A, Everton Cebolinha, 28, 80
                            A, Pedro, 26, 83
                            A, Gabigol, 27, 82
                            """.trimIndent()
                            banText = sampleBan
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TurfDeepGreen,
                            contentColor = Color.White
                        )
                    ) {
                        Text("EXEMPLO", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }

                    Button(
                        onClick = {
                            if (banText.isNotEmpty()) {
                                viewModel.importBanData(
                                    banText,
                                    onSuccess = { msg ->
                                        statusText = msg
                                        isError = false
                                    },
                                    onError = { err ->
                                        statusText = err
                                        isError = true
                                    }
                                )
                            } else {
                                statusText = "Por favor, cole o texto do arquivo .ban primeiro."
                                isError = true
                            }
                        },
                        modifier = Modifier.weight(1.5f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentLime,
                            contentColor = TurfDeepGreen
                        )
                    ) {
                        Text("IMPORTAR TEXTO", fontWeight = FontWeight.Bold)
                    }
                }

                if (statusText.isNotEmpty()) {
                    Text(
                        text = statusText,
                        color = if (isError) Color.Red else AccentLime,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    )
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Gray.copy(alpha = 0.2f),
                        contentColor = Color.White
                    )
                ) {
                    Text("FECHAR", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun AttributeBarItem(name: String, value: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(name, fontSize = 11.sp, color = Color.LightGray, modifier = Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val barColor = when {
                value >= 80 -> Color(0xFF00E676)
                value >= 70 -> AccentGold
                value >= 60 -> Color(0xFF29B6F6)
                else -> Color.Gray
            }
            Box(
                modifier = Modifier
                    .width(36.dp)
                    .height(5.dp)
                    .background(Color.DarkGray, RoundedCornerShape(3.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth((value / 100f).coerceIn(0f, 1f))
                        .background(barColor, RoundedCornerShape(3.dp))
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text("$value", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = barColor, modifier = Modifier.width(20.dp))
        }
    }
}

@Composable
fun PlayerActionDialog(
    player: Player,
    onDismiss: () -> Unit,
    onRenew: () -> Unit,
    onSell: () -> Unit,
    onToggleStarter: (Boolean) -> Unit
) {
    val posEnum = remember(player.position) { Posicao.fromCode(player.position) }
    val atributos = remember(player.atributosJson, player.force, player.position) { player.getAtributosObject() }
    val notaGeral = remember(posEnum, atributos) { CalculadoraNota.calcularNota(posEnum, atributos) }
    val valorMercado = remember(player.market_value, player) {
        if (player.market_value > 0) player.market_value else player.calculateMarketValue()
    }
    var selectedAttrTab by remember { mutableIntStateOf(0) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header Player Info Card
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .background(AccentLime, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(posEnum.code, fontWeight = FontWeight.Black, color = TurfDeepGreen, fontSize = 13.sp)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(player.name, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("${posEnum.displayName} • ${player.age} anos", color = Color.Gray, fontSize = 12.sp)
                            Text("Valor: R$ %,d".format(valorMercado), color = AccentGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Nota Geral Badge Card
                    Card(
                        colors = CardDefaults.cardColors(containerColor = TurfDeepGreen),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("NOTA GERAL", color = Color.LightGray, fontSize = 8.sp, fontWeight = FontWeight.Black)
                            Text("$notaGeral", color = Color(0xFF00E676), fontSize = 22.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.1f))

                // Contract & Season Stats Summary
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Contrato: ${player.contractDurationWeeks} sem.", color = Color.Gray, fontSize = 11.sp)
                        Text("Salário: R$ %,d/sem".format(player.salary), color = Color.Gray, fontSize = 11.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Jogos: ${player.careerApps}", color = Color.Gray, fontSize = 11.sp)
                        Text("Nota Média: %.2f".format(player.getAverageRating()), color = AccentLime, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // --- ATRIBUTOS COM ABAS ---
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Selector de Abas
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF1E242B), RoundedCornerShape(10.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val tabs = listOf("⚽ Técnicos", "🏋️ Físicos", "🧠 Mentais")
                        tabs.forEachIndexed { index, title ->
                            val isSelected = selectedAttrTab == index
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) TurfDeepGreen else Color.Transparent)
                                    .clickable { selectedAttrTab = index }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = title,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) AccentLime else Color.Gray,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E242B)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            when (selectedAttrTab) {
                                0 -> {
                                    Text("⚽ ATRIBUTOS TÉCNICOS", color = AccentGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    if (posEnum == Posicao.GOLEIRO) {
                                        AttributeBarItem("Reflexos", atributos.reflexos)
                                        AttributeBarItem("Pegada", atributos.pegada)
                                        AttributeBarItem("1 x 1", atributos.umContraUm)
                                        AttributeBarItem("Saída de Gol", atributos.saidaDeGol)
                                        AttributeBarItem("Lançamento", atributos.lancamento)
                                    }
                                    AttributeBarItem("Desarme", atributos.desarme)
                                    AttributeBarItem("Marcação", atributos.marcacao)
                                    AttributeBarItem("Cabeceio", atributos.cabeceio)
                                    AttributeBarItem("Passe Curto", atributos.passeCurto)
                                    AttributeBarItem("Cruzamento", atributos.cruzamento)
                                    AttributeBarItem("Drible", atributos.drible)
                                    AttributeBarItem("Passe", atributos.passe)
                                    AttributeBarItem("Primeiro Toque", atributos.primeiroToque)
                                    AttributeBarItem("Finalização", atributos.finalizacao)
                                    AttributeBarItem("Chute de Longe", atributos.chuteDeLonge)
                                    AttributeBarItem("Controle de Bola", atributos.controleBola)
                                }
                                1 -> {
                                    Text("🏋️ ATRIBUTOS FÍSICOS", color = Color(0xFFFF7043), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    AttributeBarItem("Agilidade", atributos.agilidade)
                                    AttributeBarItem("Impulsão", atributos.impulsao)
                                    AttributeBarItem("Força", atributos.forca)
                                    AttributeBarItem("Velocidade", atributos.velocidade)
                                    AttributeBarItem("Aceleração", atributos.aceleracao)
                                    AttributeBarItem("Resistência", atributos.resistencia)
                                }
                                2 -> {
                                    Text("🧠 ATRIBUTOS MENTAIS", color = Color(0xFF29B6F6), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    AttributeBarItem("Posicionamento", atributos.posicionamento)
                                    AttributeBarItem("Concentração", atributos.concentracao)
                                    AttributeBarItem("Sangue Frio", atributos.sangueFrio)
                                    AttributeBarItem("Antecipação", atributos.antecipacao)
                                    AttributeBarItem("Bravura", atributos.bravura)
                                    AttributeBarItem("Trabalho em Equipe", atributos.trabalhoEquipe)
                                    AttributeBarItem("Decisão", atributos.decisao)
                                    AttributeBarItem("Sem Bola", atributos.semBola)
                                    AttributeBarItem("Visão de Jogo", atributos.visaoJogo)
                                    AttributeBarItem("Criatividade", atributos.criatividade)
                                    AttributeBarItem("Agressividade", atributos.agressividade)
                                    AttributeBarItem("Liderança", atributos.lideranca)
                                    AttributeBarItem("Regularidade", atributos.regularidade)
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Escalado como Titular:", color = Color.Gray, fontSize = 13.sp)
                    Switch(
                        checked = player.isStarter,
                        onCheckedChange = { isChecked ->
                            onToggleStarter(isChecked)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = AccentLime,
                            checkedTrackColor = TurfDeepGreen
                        )
                    )
                }

                Button(
                    onClick = {
                        onRenew()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = TurfDeepGreen, contentColor = AccentLime)
                ) {
                    Text("RENOVAR POR 1 ANO (Aumento de 10%)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }

                Button(
                    onClick = {
                        onSell()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red.copy(alpha = 0.2f), contentColor = Color.Red)
                ) {
                    Text("VENDER JOGADOR (VALOR R$ %,d)".format(valorMercado), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }

                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                ) {
                    Text("FECHAR", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun YouthAcademyDialog(rosterSize: Int, onDismiss: () -> Unit, onInvest: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Default.School, contentDescription = null, tint = AccentGold, modifier = Modifier.size(48.dp))
                Text("Categorias de Base", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                
                if (rosterSize >= 30) {
                    Text(
                        "⚠️ Seu elenco profissional já atingiu o limite máximo de 30 jogadores. Dispense ou venda algum jogador para poder revelar novas promessas.",
                        color = Color.Red,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Text(
                        "Pague uma taxa de investimento de R$ 250.000 para revelar uma nova promessa das categorias de base diretamente para o elenco profissional!",
                        color = Color.Gray,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Gray.copy(alpha = 0.2f), contentColor = Color.White)
                    ) {
                        Text("CANCELAR", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = onInvest,
                        enabled = rosterSize < 30,
                        modifier = Modifier.weight(1.5f),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = TurfDeepGreen)
                    ) {
                        Text(if (rosterSize >= 30) "ELENCO CHEIO" else "REVELAR (R$ 250k)", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun PurchaseNegotiationDialog(
    player: Player,
    viewModel: GameViewModel,
    onDismiss: () -> Unit
) {
    val save by viewModel.gameSave.collectAsStateWithLifecycle()
    val roster by viewModel.playerRoster.collectAsStateWithLifecycle()
    val rosterSize = roster.size
    val balance = save?.bankBalance ?: 0L

    val isGlobalReveal = save?.globalScoutRevealWeeksRemaining ?: 0 > 0
    val isUserTeam = player.teamId == save?.playerTeamId
    val observedForce = player.getObservedForce(isGlobalReveal, isUserTeam)

    var showScoutDialog by remember { mutableStateOf(false) }

    val marketValue = player.calculateMarketValue()
    val minOffer = (marketValue * 0.5).toLong().coerceAtLeast(10000L)
    val maxOffer = (marketValue * 1.5).toLong()

    var sliderValue by remember { mutableFloatStateOf(marketValue.toFloat()) }
    val offeredPrice = sliderValue.toLong()

    var offerResult by remember { mutableStateOf<GameViewModel.IAOfferResult?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var paymentType by remember { mutableStateOf("VISTA") }
    var hasGoalBonus by remember { mutableStateOf(false) }
    var hasSolidarity by remember { mutableStateOf(false) }

    if (showScoutDialog) {
        ScoutSelectionDialog(
            player = player,
            viewModel = viewModel,
            onDismiss = { showScoutDialog = false }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(vertical = 12.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(2.dp, AccentGold)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header Title
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "NEGOCIAÇÃO DE ATLETA",
                        color = AccentGold,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Fechar", tint = Color.White)
                    }
                }

                if (rosterSize >= 30) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.Red.copy(alpha = 0.1f)),
                        border = BorderStroke(1.dp, Color.Red),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = Color.Red, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Elenco profissional cheio (limite de 30 atletas). Venda ou dispense algum jogador primeiro.",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Player Info Block with Card Design
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = TurfDeepGreen.copy(alpha = 0.4f)),
                    border = BorderStroke(0.5.dp, AccentLime.copy(alpha = 0.3f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Cyber Avatar representation
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .background(
                                    when (player.position) {
                                        "GOL" -> NeonGoldAccent.copy(alpha = 0.15f)
                                        "ZAG", "LAT" -> NeonBlueAccent.copy(alpha = 0.15f)
                                        "VOL", "MEI" -> NeonGreenAccent.copy(alpha = 0.15f)
                                        else -> NeonPurpleAccent.copy(alpha = 0.15f)
                                    },
                                    RoundedCornerShape(10.dp)
                                )
                                .border(
                                    1.dp,
                                    when (player.position) {
                                        "GOL" -> NeonGoldAccent
                                        "ZAG", "LAT" -> NeonBlueAccent
                                        "VOL", "MEI" -> NeonGreenAccent
                                        else -> NeonPurpleAccent
                                    },
                                    RoundedCornerShape(10.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Text(
                                    text = player.position,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    color = when (player.position) {
                                        "GOL" -> NeonGoldAccent
                                        "ZAG", "LAT" -> NeonBlueAccent
                                        "VOL", "MEI" -> NeonGreenAccent
                                        else -> NeonPurpleAccent
                                    }
                                )
                                Text(
                                    text = observedForce,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = AccentGold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = player.name,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "Força: $observedForce • Idade: ${player.age} anos • Nal: ${player.nationality ?: "Sem clube"}",
                                color = Color.LightGray,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                // Watchlist (Olheiro) toggle button
                val watchlist by viewModel.watchlist.collectAsStateWithLifecycle()
                val isWatching = watchlist.contains(player.id)
                Button(
                    onClick = { viewModel.toggleWatchlistPlayer(player.id) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isWatching) Color(0xFF8E24AA) else Color.White.copy(alpha = 0.1f),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (isWatching) Color(0xFF8E24AA) else Color.White.copy(alpha = 0.2f))
                ) {
                    Icon(
                        imageVector = if (isWatching) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (isWatching) AccentLime else Color.White
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isWatching) "REMOVER DO OLHEIRO (DE OLHO)" else "FICAR DE OLHO (OLHEIRO)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }

                // Scout Option inside Negotiation Dialog
                if (!isUserTeam && !isGlobalReveal && player.scoutedLevel < 5) {
                    Button(
                        onClick = { showScoutDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentGold,
                            contentColor = TurfDeepGreen
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (player.scoutedLevel < 0) "OBSERVAÇÃO EM ANDAMENTO (AGUARDE 1 RODADA)" else "CONTRATAR OLHEIRO (REVELAR QUALIDADES)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }

                // Financial details
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Valor de Mercado:", color = Color.Gray, fontSize = 12.sp)
                    Text("R$ %,d".format(marketValue), color = AccentLime, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Seu Saldo:", color = Color.Gray, fontSize = 12.sp)
                    Text("R$ %,d".format(balance), color = if (balance >= marketValue) AccentLime else Color.Red, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }

                Divider(color = Color.White.copy(alpha = 0.1f))

                // Instant Buy Section
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "COMPRA IMEDIATA",
                        color = Color.Gray,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Button(
                        onClick = {
                            errorMessage = null
                            viewModel.executeInstantBuy(player) { success ->
                                if (success) {
                                    onDismiss()
                                } else {
                                    errorMessage = "Saldo bancário insuficiente para compra imediata!"
                                }
                            }
                        },
                        enabled = rosterSize < 30 && balance >= marketValue,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = TurfDeepGreen)
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("COMPRAR AGORA (R$ %,d)".format(marketValue), fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                }

                Divider(color = Color.White.copy(alpha = 0.1f))

                // Slider Offer Section
                if (offerResult == null) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "PROPONHA UM VALOR DE OFERTA",
                            color = Color.Gray,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )

                        Text(
                            text = "Sua Oferta: R$ %,d".format(offeredPrice),
                            color = AccentGold,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )

                        Slider(
                            value = sliderValue,
                            onValueChange = { sliderValue = it },
                            valueRange = minOffer.toFloat()..maxOffer.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = AccentGold,
                                activeTrackColor = AccentLime,
                                inactiveTrackColor = Color.White.copy(alpha = 0.1f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Mín: R$ %,d".format(minOffer), color = Color.Gray, fontSize = 10.sp)
                            Text("Máx: R$ %,d".format(maxOffer), color = Color.Gray, fontSize = 10.sp)
                        }

                        // Payment Type Options
                        Text("Forma de Pagamento:", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("VISTA" to "À Vista (Dinheiro)", "PARCELADO" to "Parcelado (3x)").forEach { type ->
                                val isSelected = paymentType == type.first
                                Card(
                                    modifier = Modifier.weight(1f).clickable { paymentType = type.first },
                                    colors = CardDefaults.cardColors(containerColor = if (isSelected) AccentLime else Color.White.copy(alpha = 0.05f))
                                ) {
                                    Box(modifier = Modifier.padding(10.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        Text(type.second, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (isSelected) TurfDeepGreen else Color.LightGray)
                                    }
                                }
                            }
                        }

                        // Bonus Checkboxes
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = hasGoalBonus,
                                onCheckedChange = { hasGoalBonus = it },
                                colors = CheckboxDefaults.colors(checkedColor = AccentLime, uncheckedColor = Color.Gray)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Column {
                                Text("Bônus de Gols (+R$ 500k se atingir 15 gols)", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text("Aumenta a aceitação da proposta pelo clube vendedor", color = Color.Gray, fontSize = 10.sp)
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = hasSolidarity,
                                onCheckedChange = { hasSolidarity = it },
                                colors = CheckboxDefaults.colors(checkedColor = AccentLime, uncheckedColor = Color.Gray)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Column {
                                Text("Cláusula de Solidariedade (15% da revenda)", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text("Seller recebe 15% de qualquer transferência futura", color = Color.Gray, fontSize = 10.sp)
                            }
                        }

                        Button(
                            onClick = {
                                isSubmitting = true
                                errorMessage = null
                                viewModel.submitPurchaseOffer(player, offeredPrice, paymentType, hasGoalBonus, hasSolidarity) { result ->
                                    isSubmitting = false
                                    offerResult = result
                                }
                            },
                            enabled = rosterSize < 30 && balance >= offeredPrice && !isSubmitting,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = TurfDeepGreen)
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = TurfDeepGreen)
                            } else {
                                Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("ENVIAR OFERTA", fontWeight = FontWeight.Black, fontSize = 12.sp)
                            }
                        }
                    }
                } else {
                    // Display offerResult nicely
                    offerResult?.let { res ->
                        val cardColor = when (res.status) {
                            "accepted" -> TurfDeepGreen.copy(alpha = 0.3f)
                            "counter" -> AccentGold.copy(alpha = 0.15f)
                            else -> Color.Red.copy(alpha = 0.1f)
                        }
                        val borderColor = when (res.status) {
                            "accepted" -> AccentLime
                            "counter" -> AccentGold
                            else -> Color.Red
                        }

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = cardColor),
                            border = BorderStroke(1.dp, borderColor),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = when (res.status) {
                                        "accepted" -> "OFERTA ACEITA! 🎉"
                                        "counter" -> "CONTRA-PROPOSTA RECEBIDA! 📋"
                                        else -> "OFERTA RECUSADA ❌"
                                    },
                                    color = borderColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black
                                )

                                Text(
                                    text = res.message,
                                    color = Color.White,
                                    fontSize = 12.sp
                                )

                                if (res.status == "accepted") {
                                    Button(
                                        onClick = {
                                            viewModel.buyPlayerAdvanced(player, offeredPrice, paymentType, hasGoalBonus, hasSolidarity)
                                            onDismiss()
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = TurfDeepGreen)
                                    ) {
                                        Text("CONTRATAR ATLETA", fontWeight = FontWeight.Black)
                                    }
                                } else if (res.status == "counter" && res.counterPrice != null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                if (balance >= res.counterPrice) {
                                                    viewModel.buyPlayerAdvanced(player, res.counterPrice, paymentType, hasGoalBonus, hasSolidarity)
                                                    onDismiss()
                                                } else {
                                                    errorMessage = "Saldo bancário insuficiente!"
                                                }
                                            },
                                            enabled = balance >= res.counterPrice,
                                            modifier = Modifier.weight(1.5f),
                                            colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = TurfDeepGreen)
                                        ) {
                                            Text("ACEITAR R$ %,d".format(res.counterPrice), fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                        }

                                        Button(
                                            onClick = {
                                                offerResult = null // let them try a different bid
                                            },
                                            modifier = Modifier.weight(1f),
                                            colors = ButtonDefaults.buttonColors(containerColor = Color.Gray.copy(alpha = 0.2f), contentColor = Color.White)
                                        ) {
                                            Text("RECUSAR/AJUSTAR", fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                        }
                                    }
                                } else {
                                    // declined
                                    Button(
                                        onClick = {
                                            offerResult = null // retry
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = TurfDeepGreen)
                                    ) {
                                        Text("FAZER NOVA OFERTA", fontWeight = FontWeight.Black)
                                    }
                                }
                            }
                        }
                    }
                }

                errorMessage?.let { error ->
                    Text(
                        text = error,
                        color = Color.Red,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
fun PlayerCard(player: Player, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    when (player.position) {
                        "GOL" -> NeonGoldAccent.copy(alpha = 0.25f)
                        "ZAG", "LAT" -> NeonBlueAccent.copy(alpha = 0.25f)
                        "VOL", "MEI" -> NeonGreenAccent.copy(alpha = 0.25f)
                        else -> NeonPurpleAccent.copy(alpha = 0.25f)
                    },
                    Color.Transparent
                )
            )
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Position emblem with custom cyber styling
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        when (player.position) {
                            "GOL" -> NeonGoldAccent.copy(alpha = 0.12f)
                            "ZAG", "LAT" -> NeonBlueAccent.copy(alpha = 0.12f)
                            "VOL", "MEI" -> NeonGreenAccent.copy(alpha = 0.12f)
                            else -> NeonPurpleAccent.copy(alpha = 0.12f)
                        },
                        RoundedCornerShape(10.dp)
                    )
                    .border(
                        1.2.dp,
                        when (player.position) {
                            "GOL" -> NeonGoldAccent
                            "ZAG", "LAT" -> NeonBlueAccent
                            "VOL", "MEI" -> NeonGreenAccent
                            else -> NeonPurpleAccent
                        },
                        RoundedCornerShape(10.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    player.position,
                    fontWeight = FontWeight.Black,
                    fontSize = 11.sp,
                    color = when (player.position) {
                        "GOL" -> NeonGoldAccent
                        "ZAG", "LAT" -> NeonBlueAccent
                        "VOL", "MEI" -> NeonGreenAccent
                        else -> NeonPurpleAccent
                    }
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            // Player description
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        player.name,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (player.isStarter) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = AccentLime.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, AccentLime.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "TITULAR",
                                color = AccentLime,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (player.injuryWeeksRemaining > 0) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = NeonRedAccent.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, NeonRedAccent.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "🩹 ${player.injuryWeeksRemaining}s",
                                color = NeonRedAccent,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (player.suspensionWeeksRemaining > 0) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = NeonRedAccent.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, NeonRedAccent.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "🟥 SUSP",
                                color = NeonRedAccent,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    } else if (player.yellowCardsAccumulated > 0) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = NeonGoldAccent.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, NeonGoldAccent.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "🟨".repeat(player.yellowCardsAccumulated),
                                color = NeonGoldAccent,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${player.age} anos", color = Color.White.copy(alpha = 0.5f), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Salário: R$ %,d".format(player.salary), color = Color.White.copy(alpha = 0.5f), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }

            // Stats columns - styled to be clean and legible
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(44.dp)) {
                Text("FOR", color = Color.White.copy(alpha = 0.4f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text("${player.force}", color = AccentGold, fontSize = 16.sp, fontWeight = FontWeight.Black)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(44.dp)) {
                Text("ENE", color = Color.White.copy(alpha = 0.4f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text("${player.energy}%", color = if (player.energy > 60) NeonGreenAccent else NeonRedAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(44.dp)) {
                Text("MOR", color = Color.White.copy(alpha = 0.4f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text("${player.moral}", color = AccentLime, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun StatBar(label: String, hVal: String, aVal: String, hProgress: Float) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(hVal, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text(label, color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Text(aVal, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(2.dp))
        ) {
            val coercedH = hProgress.coerceIn(0.01f, 0.99f)
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .weight(coercedH)
                    .background(AccentLime, RoundedCornerShape(topStart = 2.dp, bottomStart = 2.dp))
            )
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .weight(1f - coercedH)
                    .background(AccentGold, RoundedCornerShape(topEnd = 2.dp, bottomEnd = 2.dp))
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JsonImportDialog(
    viewModel: GameViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var jsonInputText by remember { mutableStateOf("") }
    var replaceRoster by remember { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(false) }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var isSuccess by remember { mutableStateOf(false) }

    // Step 1: Input / File, Step 2: Selection Preview
    var currentStep by remember { mutableStateOf(1) }
    var parsedResult by remember { mutableStateOf<ParsedJsonResult?>(null) }

    // Destination Mode: GLOBAL_DATABASE or MY_TEAM
    var destinationMode by remember { mutableStateOf(GameViewModel.ImportDestinationMode.GLOBAL_DATABASE) }

    // Fast Selection State
    var isAllSelected by remember { mutableStateOf(true) }
    val unselectedPlayerIds = remember { mutableStateListOf<Long>() }
    val selectedPlayerIds = remember { mutableStateListOf<Long>() }

    // Filtering State
    var searchQuery by remember { mutableStateOf("") }
    var selectedTeamFilter by remember { mutableStateOf<Long?>(null) }

    val playerTeam by viewModel.playerTeam.collectAsStateWithLifecycle()
    val myTeamName = playerTeam?.name ?: "Meu Time (Cruzeiro)"

    fun handleJsonContent(content: String) {
        if (content.isBlank()) {
            resultMessage = "O conteúdo JSON está vazio."
            isSuccess = false
            return
        }
        isProcessing = true
        resultMessage = "Analisando dados do JSON..."
        
        scope.launch(Dispatchers.IO) {
            try {
                val parser = PlayerDataParser()
                val result = parser.parseFullDatabase(content)
                withContext(Dispatchers.Main) {
                    isProcessing = false
                    if (result.players.isEmpty() && result.teams.isEmpty()) {
                        resultMessage = "Nenhum jogador ou time válido foi encontrado no JSON."
                        isSuccess = false
                    } else {
                        parsedResult = result
                        isAllSelected = true
                        unselectedPlayerIds.clear()
                        selectedPlayerIds.clear()
                        currentStep = 2
                        resultMessage = null
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    isProcessing = false
                    resultMessage = "Erro ao ler JSON: ${e.localizedMessage}"
                    isSuccess = false
                }
            }
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            isProcessing = true
            resultMessage = "Analisando arquivo JSON..."
            scope.launch(Dispatchers.IO) {
                try {
                    val result = context.contentResolver.openInputStream(uri)?.use { inputStream ->
                        PlayerDataParser().parseFullDatabaseStream(inputStream)
                    }
                    withContext(Dispatchers.Main) {
                        isProcessing = false
                        if (result == null || (result.players.isEmpty() && result.teams.isEmpty())) {
                            resultMessage = "Nenhum jogador ou time válido foi encontrado no JSON."
                            isSuccess = false
                        } else {
                            parsedResult = result
                            isAllSelected = true
                            unselectedPlayerIds.clear()
                            selectedPlayerIds.clear()
                            currentStep = 2
                            resultMessage = null
                        }
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        isProcessing = false
                        resultMessage = "Erro ao abrir arquivo: ${e.localizedMessage}"
                        isSuccess = false
                    }
                }
            }
        }
    }

    val sampleJson = """
{
  "players": [
    {
      "name": "Neymar Jr",
      "age": 32,
      "nationality": "Brasil",
      "position": "MEI",
      "force": 89,
      "salary": 150000,
      "team_id": 1,
      "attributes": {
        "finishing": 88,
        "passing": 90,
        "pace": 85,
        "strength": 65,
        "vision": 92,
        "defense": 40
      }
    },
    {
      "name": "Endrick",
      "age": 18,
      "nationality": "Brasil",
      "position": "ATA",
      "force": 80,
      "salary": 40000,
      "team_id": 0,
      "attributes": {
        "finishing": 83,
        "passing": 72,
        "pace": 88,
        "strength": 80,
        "vision": 75,
        "defense": 30
      }
    }
  ]
}
    """.trimIndent()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurfaceDark,
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.FileUpload,
                        contentDescription = null,
                        tint = AccentLime,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (currentStep == 1) "Importar Dados (JSON)" else "Seleção e Pré-visualização",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                }

                if (currentStep == 2) {
                    Surface(
                        color = AccentLime.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "ETAPA 2/2",
                            color = AccentLime,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        },
        text = {
            if (currentStep == 1) {
                // Step 1: Input / File Upload
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Carregue um arquivo .JSON do seu dispositivo ou cole o código JSON abaixo para analisar e selecionar o que deseja importar.",
                        fontSize = 12.sp,
                        color = Color.LightGray
                    )

                    Button(
                        onClick = { filePickerLauncher.launch("*/*") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("upload_json_file_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TurfDeepGreen,
                            contentColor = AccentLime
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("📁 Selecionar Arquivo .JSON", fontWeight = FontWeight.Bold)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Divider(modifier = Modifier.weight(1f), color = Color.Gray.copy(alpha = 0.3f))
                        Text(
                            text = " OU COLE ABAIXO ",
                            fontSize = 10.sp,
                            color = Color.Gray,
                            fontWeight = FontWeight.Bold
                        )
                        Divider(modifier = Modifier.weight(1f), color = Color.Gray.copy(alpha = 0.3f))
                    }

                    OutlinedTextField(
                        value = jsonInputText,
                        onValueChange = { jsonInputText = it },
                        label = { Text("Código JSON", color = Color.Gray, fontSize = 12.sp) },
                        placeholder = { Text("Cole aqui o array de jogadores, times ou objeto JSON...", color = Color.DarkGray, fontSize = 11.sp) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .testTag("json_text_input"),
                        textStyle = androidx.compose.ui.text.TextStyle(
                            color = Color.White,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AccentLime,
                            unfocusedBorderColor = Color.Gray.copy(alpha = 0.5f),
                            cursorColor = AccentLime,
                            focusedContainerColor = Color.Black.copy(alpha = 0.3f),
                            unfocusedContainerColor = Color.Black.copy(alpha = 0.3f)
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = {
                                jsonInputText = sampleJson
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = AccentLime)
                        ) {
                            Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Carregar Exemplo JSON", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    resultMessage?.let { msg ->
                        Surface(
                            color = if (isSuccess) TurfDeepGreen.copy(alpha = 0.4f) else Color.Red.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (isSuccess) AccentLime else Color.Red)
                        ) {
                            Text(
                                text = msg,
                                color = if (isSuccess) AccentLime else Color(0xFFFF8888),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            } else {
                // Step 2: Interactive Selection Screen
                val res = parsedResult ?: ParsedJsonResult()
                val allPlayers = res.players
                val allTeams = res.teams

                val filteredPlayers = remember(allPlayers, searchQuery, selectedTeamFilter) {
                    allPlayers.filter { p ->
                        val matchesSearch = searchQuery.isBlank() ||
                                p.name.contains(searchQuery, ignoreCase = true) ||
                                p.nationality.contains(searchQuery, ignoreCase = true)
                        val matchesTeam = selectedTeamFilter == null || p.teamId == selectedTeamFilter
                        matchesSearch && matchesTeam
                    }
                }

                fun isPlayerSelected(p: Player): Boolean {
                    return if (isAllSelected) {
                        !unselectedPlayerIds.contains(p.id)
                    } else {
                        selectedPlayerIds.contains(p.id)
                    }
                }

                fun togglePlayerSelection(p: Player) {
                    if (isAllSelected) {
                        if (unselectedPlayerIds.contains(p.id)) {
                            unselectedPlayerIds.remove(p.id)
                        } else {
                            unselectedPlayerIds.add(p.id)
                        }
                    } else {
                        if (selectedPlayerIds.contains(p.id)) {
                            selectedPlayerIds.remove(p.id)
                        } else {
                            selectedPlayerIds.add(p.id)
                        }
                    }
                }

                val totalSelectedCount = if (isAllSelected) {
                    (allPlayers.size - unselectedPlayerIds.size).coerceAtLeast(0)
                } else {
                    selectedPlayerIds.size
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 480.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Header Stats Summary
                    Surface(
                        color = Color.Black.copy(alpha = 0.3f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "DADOS ENCONTRADOS NO JSON",
                                    color = Color.Gray,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${allPlayers.size} Jogadores | ${allTeams.size} Times",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Surface(
                                color = TurfDeepGreen,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "$totalSelectedCount selecionado(s)",
                                    color = AccentLime,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    // Destination Mode Selector
                    Text(
                        text = "DESTINO DA IMPORTAÇÃO:",
                        color = AccentLime,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { destinationMode = GameViewModel.ImportDestinationMode.GLOBAL_DATABASE },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (destinationMode == GameViewModel.ImportDestinationMode.GLOBAL_DATABASE) TurfDeepGreen else Color.Black.copy(alpha = 0.3f),
                                contentColor = if (destinationMode == GameViewModel.ImportDestinationMode.GLOBAL_DATABASE) AccentLime else Color.Gray
                            ),
                            border = BorderStroke(1.dp, if (destinationMode == GameViewModel.ImportDestinationMode.GLOBAL_DATABASE) AccentLime else Color.Transparent),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(vertical = 6.dp)
                        ) {
                            Text("🌐 Banco Global", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = { destinationMode = GameViewModel.ImportDestinationMode.MY_TEAM },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (destinationMode == GameViewModel.ImportDestinationMode.MY_TEAM) TurfDeepGreen else Color.Black.copy(alpha = 0.3f),
                                contentColor = if (destinationMode == GameViewModel.ImportDestinationMode.MY_TEAM) AccentLime else Color.Gray
                            ),
                            border = BorderStroke(1.dp, if (destinationMode == GameViewModel.ImportDestinationMode.MY_TEAM) AccentLime else Color.Transparent),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(vertical = 6.dp)
                        ) {
                            Text("🛡️ $myTeamName", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }

                    if (destinationMode == GameViewModel.ImportDestinationMode.MY_TEAM) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Checkbox(
                                checked = replaceRoster,
                                onCheckedChange = { replaceRoster = it },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = AccentLime,
                                    checkmarkColor = Color.Black,
                                    uncheckedColor = Color.Gray
                                )
                            )
                            Text(
                                text = "Substituir elenco atual do $myTeamName",
                                color = Color.White,
                                fontSize = 11.sp
                            )
                        }
                    }

                    // Quick Selection Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(
                                onClick = {
                                    isAllSelected = true
                                    unselectedPlayerIds.clear()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("Marcar Todos", fontSize = 10.sp, color = AccentLime, fontWeight = FontWeight.Bold)
                            }

                            TextButton(
                                onClick = {
                                    isAllSelected = false
                                    selectedPlayerIds.clear()
                                    unselectedPlayerIds.clear()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("Desmarcar Todos", fontSize = 10.sp, color = Color.Gray)
                            }
                        }

                        if (allPlayers.any { it.teamId > 0 }) {
                            TextButton(
                                onClick = {
                                    val targetTid = playerTeam?.id ?: 1L
                                    isAllSelected = false
                                    selectedPlayerIds.clear()
                                    unselectedPlayerIds.clear()
                                    allPlayers.filter { it.teamId == targetTid }.forEach {
                                        selectedPlayerIds.add(it.id)
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("Apenas $myTeamName", fontSize = 10.sp, color = AccentGold, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Search Input
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Buscar jogador...", color = Color.Gray, fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = AccentLime, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AccentLime,
                            unfocusedBorderColor = Color.Gray.copy(alpha = 0.4f),
                            focusedContainerColor = Color.Black.copy(alpha = 0.3f),
                            unfocusedContainerColor = Color.Black.copy(alpha = 0.3f),
                            cursorColor = AccentLime
                        ),
                        shape = RoundedCornerShape(8.dp)
                    )

                    // Players List View
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        color = Color.Black.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
                    ) {
                        if (filteredPlayers.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Nenhum jogador encontrado para os filtros.", color = Color.Gray, fontSize = 12.sp)
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                items(
                                    items = filteredPlayers,
                                    key = { p -> p.id }
                                ) { p ->
                                    val checked = isPlayerSelected(p)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (checked) TurfDeepGreen.copy(alpha = 0.25f) else Color.Transparent)
                                            .clickable { togglePlayerSelection(p) }
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Checkbox(
                                            checked = checked,
                                            onCheckedChange = { togglePlayerSelection(p) },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = AccentLime,
                                                checkmarkColor = Color.Black,
                                                uncheckedColor = Color.Gray
                                            ),
                                            modifier = Modifier.size(20.dp)
                                        )

                                        Surface(
                                            color = when (p.position.uppercase()) {
                                                "GOL" -> Color(0xFFD32F2F)
                                                "ZAG", "LAT" -> Color(0xFF1976D2)
                                                "VOL", "MEI" -> Color(0xFF388E3C)
                                                else -> Color(0xFFF57C00)
                                            },
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                text = p.position.uppercase(),
                                                color = Color.White,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                            )
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = p.name,
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = "${p.nationality} • ${p.age} anos • FOR: ${p.force}" +
                                                        if (p.teamId > 0) " • Team ID: ${p.teamId}" else " • Agente Livre",
                                                color = Color.LightGray,
                                                fontSize = 10.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    resultMessage?.let { msg ->
                        Surface(
                            color = if (isSuccess) TurfDeepGreen.copy(alpha = 0.4f) else Color.Red.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (isSuccess) AccentLime else Color.Red)
                        ) {
                            Text(
                                text = msg,
                                color = if (isSuccess) AccentLime else Color(0xFFFF8888),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (currentStep == 1) {
                Button(
                    onClick = { handleJsonContent(jsonInputText) },
                    enabled = !isProcessing && jsonInputText.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentLime,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("submit_json_text_button")
                ) {
                    if (isProcessing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.Black, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text("🔍 Analisar e Selecionar", fontWeight = FontWeight.Bold)
                }
            } else {
                val res = parsedResult ?: ParsedJsonResult()
                val allPlayers = res.players
                val selectedPlayers = remember(allPlayers, isAllSelected, unselectedPlayerIds.size, selectedPlayerIds.size) {
                    if (isAllSelected) {
                        val unsel = unselectedPlayerIds.toSet()
                        allPlayers.filter { !unsel.contains(it.id) }
                    } else {
                        val sel = selectedPlayerIds.toSet()
                        allPlayers.filter { sel.contains(it.id) }
                    }
                }

                Button(
                    onClick = {
                        isProcessing = true
                        resultMessage = "Salvando jogadores..."
                        viewModel.importSelectedData(
                            selectedPlayers = selectedPlayers,
                            selectedTeams = res.teams,
                            destinationMode = destinationMode,
                            replaceExistingRoster = replaceRoster
                        ) { success, count, msg ->
                            isProcessing = false
                            isSuccess = success
                            resultMessage = msg
                            if (success) {
                                scope.launch {
                                    delay(1200)
                                    onDismiss()
                                }
                            }
                        }
                    },
                    enabled = !isProcessing && selectedPlayers.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentLime,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("confirm_import_button")
                ) {
                    if (isProcessing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.Black, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text("✅ Importar (${selectedPlayers.size})", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            if (currentStep == 2) {
                TextButton(
                    onClick = {
                        currentStep = 1
                        resultMessage = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color.Gray)
                ) {
                    Text("← Voltar")
                }
            } else {
                TextButton(
                    onClick = onDismiss,
                    colors = ButtonDefaults.textButtonColors(contentColor = Color.Gray)
                ) {
                    Text("Fechar")
                }
            }
        }
    )
}

@Composable
fun MonthlyEvolutionSummaryModal(
    summaryList: List<com.example.data.PlayerEvolutionResult>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Resumo da Evolução Mensal",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(summaryList) { res ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = if (res.netChange >= 0)
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                            else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${res.player.name} (${res.player.position})",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = if (res.netChange >= 0) "+${res.netChange.toInt()} OVR" else "${res.netChange.toInt()} OVR",
                                    fontWeight = FontWeight.Bold,
                                    color = if (res.netChange >= 0) Color(0xFF2E7D32) else Color.Red,
                                    fontSize = 14.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Força Atual: ${res.player.force} | Potencial: ${res.player.potential}",
                                fontSize = 12.sp,
                                color = Color.Gray
                            )
                            if (res.historyLogs.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Atributos: " + res.historyLogs.joinToString(", ") { "${it.atributo}: ${it.valorAntigo} ➔ ${it.valorNovo}" },
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("dismiss_evolution_summary_button")
            ) {
                Text("OK")
            }
        }
    )
}



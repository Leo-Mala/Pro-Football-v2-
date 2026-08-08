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
import com.example.ui.viewmodel.AppViewModelFactory
import coil.compose.rememberAsyncImagePainter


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

        // Auto Substitutions & Individual Instructions Card
        var autoSubFatigue by remember { mutableStateOf(true) }
        var autoSubYellowCards by remember { mutableStateOf(true) }
        var selectedRoleInstruction by remember { mutableStateOf("Equilibrado") }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Substituições Inteligentes & Instruções", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("Configure automações e postura tática individual para as partidas.", color = Color.Gray, fontSize = 11.sp)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Substituir atletas desgastados (<60% energia)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text("Realiza trocas automáticas de jogadores cansados", color = Color.Gray, fontSize = 10.sp)
                    }
                    Switch(
                        checked = autoSubFatigue,
                        onCheckedChange = { autoSubFatigue = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = TurfDeepGreen, checkedTrackColor = AccentLime)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Proteger amarelados no 2º tempo", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text("Substitui atletas pendurados para evitar expulsões", color = Color.Gray, fontSize = 10.sp)
                    }
                    Switch(
                        checked = autoSubYellowCards,
                        onCheckedChange = { autoSubYellowCards = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = TurfDeepGreen, checkedTrackColor = AccentLime)
                    )
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.1f))

                Text("Instrução Tática do Setor Ofensivo:", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                val instructions = listOf("Equilibrado", "Pressionar Saída", "Contra-Ataque", "Linha Alta")
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    instructions.chunked(2).forEach { rowInstructions ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowInstructions.forEach { inst ->
                                val isSelected = selectedRoleInstruction == inst
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { selectedRoleInstruction = inst },
                                    label = {
                                        Text(
                                            text = inst,
                                            fontSize = 11.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = TurfDeepGreen,
                                        selectedLabelColor = AccentLime,
                                        containerColor = Color.White.copy(alpha = 0.05f),
                                        labelColor = Color.LightGray
                                    )
                                )
                            }
                        }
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

                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .padding(16.dp)
                                            .fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "Velocidade da Simulação em Tempo Real",
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            listOf("Tempo Real", "2x", "4x", "8x").forEach { spd ->
                                                val isSel = (liveMatchSpeed == spd)
                                                Button(
                                                    onClick = { viewModel.changeLiveMatchSpeed(spd) },
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = if (isSel) AccentGold else Color.White.copy(alpha = 0.1f),
                                                        contentColor = if (isSel) TurfDeepGreen else Color.White
                                                    ),
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier.weight(1f),
                                                    contentPadding = PaddingValues(vertical = 6.dp)
                                                ) {
                                                    Text(
                                                        text = if (spd == "Tempo Real") "TR" else spd,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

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


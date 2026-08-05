package com.example.ui.screens

import com.example.ui.viewmodel.*

import com.example.ui.theme.*
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.viewmodel.GameViewModel
import com.example.ui.viewmodel.LeagueSelectionViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeagueSelectionScreen(
    gameViewModel: GameViewModel,
    onBack: () -> Unit,
    selectionViewModel: LeagueSelectionViewModel = viewModel()
) {
    val context = LocalContext.current
    val allLeagues by selectionViewModel.allLeagues.collectAsStateWithLifecycle()
    val selectedLeagues by selectionViewModel.selectedLeagues.collectAsStateWithLifecycle()
    val isLoadingLeagues by selectionViewModel.isLoading.collectAsStateWithLifecycle()

    val isSyncing = gameViewModel.isSyncing.value
    val syncProgress = gameViewModel.syncProgress.value

    var searchQuery by remember { mutableStateOf("") }

    val filteredLeagues = remember(allLeagues, searchQuery) {
        if (searchQuery.isBlank()) {
            allLeagues
        } else {
            allLeagues.filter {
                it.name.contains(searchQuery, ignoreCase = true) ||
                        it.country.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(TurfDeepGreen, TurfPitchDark)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(44.dp)
                        .background(Color.White.copy(alpha = 0.08f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Voltar",
                        tint = Color.White
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column {
                    Text(
                        text = "CONFIGURAR LIGAS",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        color = Color.White,
                        letterSpacing = 1.5.sp
                    )
                    Text(
                        text = "Selecione as ligas que deseja no jogo",
                        fontSize = 12.sp,
                        color = AccentLime,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .testTag("league_search_input"),
                placeholder = { Text("Buscar liga ou país...", color = Color.White.copy(alpha = 0.5f)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = AccentLime) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AccentLime,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                    focusedContainerColor = CardSurfaceDark,
                    unfocusedContainerColor = CardSurfaceDark,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                shape = RoundedCornerShape(14.dp),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Leagues List
            if (isLoadingLeagues) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = AccentLime)
                }
            } else if (filteredLeagues.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.SportsSoccer,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.2f),
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Nenhuma liga encontrada",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 140.dp)
                ) {
                    items(filteredLeagues, key = { it.id }) { league ->
                        val isSelected = selectedLeagues.contains(league.name)
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectionViewModel.toggleLeague(league.name) },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) CardSurfaceDark else CardSurfaceDark.copy(alpha = 0.4f)
                            ),
                            border = BorderStroke(
                                width = 1.2.dp,
                                color = if (isSelected) AccentLime.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.1f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = league.name,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = league.country,
                                        color = if (isSelected) AccentLime else Color.White.copy(alpha = 0.5f),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { selectionViewModel.toggleLeague(league.name) },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = AccentLime,
                                        uncheckedColor = Color.White.copy(alpha = 0.4f),
                                        checkmarkColor = TurfPitchDark
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating Bottom Actions Panel with dynamic glass glow
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, TurfPitchDark.copy(alpha = 0.95f), TurfPitchDark)
                    )
                )
                .padding(24.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Button 1: Save Selection
                Button(
                    onClick = {
                        selectionViewModel.saveSelection()
                        Toast.makeText(context, "Configurações salvas!", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_selection_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentGold,
                        contentColor = TurfPitchDark
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(imageVector = Icons.Default.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("SALVAR SELEÇÃO", fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 0.5.sp)
                }

                // Button 2: Sync Now (Sincronizar Agora)
                Button(
                    onClick = {
                        selectionViewModel.saveSelection()
                        val selected = selectedLeagues
                        if (selected.isEmpty()) {
                            Toast.makeText(context, "Por favor, selecione ao menos uma liga!", Toast.LENGTH_SHORT).show()
                        } else {
                            if (gameViewModel.currentSaveId.value == null) {
                                gameViewModel.selectSaveSlot("1")
                            }
                            gameViewModel.syncMultipleLeagues(selected) { success ->
                                if (success) {
                                    Toast.makeText(context, "Sincronização de ligas concluída!", Toast.LENGTH_LONG).show()
                                } else {
                                    Toast.makeText(context, "Erro ao sincronizar com a API.", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    },
                    enabled = !isSyncing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sync_selected_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentLime,
                        contentColor = TurfPitchDark
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(imageVector = Icons.Default.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("SINCRONIZAR AGORA", fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 0.5.sp)
                }
            }
        }

        // Full Screen syncing indicator dialog
        if (isSyncing) {
            Dialog(onDismissRequest = {}) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CardSurfaceDark),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.5.dp, AccentLime),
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
                            color = AccentLime,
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

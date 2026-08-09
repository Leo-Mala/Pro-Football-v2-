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
import coil.compose.rememberAsyncImagePainter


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
                    items(incomingOffers, key = { it.id }) { offer ->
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
                    items(availablePlayers, key = { it.id }) { player ->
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

                HorizontalDivider(color = Color.White.copy(alpha = 0.1f))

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

                HorizontalDivider(color = Color.White.copy(alpha = 0.1f))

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

                            val downPaymentReq = offeredPrice / com.example.usecase.ProcessTransfersUseCase.INSTALLMENT_COUNT
                            val reqBalance = if (paymentType == "PARCELADO") downPaymentReq else offeredPrice
                            Button(
                                onClick = {
                                    isSubmitting = true
                                    errorMessage = null
                                    viewModel.submitPurchaseOffer(player, offeredPrice, paymentType, hasGoalBonus, hasSolidarity) { result ->
                                        isSubmitting = false
                                        offerResult = result
                                    }
                                },
                                enabled = rosterSize < 30 && balance >= reqBalance && !isSubmitting,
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


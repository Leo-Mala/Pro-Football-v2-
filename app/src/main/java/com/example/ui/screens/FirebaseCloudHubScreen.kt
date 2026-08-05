package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.FirebaseCloudLog
import com.example.data.FirebaseService
import com.example.ui.theme.*
import com.example.ui.viewmodel.GameViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FirebaseCloudHubScreen(
    gameViewModel: GameViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val firebaseService = remember { FirebaseService.getInstance(context) }

    val currentUser by firebaseService.currentUser.collectAsStateWithLifecycle()
    val simulatedUserEmail by firebaseService.simulatedUserEmail.collectAsStateWithLifecycle()
    val fcmToken by firebaseService.fcmToken.collectAsStateWithLifecycle()
    val logs by firebaseService.logs.collectAsStateWithLifecycle()
    val cloudSaves by firebaseService.cloudSaves.collectAsStateWithLifecycle()
    val isSyncing by firebaseService.isSyncing.collectAsStateWithLifecycle()

    val gameSave by gameViewModel.gameSave.collectAsStateWithLifecycle()
    val playerTeam by gameViewModel.playerTeam.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(0) }
    val tabTitles = listOf("Auth", "Firestore", "FCM Push", "Analytics & Erros", "Firebase AI")

    // Auth Form state
    var emailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }

    // AI Analysis state
    var aiReportText by remember { mutableStateOf<String?>(null) }
    var isGeneratingAi by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Central Firebase Cloud",
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            fontSize = 18.sp
                        )
                        Text(
                            text = "Serviços em Nuvem & IA Vertex AI",
                            fontSize = 12.sp,
                            color = Color.LightGray
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = TurfPitchDark
                )
            )
        },
        containerColor = TurfPitchDark
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            // Status Card
            val activeUserText = currentUser?.email
                ?: simulatedUserEmail
                ?: "Visitante (Desconectado)"

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF1E293B)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .border(1.dp, Color(0xFF334155), RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier
                        .padding(12.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(
                                color = if (currentUser != null || simulatedUserEmail != null) Color(0xFF22C55E) else Color(0xFFEAB308),
                                shape = CircleShape
                            )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Status da Conta Cloud",
                            fontSize = 11.sp,
                            color = Color.Gray,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = activeUserText,
                            fontSize = 14.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (currentUser != null || simulatedUserEmail != null) {
                        OutlinedButton(
                            onClick = { firebaseService.signOut() },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = Color(0xFFEF4444)
                            ),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Sair", fontSize = 11.sp)
                        }
                    }
                }
            }

            // Scrollable Tabs
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color(0xFF0F172A),
                contentColor = AccentGold,
                edgePadding = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
            ) {
                tabTitles.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            Text(
                                text = title,
                                fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 13.sp
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Tab Content Box
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (selectedTab) {
                    // 0: AUTHENTICATION
                    0 -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            LazyColumn(
                                modifier = Modifier
                                    .padding(16.dp)
                                    .fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                item {
                                    Text(
                                        text = "🔑 Autenticação de Usuários",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Realize login ou cadastro na nuvem para sincronizar seus saves em múltiplos dispositivos.",
                                        fontSize = 12.sp,
                                        color = Color.LightGray
                                    )
                                }

                                item {
                                    OutlinedTextField(
                                        value = emailInput,
                                        onValueChange = { emailInput = it },
                                        label = { Text("E-mail") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = AccentGold,
                                            unfocusedBorderColor = Color.Gray,
                                            focusedTextColor = Color.White,
                                            unfocusedTextColor = Color.White
                                        )
                                    )
                                }

                                item {
                                    OutlinedTextField(
                                        value = passwordInput,
                                        onValueChange = { passwordInput = it },
                                        label = { Text("Senha") },
                                        singleLine = true,
                                        visualTransformation = PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = AccentGold,
                                            unfocusedBorderColor = Color.Gray,
                                            focusedTextColor = Color.White,
                                            unfocusedTextColor = Color.White
                                        )
                                    )
                                }

                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                if (emailInput.isBlank() || passwordInput.isBlank()) {
                                                    Toast.makeText(context, "Preencha e-mail e senha", Toast.LENGTH_SHORT).show()
                                                    return@Button
                                                }
                                                scope.launch {
                                                    val res = firebaseService.signInWithEmail(emailInput, passwordInput)
                                                    if (res.isSuccess) {
                                                        Toast.makeText(context, res.getOrNull(), Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        Toast.makeText(context, res.exceptionOrNull()?.message, Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            },
                                            modifier = Modifier.weight(1f),
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A))
                                        ) {
                                            Text("Entrar", color = Color.White)
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                if (emailInput.isBlank() || passwordInput.isBlank()) {
                                                    Toast.makeText(context, "Preencha e-mail e senha", Toast.LENGTH_SHORT).show()
                                                    return@OutlinedButton
                                                }
                                                scope.launch {
                                                    val res = firebaseService.signUpWithEmail(emailInput, passwordInput)
                                                    if (res.isSuccess) {
                                                        Toast.makeText(context, res.getOrNull(), Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        Toast.makeText(context, res.exceptionOrNull()?.message, Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            },
                                            modifier = Modifier.weight(1f),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                                        ) {
                                            Text("Cadastrar")
                                        }
                                    }
                                }

                                item {
                                    HorizontalDivider(color = Color(0xFF334155), modifier = Modifier.padding(vertical = 8.dp))
                                }

                                item {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                val res = firebaseService.signInAnonymously()
                                                Toast.makeText(context, res.getOrNull() ?: "Login Anônimo Ativo", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF475569))
                                    ) {
                                        Icon(Icons.Filled.PersonOutline, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Entrar Anonimamente em 1 Clique")
                                    }
                                }
                            }
                        }
                    }

                    // 1: FIRESTORE CLOUD DATABASE
                    1 -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            LazyColumn(
                                modifier = Modifier
                                    .padding(16.dp)
                                    .fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                item {
                                    Text(
                                        text = "☁️ Banco de Dados na Nuvem (Firestore)",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Sincronização e backup de carreira na nuvem do Firebase.",
                                        fontSize = 12.sp,
                                        color = Color.LightGray
                                    )
                                }

                                item {
                                    Button(
                                        onClick = {
                                            if (gameSave == null) {
                                                Toast.makeText(context, "Nenhum save ativo no momento", Toast.LENGTH_SHORT).show()
                                                return@Button
                                            }
                                            val save = gameSave!!
                                            val teamName = playerTeam?.name ?: "Time do Usuário"
                                            val jsonStr = "{\"teamName\":\"$teamName\",\"year\":${save.currentSeason}}"
                                            scope.launch {
                                                val res = firebaseService.syncSaveToFirestore(
                                                    saveId = save.id,
                                                    teamName = teamName,
                                                    coachName = save.coachName,
                                                    seasonYear = save.currentSeason,
                                                    saveJson = jsonStr
                                                )
                                                Toast.makeText(context, res.getOrNull() ?: "Backup Concluído!", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        enabled = !isSyncing,
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A))
                                    ) {
                                        if (isSyncing) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Sincronizando com Firestore...")
                                        } else {
                                            Icon(Icons.Filled.CloudUpload, contentDescription = null)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Sincronizar Save Ativo para Nuvem")
                                        }
                                    }
                                }

                                item {
                                    Text(
                                        text = "Saves Sincronizados na Nuvem:",
                                        fontWeight = FontWeight.Bold,
                                        color = AccentGold,
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(top = 8.dp)
                                    )
                                }

                                if (cloudSaves.isEmpty()) {
                                    item {
                                        Text(
                                            text = "Nenhum save enviado para o Firestore ainda.",
                                            fontSize = 12.sp,
                                            color = Color.Gray
                                        )
                                    }
                                } else {
                                    items(cloudSaves) { meta ->
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Filled.CloudDone, contentDescription = null, tint = Color(0xFF22C55E))
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(meta.teamName, fontWeight = FontWeight.Bold, color = Color.White)
                                                    Text("Técnico: ${meta.coachName} • Ano: ${meta.seasonYear}", fontSize = 11.sp, color = Color.LightGray)
                                                    Text("Última Sincronização: ${meta.lastUpdated}", fontSize = 10.sp, color = Color.Gray)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2: PUSH NOTIFICATIONS (FCM)
                    2 -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            LazyColumn(
                                modifier = Modifier
                                    .padding(16.dp)
                                    .fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                item {
                                    Text(
                                        text = "🔔 Notificações Push (FCM)",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Firebase Cloud Messaging para envio e recebimento de alertas de jogos e transferências.",
                                        fontSize = 12.sp,
                                        color = Color.LightGray
                                    )
                                }

                                item {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text("Token FCM Único do Dispositivo:", fontSize = 11.sp, color = Color.Gray)
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = fcmToken,
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = Color(0xFF38BDF8)
                                            )
                                        }
                                    }
                                }

                                item {
                                    Button(
                                        onClick = {
                                            val team = playerTeam?.name ?: "Meu Clube"
                                            firebaseService.subscribeToMatchAlerts(team)
                                            Toast.makeText(context, "Inscrito no tópico de push: $team", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB))
                                    ) {
                                        Icon(Icons.Filled.NotificationsActive, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Ativar Alertas Push do Clube Ativo")
                                    }
                                }

                                item {
                                    OutlinedButton(
                                        onClick = {
                                            firebaseService.addLog("FCM", "🔔 Notificação Push Recebida: 'GOL DO SEU TIME! Rodada do Brasileirão'")
                                            Toast.makeText(context, "Notificação de Teste enviada via FCM!", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                                    ) {
                                        Text("Simular Alerta de Gol Push")
                                    }
                                }
                            }
                        }
                    }

                    // 3: ANALYTICS & CRASHLYTICS
                    3 -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            LazyColumn(
                                modifier = Modifier
                                    .padding(16.dp)
                                    .fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                item {
                                    Text(
                                        text = "📊 Analytics & Crashlytics",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Monitoramento de métricas, eventos de jogabilidade e prevenção de travamentos.",
                                        fontSize = 12.sp,
                                        color = Color.LightGray
                                    )
                                }

                                item {
                                    Button(
                                        onClick = {
                                            firebaseService.logEvent(
                                                "match_simulated_click",
                                                mapOf("season" to (gameSave?.currentSeason ?: 2026), "screen" to "cloud_hub")
                                            )
                                            Toast.makeText(context, "Evento registrado no Firebase Analytics!", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706))
                                    ) {
                                        Icon(Icons.Filled.Analytics, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Registrar Evento de Analytics")
                                    }
                                }

                                item {
                                    Button(
                                        onClick = {
                                            firebaseService.simulateAndReportException("Erro de teste manual no Crashlytics")
                                            Toast.makeText(context, "Erro registrado e enviado ao Crashlytics!", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                                    ) {
                                        Icon(Icons.Filled.BugReport, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Enviar Relatório de Erro para Crashlytics")
                                    }
                                }
                            }
                        }
                    }

                    // 4: FIREBASE AI / VERTEX AI
                    4 -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            LazyColumn(
                                modifier = Modifier
                                    .padding(16.dp)
                                    .fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                item {
                                    Text(
                                        text = "🤖 Inteligência Artificial (Firebase / Vertex AI)",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Relatórios táticos, análise de elenco e scout inteligente powered by Gemini / Vertex AI.",
                                        fontSize = 12.sp,
                                        color = Color.LightGray
                                    )
                                }

                                item {
                                    Button(
                                        onClick = {
                                            val teamName = playerTeam?.name ?: "Time do Usuário"
                                            isGeneratingAi = true
                                            scope.launch {
                                                val report = firebaseService.generateAiMatchReport(
                                                    homeTeam = teamName,
                                                    awayTeam = "Rival Direto",
                                                    homeScore = 2,
                                                    awayScore = 1,
                                                    userTeam = teamName
                                                )
                                                aiReportText = report
                                                isGeneratingAi = false
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        enabled = !isGeneratingAi,
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF9333EA))
                                    ) {
                                        if (isGeneratingAi) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Gerando relatório com IA...")
                                        } else {
                                            Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Gerar Análise Tática por IA")
                                        }
                                    }
                                }

                                if (aiReportText != null) {
                                    item {
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(14.dp)) {
                                                Text(
                                                    text = aiReportText!!,
                                                    fontSize = 12.sp,
                                                    color = Color(0xFFE2E8F0),
                                                    fontFamily = FontFamily.Monospace,
                                                    lineHeight = 18.sp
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

            Spacer(modifier = Modifier.height(12.dp))

            // Live Firebase Terminal / Console Logs
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .border(1.dp, Color(0xFF334155), RoundedCornerShape(8.dp))
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Terminal,
                            contentDescription = null,
                            tint = AccentGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Console do Firebase em Tempo Real",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentGold
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        items(logs) { log ->
                            Text(
                                text = "[${log.timestamp}] [${log.category}] ${log.message}",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = if (log.isError) Color(0xFFF87171) else Color(0xFF4ADE80)
                            )
                        }
                    }
                }
            }
        }
    }
}

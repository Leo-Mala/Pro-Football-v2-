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
                HorizontalDivider(color = Color.Gray.copy(alpha = 0.2f))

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
                        HorizontalDivider(modifier = Modifier.weight(1f), color = Color.Gray.copy(alpha = 0.3f))
                        Text(
                            text = " OU COLE ABAIXO ",
                            fontSize = 10.sp,
                            color = Color.Gray,
                            fontWeight = FontWeight.Bold
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f), color = Color.Gray.copy(alpha = 0.3f))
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


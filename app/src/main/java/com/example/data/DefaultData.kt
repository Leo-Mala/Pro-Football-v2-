package com.example.data

import kotlin.random.Random

object DefaultData {
    data class TeamTemplate(
        val name: String,
        val city: String,
        val state: String,
        val division: Int, // 1 to 4
        val rating: Int, // 1 to 100
        val stadium: String
    )

    data class CountryData(
        val continent: String,
        val firstNames: List<String>,
        val lastNames: List<String>,
        val teams: List<TeamTemplate>
    )

    val originalMap = mapOf(
        "Brasil" to CountryData(
            continent = "América do Sul",
            firstNames = listOf("Gabriel", "Lucas", "Pedro", "Marcos", "Bruno", "Matheus", "Rafael", "Diego", "Gustavo", "Felipe", "Thiago", "Vinícius", "Rodrigo", "Eduardo", "Igor", "João", "Arthur", "Guilherme"),
            lastNames = listOf("Silva", "Santos", "Souza", "Oliveira", "Pereira", "Rodrigues", "Almeida", "Nascimento", "Lima", "Araújo", "Costa", "Gomes", "Martins", "Barbosa", "Rocha", "Melo"),
            teams = listOf(
                // Série A (20)
                TeamTemplate("Athletico-PR", "Curitiba", "PR", 1, 79, "Ligga Arena"),
                TeamTemplate("Atlético-MG", "Belo Horizonte", "MG", 1, 83, "Arena MRV"),
                TeamTemplate("Bahia", "Salvador", "BA", 1, 79, "Arena Fonte Nova"),
                TeamTemplate("Botafogo", "Rio de Janeiro", "RJ", 1, 83, "Nilton Santos"),
                TeamTemplate("Chapecoense", "Chapecó", "SC", 1, 74, "Arena Condá"),
                TeamTemplate("Corinthians", "São Paulo", "SP", 1, 78, "Neo Química Arena"),
                TeamTemplate("Coritiba", "Curitiba", "PR", 1, 75, "Couto Pereira"),
                TeamTemplate("Cruzeiro", "Belo Horizonte", "MG", 1, 81, "Mineirão"),
                TeamTemplate("Flamengo", "Rio de Janeiro", "RJ", 1, 86, "Maracanã"),
                TeamTemplate("Fluminense", "Rio de Janeiro", "RJ", 1, 80, "Maracanã"),
                TeamTemplate("Grêmio", "Porto Alegre", "RS", 1, 80, "Arena do Grêmio"),
                TeamTemplate("Internacional", "Porto Alegre", "RS", 1, 80, "Beira-Rio"),
                TeamTemplate("Mirassol", "Mirassol", "SP", 1, 75, "Maião"),
                TeamTemplate("Palmeiras", "São Paulo", "SP", 1, 85, "Allianz Parque"),
                TeamTemplate("Bragantino", "Bragança Paulista", "SP", 1, 77, "Nabi Abi Chedid"),
                TeamTemplate("Remo", "Belém", "PA", 1, 74, "Baenão"),
                TeamTemplate("Santos", "Santos", "SP", 1, 77, "Vila Belmiro"),
                TeamTemplate("São Paulo", "São Paulo", "SP", 1, 82, "Morumbis"),
                TeamTemplate("Vasco", "Rio de Janeiro", "RJ", 1, 78, "São Januário"),
                TeamTemplate("Vitória", "Salvador", "BA", 1, 76, "Barradão"),

                // Série B (20)
                TeamTemplate("América-MG", "Belo Horizonte", "MG", 2, 71, "Independência"),
                TeamTemplate("Athletic Club", "São João del Rei", "MG", 2, 66, "Arena Unimed"),
                TeamTemplate("Atlético-GO", "Goiânia", "GO", 2, 72, "Antônio Accioly"),
                TeamTemplate("Avaí", "Florianópolis", "SC", 2, 68, "Ressacada"),
                TeamTemplate("Botafogo-SP", "Ribeirão Preto", "SP", 2, 67, "Santa Cruz"),
                TeamTemplate("Ceará", "Fortaleza", "CE", 2, 71, "Castelão"),
                TeamTemplate("CRB", "Maceió", "AL", 2, 67, "Rei Pelé"),
                TeamTemplate("Criciúma", "Criciúma", "SC", 2, 72, "Heriberto Hülse"),
                TeamTemplate("Cuiabá", "Cuiabá", "MT", 2, 73, "Arena Pantanal"),
                TeamTemplate("Fortaleza", "Fortaleza", "CE", 2, 75, "Castelão"),
                TeamTemplate("Goiás", "Goiânia", "GO", 2, 70, "Serrinha"),
                TeamTemplate("Juventude", "Caxias do Sul", "RS", 2, 73, "Alfredo Jaconi"),
                TeamTemplate("Londrina", "Londrina", "PR", 2, 66, "Estádio do Café"),
                TeamTemplate("Náutico", "Recife", "PE", 2, 65, "Aflitos"),
                TeamTemplate("Novorizontino", "Novo Horizonte", "SP", 2, 69, "Jorge Biasi"),
                TeamTemplate("Operário-PR", "Ponta Grossa", "PR", 2, 68, "Germano Krüger"),
                TeamTemplate("Ponte Preta", "Campinas", "SP", 2, 67, "Moisés Lucarelli"),
                TeamTemplate("São Bernardo", "São Bernardo do Campo", "SP", 2, 66, "Primeiro de Maio"),
                TeamTemplate("Sport", "Recife", "PE", 2, 71, "Ilha do Retiro"),
                TeamTemplate("Vila Nova", "Goiânia", "GO", 2, 67, "OBA"),

                // Série C (20)
                TeamTemplate("Amazonas", "Manaus", "AM", 3, 64, "Arena da Amazônia"),
                TeamTemplate("Anápolis", "Anápolis", "GO", 3, 57, "Jonas Duarte"),
                TeamTemplate("Barra-SC", "Balneário Camboriú", "SC", 3, 56, "Gigantão das Avenidas"),
                TeamTemplate("Botafogo-PB", "João Pessoa", "PB", 3, 61, "Almeidão"),
                TeamTemplate("Brusque", "Brusque", "SC", 3, 63, "Augusto Bauer"),
                TeamTemplate("Caxias", "Caxias do Sul", "RS", 3, 60, "Centenário"),
                TeamTemplate("Confiança", "Aracaju", "SE", 3, 59, "Batistão"),
                TeamTemplate("Ferroviária", "Araraquara", "SP", 3, 59, "Fonte Luminosa"),
                TeamTemplate("Figueirense", "Florianópolis", "SC", 3, 61, "Orlando Scarpelli"),
                TeamTemplate("Floresta", "Fortaleza", "CE", 3, 56, "Presidente Vargas"),
                TeamTemplate("Guarani", "Campinas", "SP", 3, 62, "Brinco de Ouro"),
                TeamTemplate("Inter de Limeira", "Limeira", "SP", 3, 58, "Major Levy Sobrinho"),
                TeamTemplate("Itabaiana", "Itabaiana", "SE", 3, 57, "Mendonção"),
                TeamTemplate("Ituano", "Itu", "SP", 3, 62, "Novelli Júnior"),
                TeamTemplate("Maranhão", "São Luís", "MA", 3, 57, "Castelão"),
                TeamTemplate("Maringá", "Maringá", "PR", 3, 58, "Willie Davids"),
                TeamTemplate("Paysandu", "Belém", "PA", 3, 64, "Curuzu"),
                TeamTemplate("Santa Cruz", "Recife", "PE", 3, 58, "Arruda"),
                TeamTemplate("Volta Redonda", "Volta Redonda", "RJ", 3, 62, "Raulino de Oliveira"),
                TeamTemplate("Ypiranga-RS", "Erechim", "RS", 3, 60, "Colosso da Lagoa"),

                // Série D (96)
                TeamTemplate("Independência", "Rio Branco", "AC", 4, 48, "Florestão"),
                TeamTemplate("Humaitá", "Porto Acre", "AC", 4, 47, "Florestão"),
                TeamTemplate("Galvez", "Rio Branco", "AC", 4, 48, "Arena da Floresta"),
                TeamTemplate("CSA", "Maceió", "AL", 4, 55, "Rei Pelé"),
                TeamTemplate("ASA", "Arapiraca", "AL", 4, 52, "Coaracy da Mata"),
                TeamTemplate("CSE", "Palmeira dos Índios", "AL", 4, 50, "Juca Sampaio"),
                TeamTemplate("Trem", "Macapá", "AP", 4, 48, "Zerão"),
                TeamTemplate("Oratório", "Macapá", "AP", 4, 47, "Zerão"),
                TeamTemplate("Nacional", "Manaus", "AM", 4, 50, "Ismael Benigno"),
                TeamTemplate("Manaus", "Manaus", "AM", 4, 53, "Arena da Amazônia"),
                TeamTemplate("Atlético-BA", "Alagoinhas", "BA", 4, 49, "Carneirão"),
                TeamTemplate("Jacuipense", "Riachão do Jacuípe", "BA", 4, 51, "Valfredão"),
                TeamTemplate("Juazeirense", "Juazeiro", "BA", 4, 50, "Adauto Moraes"),
                TeamTemplate("Porto", "Porto Seguro", "BA", 4, 47, "Agnaldo Bento"),
                TeamTemplate("Tirol", "Fortaleza", "CE", 4, 47, "Presidente Vargas"),
                TeamTemplate("Ferroviário", "Fortaleza", "CE", 4, 53, "Elzir Cabral"),
                TeamTemplate("Maracanã", "Maracanaú", "CE", 4, 49, "Almir Diniz"),
                TeamTemplate("Iguatu", "Iguatu", "CE", 4, 50, "Morenão"),
                TeamTemplate("Atlético-CE", "Fortaleza", "CE", 4, 48, "Presidente Vargas"),
                TeamTemplate("Capital", "Paranoá", "DF", 4, 50, "JK"),
                TeamTemplate("Gama", "Gama", "DF", 4, 51, "Bezerrão"),
                TeamTemplate("Ceilândia", "Ceilândia", "DF", 4, 49, "Abadião"),
                TeamTemplate("Brasiliense", "Taguatinga", "DF", 4, 53, "Serejão"),
                TeamTemplate("Rio Branco-ES", "Vitória", "ES", 4, 49, "Kléber Andrade"),
                TeamTemplate("Vitória-ES", "Vitória", "ES", 4, 49, "Salvador Costa"),
                TeamTemplate("Real Noroeste", "Águia Branca", "ES", 4, 50, "José Olímpio da Rocha"),
                TeamTemplate("Aparecidense", "Aparecida de Goiânia", "GO", 4, 54, "Aníbal de Toledo"),
                TeamTemplate("Goiatuba", "Goiatuba", "GO", 4, 48, "Divino Garcia"),
                TeamTemplate("CRAC", "Catalão", "GO", 4, 50, "Genervino da Fonseca"),
                TeamTemplate("ABECAT", "Ouvidor", "GO", 4, 47, "Luiz Benedito"),
                TeamTemplate("Inhumas", "Inhumas", "GO", 4, 47, "Zico Brandão"),
                TeamTemplate("Sampaio Corrêa", "São Luís", "MA", 4, 55, "Castelão"),
                TeamTemplate("Imperatriz", "Imperatriz", "MA", 4, 49, "Frei Epifânio"),
                TeamTemplate("Moto Club", "São Luís", "MA", 4, 50, "Nhozinho Santos"),
                TeamTemplate("Iape", "São Luís", "MA", 4, 47, "Nhozinho Santos"),
                TeamTemplate("Luverdense", "Lucas do Rio Verde", "MT", 4, 51, "Passo das Emas"),
                TeamTemplate("Primavera", "Primavera do Leste", "MT", 4, 48, "Cerradão"),
                TeamTemplate("Operário VG", "Várzea Grande", "MT", 4, 49, "Dito Souza"),
                TeamTemplate("União Rondonópolis", "Rondonópolis", "MT", 4, 51, "Luthero Lopes"),
                TeamTemplate("Mixto", "Cuiabá", "MT", 4, 50, "Dutrinha"),
                TeamTemplate("Operário-MS", "Campo Grande", "MS", 4, 49, "Morenão"),
                TeamTemplate("Ivinhema", "Ivinhema", "MS", 4, 47, "Saraivão"),
                TeamTemplate("Tombense", "Tombos", "MG", 4, 54, "Almeidão"),
                TeamTemplate("Betim", "Betim", "MG", 4, 49, "Arena Vera Cruz"),
                TeamTemplate("Democrata GV", "Governador Valadares", "MG", 4, 48, "Mamudão"),
                TeamTemplate("Pouso Alegre", "Pouso Alegre", "MG", 4, 50, "Manduzão"),
                TeamTemplate("Uberlândia", "Uberlândia", "MG", 4, 49, "Parque do Sabiá"),
                TeamTemplate("Tuna Luso", "Belém", "PA", 4, 49, "Souza"),
                TeamTemplate("Águia de Marabá", "Marabá", "PA", 4, 50, "Zinho Oliveira"),
                TeamTemplate("Sousa", "Sousa", "PB", 4, 50, "Marizão"),
                TeamTemplate("Treze", "Campina Grande", "PB", 4, 51, "Amigão"),
                TeamTemplate("Serra Branca", "Serra Branca", "PB", 4, 48, "Amigão"),
                TeamTemplate("FC Cascavel", "Cascavel", "PR", 4, 49, "Olímpico Regional"),
                TeamTemplate("Azuriz", "Marmeleiro", "PR", 4, 49, "Os Pioneers"),
                TeamTemplate("São Joseense", "São José dos Pinhais", "PR", 4, 48, "Pinhão"),
                TeamTemplate("Cianorte", "Cianorte", "PR", 4, 50, "Albino Turbay"),
                TeamTemplate("Paraná", "Curitiba", "PR", 4, 49, "Durival Britto"),
                TeamTemplate("Retrô", "Camaragibe", "PE", 4, 51, "Arena Pernambuco"),
                TeamTemplate("Central", "Caruaru", "PE", 4, 49, "Lacerdão"),
                TeamTemplate("Maguary", "Bonito", "PE", 4, 48, "Arthur Tavares"),
                TeamTemplate("Decisão", "Sertânia", "PE", 4, 47, "Odilon Ferreira"),
                TeamTemplate("Altos", "Altos", "PI", 4, 50, "Albertão"),
                TeamTemplate("Piauí", "Teresina", "PI", 4, 47, "Albertão"),
                TeamTemplate("Parnahyba", "Parnaíba", "PI", 4, 48, "Mão Santa"),
                TeamTemplate("Fluminense-PI", "Teresina", "PI", 4, 49, "Albertão"),
                TeamTemplate("Maricá", "Maricá", "RJ", 4, 49, "João Saldanha"),
                TeamTemplate("Madureira", "Rio de Janeiro", "RJ", 4, 50, "Conselheiro Galvão"),
                TeamTemplate("Nova Iguaçu", "Nova Iguaçu", "RJ", 4, 52, "Laranjão"),
                TeamTemplate("América", "Rio de Janeiro", "RJ", 4, 49, "Giulite Coutinho"),
                TeamTemplate("Sampaio Corrêa-RJ", "Saquarema", "RJ", 4, 48, "Lourival Gomes"),
                TeamTemplate("Portuguesa-RJ", "Rio de Janeiro", "RJ", 4, 50, "Luso-Brasileiro"),
                TeamTemplate("ABC", "Natal", "RN", 4, 53, "Frasqueirão"),
                TeamTemplate("Laguna", "Tibau do Sul", "RN", 4, 47, "Nazarenão"),
                TeamTemplate("América-RN", "Natal", "RN", 4, 52, "Arena das Dunas"),
                TeamTemplate("São José", "Porto Alegre", "RS", 4, 52, "Passo d'Areia"),
                TeamTemplate("Brasil de Pelotas", "Pelotas", "RS", 4, 50, "Bento Freitas"),
                TeamTemplate("São Luiz", "Ijuí", "RS", 4, 49, "19 de Outubro"),
                TeamTemplate("Guarany de Bagé", "Bagé", "RS", 4, 48, "Estrela d'Alva"),
                TeamTemplate("Porto Velho", "Porto Velho", "RO", 4, 49, "Aluizão"),
                TeamTemplate("Guaporé", "Rolim de Moura", "RO", 4, 47, "Cassolão"),
                TeamTemplate("GAS", "Caracaraí", "RR", 4, 47, "Canarinho"),
                TeamTemplate("São Raimundo", "Boa Vista", "RR", 4, 48, "Canarinho"),
                TeamTemplate("Monte Roraima", "Boa Vista", "RR", 4, 48, "Canarinho"),
                TeamTemplate("Marcílio Dias", "Itajaí", "SC", 4, 50, "Hercílio Luz"),
                TeamTemplate("Joinville", "Joinville", "SC", 4, 51, "Arena Joinville"),
                TeamTemplate("Santa Catarina", "Rio do Sul", "SC", 4, 48, "Alfredo de Souza"),
                TeamTemplate("Blumenau", "Blumenau", "SC", 4, 47, "Ervin Blaese"),
                TeamTemplate("Água Santa", "Diadema", "SP", 4, 51, "Distrital do Inamar"),
                TeamTemplate("Portuguesa", "São Paulo", "SP", 4, 50, "Canindé"),
                TeamTemplate("Velo Clube", "Rio Claro", "SP", 4, 49, "Benitão"),
                TeamTemplate("Noroeste", "Bauru", "SP", 4, 49, "Alfredo de Castilho"),
                TeamTemplate("XV de Piracicaba", "Piracicaba", "SP", 4, 50, "Barão de Serra Negra"),
                TeamTemplate("Lagarto", "Lagarto", "SE", 4, 48, "Barretão"),
                TeamTemplate("Sergipe", "Aracaju", "SE", 4, 49, "Batistão"),
                TeamTemplate("Araguaína", "Araguaína", "TO", 4, 48, "Mirandão"),
                TeamTemplate("Tocantinópolis", "Tocantinópolis", "TO", 4, 49, "Ribeirão"),

                // Copa do Brasil dynamic division 5 entrants (15)
                TeamTemplate("Vasco-AC", "Rio Branco", "AC", 5, 48, "Florestão"),
                TeamTemplate("Penedense", "Penedo", "AL", 5, 47, "Alfredo Leahy"),
                TeamTemplate("Independente", "Macapá", "AP", 5, 47, "Zerão"),
                TeamTemplate("Manauara", "Manaus", "AM", 5, 49, "Ismael Benigno"),
                TeamTemplate("Desportiva Ferroviária", "Cariacica", "ES", 5, 49, "Engenheiro Araripe"),
                TeamTemplate("Porto Vitória", "Vitória", "ES", 5, 48, "Kléber Andrade"),
                TeamTemplate("Pantanal", "Ladário", "MS", 5, 47, "Vicente Fortunato"),
                TeamTemplate("Bragantino-PA", "Bragança", "PA", 5, 47, "Diogão"),
                TeamTemplate("Castanhal", "Castanhal", "PA", 5, 49, "Modelão"),
                TeamTemplate("Boavista", "Saquarema", "RJ", 5, 50, "Elcyr Resende"),
                TeamTemplate("Ji-Paraná", "Ji-Paraná", "RO", 5, 48, "Biancão"),
                TeamTemplate("Baré", "Boa Vista", "RR", 5, 47, "Canarinho"),
                TeamTemplate("Primavera-SP", "Indaiatuba", "SP", 5, 48, "Ítalo Limongi"),
                TeamTemplate("América de Propriá", "Propriá", "SE", 5, 47, "Durval Feitosa"),
                TeamTemplate("Gurupi", "Gurupi", "TO", 5, 47, "Resendão")
            )
        ),
        "Argentina" to CountryData(
            continent = "América do Sul",
            firstNames = listOf("Lautaro", "Enzo", "Joaquín", "Mateo", "Thiago", "Valentín", "Bautista", "Nicolás", "Julián", "Gonzalo", "Rodrigo", "Leandro", "Alexis", "Lionel", "Ángel", "Marcos", "Lucas"),
            lastNames = listOf("Fernández", "Rodríguez", "González", "Martínez", "López", "Gómez", "Díaz", "Álvarez", "Romero", "Sosa", "Medina", "Herrera", "Blanco", "Pérez", "García", "De Paul"),
            teams = listOf(
                TeamTemplate("River Plate", "Buenos Aires", "BA", 1, 84, "Monumental de Núñez"),
                TeamTemplate("Boca Juniors", "Buenos Aires", "BA", 1, 83, "La Bombonera"),
                TeamTemplate("Racing Club", "Avellaneda", "BA", 1, 81, "El Cilindro"),
                TeamTemplate("Independiente", "Avellaneda", "BA", 1, 79, "Libertadores de América"),
                TeamTemplate("San Lorenzo", "Buenos Aires", "BA", 1, 78, "Nuevo Gasómetro"),
                TeamTemplate("Estudiantes LP", "La Plata", "BA", 1, 80, "Jorge Luis Hirschi"),
                TeamTemplate("Vélez Sarsfield", "Buenos Aires", "BA", 1, 79, "José Amalfitani"),
                TeamTemplate("Lanús", "Lanús", "BA", 1, 78, "La Fortaleza"),
                TeamTemplate("Talleres Córdoba", "Córdoba", "CB", 1, 81, "Mario Alberto Kempes"),
                TeamTemplate("Newell's Old Boys", "Rosario", "SF", 1, 77, "Marcelo Bielsa"),
                
                TeamTemplate("Rosario Central", "Rosario", "SF", 2, 75, "Gigante de Arroyito"),
                TeamTemplate("Huracán", "Buenos Aires", "BA", 2, 74, "Tomás Ducó"),
                TeamTemplate("Argentinos Juniors", "Buenos Aires", "BA", 2, 75, "Diego Maradona"),
                TeamTemplate("Belgrano", "Córdoba", "CB", 2, 73, "Julio Villagra"),
                TeamTemplate("Defensa y Justicia", "Florencio Varela", "BA", 2, 74, "Norberto Tomaghello"),
                TeamTemplate("Banfield", "Banfield", "BA", 2, 71, "Florencio Sola"),
                TeamTemplate("Gimnasia LP", "La Plata", "BA", 2, 72, "Juan Zerillo"),
                TeamTemplate("Unión Santa Fe", "Santa Fe", "SF", 2, 71, "15 de Abril"),
                TeamTemplate("Atlético Tucumán", "Tucumán", "TM", 2, 72, "José Fierro"),
                TeamTemplate("Godoy Cruz", "Mendoza", "MZ", 2, 75, "Malvinas Argentinas"),
                
                TeamTemplate("Colón de Santa Fe", "Santa Fe", "SF", 3, 66, "Brigadier López"),
                TeamTemplate("Quilmes", "Quilmes", "BA", 3, 64, "Centenario"),
                TeamTemplate("Platense", "Vicente López", "BA", 3, 65, "Ciudad de Vicente López"),
                TeamTemplate("Tigre", "Victoria", "BA", 3, 63, "José Dellagiovanna"),
                TeamTemplate("Instituto ACC", "Córdoba", "CB", 3, 65, "Monumental de Alta Córdoba"),
                TeamTemplate("Barracas Central", "Buenos Aires", "BA", 3, 63, "Claudio Tapia"),
                TeamTemplate("Central Córdoba", "Santiago", "SE", 3, 62, "Alfredo Terrera"),
                TeamTemplate("Sarmiento Junín", "Junín", "BA", 3, 61, "Eva Perón"),
                TeamTemplate("Deportivo Riestra", "Buenos Aires", "BA", 3, 60, "Guillermo Laza"),
                TeamTemplate("Independiente Riv.", "Mendoza", "MZ", 3, 62, "Bautista Gargantini"),
                
                TeamTemplate("Chacarita Juniors", "San Martín", "BA", 4, 55, "Chacarita"),
                TeamTemplate("Ferro Carril Oeste", "Buenos Aires", "BA", 4, 54, "Ricardo Etcheverri"),
                TeamTemplate("Nueva Chicago", "Buenos Aires", "BA", 4, 53, "Nueva Chicago"),
                TeamTemplate("Almirante Brown", "San Justo", "BA", 4, 52, "Fragata Sarmiento"),
                TeamTemplate("Temperley", "Temperley", "BA", 4, 51, "Alfredo Beranger"),
                TeamTemplate("Atlanta", "Buenos Aires", "BA", 4, 50, "Don León Kolbowsky"),
                TeamTemplate("Defensores Belgrano", "Buenos Aires", "BA", 4, 51, "Juan Pasquale"),
                TeamTemplate("San Martín Tucumán", "Tucumán", "TM", 4, 54, "La Ciudadela"),
                TeamTemplate("Deportivo Morón", "Morón", "BA", 4, 49, "Nuevo Urbano"),
                TeamTemplate("All Boys", "Buenos Aires", "BA", 4, 50, "Islas Malvinas")
            )
        ),
        "Inglaterra" to CountryData(
            continent = "Europa",
            firstNames = listOf("Harry", "John", "Jack", "Mason", "Marcus", "James", "Charlie", "George", "Oliver", "William", "Jude", "Bukayo", "Declan", "Cole", "Trent", "Phil", "Kyle"),
            lastNames = listOf("Smith", "Jones", "Taylor", "Williams", "Brown", "Davies", "Evans", "Wilson", "Thomas", "Roberts", "Kane", "Palmer", "Rice", "Saka", "Foden", "Stones"),
            teams = listOf(
                TeamTemplate("Manchester City", "Manchester", "MNC", 1, 88, "Etihad Stadium"),
                TeamTemplate("Arsenal FC", "London", "LON", 1, 86, "Emirates Stadium"),
                TeamTemplate("Liverpool FC", "Liverpool", "LIV", 1, 87, "Anfield"),
                TeamTemplate("Chelsea FC", "London", "LON", 1, 83, "Stamford Bridge"),
                TeamTemplate("Manchester United", "Manchester", "MNC", 1, 82, "Old Trafford"),
                TeamTemplate("Tottenham Hotspur", "London", "LON", 1, 81, "Tottenham Stadium"),
                TeamTemplate("Aston Villa", "Birmingham", "BIR", 1, 82, "Villa Park"),
                TeamTemplate("Newcastle United", "Newcastle", "NEW", 1, 81, "St James' Park"),
                TeamTemplate("West Ham United", "London", "LON", 1, 79, "London Stadium"),
                TeamTemplate("Everton FC", "Liverpool", "LIV", 1, 77, "Goodison Park"),
                
                TeamTemplate("Leicester City", "Leicester", "LEI", 2, 76, "King Power Stadium"),
                TeamTemplate("Leeds United", "Leeds", "LEE", 2, 75, "Elland Road"),
                TeamTemplate("Southampton FC", "Southampton", "SOU", 2, 74, "St Mary's Stadium"),
                TeamTemplate("Ipswich Town", "Ipswich", "IPS", 2, 73, "Portman Road"),
                TeamTemplate("West Bromwich", "West Bromwich", "WBA", 2, 72, "The Hawthorns"),
                TeamTemplate("Norwich City", "Norwich", "NOR", 2, 71, "Carrow Road"),
                TeamTemplate("Coventry City", "Coventry", "COV", 2, 70, "Coventry Arena"),
                TeamTemplate("Middlesbrough", "Middlesbrough", "MID", 2, 71, "Riverside Stadium"),
                TeamTemplate("Hull City", "Hull", "HUL", 2, 69, "MKM Stadium"),
                TeamTemplate("Sunderland AFC", "Sunderland", "SUN", 2, 70, "Stadium of Light"),
                
                TeamTemplate("Derby County", "Derby", "DER", 3, 65, "Pride Park Stadium"),
                TeamTemplate("Portsmouth FC", "Portsmouth", "POR", 3, 66, "Fratton Park"),
                TeamTemplate("Bolton Wanderers", "Bolton", "BOL", 3, 64, "Toughsheet Stadium"),
                TeamTemplate("Peterborough Utd", "Peterborough", "PET", 3, 63, "Weston Homes Stadium"),
                TeamTemplate("Barnsley FC", "Barnsley", "BAR", 3, 62, "Oakwell"),
                TeamTemplate("Oxford United", "Oxford", "OXF", 3, 61, "Kassam Stadium"),
                TeamTemplate("Lincoln City", "Lincoln", "LIN", 3, 60, "Sincil Bank"),
                TeamTemplate("Blackpool FC", "Blackpool", "BLA", 3, 62, "Bloomfield Road"),
                TeamTemplate("Reading FC", "Reading", "REA", 3, 61, "Select Car Leasing Stadium"),
                TeamTemplate("Wigan Athletic", "Wigan", "WIG", 3, 60, "DW Stadium"),
                
                TeamTemplate("Wrexham AFC", "Wrexham", "WRX", 4, 56, "Racecourse Ground"),
                TeamTemplate("Stockport County", "Stockport", "STK", 4, 53, "Edgeley Park"),
                TeamTemplate("Mansfield Town", "Mansfield", "MAN", 4, 52, "Field Mill"),
                TeamTemplate("MK Dons", "Milton Keynes", "MKD", 4, 51, "Stadium MK"),
                TeamTemplate("Crewe Alexandra", "Crewe", "CRW", 4, 49, "Gresty Road"),
                TeamTemplate("Crawley Town", "Crawley", "CRA", 4, 48, "Broadfield Stadium"),
                TeamTemplate("Bradford City", "Bradford", "BRA", 4, 51, "Valley Parade"),
                TeamTemplate("Notts County", "Nottingham", "NOT", 4, 50, "Meadow Lane"),
                TeamTemplate("Gillingham FC", "Gillingham", "GIL", 4, 48, "Priestfield Stadium"),
                TeamTemplate("AFC Wimbledon", "London", "LON", 4, 49, "Plough Lane")
            )
        ),
        "Estados Unidos / México" to CountryData(
            continent = "América do Norte / Central",
            firstNames = listOf("Christian", "Tyler", "Weston", "Walker", "Brenden", "Timothy", "Miles", "Ricardo", "Guillermo", "Henry", "Edson", "Hirving", "Luis", "César", "Uriel", "Carlos", "Guillermo"),
            lastNames = listOf("Pulisic", "McKennie", "Adams", "Robinson", "Turner", "Weah", "Reyna", "Ochoa", "Giménez", "Martín", "Álvarez", "Lozano", "Montes", "Gallardo", "Jiménez", "Sánchez"),
            teams = listOf(
                TeamTemplate("Inter Miami CF", "Miami", "FL", 1, 84, "Chase Stadium"),
                TeamTemplate("Columbus Crew", "Columbus", "OH", 1, 81, "Lower.com Field"),
                TeamTemplate("LAFC", "Los Angeles", "CA", 1, 82, "BMO Stadium"),
                TeamTemplate("LA Galaxy", "Los Angeles", "CA", 1, 81, "Dignity Health Park"),
                TeamTemplate("Club América", "Mexico City", "MEX", 1, 83, "Estadio Azteca"),
                TeamTemplate("Cruz Azul", "Mexico City", "MEX", 1, 82, "Estadio de la Ciudad"),
                TeamTemplate("Tigres UANL", "Monterrey", "MEX", 1, 82, "Estadio Universitario"),
                TeamTemplate("CF Monterrey", "Monterrey", "MEX", 1, 83, "Estadio BBVA"),
                TeamTemplate("Chivas Guadalajara", "Guadalajara", "MEX", 1, 80, "Estadio Akron"),
                TeamTemplate("Real Salt Lake", "Sandy", "UT", 1, 79, "America First Field"),
                
                TeamTemplate("Philadelphia Union", "Chester", "PA", 2, 76, "Subaru Park"),
                TeamTemplate("Atlanta United", "Atlanta", "GA", 2, 75, "Mercedes-Benz Stadium"),
                TeamTemplate("Nashville SC", "Nashville", "TN", 2, 74, "Geodis Park"),
                TeamTemplate("New England Rev", "Foxborough", "MA", 2, 73, "Gillette Stadium"),
                TeamTemplate("Portland Timbers", "Portland", "OR", 2, 74, "Providence Park"),
                TeamTemplate("Atlas FC", "Guadalajara", "MEX", 2, 75, "Estadio Jalisco"),
                TeamTemplate("Club Tijuana", "Tijuana", "MEX", 2, 74, "Estadio Caliente"),
                TeamTemplate("Club Necaxa", "Aguascalientes", "MEX", 2, 73, "Estadio Victoria"),
                TeamTemplate("Charlotte FC", "Charlotte", "NC", 2, 74, "Bank of America Stadium"),
                TeamTemplate("St. Louis City SC", "St. Louis", "MO", 2, 73, "Citypark"),
                
                TeamTemplate("New York City FC", "New York", "NY", 3, 66, "Yankee Stadium"),
                TeamTemplate("Colorado Rapids", "Commerce City", "CO", 3, 65, "Dick's Sporting Goods Park"),
                TeamTemplate("Chicago Fire FC", "Chicago", "IL", 3, 63, "Soldier Field"),
                TeamTemplate("FC Dallas", "Frisco", "TX", 3, 64, "Toyota Stadium"),
                TeamTemplate("Club Celaya", "Celaya", "MEX", 3, 65, "Estadio Miguel Alemán"),
                TeamTemplate("Atlético Morelia", "Morelia", "MEX", 3, 64, "Estadio Morelos"),
                TeamTemplate("Venados FC", "Mérida", "MEX", 3, 62, "Estadio Carlos Iturralde"),
                TeamTemplate("D.C. United", "Washington", "DC", 3, 63, "Audi Field"),
                TeamTemplate("Toronto FC", "Toronto", "ON", 3, 63, "BMO Field"),
                TeamTemplate("Sacramento Rep.", "Sacramento", "CA", 3, 60, "Heart Health Park"),
                
                TeamTemplate("Louisville City", "Louisville", "KY", 4, 56, "Lynn Family Stadium"),
                TeamTemplate("Tampa Bay Rowdies", "St. Petersburg", "FL", 4, 54, "Al Lang Stadium"),
                TeamTemplate("Charleston Battery", "Charleston", "SC", 4, 53, "Patriots Point"),
                TeamTemplate("Tampico Madero", "Tampico", "MEX", 4, 55, "Estadio Tamaulipas"),
                TeamTemplate("Irapuato FC", "Irapuato", "MEX", 4, 54, "Estadio Sergio Chávez"),
                TeamTemplate("Inter Playa", "Playa del Carmen", "MEX", 4, 52, "Estadio Mario Villanueva"),
                TeamTemplate("Indy Eleven", "Indianapolis", "IN", 4, 51, "Michael Carroll Stadium"),
                TeamTemplate("New Mexico United", "Albuquerque", "NM", 4, 51, "Isotopes Park"),
                TeamTemplate("El Paso Locomotive", "El Paso", "TX", 4, 48, "Southwest University Park"),
                TeamTemplate("Miami FC", "Miami", "FL", 4, 46, "FIU Stadium")
            )
        ),
        "Espanha" to CountryData(
            continent = "Europa",
            firstNames = listOf("Gavi", "Pedri", "Nico", "Lamine", "Alvaro", "Dani", "Ferran", "Alejandro", "Pau", "Marc", "Ansu", "Rodri", "Unai", "Robin", "Aymeric", "Mikel", "Martin"),
            lastNames = listOf("González", "Sánchez", "Martínez", "López", "Gómez", "Díaz", "Álvarez", "Torres", "Carvajal", "Yamal", "Williams", "Olmo", "Cubarsí", "Merino", "Zubimendi"),
            teams = listOf(
                TeamTemplate("Real Madrid", "Madrid", "MDR", 1, 89, "Santiago Bernabéu"),
                TeamTemplate("Barcelona", "Barcelona", "BCN", 1, 87, "Camp Nou"),
                TeamTemplate("Atlético de Madrid", "Madrid", "MDR", 1, 84, "Cívitas Metropolitano"),
                TeamTemplate("Girona", "Girona", "GIR", 1, 80, "Montilivi"),
                TeamTemplate("Real Sociedad", "San Sebastián", "SSG", 1, 81, "Reale Arena"),
                TeamTemplate("Athletic Bilbao", "Bilbao", "BIL", 1, 82, "San Mamés"),
                TeamTemplate("Real Betis", "Seville", "SEV", 1, 80, "Benito Villamarín"),
                TeamTemplate("Villarreal", "Villarreal", "VIL", 1, 79, "Estádio de la Cerâmica"),
                TeamTemplate("Sevilla FC", "Seville", "SEV", 1, 78, "Ramón Sánchez Pizjuán"),
                TeamTemplate("Valencia CF", "Valencia", "VAL", 1, 77, "Mestalla"),
                
                TeamTemplate("Espanyol", "Barcelona", "BCN", 2, 75, "Stage Front Stadium"),
                TeamTemplate("Real Zaragoza", "Zaragoza", "ZAR", 2, 73, "La Romareda"),
                TeamTemplate("Real Valladolid", "Valladolid", "VAL", 2, 74, "José Zorrilla"),
                TeamTemplate("Eibar", "Eibar", "EIB", 2, 72, "Ipurua"),
                TeamTemplate("Leganés", "Leganés", "LEG", 2, 73, "Butarque"),
                TeamTemplate("Sporting Gijón", "Gijón", "GIJ", 2, 71, "El Molinón"),
                TeamTemplate("Levante UD", "Valencia", "VAL", 2, 72, "Ciutat de València"),
                TeamTemplate("Elche CF", "Elche", "ELC", 2, 71, "Martínez Valero"),
                TeamTemplate("Tenerife", "Tenerife", "TEN", 2, 70, "Heliodoro Rodríguez"),
                TeamTemplate("Real Oviedo", "Oviedo", "OVI", 2, 72, "Carlos Tartiere"),
                
                TeamTemplate("Deportivo La Coruña", "La Coruña", "COR", 3, 67, "Riazor"),
                TeamTemplate("Málaga CF", "Málaga", "MAL", 3, 66, "La Rosaleda"),
                TeamTemplate("Castellón", "Castellón", "CAS", 3, 65, "Castalia"),
                TeamTemplate("Ibiza", "Ibiza", "IBZ", 3, 64, "Can Misses"),
                TeamTemplate("Córdoba CF", "Córdoba", "COR", 3, 65, "El Arcángel"),
                TeamTemplate("Recreativo Huelva", "Huelva", "HUE", 3, 63, "Nuevo Colombino"),
                TeamTemplate("Real Murcia", "Murcia", "MUR", 3, 62, "Nueva Condomina"),
                TeamTemplate("Ponferradina", "Ponferrada", "PON", 3, 63, "El Toralín"),
                TeamTemplate("Algeciras CF", "Algeciras", "ALG", 3, 60, "Nuevo Mirador"),
                TeamTemplate("AD Ceuta", "Ceuta", "CEU", 3, 61, "Alfonso Murube"),
                
                TeamTemplate("Sestao River", "Sestao", "SES", 4, 55, "Las Llanas"),
                TeamTemplate("Teruel", "Teruel", "TER", 4, 54, "Pinilla"),
                TeamTemplate("Tarazona", "Tarazona", "TAR", 4, 52, "Municipal de Tarazona"),
                TeamTemplate("Arenteiro", "Carballiño", "ARE", 4, 53, "Espiñedo"),
                TeamTemplate("Sabadell", "Sabadell", "SAB", 4, 54, "Nova Creu Alta"),
                TeamTemplate("CD Lugo", "Lugo", "LUG", 4, 55, "Anxo Carro"),
                TeamTemplate("Unionistas CF", "Salamanca", "SAL", 4, 53, "Reina Sofía"),
                TeamTemplate("Rayo Majadahonda", "Majadahonda", "MAJ", 4, 51, "Cerro del Espino"),
                TeamTemplate("UD Melilla", "Melilla", "MEL", 4, 50, "Álvarez Claro"),
                TeamTemplate("UD Logroñés", "Logroño", "LOG", 4, 52, "Las Gaunas")
            )
        ),
        "América Central" to CountryData(
            continent = "América Central",
            firstNames = listOf("Celso", "Joel", "Bryan", "Keylor", "Maylor", "Alberth", "Luis", "Alex", "Devron", "Harold", "Yeltsin", "Francisco", "Ariel", "Orlando", "Freddy", "Anibal", "Cecilio"),
            lastNames = listOf("Borges", "Campbell", "Ruiz", "Navas", "Tejeda", "Elis", "Palacios", "López", "Vargas", "Ramos", "Figueroa", "Guzmán", "Pinto", "Godoy", "Waterman", "Arboleda"),
            teams = listOf(
                TeamTemplate("Deportivo Saprissa", "San José", "CRC", 1, 76, "Ricardo Saprissa"),
                TeamTemplate("LD Alajuelense", "Alajuela", "CRC", 1, 75, "Alejandro Morera Soto"),
                TeamTemplate("Herediano", "Heredia", "CRC", 1, 74, "Eladio Rosabal Cordero"),
                TeamTemplate("Olimpia", "Tegucigalpa", "HON", 1, 75, "Nacional Chelato Uclés"),
                TeamTemplate("Motagua", "Tegucigalpa", "HON", 1, 72, "Nacional Chelato Uclés"),
                TeamTemplate("Comunicaciones FC", "Guatemala", "GUA", 1, 73, "Doroteo Guamuch Flores"),
                TeamTemplate("CSD Municipal", "Guatemala", "GUA", 1, 72, "El Trébol"),
                TeamTemplate("CD FAS", "Santa Ana", "SLV", 1, 70, "Óscar Quiteño"),
                TeamTemplate("CD Águila", "San Miguel", "SLV", 1, 71, "Juan Francisco Barraza"),
                TeamTemplate("Tauro FC", "Panama City", "PAN", 1, 70, "Rommel Fernández"),
                
                TeamTemplate("CS Cartaginés", "Cartago", "CRC", 2, 69, "Fello Meza"),
                TeamTemplate("AD San Carlos", "Ciudad Quesada", "CRC", 2, 68, "Carlos Ugalde"),
                TeamTemplate("Real España", "San Pedro Sula", "HON", 2, 70, "Francisco Morazán"),
                TeamTemplate("Marathón", "San Pedro Sula", "HON", 2, 69, "Yankel Rosenthal"),
                TeamTemplate("Antigua GFC", "Antigua", "GUA", 2, 68, "Pensativo"),
                TeamTemplate("Cobán Imperial", "Cobán", "GUA", 2, 67, "José Ángel Rossi"),
                TeamTemplate("Alianza FC", "San Salvador", "SLV", 2, 69, "Cuscatlán"),
                TeamTemplate("San Francisco FC", "La Chorrera", "PAN", 2, 66, "Agustín Muquita Sanchéz"),
                TeamTemplate("CA Independiente", "La Chorrera", "PAN", 2, 68, "Agustín Muquita Sanchéz"),
                TeamTemplate("Plaza Amador", "Panama City", "PAN", 2, 67, "Maracaná de El Chorrillo"),
                
                TeamTemplate("Santos de Guápiles", "Guápiles", "CRC", 3, 63, "Ebal Rodríguez"),
                TeamTemplate("AD Guanacasteca", "Nicoya", "CRC", 3, 62, "Chorotega"),
                TeamTemplate("CDS Vida", "La Ceiba", "HON", 3, 64, "Ceibeño"),
                TeamTemplate("Olancho FC", "Juticalpa", "HON", 3, 63, "Juan Ramón Brevé"),
                TeamTemplate("Xelajú MC", "Quetzaltenango", "GUA", 3, 64, "Mario Camposeco"),
                TeamTemplate("Deportivo Guastatoya", "Guastatoya", "GUA", 3, 63, "David Cordón Hichos"),
                TeamTemplate("Santa Tecla FC", "Santa Tecla", "SLV", 3, 61, "Las Delícias"),
                TeamTemplate("Isidro Metapán", "Metapán", "SLV", 3, 62, "Jorge Calero Suárez"),
                TeamTemplate("Herrera FC", "Chitré", "PAN", 3, 61, "Los Milagros"),
                TeamTemplate("Sporting SM", "San Miguelito", "PAN", 3, 62, "Los Andes"),
                
                TeamTemplate("Puntarenas FC", "Puntarenas", "CRC", 4, 55, "Lito Pérez"),
                TeamTemplate("Municipal Liberia", "Liberia", "CRC", 4, 54, "Edgardo Baltodano"),
                TeamTemplate("CD Victoria", "La Ceiba", "HON", 4, 53, "Ceibeño"),
                TeamTemplate("Lobos UPNFM", "Choluteca", "HON", 4, 52, "Emilio Williams"),
                TeamTemplate("Deportivo Malacateco", "Malacatán", "GUA", 4, 54, "Santa Lucía"),
                TeamTemplate("Deportivo Mixco", "Mixco", "GUA", 4, 53, "Santo Domingo de Guzmán"),
                TeamTemplate("Platense Municipal", "Zacatecoluca", "SLV", 4, 51, "Antonio Toledo Valle"),
                TeamTemplate("CD Dragón", "San Miguel", "SLV", 4, 50, "Juan Francisco Barraza"),
                TeamTemplate("Potros del Este", "Panama City", "PAN", 4, 51, "Hacienda Country Club"),
                TeamTemplate("Veraguas United", "Santiago", "PAN", 4, 49, "Atalaya")
            )
        ),
        "África" to CountryData(
            continent = "África",
            firstNames = listOf("Mohamed", "Ahmed", "Youssef", "Sadio", "Victor", "Kalidou", "Achraf", "Ronwen", "Teboho", "Themba", "Percy", "Andre", "Jordan", "Chancel", "Sebastien", "Inaki"),
            lastNames = listOf("Salah", "Mane", "Osimhen", "Hakimi", "Mahrez", "Aubameyang", "Mendy", "Williams", "Mokoena", "Tau", "Ayew", "Kudus", "Mbemba", "Haller", "Williams", "Bounou"),
            teams = listOf(
                TeamTemplate("Al Ahly SC", "Cairo", "EGY", 1, 85, "Cairo International Stadium"),
                TeamTemplate("Mamelodi Sundowns", "Pretoria", "RSA", 1, 84, "Loftus Versfeld Stadium"),
                TeamTemplate("Wydad AC", "Casablanca", "MAR", 1, 83, "Stade Mohamed V"),
                TeamTemplate("Raja CA", "Casablanca", "MAR", 1, 82, "Stade Mohamed V"),
                TeamTemplate("Zamalek SC", "Cairo", "EGY", 1, 82, "Cairo International Stadium"),
                TeamTemplate("Esperance Tunis", "Tunis", "TUN", 1, 81, "Stade de Radès"),
                TeamTemplate("Orlando Pirates", "Johannesburg", "RSA", 1, 80, "Orlando Stadium"),
                TeamTemplate("Kaizer Chiefs", "Johannesburg", "RSA", 1, 79, "FNB Stadium"),
                TeamTemplate("TP Mazembe", "Lubumbashi", "COD", 1, 80, "Stade TP Mazembe"),
                TeamTemplate("Pyramids FC", "Asyut", "EGY", 1, 79, "30 June Stadium"),
                
                TeamTemplate("USM Alger", "Algiers", "ALG", 2, 76, "Stade Omar Hamadi"),
                TeamTemplate("CR Belouizdad", "Algiers", "ALG", 2, 75, "Stade du 5 Juillet"),
                TeamTemplate("JS Kabylie", "Tizi Ouzou", "ALG", 2, 74, "Stade 1er Novembre"),
                TeamTemplate("Simba SC", "Dar es Salaam", "TAN", 2, 74, "Benjamin Mkapa Stadium"),
                TeamTemplate("Young Africans", "Dar es Salaam", "TAN", 2, 74, "Benjamin Mkapa Stadium"),
                TeamTemplate("Petro de Luanda", "Luanda", "ANG", 2, 73, "Estádio 11 de Novembro"),
                TeamTemplate("Cape Town City", "Cape Town", "RSA", 2, 72, "Cape Town Stadium"),
                TeamTemplate("SuperSport United", "Pretoria", "RSA", 2, 71, "Lucas Moripe Stadium"),
                TeamTemplate("Club Africain", "Tunis", "TUN", 2, 73, "Stade de Radès"),
                TeamTemplate("Étoile du Sahel", "Sousse", "TUN", 2, 72, "Stade Olympique de Sousse"),
                
                TeamTemplate("Asante Kotoko", "Kumasi", "GHA", 3, 66, "Baba Yara Stadium"),
                TeamTemplate("Hearts of Oak", "Accra", "GHA", 3, 65, "Accra Sports Stadium"),
                TeamTemplate("Enyimba FC", "Aba", "NGA", 3, 65, "Enyimba Stadium"),
                TeamTemplate("Remo Stars", "Ikenne", "NGA", 3, 64, "Remo Stars Stadium"),
                TeamTemplate("AS Vita Club", "Kinshasa", "COD", 3, 64, "Stade des Martyrs"),
                TeamTemplate("ASEC Mimosas", "Abidjan", "CIV", 3, 65, "Stade Félix Houphouët"),
                TeamTemplate("Rivers United", "Port Harcourt", "NGA", 3, 63, "Adokiye Amiesimaka"),
                TeamTemplate("Medeama SC", "Tarkwa", "GHA", 3, 62, "TNA Park"),
                TeamTemplate("Djoliba AC", "Bamako", "MLI", 3, 61, "Stade Omnisports"),
                TeamTemplate("Stade Malien", "Bamako", "MLI", 3, 62, "Stade Modibo Kéïta"),
                
                TeamTemplate("Sagrada Esperança", "Dundo", "ANG", 4, 55, "Estádio Sagrada Esperança"),
                TeamTemplate("Kabuscorp SCF", "Luanda", "ANG", 4, 54, "Estádio dos Coqueiros"),
                TeamTemplate("Chippa United", "Gqeberha", "RSA", 4, 53, "Nelson Mandela Bay Stadium"),
                TeamTemplate("Golden Arrows", "Durban", "RSA", 4, 52, "Princess Magogo Stadium"),
                TeamTemplate("AmaZulu FC", "Durban", "RSA", 4, 54, "Moses Mabhida Stadium"),
                TeamTemplate("Singida Fountain", "Singida", "TAN", 4, 52, "Namfua Stadium"),
                TeamTemplate("Azam FC", "Dar es Salaam", "TAN", 4, 55, "Azam Complex"),
                TeamTemplate("Lobi Stars", "Makurdi", "NGA", 4, 53, "Aper Aku Stadium"),
                TeamTemplate("Kano Pillars", "Kano", "NGA", 4, 52, "Sani Abacha Stadium"),
                TeamTemplate("Zesco United", "Ndola", "ZAM", 4, 54, "Levy Mwanawasa Stadium")
            )
        ),
        "Ásia" to CountryData(
            continent = "Ásia",
            firstNames = listOf("Salem", "Yasir", "Ali", "Abdulelah", "Saud", "Shoya", "Koki", "Heung-min", "Min-jae", "Kang-in", "Hee-chan", "Woo-yeong", "Sardar", "Mehdi", "Akram", "Eldor"),
            lastNames = listOf("Al-Dawsari", "Al-Shahrani", "Al-Bulaihi", "Al-Malki", "Abdulhamid", "Takahashi", "Suzuki", "Sato", "Kim", "Lee", "Son", "Hwang", "Azmoun", "Taremi", "Afif", "Shomurodov"),
            teams = listOf(
                TeamTemplate("Al Hilal SFC", "Riyadh", "KSA", 1, 87, "Kingdom Arena"),
                TeamTemplate("Al Nassr FC", "Riyadh", "KSA", 1, 85, "Al-Awwal Park"),
                TeamTemplate("Al Ittihad Club", "Jeddah", "KSA", 1, 84, "King Abdullah Stadium"),
                TeamTemplate("Al Ahli Saudi", "Jeddah", "KSA", 1, 83, "King Abdullah Stadium"),
                TeamTemplate("Vissel Kobe", "Kobe", "JPN", 1, 81, "Noevir Stadium"),
                TeamTemplate("Yokohama F. Mar.", "Yokohama", "JPN", 1, 80, "Nissan Stadium"),
                TeamTemplate("Ulsan HD FC", "Ulsan", "KOR", 1, 81, "Ulsan Football Stadium"),
                TeamTemplate("Jeonbuk Hyundai", "Jeonju", "KOR", 1, 80, "Jeonju World Cup Stadium"),
                TeamTemplate("Al Ain FC", "Al Ain", "UAE", 1, 81, "Hazza bin Zayed Stadium"),
                TeamTemplate("Al Sadd SC", "Doha", "QAT", 1, 80, "Jassim bin Hamad Stadium"),
                
                TeamTemplate("Al Shabab FC", "Riyadh", "KSA", 2, 78, "Prince Faisal Stadium"),
                TeamTemplate("Al Ettifaq FC", "Dammam", "KSA", 2, 77, "Ettifaq Club Stadium"),
                TeamTemplate("Al Fateh FC", "Al Hasa", "KSA", 2, 75, "Prince Abdullah bin Jalawi"),
                TeamTemplate("Sanfrecce Hiroshima", "Hiroshima", "JPN", 2, 76, "Edion Peace Wing"),
                TeamTemplate("Kawasaki Frontale", "Kawasaki", "JPN", 2, 75, "Todoroki Athletics"),
                TeamTemplate("Urawa Red Diamonds", "Saitama", "JPN", 2, 76, "Saitama Stadium 2002"),
                TeamTemplate("FC Seoul", "Seoul", "KOR", 2, 74, "Seoul World Cup Stadium"),
                TeamTemplate("Pohang Steelers", "Pohang", "KOR", 2, 75, "Steelyard Stadium"),
                TeamTemplate("Al Sharjah FC", "Sharjah", "UAE", 2, 75, "Sharjah Stadium"),
                TeamTemplate("Al Duhail SC", "Doha", "QAT", 2, 76, "Abdullah bin Khalifa")
            )
        ),
        "Oceania" to CountryData(
            continent = "Oceania",
            firstNames = listOf("Chris", "Mathew", "Craig", "Kosta", "Liberato", "Sarpreet", "Tyler", "Joe", "Benjamin", "Alex", "Roy", "David", "Michael", "Steven", "Ryan", "Thomas", "Mark"),
            lastNames = listOf("Wood", "Ryan", "Duke", "Barbarouses", "Cacace", "Singh", "Bindon", "Bell", "Garbett", "Rufer", "Krishna", "Mitchell", "Woud", "Taylor", "McGowan", "Deng", "Milligan"),
            teams = listOf(
                TeamTemplate("Sydney FC", "Sydney", "AUS", 1, 78, "Allianz Stadium"),
                TeamTemplate("Melbourne City", "Melbourne", "AUS", 1, 79, "AAMI Park"),
                TeamTemplate("Auckland City FC", "Auckland", "NZL", 1, 73, "Kiwitea Street"),
                TeamTemplate("Central Coast Mar.", "Gosford", "AUS", 1, 77, "Industree Group Stadium"),
                TeamTemplate("Melbourne Victory", "Melbourne", "AUS", 1, 78, "AAMI Park"),
                TeamTemplate("Wellington Phoenix", "Wellington", "NZL", 1, 76, "Sky Stadium"),
                TeamTemplate("Western Sydney", "Sydney", "AUS", 1, 75, "CommBank Stadium"),
                TeamTemplate("Macarthur FC", "Sydney", "AUS", 1, 74, "Campbelltown Stadium"),
                TeamTemplate("Adelaide United", "Adelaide", "AUS", 1, 73, "Coopers Stadium"),
                TeamTemplate("Brisbane Roar", "Brisbane", "AUS", 1, 72, "Suncorp Stadium"),
                
                TeamTemplate("Perth Glory", "Perth", "AUS", 2, 71, "HBF Park"),
                TeamTemplate("Auckland FC", "Auckland", "NZL", 2, 74, "Go Media Stadium"),
                TeamTemplate("Newcastle Jets", "Newcastle", "AUS", 2, 70, "McDonald Jones Stadium"),
                TeamTemplate("Western United", "Melbourne", "AUS", 2, 71, "GMHBA Stadium"),
                TeamTemplate("Canterbury United", "Christchurch", "NZL", 2, 63, "English Park"),
                TeamTemplate("Eastern Suburbs", "Auckland", "NZL", 2, 62, "Madills Farm"),
                TeamTemplate("Birkenhead United", "Auckland", "NZL", 2, 61, "Shepherds Park"),
                TeamTemplate("Miramar Rangers", "Wellington", "NZL", 2, 62, "David Farrington Park"),
                TeamTemplate("Western Suburbs", "Wellington", "NZL", 2, 60, "Endeavour Park"),
                TeamTemplate("Napier City Rovers", "Napier", "NZL", 2, 61, "Bluewater Stadium"),
                
                TeamTemplate("APIA Leichhardt", "Sydney", "AUS", 3, 65, "Lambert Park"),
                TeamTemplate("South Melbourne", "Melbourne", "AUS", 3, 66, "Lakeside Stadium"),
                TeamTemplate("Ba FC", "Ba", "FIJ", 3, 58, "Govind Park"),
                TeamTemplate("Lautoka FC", "Lautoka", "FIJ", 3, 57, "Churchill Park"),
                TeamTemplate("Rewa FC", "Nausori", "FIJ", 3, 56, "Ratu Cakobau Park"),
                TeamTemplate("Hekari United", "Port Moresby", "PNG", 3, 58, "PMRL Stadium"),
                TeamTemplate("Lae City FC", "Lae", "PNG", 3, 55, "Sir Ignatius Kilage"),
                TeamTemplate("Magenta", "Nouméa", "NCL", 3, 56, "Stade Numa-Daly"),
                TeamTemplate("Hienghène Sport", "Hienghène", "NCL", 3, 55, "Stade de Hienghène"),
                TeamTemplate("Tefana", "Faaa", "TAH", 3, 54, "Stade Louis Ganivet"),
                
                TeamTemplate("Pirae", "Pirae", "TAH", 4, 53, "Stade Pater Teono"),
                TeamTemplate("Central Sport", "Papeete", "TAH", 4, 51, "Stade Pater Teono"),
                TeamTemplate("Solomon Warriors", "Honiara", "SOL", 4, 54, "Lawson Tama Stadium"),
                TeamTemplate("Kossa FC", "Honiara", "SOL", 4, 51, "Lawson Tama Stadium"),
                TeamTemplate("Malampa Revivors", "Luganville", "VAN", 4, 49, "Luganville Soccer Stadium"),
                TeamTemplate("Galaxy FC", "Port Vila", "VAN", 4, 52, "Port Vila Municipal"),
                TeamTemplate("Tupapa Maraerenga", "Avarua", "COK", 4, 45, "CIFA Academy"),
                TeamTemplate("Nadi FC", "Nadi", "FIJ", 4, 50, "Prince Charles Park"),
                TeamTemplate("Suva FC", "Suva", "FIJ", 4, 51, "HFC Bank Stadium"),
                TeamTemplate("Labasa FC", "Labasa", "FIJ", 4, 49, "Subrail Park")
            )
        ),
        "África / Ásia / Oceania" to CountryData(
            continent = "África / Ásia / Oceania",
            firstNames = listOf("Mohamed", "Ahmed", "Youssef", "Sadio", "Victor", "Kalidou", "Achraf", "Ronwen", "Teboho", "Themba", "Shoya", "Koki", "Heung-min", "Min-jae", "Salem", "Chris", "Mathew", "Craig"),
            lastNames = listOf("Salah", "Mane", "Osimhen", "Hakimi", "Mahrez", "Aubameyang", "Mendy", "Williams", "Mokoena", "Takahashi", "Suzuki", "Sato", "Kim", "Lee", "Wood", "Ryan", "Duke", "Souttar"),
            teams = listOf(
                TeamTemplate("Al Hilal SFC", "Riyadh", "KSA", 1, 87, "Kingdom Arena"),
                TeamTemplate("Al Nassr FC", "Riyadh", "KSA", 1, 85, "Al-Awwal Park"),
                TeamTemplate("Al Ahly SC", "Cairo", "EGY", 1, 85, "Cairo International Stadium"),
                TeamTemplate("Mamelodi Sundowns", "Pretoria", "RSA", 1, 84, "Loftus Versfeld Stadium"),
                TeamTemplate("Wydad AC", "Casablanca", "MAR", 1, 83, "Stade Mohamed V"),
                TeamTemplate("Vissel Kobe", "Kobe", "JPN", 1, 80, "Noevir Stadium"),
                TeamTemplate("Ulsan HD FC", "Ulsan", "KOR", 1, 81, "Ulsan Football Stadium"),
                TeamTemplate("Sydney FC", "Sydney", "AUS", 1, 78, "Allianz Stadium"),
                TeamTemplate("Melbourne City", "Melbourne", "AUS", 1, 79, "AAMI Park"),
                TeamTemplate("Auckland City FC", "Auckland", "NZL", 1, 73, "Kiwitea Street"),
                
                TeamTemplate("Al Ittihad Club", "Jeddah", "KSA", 2, 83, "King Abdullah Stadium"),
                TeamTemplate("Al Ahli Saudi", "Jeddah", "KSA", 2, 82, "King Abdullah Stadium"),
                TeamTemplate("Zamalek SC", "Cairo", "EGY", 2, 82, "Cairo International Stadium"),
                TeamTemplate("Raja CA", "Casablanca", "MAR", 2, 81, "Stade Mohamed V"),
                TeamTemplate("Al Shabab FC", "Riyadh", "KSA", 2, 76, "Prince Faisal Stadium"),
                TeamTemplate("Sanfrecce Hiroshima", "Hiroshima", "JPN", 2, 75, "Edion Peace Wing"),
                TeamTemplate("FC Seoul", "Seoul", "KOR", 2, 74, "Seoul World Cup Stadium"),
                TeamTemplate("Western Sydney", "Sydney", "AUS", 2, 72, "CommBank Stadium"),
                TeamTemplate("Perth Glory", "Perth", "AUS", 2, 70, "HBF Park"),
                TeamTemplate("Auckland FC", "Auckland", "NZL", 2, 74, "Go Media Stadium"),
                
                TeamTemplate("Simba SC", "Dar es Salaam", "TAN", 3, 73, "Benjamin Mkapa Stadium"),
                TeamTemplate("Young Africans", "Dar es Salaam", "TAN", 3, 74, "Benjamin Mkapa Stadium"),
                TeamTemplate("Petro de Luanda", "Luanda", "ANG", 3, 73, "Estádio 11 de Novembro"),
                TeamTemplate("Cape Town City", "Cape Town", "RSA", 3, 66, "Cape Town Stadium"),
                TeamTemplate("SuperSport United", "Pretoria", "RSA", 3, 65, "Lucas Moripe Stadium"),
                TeamTemplate("Gamba Osaka", "Suita", "JPN", 3, 65, "Panasonic Stadium"),
                TeamTemplate("Kashima Antlers", "Kashima", "JPN", 3, 65, "Kashima Stadium"),
                TeamTemplate("Central Coast Mar.", "Gosford", "AUS", 3, 77, "Industree Group Stadium"),
                TeamTemplate("Melbourne Victory", "Melbourne", "AUS", 3, 78, "AAMI Park"),
                TeamTemplate("Wellington Phoenix", "Wellington", "NZL", 3, 76, "Sky Stadium"),
                
                TeamTemplate("Asante Kotoko", "Kumasi", "GHA", 4, 55, "Baba Yara Stadium"),
                TeamTemplate("Enyimba FC", "Aba", "NGA", 4, 54, "Enyimba Stadium"),
                TeamTemplate("AS Vita Club", "Kinshasa", "COD", 4, 53, "Stade des Martyrs"),
                TeamTemplate("ASEC Mimosas", "Abidjan", "CIV", 4, 54, "Stade Félix Houphouët"),
                TeamTemplate("Al Khaleej Club", "Saihat", "KSA", 4, 55, "Prince Mohamed Stadium"),
                TeamTemplate("Johor Darul Ta'zim", "Johor Bahru", "MAS", 4, 54, "Sultan Ibrahim Stadium"),
                TeamTemplate("Buriram United FC", "Buriram", "THA", 4, 52, "Chang Arena"),
                TeamTemplate("APIA Leichhardt", "Sydney", "AUS", 4, 63, "Lambert Park"),
                TeamTemplate("South Melbourne", "Melbourne", "AUS", 4, 65, "Lakeside Stadium"),
                TeamTemplate("Ba FC", "Ba", "FIJ", 4, 51, "Govind Park")
            )
        )
    )

    val countryDivisionSizes = mapOf(
        "Inglaterra" to listOf(20, 24, 24),
        "Espanha" to listOf(20, 22, 40),
        "Itália" to listOf(20, 20, 60),
        "Alemanha" to listOf(18, 18, 20),
        "França" to listOf(18, 18, 17),
        "Portugal" to listOf(18, 18, 18),
        "Países Baixos" to listOf(18, 20, 18),
        "Bélgica" to listOf(16, 16, 18),
        "Turquia" to listOf(19, 20, 38),
        "Escócia" to listOf(12, 10, 10),
        "Áustria" to listOf(12, 16, 16),
        "Suíça" to listOf(12, 10),
        "Dinamarca" to listOf(12, 12, 12),
        "Noruega" to listOf(16, 16),
        "Suécia" to listOf(16, 16),
        "Polônia" to listOf(18, 18),
        "Tchéquia" to listOf(16, 16, 48),
        "Croácia" to listOf(10, 12, 56),
        "Sérvia" to listOf(16, 16, 18),
        "Grécia" to listOf(14, 14),
        "Brasil" to listOf(20, 20, 20, 96, 15),
        "Argentina" to listOf(30, 36, 40),
        "Colômbia" to listOf(20, 16, 32),
        "Chile" to listOf(16, 16, 32),
        "Uruguai" to listOf(16, 14, 14),
        "Paraguai" to listOf(12, 12, 12),
        "Equador" to listOf(16, 10),
        "Peru" to listOf(19, 14),
        "Bolívia" to listOf(16),
        "Venezuela" to listOf(14, 14),
        "México" to listOf(18, 15, 57),
        "Estados Unidos / Canadá" to listOf(30, 24, 24),
        "Costa Rica" to listOf(12, 18, 16),
        "Guatemala" to listOf(12, 20),
        "Honduras" to listOf(10, 10),
        "Panamá" to listOf(11, 10),
        "El Salvador" to listOf(12, 16),
        "Jamaica" to listOf(14, 20),
        "República Dominicana" to listOf(10),
        "Trinidad e Tobago" to listOf(12),
        "Japão" to listOf(20, 20, 20),
        "Coreia do Sul" to listOf(12, 13, 27),
        "Arábia Saudita" to listOf(18, 18, 18),
        "Emirados Árabes Unidos" to listOf(14, 12),
        "Catar" to listOf(12, 12),
        "Irã" to listOf(16, 18, 28),
        "China" to listOf(16, 16, 36),
        "Austrália" to listOf(13, 12),
        "Egito" to listOf(16, 18),
        "Marrocos" to listOf(16, 16, 16),
        "Tunísia" to listOf(16, 14),
        "África do Sul" to listOf(16, 16)
    )

    val majorTransferMarketCountries = listOf(
        "Brasil", "Argentina", "Inglaterra", "Espanha", "Itália",
        "Alemanha", "França", "Portugal", "Países Baixos", "Arábia Saudita",
        "Estados Unidos / Canadá", "Japão", "México"
    )

    val countryCities = mapOf(
        "Inglaterra" to listOf("London", "Manchester", "Liverpool", "Birmingham", "Leeds", "Newcastle", "Leicester", "Bristol", "Nottingham", "Sheffield", "Southampton", "Norwich", "Brighton", "Wolverhampton", "Bournemouth", "Crystal Palace", "Fulham", "Ipswich", "Derby", "Portsmouth", "Blackburn", "Burnley", "Luton", "Coventry", "Middlesbrough", "Sunderland", "Wrexham", "Bolton", "Peterborough", "Barnsley", "Oxford", "Lincoln", "Blackpool", "Reading", "Wigan"),
        "Espanha" to listOf("Madrid", "Barcelona", "Valencia", "Sevilla", "Bilbao", "Zaragoza", "Malaga", "Murcia", "Las Palmas", "Palma", "Vigo", "Granada", "San Sebastián", "Girona", "Villarreal", "Pamplona", "Getafe", "Vitoria", "Vallecas", "Leganés", "Valladolid", "Espanyol", "Eibar", "Gijón", "Elche", "Tenerife", "Oviedo", "Cádiz", "Deportivo", "Castellón", "Ibiza", "Córdoba", "Huelva", "Burgos", "Santander"),
        "Itália" to listOf("Roma", "Milano", "Napoli", "Torino", "Palermo", "Genova", "Bologna", "Firenze", "Bari", "Catania", "Verona", "Cagliari", "Lecce", "Udine", "Monza", "Empoli", "Salerno", "Venezia", "Sassuolo", "Frosinone", "Parma", "Como", "Cremona", "Spezia", "Pisa", "Brescia", "Reggio Emilia", "Ferrara", "Padova", "Perugia", "Livorno", "Vicenza", "Ancona", "Trieste", "Taranto"),
        "Alemanha" to listOf("Berlin", "Munchen", "Hamburg", "Koln", "Frankfurt", "Stuttgart", "Dusseldorf", "Dortmund", "Leipzig", "Bremen", "Hannover", "Nuremberg", "Leverkusen", "Monchengladbach", "Wolfsburg", "Hoffenheim", "Augsburg", "Mainz", "Freiburg", "Heidenheim", "Darmstadt", "Bochum", "Schalke", "Hertha", "Kaiserslautern", "Karlsruhe", "Rostock", "Dresden", "Bielefeld", "Ingolstadt"),
        "França" to listOf("Paris", "Marseille", "Lyon", "Toulouse", "Nice", "Nantes", "Strasbourg", "Montpellier", "Bordeaux", "Lille", "Rennes", "Reims", "Monaco", "Lens", "Brest", "Le Havre", "Metz", "Lorient", "Clermont", "Auxerre", "Angers", "Saint-Etienne", "Troyes", "Dijon", "Sochaux", "Nancy", "Valenciennes", "Ajaccio", "Bastia", "Guingamp"),
        "Portugal" to listOf("Lisboa", "Porto", "Braga", "Coimbra", "Funchal", "Setubal", "Faro", "Guimaraes", "Aveiro", "Viseu", "Portimao", "Chaves", "Estoril", "Moreira", "Arouca", "Famalicao", "Barcelos", "Rio Ave", "Vila do Conde", "Amadora", "Farense", "Boavista", "Gil Vicente", "Vizela", "Santa Clara", "Nacional", "Feirense", "Leiria", "Penafiel", "Varzim"),
        "Países Baixos" to listOf("Amsterdam", "Rotterdam", "Den Haag", "Utrecht", "Eindhoven", "Groningen", "Arnhem", "Enschede", "Tilburg", "Breda", "Alkmaar", "Nijmegen", "Heerenveen", "Zwolle", "Almere", "Sittard", "Waalwijk", "Volendam", "Emmen", "Leeuwarden", "Maastricht", "Kerkrade", "Venlo", "Deventer", "Doetinchem"),
        "Bélgica" to listOf("Brussels", "Antwerp", "Gent", "Charleroi", "Liege", "Brugge", "Namur", "Mons", "Leuven", "Mechelen", "Anderlecht", "Genk", "Kortrijk", "Eupen", "Westerlo", "Sint-Truiden", "Cercle", "Union SG", "Molenbeek", "Beveren", "Lierse", "Waregem", "Oostende"),
        "Turquia" to listOf("Istanbul", "Ankara", "Izmir", "Bursa", "Adana", "Gaziantep", "Konya", "Antalya", "Kayseri", "Trabzon", "Sivas", "Rize", "Galatasaray", "Fenerbahce", "Besiktas", "Kasimpasa", "Basaksehir", "Alanya", "Hatay", "Samsun", "Ankaragucu", "Karagumruk", "Giresun", "Göztepe", "Denizli", "Genclerbirligi"),
        "Escócia" to listOf("Glasgow", "Edinburgh", "Aberdeen", "Dundee", "Inverness", "Perth", "Paisley", "Falkirk", "Celtic", "Rangers", "Hearts", "Hibernian", "Motherwell", "Kilmarnock", "St Mirren", "Ross County", "Livingston", "St Johnstone"),
        "Áustria" to listOf("Wien", "Salzburg", "Graz", "Linz", "Innsbruck", "Klagenfurt", "Villach", "Wels", "Rapid", "Austria", "Sturm", "LASK", "Hartberg", "Wolfsberg", "Altach", "Lustenau", "Amstetten", "Floridsdorf"),
        "Suíça" to listOf("Zurich", "Geneva", "Basel", "Lausanne", "Bern", "Winterthur", "Lucerne", "St. Gallen", "Young Boys", "Grasshopper", "Servette", "Lugano", "Sion", "Yverdon", "Thun", "Aarau", "Vaduz", "Wil"),
        "Dinamarca" to listOf("Copenhagen", "Aarhus", "Odense", "Aalborg", "Esbjerg", "Randers", "Kolding", "Horsens", "Brondby", "Midtjylland", "Nordsjælland", "Silkeborg", "Viborg", "Vejle", "Hvidovre", "Lyngby", "SønderjyskE", "Fredericia"),
        "Noruega" to listOf("Oslo", "Bergen", "Trondheim", "Stavanger", "Bodo", "Tromso", "Kristiansand", "Alesund", "Glimt", "Molde", "Lillestrom", "Valerenga", "Sandefjord", "HamKam", "Sarpsborg", "Haugesund", "Odd", "Stabæk"),
        "Suécia" to listOf("Stockholm", "Goteborg", "Malmo", "Uppsala", "Vasteras", "Orebro", "Linkoping", "Helsingborg", "AIK", "Djurgården", "Hammarby", "Elfsborg", "Häcken", "Norrköping", "Halmstad", "Kalmar", "Sirius", "Mjällby", "Degerfors", "Varberg"),
        "Polônia" to listOf("Warszawa", "Krakow", "Lodz", "Wroclaw", "Poznan", "Gdansk", "Szczecin", "Bydgoszcz", "Legia", "Lech", "Rakow", "Pogon", "Slask", "Widzew", "Ruch", "Piast", "Gornik", "Jagiellonia", "Zaglebie", "Radomiak"),
        "Tchéquia" to listOf("Praha", "Brno", "Ostrava", "Plzen", "Olomouc", "Liberec", "Ceske Budejovice", "Hradec Kralove", "Sparta", "Slavia", "Viktoria", "Banik", "Slovan", "Mlada Boleslav", "Teplice", "Jablonec", "Pardubice", "Bohemians"),
        "Croácia" to listOf("Zagreb", "Split", "Rijeka", "Osijek", "Zadar", "Pula", "Slavonski Brod", "Karlovac", "Dinamo", "Hajduk", "Lokomotiva", "Gorica", "Varaždin", "Slaven Belupo", "Istra", "Rudeš", "Šibenik", "Cibalia"),
        "Sérvia" to listOf("Beograd", "Novi Sad", "Nis", "Kragujevac", "Subotica", "Leskovac", "Krusevac", "Pancevo", "Crvena Zvezda", "Partizan", "Vojvodina", "Čukarički", "TSC Bačka Palanka", "Novi Pazar", "Voždovac", "Radnički", "Napredak", "Javor"),
        "Grécia" to listOf("Athina", "Thessaloniki", "Patra", "Larisa", "Heraklion", "Volos", "Ioannina", "Chania", "Olympiacos", "Panathinaikos", "AEK", "PAOK", "Aris", "Asteras", "Atromitos", "Lamia", "OFI", "Panserraikos"),
        "Brasil" to listOf("São Paulo", "Rio de Janeiro", "Belo Horizonte", "Porto Alegre", "Curitiba", "Salvador", "Recife", "Fortaleza", "Brasília", "Goiânia", "Santos", "Manaus", "Chapecoense", "Caldas Novas", "Aracaju", "Campinas", "Belém", "Florianópolis"),
        "Argentina" to listOf("Buenos Aires", "Rosario", "Córdoba", "Mendoza", "La Plata", "Tucumán", "Salta", "Santa Fe", "Mar del Plata", "San Juan", "Lanús", "Avellaneda", "Banfield", "Quilmes", "Tigre"),
        "Colômbia" to listOf("Bogotá", "Medellín", "Cali", "Barranquilla", "Cartagena", "Bucaramanga", "Pereira", "Ibagué", "Manizales", "Santa Marta", "Cúcuta", "Pastos", "Tunja", "Neiva"),
        "Chile" to listOf("Santiago", "Valparaíso", "Concepción", "Coquimbo", "Antofagasta", "Temuco", "Rancagua", "Talca", "Arica", "Iquique", "Calama", "La Serena", "Chillán", "Curicó"),
        "Uruguai" to listOf("Montevideo", "Salto", "Paysandú", "Maldonado", "Rivera", "Tacuarembó", "Melo", "Artigas", "Las Piedras", "Colonia", "Florida", "San José", "Minas", "Mercedes"),
        "Paraguai" to listOf("Asunción", "Ciudad del Este", "Luque", "San Lorenzo", "Capiatá", "Lambaré", "Fernando", "Villarrica", "Pedro Juan Caballero", "Encarnación", "Caaguazú", "Itauguá"),
        "Equador" to listOf("Quito", "Guayaquil", "Cuenca", "Santo Domingo", "Machala", "Manta", "Portoviejo", "Loja", "Ambato", "Riobamba", "Ibarra", "Esmeraldas", "Babahoyo", "Tulcán"),
        "Peru" to listOf("Lima", "Arequipa", "Trujillo", "Chiclayo", "Piura", "Iquitos", "Cusco", "Huancayo", "Chimbote", "Tacna", "Pucallpa", "Juliaca", "Ica", "Cajamarca"),
        "Bolívia" to listOf("La Paz", "Santa Cruz", "Cochabamba", "Oruro", "Sucre", "Potosí", "Tarija", "Trinidad", "Sacaba", "Montero", "Quillacollo", "Riberalta", "Yacuiba", "Warnes"),
        "Venezuela" to listOf("Caracas", "Maracaibo", "Valencia", "Barquisimeto", "Maracay", "San Cristóbal", "Mérida", "Barcelona", "Ciudad Guayana", "Maturín", "Barinas", "Valera"),
        "México" to listOf("Ciudad de México", "Guadalajara", "Monterrey", "Puebla", "Tijuana", "León", "Juárez", "Torreón", "Querétaro", "Pachuca", "San Luis", "Mazatlán", "Necaxa", "Toluca"),
        "Estados Unidos / Canadá" to listOf("New York", "Los Angeles", "Chicago", "Toronto", "Vancouver", "Montreal", "Miami", "Seattle", "Atlanta", "Boston", "Houston", "Philadelphia", "Columbus", "Portland", "Nashville", "Orlando", "Cincinnati", "San Jose"),
        "Costa Rica" to listOf("San José", "Alajuela", "Cartago", "Heredia", "Puntarenas", "Limón", "Liberia", "San Isidro", "Guápiles", "Quesada", "Nicoya", "Paraíso"),
        "Guatemala" to listOf("Ciudad de Guatemala", "Quetzaltenango", "Escuintla", "Puerto Barrios", "Cobán", "Chimaltenango", "Antigua", "Mazatenango", "Zacapa", "Jalapa"),
        "Honduras" to listOf("Tegucigalpa", "San Pedro Sula", "La Ceiba", "El Progreso", "Choluteca", "Comayagua", "Juticalpa", "Tocoa", "Olanchito", "Siguatepeque"),
        "Panamá" to listOf("Ciudad de Panamá", "San Miguelito", "Tocumen", "David", "Las Cumbres", "Colón", "La Chorrera", "Penonomé", "Santiago de Veraguas", "Chitré"),
        "El Salvador" to listOf("San Salvador", "Santa Ana", "San Miguel", "Mejicanos", "Soyapango", "Santa Tecla", "Apopa", "Delgado", "Sonsonate", "Usulután"),
        "Jamaica" to listOf("Kingston", "Spanish Town", "Portmore", "Montego Bay", "Mandeville", "May Pen", "Savanna-la-Mar", "Port Antonio", "St. Ann's Bay", "Port Maria"),
        "República Dominicana" to listOf("Santo Domingo", "Santiago", "La Romana", "San Pedro", "San Francisco", "Puerto Plata", "Higüey", "Moca", "La Vega", "San Cristóbal"),
        "Trinidad e Tobago" to listOf("Port of Spain", "Chaguanas", "San Fernando", "Arima", "Point Fortin", "Scarborough", "Sangre Grande", "Siparia", "Tunapuna"),
        "Japão" to listOf("Tokyo", "Yokohama", "Osaka", "Nagoya", "Sapporo", "Kobe", "Fukuoka", "Kyoto", "Saitama", "Hiroshima", "Kawasaki", "Sendai", "Chiba", "Shizuoka"),
        "Coreia do Sul" to listOf("Seoul", "Busan", "Incheon", "Daegu", "Daejeon", "Gwangju", "Suwon", "Ulsan", "Jeonju", "Jeju", "Pohang", "Seongnam", "Chuncheon", "Ansan"),
        "Arábia Saudita" to listOf("Riyadh", "Jeddah", "Mecca", "Medina", "Dammam", "Taif", "Khobar", "Tabuk", "Buraidah", "Khamis Mushait", "Hofuf", "Hail", "Najran", "Abha"),
        "Emirados Árabes Unidos" to listOf("Dubai", "Abu Dhabi", "Sharjah", "Al Ain", "Ajman", "Ras Al Khaimah", "Fujairah", "Umm Al Quwain", "Khor Fakkan", "Kalba"),
        "Catar" to listOf("Doha", "Al Rayyan", "Al Wakrah", "Al Khor", "Umm Salal", "Madinat ash Shamal", "Al Shahaniya", "Al Daayen", "Mesaieed"),
        "Irã" to listOf("Tehran", "Mashhad", "Isfahan", "Karaj", "Shiraz", "Tabriz", "Qom", "Ahvaz", "Kermanshah", "Urmia", "Zahedan", "Rasht", "Kerman", "Yazd"),
        "China" to listOf("Beijing", "Shanghai", "Guangzhou", "Shenzhen", "Wuhan", "Chengdu", "Tianjin", "Nanjing", "Chongqing", "Hangzhou", "Xi'an", "Shenyang", "Harbin", "Dalian"),
        "Austrália" to listOf("Sydney", "Melbourne", "Brisbane", "Perth", "Adelaide", "Canberra", "Hobart", "Darwin", "Newcastle", "Central Coast", "Geelong", "Townsville"),
        "Egito" to listOf("Cairo", "Alexandria", "Giza", "Shubra El Kheima", "Port Said", "Suez", "Luxor", "Mansoura", "Tanta", "Asyut", "Fayoum", "Zagazig", "Aswan", "Damietta"),
        "Marrocos" to listOf("Casablanca", "Rabat", "Fes", "Marrakech", "Tangier", "Agadir", "Oujda", "Kenitra", "Tetouan", "Safi", "Meknes", "Nador", "Laayoune", "Khouribga"),
        "Tunísia" to listOf("Tunis", "Sfax", "Sousse", "Kairouan", "Bizerte", "Gabes", "Ariana", "Gafsa", "Monastir", "Hammamet", "La Marsa", "Nabeul", "Djerba", "Kasserine"),
        "África do Sul" to listOf("Johannesburg", "Cape Town", "Durban", "Pretoria", "Port Elizabeth", "Bloemfontein", "Nelspruit", "Polokwane", "Rustenburg", "East London", "Kimberley", "Pietermaritzburg")
    )

    val staticTeams = mapOf(
        "Brasil" to listOf(
            TeamTemplate("Flamengo", "Rio de Janeiro", "RJ", 1, 86, "Maracanã"),
            TeamTemplate("Palmeiras", "São Paulo", "SP", 1, 85, "Allianz Parque"),
            TeamTemplate("Atlético Mineiro", "Belo Horizonte", "MG", 1, 83, "Arena MRV"),
            TeamTemplate("Cruzeiro", "Belo Horizonte", "MG", 1, 81, "Mineirão"),
            TeamTemplate("São Paulo", "São Paulo", "SP", 1, 82, "Morumbis"),
            TeamTemplate("Fluminense", "Rio de Janeiro", "RJ", 1, 80, "Maracanã"),
            TeamTemplate("Grêmio", "Porto Alegre", "RS", 1, 79, "Arena do Grêmio"),
            TeamTemplate("Internacional", "Porto Alegre", "RS", 1, 80, "Beira-Rio"),
            TeamTemplate("Botafogo", "Rio de Janeiro", "RJ", 1, 82, "Nilton Santos"),
            TeamTemplate("Corinthians", "São Paulo", "SP", 1, 78, "Neo Química Arena"),
            TeamTemplate("Vasco da Gama", "Rio de Janeiro", "RJ", 2, 75, "São Januário"),
            TeamTemplate("Santos", "Santos", "SP", 2, 76, "Vila Belmiro"),
            TeamTemplate("Bahia", "Salvador", "BA", 2, 74, "Arena Fonte Nova"),
            TeamTemplate("Fortaleza", "Fortaleza", "CE", 2, 75, "Castelão"),
            TeamTemplate("América Mineiro", "Belo Horizonte", "MG", 2, 73, "Independência"),
            TeamTemplate("Sport Recife", "Recife", "PE", 2, 71, "Ilha do Retiro"),
            TeamTemplate("Coritiba", "Curitiba", "PR", 2, 70, "Couto Pereira"),
            TeamTemplate("Goiás", "Goiânia", "GO", 2, 69, "Serrinha"),
            TeamTemplate("Ceará", "Fortaleza", "CE", 2, 71, "Castelão"),
            TeamTemplate("Novorizontino", "Novo Horizonte", "SP", 2, 68, "Jorge Biasi"),
            TeamTemplate("Paysandu", "Belém", "PA", 3, 64, "Curuzu"),
            TeamTemplate("Amazonas FC", "Manaus", "AM", 3, 63, "Arena da Amazônia"),
            TeamTemplate("Vila Nova", "Goiânia", "GO", 3, 62, "OBA"),
            TeamTemplate("Operário", "Ponta Grossa", "PR", 3, 61, "Germano Krüger"),
            TeamTemplate("Chapecoense", "Chapecó", "SC", 3, 63, "Arena Condá"),
            TeamTemplate("Ponte Preta", "Campinas", "SP", 3, 62, "Moisés Lucarelli"),
            TeamTemplate("Ituano", "Itu", "SP", 3, 60, "Novelli Júnior"),
            TeamTemplate("Mirassol", "Mirassol", "SP", 3, 65, "José Maia"),
            TeamTemplate("Guarani", "Campinas", "SP", 3, 60, "Brinco de Ouro"),
            TeamTemplate("Athletic Club", "São João del Rei", "MG", 3, 61, "Arena Unimed")
        ),
        "Argentina" to listOf(
            TeamTemplate("River Plate", "Buenos Aires", "BA", 1, 84, "Monumental de Núñez"),
            TeamTemplate("Boca Juniors", "Buenos Aires", "BA", 1, 83, "La Bombonera"),
            TeamTemplate("Racing Club", "Avellaneda", "BA", 1, 81, "El Cilindro"),
            TeamTemplate("Independiente", "Avellaneda", "BA", 1, 79, "Libertadores de América"),
            TeamTemplate("San Lorenzo", "Buenos Aires", "BA", 1, 78, "Nuevo Gasómetro"),
            TeamTemplate("Estudiantes LP", "La Plata", "BA", 1, 80, "Jorge Luis Hirschi"),
            TeamTemplate("Vélez Sarsfield", "Buenos Aires", "BA", 1, 79, "José Amalfitani"),
            TeamTemplate("Lanús", "Lanús", "BA", 1, 78, "La Fortaleza"),
            TeamTemplate("Talleres Córdoba", "Córdoba", "CB", 1, 81, "Mario Alberto Kempes"),
            TeamTemplate("Newell's Old Boys", "Rosario", "SF", 1, 77, "Marcelo Bielsa"),
            TeamTemplate("Rosario Central", "Rosario", "SF", 2, 75, "Gigante de Arroyito"),
            TeamTemplate("Huracán", "Buenos Aires", "BA", 2, 74, "Tomás Ducó"),
            TeamTemplate("Argentinos Juniors", "Buenos Aires", "BA", 2, 75, "Diego Maradona"),
            TeamTemplate("Belgrano", "Córdoba", "CB", 2, 73, "Julio Villagra"),
            TeamTemplate("Defensa y Justicia", "Florencio Varela", "BA", 2, 74, "Norberto Tomaghello"),
            TeamTemplate("Banfield", "Banfield", "BA", 2, 71, "Florencio Sola"),
            TeamTemplate("Gimnasia LP", "La Plata", "BA", 2, 72, "Juan Zerillo"),
            TeamTemplate("Unión Santa Fe", "Santa Fe", "SF", 2, 71, "15 de Abril"),
            TeamTemplate("Atlético Tucumán", "Tucumán", "TM", 2, 72, "José Fierro"),
            TeamTemplate("Godoy Cruz", "Mendoza", "MZ", 2, 75, "Malvinas Argentinas"),
            TeamTemplate("Colón de Santa Fe", "Santa Fe", "SF", 3, 66, "Brigadier López"),
            TeamTemplate("Quilmes", "Quilmes", "BA", 3, 64, "Centenario"),
            TeamTemplate("Platense", "Vicente López", "BA", 3, 65, "Ciudad de Vicente López"),
            TeamTemplate("Tigre", "Victoria", "BA", 3, 63, "José Dellagiovanna"),
            TeamTemplate("Instituto ACC", "Córdoba", "CB", 3, 65, "Monumental de Alta Córdoba"),
            TeamTemplate("Barracas Central", "Buenos Aires", "BA", 3, 63, "Claudio Tapia"),
            TeamTemplate("Central Córdoba", "Santiago", "SE", 3, 62, "Alfredo Terrera"),
            TeamTemplate("Sarmiento Junín", "Junín", "BA", 3, 61, "Eva Perón"),
            TeamTemplate("Deportivo Riestra", "Buenos Aires", "BA", 3, 60, "Guillermo Laza"),
            TeamTemplate("Independiente Riv.", "Mendoza", "MZ", 3, 62, "Bautista Gargantini")
        ),
        "Inglaterra" to listOf(
            TeamTemplate("Manchester City", "Manchester", "MNC", 1, 88, "Etihad Stadium"),
            TeamTemplate("Arsenal FC", "London", "LON", 1, 86, "Emirates Stadium"),
            TeamTemplate("Liverpool FC", "Liverpool", "LIV", 1, 87, "Anfield"),
            TeamTemplate("Chelsea FC", "London", "LON", 1, 83, "Stamford Bridge"),
            TeamTemplate("Manchester United", "Manchester", "MNC", 1, 82, "Old Trafford"),
            TeamTemplate("Tottenham Hotspur", "London", "LON", 1, 81, "Tottenham Stadium"),
            TeamTemplate("Aston Villa", "Birmingham", "BIR", 1, 82, "Villa Park"),
            TeamTemplate("Newcastle United", "Newcastle", "NEW", 1, 81, "St James' Park"),
            TeamTemplate("West Ham United", "London", "LON", 1, 79, "London Stadium"),
            TeamTemplate("Everton FC", "Liverpool", "LIV", 1, 77, "Goodison Park"),
            TeamTemplate("Leicester City", "Leicester", "LEI", 2, 76, "King Power Stadium"),
            TeamTemplate("Leeds United", "Leeds", "LEE", 2, 75, "Elland Road"),
            TeamTemplate("Southampton FC", "Southampton", "SOU", 2, 74, "St Mary's Stadium"),
            TeamTemplate("Ipswich Town", "Ipswich", "IPS", 2, 73, "Portman Road"),
            TeamTemplate("West Bromwich", "West Bromwich", "WBA", 2, 72, "The Hawthorns"),
            TeamTemplate("Norwich City", "Norwich", "NOR", 2, 71, "Carrow Road"),
            TeamTemplate("Coventry City", "Coventry", "COV", 2, 70, "Coventry Arena"),
            TeamTemplate("Middlesbrough", "Middlesbrough", "MID", 2, 71, "Riverside Stadium"),
            TeamTemplate("Hull City", "Hull", "HUL", 2, 69, "MKM Stadium"),
            TeamTemplate("Sunderland AFC", "Sunderland", "SUN", 2, 70, "Stadium of Light"),
            TeamTemplate("Derby County", "Derby", "DER", 3, 65, "Pride Park Stadium"),
            TeamTemplate("Portsmouth FC", "Portsmouth", "POR", 3, 66, "Fratton Park"),
            TeamTemplate("Bolton Wanderers", "Bolton", "BOL", 3, 64, "Toughsheet Stadium"),
            TeamTemplate("Peterborough Utd", "Peterborough", "PET", 3, 63, "Weston Homes Stadium"),
            TeamTemplate("Barnsley FC", "Barnsley", "BAR", 3, 62, "Oakwell"),
            TeamTemplate("Oxford United", "Oxford", "OXF", 3, 61, "Kassam Stadium"),
            TeamTemplate("Lincoln City", "Lincoln", "LIN", 3, 60, "Sincil Bank"),
            TeamTemplate("Blackpool FC", "Blackpool", "BLA", 3, 62, "Bloomfield Road"),
            TeamTemplate("Reading FC", "Reading", "REA", 3, 61, "Select Car Leasing Stadium"),
            TeamTemplate("Wigan Athletic", "Wigan", "WIG", 3, 60, "DW Stadium")
        ),
        "Espanha" to listOf(
            TeamTemplate("Real Madrid", "Madrid", "MDR", 1, 89, "Santiago Bernabéu"),
            TeamTemplate("Barcelona", "Barcelona", "BCN", 1, 87, "Camp Nou"),
            TeamTemplate("Atlético de Madrid", "Madrid", "MDR", 1, 84, "Cívitas Metropolitano"),
            TeamTemplate("Girona", "Girona", "GIR", 1, 80, "Montilivi"),
            TeamTemplate("Real Sociedad", "San Sebastián", "SSG", 1, 81, "Reale Arena"),
            TeamTemplate("Athletic Bilbao", "Bilbao", "BIL", 1, 82, "San Mamés"),
            TeamTemplate("Real Betis", "Seville", "SEV", 1, 80, "Benito Villamarín"),
            TeamTemplate("Villarreal", "Villarreal", "VIL", 1, 79, "Estádio de la Cerâmica"),
            TeamTemplate("Sevilla FC", "Seville", "SEV", 1, 78, "Ramón Sánchez Pizjuán"),
            TeamTemplate("Valencia CF", "Valencia", "VAL", 1, 77, "Mestalla"),
            TeamTemplate("Espanyol", "Barcelona", "BCN", 2, 75, "Stage Front Stadium"),
            TeamTemplate("Real Zaragoza", "Zaragoza", "ZAR", 2, 73, "La Romareda"),
            TeamTemplate("Real Valladolid", "Valladolid", "VAL", 2, 74, "José Zorrilla"),
            TeamTemplate("Eibar", "Eibar", "EIB", 2, 72, "Ipurua"),
            TeamTemplate("Leganés", "Leganés", "LEG", 2, 73, "Butarque"),
            TeamTemplate("Sporting Gijón", "Gijón", "GIJ", 2, 71, "El Molinón"),
            TeamTemplate("Levante UD", "Valencia", "VAL", 2, 72, "Ciutat de València"),
            TeamTemplate("Elche CF", "Elche", "ELC", 2, 71, "Martínez Valero"),
            TeamTemplate("Tenerife", "Tenerife", "TEN", 2, 70, "Heliodoro Rodríguez"),
            TeamTemplate("Real Oviedo", "Oviedo", "OVI", 2, 72, "Carlos Tartiere"),
            TeamTemplate("Deportivo La Coruña", "La Coruña", "COR", 3, 67, "Riazor"),
            TeamTemplate("Málaga CF", "Málaga", "MAL", 3, 66, "La Rosaleda"),
            TeamTemplate("Castellón", "Castellón", "CAS", 3, 65, "Castalia"),
            TeamTemplate("Ibiza", "Ibiza", "IBZ", 3, 64, "Can Misses"),
            TeamTemplate("Córdoba CF", "Córdoba", "COR", 3, 65, "El Arcángel"),
            TeamTemplate("Recreativo Huelva", "Huelva", "HUE", 3, 63, "Nuevo Colombino"),
            TeamTemplate("Real Murcia", "Murcia", "MUR", 3, 62, "Nueva Condomina"),
            TeamTemplate("Ponferradina", "Ponferrada", "PON", 3, 63, "El Toralín"),
            TeamTemplate("Algeciras CF", "Algeciras", "ALG", 3, 60, "Nuevo Mirador"),
            TeamTemplate("AD Ceuta", "Ceuta", "CEU", 3, 61, "Alfonso Murube")
        )
    )

    fun countryStateCode(country: String): String {
        return when (country) {
            "Brasil" -> listOf("SP", "RJ", "MG", "RS", "PR", "BA", "CE").random()
            "Argentina" -> listOf("BA", "SF", "CB", "MZ", "TM").random()
            "Inglaterra" -> listOf("LON", "MNC", "LIV", "BIR", "NEW").random()
            "Espanha" -> listOf("MDR", "BCN", "SEV", "VAL", "BIL").random()
            "Itália" -> listOf("LOM", "LAZ", "CAM", "TUS", "EMI").random()
            "Alemanha" -> listOf("BAV", "NRW", "BER", "HAM", "SAX").random()
            "França" -> listOf("IDF", "PAC", "ARA", "HDF", "NOR").random()
            else -> "DIV"
        }
    }

    fun getFirstNamesForCountry(country: String): List<String> {
        return when (country) {
            "Brasil" -> listOf("Gabriel", "Lucas", "Pedro", "Marcos", "Bruno", "Matheus", "Rafael", "Diego", "Gustavo", "Felipe", "Thiago", "Vinícius", "Rodrigo", "Eduardo", "Igor", "João", "Arthur", "Guilherme")
            "Argentina", "Espanha", "Colômbia", "Chile", "Uruguai", "Paraguai", "Equador", "Peru", "Bolívia", "Venezuela", "México", "Costa Rica", "Guatemala", "Honduras", "Panamá", "El Salvador", "República Dominicana" -> 
                listOf("Lautaro", "Enzo", "Joaquín", "Mateo", "Thiago", "Valentín", "Bautista", "Nicolás", "Julián", "Gonzalo", "Rodrigo", "Leandro", "Alexis", "Lionel", "Ángel", "Marcos", "Lucas", "Alejandro", "Carlos", "Juan", "Luis", "Mateo", "Santiago")
            "Inglaterra", "Estados Unidos / Canadá", "Jamaica", "Trinidad e Tobago", "Austrália" -> 
                listOf("Harry", "John", "Jack", "Mason", "Marcus", "James", "Charlie", "George", "Oliver", "William", "Jude", "Bukayo", "Declan", "Cole", "Trent", "Phil", "Kyle", "Mason", "Jordan", "Robert", "David", "Michael")
            "Itália" -> listOf("Alessandro", "Lorenzo", "Francesco", "Leonardo", "Andrea", "Mattia", "Gabriele", "Riccardo", "Tommaso", "Davide", "Giuseppe", "Marco", "Antonio", "Federico", "Giovanni")
            "Alemanha", "Áustria", "Suíça" -> listOf("Lukas", "Leon", "Finn", "Jonas", "Luis", "Maximilian", "Felix", "Noah", "Paul", "Elias", "Ben", "Emil", "Thomas", "Stefan", "Andreas", "Michael")
            "França", "Bélgica" -> listOf("Lucas", "Hugo", "Arthur", "Raphael", "Jules", "Leo", "Maël", "Gabriel", "Louis", "Noah", "Kylian", "Antoine", "Pierre", "Jean", "Mathieu")
            "Portugal" -> listOf("João", "Francisco", "Santiago", "Afonso", "Duarte", "Tomás", "Lourenço", "Rodrigo", "Martim", "Miguel", "Diogo", "Tiago", "Rui", "Pedro", "Manuel")
            "Países Baixos" -> listOf("Sem", "Lucas", "Luuk", "Daan", "Milan", "Levi", "Noam", "Finn", "Liam", "Bram", "Thijs", "Sven", "Jan", "Peter")
            "Turquia" -> listOf("Yusuf", "Miraç", "Eymen", "Ömer", "Mustafa", "Ahmet", "Mehmet", "Ali", "Can", "Burak", "Hakan", "Emre", "Arda")
            "Escócia" -> listOf("Callum", "Lewis", "James", "Logan", "Alexander", "Rory", "Brodie", "Finlay", "Andrew", "Scott", "Craig")
            "Dinamarca", "Noruega", "Suécia" -> listOf("Oliver", "William", "Noah", "Emil", "Victor", "Magnus", "Lucas", "Oliver", "Oscar", "Erik", "Karl", "Anders", "Lars", "Sven")
            "Polônia" -> listOf("Antoni", "Jakub", "Jan", "Szymon", "Aleksander", "Franciszek", "Filip", "Mikołaj", "Robert", "Mariusz", "Krzysztof")
            "Tchéquia" -> listOf("Jakub", "Jan", "Tomáš", "Matyáš", "Adam", "Filip", "Vojtěch", "Petr", "Pavel", "Martin")
            "Croácia", "Sérvia" -> listOf("Luka", "Ivan", "Marko", "David", "Filip", "Josip", "Karlo", "Mateo", "Nemanja", "Nikola", "Milan", "Dragan")
            "Grécia" -> listOf("Georgios", "Konstantinos", "Ioannis", "Dimitrios", "Nikolaos", "Panagiotis", "Vasilios", "Christos", "Andreas")
            "Japão" -> listOf("Hiroto", "Ren", "Haruto", "Yuto", "Sota", "Yuma", "Itsuki", "Koki", "Daiki", "Takuya", "Kenji", "Takashi")
            "Coreia do Sul" -> listOf("Min-jun", "Seo-jun", "Ye-jun", "Ji-hoon", "Hyun-woo", "Woo-jin", "Min-jae", "Heung-min", "Sang-woo")
            "Arábia Saudita", "Emirados Árabes Unidos", "Catar", "Irã", "Egito", "Marrocos", "Tunísia" -> 
                listOf("Mohamed", "Ahmed", "Youssef", "Ali", "Hassan", "Salem", "Yasir", "Fahad", "Abdul", "Omar", "Tariq", "Khalid")
            "China" -> listOf("Wei", "Yi", "Hao", "Lei", "Fan", "Bo", "Jun", "Jian", "Ying", "Zhe", "Chen", "Lin")
            "África do Sul" -> listOf("Sipho", "Thabo", "Bongani", "Lungelo", "Kabelo", "Luyanda", "Bandile", "Gift", "Victor", "Ronwen")
            else -> listOf("John", "David", "Michael", "Robert", "James", "William", "Charles", "Thomas")
        }
    }

    fun getLastNamesForCountry(country: String): List<String> {
        return when (country) {
            "Brasil" -> listOf("Silva", "Santos", "Souza", "Oliveira", "Pereira", "Rodrigues", "Almeida", "Nascimento", "Lima", "Araújo", "Costa", "Gomes", "Martins", "Barbosa", "Rocha", "Melo")
            "Argentina", "Espanha", "Colômbia", "Chile", "Uruguai", "Paraguai", "Equador", "Peru", "Bolívia", "Venezuela", "México", "Costa Rica", "Guatemala", "Honduras", "Panamá", "El Salvador", "República Dominicana" -> 
                listOf("Fernández", "Rodríguez", "González", "Martínez", "López", "Gómez", "Díaz", "Álvarez", "Romero", "Sosa", "Medina", "Herrera", "Blanco", "Pérez", "García", "Hernández", "Sanchez", "Ramirez", "Torres", "Flores")
            "Inglaterra", "Estados Unidos / Canadá", "Jamaica", "Trinidad e Tobago", "Austrália" -> 
                listOf("Smith", "Jones", "Taylor", "Williams", "Brown", "Davies", "Evans", "Wilson", "Thomas", "Roberts", "Johnson", "Walker", "Hall", "White", "Green")
            "Itália" -> listOf("Rossi", "Ferrari", "Russo", "Bianchi", "Romano", "Colombo", "Ricci", "Marino", "Greco", "Bruno", "Gallo", "Conti", "De Luca", "Costa")
            "Alemanha", "Áustria", "Suíça" -> listOf("Müller", "Schmidt", "Schneider", "Fischer", "Weber", "Meyer", "Wagner", "Becker", "Schulz", "Hoffmann", "Bauer", "Richter")
            "França", "Bélgica" -> listOf("Martin", "Bernard", "Dubois", "Thomas", "Robert", "Richard", "Petit", "Durand", "Leroy", "Moreau", "Simon", "Michel")
            "Portugal" -> listOf("Silva", "Santos", "Ferreira", "Pereira", "Oliveira", "Costa", "Rodrigues", "Martins", "Jesus", "Pinto", "Gomes", "Sousa")
            "Países Baixos" -> listOf("de Jong", "de Vries", "Jansen", "van de Berg", "Bakker", "Smit", "Meijer", "Bos", "Dekker", "Visser")
            "Turquia" -> listOf("Yılmaz", "Kaya", "Demir", "Şahin", "Çelik", "Yıldız", "Yıldırım", "Öztürk", "Aydın", "Özdemir", "Arslan")
            "Escócia" -> listOf("Smith", "MacDonald", "Brown", "Robertson", "Campbell", "Thomson", "Stewart", "Anderson", "Scott", "Murray")
            "Dinamarca", "Noruega", "Suécia" -> listOf("Nielsen", "Jensen", "Hansen", "Pedersen", "Andersen", "Larsen", "Sorensen", "Rasmussen", "Johansen", "Olsen")
            "Polônia" -> listOf("Nowak", "Kowalski", "Wiśniewski", "Wójcik", "Kowalczyk", "Kamiński", "Lewandowski", "Zieliński", "Szymański")
            "Tchéquia" -> listOf("Novák", "Svoboda", "Novotný", "Dvořák", "Černý", "Procházka", "Kučera", "Veselý", "Krejčí")
            "Croácia", "Sérvia" -> listOf("Horvat", "Kovačević", "Babić", "Marić", "Jurić", "Novak", "Kovačić", "Petrović", "Jovanović", "Nikolić")
            "Grécia" -> listOf("Papadopoulos", "Papageorgiou", "Karagiannis", "Vlahos", "Angelopoulos", "Nikolaou", "Dimitriou", "Vasiliou")
            "Japão" -> listOf("Sato", "Suzuki", "Takahashi", "Tanaka", "Watanabe", "Ito", "Yamamoto", "Nakamura", "Kobayashi", "Saito")
            "Coreia do Sul" -> listOf("Kim", "Lee", "Park", "Choi", "Jung", "Kang", "Cho", "Yoon", "Jang", "Lim")
            "Arábia Saudita", "Emirados Árabes Unidos", "Catar", "Irã", "Egito", "Marrocos", "Tunísia" -> 
                listOf("Salah", "Moustafa", "Ali", "Hassan", "Ibrahim", "Mansour", "Gharbi", "Farsi", "Al-Fayegh", "Al-Harbi", "Al-Dawsari")
            "China" -> listOf("Wang", "Li", "Zhang", "Liu", "Chen", "Yang", "Huang", "Zhao", "Wu", "Zhou")
            "África do Sul" -> listOf("Dlamini", "Ndlovu", "Khumalo", "Mokoena", "Sibanda", "Zulu", "Williams", "Botha", "Pretorius")
            else -> listOf("Smith", "Johnson", "Williams", "Brown", "Jones", "Miller", "Davis", "Wilson")
        }
    }

    fun generateTeamsForCountry(country: String, sizes: List<Int>, preDefined: List<TeamTemplate>): List<TeamTemplate> {
        val list = mutableListOf<TeamTemplate>()
        val random = java.util.Random()
        
        for (divisionIndex in sizes.indices) {
            val div = divisionIndex + 1
            val requestedCount = sizes[divisionIndex]
            val existingInDiv = preDefined.filter { it.division == div }
            
            // Add existing ones first
            list.addAll(existingInDiv.take(requestedCount))
            
            // Generate missing ones
            val missingCount = requestedCount - existingInDiv.size
            if (missingCount > 0) {
                val cities = countryCities[country] ?: listOf("Capital", "Cidade A", "Cidade B", "Cidade C", "Cidade D")
                val prefixes = listOf("Atlético", "Real", "Deportivo", "Sport", "Inter", "FC", "Club", "União", "Mundial")
                val suffixes = listOf("FC", "City", "United", "Athletic", "Sporting", "AC", "Sociedade")
                
                for (i in 0 until missingCount) {
                    val city = cities[i % cities.size]
                    val name = when (random.nextInt(4)) {
                        0 -> "${prefixes.random()} $city"
                        1 -> "$city ${suffixes.random()}"
                        2 -> city
                        else -> "$city FC"
                    }
                    
                    // Ensure unique name
                    var uniqueName = name
                    var suffixIndex = 1
                    while (list.any { it.name == uniqueName } || preDefined.any { it.name == uniqueName }) {
                        uniqueName = "$name $suffixIndex"
                        suffixIndex++
                    }
                    
                    val baseRating = when (div) {
                        1 -> 75 + random.nextInt(11) // 75-85
                        2 -> 67 + random.nextInt(9)  // 67-75
                        3 -> 58 + random.nextInt(9)  // 58-66
                        else -> 45 + random.nextInt(13) // 45-57
                    }
                    
                    list.add(
                        TeamTemplate(
                            name = uniqueName,
                            city = city,
                            state = countryStateCode(country),
                            division = div,
                            rating = baseRating,
                            stadium = "Arena $city"
                        )
                    )
                }
            }
        }
        return list
    }

    val countriesMap: Map<String, CountryData> by lazy {
        val map = mutableMapOf<String, CountryData>()
        for (country in GlobalFootballSystem.keys) {
            val sizes = countryDivisionSizes[country] ?: listOf(20, 20, 20)
            val cont = GlobalFootballSystem.countries.find { it.name == country }?.confederation ?: "UEFA"
            
            val preDefined = originalMap[country]?.teams ?: emptyList()
            val generatedTeams = generateTeamsForCountry(country, sizes, preDefined)
            
            map[country] = CountryData(
                continent = when (cont) {
                    "UEFA" -> "Europa"
                    "CONMEBOL" -> "América do Sul"
                    "CONCACAF" -> "América do Norte"
                    "CAF" -> "África"
                    "AFC" -> "Ásia"
                    "OFC" -> "Oceania"
                    else -> "Europa"
                },
                firstNames = getFirstNamesForCountry(country),
                lastNames = getLastNamesForCountry(country),
                teams = generatedTeams
            )
        }
        map
    }

    fun getTeamsForCountry(country: String): List<TeamTemplate> {
        return countriesMap[country]?.teams ?: countriesMap["Brasil"]!!.teams
    }

    fun getCountryInfo(country: String): CountryData {
        return countriesMap[country] ?: countriesMap["Brasil"]!!
    }

private fun Random.safeNextInt(fromInclusive: Int, toInclusive: Int): Int {
    val min = minOf(fromInclusive, toInclusive)
    val max = maxOf(fromInclusive, toInclusive)
    if (min == max) return min
    return nextInt(min, max + 1)
}

    fun generateRosterForTeam(teamId: Long, teamRating: Int, teamName: String, country: String): List<Player> {
        val list = mutableListOf<Player>()
        val rand = Random(teamId + teamRating * 17L)

        val positions = listOf(
            // GOLEIROS (3)
            "GOL", "GOL", "GOL",
            // DEFESA (9: 5 ZAG, 2 LD, 2 LE = 4 LAT)
            "ZAG", "ZAG", "ZAG", "ZAG", "ZAG",
            "LAT", "LAT", "LAT", "LAT",
            // MEIO-CAMPO (9: 3 Volantes contenção, 2 Volantes transição = 5 VOL, 4 Meias de criação = 4 MEI)
            "VOL", "VOL", "VOL", "VOL", "VOL",
            "MEI", "MEI", "MEI", "MEI",
            // ATAQUE (9: 5 Pontas, 4 Centroavantes = 9 ATA)
            "ATA", "ATA", "ATA", "ATA", "ATA", "ATA", "ATA", "ATA", "ATA"
        )

        val countryData = countriesMap[country] ?: countriesMap["Brasil"]!!
        val firstNames = countryData.firstNames
        val lastNames = countryData.lastNames

        val realStars = getRealStarsForTeam(teamName)

        val starterLimits = mapOf("GOL" to 1, "ZAG" to 2, "LAT" to 2, "VOL" to 2, "MEI" to 2, "ATA" to 2)
        val currentPosCounts = mutableMapOf<String, Int>()

        for (i in positions.indices) {
            val pos = positions[i]
            val matchedStar = realStars.find { it.position == pos && list.none { p -> p.name == it.name } }
            
            val name = if (matchedStar != null) {
                matchedStar.name
            } else {
                val firstName = firstNames[rand.nextInt(firstNames.size)]
                val lastName = lastNames[rand.nextInt(lastNames.size)]
                "$firstName $lastName"
            }

            val force = if (matchedStar != null) {
                matchedStar.force.coerceIn(15, 99)
            } else {
                (teamRating + rand.safeNextInt(-5, 5)).coerceIn(15, 99)
            }

            val age = if (matchedStar != null) {
                matchedStar.age.coerceIn(17, 38)
            } else {
                when (rand.nextDouble()) {
                    in 0.0..0.2 -> rand.safeNextInt(17, 20)
                    in 0.2..0.7 -> rand.safeNextInt(21, 28)
                    else -> rand.safeNextInt(29, 38)
                }
            }

            val contractWeeks = rand.safeNextInt(26, 155)

            val currentCount = currentPosCounts.getOrDefault(pos, 0)
            val isStarter = currentCount < (starterLimits[pos] ?: 0)
            currentPosCounts[pos] = currentCount + 1

            val demandLevels = listOf("low", "medium", "high")
            val demand = demandLevels[rand.nextInt(demandLevels.size)]

            val finishingAttr = when (pos) {
                "ATA" -> rand.safeNextInt(force - 3, force + 4)
                "MEI" -> rand.safeNextInt(force - 8, force + 1)
                "GOL" -> rand.safeNextInt(5, 15)
                else -> rand.safeNextInt(force / 3, force / 2)
            }.coerceIn(10, 99)

            val passingAttr = when (pos) {
                "MEI", "VOL", "LAT" -> rand.safeNextInt(force - 4, force + 3)
                "ATA" -> rand.safeNextInt(force - 10, force)
                "GOL" -> rand.safeNextInt(15, 45)
                else -> rand.safeNextInt(force / 2, force * 2 / 3)
            }.coerceIn(10, 99)

            val paceAttr = when (pos) {
                "ATA", "LAT" -> rand.safeNextInt(force - 2, force + 5)
                "MEI", "ZAG" -> rand.safeNextInt(force - 10, force + 1)
                "GOL" -> rand.safeNextInt(20, 50)
                else -> rand.safeNextInt(force - 8, force + 1)
            }.coerceIn(10, 99)

            val strengthAttr = when (pos) {
                "ZAG", "VOL" -> rand.safeNextInt(force - 2, force + 5)
                "ATA", "GOL" -> rand.safeNextInt(force - 8, force + 1)
                else -> rand.safeNextInt(force - 15, force)
            }.coerceIn(10, 99)

            val visionAttr = when (pos) {
                "MEI" -> rand.safeNextInt(force - 3, force + 4)
                "VOL", "LAT" -> rand.safeNextInt(force - 10, force + 1)
                else -> rand.safeNextInt(15, force - 5)
            }.coerceIn(10, 99)

            val defenseAttr = when (pos) {
                "ZAG", "VOL" -> rand.safeNextInt(force - 3, force + 4)
                "GOL" -> rand.safeNextInt(force - 2, force + 5)
                "LAT" -> rand.safeNextInt(force - 8, force + 1)
                else -> rand.safeNextInt(10, 40)
            }.coerceIn(10, 99)

            val basePlayer = Player(
                teamId = teamId,
                name = name,
                age = age,
                nationality = country,
                position = pos,
                force = force,
                energy = 100,
                moral = rand.safeNextInt(75, 94),
                salary = 0L,
                contractDurationWeeks = contractWeeks,
                isFromAcademy = false,
                isStarter = isStarter,
                careerApps = rand.safeNextInt(0, 150),
                careerGoals = if (pos == "ATA" || pos == "MEI") rand.safeNextInt(0, 55) else rand.safeNextInt(0, 8),
                demand_level = demand,
                finishing = finishingAttr,
                passing = passingAttr,
                pace = paceAttr,
                strength = strengthAttr,
                vision = visionAttr,
                defense = defenseAttr
            )

            val mv = basePlayer.calculateMarketValue()
            val minP = (mv * 0.8).toLong().coerceAtLeast(30000L)
            val maxP = (mv * 1.3).toLong().coerceAtLeast(50000L)

            val finalPlayer = basePlayer.copy(
                market_value = mv,
                min_price = minP,
                max_price = maxP,
                salary = basePlayer.calculateSalary(teamRating.toDouble())
            )

            list.add(finalPlayer)
        }
        return list
    }

    private data class StarTemplate(val name: String, val position: String, val force: Int, val age: Int)

    private fun getRealStarsForTeam(teamName: String): List<StarTemplate> {
        return when (teamName) {
            "Real Madrid" -> listOf(
                StarTemplate("Kylian Mbappé", "ATA", 95, 27),
                StarTemplate("Vinícius Júnior", "ATA", 95, 25),
                StarTemplate("Jude Bellingham", "MEI", 93, 22),
                StarTemplate("Rodrygo Goes", "ATA", 88, 25),
                StarTemplate("Federico Valverde", "MEI", 89, 27),
                StarTemplate("Éder Militão", "ZAG", 87, 28),
                StarTemplate("Antonio Rüdiger", "ZAG", 88, 33),
                StarTemplate("Dani Carvajal", "LAT", 86, 34),
                StarTemplate("Thibaut Courtois", "GOL", 91, 34)
            )
            "Manchester City" -> listOf(
                StarTemplate("Erling Haaland", "ATA", 95, 25),
                StarTemplate("Kevin De Bruyne", "MEI", 93, 34),
                StarTemplate("Phil Foden", "MEI", 91, 26),
                StarTemplate("Rodri", "VOL", 94, 29),
                StarTemplate("Bernardo Silva", "MEI", 88, 31),
                StarTemplate("Rúben Dias", "ZAG", 89, 29),
                StarTemplate("John Stones", "ZAG", 86, 32),
                StarTemplate("Josko Gvardiol", "LAT", 86, 24),
                StarTemplate("Ederson Moraes", "GOL", 89, 32)
            )
            "FC Barcelona", "Barcelona" -> listOf(
                StarTemplate("Robert Lewandowski", "ATA", 90, 37),
                StarTemplate("Lamine Yamal", "ATA", 91, 18),
                StarTemplate("Raphinha", "MEI", 89, 29),
                StarTemplate("Pedri", "MEI", 88, 23),
                StarTemplate("Gavi", "VOL", 86, 21),
                StarTemplate("Ronald Araújo", "ZAG", 88, 27),
                StarTemplate("Jules Koundé", "LAT", 86, 27),
                StarTemplate("Marc-André ter Stegen", "GOL", 88, 34)
            )
            "Inter Miami CF" -> listOf(
                StarTemplate("Lionel Messi", "ATA", 94, 39),
                StarTemplate("Luis Suárez", "ATA", 86, 39),
                StarTemplate("Sergio Busquets", "VOL", 83, 37),
                StarTemplate("Jordi Alba", "LAT", 82, 37),
                StarTemplate("Drake Callender", "GOL", 74, 28)
            )
            "Al Nassr FC" -> listOf(
                StarTemplate("Cristiano Ronaldo", "ATA", 92, 41),
                StarTemplate("Sadio Mané", "ATA", 85, 34),
                StarTemplate("Anderson Talisca", "MEI", 81, 32),
                StarTemplate("Otávio", "MEI", 82, 31),
                StarTemplate("Marcelo Brozović", "VOL", 84, 33),
                StarTemplate("Aymeric Laporte", "ZAG", 84, 32),
                StarTemplate("Bento Krepski", "GOL", 81, 27)
            )
            "Al Hilal SFC" -> listOf(
                StarTemplate("Neymar Jr", "ATA", 89, 34),
                StarTemplate("Aleksandar Mitrović", "ATA", 85, 31),
                StarTemplate("Malcom", "MEI", 82, 29),
                StarTemplate("Rúben Neves", "VOL", 83, 29),
                StarTemplate("S. Milinković-Savić", "MEI", 84, 31),
                StarTemplate("Kalidou Koulibaly", "ZAG", 83, 35),
                StarTemplate("Yassine Bounou", "GOL", 85, 35)
            )
            "Flamengo" -> listOf(
                StarTemplate("Pedro", "ATA", 84, 29),
                StarTemplate("Gabriel Barbosa", "ATA", 79, 29),
                StarTemplate("Arrascaeta", "MEI", 83, 32),
                StarTemplate("Nicolás de la Cruz", "MEI", 82, 29),
                StarTemplate("Gerson Santos", "VOL", 81, 29),
                StarTemplate("Bruno Henrique", "ATA", 78, 35),
                StarTemplate("Ayrton Lucas", "LAT", 78, 29),
                StarTemplate("Agustín Rossi", "GOL", 80, 30)
            )
            "Palmeiras" -> listOf(
                StarTemplate("Estêvão Willian", "ATA", 85, 19),
                StarTemplate("Raphael Veiga", "MEI", 82, 31),
                StarTemplate("Felipe Anderson", "MEI", 80, 33),
                StarTemplate("Flaco López", "ATA", 79, 25),
                StarTemplate("Aníbal Moreno", "VOL", 79, 27),
                StarTemplate("Richard Ríos", "VOL", 78, 26),
                StarTemplate("Weverton", "GOL", 80, 38)
            )
            "Liverpool FC" -> listOf(
                StarTemplate("Mohamed Salah", "ATA", 92, 34),
                StarTemplate("Virgil van Dijk", "ZAG", 91, 34),
                StarTemplate("Luis Díaz", "ATA", 87, 29),
                StarTemplate("Alexis Mac Allister", "MEI", 87, 27),
                StarTemplate("Alisson Becker", "GOL", 90, 33)
            )
            "Arsenal FC" -> listOf(
                StarTemplate("Bukayo Saka", "ATA", 91, 24),
                StarTemplate("Martin Ødegaard", "MEI", 90, 27),
                StarTemplate("Declan Rice", "VOL", 89, 27),
                StarTemplate("William Saliba", "ZAG", 89, 25),
                StarTemplate("David Raya", "GOL", 85, 30)
            )
            "River Plate" -> listOf(
                StarTemplate("Miguel Borja", "ATA", 80, 33),
                StarTemplate("Manuel Lanzini", "MEI", 78, 33),
                StarTemplate("Franco Armani", "GOL", 79, 39),
                StarTemplate("Marcos Acuña", "LAT", 81, 34),
                StarTemplate("Germán Pezzella", "ZAG", 80, 35)
            )
            "Boca Juniors" -> listOf(
                StarTemplate("Edinson Cavani", "ATA", 81, 39),
                StarTemplate("Miguel Merentiel", "ATA", 79, 30),
                StarTemplate("Kevin Zenón", "MEI", 78, 24),
                StarTemplate("Luis Advíncula", "LAT", 77, 36),
                StarTemplate("Sergio Romero", "GOL", 78, 39)
            )
            "Al Ahly SC" -> listOf(
                StarTemplate("Wessam Abou Ali", "ATA", 76, 27),
                StarTemplate("Percy Tau", "ATA", 75, 32),
                StarTemplate("Emam Ashour", "MEI", 77, 28),
                StarTemplate("Mohamed El Shenawy", "GOL", 78, 37),
                StarTemplate("Y. Attiyat Allah", "LAT", 74, 31)
            )
            "Sydney FC" -> listOf(
                StarTemplate("Douglas Costa", "ATA", 78, 35),
                StarTemplate("Joe Lolley", "MEI", 74, 33),
                StarTemplate("Leo Sena", "MEI", 73, 30),
                StarTemplate("Rhyan Grant", "LAT", 71, 35),
                StarTemplate("Andrew Redmayne", "GOL", 70, 37)
            )
            else -> emptyList()
        }
    }

    fun getLogoForTeam(name: String, country: String): String {
        val mappedLogo = when (name) {
            // Brasil
            "Flamengo" -> "https://upload.wikimedia.org/wikipedia/commons/2/2e/Flamengo_brazil_logo.svg"
            "Palmeiras" -> "https://upload.wikimedia.org/wikipedia/commons/1/10/Palmeiras_logo.svg"
            "Atlético Mineiro" -> "https://upload.wikimedia.org/wikipedia/commons/2/2f/Clube_Atl%C3%A9tico_Mineiro_logo.svg"
            "Cruzeiro" -> "https://upload.wikimedia.org/wikipedia/commons/b/b3/Cruzeiro_Esporte_Clube_logo.svg"
            "São Paulo" -> "https://upload.wikimedia.org/wikipedia/commons/6/6f/Brasao_do_Sao_Paulo_Futebol_Clube.svg"
            "Fluminense" -> "https://upload.wikimedia.org/wikipedia/commons/a/ad/Fluminense_FC_logo.svg"
            "Grêmio" -> "https://upload.wikimedia.org/wikipedia/commons/f/f1/Gremio_logo.svg"
            "Internacional" -> "https://upload.wikimedia.org/wikipedia/commons/3/35/Sport_Club_Internacional_logo.svg"
            "Botafogo" -> "https://upload.wikimedia.org/wikipedia/commons/c/cb/Botafogo_de_Futebol_e_Regatas_logo.svg"
            "Corinthians" -> "https://upload.wikimedia.org/wikipedia/commons/5/5a/Sport_Club_Corinthians_Paulista_logo.svg"
            "Vasco da Gama" -> "https://upload.wikimedia.org/wikipedia/commons/a/a4/Vasco_da_Gama_logo.svg"
            "Santos" -> "https://upload.wikimedia.org/wikipedia/commons/3/35/Santos_FC_logo.svg"
            "Bahia" -> "https://upload.wikimedia.org/wikipedia/commons/9/90/Esporte_Clube_Bahia_logo.svg"
            "Fortaleza" -> "https://upload.wikimedia.org/wikipedia/commons/0/04/Fortaleza_Esporte_Clube_logo.svg"
            "América Mineiro" -> "https://upload.wikimedia.org/wikipedia/commons/a/a8/America_Futebol_Clube_MG_logo.svg"
            "Sport Recife" -> "https://upload.wikimedia.org/wikipedia/commons/7/7b/Sport_Club_do_Recife_logo.svg"
            "Coritiba" -> "https://upload.wikimedia.org/wikipedia/commons/8/8e/Coritiba_FBC_logo.svg"
            "Goiás" -> "https://upload.wikimedia.org/wikipedia/commons/7/7b/Goias_Esporte_Clube_logo.svg"
            "Ceará" -> "https://upload.wikimedia.org/wikipedia/commons/4/4c/Ceara_Futebol_Clube_logo.svg"
            "Novorizontino" -> "https://upload.wikimedia.org/wikipedia/commons/1/1a/Gremio_Novorizontino_logo.png"
            "Chapecoense" -> "https://upload.wikimedia.org/wikipedia/commons/6/6e/Associa%C3%A7%C3%A3o_Chapecoense_de_Futebol_logo.svg"
            "Athletic Club" -> "https://upload.wikimedia.org/wikipedia/commons/0/04/Athletic_Club_de_Sao_Joao_del-Rei.png"

            // Inglaterra
            "Manchester City" -> "https://upload.wikimedia.org/wikipedia/en/e/eb/Manchester_City_FC_badge.svg"
            "Arsenal FC" -> "https://upload.wikimedia.org/wikipedia/en/5/53/Arsenal_FC.svg"
            "Liverpool FC" -> "https://upload.wikimedia.org/wikipedia/en/0/0c/Liverpool_FC.svg"
            "Chelsea FC" -> "https://upload.wikimedia.org/wikipedia/en/c/cc/Chelsea_FC.svg"
            "Manchester United" -> "https://upload.wikimedia.org/wikipedia/en/7/7a/Manchester_United_FC_crest.svg"
            "Tottenham Hotspur" -> "https://upload.wikimedia.org/wikipedia/en/b/b4/Tottenham_Hotspur.svg"
            "Aston Villa" -> "https://upload.wikimedia.org/wikipedia/en/f/f9/Aston_Villa_FC_crest_%282016%29.svg"
            "Newcastle United" -> "https://upload.wikimedia.org/wikipedia/en/5/56/Newcastle_United_Logo.svg"
            "West Ham United" -> "https://upload.wikimedia.org/wikipedia/en/c/c2/West_Ham_United_FC_logo.svg"
            "Everton FC" -> "https://upload.wikimedia.org/wikipedia/en/7/7c/Everton_FC_logo.svg"
            "Leicester City" -> "https://upload.wikimedia.org/wikipedia/en/2/2d/Leicester_City_crest.svg"
            "Leeds United" -> "https://upload.wikimedia.org/wikipedia/en/5/54/Leeds_United_F.C._logo.svg"
            "Wrexham AFC" -> "https://upload.wikimedia.org/wikipedia/en/a/ae/Wrexham_AFC_crest.svg"

            // Espanha
            "Real Madrid" -> "https://upload.wikimedia.org/wikipedia/en/5/56/Real_Madrid_CF.svg"
            "Barcelona" -> "https://upload.wikimedia.org/wikipedia/en/4/47/FC_Barcelona_%28crest%29.svg"
            "Atlético de Madrid" -> "https://upload.wikimedia.org/wikipedia/en/f/f4/Atletico_Madrid_2017_logo.svg"
            "Girona" -> "https://upload.wikimedia.org/wikipedia/en/b/b4/Girona_FC_logo.svg"
            "Real Sociedad" -> "https://upload.wikimedia.org/wikipedia/en/f/f1/Real_Sociedad_logo.svg"
            "Athletic Bilbao" -> "https://upload.wikimedia.org/wikipedia/en/9/98/Club_Athletic_Bilbao_logo.svg"
            "Real Betis" -> "https://upload.wikimedia.org/wikipedia/en/1/13/Real_betis_logo.svg"
            "Villarreal" -> "https://upload.wikimedia.org/wikipedia/en/7/70/Villarreal_CF_logo.svg"
            "Sevilla FC" -> "https://upload.wikimedia.org/wikipedia/en/3/3b/Sevilla_FC_logo.svg"
            "Valencia CF" -> "https://upload.wikimedia.org/wikipedia/en/7/75/Valencia_CF_logo.svg"

            // Argentina
            "River Plate" -> "https://upload.wikimedia.org/wikipedia/commons/a/ac/Escudo_do_Club_Atl%C3%A9tico_River_Plate.svg"
            "Boca Juniors" -> "https://upload.wikimedia.org/wikipedia/commons/1/14/Escudo_do_Club_Atl%C3%A9tico_Boca_Juniors.svg"
            "Racing Club" -> "https://upload.wikimedia.org/wikipedia/commons/5/5f/Escudo_de_Racing_Club.svg"
            "Independiente" -> "https://upload.wikimedia.org/wikipedia/commons/d/db/Escudo_Club_Atl%C3%A9tico_Independiente.svg"
            "San Lorenzo" -> "https://upload.wikimedia.org/wikipedia/commons/7/7b/Escudo_de_San_Lorenzo_de_Almagro.svg"
            "Estudiantes LP" -> "https://upload.wikimedia.org/wikipedia/commons/7/7a/Escudo_de_Estudiantes_de_La_Plata.svg"
            "Vélez Sarsfield" -> "https://upload.wikimedia.org/wikipedia/commons/a/a1/Escudo_del_Club_Atl%C3%A9tico_V%C3%A9lez_Sarsfield.svg"
            "Talleres Córdoba" -> "https://upload.wikimedia.org/wikipedia/commons/d/d3/Escudo_Talleres_de_Cordoba.svg"

            // EUA / México
            "Inter Miami CF" -> "https://upload.wikimedia.org/wikipedia/en/1/1c/Inter_Miami_CF_logo.svg"
            "Columbus Crew" -> "https://upload.wikimedia.org/wikipedia/en/0/0a/Columbus_Crew_logo.svg"
            "LAFC" -> "https://upload.wikimedia.org/wikipedia/en/3/3d/Los_Angeles_FC_logo.svg"
            "LA Galaxy" -> "https://upload.wikimedia.org/wikipedia/en/1/1a/LA_Galaxy_logo.svg"
            "Club América" -> "https://upload.wikimedia.org/wikipedia/en/3/32/Club_Am%C3%A9rica_logo.svg"
            "Cruz Azul" -> "https://upload.wikimedia.org/wikipedia/commons/e/ec/Cruz_azul_shield.svg"
            "Tigres UANL" -> "https://upload.wikimedia.org/wikipedia/en/e/e6/Tigres_UANL_logo.svg"
            "CF Monterrey" -> "https://upload.wikimedia.org/wikipedia/en/c/ca/CF_Monterrey_logo.svg"
            "Chivas Guadalajara" -> "https://upload.wikimedia.org/wikipedia/commons/0/07/Club_Deportivo_Guadalajara.png"

            // Outros continentes
            "Al Ahly SC" -> "https://upload.wikimedia.org/wikipedia/commons/b/b9/Al_Ahly_New_Logo.svg"
            "Mamelodi Sundowns" -> "https://upload.wikimedia.org/wikipedia/en/1/13/Mamelodi_Sundowns_logo.svg"
            "Wydad AC" -> "https://upload.wikimedia.org/wikipedia/en/c/cb/Wydad_Athletic_Club_logo.svg"
            "Raja CA" -> "https://upload.wikimedia.org/wikipedia/en/9/9f/Raja_Club_Athletic_logo.svg"
            "Zamalek SC" -> "https://upload.wikimedia.org/wikipedia/en/7/7b/ZamalekSC.svg"
            "TP Mazembe" -> "https://upload.wikimedia.org/wikipedia/en/d/da/TP_Mazembe_logo.svg"
            "Al Hilal SFC" -> "https://upload.wikimedia.org/wikipedia/en/f/f9/Al-Hilal_LFC_logo.svg"
            "Al Nassr FC" -> "https://upload.wikimedia.org/wikipedia/en/3/30/Al_Nassr_Logo.svg"
            "Al Ittihad Club" -> "https://upload.wikimedia.org/wikipedia/en/3/3e/Al_Ittihad_Jeddah_club_logo.svg"
            "Al Ahli Saudi" -> "https://upload.wikimedia.org/wikipedia/en/b/b4/Al-Ahli_Saudi_FC_logo.svg"
            "Sydney FC" -> "https://upload.wikimedia.org/wikipedia/en/a/ad/Sydney_FC_logo_%282017%29.svg"
            "Melbourne City" -> "https://upload.wikimedia.org/wikipedia/en/d/de/Melbourne_City_FC_logo.svg"
            "Auckland City FC" -> "https://upload.wikimedia.org/wikipedia/en/f/f3/Auckland_City_FC.svg"
            
            else -> null
        }

        if (mappedLogo != null) return mappedLogo

        // Procedural initials logo using Dicebear (fully free and reliable API)
        val encodedSeed = try {
            java.net.URLEncoder.encode(name, "UTF-8")
        } catch (e: Exception) {
            name.replace(" ", "%20")
        }
        return "https://api.dicebear.com/7.x/initials/svg?seed=$encodedSeed&radius=10&fontSize=42&chars=2"
    }

    fun getCompetitionName(competitionType: String, country: String): String {
        var mappedType = when (competitionType) {
            "CONTINENTAL" -> "CONTINENTAL_T1"
            else -> competitionType
        }
        if (mappedType.startsWith("CONTINENTAL_T1_GP_")) {
            mappedType = "CONTINENTAL_T1"
        } else if (mappedType.startsWith("CONTINENTAL_T2_GP_")) {
            mappedType = "CONTINENTAL_T2"
        } else if (mappedType.startsWith("WORLD_CUP_GP_")) {
            mappedType = "WORLD_CUP"
        }
        return when (country) {
            "Inglaterra" -> when (mappedType) {
                "ESTADUAL" -> "EFL Carabao Cup 🏴"
                "COPA" -> "FA Cup 🏆"
                "SUPER_COPA" -> "FA Community Shield 🛡️"
                "SUPER_COPA_CON" -> "UEFA Super Cup 🏆"
                "SERIE_A" -> "Premier League 🦁"
                "SERIE_B" -> "Championship 🏴"
                "SERIE_C" -> "League One 🏴"
                "SERIE_D" -> "League Two 🏴"
                "CONTINENTAL_T1" -> "UEFA Champions League 🇪🇺"
                "CONTINENTAL_T2" -> "UEFA Europa League 🇪🇺"
                "CONTINENTAL_T3" -> "UEFA Conference League 🇪🇺"
                "WORLD_CUP" -> "FIFA Club World Cup 🌍"
                else -> mappedType
            }
            "Espanha" -> when (mappedType) {
                "ESTADUAL" -> "Copa Catalunya 🏆"
                "COPA" -> "Copa del Rey 🇪🇸"
                "SUPER_COPA" -> "Supercopa de España 🇪🇸"
                "SUPER_COPA_CON" -> "UEFA Super Cup 🏆"
                "SERIE_A" -> "La Liga 🇪🇸"
                "SERIE_B" -> "La Liga 2 🇪🇸"
                "SERIE_C" -> "1ª RFEF 🇪🇸"
                "SERIE_D" -> "2ª RFEF 🇪🇸"
                "CONTINENTAL_T1" -> "UEFA Champions League 🇪🇺"
                "CONTINENTAL_T2" -> "UEFA Europa League 🇪🇺"
                "CONTINENTAL_T3" -> "UEFA Conference League 🇪🇺"
                "WORLD_CUP" -> "FIFA Club World Cup 🌍"
                else -> mappedType
            }
            "Argentina" -> when (mappedType) {
                "ESTADUAL" -> "Copa de la Liga 🇦🇷"
                "COPA" -> "Copa Argentina 🏆"
                "SUPER_COPA" -> "Supercopa Argentina 🇦🇷"
                "SUPER_COPA_CON" -> "Recopa Sudamericana 🏆"
                "SERIE_A" -> "Liga Profesional 🇦🇷"
                "SERIE_B" -> "Primera Nacional 🇦🇷"
                "SERIE_C" -> "Primera B Metro 🇦🇷"
                "SERIE_D" -> "Federal A 🇦🇷"
                "CONTINENTAL_T1" -> "Copa Libertadores 🏆"
                "CONTINENTAL_T2" -> "Copa Sudamericana 🥈"
                "CONTINENTAL_T3" -> "Copa Libertadores"
                "WORLD_CUP" -> "FIFA Club World Cup 🌍"
                else -> mappedType
            }
            "Estados Unidos / México" -> when (mappedType) {
                "ESTADUAL" -> "Campeonato Norte 🇺🇸🇲🇽"
                "COPA" -> "Leagues Cup 🏆"
                "SUPER_COPA" -> "Campeones Cup 🏆"
                "SUPER_COPA_CON" -> "CONCACAF Super Cup 🏆"
                "SERIE_A" -> "Liga MX Elite 🇲🇽"
                "SERIE_B" -> "MLS Division 🇺🇸"
                "SERIE_C" -> "USL Championship 🇺🇸"
                "SERIE_D" -> "USL League One 🇺🇸"
                "CONTINENTAL_T1" -> "CONCACAF Champions Cup 🏆"
                "CONTINENTAL_T2" -> "CONCACAF Central American Cup 🌎"
                "CONTINENTAL_T3" -> "CONCACAF Caribbean Cup 🏝️"
                "WORLD_CUP" -> "FIFA Club World Cup 🌍"
                else -> mappedType
            }
            "América Central" -> when (mappedType) {
                "ESTADUAL" -> "Copa Centro 🏆"
                "COPA" -> "Copa de Campeones"
                "SUPER_COPA" -> "Supercopa Centroamericana 🏆"
                "SUPER_COPA_CON" -> "CONCACAF Super Cup 🏆"
                "SERIE_A" -> "División 1"
                "SERIE_B" -> "División 2"
                "SERIE_C" -> "División 3"
                "SERIE_D" -> "División 4"
                "CONTINENTAL_T1" -> "CONCACAF Champions Cup 🏆"
                "CONTINENTAL_T2" -> "CONCACAF Central American Cup 🌎"
                "CONTINENTAL_T3" -> "CONCACAF Caribbean Cup 🏝️"
                "WORLD_CUP" -> "FIFA Club World Cup 🌍"
                else -> mappedType
            }
            "África" -> when (mappedType) {
                "ESTADUAL" -> "Copa CAF 🏆"
                "COPA" -> "Supercopa Africana"
                "SUPER_COPA" -> "Supercopa Nacional 🏆"
                "SUPER_COPA_CON" -> "CAF Super Cup 🏆"
                "SERIE_A" -> "CAF Champions League 1"
                "SERIE_B" -> "CAF Champions League 2"
                "SERIE_C" -> "Confederation Cup"
                "SERIE_D" -> "Regional"
                "CONTINENTAL_T1" -> "CAF Champions League 🏆"
                "CONTINENTAL_T2" -> "CAF Confederation Cup 🥈"
                "CONTINENTAL_T3" -> "CAF Champions League"
                "WORLD_CUP" -> "FIFA Club World Cup 🌍"
                else -> mappedType
            }
            "Ásia" -> when (mappedType) {
                "ESTADUAL" -> "AFC Cup 🏆"
                "COPA" -> "Copa do Rei Saudita"
                "SUPER_COPA" -> "Supercopa Saudita 🇸🇦"
                "SUPER_COPA_CON" -> "AFC Super Cup 🏆"
                "SERIE_A" -> "Saudi Pro League 🇸🇦"
                "SERIE_B" -> "Saudi Division 1 🇸🇦"
                "SERIE_C" -> "J-League / K-League 🇯🇵🇰🇷"
                "SERIE_D" -> "Regional"
                "CONTINENTAL_T1" -> "AFC Champions League Elite 🏆"
                "CONTINENTAL_T2" -> "AFC Champions League Two 🥈"
                "CONTINENTAL_T3" -> "AFC Challenge League 🥉"
                "WORLD_CUP" -> "FIFA Club World Cup 🌍"
                else -> mappedType
            }
            "Oceania" -> when (mappedType) {
                "ESTADUAL" -> "OFC Champions 🏆"
                "COPA" -> "Australia Cup"
                "SUPER_COPA" -> "Supercopa da Oceania 🏆"
                "SUPER_COPA_CON" -> "OFC Super Cup 🏆"
                "SERIE_A" -> "A-League Elite 🇦🇺"
                "SERIE_B" -> "NZ National League 🇳🇿"
                "SERIE_C" -> "Regional A"
                "SERIE_D" -> "Regional B"
                "CONTINENTAL_T1" -> "OFC Champions League 🏆"
                "CONTINENTAL_T2" -> "OFC Champions League"
                "CONTINENTAL_T3" -> "OFC Champions League"
                "WORLD_CUP" -> "FIFA Club World Cup 🌍"
                else -> mappedType
            }
            "África / Ásia / Oceania" -> when (mappedType) {
                "ESTADUAL" -> "Copa Intercontinental"
                "COPA" -> "Copa Afro-Asiática"
                "SUPER_COPA" -> "Supercopa Afro-Asiática 🏆"
                "SUPER_COPA_CON" -> "Supercopa Mundial 🏆"
                "SERIE_A" -> "Superliga Mundial"
                "SERIE_B" -> "Superliga B"
                "SERIE_C" -> "Divisão C"
                "SERIE_D" -> "Divisão D"
                "CONTINENTAL_T1" -> "Copa Mundial de Clubes 🌍"
                "CONTINENTAL_T2" -> "Copa Mundial B"
                "CONTINENTAL_T3" -> "Copa Mundial C"
                "WORLD_CUP" -> "FIFA Club World Cup 🌍"
                else -> mappedType
            }
            else -> {
                if (country == "Brasil") {
                    when (mappedType) {
                        "ESTADUAL" -> "Estadual MG 🔺"
                        "COPA" -> "Copa do Brasil 🏆"
                        "SUPER_COPA" -> "Supercopa do Brasil 🇧🇷"
                        "SUPER_COPA_CON" -> "Recopa Sudamericana 🏆"
                        "SERIE_A" -> "Brasileirão Série A 🇧🇷"
                        "SERIE_B" -> "Brasileirão Série B 🇧🇷"
                        "SERIE_C" -> "Brasileirão Série C 🇧🇷"
                        "SERIE_D" -> "Brasileirão Série D 🇧🇷"
                        "CONTINENTAL_T1" -> "Copa Libertadores 🏆"
                        "CONTINENTAL_T2" -> "Copa Sudamericana 🥈"
                        "CONTINENTAL_T3" -> "Copa Libertadores"
                        "WORLD_CUP" -> "FIFA Club World Cup 🌍"
                        else -> mappedType
                    }
                } else {
                    val cont = GlobalFootballSystem.countries.find { it.name == country }?.confederation ?: "UEFA"
                    when (mappedType) {
                        "SERIE_A" -> "$country - 1ª Divisão 🏆"
                        "SERIE_B" -> "$country - 2ª Divisão 🥈"
                        "SERIE_C" -> "$country - 3ª Divisão"
                        "SERIE_D" -> "$country - 4ª Divisão"
                        "COPA" -> "Taça de $country 🏆"
                        "SUPER_COPA" -> "Supertaça de $country 🛡️"
                        "ESTADUAL" -> "Copa Local de $country 📍"
                        "WORLD_CUP" -> "FIFA Club World Cup 🌍"
                        "CONTINENTAL_T1" -> when (cont) {
                            "UEFA" -> "UEFA Champions League 🇪🇺"
                            "CONMEBOL" -> "Copa Libertadores 🏆"
                            "CONCACAF" -> "CONCACAF Champions Cup 🏆"
                            "CAF" -> "CAF Champions League 🏆"
                            "AFC" -> "AFC Champions League Elite 🏆"
                            else -> "Champions League 🏆"
                        }
                        "CONTINENTAL_T2" -> when (cont) {
                            "UEFA" -> "UEFA Europa League 🇪🇺"
                            "CONMEBOL" -> "Copa Sudamericana 🥈"
                            "CONCACAF" -> "CONCACAF Central American Cup 🌎"
                            "CAF" -> "CAF Confederation Cup 🥈"
                            "AFC" -> "AFC Champions League Two 🥈"
                            else -> "Europa League 🥈"
                        }
                        "CONTINENTAL_T3" -> when (cont) {
                            "UEFA" -> "UEFA Conference League 🇪🇺"
                            "CONMEBOL" -> "Copa Sudamericana"
                            "CONCACAF" -> "CONCACAF Caribbean Cup 🏝️"
                            "CAF" -> "CAF Confederation Cup"
                            "AFC" -> "AFC Challenge League 🥉"
                            else -> "Conference League 🥉"
                        }
                        "SUPER_COPA_CON" -> when (cont) {
                            "UEFA" -> "UEFA Super Cup 🏆"
                            "CONMEBOL" -> "Recopa Sudamericana 🏆"
                            "CONCACAF" -> "CONCACAF Super Cup 🏆"
                            "CAF" -> "CAF Super Cup 🏆"
                            "AFC" -> "AFC Super Cup 🏆"
                            else -> "Supercopa Continental 🏆"
                        }
                        else -> mappedType
                    }
                }
            }
        }
    }

    fun getStadiumCapacityForTeam(name: String, rating: Int): Int {
        return when (name) {
            // Espanha
            "Barcelona", "FC Barcelona" -> 99354
            "Real Madrid" -> 85000
            "Atlético de Madrid" -> 70460
            "Real Betis" -> 60721
            "Athletic Bilbao" -> 53289
            "Valencia CF" -> 49430
            "Sevilla FC" -> 43883
            "Real Sociedad" -> 39500
            "Villarreal" -> 23000
            "Girona" -> 14624
            "Espanyol" -> 40000
            "Real Zaragoza" -> 33608
            "Real Valladolid" -> 27618
            "Levante UD" -> 26354
            "Elche CF" -> 33732
            "Tenerife" -> 22824
            "Real Oviedo" -> 30500
            "Leganés" -> 12450
            "Sporting Gijón" -> 30000
            "Eibar" -> 8164

            // Brasil
            "Flamengo", "Fluminense" -> 78838
            "Palmeiras" -> 43713
            "Atlético Mineiro" -> 46000
            "Cruzeiro" -> 61846
            "São Paulo" -> 66795
            "Grêmio" -> 55662
            "Internacional" -> 50842
            "Botafogo" -> 44661
            "Corinthians" -> 49205
            "Vasco da Gama" -> 21880
            "Santos" -> 16068
            "Bahia" -> 48000
            "Fortaleza", "Ceará" -> 63903
            "América Mineiro" -> 23016
            "Sport Recife" -> 26418
            "Coritiba" -> 40502
            "Goiás" -> 14525
            "Novorizontino" -> 14000

            // Inglaterra
            "Manchester City" -> 53400
            "Arsenal FC" -> 60704
            "Liverpool FC" -> 61276
            "Chelsea FC" -> 40341
            "Manchester United" -> 74310
            "Tottenham Hotspur" -> 62850
            "Aston Villa" -> 42640
            "Newcastle United" -> 52305
            "West Ham United" -> 62500
            "Everton FC" -> 39572
            "Leicester City" -> 32261
            "Leeds United" -> 37792
            "Southampton FC" -> 32384
            "Norwich City" -> 27244
            "Sunderland AFC" -> 49000
            "Middlesbrough" -> 34742
            "Ipswich Town" -> 29673
            "West Bromwich" -> 26688
            "Coventry City" -> 32609
            "Hull City" -> 25400

            // Argentina
            "Boca Juniors" -> 54000
            "River Plate" -> 84567
            "Racing Club" -> 51389
            "Independiente" -> 42069
            "San Lorenzo" -> 47964
            "Estudiantes LP" -> 32530
            "Vélez Sarsfield" -> 49540
            "Talleres Córdoba" -> 57000

            // Standard / default based on rating
            else -> 10000 + rating * 250
        }
    }

    fun getCountryForTeam(name: String): String {
        for ((country, data) in countriesMap) {
            if (data.teams.any { it.name == name }) {
                return country
            }
        }
        return "Brasil"
    }

    val copaDoBrasilParticipants = listOf(
        // Acre (3)
        "Galvez", "Vasco-AC", "Independência",
        // Alagoas (4)
        "Penedense", "ASA", "CRB", "CSA",
        // Amapá (3)
        "Oratório", "Independente", "Trem",
        // Amazonas (4)
        "Amazonas", "Nacional", "Manaus", "Manauara",
        // Bahia (6)
        "Porto", "Atlético-BA", "Jacuipense", "Juazeirense", "Bahia", "Vitória",
        // Ceará (4)
        "Tirol", "Ceará", "Fortaleza", "Maracanã",
        // Distrito Federal (3)
        "Brasiliense", "Capital", "Gama",
        // Espírito Santo (3)
        "Desportiva Ferroviária", "Porto Vitória", "Rio Branco-ES",
        // Goiás (4)
        "Anápolis", "Atlético-GO", "Goiás", "Vila Nova",
        // Maranhão (3)
        "Iape", "Imperatriz", "Maranhão",
        // Mato Grosso (4)
        "Primavera", "Cuiabá", "Mixto", "Operário VG",
        // Mato Grosso do Sul (3)
        "Ivinhema", "Pantanal", "Operário-MS",
        // Minas Gerais (7)
        "Betim", "América-MG", "Athletic Club", "Tombense", "Uberlândia", "Atlético-MG", "Cruzeiro",
        // Pará (6)
        "Bragantino-PA", "Águia de Marabá", "Castanhal", "Tuna Luso", "Paysandu", "Remo",
        // Paraíba (3)
        "Serra Branca", "Botafogo-PB", "Sousa",
        // Paraná (7)
        "Azuriz", "Cianorte", "Londrina", "Maringá", "Operário-PR", "Athletico-PR", "Coritiba",
        // Pernambuco (4)
        "Maguary", "Retrô", "Santa Cruz", "Sport",
        // Piauí (3)
        "Piauí", "Altos", "Fluminense-PI",
        // Rio de Janeiro (10)
        "Sampaio Corrêa-RJ", "Boavista", "Madureira", "Nova Iguaçu", "Portuguesa-RJ", "Volta Redonda", "Botafogo", "Flamengo", "Fluminense", "Vasco",
        // Rio Grande do Norte (3)
        "Laguna", "ABC", "América-RN",
        // Rio Grande do Sul (7)
        "Guarany de Bagé", "Caxias", "Juventude", "São Luiz", "Ypiranga-RS", "Grêmio", "Internacional",
        // Rondônia (3)
        "Guaporé", "Ji-Paraná", "Porto Velho",
        // Roraima (3)
        "Baré", "Monte Roraima", "GAS",
        // Santa Catarina (6)
        "Santa Catarina", "Avaí", "Figueirense", "Joinville", "Barra-SC", "Chapecoense",
        // São Paulo (13)
        "Primavera-SP", "Velo Clube", "Guarani", "Novorizontino", "Portuguesa", "São Bernardo", "Ponte Preta", "Bragantino", "Corinthians", "Mirassol", "Palmeiras", "Santos", "São Paulo",
        // Sergipe (4)
        "América de Propriá", "Itabaiana", "Lagarto", "Confiança",
        // Tocantins (3)
        "Araguaína", "Gurupi", "Tocantinópolis"
    )
}

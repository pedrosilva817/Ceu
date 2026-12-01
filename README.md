# Céu — meteorologia para Android

App Android nativa de meteorologia, em Kotlin e Jetpack Compose (Material 3), com interface em português de Portugal e unidades métricas. Mostra a previsão para várias localizações e deixa mudar a fonte dos dados (Open-Meteo, Windy, IPMA) e o modelo numérico, comparando como as previsões divergem.

O layout e as interações seguem de perto as apps de meteorologia de referência, mas todos os recursos visuais são próprios: ícones de condição desenhados em vetor, fonte Roboto do sistema e Material Symbols. Não usa logótipos, ícones nem fontes de terceiros.

## Funcionalidades

- **Ecrã principal:** um pager com uma página por localização e um fundo animado que muda com a condição e a hora (céu limpo, noite estrelada, nuvens, chuva, trovoada, neve, nevoeiro). Ao fazer scroll, o cabeçalho com a temperatura grande comprime-se numa linha fixa no topo. Seguem-se:
  - previsão horária com "Agora" e marcadores de nascer e pôr do sol;
  - previsão a 10 dias com barras de temperatura;
  - grelha de cartões: UV, sol, vento, precipitação, sensação térmica, humidade, visibilidade e pressão.
- **Barra no topo:** páginas, seletor de fonte e modelo (ex. "Windy GFS", "Open-Meteo ECMWF IFS", "IPMA"), mapa e localizações.
- **Hora a hora de qualquer dia:** toque num dia da previsão a 10 dias.
- **Localizações:** pesquisa (Open-Meteo Geocoding), localização atual (aproximada), cartões com o céu de cada local, reordenação por arrasto e remoção com deslize e "Anular".
- **Comparação de modelos:** temperatura, precipitação ou vento, a 48 h ou a 10 dias, num gráfico de linhas ou barras. Realça o ponto de maior divergência e indica se os modelos concordam.
- **Mapa:** temperatura atual de cada localização sobre o OpenStreetMap.
- **Definições:**
  - fonte e modelo por defeito;
  - chave da Windy, guardada cifrada e testada com um pedido real;
  - unidades e tema;
  - avisos de chuva;
  - atribuição dos dados.
- **Widget de ecrã inicial** (Glance) com a temperatura e a condição atuais.
- **Funciona offline:** guarda a última previsão por localização, fonte e modelo, mostra "Atualizado há X min" e atualiza a cada 2 h em segundo plano com WorkManager, só quando há rede.

## Requisitos

- Android Studio Ladybug (2024.2) ou mais recente.
- JDK 17. O JDK que vem com o Android Studio serve.
- Android SDK 35.
- Dispositivo ou emulador com Android 8.0 (API 26) ou superior.

## Compilar e correr

1. Abra a pasta do projeto no Android Studio (**File → Open**).
2. Copie `local.properties.example` para `local.properties`. O Android Studio preenche `sdk.dir` sozinho. O ficheiro `local.properties` não é versionado.
3. Opcional: acrescente a chave da Windy (ver abaixo).
4. Deixe o Gradle sincronizar e corra a configuração **app**.

Pela linha de comandos, o repositório inclui o `gradle-wrapper.properties` mas não o `gradle-wrapper.jar` nem os scripts `gradlew`. Gere-os uma vez com um Gradle instalado:

```powershell
gradle wrapper --gradle-version 8.11.1
```

Depois:

```powershell
.\gradlew assembleDebug
```

```powershell
.\gradlew testDebugUnitTest
```

```powershell
.\gradlew connectedDebugAndroidTest
```

## Chave da Windy (opcional)

A app funciona sem chave, com a Open-Meteo. A Windy só aparece no seletor de fontes depois de configurar uma chave.

1. Entre (ou crie conta) em <https://api.windy.com/keys>.
2. Crie uma chave para a **Point Forecast API**.
   - A chave de teste (*Trial*) é gratuita, mas devolve dados **baralhados de propósito**: só serve para experimentar a integração.
   - Para dados reais é preciso um plano pago. Confirme os modelos e os limites do seu plano na página da Windy.
3. Configure a chave de uma das duas formas:
   - **Na app (recomendado):** **Localizações → ⋮ → Definições → Chave da Windy → Guardar e testar**. A chave fica guardada no dispositivo com `EncryptedSharedPreferences` e a app faz um pedido de teste para confirmar que funciona.
   - **Em desenvolvimento:** escreva `windy.api.key=A_SUA_CHAVE` em `local.properties`. A chave entra no `BuildConfig` da compilação local e nunca no repositório. Uma chave introduzida na app tem prioridade.

Modelos da Windy disponíveis na app: **GFS** (global, passos de 3 h), **ICON** (global), **ICON-EU** (Europa, inclui Portugal, passos de 1 h) e **AROME** (França e arredores, não cobre Portugal). O ECMWF não está disponível na Point Forecast API. Para o comparar, use a Open-Meteo.

## Arquitetura

MVVM com Clean Architecture simplificada, num só módulo `:app`:

```
pt.ceu.app
├── domain/            Modelos (Forecast, SavedLocation…), interfaces e regras puras (sem Android)
│   ├── model/         Forecast, CurrentConditions, HourlyForecast, DailyForecast, WeatherCondition…
│   ├── provider/      WeatherProvider (contrato de cada fonte) e ProviderRegistry
│   ├── repository/    Interfaces dos repositórios
│   └── util/          Unidades, nascer/pôr do sol, regras de condição, comparação, avisos de chuva
├── data/
│   ├── remote/        Open-Meteo, Windy, IPMA, Geocoding (Retrofit + kotlinx.serialization)
│   ├── local/         Room: localizações e cache de previsões
│   ├── prefs/         DataStore (preferências) e chave cifrada
│   ├── repository/    Implementações dos repositórios
│   ├── location/      Localização aproximada do dispositivo
│   ├── notifications/ Avisos de chuva
│   └── sync/          WorkManager (atualização periódica)
├── di/                Módulos Hilt
├── ui/                Ecrãs Compose e ViewModels (main, locations, compare, settings, map)
└── widget/            Widget Glance
```

- **Um modelo de domínio único.** Cada fonte implementa `WeatherProvider` e converte a resposta para `Forecast` em unidades normalizadas (°C, km/h, mm, hPa). Campos a `null` significam que a fonte não fornece esse dado, e a UI omite o cartão correspondente.
- **Windy:** converte K → °C, m/s → km/h, m → mm e Pa → hPa, usando o campo `units` da própria resposta. Calcula o vento a partir das componentes u/v e reparte a precipitação "das últimas 3 h" pelo intervalo real entre pontos. Como a Windy não dá a condição do tempo, deriva-a da nebulosidade, da precipitação, do tipo de precipitação, do CAPE e da humidade.
- **Open-Meteo "Combinado":** em vez de escolher um modelo, a app junta seis num só pedido gratuito: ECMWF IFS, ICON, Met Office, Météo-France, GFS e GEM. O `ForecastBlender` faz uma média ponderada: o ECMWF pesa mais, e o ICON e a Météo-France (AROME) pesam mais nas primeiras 48 h. A probabilidade de chuva é a fração ponderada de modelos que preveem chuva. A folha de cada dia mostra a concordância entre os modelos. Cada modelo só conta enquanto tem dados: a Météo-France chega a cerca de 4 dias, o ICON e o Met Office a cerca de 7. Um único pedido com vários modelos (`models=…`). O mapper separa as colunas de cada modelo pelo sufixo (por exemplo `temperature_2m_gfs_seamless`).
- **Erros:** sem rede, timeout, chave em falta ou inválida, limite excedido e erros do servidor geram mensagens claras. Os erros temporários são repetidos com backoff exponencial. Quando a Windy falha por causa da chave, a app sugere usar a Open-Meteo.

### Acrescentar uma fonte (ex. IPMA, MET Norway)

1. Acrescente uma entrada a `ForecastSource`, com o nome e a atribuição.
2. Crie uma classe que implemente `WeatherProvider`, com os DTOs e o mapper para `Forecast`.
3. Registe-a em `di/DataModule.kt` com `@Binds @IntoMap @SourceKey(ForecastSource.NOVA)`.

A UI não precisa de mudar: o seletor, a comparação e as Definições leem as fontes do `ProviderRegistry`.

## Testes

- **Unitários** (`app/src/test`):
  - mapeamento da Open-Meteo, com um modelo e com vários, a partir de respostas JSON de exemplo;
  - mapeamento da Windy;
  - conversões de unidades e nascer/pôr do sol;
  - mapeamento para o estado do ecrã principal;
  - comparação entre modelos, marcas dos gráficos e regras de aviso de chuva.
- **UI** (`app/src/androidTest`): `SourceSwitchTest` verifica a troca de fonte e modelo no seletor do ecrã principal.

## Acessibilidade

- Cada hora, dia e cartão tem uma descrição completa para o TalkBack.
- Os títulos estão marcados como cabeçalhos.
- Os textos são em `sp` e respeitam a escala do sistema.
- As linhas dos gráficos distinguem-se pelo tipo de traço, além da cor.
- Arrastar para reordenar tem alternativas ("Mover para cima/baixo").
- Com "Remover animações" ativo no sistema, o fundo animado fica parado.

## Dados e atribuição

| Fonte | Utilização | Termos |
|---|---|---|
| [Open-Meteo](https://open-meteo.com/) | Previsão (sem chave) e pesquisa de localidades | CC BY 4.0; uso não comercial gratuito, uso comercial requer plano |
| [Windy](https://api.windy.com/) | Previsão (Point Forecast API, com chave) | Termos da Windy API; atribuição obrigatória |
| [IPMA](https://api.ipma.pt/) | Previsão oficial para Portugal (sem chave) | Dados abertos; citar o IPMA como fonte |
| [OpenStreetMap](https://www.openstreetmap.org/copyright) | Mapa base | ODbL; respeitar a política de utilização dos servidores de tiles |

As atribuições aparecem na app em **Definições → Dados e atribuição** e no rodapé do mapa. Antes de publicar a app, confirme os termos atuais de cada serviço. Em particular, use um fornecedor de mapas com plano próprio em vez dos servidores públicos do OpenStreetMap.

## Limitações conhecidas

- Os cartões são translúcidos, mas não desfocam o fundo. Para um desfoque real seria preciso uma biblioteca como a Haze; o efeito está concentrado em `GlassCard`.
- A Windy não fornece Índice UV, visibilidade nem probabilidade de chuva, por isso esses cartões ficam ocultos quando a Windy é a fonte. A pressão da Windy é a pressão à superfície, não a reduzida ao nível do mar.
- O IPMA só cobre Portugal (35 locais: capitais de distrito e ilhas, usa-se o mais próximo até 60 km) e não dá quantidades de precipitação, só probabilidade.
- Os avisos de chuva dependem da atualização periódica. O Android pode adiá-la, por isso os avisos podem chegar com algum atraso.

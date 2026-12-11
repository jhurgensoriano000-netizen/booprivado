package com.bolirana.smart

import android.app.Application
import android.media.ToneGenerator
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bolirana.smart.data.AdminSettings
import com.bolirana.smart.data.AuditStore
import com.bolirana.smart.data.BillingMode
import com.bolirana.smart.data.GameConfig
import com.bolirana.smart.data.GameMode
import com.bolirana.smart.data.LedPreset
import com.bolirana.smart.data.SettingsStore
import com.bolirana.smart.data.TurnMode
import com.bolirana.smart.domain.BillingEvent
import com.bolirana.smart.domain.BillingManager
import com.bolirana.smart.domain.Bracket
import com.bolirana.smart.domain.ModeRules
import com.bolirana.smart.domain.GameEngine
import com.bolirana.smart.domain.GameFx
import com.bolirana.smart.domain.Phase
import com.bolirana.smart.media.MediaAssetManager
import com.bolirana.smart.media.MusicPlayer
import com.bolirana.smart.media.SoundEngine
import com.bolirana.smart.media.SpanishNumbers
import com.bolirana.smart.serial.GameEvent
import com.bolirana.smart.serial.LedMode
import com.bolirana.smart.serial.SerialParser
import com.bolirana.smart.serial.UsbSerialManager
import com.bolirana.smart.util.Constants
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

enum class Screen { IDLE, CONFIG, SETUP, BRACKET, GAME, WINNER, PIN, ADMIN, MONITOR, TEXTEDIT }

enum class FxKind {
    RANA_GRANDE, RANA_PEQUENA, BOTELLA, RULETA, ALTO, NORMAL, BLANCO, BLANQUEADA, MONONA, DEVUELTO, DESHECHO,
    STRIKE, SPARE, BUST, VIDA, ESCALON
}

enum class FrameKind { RANA, BLANQ, MONONA }
/** Cara del jugador activo (integrante del equipo): avatar o foto + nombre. */
data class Face(val avatar: Int, val photo: File?, val name: String)
data class PlayerFx(val id: Long, val player: Int, val kind: FrameKind)
data class UiFx(
    val id: Long, val kind: FxKind, val title: String, val subtitle: String,
    val anim: File? = null, val face: Face? = null, val frame: FrameKind? = null
)
data class HoleLit(val code: Char, val key: Long)

enum class PinPurpose { ENTER, NEW, RESET }
data class PinState(
    val purpose: PinPurpose,
    val digits: List<Int> = emptyList(),
    val current: Int = 0,
    val message: String = "",
    val attempts: Int = 0
)
data class AdminLine(val label: String, val value: String)
data class TextEditState(val title: String, val text: String, val charIdx: Int = 0)
enum class TextTarget { MARQUEE, PLAYER_NAME }
enum class SetupStage { AVATAR, PHOTO }
data class SetupState(
    val index: Int,
    val total: Int,
    val stage: SetupStage = SetupStage.AVATAR,
    val avatar: Int = 0,
    val countdown: Int = 0,
    val photo: File? = null,
    val message: String = ""
)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val store = SettingsStore(app)
    private val audit = AuditStore(app)
    private val _admin = MutableStateFlow(store.loadAdmin())
    val admin: StateFlow<AdminSettings> = _admin.asStateFlow()

    val serial = UsbSerialManager(app, viewModelScope)
    val engine = GameEngine { _admin.value }
    val billing = BillingManager(viewModelScope, audit) { _admin.value }

    val media = MediaAssetManager(app, viewModelScope)
    private val music = MusicPlayer(viewModelScope)
    val sound = SoundEngine(app, media, music)

    // ---- estado de pantallas
    private val _screen = MutableStateFlow(Screen.IDLE)
    val screen: StateFlow<Screen> = _screen.asStateFlow()
    private val _config = MutableStateFlow(store.loadConfig())
    val config: StateFlow<GameConfig> = _config.asStateFlow()
    private val _cursor = MutableStateFlow(0)
    val cursor: StateFlow<Int> = _cursor.asStateFlow()
    private val _led = MutableStateFlow(LedMode.NORMAL)
    val ledMode: StateFlow<LedMode> = _led.asStateFlow()
    private val _overlay = MutableStateFlow<UiFx?>(null)
    val overlay: StateFlow<UiFx?> = _overlay.asStateFlow()
    private val _lit = MutableStateFlow<HoleLit?>(null)
    val lit: StateFlow<HoleLit?> = _lit.asStateFlow()
    private val _beerWon = MutableStateFlow(false)
    val beerWon: StateFlow<Boolean> = _beerWon.asStateFlow()

    // ---- cobro (textos derivados)
    val billingLine: StateFlow<String> =
        combine(_admin, billing.credits, billing.remaining) { a, c, r -> billingText(a, c, r) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val idleMessage: StateFlow<String> =
        combine(_admin, billing.credits, billing.remaining) { a, c, r ->
            if (BillingManager.canStart(a, c, r)) "PRESIONE ACEPTAR PARA JUGAR" else "INSERTE MONEDA"
        }.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val timeWarning: StateFlow<Boolean> =
        combine(_admin, billing.remaining) { a, r -> a.billingMode == BillingMode.TIEMPO && r in 1..a.warnSeconds }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val timeExpired: StateFlow<Boolean> =
        combine(_admin, billing.remaining) { a, r -> a.billingMode == BillingMode.TIEMPO && r <= 0 }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    // ---- administración
    private val _pin = MutableStateFlow<PinState?>(null)
    val pinState: StateFlow<PinState?> = _pin.asStateFlow()
    private val _adminLines = MutableStateFlow<List<AdminLine>>(emptyList())
    val adminLines: StateFlow<List<AdminLine>> = _adminLines.asStateFlow()
    private val _adminCursor = MutableStateFlow(0)
    val adminCursor: StateFlow<Int> = _adminCursor.asStateFlow()
    private val _textEdit = MutableStateFlow(TextEditState("", ""))
    val textEdit: StateFlow<TextEditState> = _textEdit.asStateFlow()
    private var previousScreen = Screen.IDLE

    // ---- monitor serial
    private val _monLog = MutableStateFlow<List<String>>(emptyList())
    val monitorLog: StateFlow<List<String>> = _monLog.asStateFlow()
    private val _monLit = MutableStateFlow<Set<Char>>(emptySet())
    val monitorLit: StateFlow<Set<Char>> = _monLit.asStateFlow()
    private val _monCounts = MutableStateFlow<Map<Char, Int>>(emptyMap())
    val monitorCounts: StateFlow<Map<Char, Int>> = _monCounts.asStateFlow()
    private val _monLed = MutableStateFlow("")
    val monitorLed: StateFlow<String> = _monLed.asStateFlow()
    private var monLedIdx = -1
    private val monLastLog = HashMap<Char, Long>()

    private val events = MutableSharedFlow<GameEvent>(extraBufferCapacity = 64)
    private val parser = SerialParser(viewModelScope) { events.tryEmit(it) }

    private var ledJob: Job? = null
    private var overlayJob: Job? = null
    private var bannerJob: Job? = null
    private val heldKeys = HashMap<Char, Job>()
    private var counter = 0L
    private var gameFinalized = true

    // ---- jugadores (nombres, avatares, fotos) y campeonato
    private var textTarget = TextTarget.MARQUEE
    private var setupNames = mutableListOf<String>()
    private var setupAvatars = mutableListOf<Int>()
    private var setupPhotos = mutableListOf<File?>()
    private val _setup = MutableStateFlow<SetupState?>(null)
    val setupState: StateFlow<SetupState?> = _setup.asStateFlow()
    private val _allNames = MutableStateFlow<List<String>>(emptyList())
    val allNames: StateFlow<List<String>> = _allNames.asStateFlow()
    private val _gameNames = MutableStateFlow<List<String>>(emptyList())
    val gameNames: StateFlow<List<String>> = _gameNames.asStateFlow()
    private val _gameAvatars = MutableStateFlow<List<Int>>(emptyList())
    val gameAvatars: StateFlow<List<Int>> = _gameAvatars.asStateFlow()
    private val _gamePhotos = MutableStateFlow<List<File?>>(emptyList())
    val gamePhotos: StateFlow<List<File?>> = _gamePhotos.asStateFlow()
    private val _bracket = MutableStateFlow<Bracket?>(null)
    val bracket: StateFlow<Bracket?> = _bracket.asStateFlow()
    private val _bracketMsg = MutableStateFlow("")
    val bracketMessage: StateFlow<String> = _bracketMsg.asStateFlow()
    private val _isTournament = MutableStateFlow(false)
    val isTournament: StateFlow<Boolean> = _isTournament.asStateFlow()
    private var duel: Pair<Int, Int>? = null
    private var allTeams: List<List<Int>> = emptyList()      // participantes -> personas
    private var teamNames: List<String> = emptyList()
    private var gameTeams: List<List<Int>> = emptyList()     // equipos de la partida en curso
    private val _playerFx = MutableStateFlow<PlayerFx?>(null)
    val playerFx: StateFlow<PlayerFx?> = _playerFx.asStateFlow()
    private var playerFxJob: Job? = null
    private var capturing = false
    /** La registra la vista de la cámara; toma la foto y avisa si salió bien. */
    var captureAction: ((File, (Boolean) -> Unit) -> Unit)? = null
    private val _permTick = MutableStateFlow(0)
    val permissionTick: StateFlow<Int> = _permTick.asStateFlow()
    fun permissionChanged() { _permTick.value = _permTick.value + 1 }

    companion object {
        const val CONFIG_ROWS = 10
        private val POINT_PRESETS = listOf(10, 20, 30, 40, 50, 60, 70, 80, 90, 100, 150, 200, 250, 300, 400, 500, 750, 1000)
        private val RULETA_PRESETS = listOf(
            listOf(100, 200, 300, 500), listOf(50, 100, 150, 200),
            listOf(200, 500, 750, 1000), listOf(500, 1000)
        )
        private val EDIT_TOKENS = listOf("<LISTO>", "<BORRAR>") +
            " ABCDEFGHIJKLMNÑOPQRSTUVWXYZ0123456789.,!¡?¿-:$()/&+".map { it.toString() }
        private val LED_TESTS = listOf(
            LedMode.NORMAL, LedMode.ACIERTO, LedMode.MONONA, LedMode.BLANQUEADA,
            LedMode.COLOR_AZUL, LedMode.COLOR_VERDE, LedMode.COLOR_ROJO, LedMode.COLOR_MORADO, LedMode.APAGADO
        )

        fun fmtTime(sec: Int): String = String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60)
        fun money(n: Long): String = "$" + NumberFormat.getIntegerInstance(Locale("es", "CO")).format(n)
    }

    init {
        val a = _admin.value
        music.baseVolume = a.musicVolume / 100f
        sound.voiceVolume = a.voiceVolume / 100f
        sound.pack = _config.value.voice

        applyBaseLed(send = false)
        serial.onConnected = { applyBaseLed(send = true) }
        serial.start()
        media.rescan()

        viewModelScope.launch {
            media.index.collect {
                music.setPlaylist(it.music)
                sound.reloadEffects(it.effects)
            }
        }
        viewModelScope.launch { serial.incoming.collect { feed(it) } }
        viewModelScope.launch {
            serial.lines.collect { if (it.length > 1 && _screen.value == Screen.MONITOR) monitorLogLine("« $it") }
        }
        viewModelScope.launch { events.collect { handle(it) } }
        viewModelScope.launch { engine.fx.collect { onFx(it) } }
        viewModelScope.launch {
            billing.events.collect {
                when (it) {
                    BillingEvent.TIME_WARNING -> sound.play("alerta_tiempo", important = true)
                    BillingEvent.TIME_UP -> sound.play("game_over", alt = listOf("tiempo_agotado"), important = true, interrupt = true)
                }
            }
        }
        viewModelScope.launch {   // el reloj se congela mientras el administrador está en los menús
            _screen.collect {
                billing.paused = it == Screen.PIN || it == Screen.ADMIN || it == Screen.MONITOR || it == Screen.TEXTEDIT
            }
        }
        viewModelScope.launch {   // recordatorio de voz en la pantalla de espera
            while (isActive) {
                delay(45_000)
                if (_screen.value == Screen.IDLE && !billing.canStart()) sound.play("inserte_moneda")
            }
        }
        viewModelScope.launch { delay(2500); sound.play("bienvenida", important = true) }
    }

    override fun onCleared() {
        serial.stop()
        music.release()
        sound.release()
    }

    private fun billingText(a: AdminSettings, c: Int, r: Int): String = when (a.billingMode) {
        BillingMode.LIBRE -> "MODO LIBRE"
        BillingMode.CREDITOS -> "$c CRÉDITO" + if (c == 1) "" else "S"
        BillingMode.TIEMPO -> "TIEMPO ${fmtTime(r)}"
    }

    // ------------------------------------------------ entrada (Arduino o teclado de pruebas)

    private fun feed(c: Char) {
        monitorFeed(c)
        parser.feed(c)
    }

    fun keyDown(c: Char) {
        if (c == 'N' || c == 'E') {
            if (heldKeys[c]?.isActive == true) return
            heldKeys[c] = viewModelScope.launch {
                while (isActive) { feed(c); delay(150) }
            }
        } else {
            feed(c)
        }
    }

    fun keyUp(c: Char) { heldKeys.remove(c)?.cancel() }

    // ------------------------------------------------ enrutador de eventos

    private fun handle(e: GameEvent) {
        if (e == GameEvent.Coin) {
            if (billing.onCoin()) {
                sound.sfx("moneda", ToneGenerator.TONE_PROP_BEEP2)
                sound.play("moneda_insertada", important = true)
                if (_screen.value == Screen.ADMIN) refreshAdmin()
            }
            return
        }
        if (e == GameEvent.AdminCombo) {
            if (_screen.value in setOf(Screen.IDLE, Screen.CONFIG, Screen.GAME, Screen.WINNER, Screen.BRACKET)) startPin(PinPurpose.ENTER)
            return
        }
        when (_screen.value) {
            Screen.IDLE -> if (e == GameEvent.AcceptShort) { if (billing.canStart()) openConfig() else sound.play("inserte_moneda") }
            Screen.CONFIG -> handleConfig(e)
            Screen.SETUP -> handleSetup(e)
            Screen.BRACKET -> handleBracket(e)
            Screen.GAME -> handleGame(e)
            Screen.WINNER -> handleWinner(e)
            Screen.PIN -> handlePin(e)
            Screen.ADMIN -> handleAdmin(e)
            Screen.MONITOR -> handleMonitor(e)
            Screen.TEXTEDIT -> handleText(e)
        }
    }

    // ------------------------------------------------ configuración y juego

    private fun openConfig() {
        media.rescan()
        _cursor.value = CONFIG_ROWS - 1
        _screen.value = Screen.CONFIG
    }

    private fun handleConfig(e: GameEvent) {
        when (e) {
            GameEvent.NavShort -> _cursor.value = (_cursor.value + 1) % CONFIG_ROWS
            GameEvent.AcceptShort -> activateRow(_cursor.value, big = false)
            GameEvent.ForceTurnLong -> activateRow(_cursor.value, big = true)
            GameEvent.UndoLong -> _screen.value = Screen.IDLE
            else -> {}
        }
    }

    /** Jugadores (personas) válidos: múltiplo del tamaño del equipo; en campeonato, 4/8/16 participantes. */
    private fun fixPlayers(m: GameMode, n: Int, t: Int): Int {
        if (m == GameMode.CAMPEONATO) { val e = n / t; return if (e in listOf(4, 8, 16)) n else 8 * t }
        val e = (n / t).coerceIn(2, 48 / t)
        return e * t
    }

    private fun nextTarget(m: GameMode, cur: Int, big: Boolean): Int = when (m) {
        GameMode.CLASICA, GameMode.RANASOS -> { val v = cur + if (big) 2000 else 500; if (v > 10000) 1000 else v }
        GameMode.CAMPEONATO -> cyc(listOf(200, 300, 500, 1000, 2000), cur, false)
        GameMode.VEINTIUNO -> cyc(listOf(21, 210, 2100), cur, false)
        GameMode.BOLITEJO -> cyc(listOf(21, 27), cur, false)
        GameMode.GUERRA -> { val v = cur + 1; if (v > 9) 3 else v }
        else -> cur
    }

    private fun activateRow(row: Int, big: Boolean) {
        val c = _config.value
        val a = _admin.value
        val m = c.mode
        when (row) {
            0 -> {
                val t = cyc(listOf(1, 2, 3, 4, 6), c.teamSize, big)
                _config.value = c.copy(teamSize = t, players = fixPlayers(m, c.players, t), galloTapado = c.galloTapado && t == 1)
            }
            1 -> {
                val modes = GameMode.values().filter { it == GameMode.CLASICA || it in a.enabledModes }
                val nm = modes[(modes.indexOf(m) + 1) % modes.size]
                _config.value = c.copy(mode = nm, target = ModeRules.defaultTarget(nm), players = fixPlayers(nm, c.players, c.teamSize))
            }
            2 -> {
                val t = c.teamSize
                if (m == GameMode.CAMPEONATO) _config.value = c.copy(players = cyc(listOf(4, 8, 16).map { it * t }, c.players, big))
                else {
                    val v = c.players + t * (if (big) 5 else 1)
                    _config.value = c.copy(players = if (v > 48) 2 * t else v)
                }
            }
            3 -> _config.value = c.copy(target = nextTarget(m, c.target, big))
            4 -> if (ModeRules.usesMonona(m) && a.allowMonona) _config.value = c.copy(monona = !c.monona)
            5 -> if (ModeRules.usesTurn(m)) _config.value = c.copy(
                turnMode = if (c.turnMode == TurnMode.INTERCALADOS) TurnMode.SEGUIDOS else TurnMode.INTERCALADOS
            )
            6 -> if (ModeRules.usesBlanq(m) && a.allowBlanqueada) _config.value = c.copy(blanqueada = !c.blanqueada)
            7 -> if (ModeRules.usesGallo(m) && a.allowGallo && c.teamSize == 1) _config.value = c.copy(galloTapado = !c.galloTapado)
            8 -> {
                val packs = media.voicePacks()
                val i = packs.indexOfFirst { it.equals(c.voice, ignoreCase = true) }
                _config.value = c.copy(voice = packs[(i + 1) % packs.size])
            }
            9 -> beginFromConfig()
            else -> {}
        }
        sound.pack = _config.value.voice
        if (row != 9) store.saveConfig(_config.value)
    }

    /** Configuración efectiva: apaga lo que no aplica a la modalidad o está deshabilitado por el administrador. */
    private fun sanitized(): GameConfig {
        val a = _admin.value
        val c = _config.value
        val m = if (m0(c, a)) c.mode else GameMode.CLASICA
        return c.copy(
            mode = m,
            players = fixPlayers(m, c.players, c.teamSize),
            monona = c.monona && ModeRules.usesMonona(m) && a.allowMonona,
            blanqueada = c.blanqueada && ModeRules.usesBlanq(m) && a.allowBlanqueada,
            galloTapado = c.galloTapado && ModeRules.usesGallo(m) && a.allowGallo && c.teamSize == 1
        )
    }
    private fun m0(c: GameConfig, a: AdminSettings) = c.mode == GameMode.CLASICA || c.mode in a.enabledModes

    private fun beginFromConfig() {
        if (!billing.canStart()) { sound.play("inserte_moneda"); _screen.value = Screen.IDLE; return }
        val c = sanitized()
        store.saveConfig(_config.value)
        setupNames = MutableList(c.players) { "JUGADOR ${it + 1}" }
        setupAvatars = MutableList(c.players) { it % 8 }
        setupPhotos = MutableList(c.players) { null }
        if (_admin.value.nameScreen) openNameEdit(0) else launchGame()
    }

    private fun teamName(i: Int, members: List<Int>): String {
        if (members.size == 1) return setupNames[members[0]]
        val custom = members.map { setupNames[it] }.filter { !it.startsWith("JUGADOR ") }
        return if (custom.size == members.size) custom.joinToString("+") { it.take(6) } else "EQUIPO ${i + 1}"
    }

    private fun launchGame() {
        val c = sanitized()
        allTeams = (0 until c.players).toList().chunked(c.teamSize)       // equipos con jugadores consecutivos
        teamNames = allTeams.mapIndexed { i, m -> teamName(i, m) }
        _allNames.value = teamNames
        gameFinalized = false
        _beerWon.value = false
        val ec = c.copy(players = allTeams.size)                          // el motor juega con equipos
        if (c.mode == GameMode.CAMPEONATO) startTournament(ec)
        else { _isTournament.value = false; setGameIdentity(null, allTeams.size); startGame(ec) }
    }

    private fun setGameIdentity(map: List<Int>?, count: Int) {
        fun src(i: Int) = map?.get(i) ?: i
        gameTeams = (0 until count).map { i -> allTeams.getOrElse(src(i)) { listOf(src(i)) } }
        _gameNames.value = (0 until count).map { i -> teamNames.getOrElse(src(i)) { "JUGADOR ${i + 1}" } }
        _gameAvatars.value = gameTeams.map { m -> setupAvatars.getOrElse(m[0]) { 0 } }
        _gamePhotos.value = gameTeams.map { m -> setupPhotos.getOrNull(m[0]) }
    }

    /** Quién lanza por el equipo [i] en su turno número [turns]: los integrantes se turnan. */
    fun faceOf(i: Int, turns: Int): Face {
        val members = gameTeams.getOrNull(i)
        val p = if (members.isNullOrEmpty()) i else members[turns % members.size]
        return Face(setupAvatars.getOrElse(p) { p % 8 }, setupPhotos.getOrNull(p), setupNames.getOrElse(p) { "JUGADOR ${p + 1}" })
    }

    fun memberNames(i: Int): String {
        val members = gameTeams.getOrNull(i) ?: return ""
        return if (members.size <= 1) "" else members.joinToString(" · ") { setupNames.getOrElse(it) { "?" } }
    }

    private fun startGame(c: GameConfig) {
        engine.start(c)
        _overlay.value = null
        _lit.value = null
        applyBaseLed(send = true)
        _screen.value = Screen.GAME
    }

    private fun tag(i: Int): String {
        val n = _gameNames.value.getOrNull(i)
        return if (n == null || n.startsWith("JUGADOR ")) "J${i + 1}" else n.take(10)
    }

    // ------------------------------------------------ asistente de jugadores (nombre, avatar, foto)

    private fun openNameEdit(i: Int) {
        textTarget = TextTarget.PLAYER_NAME
        _setup.value = SetupState(i, setupNames.size, avatar = setupAvatars[i])
        _textEdit.value = TextEditState("NOMBRE DEL JUGADOR ${i + 1} DE ${setupNames.size}", setupNames[i])
        _screen.value = Screen.TEXTEDIT
    }

    private fun handleSetup(e: GameEvent) {
        val st = _setup.value ?: return
        val opts = if (_admin.value.webcam) 9 else 8
        when (st.stage) {
            SetupStage.AVATAR -> when (e) {
                GameEvent.NavShort -> _setup.value = st.copy(avatar = (st.avatar + 1) % opts)
                GameEvent.AcceptShort ->
                    if (st.avatar == 8) _setup.value = st.copy(stage = SetupStage.PHOTO, photo = null, message = "")
                    else commitPlayer(st.index, st.avatar, null)
                GameEvent.ForceTurnLong -> launchGame()     // el resto de jugadores con valores por defecto
                GameEvent.UndoLong -> openNameEdit(st.index)
                else -> {}
            }
            SetupStage.PHOTO -> when (e) {
                GameEvent.AcceptShort ->
                    if (st.photo != null) commitPlayer(st.index, st.index % 8, st.photo)
                    else if (!capturing) capturePhoto(st.index)
                GameEvent.NavShort ->
                    if (st.photo != null) _setup.value = st.copy(photo = null, message = "")
                    else _setup.value = st.copy(stage = SetupStage.AVATAR)
                GameEvent.UndoLong -> _setup.value = st.copy(stage = SetupStage.AVATAR, photo = null)
                else -> {}
            }
        }
    }

    private fun commitPlayer(i: Int, avatar: Int, photo: File?) {
        setupAvatars[i] = avatar
        setupPhotos[i] = photo
        if (i + 1 < setupNames.size) openNameEdit(i + 1) else launchGame()
    }

    private fun capturePhoto(index: Int) {
        capturing = true
        viewModelScope.launch {
            try {
                for (n in 3 downTo 1) { _setup.value = _setup.value?.copy(countdown = n, message = ""); delay(1000) }
                _setup.value = _setup.value?.copy(countdown = 0)
                val act = captureAction
                if (act == null) { _setup.value = _setup.value?.copy(message = "SIN CÁMARA DISPONIBLE"); return@launch }
                val dir = File(getApplication<Application>().filesDir, "fotos").also { it.mkdirs() }
                val f = File(dir, "p${index}_${System.currentTimeMillis()}.jpg")
                act(f) { ok ->
                    _setup.value = _setup.value?.copy(photo = if (ok) f else null, message = if (ok) "" else "ERROR AL TOMAR LA FOTO")
                }
            } finally {
                capturing = false
            }
        }
    }

    // ------------------------------------------------ campeonato

    private fun startTournament(c: GameConfig) {
        _isTournament.value = true
        _bracket.value = Bracket.create(c.players)
        _bracketMsg.value = ""
        duel = null
        _screen.value = Screen.BRACKET
    }

    private fun handleBracket(e: GameEvent) {
        when (e) {
            GameEvent.AcceptShort -> startDuel()
            GameEvent.UndoLong -> { clearTournament(); _screen.value = Screen.IDLE }
            else -> {}
        }
    }

    private fun startDuel() {
        val b = _bracket.value ?: return
        val (r, m) = b.current() ?: return
        val match = b.rounds[r][m]
        val a = match.a ?: return
        val bb = match.b ?: return
        duel = r to m
        val base = sanitized()
        val c = base.copy(mode = GameMode.CLASICA, players = 2, monona = false, galloTapado = false)
        setGameIdentity(listOf(a, bb), 2)
        startGame(c)
    }

    private fun handleDuelEnd(winners: List<Int>) {
        val d = duel ?: return
        val b = _bracket.value ?: return
        val m = b.rounds[d.first][d.second]
        val w = (if (winners.firstOrNull() == 0) m.a else m.b) ?: return
        val nb = b.withWinner(d.first, d.second, w)
        _bracket.value = nb
        if (nb.champion != null) {
            finalizeGame()           // cobro, auditoría y sorteo una sola vez, al coronar al campeón
        } else {
            _bracketMsg.value = "¡GANÓ ${_allNames.value.getOrElse(w) { "JUGADOR ${w + 1}" }}!"
            _screen.value = Screen.BRACKET
        }
    }

    private fun clearTournament() {
        _isTournament.value = false
        _bracket.value = null
        duel = null
    }

    private fun handleGame(e: GameEvent) {
        if (billing.isExpired()) return          // marcador congelado hasta insertar moneda
        when (e) {
            is GameEvent.Hole -> engine.onHole(e.code)
            GameEvent.Blank -> engine.onBlank()
            GameEvent.UndoLong -> { bannerJob?.cancel(); engine.undo() }
            GameEvent.ForceTurnLong -> engine.forceTurn()
            else -> {}
        }
        syncScreen()
    }

    private fun handleWinner(e: GameEvent) {
        when (e) {
            GameEvent.AcceptShort -> {
                applyBaseLed(true)
                clearTournament()
                if (billing.canStart()) openConfig() else _screen.value = Screen.IDLE
            }
            GameEvent.NavShort -> { applyBaseLed(true); clearTournament(); _screen.value = Screen.IDLE }
            GameEvent.UndoLong -> if (!_isTournament.value) { engine.undo(); applyBaseLed(true) }
            else -> {}
        }
        syncScreen()
    }

    private fun syncScreen() {
        if (_screen.value == Screen.GAME || _screen.value == Screen.WINNER) {
            _screen.value = if (engine.state.value?.phase == Phase.WINNER) Screen.WINNER else Screen.GAME
        }
    }

    // ------------------------------------------------ fin de partida: cobro, auditoría, sorteo

    private fun finalizeGame() {
        if (gameFinalized) return
        gameFinalized = true
        billing.chargeGame()
        audit.games = audit.games + 1
        if (drawBeer()) {
            _beerWon.value = true
            audit.beers = audit.beers + 1
            sound.play("premio_cerveza", important = true)
        }
    }

    /** Cada ciclo de X partidas se sortea cuál de ellas gana el premio (X = 1: todas). */
    private fun drawBeer(): Boolean {
        val x = _admin.value.beerEvery
        if (x <= 0) return false
        var count = audit.beerCount + 1
        var target = audit.beerTarget
        if (target < 1 || target > x) target = Random.nextInt(1, x + 1)
        val won = count == target
        if (count >= x) { count = 0; target = Random.nextInt(1, x + 1) }
        audit.beerCount = count
        audit.beerTarget = target
        return won
    }

    // ------------------------------------------------ efectos: animaciones + luces + voces

    private fun onFx(fx: GameFx) {
        val a = _admin.value
        when (fx) {
            is GameFx.Hit -> {
                val j = "${tag(fx.player)}"
                val words = SpanishNumbers.words(fx.points)
                _lit.value = HoleLit(fx.code, ++counter)
                val big = fx.code in "RrBU" || fx.points >= a.highScore
                when (fx.code) {
                    'R' -> {
                        show(FxKind.RANA_GRANDE, "¡RANA GRANDE!", "$j  +${fx.points}", fx.player, fx.tn)
                        sound.play("rana_grande", "¡Rana grande, $words puntos!", important = true)
                        sound.fanfare()
                    }
                    'r' -> {
                        show(FxKind.RANA_PEQUENA, "¡RANAS PEQUEÑAS!", "$j  +${fx.points}", fx.player, fx.tn)
                        sound.play("rana_pequena", "¡Ranas pequeñas, $words puntos!", important = true)
                        sound.fanfare()
                    }
                    'B' -> {
                        show(FxKind.BOTELLA, "¡BOTELLA!", "$j  +${fx.points}")
                        sound.play("botella", "¡Botella, $words puntos!", important = true)
                        sound.fanfare()
                    }
                    'U' -> {
                        show(FxKind.RULETA, "¡RULETA!", "$j  +${fx.points}")
                        sound.play("ruleta", "¡Ruleta! $words puntos", important = true)
                    }
                    else -> {
                        if (big) show(FxKind.ALTO, "¡${fx.points} PUNTOS!", j)
                        else show(FxKind.NORMAL, "+${fx.points}", j)
                        sound.sfx("hueco")
                        sound.play("${fx.points}pts", "¡$words!")
                    }
                }
                if (big) flashLed(LedMode.ACIERTO, 1600, sendRevert = false)
            }
            is GameFx.Miss -> {
                show(FxKind.BLANCO, "¡BLANCO!", "${tag(fx.player)}")
                sound.sfx("blanco", ToneGenerator.TONE_PROP_NACK)
                sound.play("fallaste", alt = listOf("blanco"))
            }
            is GameFx.Blanqueada -> {
                show(FxKind.BLANQUEADA, "¡BLANQUEADA!", "${tag(fx.player)}  -${fx.penalty}", fx.player, fx.tn)
                sound.play("blanqueada", important = true)
                flashLed(LedMode.BLANQUEADA, 4000)
            }
            is GameFx.Monona -> {
                show(FxKind.MONONA, "¡MOÑONA!", "${tag(fx.player)} GANA", fx.player, fx.tn)
                sound.play("monona", important = true, interrupt = true)
                sound.fanfare()
                flashLed(LedMode.MONONA, 8000)
            }
            is GameFx.Overshoot -> show(FxKind.DEVUELTO, "¡TE PASASTE!", "${tag(fx.player)} devuelve puntos")
            is GameFx.TurnChange -> {
                sound.play("cambio_turno", important = true)
                bannerJob?.cancel()
                bannerJob = viewModelScope.launch { delay(2500); engine.endTurnBanner() }
            }
            is GameFx.Winner -> {
                _overlay.value = null
                if (engine.state.value?.wonByMonona != true) {
                    sound.play("ganador", important = true)
                    sound.fanfare()
                }
                if (_isTournament.value) handleDuelEnd(fx.players) else finalizeGame()
                flashLed(LedMode.MONONA, 12000)
            }
            is GameFx.TejoMonona -> {
                show(FxKind.MONONA, "¡MOÑONA!  +9", tag(fx.player), fx.player, fx.tn)
                sound.play("monona", important = true)
                sound.fanfare()
                flashLed(LedMode.ACIERTO, 1600, sendRevert = false)
            }
            is GameFx.Strike -> {
                show(FxKind.STRIKE, "¡MOÑONA!", "${tag(fx.player)} · 10 pinos", fx.player, fx.tn)
                sound.play("monona", important = true)
                sound.fanfare()
                flashLed(LedMode.MONONA, 2500)
            }
            is GameFx.Spare -> {
                show(FxKind.SPARE, "¡MEDIA MOÑONA!", tag(fx.player))
                sound.play("media_monona", important = true)
                flashLed(LedMode.ACIERTO, 1600, sendRevert = false)
            }
            is GameFx.Bust -> {
                show(FxKind.BUST, "¡ESTALLASTE!", tag(fx.player))
                sound.play("estallaste", important = true)
                flashLed(LedMode.BLANQUEADA, 3000)
            }
            is GameFx.LifeLost -> {
                show(FxKind.VIDA, "¡PIERDE UNA VIDA!", fx.players.joinToString(" · ") { tag(it) })
                sound.play("vida_perdida", important = true)
            }
            is GameFx.Eliminated -> {
                show(FxKind.VIDA, "¡ELIMINADO!", tag(fx.player))
                sound.play("eliminado", important = true)
            }
            is GameFx.StepUp -> {
                _lit.value = HoleLit(engine.state.value?.ladder?.getOrNull(fx.step - 1) ?: 'R', ++counter)
                show(FxKind.ESCALON, "¡ESCALÓN ${fx.step}/${fx.total}!", tag(fx.player))
                sound.play("escalon")
            }
            GameFx.Undo -> show(FxKind.DESHECHO, "DESHECHO", "último tiro anulado")
        }
    }

    private fun folderFor(kind: FxKind): String? = when (kind) {
        FxKind.RANA_GRANDE -> "rana_grande"
        FxKind.RANA_PEQUENA -> "rana_pequena"
        FxKind.BOTELLA -> "botella"
        FxKind.RULETA -> "ruleta"
        FxKind.ALTO -> "puntaje_alto"
        FxKind.MONONA -> "monona"
        FxKind.BLANQUEADA -> "blanqueada"
        FxKind.STRIKE -> "monona"
        else -> null
    }

    private fun framePlayer(p: Int, k: FrameKind) {
        _playerFx.value = PlayerFx(++counter, p, k)
        playerFxJob?.cancel()
        playerFxJob = viewModelScope.launch { delay(2600); _playerFx.value = null }
    }

    private fun show(kind: FxKind, title: String, sub: String, player: Int = -1, tn: Int = 0) {
        val anim = folderFor(kind)?.let { media.pickAnimation(it) }
        val frame = when (kind) {
            FxKind.RANA_GRANDE, FxKind.RANA_PEQUENA -> FrameKind.RANA
            FxKind.BLANQUEADA -> FrameKind.BLANQ
            FxKind.MONONA, FxKind.STRIKE -> FrameKind.MONONA
            else -> null
        }
        val face = if (frame != null && player >= 0) faceOf(player, tn) else null
        if (frame != null && player >= 0) framePlayer(player, frame)
        _overlay.value = UiFx(++counter, kind, title, sub, anim, face, frame)
        overlayJob?.cancel()
        overlayJob = viewModelScope.launch {
            delay(if (anim != null) Constants.ANIM_MS else 2200L)
            _overlay.value = null
        }
    }

    private fun flashLed(mode: LedMode, ms: Long, sendRevert: Boolean = true) {
        if (_admin.value.ledPreset != LedPreset.REACTIVO) return
        ledJob?.cancel()
        _led.value = mode
        serial.send(mode.cmd)
        ledJob = viewModelScope.launch {
            delay(ms)
            _led.value = LedMode.NORMAL
            if (sendRevert) serial.send(LedMode.NORMAL.cmd)
        }
    }

    private fun applyBaseLed(send: Boolean) {
        ledJob?.cancel()
        val m = _admin.value.ledPreset.mode ?: LedMode.NORMAL
        _led.value = m
        if (send) serial.send(m.cmd)
    }

    // ================================================================ ADMINISTRADOR

    private fun startPin(p: PinPurpose) {
        if (p == PinPurpose.ENTER) previousScreen = _screen.value
        val msg = when (p) {
            PinPurpose.ENTER -> "INGRESE EL PIN"
            PinPurpose.NEW -> "ELIJA EL NUEVO PIN"
            PinPurpose.RESET -> "CONFIRME EL PIN PARA REINICIAR"
        }
        _pin.value = PinState(p, message = msg)
        _screen.value = Screen.PIN
    }

    private fun handlePin(e: GameEvent) {
        val p = _pin.value ?: return
        when (e) {
            GameEvent.NavShort -> _pin.value = p.copy(current = (p.current + 1) % 10)
            GameEvent.AcceptShort -> {
                val d = p.digits + p.current
                if (d.size < 4) _pin.value = p.copy(digits = d, current = 0) else submitPin(p, d)
            }
            GameEvent.UndoLong -> cancelPin(p)
            else -> {}
        }
    }

    private fun submitPin(p: PinState, d: List<Int>) {
        val code = d.joinToString("")
        if (p.purpose == PinPurpose.NEW) {
            setAdmin(_admin.value.copy(pin = code))
            backToAdmin()
            return
        }
        val real = _admin.value.pin.takeIf { it.length == 4 } ?: "1234"
        if (code == real) {
            if (p.purpose == PinPurpose.ENTER) { _adminCursor.value = 0; backToAdmin() }
            else { audit.resetAudit(); backToAdmin() }
        } else {
            val att = p.attempts + 1
            if (att >= 3) cancelPin(p)
            else _pin.value = p.copy(digits = emptyList(), current = 0, message = "PIN INCORRECTO", attempts = att)
        }
    }

    private fun cancelPin(p: PinState) {
        if (p.purpose == PinPurpose.ENTER) exitAdmin() else backToAdmin()
    }

    private fun backToAdmin() {
        refreshAdmin()
        _screen.value = Screen.ADMIN
    }

    private fun exitAdmin() {
        applyBaseLed(true)
        _screen.value = if (previousScreen in setOf(Screen.GAME, Screen.WINNER, Screen.CONFIG)) previousScreen else Screen.IDLE
    }

    private fun handleAdmin(e: GameEvent) {
        when (e) {
            GameEvent.NavShort -> _adminCursor.value = (_adminCursor.value + 1) % rowDefs().size
            GameEvent.AcceptShort -> activateAdmin(false)
            GameEvent.ForceTurnLong -> activateAdmin(true)
            GameEvent.UndoLong -> exitAdmin()
            else -> {}
        }
    }

    private fun activateAdmin(big: Boolean) {
        rowDefs().getOrNull(_adminCursor.value)?.act?.invoke(big)
        if (_screen.value == Screen.ADMIN) refreshAdmin()
    }

    private fun refreshAdmin() {
        _adminLines.value = rowDefs().map { AdminLine(it.label, it.value) }
    }

    private fun setAdmin(n: AdminSettings) {
        val old = _admin.value
        _admin.value = n
        store.saveAdmin(n)
        music.baseVolume = n.musicVolume / 100f
        sound.voiceVolume = n.voiceVolume / 100f
        if (old.ledPreset != n.ledPreset) applyBaseLed(true)
    }

    private class RowDef(val label: String, val value: String, val act: (Boolean) -> Unit)

    private fun <T> cyc(list: List<T>, cur: T, back: Boolean): T {
        val i = list.indexOf(cur)
        val n = if (i < 0) 0 else if (back) (i - 1 + list.size) % list.size else (i + 1) % list.size
        return list[n]
    }

    private fun stepInt(cur: Int, min: Int, max: Int, step: Int, big: Boolean, bigStep: Int): Int {
        val v = cur + if (big) bigStep else step
        return if (v > max) min else v
    }

    private fun rowDefs(): List<RowDef> {
        val a = _admin.value
        val rows = ArrayList<RowDef>()
        fun upd(f: (AdminSettings) -> AdminSettings) { setAdmin(f(_admin.value)) }
        fun yn(b: Boolean) = if (b) "SÍ" else "NO"
        fun pts(label: String, get: (AdminSettings) -> Int, set: (AdminSettings, Int) -> AdminSettings) {
            rows += RowDef(label, get(a).toString()) { big -> upd { set(it, cyc(POINT_PRESETS, get(it), big)) } }
        }

        // --- cobro
        rows += RowDef("MODO DE COBRO", a.billingMode.label) { big ->
            upd { it.copy(billingMode = cyc(BillingMode.values().toList(), it.billingMode, big)) }
        }
        rows += RowDef("VALOR DE CADA MONEDA", money(a.coinValue.toLong())) { big ->
            upd { it.copy(coinValue = stepInt(it.coinValue, 0, 50000, 500, big, 5000)) }
        }
        rows += RowDef("MINUTOS POR MONEDA", "${a.minutesPerCoin} MIN") { big ->
            upd { it.copy(minutesPerCoin = stepInt(it.minutesPerCoin, 1, 60, 1, big, 5)) }
        }
        rows += RowDef("AVISO DE TIEMPO (FALTANDO)", fmtTime(a.warnSeconds)) { big ->
            upd { it.copy(warnSeconds = stepInt(it.warnSeconds, 30, 600, 30, big, 60)) }
        }
        rows += RowDef("COSTO POR PARTIDA", "${a.costPerGame} CRÉD.") { big ->
            upd { it.copy(costPerGame = stepInt(it.costPerGame, 1, 10, 1, big, 2)) }
        }
        rows += RowDef("SORTEO PREMIO CADA X PARTIDAS", if (a.beerEvery == 0) "DESACTIVADO" else a.beerEvery.toString()) { big ->
            upd { it.copy(beerEvery = stepInt(it.beerEvery, 0, 13, 1, big, 3)) }
        }

        // --- tabla de puntajes
        pts("RANA GRANDE (PTS)", { it.ranaGrande }, { s, v -> s.copy(ranaGrande = v) })
        pts("RANAS PEQUEÑAS (PTS)", { it.ranaPequena }, { s, v -> s.copy(ranaPequena = v) })
        pts("BOTELLA (PTS)", { it.botella }, { s, v -> s.copy(botella = v) })
        rows += RowDef("RULETA / BONO (AL AZAR)", a.ruletaOptions.joinToString("/")) { big ->
            upd { it.copy(ruletaOptions = cyc(RULETA_PRESETS, it.ruletaOptions, big)) }
        }
        for (i in 0 until 10) {
            pts("HUECO ${i + 5} (${Constants.SCORE_HOLES[i]})", { it.holePoints[i] },
                { s, v -> s.copy(holePoints = s.holePoints.toMutableList().also { l -> l[i] = v }) })
        }
        rows += RowDef("DESCUENTO POR BLANQUEADA", "-${a.blanqueadaPenalty}") { big ->
            upd { it.copy(blanqueadaPenalty = cyc(listOf(0, 50, 100, 150, 200, 300, 500), it.blanqueadaPenalty, big)) }
        }
        rows += RowDef("PUNTAJE EXACTO (DEVOLUCIÓN)", yn(a.exactRule)) { _ -> upd { it.copy(exactRule = !it.exactRule) } }
        rows += RowDef("PUNTAJE ALTO DESDE", a.highScore.toString()) { big ->
            upd { it.copy(highScore = cyc(listOf(100, 150, 200, 250, 300, 500), it.highScore, big)) }
        }

        // --- luces, modalidades, audio
        rows += RowDef("LUCES NEÓN", a.ledPreset.name) { big ->
            upd { it.copy(ledPreset = cyc(LedPreset.values().toList(), it.ledPreset, big)) }
        }
        rows += RowDef("MODALIDAD MOÑONA", yn(a.allowMonona)) { _ -> upd { it.copy(allowMonona = !it.allowMonona) } }
        rows += RowDef("MODALIDAD BLANQUEADA", yn(a.allowBlanqueada)) { _ -> upd { it.copy(allowBlanqueada = !it.allowBlanqueada) } }
        rows += RowDef("MODALIDAD GALLO TAPADO", yn(a.allowGallo)) { _ -> upd { it.copy(allowGallo = !it.allowGallo) } }
        rows += RowDef("PANTALLA NOMBRES/AVATARES/WEBCAM", yn(a.nameScreen)) { _ -> upd { it.copy(nameScreen = !it.nameScreen) } }
        rows += RowDef("PANTALLA: FOTO CON WEBCAM", yn(a.webcam)) { _ -> upd { it.copy(webcam = !it.webcam) } }
        for (m in GameMode.values()) {
            if (m == GameMode.CLASICA) continue
            rows += RowDef("MODALIDAD ${m.label}", yn(m in a.enabledModes)) { _ ->
                upd { it.copy(enabledModes = if (m in it.enabledModes) it.enabledModes - m else it.enabledModes + m) }
            }
        }
        rows += RowDef("21: AL ESTALLAR VUELVE A", if (a.bustCheckpoint) "15" else "0") { _ -> upd { it.copy(bustCheckpoint = !it.bustCheckpoint) } }
        rows += RowDef("RANASOS: BOTELLAS SUMAN", yn(a.ranasosBotellas)) { _ -> upd { it.copy(ranasosBotellas = !it.ranasosBotellas) } }
        rows += RowDef("VOLUMEN DE MÚSICA", "${a.musicVolume}%") { big ->
            upd { it.copy(musicVolume = stepInt(it.musicVolume, 0, 100, 10, big, 50)) }
        }
        rows += RowDef("VOLUMEN DE VOCES", "${a.voiceVolume}%") { big ->
            upd { it.copy(voiceVolume = stepInt(it.voiceVolume, 0, 100, 10, big, 50)) }
        }
        val idx = media.index.value
        rows += RowDef("ESCANEAR MULTIMEDIA", "F:${idx.backgrounds.size} P:${idx.publicity.size} M:${idx.music.size}") { _ -> media.rescan() }
        rows += RowDef("TEXTO DE LA MARQUESINA", a.marquee.take(22) + if (a.marquee.length > 22) "…" else "") { _ ->
            textTarget = TextTarget.MARQUEE
            _textEdit.value = TextEditState("TEXTO DE LA MARQUESINA", a.marquee)
            _screen.value = Screen.TEXTEDIT
        }
        rows += RowDef("CAMBIAR PIN", "****") { _ -> startPin(PinPurpose.NEW) }

        // --- auditoría
        rows += RowDef("MONEDAS TOTALES", audit.coins.toString()) { _ -> }
        rows += RowDef("DINERO RECAUDADO", money(audit.money)) { _ -> }
        rows += RowDef("PARTIDAS JUGADAS", audit.games.toString()) { _ -> }
        rows += RowDef("PREMIOS ENTREGADOS", audit.beers.toString()) { _ -> }
        rows += RowDef("REINICIAR CONTABILIDAD", "(PIN)") { _ -> startPin(PinPurpose.RESET) }

        // --- herramientas
        rows += RowDef("MONITOR SERIAL / TEST 14 HUECOS", "ABRIR") { _ -> openMonitor() }
        rows += RowDef("SALIR", "") { _ -> exitAdmin() }
        return rows
    }

    // ------------------------------------------------ editor de texto (N = siguiente letra, E = elegir)

    private fun handleText(e: GameEvent) {
        val s = _textEdit.value
        when (e) {
            GameEvent.NavShort -> _textEdit.value = s.copy(charIdx = (s.charIdx + 1) % EDIT_TOKENS.size)
            GameEvent.AcceptShort -> when (val t = EDIT_TOKENS[s.charIdx]) {
                "<LISTO>" -> finishText()
                "<BORRAR>" -> _textEdit.value = s.copy(text = s.text.dropLast(1))
                else -> if (s.text.length < 120) _textEdit.value = s.copy(text = s.text + t)
            }
            GameEvent.ForceTurnLong -> finishText()
            GameEvent.UndoLong -> cancelText()
            else -> {}
        }
    }

    private fun cancelText() {
        if (textTarget == TextTarget.PLAYER_NAME) { _setup.value = null; _screen.value = Screen.CONFIG } else backToAdmin()
    }

    private fun finishText() {
        val t = _textEdit.value.text.trim()
        if (textTarget == TextTarget.PLAYER_NAME) {
            val st = _setup.value ?: return
            setupNames[st.index] = t.ifEmpty { "JUGADOR ${st.index + 1}" }
            _setup.value = st.copy(stage = SetupStage.AVATAR, avatar = setupAvatars[st.index], photo = null, message = "")
            _screen.value = Screen.SETUP
        } else {
            setAdmin(_admin.value.copy(marquee = t.ifEmpty { AdminSettings().marquee }))
            backToAdmin()
        }
    }

    fun editTokens(): List<String> = EDIT_TOKENS

    // ------------------------------------------------ monitor serial / test de huecos

    private fun openMonitor() {
        _monLog.value = emptyList()
        _monCounts.value = emptyMap()
        _monLit.value = emptySet()
        monLedIdx = -1
        _monLed.value = "E: probar luces"
        _screen.value = Screen.MONITOR
    }

    private fun handleMonitor(e: GameEvent) {
        when (e) {
            GameEvent.AcceptShort -> {
                monLedIdx = (monLedIdx + 1) % LED_TESTS.size
                val m = LED_TESTS[monLedIdx]
                serial.send(m.cmd)
                _monLed.value = "LUCES: ${m.cmd}"
            }
            GameEvent.UndoLong -> { applyBaseLed(true); backToAdmin() }
            else -> {}
        }
    }

    private fun describe(c: Char): String {
        val i = Constants.HOLE_CODES.indexOf(c)
        return when {
            c == 'M' -> "Monedero"
            c == '0' -> "Sensor de Blanco"
            c == 'N' -> "Botón Navegar"
            c == 'E' -> "Botón Aceptar"
            c == 'R' -> "Hueco 1 · Rana Grande"
            c == 'r' -> "Hueco 2 · Ranas Pequeñas"
            c == 'B' -> "Hueco 3 · Botella"
            c == 'U' -> "Hueco 4 · Ruleta"
            i >= 0 -> "Hueco ${i + 1}"
            else -> "Desconocido"
        }
    }

    private fun monitorFeed(c: Char) {
        if (_screen.value != Screen.MONITOR) return
        _monCounts.value = _monCounts.value.toMutableMap().also { it[c] = (it[c] ?: 0) + 1 }
        _monLit.value = _monLit.value + c
        viewModelScope.launch { delay(600); _monLit.value = _monLit.value - c }
        val now = System.currentTimeMillis()
        val last = monLastLog[c] ?: 0L
        if ((c != 'N' && c != 'E') || now - last > 600) monitorLogLine("'$c'  ${describe(c)}")
        monLastLog[c] = now
    }

    private fun monitorLogLine(text: String) {
        val t = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        _monLog.value = (listOf("$t  $text") + _monLog.value).take(14)
    }
}

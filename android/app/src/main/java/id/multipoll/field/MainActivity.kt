package id.multipoll.field

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.core.view.WindowCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    private lateinit var session: FieldSession
    private var revision by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = getSharedPreferences("appearance", MODE_PRIVATE)
        FieldLanguage.english = prefs.getString("language", "en") != "id"
        session = FieldSession(this) { runOnUiThread { revision++ } }
        setContent {
            val state = remember(revision) { SessionView(session) }
            var theme by remember { mutableStateOf(prefs.getString("theme", "Sistem") ?: "Sistem") }
            var design by remember { mutableStateOf(prefs.getString("design", "Klasik") ?: "Klasik") }
            val dark = theme == "Gelap" || (theme == "Sistem" && isSystemInDarkTheme())
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            MaterialTheme(colorScheme = if (dark) FieldDark else FieldLight) {
                FieldConsole(session, state, theme, design, { en ->
                    if (FieldLanguage.english == en) return@FieldConsole
                    prefs.edit().putString("language", if (en) "en" else "id").apply()
                    FieldLanguage.english = en
                    if (!session.connected && !session.busy) session.refresh()
                }, { theme = it; prefs.edit().putString("theme", it).apply() },
                    { design = it; prefs.edit().putString("design", it).apply() })
            }
        }
    }

    override fun onStart() {
        super.onStart()
        session.refresh()
    }

    override fun onStop() {
        session.disconnect()
        super.onStop()
    }

    override fun onDestroy() {
        session.destroy()
        super.onDestroy()
    }
}

internal class SessionView(session: FieldSession) {
    val devices = session.devices.toList()
    val connected = session.connected
    val busy = session.busy
    val polling = session.polling
    val unlocked = session.unlocked
    val status = session.status
    val target = session.target
    val sample = session.sample
    val sampleTimeMs = session.sampleTimeMs
    val idle get() = connected && !busy && !polling
}

internal data class ReadSetup(
    val unit: String = "1", val fc: Int = 3, val address: String = "0", val count: String = "1",
    val timeout: String = "1000", val interval: String = "1000"
)

internal data class PortSetup(val name: String? = null, val baud: Int = 19200, val parity: Int = 0, val stop: Int = 2)

private enum class Pane(val idLabel: String, val enLabel: String, val idTitle: String, val enTitle: String) {
    PORT("Port", "Port", "Sambungan USB", "USB connection"), READ("Baca", "Read", "Pembacaan", "Readings"), WRITE("Tulis", "Write", "Penulisan", "Write commands");
    val label get() = bilingual(idLabel, enLabel)
    val title get() = bilingual(idTitle, enTitle)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FieldConsole(session: FieldSession, state: SessionView, theme: String, design: String,
                         setEnglish: (Boolean) -> Unit, setTheme: (String) -> Unit, setDesign: (String) -> Unit) {
    var pane by rememberSaveable { mutableStateOf(Pane.PORT) }
    var port by remember { mutableStateOf(PortSetup()) }
    var read by remember { mutableStateOf(ReadSetup()) }
    val imeOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val modern = design == "Modern"
    val navigate: (Pane) -> Unit = { item ->
        if (pane == Pane.WRITE && item != pane) session.unlock(false)
        pane = item
    }
    val openSettings = {
        if (pane == Pane.WRITE) session.unlock(false)
        showSettings = true
    }
    val closeSettings = { showSettings = false }
    val settingsLabel = bilingual("Pengaturan", "Settings")
    BackHandler(enabled = showSettings, onBack = closeSettings)
    if (showSettings) {
        SettingsScreen(settingsLabel, theme, design, setEnglish, setTheme, setDesign, closeSettings)
        return
    }
    Surface(color = FieldColors.background, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().imePadding()) {
            if (modern) {
                Surface(color = FieldColors.primaryContainer) {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("MultiPoll  /  Field", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = openSettings) { Text(settingsLabel) }
                    }
                }
                PrimaryTabRow(selectedTabIndex = pane.ordinal) {
                    Pane.entries.forEach { item ->
                        Tab(selected = item == pane, onClick = { navigate(item) }, text = { Text(item.label) })
                    }
                }
            }
            key(pane) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(Modifier.widthIn(max = 640.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        if (modern) Text(pane.title, modifier = Modifier.padding(top = 12.dp),
                            style = MaterialTheme.typography.headlineSmall)
                        else {
                            ConsoleHeading(pane.title)
                            TextButton(onClick = openSettings) { Text(settingsLabel) }
                        }
                        StatusPanel(state)
                        if (pane == Pane.PORT) LanguageChoice(setEnglish)
                        when (pane) {
                            Pane.PORT -> PortScreen(session, state, port, { port = it }, onRead = { pane = Pane.READ })
                            Pane.READ -> ReadScreen(session, state, read) { read = it }
                            Pane.WRITE -> key(state.connected, state.target) {
                                WriteScreen(session, state, read.unit) { verify ->
                                    read = verify
                                    pane = Pane.READ
                                    session.unlock(false)
                                    session.read(verify.unit.toInt(), verify.fc, verify.address.toInt(), 1,
                                        verify.timeout.toInt(), verify.interval.toInt(), false)
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
            if (!modern && !imeOpen) NavigationBar(containerColor = FieldColors.surface, tonalElevation = 0.dp,
                windowInsets = WindowInsets(0, 0, 0, 0)) {
                Pane.entries.forEachIndexed { index, item ->
                    NavigationBarItem(selected = pane == item, onClick = { navigate(item) },
                        icon = { InstrumentGlyph(index) }, label = { Text(item.label) })
                }
            }
        }
    }
}

@Composable
private fun LanguageChoice(setEnglish: (Boolean) -> Unit) {
    val languages = listOf("English", "Bahasa Indonesia")
    Choice(bilingual("Bahasa", "Language"), bilingual(languages[1], languages[0]), languages, true) {
        setEnglish(it == 0)
    }
}

@Composable
private fun SettingsScreen(title: String, theme: String, design: String, setEnglish: (Boolean) -> Unit,
                           setTheme: (String) -> Unit, setDesign: (String) -> Unit, onBack: () -> Unit) {
    val themes = listOf("Sistem", "Putih", "Gelap")
    val designs = listOf("Klasik", "Modern")
    val themeLabels = if (FieldLanguage.english) listOf("System", "White", "Dark") else themes
    val designLabels = listOf(bilingual("Klasik", "Classic"), "Modern")
    Surface(color = FieldColors.background, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                TextButton(onClick = onBack) { Text(bilingual("Kembali", "Back")) }
                ConsoleHeading(title)
                Choice(bilingual("Tema", "Theme"), themeLabels[themes.indexOf(theme).coerceAtLeast(0)], themeLabels, true) {
                    setTheme(themes[it])
                }
                LanguageChoice(setEnglish)
                Choice(bilingual("Desain", "Design"), designLabels[designs.indexOf(design).coerceAtLeast(0)], designLabels, true) {
                    setDesign(designs[it])
                }
            }
        }
    }
}

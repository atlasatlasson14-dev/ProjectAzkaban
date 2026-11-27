package com.projectazkaban

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import java.net.URL

private val ComponentActivity.dataStore by preferencesDataStore(name = "azkaban_settings")
private val TOS_ACCEPTED = booleanPreferencesKey("tos_accepted")

data class GameItem(
    val name: String,
    val version: String,
    val description: String,
    val downloadUrl: String = "",
    val fileName: String = ""
)

private val sampleGames = listOf(
    GameItem("Add your first game", "—", "Your APK catalogue will appear here when connected to your Azkaban server.")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AzkabanTheme {
                var tosAccepted by remember { mutableStateOf(false) }
                var loaded by remember { mutableStateOf(false) }
                val scope = rememberCoroutineScope()
                LaunchedEffect(Unit) {
                    tosAccepted = dataStore.data.first()[TOS_ACCEPTED] ?: false
                    loaded = true
                }
                if (!loaded) {
                    Box(Modifier.fillMaxSize().background(Background), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Accent)
                    }
                } else if (!tosAccepted) {
                    TermsScreen(
                        onAccept = {
                            scope.launch {
                                dataStore.edit { it[TOS_ACCEPTED] = true }
                                tosAccepted = true
                            }
                        }
                    )
                } else {
                    AzkabanApp()
                }
            }
        }
    }
}

@Composable
private fun AzkabanTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent, secondary = Cyan, background = Background,
            surface = Surface, onPrimary = Color.White, onBackground = Color.White,
            onSurface = Color.White
        ),
        content = content
    )
}

private val Background = Color(0xFF090812)
private val Surface = Color(0xFF171426)
private val Surface2 = Color(0xFF211B35)
private val Accent = Color(0xFF9B5CFF)
private val Cyan = Color(0xFF55D8FF)
private val Muted = Color(0xFFAAA4BC)

@Composable
private fun TermsScreen(onAccept: () -> Unit) {
    var checked by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().background(Background).padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("PROJECT", color = Muted, fontSize = 14.sp, letterSpacing = 5.sp)
        Text("AZKABAN", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(18.dp))
        Text("TERMS OF SERVICE", color = Accent, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Surface(color = Surface, shape = RoundedCornerShape(18.dp), modifier = Modifier.weight(1f, fill = false)) {
            LazyColumn(Modifier.padding(18.dp)) {
                item {
                    Text("Please read before continuing", fontWeight = FontWeight.Bold, fontSize = 19.sp)
                    Spacer(Modifier.height(12.dp))
                    val sections = listOf(
                        "APK installation" to "Project Azkaban provides access to APK files selected and published by its administrator. Android installation prompts are controlled by the operating system. Only install files from sources you trust.",
                        "Game rules and bans" to "Some game publishers prohibit modifications or unofficial software. Using an APK or modification may violate a game's rules and could lead to account restrictions, suspensions, or bans. You are responsible for reviewing each game's rules before use.",
                        "No guarantee" to "Project Azkaban is provided as-is. We do not guarantee that every APK or modification will work, remain compatible, or be free of defects. We are not responsible for lost progress, damaged data, account penalties, or device issues arising from third-party software, to the extent permitted by applicable law.",
                        "Mods" to "Mod Maker features are intended for authorized, local modifications on games that support them. Do not use the app to bypass anti-cheat systems, access protected online services, or infringe another party's rights.",
                        "Third-party software" to "Games, APKs, names, and trademarks belong to their respective owners. Project Azkaban is independent and is not affiliated with Meta, Google, Android, or any game publisher unless expressly stated.",
                        "Your responsibility" to "You agree to use the application lawfully, respect third-party terms, and keep backups of important files and saved data."
                    )
                    sections.forEach { (title, body) ->
                        Spacer(Modifier.height(10.dp))
                        Text(title, color = Cyan, fontWeight = FontWeight.Bold)
                        Text(body, color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("This notice is a starting point, not legal advice or a substitute for a privacy policy and legally reviewed terms.", color = Muted, fontSize = 11.sp)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { checked = !checked }) {
            Checkbox(checked = checked, onCheckedChange = { checked = it }, colors = CheckboxDefaults.colors(checkedColor = Accent))
            Text("I have read and agree to the Terms of Service", color = Color.White, fontSize = 13.sp)
        }
        Button(
            onClick = onAccept, enabled = checked,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Accent),
            shape = RoundedCornerShape(14.dp)
        ) { Text("ACCEPT & CONTINUE", fontWeight = FontWeight.Bold) }
    }
}

private enum class Page { HOME, LIBRARY, DOWNLOADS, MODS, ADMIN }

@Composable
private fun AzkabanApp() {
    var page by remember { mutableStateOf(Page.HOME) }
    var games by remember { mutableStateOf(sampleGames) }
    var downloaded by remember { mutableStateOf(listOf<String>()) }
    var adminMode by remember { mutableStateOf(false) }

    Row(Modifier.fillMaxSize().background(Background)) {
        Column(
            Modifier.width(178.dp).fillMaxHeight().background(Surface).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("AZKABAN", color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp)
            Text("QUEST CLIENT", color = Accent, fontSize = 10.sp, letterSpacing = 2.sp)
            Spacer(Modifier.height(12.dp))
            NavItem("Home", page == Page.HOME) { page = Page.HOME }
            NavItem("APK Library", page == Page.LIBRARY) { page = Page.LIBRARY }
            NavItem("Downloads", page == Page.DOWNLOADS) { page = Page.DOWNLOADS }
            NavItem("AI Mod Maker", page == Page.MODS) { page = Page.MODS }
            NavItem("Admin", page == Page.ADMIN) { page = Page.ADMIN }
            Spacer(Modifier.weight(1f))
            Text("PROJECT AZKABAN • 1.0", color = Muted, fontSize = 9.sp)
        }
        Column(Modifier.fillMaxSize().padding(24.dp)) {
            when (page) {
                Page.HOME -> HomePage(games, downloaded) { page = it }
                Page.LIBRARY -> LibraryPage(games, downloaded) { downloaded = downloaded + it }
                Page.DOWNLOADS -> DownloadsPage(downloaded)
                Page.MODS -> ModMakerPage()
                Page.ADMIN -> AdminPage(
                    onAdmin = { adminMode = it },
                    adminMode = adminMode,
                    onAdd = { games = games + it }
                )
            }
        }
    }
}

@Composable
private fun NavItem(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(if (selected) Surface2 else Color.Transparent, RoundedCornerShape(10.dp))
            .clickable { onClick() }.padding(horizontal = 12.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = if (selected) Color.White else Muted, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, fontSize = 13.sp)
    }
}

@Composable
private fun PageTitle(title: String, subtitle: String) {
    Text(title, fontSize = 27.sp, fontWeight = FontWeight.Black, color = Color.White)
    Spacer(Modifier.height(4.dp))
    Text(subtitle, color = Muted, fontSize = 12.sp)
    Spacer(Modifier.height(22.dp))
}

@Composable
private fun HomePage(games: List<GameItem>, downloads: List<String>, navigate: (Page) -> Unit) {
    PageTitle("Welcome to Azkaban", "Your Quest APK and local mod workspace.")
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StatCard("APK LISTINGS", games.size.toString(), Modifier.weight(1f))
        StatCard("DOWNLOADS", downloads.size.toString(), Modifier.weight(1f))
        StatCard("MOD WORKSPACE", "READY", Modifier.weight(1f))
    }
    Spacer(Modifier.height(22.dp))
    Surface(color = Surface, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Text("YOUR LIBRARY", color = Accent, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 2.sp)
            Spacer(Modifier.height(8.dp))
            Text("Your games. Your mods. Your Quest.", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("APK listings appear after you connect the catalogue backend or add them through the admin workflow.", color = Muted, fontSize = 12.sp)
            Spacer(Modifier.height(14.dp))
            Button(onClick = { navigate(Page.LIBRARY) }, colors = ButtonDefaults.buttonColors(containerColor = Accent)) {
                Text("OPEN APK LIBRARY")
            }
        }
    }
    Spacer(Modifier.height(18.dp))
    Text("QUICK ACCESS", color = Muted, fontWeight = FontWeight.Bold, fontSize = 11.sp)
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        QuickButton("Browse APKs") { navigate(Page.LIBRARY) }
        QuickButton("Create a mod") { navigate(Page.MODS) }
        QuickButton("Downloads") { navigate(Page.DOWNLOADS) }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier) {
    Surface(modifier, color = Surface, shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(15.dp)) {
            Text(label, color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
            Text(value, color = Color.White, fontWeight = FontWeight.Black, fontSize = 23.sp)
        }
    }
}

@Composable
private fun QuickButton(text: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, border = androidx.compose.foundation.BorderStroke(1.dp, Accent)) { Text(text, fontSize = 11.sp) }
}

@Composable
private fun LibraryPage(games: List<GameItem>, downloads: List<String>, onDownload: (String) -> Unit) {
    PageTitle("APK Library", "Applications published by the Project Azkaban administrator.")
    if (games.isEmpty()) Text("No APKs have been published yet.", color = Muted)
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(games) { game ->
            Surface(color = Surface, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(game.name, color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Version ${game.version}", color = Accent, fontSize = 11.sp)
                        Text(game.description, color = Muted, fontSize = 11.sp)
                    }
                    Button(onClick = { onDownload(game.name) }, colors = ButtonDefaults.buttonColors(containerColor = Accent)) {
                        Text(if (downloads.contains(game.name)) "ADDED" else "DOWNLOAD", fontSize = 10.sp)
                    }
                }
            }
        }
    }
    Text("Note: catalogue download URLs are configured through the backend API before public release.", color = Muted, fontSize = 10.sp)
}

@Composable
private fun DownloadsPage(downloaded: List<String>) {
    PageTitle("Downloads", "APK downloads and installation status.")
    if (downloaded.isEmpty()) Text("No downloads yet.", color = Muted)
    downloaded.forEach { name ->
        Surface(color = Surface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.weight(1f), color = Color.White)
                Text("QUEUED", color = Cyan, fontSize = 10.sp)
            }
        }
    }
    Text("The production downloader and installer are connected in the Android integration milestone; this screen currently tracks selected items.", color = Muted, fontSize = 10.sp)
}

@Composable
private fun ModMakerPage() {
    var game by remember { mutableStateOf("Ripple") }
    var request by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("") }
    PageTitle("AI Mod Maker", "Create authorized local modifications for supported games.")
    Text("SELECT GAME", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(6.dp))
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }) { Text(game) }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            listOf("Ripple", "Other supported game").forEach {
                DropdownMenuItem(text = { Text(it) }, onClick = { game = it; expanded = false })
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    Text("DESCRIBE YOUR MOD", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(6.dp))
    OutlinedTextField(
        value = request, onValueChange = { request = it },
        modifier = Modifier.fillMaxWidth().height(120.dp),
        placeholder = { Text("Example: Make the monster ignore the player in local/offline play...") }
    )
    Spacer(Modifier.height(12.dp))
    Button(
        onClick = { result = "Mod request saved locally. Connect the Azkaban AI backend and a game-specific mod adapter to generate and install a compatible mod." },
        enabled = request.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = Accent)
    ) { Text("GENERATE MOD") }
    if (result.isNotBlank()) {
        Spacer(Modifier.height(14.dp))
        Surface(color = Surface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
            Text(result, Modifier.padding(16.dp), color = Muted, fontSize = 12.sp)
        }
    }
    Spacer(Modifier.height(14.dp))
    Text("Mod generation requires a verified game-specific adapter. The app will not bypass anti-cheat or modify online services.", color = Muted, fontSize = 10.sp)
}

@Composable
private fun AdminPage(onAdmin: (Boolean) -> Unit, adminMode: Boolean, onAdd: (GameItem) -> Unit) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var version by remember { mutableStateOf("1.0") }
    var description by remember { mutableStateOf("") }
    var adminCode by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            message = "Selected APK: ${uri.lastPathSegment ?: "file"}. Configure the secure admin backend to upload and publish this file."
        }
    }
    PageTitle("Admin Console", "Administrator-only catalogue management.")
    if (!adminMode) {
        Text("Enter the admin access code configured by your server administrator.", color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(adminCode, { adminCode = it }, label = { Text("Admin code") }, singleLine = true)
        Spacer(Modifier.height(10.dp))
        Button(onClick = { message = "Admin authentication requires the server-side admin endpoint. Do not ship a shared admin password inside the APK." }, colors = ButtonDefaults.buttonColors(containerColor = Accent)) {
            Text("SIGN IN")
        }
        if (message.isNotBlank()) Text(message, color = Cyan, fontSize = 11.sp)
    } else {
        OutlinedTextField(name, { name = it }, label = { Text("Game / APK name") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(version, { version = it }, label = { Text("Version") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(description, { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { picker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream")) }) { Text("SELECT APK") }
            Button(onClick = {
                if (name.isNotBlank()) {
                    onAdd(GameItem(name, version, description))
                    name = ""; description = ""; message = "Listing added to this session. Publish it through the secured backend for other users."
                }
            }, colors = ButtonDefaults.buttonColors(containerColor = Accent)) { Text("ADD LISTING") }
        }
        if (message.isNotBlank()) Text(message, color = Cyan, fontSize = 11.sp)
    }
    Spacer(Modifier.height(18.dp))
    Text("Security: admin authentication and APK uploads must be enforced by the backend, not by a client-side PIN.", color = Muted, fontSize = 10.sp)
}

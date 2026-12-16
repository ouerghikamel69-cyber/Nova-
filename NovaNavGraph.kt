package com.nova.superapp.ui.navigation

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.ToneGenerator
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextOverflow

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.animation.core.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.nova.superapp.feature.ai.NovaAiViewModel
import com.nova.superapp.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import com.nova.superapp.data.network.NovaChatTurn
import kotlinx.coroutines.delay
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.drawscope.Stroke
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.*

enum class NovaDestination(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", Icons.Outlined.Dashboard),
    AI("ai", "AI", Icons.Outlined.AutoAwesome),
    TRADING("trading", "Learn", Icons.Outlined.School),
    SOCIAL("social", "Social", Icons.Outlined.Groups),
    CHAT("chat", "Chat", Icons.Outlined.ChatBubbleOutline),
    NEWS("news", "News", Icons.Outlined.Newspaper),
    MARKET("market", "Market", Icons.Outlined.Storefront),
    TOOLS("tools", "Tools", Icons.Outlined.Build),
    PROFILE("profile", "Profile", Icons.Outlined.PersonOutline),
    WALLET("wallet", "Wallet", Icons.Outlined.AccountBalanceWallet),
    SHARE("share", "NOVA Share", Icons.Outlined.Share),
    MUSLIM("muslim", "NOVA Muslim", Icons.Outlined.AutoAwesome),
}

@Composable
fun NovaAppShell() {
    var introComplete by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(2300)
        introComplete = true
    }
    if (!introComplete) {
        NovaIntroScreen()
        return
    }
    val auth = remember { FirebaseAuth.getInstance() }
    var currentUser by remember { mutableStateOf(auth.currentUser) }
    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { currentUser = it.currentUser }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }
    if (currentUser == null) {
        LoginScreen(auth)
        return
    }
    MainNovaWorkspace(auth, currentUser!!)
}


@Composable
private fun NovaIntroScreen() {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val alpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(850),
        label = "introAlpha"
    )
    val scale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.72f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 150f),
        label = "introScale"
    )
    val pulseTransition = rememberInfiniteTransition(label = "novaPulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.045f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "logoPulse"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF070B19),
                        Color(0xFF111735),
                        Color(0xFF241447),
                        Color(0xFF080D20)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.graphicsLayer {
                this.alpha = alpha
                scaleX = scale * pulse
                scaleY = scale * pulse
            }
        ) {
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF71E7FF), Color(0xFF8B72FF), Color(0xFFD18BFF))
                        ),
                        shape = MaterialTheme.shapes.extraLarge
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "N",
                    color = Color(0xFF080D20),
                    style = MaterialTheme.typography.displayLarge,
                    fontWeight = FontWeight.Black
                )
            }
            Spacer(Modifier.height(24.dp))
            Text(
                "N O V A",
                color = Color.White,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "A NEW SPACE TO CREATE",
                color = Color(0xFFB9C8F5),
                style = MaterialTheme.typography.labelMedium,
                letterSpacing = 2.4f.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(34.dp))
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = Color(0xFF82E8FF),
                strokeWidth = 2.dp
            )
        }
    }
}

@Composable
private fun LoginScreen(auth: FirebaseAuth) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var createAccount by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text("NOVA", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(8.dp))
        Text(if (createAccount) "Create your NOVA account" else "Sign in to continue",
            style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(20.dp))
        OutlinedTextField(
            value = email, onValueChange = { email = it.trim(); error = null },
            modifier = Modifier.fillMaxWidth(), label = { Text("Email") },
            singleLine = true, enabled = !busy
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = password, onValueChange = { password = it; error = null },
            modifier = Modifier.fillMaxWidth(), label = { Text("Password") },
            singleLine = true, visualTransformation = PasswordVisualTransformation(), enabled = !busy
        )
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = {
                if (email.isBlank() || password.length < 6) {
                    error = "Enter a valid email and a password with at least 6 characters."
                } else {
                    busy = true
                    error = null
                    val task = if (createAccount) auth.createUserWithEmailAndPassword(email, password)
                               else auth.signInWithEmailAndPassword(email, password)
                    task.addOnCompleteListener { result ->
                        busy = false
                        if (!result.isSuccessful) error =
                            result.exception?.localizedMessage ?: "Authentication failed."
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy && email.isNotBlank() && password.length >= 6
        ) {
            if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            else Text(if (createAccount) "Create account" else "Sign in")
        }
        TextButton(
            onClick = { createAccount = !createAccount; error = null },
            enabled = !busy, modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (createAccount) "I already have an account — Sign in"
                 else "New to NOVA? Create account")
        }

        if (!createAccount) {
            TextButton(
                onClick = {
                    if (email.isBlank()) {
                        error = "Enter your email first, then tap Forgot password."
                    } else {
                        busy = true
                        error = null
                        auth.sendPasswordResetEmail(email.trim())
                            .addOnCompleteListener { result ->
                                busy = false
                                error = if (result.isSuccessful) {
                                    "If an account exists for this email, a password reset link has been sent. Check your inbox and spam folder."
                                } else {
                                    result.exception?.localizedMessage ?: "Could not send the password reset email."
                                }
                            }
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Forgot password?")
            }
        }
        error?.let { Spacer(Modifier.height(8.dp)); Text(it, color = MaterialTheme.colorScheme.error) }
        Spacer(Modifier.height(12.dp))
        Text("Sign-in uses Firebase Authentication. Email/password sign-in must be enabled in Firebase.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MainNovaWorkspace(auth: FirebaseAuth, user: FirebaseUser) {
    var selectedTab by remember { mutableStateOf(NovaDestination.HOME) }
    val baseDestinations = if (selectedTab == NovaDestination.SOCIAL || selectedTab == NovaDestination.WALLET) {
        listOf(NovaDestination.HOME, NovaDestination.TRADING, NovaDestination.SOCIAL, NovaDestination.WALLET, NovaDestination.PROFILE)
    } else {
        listOf(NovaDestination.HOME, NovaDestination.TRADING, NovaDestination.AI, NovaDestination.NEWS, NovaDestination.PROFILE)
    }
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("nova_preferences", Context.MODE_PRIVATE) }
    var muslimEnabled by remember { mutableStateOf(prefs.getBoolean("nova_muslim_enabled", false)) }
    val primaryDestinations = if (muslimEnabled) baseDestinations + NovaDestination.MUSLIM else baseDestinations
    val toneGenerator = remember { ToneGenerator(AudioManager.STREAM_SYSTEM, 24) }
    DisposableEffect(toneGenerator) { onDispose { toneGenerator.release() } }
    var soundEnabled by remember { mutableStateOf(prefs.getBoolean("sound_enabled", false)) }
    var selectedTheme by remember { mutableStateOf(prefs.getString("app_theme", "Violet") ?: "Violet") }
    val appLanguage = remember { mutableStateOf(prefs.getString("language", "English") ?: "English") }
    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = {
        val density = LocalDensity.current
        val keyboardVisible = WindowInsets.ime.getBottom(density) > 0
        if (!keyboardVisible) NavigationBar(
            containerColor = if (selectedTheme == "Glass") Color(0x66202D49) else Color(0xFF111A31),
            contentColor = Color.White,
            modifier = Modifier.then(if (selectedTheme == "Glass") Modifier.padding(horizontal = 10.dp, vertical = 6.dp) else Modifier),
            windowInsets = WindowInsets(0.dp)
        ) {
            primaryDestinations.forEach { destination ->
                NavigationBarItem(
                    selected = selectedTab == destination,
                    onClick = {
                        selectedTab = destination
                        if (soundEnabled) {
                            runCatching { toneGenerator.startTone(ToneGenerator.TONE_PROP_ACK, 45) }
                        }
                    },
                    icon = {
                        Icon(destination.icon, contentDescription = destination.label,
                            tint = if (selectedTab == destination) Color(0xFF8DEBFF) else Color(0xFFD6E2F5),
                            modifier = Modifier.size(23.dp))
                    },
                    label = { Text(localizedDestinationLabel(destination, appLanguage.value)) }
                )
            }
        }
    }) { innerPadding ->
        Box(
            Modifier.fillMaxSize().background(
                Brush.linearGradient(novaThemeColors(selectedTheme))
            )
        ) {
        Column(
            Modifier.fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .padding(horizontal = 18.dp, vertical = 10.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    user.email ?: "NOVA account",
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { selectedTab = NovaDestination.TOOLS }) {
                    Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = Color(0xFFB9C6E5))
                }
                TextButton(onClick = { auth.signOut() }) { Text("Sign out", maxLines = 1) }
            }

            AnimatedContent(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                targetState = selectedTab,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
                label = "novaTabTransition"
            ) { destination ->
                when (destination) {
                    NovaDestination.AI -> AiScreen()
                    NovaDestination.CHAT -> ChatScreen()
                    NovaDestination.MUSLIM -> MuslimScreen()
                    else -> Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        when (destination) {
                            NovaDestination.HOME -> HomeScreen(
                                onOpenAi = { selectedTab = NovaDestination.AI },
                                onOpenSocial = { selectedTab = NovaDestination.SOCIAL },
                                onOpenWallet = { selectedTab = NovaDestination.WALLET },
                                onOpenShare = { selectedTab = NovaDestination.SHARE }
                            )
                            NovaDestination.TRADING -> LearningScreen()
                            NovaDestination.SOCIAL -> SocialScreen()
                            NovaDestination.MARKET -> StoreScreen()
                            NovaDestination.WALLET -> WalletScreen()
                            NovaDestination.SHARE -> NovaShareScreen(user.email ?: "NOVA device")
                            NovaDestination.PROFILE -> ProfileScreen(user.email ?: "NOVA account", onSignOut = { auth.signOut() })
                            NovaDestination.NEWS -> InfoCard("NOVA Insights", "Explore useful updates, learning notes and AI insights.")
                            NovaDestination.TOOLS -> ToolsScreen(
                                soundEnabled = soundEnabled,
                                onSoundChange = {
                                    soundEnabled = it
                                    prefs.edit().putBoolean("sound_enabled", it).apply()
                                },
                                language = appLanguage.value,
                                selectedTheme = selectedTheme,
                                onThemeChange = {
                                    selectedTheme = it
                                    prefs.edit().putString("app_theme", it).apply()
                                },
                                onLanguageChange = {
                                    appLanguage.value = it
                                    prefs.edit().putString("language", it).apply()
                                },
                                muslimEnabled = muslimEnabled,
                                onMuslimEnabledChange = {
                                    muslimEnabled = it
                                    prefs.edit().putBoolean("nova_muslim_enabled", it).apply()
                                    if (!it && selectedTab == NovaDestination.MUSLIM) selectedTab = NovaDestination.HOME
                                }
                            )
                            else -> HomeScreen(
                                onOpenAi = { selectedTab = NovaDestination.AI },
                                onOpenSocial = { selectedTab = NovaDestination.SOCIAL },
                                onOpenWallet = { selectedTab = NovaDestination.WALLET },
                                onOpenShare = { selectedTab = NovaDestination.SHARE }
                            )
                        }
                    }
                }
            }
        }
        }
    }
}


private fun localizedDestinationLabel(destination: NovaDestination, language: String): String {
    return when (language) {
        "العربية" -> when (destination) {
            NovaDestination.HOME -> "الرئيسية"
            NovaDestination.AI -> "الذكاء الاصطناعي"
            NovaDestination.TRADING -> "التعلّم"
            NovaDestination.SOCIAL -> "اجتماعي"
            NovaDestination.CHAT -> "الدردشة"
            NovaDestination.NEWS -> "الأخبار"
            NovaDestination.MARKET -> "السوق"
            NovaDestination.TOOLS -> "الإعدادات"
            NovaDestination.PROFILE -> "الملف الشخصي"
            NovaDestination.WALLET -> "المحفظة"
            NovaDestination.SHARE -> "NOVA Share"
            NovaDestination.MUSLIM -> "NOVA Muslim"
        }
        "Français" -> when (destination) {
            NovaDestination.HOME -> "Accueil"
            NovaDestination.AI -> "IA"
            NovaDestination.TRADING -> "Apprendre"
            NovaDestination.SOCIAL -> "Social"
            NovaDestination.CHAT -> "Discussion"
            NovaDestination.NEWS -> "Actualités"
            NovaDestination.MARKET -> "Marché"
            NovaDestination.TOOLS -> "Réglages"
            NovaDestination.PROFILE -> "Profil"
            NovaDestination.WALLET -> "Portefeuille"
            NovaDestination.SHARE -> "NOVA Share"
            NovaDestination.MUSLIM -> "NOVA Muslim"
        }
        else -> destination.label
    }
}


@Composable
private fun HomeScreen(
    onOpenAi: () -> Unit,
    onOpenSocial: () -> Unit,
    onOpenWallet: () -> Unit,
    onOpenShare: () -> Unit
) {
    val accent = Color(0xFFB77CFF)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Text("✦", color = Color(0xFFB98BFF), fontSize = 30.sp)
                Spacer(Modifier.width(8.dp))
                Text("NOVA", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
            }
            Icon(Icons.Outlined.Notifications, contentDescription = "Notifications", tint = Color.White)
            Spacer(Modifier.width(14.dp))
            Icon(Icons.Outlined.AccountCircle, contentDescription = "Profile", tint = Color(0xFFD7C5FF), modifier = Modifier.size(30.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Card(Modifier.fillMaxWidth().clickable(onClick = onOpenAi), shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF242345))) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.AutoAwesome, null, tint = Color(0xFFBFA0FF))
                    Spacer(Modifier.width(8.dp))
                    Text("NOVA AI", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Card(
                Modifier.weight(1f).clickable(onClick = onOpenSocial),
                shape = RoundedCornerShape(17.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF222B4C)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x6659DDF5))
            ) {
                Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(34.dp).background(
                            Brush.linearGradient(listOf(Color(0xFF7DEBFF), Color(0xFF8B7BFF), Color(0xFFDA8BFF))),
                            RoundedCornerShape(12.dp)
                        ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Groups, null, tint = Color(0xFF10172D), modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(9.dp))
                    Column {
                        Text("NOVA Social", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Community feed", color = Color(0xFFB7C5E7), fontSize = 10.sp)
                    }
                }
            }
            Card(
                Modifier.weight(1f).clickable(onClick = onOpenWallet),
                shape = RoundedCornerShape(17.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF292342)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x66B77CFF))
            ) {
                Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.AccountBalanceWallet, null, tint = Color(0xFFD0A4FF))
                    Spacer(Modifier.width(9.dp))
                    Column {
                        Text("NOVA Wallet", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Demo credits", color = Color(0xFFB7C5E7), fontSize = 10.sp)
                    }
                }
            }
        }
        Card(
            Modifier.fillMaxWidth().clickable(onClick = onOpenShare),
            shape = RoundedCornerShape(17.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF17364A)),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x6670E6FF))
        ) {
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Share, null, tint = Color(0xFF8FE8FF), modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("NOVA Share", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Send photos, videos and files to nearby NOVA devices", color = Color(0xFFB8C7E8), fontSize = 11.sp)
                }
                Icon(Icons.Outlined.ChevronRight, null, tint = Color(0xFF8FE8FF))
            }
        }
        OutlinedTextField(
            value = "", onValueChange = {}, readOnly = true,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search", color = Color(0xFFB7B8CE)) },
            leadingIcon = { Icon(Icons.Outlined.Search, null, tint = Color(0xFFB7B8CE)) },
            trailingIcon = { Icon(Icons.Outlined.Mic, null, tint = Color(0xFFB7B8CE)) },
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = Color(0xCC252943),
                focusedContainerColor = Color(0xCC252943),
                unfocusedBorderColor = Color(0x665B6388),
                focusedBorderColor = Color(0xFF9A79FF),
                unfocusedTextColor = Color.White,
                focusedTextColor = Color.White
            ),
            singleLine = true
        )
        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(25.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xCC17233F)),
            border = androidx.compose.foundation.BorderStroke(1.dp, Brush.linearGradient(listOf(Color(0xFF54D9FF), Color(0xFFB65CFF))))
        ) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Text("Hello, NOVA", color = Color(0xFFB9C6E5), fontSize = 15.sp)
                Text("How can I help you today?", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Box(
                    Modifier.size(132.dp).background(
                        Brush.radialGradient(listOf(Color(0xFF9CF5FF), Color(0xFF9A67E9), Color(0xFF29234C), Color.Transparent)),
                        androidx.compose.foundation.shape.CircleShape
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.size(84.dp).background(
                        Brush.linearGradient(listOf(Color(0xFF8CF4FF), Color(0xFF9D6BFF), Color(0xFFE4A6FF))),
                        androidx.compose.foundation.shape.CircleShape
                    ), contentAlignment = Alignment.Center) {
                        Text("✧", color = Color.White, fontSize = 52.sp, fontWeight = FontWeight.Light)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf("Smart Chat", "Analyze", "Schedule").forEach { item ->
                        Surface(color = Color(0xFF343550), shape = RoundedCornerShape(30.dp), modifier = Modifier.weight(1f)) {
                            Text("✦ $item", color = Color.White, fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 10.dp, horizontal = 3.dp), maxLines = 1)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    listOf("Creative Idea", "Code Assist").forEach { item ->
                        Surface(color = Color(0xFF343550), shape = RoundedCornerShape(30.dp), modifier = Modifier.padding(horizontal = 4.dp)) {
                            Text("✦ $item", color = Color.White, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp))
                        }
                    }
                }
            }
        }
        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xCC1B2039))
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Today's Overview & Tasks", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Icon(Icons.Outlined.ChevronRight, null, tint = Color(0xFFB8B5D0))
                }
                LinearProgressIndicator(progress = { 0.78f }, modifier = Modifier.fillMaxWidth().height(7.dp), color = Color(0xFFB66EFF), trackColor = Color(0xFF34364F))
                LinearProgressIndicator(progress = { 0.52f }, modifier = Modifier.fillMaxWidth().height(7.dp), color = Color(0xFF66BFFF), trackColor = Color(0xFF34364F))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(Triple("✓", "Task Completion", "78%"), Triple("♧", "AI Insights", "Ready"), Triple("▦", "Upcoming Meeting", "20 min")).forEach { item ->
                        Card(Modifier.weight(1f), shape = RoundedCornerShape(15.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF30364F))) {
                            Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(item.first, color = accent, fontSize = 22.sp)
                                Text(item.second, color = Color(0xFFBFC5D9), fontSize = 10.sp, lineHeight = 13.sp)
                                Text(item.third, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xCC1B2039))
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Recent Activity & Creations", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Icon(Icons.Outlined.ChevronRight, null, tint = Color(0xFFB8B5D0))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(Triple("▤", "Marketing Strategy Draft", "Document"), Triple("✧", "AI Image Generated", "Creation"), Triple("</>", "Code Refinement", "Code")).forEach { item ->
                        Card(Modifier.weight(1f), shape = RoundedCornerShape(15.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF30364F))) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(item.first, color = Color(0xFFBCA0FF), fontSize = 23.sp)
                                Text(item.second, color = Color.White, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(item.third, color = Color(0xFFADB6D0), fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun ProfileScreen(email: String, onSignOut: () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PageHeading("Profile", "Your NOVA account and preferences.")
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xCC20243D)), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Outlined.AccountCircle, null, tint = Color(0xFFB98BFF), modifier = Modifier.size(72.dp))
                Text(email, color = Color.White, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = onSignOut) { Text("Sign out") }
            }
        }
    }
}

@Composable
private fun AiScreen(
    viewModel: NovaAiViewModel = hiltViewModel()
) {
    var prompt by remember { mutableStateOf("") }
    val state by viewModel.uiState.collectAsState()
    val chatListState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(state.messages.size, state.isLoading) {
        val lastIndex = state.messages.size + if (state.isLoading) 1 else 0
        if (lastIndex > 0) chatListState.animateScrollToItem(lastIndex - 1)
    }
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
    PageHeading("NOVA AI", "Chat, learn and get help with your ideas.")
    Card(Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(16.dp)) {
            Text("NOVA • AI ASSISTANT", style = MaterialTheme.typography.titleMedium)
            Text("Your recent messages give NOVA context for its next reply.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = { viewModel.clearConversation() },
            enabled = state.messages.isNotEmpty() && !state.isLoading) { Text("New conversation") }
    }
    LazyColumn(
        state = chatListState,
        modifier = Modifier.fillMaxWidth().weight(1f).heightIn(min = 36.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(state.messages) { message ->
            ChatMessageBubble(message)
        }
        if (state.isLoading) item { InfoCard("NOVA", "Thinking…") }
    }
    OutlinedTextField(value = prompt, onValueChange = { prompt = it },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("اكتب رسالتك / Message NOVA") },
        minLines = 1, maxLines = 4, enabled = !state.isLoading,
        shape = RoundedCornerShape(24.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
            focusedTextColor = Color(0xFF111827), unfocusedTextColor = Color(0xFF111827),
            focusedBorderColor = Color(0xFFB46CFF), unfocusedBorderColor = Color(0xFFD1D5DB),
            focusedLabelColor = Color(0xFF6D28D9), unfocusedLabelColor = Color(0xFF6B7280),
            focusedPlaceholderColor = Color(0xFF6B7280), unfocusedPlaceholderColor = Color(0xFF6B7280)
        ),
        textStyle = LocalTextStyle.current.copy(
            color = Color(0xFF111827), fontSize = 16.sp, lineHeight = 24.sp,
            textDirection = TextDirection.Content
        ))
    Button(onClick = { viewModel.submitPrompt(prompt, "general"); prompt = "" },
        modifier = Modifier.fillMaxWidth(), enabled = prompt.isNotBlank() && !state.isLoading) {
        if (state.isLoading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        else Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("Send")
    }
    state.errorMessage?.let { message ->
        Spacer(Modifier.height(8.dp))
        Text(message, color = MaterialTheme.colorScheme.error)
        if (state.canRetry) {
            TextButton(
                onClick = { viewModel.retryLastPrompt() },
                enabled = !state.isLoading
            ) { Text("Try again") }
        }
    }
    }
}

@Composable
private fun LearningScreen() {
    PageHeading("Learning Center", "Learn concepts safely. This section does not place trades or handle money.")
    InfoCard("Market basics", "Learn what markets, prices and public company information mean.")
    InfoCard("Risk and uncertainty", "Understand that prices can change and losses are possible.")
    InfoCard("Practice only", "Use examples for learning. No real-money transactions are available.")
}

private fun novaThemeColors(theme: String): List<Color> = when (theme) {
    "Ocean" -> listOf(Color(0xFF061A2B), Color(0xFF0B3650), Color(0xFF12647A))
    "Emerald" -> listOf(Color(0xFF061D1A), Color(0xFF103B32), Color(0xFF17634C))
    "Sunset" -> listOf(Color(0xFF24101D), Color(0xFF54233A), Color(0xFF7A3A36))
    "Glass" -> listOf(Color(0xFF071827), Color(0xFF183A56), Color(0xFF344A70))
    else -> listOf(Color(0xFF070B19), Color(0xFF111735), Color(0xFF241447))
}

@Composable
private fun ChatScreen(viewModel: NovaAiViewModel = hiltViewModel()) {
    var draft by remember { mutableStateOf("") }
    var showHistory by remember { mutableStateOf(false) }
    val state by viewModel.uiState.collectAsState()
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    PageHeading("NOVA Chat", "Your conversations, saved automatically.")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = { showHistory = true }, enabled = state.history.isNotEmpty()) {
            Icon(Icons.Outlined.History, contentDescription = null)
            Spacer(Modifier.width(4.dp))
            Text("History")
        }
        TextButton(onClick = { viewModel.archiveAndStartNewChat() },
            enabled = state.messages.isNotEmpty() && !state.isLoading) { Text("New chat") }
    }
    LazyColumn(
        Modifier.fillMaxWidth().weight(1f).heightIn(min = 100.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(state.messages) { message ->
            ChatMessageBubble(message)
        }
        if (state.isLoading) item { InfoCard("NOVA AI", "Thinking…") }
    }
    Spacer(Modifier.height(10.dp))
    OutlinedTextField(value = draft, onValueChange = { draft = it },
        modifier = Modifier.fillMaxWidth(), label = { Text("Write a message to NOVA") },
        minLines = 2, maxLines = 4, enabled = !state.isLoading,
        shape = RoundedCornerShape(24.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
            focusedTextColor = Color(0xFF111827), unfocusedTextColor = Color(0xFF111827),
            focusedBorderColor = Color(0xFFB46CFF), unfocusedBorderColor = Color(0xFFD1D5DB),
            focusedLabelColor = Color(0xFF6D28D9), unfocusedLabelColor = Color(0xFF6B7280)
        ))
    Spacer(Modifier.height(8.dp))
    Button(onClick = { viewModel.submitPrompt(draft, "general"); draft = "" },
        modifier = Modifier.fillMaxWidth(), enabled = draft.isNotBlank() && !state.isLoading) {
        if (state.isLoading) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
            Text("NOVA is replying…")
        } else {
            Icon(Icons.Outlined.Send, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Send")
        }
    }
    state.errorMessage?.let { message ->
        Spacer(Modifier.height(8.dp))
        Text(message, color = MaterialTheme.colorScheme.error)
        if (state.canRetry) {
            TextButton(
                onClick = { viewModel.retryLastPrompt() },
                enabled = !state.isLoading
            ) { Text("Try again") }
        }
    }
    }
    if (showHistory) {
        AlertDialog(
            onDismissRequest = { showHistory = false },
            title = { Text("Chat history") },
            text = {
                Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                    state.history.forEachIndexed { index, conversation ->
                        val preview = conversation.firstOrNull { it.role == "user" }?.text.orEmpty()
                        TextButton(
                            onClick = { viewModel.restoreConversation(index); showHistory = false },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(preview.take(64).ifBlank { "Previous conversation" }, maxLines = 2)
                                Text("${conversation.size} messages", style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showHistory = false }) { Text("Close") } },
            dismissButton = {
                TextButton(onClick = { viewModel.deleteHistory() }) { Text("Clear history") }
            }
        )
    }
}

@Composable
private fun ChatMessageBubble(message: NovaChatTurn) {
    val isUser = message.role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Card(
            modifier = Modifier.widthIn(max = 320.dp),
            shape = RoundedCornerShape(
                topStart = 20.dp, topEnd = 20.dp,
                bottomStart = if (isUser) 20.dp else 5.dp,
                bottomEnd = if (isUser) 5.dp else 20.dp
            ),
            colors = CardDefaults.cardColors(
                containerColor = if (isUser) Color(0xFF7652D6) else Color(0xFF17233F),
                contentColor = Color.White
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    if (isUser) "You" else "NOVA AI",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isUser) Color(0xFFE9DDFF) else Color(0xFF9FB7DE),
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    message.text,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        color = Color(0xFFF7F8FF),
                        fontSize = 16.sp, lineHeight = 25.sp,
                        textDirection = TextDirection.Content
                    ),
                    textAlign = TextAlign.Start
                )
            }
        }
    }
}

@Composable
private fun ToolsScreen(
    soundEnabled: Boolean,
    onSoundChange: (Boolean) -> Unit,
    language: String,
    selectedTheme: String,
    onThemeChange: (String) -> Unit,
    onLanguageChange: (String) -> Unit,
    muslimEnabled: Boolean,
    onMuslimEnabledChange: (Boolean) -> Unit
) {
    val isArabic = language == "العربية"
    val isFrench = language == "Français"
    val title = when { isArabic -> "الإعدادات"; isFrench -> "Paramètres"; else -> "Settings" }
    val subtitle = when {
        isArabic -> "خصّص تجربة NOVA كما تحب."
        isFrench -> "Personnalisez votre expérience NOVA."
        else -> "Personalize your NOVA experience."
    }
    PageHeading(title, subtitle)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selectedTheme == "Glass") Color(0x552E4968) else Color(0xCC17233F),
            contentColor = Color.White
        ),
        border = if (selectedTheme == "Glass") androidx.compose.foundation.BorderStroke(1.dp, Color(0x668DEBFF)) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(if (isArabic) "المظهر والتجربة" else if (isFrench) "Apparence et expérience" else "Appearance & experience",
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (isArabic) "تأثير الزجاج" else if (isFrench) "Effet verre" else "Glass interface",
                        style = MaterialTheme.typography.bodyLarge)
                    Text(if (isArabic) "بطاقات شفافة وخلفية مستقبلية" else if (isFrench) "Cartes translucides et fond futuriste" else "Translucent cards and futuristic background",
                        style = MaterialTheme.typography.bodySmall, color = Color(0xFFB8C7E8))
                }
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = Color(0xFF80E8FF))
            }
            Text(if (isArabic) "سمة التطبيق" else if (isFrench) "Thème de l’application" else "App theme",
                style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Violet", "Ocean", "Emerald", "Sunset", "Glass").forEach { theme ->
                    FilterChip(selected = selectedTheme == theme, onClick = { onThemeChange(theme) }, label = { Text(theme) })
                }
            }
            Text(if (isArabic) "يُحفظ اختيارك تلقائياً." else if (isFrench) "Votre choix est enregistré automatiquement." else "Your choice is saved automatically.",
                style = MaterialTheme.typography.bodySmall, color = Color(0xFFB8C7E8))
            HorizontalDivider(color = Color.White.copy(alpha = 0.16f))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (isArabic) "أصوات الواجهة" else if (isFrench) "Sons de l’interface" else "Interface sounds")
                    Text(if (isArabic) "صوت خفيف عند التنقل" else if (isFrench) "Son léger lors de la navigation" else "Subtle sound on navigation",
                        style = MaterialTheme.typography.bodySmall, color = Color(0xFFB8C7E8))
                }
                Switch(checked = soundEnabled, onCheckedChange = onSoundChange)
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.16f))
            Text(if (isArabic) "لغة التطبيق" else if (isFrench) "Langue de l’application" else "App language",
                style = MaterialTheme.typography.bodyLarge)
            var expanded by remember { mutableStateOf(false) }
            Box {
                OutlinedButton(onClick = { expanded = true }) {
                    Icon(Icons.Outlined.Language, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(language)
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Outlined.ExpandMore, contentDescription = null)
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    listOf("English", "Français", "العربية").forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option) },
                            onClick = { onLanguageChange(option); expanded = false }
                        )
                    }
                }
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.16f))
            Text(if (isArabic) "الحركة والانتقالات" else if (isFrench) "Animations et transitions" else "Motion & transitions",
                style = MaterialTheme.typography.bodyLarge)
            Text(if (isArabic) "تستخدم NOVA انتقالات ناعمة ومقدمة متحركة." else if (isFrench) "NOVA utilise des transitions fluides et une introduction animée." else "NOVA uses smooth transitions and an animated intro.",
                style = MaterialTheme.typography.bodySmall, color = Color(0xFFB8C7E8))
        }
    }
    Spacer(Modifier.height(14.dp))
    HorizontalDivider(color = Color.White.copy(alpha = 0.16f))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("NOVA Muslim", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(if (isArabic) "المصحف والأذكار ومواقيت الصلاة — مجاناً" else "Quran, daily adhkar and prayer times — always free", style = MaterialTheme.typography.bodySmall, color = Color(0xFFB8C7E8))
        }
        Switch(checked = muslimEnabled, onCheckedChange = onMuslimEnabledChange)
    }
    InfoCard("NOVA", "Glass-inspired interface • Soft navigation sounds • Animated intro")
    InfoCard("About NOVA", "Developed by WERGHI DEVOLOPPER.")
}

@Composable
private fun PageHeading(title: String, subtitle: String) {
    Text(
        title,
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.headlineMedium.copy(
            fontSize = 25.sp,
            lineHeight = 32.sp,
            textDirection = TextDirection.Content
        ),
        textAlign = TextAlign.Start
    )
    Spacer(Modifier.height(6.dp))
    Text(
        subtitle,
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodyMedium.copy(
            fontSize = 14.sp,
            lineHeight = 22.sp,
            textDirection = TextDirection.Content
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Start
    )
    Spacer(Modifier.height(18.dp))
}

@Composable
private fun InfoCard(title: String, description: String) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xCC17233F), contentColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    textDirection = TextDirection.Content
                )
            )
            Spacer(Modifier.height(5.dp))
            Text(
                description,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    lineHeight = 22.sp,
                    textDirection = TextDirection.Content
                ),
                textAlign = TextAlign.Start
            )
        }
    }
    Spacer(Modifier.height(10.dp))
}


private val novaSocialHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(25, java.util.concurrent.TimeUnit.SECONDS)
        .build()
}

private suspend fun novaBackendRequest(
    path: String,
    method: String = "GET",
    body: JSONObject? = null,
    authenticated: Boolean = true
): JSONObject {
    val builder = Request.Builder()
        .url(BuildConfig.NOVA_API_BASE_URL.trimEnd('/') + path)
        .header("Accept", "application/json")
    if (authenticated) {
        val user = FirebaseAuth.getInstance().currentUser
            ?: throw IllegalStateException("Please sign in again.")
        // Prefer the cached token, but force-refresh when it is absent or blank.
        val token = user.getIdToken(false).await().token?.takeIf { it.isNotBlank() }
            ?: user.getIdToken(true).await().token?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Firebase could not refresh your sign-in. Please sign out and sign in again.")
        builder
            .header("Authorization", "Bearer $token")
            .header("X-Firebase-ID-Token", token)
    }
    val jsonType = "application/json; charset=utf-8".toMediaType()
    val requestBody = body?.toString()?.toRequestBody(jsonType)
    when (method.uppercase()) {
        "POST" -> builder.post(requestBody ?: "{}".toRequestBody(jsonType))
        "PATCH" -> builder.patch(requestBody ?: "{}".toRequestBody(jsonType))
        "PUT" -> builder.put(requestBody ?: "{}".toRequestBody(jsonType))
        "DELETE" -> builder.delete(requestBody)
        else -> builder.get()
    }
    return withContext(Dispatchers.IO) {
        novaSocialHttpClient.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            val json = runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
            if (!response.isSuccessful) {
                throw IllegalStateException(json.optString("error").ifBlank { "Server error (${response.code})." })
            }
            json
        }
    }
}



private data class NovaQuranSurah(val number:Int,val name:String,val count:Int)
private data class NovaPrayer(val name:String,val time:String)
private val novaMuslimClient by lazy { OkHttpClient() }
private suspend fun novaMuslimJson(url:String):JSONObject = withContext(Dispatchers.IO) {
    novaMuslimClient.newCall(Request.Builder().url(url).build()).execute().use { r ->
        val body=r.body?.string().orEmpty()
        if(!r.isSuccessful) throw IllegalStateException("تعذر الاتصال بالخدمة")
        JSONObject(body)
    }
}

private suspend fun novaMp3QuranSurahUrl(reciterName: String, surahNumber: Int): String {
    // Ask the catalogue for this surah first; this keeps the returned list small
    // and avoids selecting a recitation that does not contain the requested surah.
    val response = novaMuslimJson("https://www.mp3quran.net/api/v3/reciters?language=ar&sura=$surahNumber")
    val reciters = response.optJSONArray("reciters")
        ?: throw IllegalStateException("خدمة القراء لا تُرجع قائمة صالحة")

    fun normalized(value: String): String = value
        .replace(Regex("[\\u064B-\\u065F\\u0670\\u0640]"), "")
        .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
        .replace('ى', 'ي').replace('ة', 'ه').trim()

    val wanted = normalized(reciterName)
    var server = ""
    for (i in 0 until reciters.length()) {
        val reciter = reciters.optJSONObject(i) ?: continue
        val actualName = normalized(reciter.optString("name"))
        if (actualName.contains(wanted) || wanted.contains(actualName)) {
            val moshaf = reciter.optJSONArray("moshaf") ?: continue
            for (j in 0 until moshaf.length()) {
                val edition = moshaf.optJSONObject(j) ?: continue
                val available = edition.optString("surah_list")
                    .split(",").mapNotNull { it.trim().toIntOrNull() }
                val candidate = edition.optString("server").trim()
                if (surahNumber in available && candidate.startsWith("https://")) {
                    server = candidate
                    break
                }
            }
        }
        if (server.isNotBlank()) break
    }
    if (server.isBlank()) {
        throw IllegalStateException("لا توجد نسخة لهذه السورة باسم $reciterName في مكتبة الصوت حالياً")
    }
    return server.trimEnd('/') + "/" + surahNumber.toString().padStart(3, '0') + ".mp3"
}

@Composable
private fun MuslimScreen() {
    val scope = rememberCoroutineScope()
    val paper = Color(0xFFFAF8F3)
    val ink = Color(0xFF171717)
    val gold = Color(0xFFB28A45)
    val muted = Color(0xFF77736B)
    var page by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val surahs = remember { mutableStateListOf<NovaQuranSurah>() }
    var active by remember { mutableStateOf<NovaQuranSurah?>(null) }
    var verses by remember { mutableStateOf<List<String>>(emptyList()) }
    var city by remember { mutableStateOf("Tunis") }
    var prayers by remember { mutableStateOf<List<NovaPrayer>>(emptyList()) }
    var adhkarPage by remember { mutableStateOf(0) }
    var search by remember { mutableStateOf("") }
    var selectedReciter by remember { mutableStateOf("مشاري العفاسي") }
    var reciterEdition by remember { mutableStateOf("ar.alafasy") }
    var reciterMenu by remember { mutableStateOf(false) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var audioLoading by remember { mutableStateOf(false) }
    var audioPlaying by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { mediaPlayer?.stop() }
            runCatching { mediaPlayer?.release() }
            mediaPlayer = null
        }
    }

    LaunchedEffect(Unit) {
        loading = true
        runCatching {
            val a = novaMuslimJson("https://api.alquran.cloud/v1/surah").getJSONArray("data")
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                NovaQuranSurah(o.getInt("number"), o.optString("name"), o.optInt("numberOfAyahs"))
            }
        }.onSuccess { surahs.addAll(it) }
            .onFailure { error = "تعذر تحميل فهرس القرآن؛ تحقق من الإنترنت." }
        loading = false
    }

    Column(
        Modifier.fillMaxSize().background(paper).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { error = "إعدادات القراءة ستضاف هنا." }) {
                Icon(Icons.Outlined.Settings, contentDescription = "إعدادات القراءة", tint = ink)
            }
            IconButton(onClick = { search = if (search.isBlank()) " " else "" }) {
                Icon(Icons.Outlined.Search, contentDescription = "بحث", tint = ink)
            }
            Column(
                Modifier.weight(1f).background(Color(0xFFECE9E2), RoundedCornerShape(10.dp)).padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(active?.name ?: "القرآن الكريم", color = ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(if (active == null) "المصحف الشريف" else "سورة " + active!!.name + " • " + active!!.count + " آية",
                    color = muted, fontSize = 11.sp)
            }
            IconButton(onClick = { page = 0; active = null; verses = emptyList() }) {
                Icon(Icons.Outlined.MenuBook, contentDescription = "فهرس السور", tint = ink)
            }
        }

        if (search.isNotEmpty()) {
            OutlinedTextField(value = if (search == " ") "" else search, onValueChange = { search = it },
                modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("ابحث عن سورة") })
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("المصحف", "الأذكار", "الصلاة").forEachIndexed { index, label ->
                FilterChip(selected = page == index, onClick = { page = index }, label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFFE7DCC6),
                        selectedLabelColor = ink, labelColor = muted))
            }
        }

        when (page) {
            0 -> if (active == null) {
                Text("السور من الفاتحة إلى الناس", color = ink, fontWeight = FontWeight.SemiBold)
                if (loading) CircularProgressIndicator(color = gold)
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    items(surahs.filter { search.isBlank() || it.name.contains(search.trim(), ignoreCase = true) },
                        key = { it.number }) { surah ->
                        Card(Modifier.fillMaxWidth().clickable {
                            active = surah
                            scope.launch {
                                loading = true
                                error = ""
                                runCatching {
                                    val a = novaMuslimJson("https://api.alquran.cloud/v1/surah/" + surah.number)
                                        .getJSONObject("data").getJSONArray("ayahs")
                                    (0 until a.length()).map { i ->
                                        val v = a.getJSONObject(i)
                                        v.optString("text") + " ۞" + v.optInt("numberInSurah")
                                    }
                                }.onSuccess { verses = it }.onFailure { error = "تعذر تحميل السورة." }
                                loading = false
                            }
                        }, colors = CardDefaults.cardColors(containerColor = Color.White, contentColor = ink),
                            shape = RoundedCornerShape(10.dp)) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(34.dp).background(Color(0xFFF1E9D9), RoundedCornerShape(9.dp)),
                                    contentAlignment = Alignment.Center) {
                                    Text(surah.number.toString(), color = gold, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(surah.name + " • " + surah.count + " آية", Modifier.weight(1f),
                                    textAlign = TextAlign.End, fontSize = 17.sp, color = ink)
                            }
                        }
                    }
                }
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { active = null; verses = emptyList() }) { Text("الفهرس", color = gold) }
                    Spacer(Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(active!!.name, color = ink, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Text(active!!.count.toString() + " آية", color = muted, fontSize = 12.sp)
                    }
                }
                if (loading) CircularProgressIndicator(color = gold)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box {
                        OutlinedButton(onClick = { reciterMenu = true }) { Text(selectedReciter, color = ink) }
                        DropdownMenu(expanded = reciterMenu, onDismissRequest = { reciterMenu = false }) {
                            listOf(
                                "مشاري العفاسي" to "ar.alafasy",
                                "عبد الباسط عبد الصمد (مرتل)" to "ar.abdulbasitmurattal",
                                "محمود خليل الحصري" to "ar.husary",
                                "محمد صديق المنشاوي" to "ar.minshawi",
                                "محمد اللحيدان" to "mp3quran",
                                "ياسر الدوسري" to "mp3quran",
                                "أحمد نعينع" to "mp3quran"
                            ).forEach { option ->
                                DropdownMenuItem(text = { Text(option.first) }, onClick = {
                                    selectedReciter = option.first
                                    reciterEdition = option.second
                                    reciterMenu = false
                                    audioPlaying = false
                                    audioLoading = false
                                    runCatching { mediaPlayer?.stop() }
                                    runCatching { mediaPlayer?.release() }
                                    mediaPlayer = null
                                })
                            }
                        }
                    }
                    Button(enabled = !audioLoading, onClick = {
                        val surah = active
                        if (surah != null) {
                            if (audioPlaying) {
                                runCatching { mediaPlayer?.pause() }
                                audioPlaying = false
                            } else {
                                audioLoading = true
                                audioPlaying = false
                                runCatching { mediaPlayer?.release() }
                                mediaPlayer = null
                                scope.launch {
                                    runCatching {
                                        val audioUrl = if (reciterEdition == "mp3quran") {
                                            novaMp3QuranSurahUrl(selectedReciter, surah.number)
                                        } else {
                                            "https://cdn.islamic.network/quran/audio-surah/128/" + reciterEdition + "/" + surah.number + ".mp3"
                                        }
                                        val player = MediaPlayer()
                                        mediaPlayer = player
                                        player.setOnPreparedListener { prepared ->
                                            audioLoading = false
                                            audioPlaying = true
                                            prepared.start()
                                        }
                                        player.setOnCompletionListener {
                                            audioPlaying = false
                                            audioLoading = false
                                        }
                                        player.setOnErrorListener { _, _, _ ->
                                            audioLoading = false
                                            audioPlaying = false
                                            error = "تعذر تشغيل التلاوة؛ تحقق من الإنترنت وحاول مجدداً."
                                            true
                                        }
                                        player.setAudioAttributes(
                                            android.media.AudioAttributes.Builder()
                                                .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                                                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                                                .build()
                                        )
                                        player.setDataSource(audioUrl)
                                        player.prepareAsync()
                                    }.onFailure {
                                        audioLoading = false
                                        audioPlaying = false
                                        error = it.message ?: "تعذر بدء التلاوة؛ تحقق من الإنترنت."
                                    }
                                }
                            }
                        }
                    }) {
                        Text(when { audioLoading -> "جارٍ التحميل…"; audioPlaying -> "إيقاف مؤقت"; else -> "استماع للسورة" })
                    }
                    IconButton(onClick = {
                        runCatching { mediaPlayer?.stop() }
                        runCatching { mediaPlayer?.release() }
                        mediaPlayer = null
                        audioPlaying = false
                        audioLoading = false
                    }) { Icon(Icons.Outlined.Stop, contentDescription = "إيقاف التلاوة", tint = ink) }
                }
                LazyColumn(Modifier.weight(1f).fillMaxWidth().background(Color.White, RoundedCornerShape(8.dp)).padding(14.dp)) {
                    item {
                        if (active!!.number != 1 && active!!.number != 9) {
                            Text("بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ", Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                color = ink, fontSize = 26.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                                textAlign = TextAlign.Center)
                        }
                        Text(
                            verses.joinToString("     ") { it },
                            Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            color = ink,
                            fontSize = 26.sp,
                            lineHeight = 54.sp,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                            textAlign = TextAlign.Justify,
                            style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content)
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    IconButton(onClick = { error = "تم فتح أدوات القراءة." }) {
                        Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "أعلى", tint = ink)
                    }
                    IconButton(onClick = { error = "ميزة العلامة المرجعية قيد الإعداد." }) {
                        Icon(Icons.Outlined.BookmarkBorder, contentDescription = "حفظ موضع القراءة", tint = ink)
                    }
                    IconButton(onClick = { error = "يمكنك متابعة القراءة من قائمة السور." }) {
                        Icon(Icons.Outlined.VisibilityOff, contentDescription = "أدوات العرض", tint = ink)
                    }
                }
            }
            1 -> {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf("الصباح", "المساء", "النوم").forEachIndexed { i, label ->
                        FilterChip(selected = adhkarPage == i, onClick = { adhkarPage = i }, label = { Text(label) })
                    }
                }
                val entries = when (adhkarPage) {
                    1 -> listOf("أمسينا وأمسى الملك لله، والحمد لله، لا إله إلا الله وحده لا شريك له." to 1,
                        "سبحان الله وبحمده" to 100, "أستغفر الله وأتوب إليه" to 100, "الإخلاص والفلق والناس" to 3)
                    2 -> listOf("باسمك اللهم أموت وأحيا" to 1, "سبحان الله" to 33, "الحمد لله" to 33,
                        "الله أكبر" to 34, "آية الكرسي" to 1)
                    else -> listOf("أصبحنا وأصبح الملك لله، والحمد لله، لا إله إلا الله وحده لا شريك له." to 1,
                        "سبحان الله وبحمده" to 100, "أستغفر الله وأتوب إليه" to 100, "الإخلاص والفلق والناس" to 3)
                }
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(entries.size) { i ->
                        val e = entries[i]
                        var count by remember(adhkarPage, i) { mutableIntStateOf(0) }
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White, contentColor = ink)) {
                            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                Text(e.first, Modifier.fillMaxWidth(), textAlign = TextAlign.End, fontSize = 19.sp, lineHeight = 32.sp)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("العدد " + e.second + " • تم " + count, Modifier.weight(1f), color = gold)
                                    Button(onClick = { count++ }) { Text("تسبيح") }
                                    TextButton(onClick = { count = 0 }) { Text("إعادة") }
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                Text("مواقيت الصلاة • تونس", color = ink, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("المدينة") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true)
                Button(onClick = {
                    scope.launch {
                        loading = true
                        error = ""
                        runCatching {
                            val u = "https://api.aladhan.com/v1/timingsByCity?city=" + Uri.encode(city.trim()) +
                                "&country=Tunisia&method=3"
                            val t = novaMuslimJson(u).getJSONObject("data").getJSONObject("timings")
                            listOf(NovaPrayer("الفجر", t.optString("Fajr")), NovaPrayer("الظهر", t.optString("Dhuhr")),
                                NovaPrayer("العصر", t.optString("Asr")), NovaPrayer("المغرب", t.optString("Maghrib")),
                                NovaPrayer("العشاء", t.optString("Isha")))
                        }.onSuccess { prayers = it }.onFailure { error = "تعذر جلب المواقيت؛ تحقق من اسم المدينة." }
                        loading = false
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("تحديث المواقيت") }
                if (loading) CircularProgressIndicator(color = gold)
                prayers.forEach { p ->
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White, contentColor = ink)) {
                        Row(Modifier.fillMaxWidth().padding(14.dp)) {
                            Text(p.name, Modifier.weight(1f))
                            Text(p.time, color = gold, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Text("قد تختلف المواقيت دقائق قليلة حسب طريقة الحساب وتقويم المسجد المحلي.",
                    color = muted, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.weight(1f))
            }
        }
        if (error.isNotBlank()) Text(error, color = Color(0xFFB3261E), fontSize = 12.sp)
        Text("NOVA Muslim مجاني بالكامل • يحتاج الإنترنت لتحميل القرآن والمواقيت",
            Modifier.fillMaxWidth(), color = muted, textAlign = TextAlign.Center, fontSize = 10.sp)
    }
}

@Composable
private fun SocialScreen() {
    data class Post(val id: String, val author: String, val text: String, val likes: Int, val liked: Boolean, val mine: Boolean)
    data class Group(val id: String, val name: String, val description: String, val joined: Boolean)
    data class Person(val uid: String, val name: String, val bio: String, val following: Boolean)
    data class Story(val id: String, val author: String, val text: String)
    data class Notice(val actor: String, val text: String)

    val posts = remember { mutableStateListOf<Post>() }
    val groups = remember { mutableStateListOf<Group>() }
    val people = remember { mutableStateListOf<Person>() }
    val stories = remember { mutableStateListOf<Story>() }
    val notices = remember { mutableStateListOf<Notice>() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var draft by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var posting by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var selectedFeed by remember { mutableStateOf("For You") }
    var selectedPost by remember { mutableStateOf<Post?>(null) }
    var comments by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var commentDraft by remember { mutableStateOf("") }
    var commentLoading by remember { mutableStateOf(false) }
    var commentSending by remember { mutableStateOf(false) }

    var profileName by remember { mutableStateOf("") }
    var profileBio by remember { mutableStateOf("") }
    var profileSaving by remember { mutableStateOf(false) }
    var showProfile by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var showNotifications by remember { mutableStateOf(false) }
    var showStoryComposer by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var storyDraft by remember { mutableStateOf("") }
    var storySending by remember { mutableStateOf(false) }
    var activeCallId by remember { mutableStateOf<String?>(null) }
    var activeCallPeerName by remember { mutableStateOf("") }
    var activeCallType by remember { mutableStateOf("audio") }
    var activeCallIsCaller by remember { mutableStateOf(false) }
    var activeCallController by remember { mutableStateOf<NovaWebRtcCallController?>(null) }
    var callStatus by remember { mutableStateOf("Preparing call…") }
    var remoteVideoTrack by remember { mutableStateOf<org.webrtc.VideoTrack?>(null) }
    var incomingCall by remember { mutableStateOf<JSONObject?>(null) }
    var pendingCallUid by remember { mutableStateOf("") }
    var pendingCallName by remember { mutableStateOf("") }
    var pendingCallType by remember { mutableStateOf("audio") }
    var pendingIncomingCall by remember { mutableStateOf<JSONObject?>(null) }
    var callMuted by remember { mutableStateOf(false) }
    var callCameraEnabled by remember { mutableStateOf(true) }

    val callPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        val audioGranted = grants[android.Manifest.permission.RECORD_AUDIO] == true
        val cameraGranted = pendingCallType != "video" || grants[android.Manifest.permission.CAMERA] == true
        if (!audioGranted || !cameraGranted) {
            message = "Microphone${if (pendingCallType == "video") " and camera" else ""} permission is needed for this call."
            pendingIncomingCall = null
        } else {
            scope.launch {
                runCatching {
                    val incoming = pendingIncomingCall
                    if (incoming != null) {
                        activeCallId = incoming.optString("id")
                        activeCallPeerName = incoming.optString("callerName", "NOVA member")
                        activeCallType = incoming.optString("callType", "audio")
                        activeCallIsCaller = false
                        incomingCall = null
                        pendingIncomingCall = null
                    } else {
                        val result = novaBackendRequest("/api/social/calls", "POST",
                            JSONObject().put("calleeUid", pendingCallUid).put("callType", pendingCallType))
                        val call = result.optJSONObject("call") ?: error("Call could not be created.")
                        activeCallId = call.optString("id")
                        activeCallPeerName = pendingCallName
                        activeCallType = pendingCallType
                        activeCallIsCaller = true
                    }
                }.onFailure { message = it.message ?: "Could not start this call." }
            }
        }
    }

    fun requestCallPermissions(uid: String, name: String, type: String, incoming: JSONObject? = null) {
        pendingCallUid = uid
        pendingCallName = name
        pendingCallType = type
        pendingIncomingCall = incoming
        val permissions = if (type == "video")
            arrayOf(android.Manifest.permission.RECORD_AUDIO, android.Manifest.permission.CAMERA)
        else arrayOf(android.Manifest.permission.RECORD_AUDIO)
        callPermissionLauncher.launch(permissions)
    }

    LaunchedEffect(Unit) {
        while (true) {
            if (activeCallId == null && incomingCall == null) {
                runCatching { novaBackendRequest("/api/social/calls/incoming") }.onSuccess { result ->
                    val calls = result.optJSONArray("calls")
                    if (calls != null && calls.length() > 0) incomingCall = calls.optJSONObject(0)
                }
            }
            delay(3500)
        }
    }

    LaunchedEffect(activeCallId) {
        val id = activeCallId ?: return@LaunchedEffect
        val controller = NovaWebRtcCallController(context, id, activeCallType == "video",
            onState = { callStatus = it }, onRemoteVideo = { remoteVideoTrack = it })
        activeCallController = controller
        callStatus = if (activeCallIsCaller) "Calling $activeCallPeerName…" else "Joining $activeCallPeerName…"
        try {
            if (activeCallIsCaller) controller.startOffer() else controller.acceptIncoming()
            while (controller.pollSignals()) delay(900)
        } catch (error: Exception) {
            callStatus = error.message ?: "Call connection failed."
        }
    }

    DisposableEffect(activeCallId) {
        onDispose {
            activeCallController?.release()
            activeCallController = null
            remoteVideoTrack = null
        }
    }


    suspend fun refreshPosts() {
        val path = if (selectedFeed == "Following") "/api/social/posts?feed=following" else "/api/social/posts"
        val json = novaBackendRequest(path)
        val array = json.optJSONArray("posts") ?: JSONArray()
        val loaded = buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                add(Post(item.optString("id"), item.optString("author", "NOVA member"),
                    item.optString("text"), item.optInt("likes"), item.optBoolean("liked"), item.optBoolean("mine")))
            }
        }
        posts.clear()
        posts.addAll(loaded)
    }

    suspend fun refreshGroups() {
        val isCommunity = selectedFeed == "Communities"
        val json = novaBackendRequest(if (isCommunity) "/api/social/communities" else "/api/social/spaces")
        val array = json.optJSONArray(if (isCommunity) "communities" else "spaces") ?: JSONArray()
        val loaded = buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                add(Group(item.optString("id"), item.optString("name"),
                    item.optString("description"), item.optBoolean("joined")))
            }
        }
        groups.clear()
        groups.addAll(loaded)
    }

    LaunchedEffect(selectedFeed) {
        loading = true
        message = ""
        runCatching {
            if (selectedFeed == "Communities" || selectedFeed == "Spaces") refreshGroups() else refreshPosts()
        }.onFailure { message = it.message ?: "NOVA Social could not load this section." }
        loading = false
    }

    LaunchedEffect(Unit) {
        runCatching { novaBackendRequest("/api/social/profile") }.onSuccess { json ->
            val profile = json.optJSONObject("profile") ?: JSONObject()
            profileName = profile.optString("displayName")
            profileBio = profile.optString("bio")
        }
        runCatching { novaBackendRequest("/api/social/stories") }.onSuccess { json ->
            val array = json.optJSONArray("stories") ?: JSONArray()
            stories.clear()
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                stories.add(Story(item.optString("id"), item.optString("author"), item.optString("text")))
            }
        }
    }

    LaunchedEffect(selectedPost?.id) {
        val post = selectedPost ?: return@LaunchedEffect
        commentLoading = true
        runCatching { novaBackendRequest("/api/social/posts/" + post.id + "/comments") }
            .onSuccess { json ->
                val array = json.optJSONArray("comments") ?: JSONArray()
                comments = buildList {
                    for (i in 0 until array.length()) {
                        val item = array.optJSONObject(i) ?: continue
                        add(item.optString("author", "NOVA member") to item.optString("text"))
                    }
                }
            }.onFailure { message = it.message ?: "Could not load comments." }
        commentLoading = false
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("NOVA Social", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = { showSearch = true }) {
                Icon(Icons.Outlined.Search, contentDescription = "Search people", tint = Color.White)
            }
            IconButton(onClick = {
                scope.launch {
                    runCatching { novaBackendRequest("/api/social/notifications") }.onSuccess { json ->
                        val array = json.optJSONArray("notifications") ?: JSONArray()
                        notices.clear()
                        for (i in 0 until array.length()) {
                            val item = array.optJSONObject(i) ?: continue
                            notices.add(Notice(item.optString("actorName"), item.optString("text")))
                        }
                        showNotifications = true
                        runCatching { novaBackendRequest("/api/social/notifications/read", "POST", JSONObject()) }
                    }.onFailure { message = it.message ?: "Could not load notifications." }
                }
            }) { Icon(Icons.Outlined.Notifications, contentDescription = "Notifications", tint = Color.White) }
            IconButton(onClick = { showProfile = true }) {
                Icon(Icons.Outlined.PersonOutline, contentDescription = "My profile", tint = Color.White)
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("For You", "Following", "Communities", "Spaces").forEach { tab ->
                Column(horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable { selectedFeed = tab }) {
                    Text(tab, color = if (selectedFeed == tab) Color.White else Color(0xFF9FA6C1), fontSize = 12.sp)
                    Spacer(Modifier.height(7.dp))
                    Box(Modifier.width(65.dp).height(3.dp).background(
                        if (selectedFeed == tab) Color(0xFFB46CFF) else Color.Transparent, RoundedCornerShape(3.dp)))
                }
            }
        }

        if (selectedFeed == "For You" || selectedFeed == "Following") {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF202A48))) {
                Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = Color(0xFFBDA0FF))
                        Spacer(Modifier.width(9.dp))
                        Text("NOVA Stories · 24 hours", color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        TextButton(onClick = { showStoryComposer = true }) { Text("Add story") }
                    }
                    if (stories.isEmpty()) Text("Share a short update that disappears after 24 hours.",
                        color = Color(0xFFB8C7E8), fontSize = 11.sp)
                    else stories.take(8).forEach { story ->
                        Row(Modifier.fillMaxWidth().background(Color(0x332F3A60), RoundedCornerShape(12.dp)).padding(9.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(story.author, color = Color(0xFFBDA0FF), fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(92.dp), maxLines = 1)
                            Text(story.text, color = Color.White, fontSize = 12.sp, maxLines = 2)
                        }
                    }
                }
            }

            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF20243D))) {
                Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = draft, onValueChange = { if (it.length <= 1200) draft = it },
                        modifier = Modifier.fillMaxWidth(), placeholder = { Text("Share an idea with the NOVA community…") },
                        minLines = 2, maxLines = 4, shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
                            focusedTextColor = Color(0xFF111827), unfocusedTextColor = Color(0xFF111827),
                            focusedBorderColor = Color(0xFFB46CFF), unfocusedBorderColor = Color(0xFFD1D5DB),
                            focusedPlaceholderColor = Color(0xFF6B7280), unfocusedPlaceholderColor = Color(0xFF6B7280)
                        ))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Button(enabled = draft.isNotBlank() && !posting, onClick = {
                            val content = draft.trim()
                            scope.launch {
                                posting = true
                                runCatching { novaBackendRequest("/api/social/posts", "POST", JSONObject().put("text", content)) }
                                    .onSuccess { draft = ""; runCatching { refreshPosts() }.onFailure { message = it.message ?: "Post published; refresh failed." } }
                                    .onFailure { message = it.message ?: "Could not publish your post." }
                                posting = false
                            }
                        }) { Text(if (posting) "Publishing…" else "Publish") }
                    }
                }
            }
        }

        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Color(0xFFB46CFF))
        if (message.isNotBlank()) {
            Text(message, color = Color(0xFFFFC4D0), fontSize = 12.sp)
            TextButton(onClick = {
                scope.launch {
                    loading = true
                    runCatching {
                        if (selectedFeed == "Communities" || selectedFeed == "Spaces") refreshGroups() else refreshPosts()
                    }.onFailure { message = it.message ?: "Refresh failed." }
                    loading = false
                }
            }) { Text("Try again") }
        }

        if (selectedFeed == "Communities" || selectedFeed == "Spaces") {
            if (!loading && groups.isEmpty() && message.isBlank()) Text("No groups are available yet.", color = Color(0xFFB8C7E8))
            groups.forEach { group ->
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF20243D))) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (selectedFeed == "Communities") Icons.Outlined.Groups else Icons.Outlined.Forum,
                                contentDescription = null, tint = Color(0xFF8FE8FF))
                            Spacer(Modifier.width(10.dp))
                            Text(group.name, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text(if (group.joined) "JOINED" else "OPEN", color = Color(0xFFBDA0FF), fontSize = 10.sp)
                        }
                        Text(group.description, color = Color(0xFFB8C7E8), fontSize = 13.sp)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            OutlinedButton(onClick = {
                                scope.launch {
                                    val route = if (selectedFeed == "Communities") "communities" else "spaces"
                                    runCatching {
                                        val response = novaBackendRequest("/api/social/" + route + "/" + group.id + "/join", "POST", JSONObject())
                                        val index = groups.indexOfFirst { it.id == group.id }
                                        if (index >= 0) groups[index] = group.copy(joined = response.optBoolean("joined"))
                                    }.onFailure { message = it.message ?: "Could not update membership." }
                                }
                            }) { Text(if (group.joined) "Leave" else "Join") }
                        }
                    }
                }
            }
        } else {
            if (!loading && posts.isEmpty() && message.isBlank())
                Text(if (selectedFeed == "Following") "Follow people to see their posts here." else "Be the first to share something positive.",
                    color = Color(0xFFB8C7E8))
            posts.forEach { post ->
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF20243D))) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(38.dp).background(
                                Brush.linearGradient(listOf(Color(0xFF7CE6FF), Color(0xFFBA78FF))),
                                androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
                                Text(post.author.take(1).uppercase(), color = Color(0xFF10162A), fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(9.dp))
                            Column(Modifier.weight(1f)) {
                                Text(post.author, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("NOVA community", color = Color(0xFF9FA9C7), fontSize = 10.sp)
                            }
                            if (post.mine) Text("YOU", color = Color(0xFFBDA0FF), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(post.text, color = Color(0xFFF3F2FC), fontSize = 14.sp, lineHeight = 21.sp)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Public, contentDescription = null, tint = Color(0xFF82E8FF), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Shared with the NOVA community", color = Color(0xFF9FA9C7), fontSize = 11.sp)
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = {
                                scope.launch {
                                    runCatching { novaBackendRequest("/api/social/posts/" + post.id + "/like", "POST", JSONObject()) }
                                        .onSuccess { response ->
                                            val index = posts.indexOfFirst { it.id == post.id }
                                            if (index >= 0) {
                                                val likedNow = response.optBoolean("liked")
                                                posts[index] = post.copy(liked = likedNow,
                                                    likes = (post.likes + if (likedNow) 1 else -1).coerceAtLeast(0))
                                            }
                                        }.onFailure { message = it.message ?: "Could not update like." }
                                }
                            }) {
                                Icon(if (post.liked) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder, null,
                                    tint = if (post.liked) Color(0xFFFF8CA8) else Color(0xFFBEC6DD))
                                Text(" " + post.likes, color = Color(0xFFBEC6DD))
                            }
                            TextButton(onClick = { selectedPost = post; comments = emptyList(); commentDraft = "" }) {
                                Icon(Icons.Outlined.ChatBubbleOutline, null, tint = Color(0xFFBEC6DD))
                                Text(" Comment", color = Color(0xFFBEC6DD), fontSize = 11.sp)
                            }
                            TextButton(onClick = {
                                val share = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(android.content.Intent.EXTRA_TEXT, "NOVA Social • " + post.author + "\n" + post.text)
                                }
                                runCatching { context.startActivity(android.content.Intent.createChooser(share, "Share NOVA post")) }
                                    .onFailure { message = "Sharing is unavailable on this device." }
                            }) {
                                Icon(Icons.Outlined.Share, null, tint = Color(0xFFBEC6DD))
                                Text(" Share", color = Color(0xFFBEC6DD), fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }

        selectedPost?.let { post ->
            AlertDialog(
                onDismissRequest = { selectedPost = null },
                title = { Text("Comments", color = Color.White) },
                text = {
                    Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (commentLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
                        if (comments.isEmpty() && !commentLoading) Text("No comments yet. Start the conversation.", color = Color(0xFFB8C7E8))
                        comments.forEach { (author, body) ->
                            Column {
                                Text(author, color = Color(0xFFBDA0FF), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                Text(body, color = Color.White, fontSize = 14.sp)
                            }
                        }
                        OutlinedTextField(value = commentDraft, onValueChange = { if (it.length <= 600) commentDraft = it },
                            modifier = Modifier.fillMaxWidth(), label = { Text("Write a comment") }, maxLines = 3)
                    }
                },
                confirmButton = {
                    TextButton(enabled = commentDraft.isNotBlank() && !commentSending, onClick = {
                        val body = commentDraft.trim()
                        scope.launch {
                            commentSending = true
                            runCatching { novaBackendRequest("/api/social/posts/" + post.id + "/comments", "POST", JSONObject().put("text", body)) }
                                .onSuccess { response ->
                                    comments = comments + (response.optString("author", "You") to response.optString("text", body))
                                    commentDraft = ""
                                }.onFailure { message = it.message ?: "Could not send comment." }
                            commentSending = false
                        }
                    }) { Text(if (commentSending) "Sending…" else "Comment") }
                },
                dismissButton = { TextButton(onClick = { selectedPost = null }) { Text("Close") } },
                containerColor = Color(0xFF20243D), titleContentColor = Color.White, textContentColor = Color.White
            )
        }
    }

    if (showProfile) AlertDialog(
        onDismissRequest = { showProfile = false },
        title = { Text("My NOVA profile", color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = profileName, onValueChange = { if (it.length <= 48) profileName = it },
                    modifier = Modifier.fillMaxWidth(), label = { Text("Display name") }, singleLine = true)
                OutlinedTextField(value = profileBio, onValueChange = { if (it.length <= 160) profileBio = it },
                    modifier = Modifier.fillMaxWidth(), label = { Text("Bio · 160 characters") }, maxLines = 3)
            }
        },
        confirmButton = {
            TextButton(enabled = profileName.isNotBlank() && !profileSaving, onClick = {
                scope.launch {
                    profileSaving = true
                    runCatching { novaBackendRequest("/api/social/profile", "PATCH",
                        JSONObject().put("displayName", profileName.trim()).put("bio", profileBio.trim())) }
                        .onSuccess { message = "Profile updated."; showProfile = false }
                        .onFailure { message = it.message ?: "Could not save profile." }
                    profileSaving = false
                }
            }) { Text(if (profileSaving) "Saving…" else "Save") }
        },
        dismissButton = { TextButton(onClick = { showProfile = false }) { Text("Cancel") } },
        containerColor = Color(0xFF20243D), titleContentColor = Color.White, textContentColor = Color.White
    )

    if (showSearch) AlertDialog(
        onDismissRequest = { showSearch = false },
        title = { Text("Find NOVA people", color = Color.White) },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = searchQuery, onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(), label = { Text("Name (at least 2 letters)") }, singleLine = true)
                Button(enabled = searchQuery.trim().length >= 2, onClick = {
                    scope.launch {
                        runCatching { novaBackendRequest("/api/social/users?q=" + Uri.encode(searchQuery.trim())) }
                            .onSuccess { json ->
                                val array = json.optJSONArray("users") ?: JSONArray()
                                people.clear()
                                for (i in 0 until array.length()) {
                                    val item = array.optJSONObject(i) ?: continue
                                    people.add(Person(item.optString("uid"), item.optString("displayName"),
                                        item.optString("bio"), item.optBoolean("following")))
                                }
                            }.onFailure { message = it.message ?: "Search failed." }
                    }
                }) { Text("Search") }
                people.forEach { person ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(person.name, color = Color.White, fontWeight = FontWeight.Bold)
                            if (person.bio.isNotBlank()) Text(person.bio, color = Color(0xFFB8C7E8), fontSize = 11.sp)
                        }
                        TextButton(onClick = {
                            scope.launch {
                                runCatching { novaBackendRequest("/api/social/users/" + person.uid + "/follow", "POST", JSONObject()) }
                                    .onSuccess { response ->
                                        val index = people.indexOfFirst { it.uid == person.uid }
                                        if (index >= 0) people[index] = person.copy(following = response.optBoolean("following"))
                                    }.onFailure { message = it.message ?: "Could not update follow status." }
                            }
                        }) { Text(if (person.following) "Following" else "Follow") }
                        IconButton(onClick = { requestCallPermissions(person.uid, person.name, "audio") }) {
                            Icon(Icons.Outlined.Call, contentDescription = "Voice call", tint = Color(0xFF8FE8FF))
                        }
                        IconButton(onClick = { requestCallPermissions(person.uid, person.name, "video") }) {
                            Icon(Icons.Outlined.Videocam, contentDescription = "Video call", tint = Color(0xFFBDA0FF))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { showSearch = false }) { Text("Done") } },
        containerColor = Color(0xFF20243D), titleContentColor = Color.White, textContentColor = Color.White
    )

    if (showNotifications) AlertDialog(
        onDismissRequest = { showNotifications = false },
        title = { Text("Notifications", color = Color.White) },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (notices.isEmpty()) Text("No notifications yet.", color = Color(0xFFB8C7E8))
                notices.forEach { notice ->
                    Column(Modifier.fillMaxWidth().background(Color(0x332F3A60), RoundedCornerShape(12.dp)).padding(10.dp)) {
                        Text(notice.actor, color = Color(0xFFBDA0FF), fontWeight = FontWeight.Bold)
                        Text(notice.text, color = Color.White, fontSize = 13.sp)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { showNotifications = false }) { Text("Close") } },
        containerColor = Color(0xFF20243D), titleContentColor = Color.White, textContentColor = Color.White
    )


    if (incomingCall != null && activeCallId == null) {
        val incoming = incomingCall!!
        AlertDialog(
            onDismissRequest = { incomingCall = null },
            title = { Text("Incoming NOVA call", color = Color.White) },
            text = { Text("${incoming.optString("callerName", "NOVA member")} is calling you (${incoming.optString("callType", "audio")}).", color = Color.White) },
            confirmButton = {
                TextButton(onClick = {
                    requestCallPermissions(incoming.optString("callerUid"),
                        incoming.optString("callerName", "NOVA member"),
                        incoming.optString("callType", "audio"), incoming)
                }) { Text("Accept") }
            },
            dismissButton = {
                TextButton(onClick = {
                    scope.launch {
                        runCatching { novaBackendRequest("/api/social/calls/${incoming.optString("id")}/reject", "POST", JSONObject()) }
                        incomingCall = null
                    }
                }) { Text("Decline") }
            },
            containerColor = Color(0xFF20243D), titleContentColor = Color.White, textContentColor = Color.White
        )
    }

    if (activeCallId != null) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(if (activeCallType == "video") "NOVA video call" else "NOVA voice call", color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(activeCallPeerName, color = Color(0xFFBDA0FF), fontWeight = FontWeight.Bold)
                    if (remoteVideoTrack != null) NovaRemoteVideoView(remoteVideoTrack!!, Modifier.fillMaxWidth().height(210.dp))
                    else if (activeCallType == "video") {
                        Box(Modifier.fillMaxWidth().height(150.dp).background(Color(0xFF111827), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Videocam, contentDescription = null, tint = Color(0xFFBDA0FF), modifier = Modifier.size(42.dp))
                        }
                    }
                    Text(callStatus, color = Color.White, fontSize = 13.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            callMuted = !callMuted
                            activeCallController?.setMuted(callMuted)
                        }, modifier = Modifier.weight(1f)) { Text(if (callMuted) "Unmute" else "Mute") }
                        if (activeCallType == "video") OutlinedButton(onClick = {
                            callCameraEnabled = !callCameraEnabled
                            activeCallController?.setCameraEnabled(callCameraEnabled)
                        }, modifier = Modifier.weight(1f)) { Text(if (callCameraEnabled) "Camera off" else "Camera on") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        val id = activeCallId
                        runCatching { if (id != null) novaBackendRequest("/api/social/calls/$id/end", "POST", JSONObject()) }
                        activeCallController?.release()
                        activeCallController = null
                        activeCallId = null
                        remoteVideoTrack = null
                        callMuted = false
                        callCameraEnabled = true
                    }
                }) { Text("End call", color = Color(0xFFFF8A9A)) }
            },
            containerColor = Color(0xFF20243D), titleContentColor = Color.White, textContentColor = Color.White
        )
    }

    if (showStoryComposer) AlertDialog(
        onDismissRequest = { showStoryComposer = false },
        title = { Text("Share a 24-hour story", color = Color.White) },
        text = {
            OutlinedTextField(value = storyDraft, onValueChange = { if (it.length <= 240) storyDraft = it },
                modifier = Modifier.fillMaxWidth(), label = { Text("Your update · 240 characters") }, maxLines = 4)
        },
        confirmButton = {
            TextButton(enabled = storyDraft.isNotBlank() && !storySending, onClick = {
                scope.launch {
                    storySending = true
                    runCatching { novaBackendRequest("/api/social/stories", "POST", JSONObject().put("text", storyDraft.trim())) }
                        .onSuccess {
                            storyDraft = ""
                            runCatching { novaBackendRequest("/api/social/stories") }.onSuccess { json ->
                                val array = json.optJSONArray("stories") ?: JSONArray()
                                stories.clear()
                                for (i in 0 until array.length()) {
                                    val item = array.optJSONObject(i) ?: continue
                                    stories.add(Story(item.optString("id"), item.optString("author"), item.optString("text")))
                                }
                            }
                            showStoryComposer = false
                        }.onFailure { message = it.message ?: "Could not publish story." }
                    storySending = false
                }
            }) { Text(if (storySending) "Publishing…" else "Publish") }
        },
        dismissButton = { TextButton(onClick = { showStoryComposer = false }) { Text("Cancel") } },
        containerColor = Color(0xFF20243D), titleContentColor = Color.White, textContentColor = Color.White
    )
}

@Composable
private fun StoreScreen() {
    data class Product(val id: String, val name: String, val category: String, val description: String, val price: Int)
    val products = remember { mutableStateListOf<Product>() }
    val cart = remember { mutableStateListOf<String>() }
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("All") }
    var loading by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf("Loading NOVA Store…") }

    LaunchedEffect(Unit) {
        runCatching { novaBackendRequest("/api/store/products", authenticated = false) }
            .onSuccess { json ->
                val array = json.optJSONArray("products") ?: JSONArray()
                products.clear()
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    products.add(Product(
                        item.optString("id"), item.optString("name"),
                        item.optString("category"), item.optString("description"),
                        item.optInt("price")
                    ))
                }
                message = if (products.isEmpty()) "No products are available yet." else ""
            }
            .onFailure { message = it.message ?: "Store is temporarily unavailable." }
        loading = false
    }

    val categories = listOf("All") + products.map { it.category }.distinct()
    val visibleProducts = products.filter {
        (category == "All" || it.category == category) &&
            (query.isBlank() || it.name.contains(query, true) || it.description.contains(query, true))
    }
    PageHeading("NOVA Store", "Discover digital resources and creator collections.")
    OutlinedTextField(
        value = query, onValueChange = { query = it },
        modifier = Modifier.fillMaxWidth(), label = { Text("Search the store") },
        singleLine = true
    )
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        categories.forEach { item ->
            FilterChip(selected = category == item, onClick = { category = item }, label = { Text(item) })
        }
    }
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF263A68))
    ) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Your collection", color = Color.White, fontWeight = FontWeight.Bold)
                Text("${cart.size} item(s) selected", color = Color(0xFFB8C7E8))
            }
            TextButton(onClick = { cart.clear() }, enabled = cart.isNotEmpty()) { Text("Clear") }
        }
    }
    if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (message.isNotBlank()) Text(message, color = Color(0xFFB8C7E8))
    visibleProducts.forEach { product ->
        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xCC17233F))
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Inventory2, null, tint = Color(0xFF8FE8FF), modifier = Modifier.size(30.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(product.name, color = Color.White, fontWeight = FontWeight.Bold)
                        Text(product.category, color = Color(0xFF8FE8FF), style = MaterialTheme.typography.labelSmall)
                    }
                    Text("FREE", color = Color(0xFF8FE8FF), fontWeight = FontWeight.Bold)
                }
                Text(product.description, color = Color(0xFFB8C7E8))
                OutlinedButton(
                    onClick = {
                        if (cart.contains(product.id)) cart.remove(product.id) else cart.add(product.id)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        if (cart.contains(product.id)) Icons.Outlined.CheckCircle else Icons.Outlined.AddShoppingCart,
                        null
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (cart.contains(product.id)) "Added to collection" else "Add to collection")
                }
            }
        }
    }
    Text(
        "These are free digital items. No payment or real-money checkout is enabled.",
        color = Color(0xFFB8C7E8),
        style = MaterialTheme.typography.bodySmall
    )
}

@Composable
private fun WalletScreen() {
    var demoBalance by remember { mutableIntStateOf(1250) }
    val activity = remember { mutableStateListOf("Welcome practice credits  +500", "Learning reward  +750") }
    PageHeading("NOVA Wallet", "A redesigned practice wallet for learning and app credits.")
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            Brush.linearGradient(listOf(Color(0xFF65E6FF), Color(0xFF9A72FF), Color(0xFFE18CFF)))
        )
    ) {
        Box(
            Modifier.fillMaxWidth().background(
                Brush.linearGradient(listOf(Color(0xFF173B62), Color(0xFF30245D), Color(0xFF48245B)))
            ).padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("NOVA BALANCE", color = Color(0xFFBDEAFF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("Practice wallet", color = Color.White, fontSize = 14.sp)
                    }
                    Icon(Icons.Outlined.AccountBalanceWallet, null, tint = Color(0xFF8FEAFF), modifier = Modifier.size(30.dp))
                }
                Text("$demoBalance", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.ExtraBold)
                Text("NOVA demo credits • No cash value", color = Color(0xFFD3D8F4), fontSize = 12.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            demoBalance += 100
                            activity.add(0, "Practice reward  +100")
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8A79FF))
                    ) {
                        Icon(Icons.Outlined.Add, null)
                        Spacer(Modifier.width(5.dp))
                        Text("Add practice")
                    }
                    OutlinedButton(
                        onClick = {
                            demoBalance = 1250
                            activity.clear()
                            activity.addAll(listOf("Welcome practice credits  +500", "Learning reward  +750"))
                        },
                        modifier = Modifier.weight(1f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFB9C8F5))
                    ) { Text("Reset demo", color = Color.White) }
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        InfoCard("Safe practice", "Explore wallet screens without connecting a bank or payment card.")
    }
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xCC17233F))
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Recent activity", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            activity.forEach { entry ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(34.dp).background(Color(0xFF263B61), androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.SwapHoriz, null, tint = Color(0xFF8FE8FF))
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(entry, color = Color(0xFFE4E8FA), fontSize = 13.sp)
                }
            }
        }
    }
    Text(
        "This wallet is a simulation only. It does not store money, connect to cards or banks, or make real transfers.",
        color = Color(0xFFFFD59A),
        style = MaterialTheme.typography.bodySmall
    )
}

@Composable
private fun NovaShareScreen(deviceName: String) {
    val context = LocalContext.current
    val client = remember { Nearby.getConnectionsClient(context) }
    val serviceId = "com.nova.ai.share"
    var status by remember { mutableStateOf("Ready — open NOVA Share on both devices.") }
    var active by remember { mutableStateOf(false) }
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var selectedName by remember { mutableStateOf("") }
    var pendingId by remember { mutableStateOf<String?>(null) }
    var connectedId by remember { mutableStateOf<String?>(null) }
    val endpoints = remember { mutableStateMapOf<String, String>() }
    val pulse = rememberInfiniteTransition(label = "novaSharePulse")
    val ring by pulse.animateFloat(0.8f, 1.08f,
        infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "shareRing")
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        selectedUri = uri
        selectedName = uri?.lastPathSegment ?: ""
        if (uri != null) status = "File selected. Connect to a nearby NOVA device."
    }
    val permissionList = buildList {
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            add(android.Manifest.permission.BLUETOOTH_SCAN)
            add(android.Manifest.permission.BLUETOOTH_CONNECT)
            add(android.Manifest.permission.BLUETOOTH_ADVERTISE)
        }
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            add(android.Manifest.permission.NEARBY_WIFI_DEVICES)
        } else {
            add(android.Manifest.permission.ACCESS_COARSE_LOCATION)
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                add(android.Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }
    }.toTypedArray()
    val hasNearbyPermissions = permissionList.all {
        context.checkSelfPermission(it) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        status = if (result.values.all { it }) "Permissions granted. Tap Start nearby." else "Nearby permissions are required."
    }
    val incomingPayloads = remember { mutableMapOf<String, Payload>() }
    val payloadCallback = remember {
        object : PayloadCallback() {
            override fun onPayloadReceived(endpointId: String, payload: Payload) {
                incomingPayloads[endpointId] = payload
                status = if (payload.type == Payload.Type.FILE) "A file is arriving from ${endpoints[endpointId] ?: "a NOVA device"}."
                    else "A message was received."
            }
            override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {
                if (update.status == PayloadTransferUpdate.Status.SUCCESS) {
                    val filePayload = incomingPayloads.remove(endpointId)?.asFile()
                    if (filePayload != null) {
                        runCatching {
                            val sourceUri = filePayload.asUri()
                                ?: throw IllegalStateException("Received file URI is unavailable.")
                            val safeName = (sourceUri.lastPathSegment ?: "")
                                .substringAfterLast('/')
                                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                                .takeIf { it.isNotBlank() && it != "." && it != ".." }
                                ?: "nova_received_${System.currentTimeMillis()}"
                            val folder = context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
                            val destination = File(folder, safeName)
                            val inputStream = context.contentResolver.openInputStream(sourceUri)
                                ?: throw IllegalStateException("Could not open the received file.")
                            inputStream.use { input ->
                                FileOutputStream(destination).use { output -> input.copyTo(output) }
                            }
                            status = "File received: ${destination.name}"
                        }.onFailure { status = "Transfer finished, but saving the file failed: ${it.localizedMessage}" }
                    } else status = "Transfer completed."
                }
                if (update.status == PayloadTransferUpdate.Status.FAILURE) {
                    incomingPayloads.remove(endpointId)
                    status = "Transfer failed."
                }
            }
        }
    }
    val lifecycle = remember {
        object : ConnectionLifecycleCallback() {
            override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
                endpoints[endpointId] = info.endpointName
                pendingId = endpointId
                status = "${info.endpointName} requests to connect. Approve or decline below."
            }
            override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
                if (result.status.isSuccess) {
                    connectedId = endpointId
                    pendingId = null
                    status = "Connected to ${endpoints[endpointId] ?: "NOVA device"}."
                } else status = "Connection was not established."
            }
            override fun onDisconnected(endpointId: String) {
                if (connectedId == endpointId) connectedId = null
                status = "Device disconnected."
            }
        }
    }
    val discovery = remember {
        object : EndpointDiscoveryCallback() {
            override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
                endpoints[endpointId] = info.endpointName
                status = "Found nearby NOVA device: ${info.endpointName}. Tap Connect to pair."
            }
            override fun onEndpointLost(endpointId: String) { endpoints.remove(endpointId) }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { client.stopAdvertising() }
            runCatching { client.stopDiscovery() }
            runCatching { client.stopAllEndpoints() }
        }
    }
    PageHeading("NOVA Share", "An in-app sharing system between NOVA devices — not the Android share menu.")
    Box(Modifier.fillMaxWidth().height(190.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(180.dp)) {
            drawCircle(Color(0xFF70E6FF).copy(alpha = 0.12f), radius = size.minDimension * 0.48f * ring)
            drawCircle(Color(0xFF70E6FF).copy(alpha = 0.7f), radius = size.minDimension * 0.36f * ring, style = Stroke(2.dp.toPx()))
            drawCircle(Color(0xFF9A7BFF).copy(alpha = 0.8f), radius = size.minDimension * 0.22f, style = Stroke(2.dp.toPx()))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Outlined.Share, null, tint = Color(0xFF8FE8FF), modifier = Modifier.size(42.dp))
            Text("NOVA", color = Color.White, fontWeight = FontWeight.Bold)
            Text(if (active) "DISCOVERING" else "READY", color = Color(0xFF8FE8FF))
        }
    }
    Text(status, color = Color.White)
    if (pendingId != null) {
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF263A68))) {
            Column(Modifier.padding(12.dp)) {
                Text("${endpoints[pendingId] ?: "NOVA device"} wants to connect.", color = Color.White)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { pendingId?.let { client.acceptConnection(it, payloadCallback) } }) { Text("Approve") }
                    OutlinedButton(onClick = { pendingId?.let { client.rejectConnection(it) }; pendingId = null }) { Text("Decline") }
                }
            }
        }
    }
    Text("Nearby NOVA devices", color = Color.White, fontWeight = FontWeight.Bold)
    if (endpoints.isEmpty()) {
        Text(if (active) "Searching for nearby devices…" else "No devices found yet. Tap Start nearby on both NOVA phones.",
            color = Color(0xFFB8C7E8), style = MaterialTheme.typography.bodySmall)
    } else {
        endpoints.toMap().forEach { (id, name) ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF182B4B))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(name, color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text(if (connectedId == id) "Connected" else "Nearby • Ready to connect",
                            color = Color(0xFFB8C7E8), style = MaterialTheme.typography.bodySmall)
                    }
                    if (connectedId == id) {
                        Text("Connected", color = Color(0xFF8FE8FF))
                    } else {
                        Button(onClick = {
                            status = "Requesting connection to $name…"
                            client.requestConnection(deviceName, id, lifecycle)
                                .addOnFailureListener { status = "Could not connect to $name: ${it.localizedMessage}" }
                        }) { Text("Connect") }
                    }
                }
            }
        }
    }
    Button(onClick = { permissionLauncher.launch(permissionList) }, modifier = Modifier.fillMaxWidth()) { Text("Allow nearby access") }
    Button(onClick = {
        if (!hasNearbyPermissions) {
            status = "Grant nearby-device permissions, then tap Start nearby again."
            permissionLauncher.launch(permissionList)
        } else {
            val advertising = AdvertisingOptions.Builder().setStrategy(Strategy.P2P_CLUSTER).build()
            val discoveryOptions = DiscoveryOptions.Builder().setStrategy(Strategy.P2P_CLUSTER).build()
            client.startAdvertising(deviceName, serviceId, lifecycle, advertising)
                .addOnSuccessListener { status = "This device is visible to nearby NOVA devices." }
                .addOnFailureListener { status = "Could not advertise: ${it.localizedMessage}" }
            client.startDiscovery(serviceId, discovery, discoveryOptions)
                .addOnSuccessListener { active = true; status = "Looking for nearby NOVA devices…" }
                .addOnFailureListener { status = "Discovery failed: ${it.localizedMessage}" }
        }
    }, modifier = Modifier.fillMaxWidth()) { Text("Start nearby") }
    OutlinedButton(onClick = { client.stopAdvertising(); client.stopDiscovery(); active = false; status = "Discovery stopped." },
        modifier = Modifier.fillMaxWidth()) { Text("Stop") }
    OutlinedButton(onClick = { picker.launch("*/*") }, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Outlined.AttachFile, null); Spacer(Modifier.width(8.dp)); Text(if (selectedName.isBlank()) "Choose photo, video or file" else selectedName)
    }
    Button(onClick = {
        val id = connectedId
        val uri = selectedUri
        if (id == null || uri == null) status = "Connect to another NOVA app and choose a file first."
        else runCatching {
            val file = File(context.cacheDir, "nova-share-${System.currentTimeMillis()}")
            context.contentResolver.openInputStream(uri)!!.use { input -> FileOutputStream(file).use { output -> input.copyTo(output) } }
            client.sendPayload(id, Payload.fromFile(file))
            status = "Sending file to NOVA…"
        }.onFailure { status = "Unable to send: ${it.localizedMessage}" }
    }, enabled = connectedId != null && selectedUri != null, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Outlined.Send, null); Spacer(Modifier.width(8.dp)); Text("Send inside NOVA")
    }
    Text("Both phones must have NOVA installed and nearby. The receiver must approve the connection. Nearby support depends on Android permissions and Google Play services.",
        color = Color(0xFFB8C7E8), style = MaterialTheme.typography.bodySmall)
}

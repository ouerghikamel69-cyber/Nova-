package com.nova.superapp.ui.navigation

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextOverflow

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import com.nova.superapp.data.network.NovaChatTurn
import kotlinx.coroutines.delay

enum class NovaDestination(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", Icons.Outlined.Dashboard),
    AI("ai", "AI", Icons.Outlined.AutoAwesome),
    TRADING("trading", "Learn", Icons.Outlined.School),
    SOCIAL("social", "Social", Icons.Outlined.Public),
    CHAT("chat", "Chat", Icons.Outlined.ChatBubbleOutline),
    NEWS("news", "News", Icons.Outlined.Newspaper),
    MARKET("market", "Market", Icons.Outlined.Storefront),
    TOOLS("tools", "Tools", Icons.Outlined.Build),
    PROFILE("profile", "Profile", Icons.Outlined.PersonOutline)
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
    val primaryDestinations = listOf(
        NovaDestination.HOME, NovaDestination.AI, NovaDestination.TRADING,
        NovaDestination.CHAT, NovaDestination.TOOLS
    )
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("nova_preferences", Context.MODE_PRIVATE) }
    val toneGenerator = remember { ToneGenerator(AudioManager.STREAM_SYSTEM, 45) }
    DisposableEffect(toneGenerator) { onDispose { toneGenerator.release() } }
    var soundEnabled by remember { mutableStateOf(prefs.getBoolean("sound_enabled", true)) }
    val appLanguage = remember { mutableStateOf(prefs.getString("language", "English") ?: "English") }
    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = {
        NavigationBar(containerColor = Color(0xCC111A31), contentColor = Color.White) {
            primaryDestinations.forEach { destination ->
                NavigationBarItem(
                    selected = selectedTab == destination,
                    onClick = {
                        selectedTab = destination
                        if (soundEnabled) {
                            runCatching { toneGenerator.startTone(ToneGenerator.TONE_PROP_BEEP, 55) }
                        }
                    },
                    icon = { Icon(destination.icon, contentDescription = destination.label) },
                    label = { Text(localizedDestinationLabel(destination, appLanguage.value)) }
                )
            }
        }
    }) { innerPadding ->
        Box(
            Modifier.fillMaxSize().background(
                Brush.linearGradient(listOf(Color(0xFF070B19), Color(0xFF111735), Color(0xFF241447)))
            )
        ) {
        Column(Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 18.dp, vertical = 12.dp)) {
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
                    else -> Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        when (destination) {
                            NovaDestination.HOME -> HomeScreen()
                            NovaDestination.TRADING -> LearningScreen()
                            NovaDestination.TOOLS -> ToolsScreen(
                                soundEnabled = soundEnabled,
                                onSoundChange = {
                                    soundEnabled = it
                                    prefs.edit().putBoolean("sound_enabled", it).apply()
                                },
                                language = appLanguage.value,
                                onLanguageChange = {
                                    appLanguage.value = it
                                    prefs.edit().putString("language", it).apply()
                                }
                            )
                            else -> HomeScreen()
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
        }
        else -> destination.label
    }
}

@Composable
private fun HomeScreen() {
    PageHeading("NOVA", "Your workspace for learning, ideas and communication.")
    InfoCard("AI Assistant", "Ask questions and explore ideas in the AI section.")
    InfoCard("Learning", "Explore market concepts in a practice-only environment.")
    InfoCard("Chat", "Write a message and keep a local conversation on this device.")
    InfoCard("Tools", "A collection of useful tools will appear here.")
}

@Composable
private fun AiScreen(viewModel: NovaAiViewModel = hiltViewModel()) {
    var prompt by remember { mutableStateOf("") }
    val state by viewModel.uiState.collectAsState()
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    PageHeading("NOVA AI", "A conversational assistant that follows the context of your discussion.")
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
        Modifier.fillMaxWidth().weight(1f).heightIn(min = 100.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(state.messages) { message ->
            ChatMessageBubble(message)
        }
        if (state.isLoading) item { InfoCard("NOVA", "Thinking…") }
    }
    Spacer(Modifier.height(10.dp))
    OutlinedTextField(value = prompt, onValueChange = { prompt = it },
        modifier = Modifier.fillMaxWidth(), label = { Text("اكتب رسالتك / Message NOVA") },
        minLines = 2, maxLines = 5, enabled = !state.isLoading,
        textStyle = LocalTextStyle.current.copy(
            fontSize = 16.sp, lineHeight = 24.sp, textDirection = TextDirection.Content
        ))
    Spacer(Modifier.height(8.dp))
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

@Composable
private fun ChatScreen(viewModel: NovaAiViewModel = hiltViewModel()) {
    var draft by remember { mutableStateOf("") }
    val state by viewModel.uiState.collectAsState()
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    PageHeading("NOVA Chat", "Continue a natural conversation with recent context.")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = { viewModel.clearConversation() },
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
        minLines = 2, maxLines = 4, enabled = !state.isLoading)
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
                containerColor = if (isUser) Color.White else Color(0xFF202B49),
                contentColor = if (isUser) Color(0xFF111827) else Color.White
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    if (isUser) "You" else "NOVA AI",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isUser) Color(0xFF536174) else Color(0xFF8FE8FF),
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    message.text,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        color = if (isUser) Color(0xFF111827) else Color.White,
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
    onLanguageChange: (String) -> Unit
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
        colors = CardDefaults.cardColors(containerColor = Color(0xCC17233F), contentColor = Color.White),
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
    InfoCard("NOVA", "Glass-inspired interface • Soft navigation sounds • Animated intro")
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

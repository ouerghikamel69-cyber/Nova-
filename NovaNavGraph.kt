package com.nova.superapp.ui.navigation

import androidx.compose.foundation.layout.*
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
import androidx.hilt.navigation.compose.hiltViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.nova.superapp.feature.ai.NovaAiViewModel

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
    Scaffold(bottomBar = {
        NavigationBar {
            primaryDestinations.forEach { destination ->
                NavigationBarItem(
                    selected = selectedTab == destination,
                    onClick = { selectedTab = destination },
                    icon = { Icon(destination.icon, contentDescription = destination.label) },
                    label = { Text(destination.label) }
                )
            }
        }
    }) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 18.dp, vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(user.email ?: "NOVA account", style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.weight(1f))
                TextButton(onClick = { auth.signOut() }) { Text("Sign out") }
            }
            when (selectedTab) {
                NovaDestination.HOME -> HomeScreen()
                NovaDestination.AI -> AiScreen()
                NovaDestination.TRADING -> LearningScreen()
                NovaDestination.CHAT -> ChatScreen()
                NovaDestination.TOOLS -> ToolsScreen()
                else -> HomeScreen()
            }
        }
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
    PageHeading("NOVA AI", "Ask a question and receive a response from the connected NOVA server.")
    Card(Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(16.dp)) {
            Text("NOVA • AI ASSISTANT", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text("Authenticated AI workspace", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Spacer(Modifier.height(14.dp))
    OutlinedTextField(value = prompt, onValueChange = { prompt = it },
        modifier = Modifier.fillMaxWidth(), label = { Text("اكتب سؤالك هنا / Ask NOVA") },
        minLines = 3, maxLines = 6, enabled = !state.isLoading)
    Spacer(Modifier.height(10.dp))
    Button(onClick = { viewModel.submitPrompt(prompt.trim()) }, modifier = Modifier.fillMaxWidth(),
        enabled = prompt.isNotBlank() && !state.isLoading) {
        if (state.isLoading) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary)
            Spacer(Modifier.width(8.dp))
            Text("Connecting to NOVA…")
        } else {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Send to NOVA AI")
        }
    }
    Spacer(Modifier.height(14.dp))
    if (state.lastReply.isNotBlank()) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("NOVA response", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text(state.lastReply, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
    state.errorMessage?.let { message ->
        Card(Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
            Text(message, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onErrorContainer)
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
private fun ChatScreen() {
    val messages = remember { mutableStateListOf("NOVA: Welcome. This conversation is stored only on this device.") }
    var draft by remember { mutableStateOf("") }
    PageHeading("Chat", "A simple conversation area stored only while this screen is open.")
    LazyColumn(Modifier.fillMaxWidth().height(240.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(messages) { message -> InfoCard("Message", message) }
    }
    OutlinedTextField(value = draft, onValueChange = { draft = it },
        modifier = Modifier.fillMaxWidth(), label = { Text("Type a message") }, singleLine = true)
    Spacer(Modifier.height(8.dp))
    Button(onClick = {
        if (draft.isNotBlank()) { messages.add("You: ${draft.trim()}"); draft = "" }
    }, modifier = Modifier.fillMaxWidth()) { Text("Add message") }
}

@Composable
private fun ToolsScreen() {
    PageHeading("Tools", "Helpful utilities and app features.")
    InfoCard("Notes", "A notes tool can be added in a future update.")
    InfoCard("Calculator", "A calculator can be added in a future update.")
    InfoCard("Settings", "App preferences and account options will appear here.")
}

@Composable
private fun PageHeading(title: String, subtitle: String) {
    Text(title, style = MaterialTheme.typography.headlineMedium)
    Spacer(Modifier.height(6.dp))
    Text(subtitle, style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(18.dp))
}

@Composable
private fun InfoCard(title: String, description: String) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(5.dp))
            Text(description, style = MaterialTheme.typography.bodyMedium)
        }
    }
    Spacer(Modifier.height(10.dp))
}

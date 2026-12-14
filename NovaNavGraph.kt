package com.nova.superapp.ui.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.hilt.navigation.compose.hiltViewModel
import com.nova.superapp.feature.ai.NovaAiViewModel
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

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
    var selectedTab by remember { mutableStateOf(NovaDestination.HOME) }
    val primaryDestinations = listOf(
        NovaDestination.HOME,
        NovaDestination.AI,
        NovaDestination.TRADING,
        NovaDestination.CHAT,
        NovaDestination.TOOLS
    )

    Scaffold(
        bottomBar = {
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
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("NOVA • AI ASSISTANT", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                "Connected AI workspace",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    Spacer(Modifier.height(14.dp))
    OutlinedTextField(
        value = prompt,
        onValueChange = { prompt = it },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("اكتب سؤالك هنا / Ask NOVA") },
        minLines = 3,
        maxLines = 6,
        enabled = !state.isLoading
    )
    Spacer(Modifier.height(10.dp))
    Button(
        onClick = {
            viewModel.submitPrompt(prompt.trim())
        },
        modifier = Modifier.fillMaxWidth(),
        enabled = prompt.isNotBlank() && !state.isLoading
    ) {
        if (state.isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary
            )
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
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("NOVA response", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text(state.lastReply, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
    state.errorMessage?.let { message ->
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        ) {
            Text(
                message,
                modifier = Modifier.padding(16.dp),
                color = MaterialTheme.colorScheme.onErrorContainer
            )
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
    val messages = remember { mutableStateListOf("NOVA: Welcome. This is your local demo chat.") }
    var draft by remember { mutableStateOf("") }
    PageHeading("Chat", "A simple conversation area stored only while this screen is open.")
    LazyColumn(
        modifier = Modifier.fillMaxWidth().height(240.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(messages) { message -> InfoCard("Message", message) }
    }
    OutlinedTextField(
        value = draft,
        onValueChange = { draft = it },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Type a message") },
        singleLine = true
    )
    Spacer(Modifier.height(8.dp))
    Button(
        onClick = {
            if (draft.isNotBlank()) {
                messages.add("You: ${draft.trim()}")
                draft = ""
            }
        },
        modifier = Modifier.fillMaxWidth()
    ) { Text("Add message") }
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
    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(18.dp))
}

@Composable
private fun InfoCard(title: String, description: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(5.dp))
            Text(description, style = MaterialTheme.typography.bodyMedium)
        }
    }
    Spacer(Modifier.height(10.dp))
}

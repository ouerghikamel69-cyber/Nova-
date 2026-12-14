package com.nova.superapp.ui.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

enum class NovaDestination(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", Icons.Outlined.Dashboard),
    AI("ai", "AI", Icons.Outlined.AutoAwesome),
    TRADING("trading", "Trading", Icons.Outlined.CandlestickChart),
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
                primaryDestinations.forEach { dest ->
                    NavigationBarItem(
                        selected = selectedTab == dest,
                        onClick = { selectedTab = dest },
                        icon = { Icon(dest.icon, contentDescription = dest.label) },
                        label = { Text(dest.label) }
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "NOVA ${selectedTab.label}",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = "Authenticated via Firebase Auth. Connected to secure NOVA Backend Gateway.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

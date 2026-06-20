package com.moneytracker

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.moneytracker.data.PreferencesRepository
import com.moneytracker.data.ThemeMode
import com.moneytracker.data.entity.Direction
import com.moneytracker.ui.NotificationSetupScreen
import com.moneytracker.ui.OnboardingScreen
import com.moneytracker.ui.SplashScreen
import com.moneytracker.ui.analytics.AnalyticsScreen
import com.moneytracker.ui.home.HomeScreen
import com.moneytracker.ui.insights.InsightsScreen
import com.moneytracker.ui.profile.ProfileScreen
import com.moneytracker.ui.promptBiometric
import com.moneytracker.ui.transactions.TransactionsScreen
import com.moneytracker.ui.theme.MoneyTrackerTheme

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        val prefs = PreferencesRepository(applicationContext)
        setContent {
            val themeMode by prefs.themeMode.collectAsState(initial = ThemeMode.LIGHT)
            val lockEnabled by prefs.appLockEnabled.collectAsState(initial = false)
            MoneyTrackerTheme(themeMode) {
                var ready by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { kotlinx.coroutines.delay(700); ready = true }
                Crossfade(targetState = ready, animationSpec = tween(300), label = "splash") { isReady ->
                    if (isReady) AppRoot(activity = this, lockEnabled = lockEnabled) else SplashScreen()
                }
            }
        }
    }
}

private fun isNotificationAccessGranted(context: Context): Boolean =
    NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

@Composable
private fun AppRoot(activity: FragmentActivity, lockEnabled: Boolean) {
    val context = LocalContext.current
    var unlocked by remember { mutableStateOf(!lockEnabled) }
    LaunchedEffect(lockEnabled) { if (!lockEnabled) unlocked = true }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, lockEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && lockEnabled) unlocked = false
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    if (lockEnabled && !unlocked) {
        LockScreen(onUnlock = { promptBiometric(activity) { unlocked = true } })
        LaunchedEffect(Unit) { promptBiometric(activity) { unlocked = true } }
        return
    }

    var hasAccess by remember { mutableStateOf(isNotificationAccessGranted(context)) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) hasAccess = isNotificationAccessGranted(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(activity, arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1001)
        }
    }

    val prefs = remember { PreferencesRepository(context) }
    val setupDone by prefs.notificationSetupDone.collectAsState(initial = true)
    val scope = rememberCoroutineScope()

    when {
        !hasAccess -> OnboardingScreen()
        !setupDone -> NotificationSetupScreen(onContinue = { scope.launch { prefs.setNotificationSetupDone(true) } })
        else -> MainScaffold()
    }
}

@Composable
private fun LockScreen(onUnlock: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Locked", fontSize = 42.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        Text("MoneyTracker is locked", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text("Authenticate to view your money.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        Button(onClick = onUnlock) { Icon(Icons.Filled.Lock, contentDescription = null); Text("  Unlock") }
    }
}

private enum class Tab(val label: String, val icon: ImageVector) {
    Home("Home", Icons.Filled.Home),
    Budget("Budget", Icons.Filled.Savings),
    Analytics("Analytics", Icons.Filled.BarChart),
    Activity("Activity", Icons.AutoMirrored.Filled.ReceiptLong),
    Account("Account", Icons.Filled.Person),
}

@Composable
private fun MainScaffold() {
    val navController = rememberNavController()
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        NavHost(navController = navController, startDestination = Tab.Home.name, modifier = Modifier.fillMaxSize()) {
            composable(Tab.Home.name) {
                fun go(route: String) = navController.navigate(route) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
                HomeScreen(
                    onSeeTransactions = { go(Tab.Activity.name) },
                    onSendMoney = { navController.navigate("SendMoney") },
                    onReceiveMoney = { navController.navigate("ReceiveMoney") },
                    onSubscriptions = { go(Tab.Analytics.name) },
                    onProfile = { go(Tab.Account.name) },
                )
            }
            composable(Tab.Budget.name) { InsightsScreen() }
            composable(Tab.Analytics.name) { AnalyticsScreen() }
            composable(Tab.Activity.name) { TransactionsScreen() }
            composable("SendMoney") { TransactionsScreen(title = "Send Money", directionFilter = Direction.DEBIT) }
            composable("ReceiveMoney") { TransactionsScreen(title = "Receive Money", directionFilter = Direction.CREDIT) }
            composable(Tab.Account.name) { ProfileScreen() }
        }

        val current by navController.currentBackStackEntryAsState()
        val route = current?.destination?.hierarchy?.firstOrNull()?.route
        BottomNav(
            currentRoute = route,
            onSelect = { tab ->
                navController.navigate(tab.name) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = tab != Tab.Home
                    }
                    launchSingleTop = true
                    restoreState = tab != Tab.Home
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun BottomNav(currentRoute: String?, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier = modifier.fillMaxWidth(), color = Color.White, shadowElevation = 8.dp) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Tab.entries.forEach { tab ->
                val selected = currentRoute == tab.name
                Column(
                    Modifier.weight(1f).clickable { onSelect(tab) }.padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(23.dp),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}

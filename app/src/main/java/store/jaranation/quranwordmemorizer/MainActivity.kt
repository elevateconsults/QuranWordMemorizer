package store.jaranation.quranwordmemorizer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.launch
import store.jaranation.quranwordmemorizer.data.preferences.AppPreferences
import store.jaranation.quranwordmemorizer.data.preferences.AppSettings
import store.jaranation.quranwordmemorizer.quiz.QuizScheduler
import store.jaranation.quranwordmemorizer.ui.screens.ChapterScreen
import store.jaranation.quranwordmemorizer.ui.screens.LearnScreen
import store.jaranation.quranwordmemorizer.ui.screens.ProgressScreen
import store.jaranation.quranwordmemorizer.ui.screens.QuizScreen
import store.jaranation.quranwordmemorizer.ui.screens.ReadScreen
import store.jaranation.quranwordmemorizer.ui.screens.ReaderScreen
import store.jaranation.quranwordmemorizer.ui.screens.ReadingGoalScreen
import store.jaranation.quranwordmemorizer.ui.screens.RecallScreen
import store.jaranation.quranwordmemorizer.ui.screens.SettingsScreen
import store.jaranation.quranwordmemorizer.ui.screens.TodayScreen
import store.jaranation.quranwordmemorizer.ui.screens.WordBankScreen
import store.jaranation.quranwordmemorizer.ui.screens.WordSelectionScreen
import store.jaranation.quranwordmemorizer.ui.theme.QuranWordMemorizerTheme
import store.jaranation.quranwordmemorizer.ui.theme.isDark
import store.jaranation.quranwordmemorizer.ui.viewmodels.OverviewViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch {
            AppPreferences(applicationContext).markFirstUse()
            QuizScheduler.ensureScheduled(applicationContext)
        }
        setContent { QuranApp() }
    }
}

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    TODAY("today", "Today", Icons.Filled.WbSunny),
    READ("read", "Read", Icons.Filled.AutoStories),
    LEARN("learn", "Learn", Icons.Filled.School),
    PROGRESS("progress", "Progress", Icons.Filled.BarChart)
}

@Composable
fun QuranApp() {
    val context = LocalContext.current
    val preferences = remember { AppPreferences(context.applicationContext) }
    val settings by preferences.settings.collectAsStateWithLifecycle(AppSettings())
    val dark = isDark(settings.theme)
    val view = LocalView.current
    LaunchedEffect(dark) {
        (context as? ComponentActivity)?.window?.let {
            WindowCompat.getInsetsController(it, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    QuranWordMemorizerTheme(settings.theme) { AppNavigation() }
}

@Composable
private fun AppNavigation() {
    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val overview: OverviewViewModel = viewModel()
    val back: () -> Unit = { nav.popBackStack() }
    fun openTab(tab: Tab) = nav.navigate(tab.route) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    Scaffold(
        bottomBar = {
            if (Tab.entries.any { it.route == route }) NavigationBar {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = route == tab.route,
                        onClick = { openTab(tab) },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { padding ->
        val tabModifier = Modifier.padding(padding).consumeWindowInsets(padding)
        val read: (Int) -> Unit = { nav.navigate("reader/$it") }
        NavHost(nav, startDestination = Tab.TODAY.route) {
            composable(Tab.TODAY.route) {
                TodayScreen(tabModifier, overview, read, { nav.navigate("recall") }, { nav.navigate("goal") },
                    { nav.navigate("chapter") }, { nav.navigate("settings") })
            }
            composable(Tab.READ.route) { ReadScreen(tabModifier, overview, read) }
            composable(Tab.LEARN.route) {
                LearnScreen(tabModifier, overview, { nav.navigate("recall") }, { nav.navigate("chapter") },
                    { nav.navigate("quiz") }, { nav.navigate("wordbank") })
            }
            composable(Tab.PROGRESS.route) { ProgressScreen(tabModifier, overview) }
            composable("reader/{page}", listOf(navArgument("page") { type = NavType.IntType })) {
                ReaderScreen(it.arguments?.getInt("page") ?: 1, back)
            }
            composable("recall") { RecallScreen(back) }
            composable("goal") { ReadingGoalScreen(overview, back) }
            composable("chapter") { ChapterScreen(overview, back) }
            composable("quiz") { QuizScreen(onNavigateBack = back) }
            composable("wordbank") {
                WordBankScreen(onNavigateToSettings = { nav.navigate("settings") }, onNavigateBack = back)
            }
            composable("settings") { SettingsScreen(overview, back, { nav.navigate("word_selection") }) }
            composable("word_selection") { WordSelectionScreen(onNavigateBack = back) }
        }
    }
}

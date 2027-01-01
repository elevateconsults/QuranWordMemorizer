package store.jaranation.quranwordmemorizer

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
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
import store.jaranation.quranwordmemorizer.data.preferences.QuizSource
import store.jaranation.quranwordmemorizer.notifications.ReminderSwitch
import store.jaranation.quranwordmemorizer.quiz.QuizScheduler
import store.jaranation.quranwordmemorizer.ui.components.Hairline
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
import store.jaranation.quranwordmemorizer.ui.screens.VerseScreen
import store.jaranation.quranwordmemorizer.ui.screens.WordsScreen
import store.jaranation.quranwordmemorizer.ui.theme.QuranWordMemorizerTheme
import store.jaranation.quranwordmemorizer.ui.theme.isDark
import store.jaranation.quranwordmemorizer.ui.viewmodels.OverviewViewModel

class MainActivity : ComponentActivity() {
    /** Text selected or shared in another app, waiting to be looked up. */
    private val sentText = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) sentText.value = textFrom(intent)
        lifecycleScope.launch {
            AppPreferences(applicationContext).markFirstUse()
            QuizScheduler.ensureScheduled(applicationContext)
            ReminderSwitch.refresh(applicationContext)
        }
        setContent { QuranApp(sentText.value) { sentText.value = null } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        textFrom(intent)?.let { sentText.value = it }
    }

    private fun textFrom(intent: Intent): String? = when (intent.action) {
        Intent.ACTION_PROCESS_TEXT -> intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)
        Intent.ACTION_SEND -> intent.getCharSequenceExtra(Intent.EXTRA_TEXT)
        else -> null
    }?.toString()?.trim()?.take(2000)?.ifEmpty { null }
}

private enum class Tab(val route: String, val label: String, val icon: ImageVector, val selectedIcon: ImageVector) {
    TODAY("today", "Today", Icons.Outlined.WbSunny, Icons.Rounded.WbSunny),
    READ("read", "Read", Icons.Outlined.AutoStories, Icons.Rounded.AutoStories),
    LEARN("learn", "Learn", Icons.Outlined.School, Icons.Rounded.School),
    PROGRESS("progress", "Progress", Icons.Outlined.Insights, Icons.Rounded.Insights)
}

@Composable
fun QuranApp(sentText: String? = null, onSentTextOpened: () -> Unit = {}) {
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
    QuranWordMemorizerTheme(settings.theme) { AppNavigation(sentText, onSentTextOpened) }
}

@Composable
private fun TabBar(route: String?, onOpen: (Tab) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column {
        Hairline(0.dp)
        NavigationBar(containerColor = colors.surface, tonalElevation = 0.dp) {
            Tab.entries.forEach { tab ->
                val on = route == tab.route
                NavigationBarItem(
                    selected = on, onClick = { onOpen(tab) },
                    icon = { Icon(if (on) tab.selectedIcon else tab.icon, contentDescription = null) },
                    label = { Text(tab.label) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = colors.primary, selectedTextColor = colors.primary, indicatorColor = colors.primaryContainer,
                        unselectedIconColor = colors.onSurfaceVariant, unselectedTextColor = colors.onSurfaceVariant
                    )
                )
            }
        }
    }
}

@Composable
private fun AppNavigation(sentText: String?, onSentTextOpened: () -> Unit) {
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
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = { if (Tab.entries.any { it.route == route }) TabBar(route, ::openTab) }
    ) { padding ->
        val tabModifier = Modifier.padding(padding).consumeWindowInsets(padding)
        val read: (Int) -> Unit = { nav.navigate("reader/$it") }
        val verse: (Int, Int) -> Unit = { surah, ayah -> nav.navigate("verses?surah=$surah&ayah=$ayah") }
        NavHost(
            nav, startDestination = Tab.TODAY.route,
            // Pages slide in over the one they were opened from; tabs only fade.
            enterTransition = { if (targetState.isTab) fadeIn(tween(180)) else slideInHorizontally(tween(260)) { it / 4 } + fadeIn(tween(220)) },
            exitTransition = { fadeOut(tween(160)) },
            popEnterTransition = { fadeIn(tween(200)) },
            popExitTransition = { if (initialState.isTab) fadeOut(tween(160)) else slideOutHorizontally(tween(240)) { it / 4 } + fadeOut(tween(200)) }
        ) {
            composable(Tab.TODAY.route) {
                TodayScreen(tabModifier, overview, read, { nav.navigate("recall") }, { nav.navigate("goal") },
                    { nav.navigate("verses") }, { nav.navigate("settings") })
            }
            composable(Tab.READ.route) { ReadScreen(tabModifier, overview, read) }
            composable(Tab.LEARN.route) {
                LearnScreen(
                    tabModifier, overview, onRecall = { nav.navigate("recall") }, onChapter = { nav.navigate("chapter") },
                    onQuiz = { nav.navigate("quiz/${QuizSource.PRACTICE.key}") }, onWords = { nav.navigate("words") },
                    onFind = { nav.navigate("words?typing=true") }, onVerses = { nav.navigate("verses") }
                )
            }
            composable(Tab.PROGRESS.route) { ProgressScreen(tabModifier, overview) }
            composable("reader/{page}", listOf(navArgument("page") { type = NavType.IntType })) {
                ReaderScreen(it.arguments?.getInt("page") ?: 1, back, verse)
            }
            composable("recall") { RecallScreen(back) }
            composable("goal") { ReadingGoalScreen(overview, back) }
            composable("chapter") { ChapterScreen(overview, back) }
            composable("quiz/{source}") { QuizScreen(QuizSource.from(it.arguments?.getString("source")), back) }
            composable(
                "verses?surah={surah}&ayah={ayah}",
                listOf("surah", "ayah").map { navArgument(it) { type = NavType.IntType; defaultValue = 0 } }
            ) { entry ->
                fun number(name: String) = entry.arguments?.getInt(name)?.takeIf { it > 0 }
                VerseScreen(number("surah"), number("ayah"), back)
            }
            composable(
                "words?text={text}&typing={typing}",
                listOf(
                    navArgument("text") { type = NavType.StringType; nullable = true },
                    navArgument("typing") { type = NavType.BoolType; defaultValue = false }
                )
            ) {
                WordsScreen(
                    it.arguments?.getString("text"), it.arguments?.getBoolean("typing") ?: false, back,
                    { nav.navigate("quiz/${QuizSource.CORE.key}") }, verse
                )
            }
            composable("settings") { SettingsScreen(overview, back, { nav.navigate("chapter") }) }
        }
        LaunchedEffect(sentText) {
            if (sentText != null) {
                nav.navigate("words?text=${Uri.encode(sentText)}")
                onSentTextOpened()
            }
        }
    }
}

private val NavBackStackEntry.isTab get() = Tab.entries.any { it.route == destination.route }

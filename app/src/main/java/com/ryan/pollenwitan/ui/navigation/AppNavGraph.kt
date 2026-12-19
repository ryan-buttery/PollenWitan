package com.ryan.pollenwitan.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ryan.pollenwitan.data.repository.LegalPrefsRepository
import com.ryan.pollenwitan.data.repository.ProfileRepository
import com.ryan.pollenwitan.ui.screens.CrossReactivityScreen
import com.ryan.pollenwitan.ui.screens.PollenCalendarScreen
import com.ryan.pollenwitan.ui.screens.SymptomCheckInScreen
import com.ryan.pollenwitan.ui.screens.SymptomTrendsScreen
import com.ryan.pollenwitan.ui.screens.SymptomDiaryScreen
import com.ryan.pollenwitan.ui.screens.DashboardScreen
import com.ryan.pollenwitan.ui.screens.ForecastScreen
import com.ryan.pollenwitan.ui.screens.OnboardingScreen
import com.ryan.pollenwitan.ui.screens.ProfileEditScreen
import com.ryan.pollenwitan.ui.screens.ProfileListScreen
import com.ryan.pollenwitan.ui.screens.SettingsScreen
import com.ryan.pollenwitan.ui.screens.AllergenDiscoveryScreen
import com.ryan.pollenwitan.ui.screens.LegalDisclaimerScreen
import com.ryan.pollenwitan.ui.screens.MedicationHistoryScreen
import com.ryan.pollenwitan.ui.screens.ThresholdCalibrationScreen
import com.ryan.pollenwitan.ui.screens.UsefulInfoScreen
import com.ryan.pollenwitan.R
import com.ryan.pollenwitan.ui.theme.ForestTheme
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.launch

private data class NavItem(
    val screen: Screen,
    @StringRes val labelRes: Int,
    val icon: ImageVector
)

private data class NavSection(
    @StringRes val labelRes: Int? = null,
    val items: List<NavItem>
)

private val navSections = listOf(
    NavSection(
        labelRes = null,
        items = listOf(
            NavItem(Screen.Dashboard, R.string.nav_dashboard, Icons.Filled.Dashboard),
            NavItem(Screen.Forecast, R.string.nav_forecast, Icons.Filled.CalendarMonth),
        )
    ),
    NavSection(
        labelRes = R.string.nav_section_health,
        items = listOf(
            NavItem(Screen.SymptomTrends, R.string.nav_symptom_trends, Icons.Filled.Timeline),
            NavItem(Screen.SymptomDiary, R.string.nav_symptom_diary, Icons.Filled.EditNote),
            NavItem(Screen.MedicationHistory, R.string.nav_medication_history, Icons.Filled.Medication),
        )
    ),
    NavSection(
        labelRes = R.string.nav_section_manage,
        items = listOf(
            NavItem(Screen.ProfileList, R.string.nav_profiles, Icons.Filled.Person),
            NavItem(Screen.Settings, R.string.nav_settings, Icons.Filled.Settings),
        )
    ),
    NavSection(
        labelRes = R.string.nav_section_reference,
        items = listOf(
            NavItem(Screen.PollenCalendar, R.string.nav_pollen_calendar, Icons.Filled.EventNote),
            NavItem(Screen.CrossReactivity, R.string.nav_cross_reactivity, Icons.Filled.Link),
            NavItem(Screen.UsefulInfo, R.string.nav_useful_info, Icons.Filled.Info),
        )
    )
)

private val navItems = navSections.flatMap { it.items }

@Composable
fun AppNavGraph(
    isDarkTheme: Boolean = true,
    onToggleTheme: (Boolean) -> Unit = {},
    initialRoute: String? = null,
    onRouteConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val profileRepository = remember { ProfileRepository(context.applicationContext) }
    val legalPrefsRepository = remember { LegalPrefsRepository(context.applicationContext) }
    val profiles by profileRepository.getProfiles().collectAsStateWithLifecycle(initialValue = null)
    val legalAccepted by legalPrefsRepository.isDisclaimerAccepted().collectAsStateWithLifecycle(initialValue = null)

    // Loading guard — wait for DataStore to initialize
    if (profiles == null || legalAccepted == null) return

    val navController = rememberNavController()

    // Navigate to target route when launched from a notification
    LaunchedEffect(initialRoute) {
        if (initialRoute != null && legalAccepted == true && !profiles.isNullOrEmpty()) {
            navController.navigate(initialRoute) {
                popUpTo(Screen.Dashboard.route) { saveState = true }
                launchSingleTop = true
            }
        }
        if (initialRoute != null) onRouteConsumed()
    }
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val colors = ForestTheme.current

    // Redirect to legal disclaimer if not yet accepted (or version changed).
    LaunchedEffect(legalAccepted) {
        if (legalAccepted == false) {
            navController.navigate(Screen.LegalDisclaimer.route) {
                popUpTo(Screen.Dashboard.route) { inclusive = true }
            }
        }
    }

    // Redirect to onboarding if no profiles exist on first run.
    // hasHadProfiles prevents mid-session redirects (e.g. while import is clearing data).
    // Only check after legal disclaimer is accepted.
    var hasHadProfiles by remember { mutableStateOf(false) }
    LaunchedEffect(profiles, legalAccepted) {
        if (legalAccepted != true) return@LaunchedEffect
        val currentProfiles = profiles ?: return@LaunchedEffect
        if (currentProfiles.isNotEmpty()) {
            hasHadProfiles = true
        } else if (!hasHadProfiles) {
            navController.navigate(Screen.Onboarding.route) {
                popUpTo(Screen.Dashboard.route) { inclusive = true }
            }
        }
    }

    // Determine current screen label for the top bar
    val currentRoute = currentDestination?.route
    val currentLabelRes = when {
        currentRoute == Screen.ProfileCreate.route -> R.string.nav_new_profile
        currentRoute?.startsWith("profiles/edit/") == true -> R.string.nav_edit_profile
        currentRoute?.endsWith("/calibrate") == true -> R.string.calibration_title
        currentRoute?.endsWith("/discovery") == true -> R.string.discovery_title
        currentRoute?.startsWith("symptom-checkin") == true -> R.string.symptom_checkin_title
        else -> navItems.find { item ->
            currentDestination?.hierarchy?.any { it.route == item.screen.route } == true
        }?.labelRes ?: R.string.nav_dashboard
    }
    val currentLabel = stringResource(currentLabelRes)

    val isFullScreen = currentRoute == Screen.Onboarding.route || currentRoute == Screen.LegalDisclaimer.route

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = !isFullScreen,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = colors.Mid,
                modifier = Modifier.width(280.dp),
            ) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                // Drawer header
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                ) {
                    Text(
                        text = stringResource(R.string.nav_app_name),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.Text,
                    )
                    Text(
                        text = stringResource(R.string.nav_app_subtitle),
                        fontSize = 14.sp,
                        color = colors.TextDim,
                    )
                }

                // Navigation sections
                navSections.forEach { section ->
                    // Section divider
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(1.dp)
                            .background(colors.TextDim.copy(alpha = 0.2f)),
                    )

                    // Section label
                    if (section.labelRes != null) {
                        Text(
                            text = stringResource(section.labelRes),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.TextDim,
                            modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp),
                        )
                    } else {
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    // Section items
                    section.items.forEach { item ->
                        val isSelected = currentDestination?.hierarchy?.any {
                            it.route == item.screen.route
                        } == true

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) colors.Selected else colors.Mid)
                                .clickable {
                                    scope.launch { drawerState.close() }
                                    navController.navigate(item.screen.route) {
                                        popUpTo(Screen.Dashboard.route) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = stringResource(item.labelRes),
                                tint = if (isSelected) colors.TextOnSelected else colors.TextDim,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(
                                text = stringResource(item.labelRes),
                                fontSize = 16.sp,
                                color = if (isSelected) colors.TextOnSelected else colors.Text,
                            )
                        }
                    }
                }

                // Divider before theme toggle
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(1.dp)
                        .background(colors.TextDim.copy(alpha = 0.2f)),
                )

                // Theme toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onToggleTheme(!isDarkTheme) }
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.size(22.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isDarkTheme) "\u2600" else "\u263E",
                            fontSize = 20.sp,
                            color = colors.TextDim,
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(
                        text = stringResource(if (isDarkTheme) R.string.theme_light else R.string.theme_dark),
                        fontSize = 16.sp,
                        color = colors.Text,
                    )
                }
                }
            }
        }
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            containerColor = colors.Dark,
            topBar = {
                if (!isFullScreen) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.Dark)
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Start,
                    ) {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = stringResource(R.string.nav_open_menu),
                                tint = colors.Text,
                            )
                        }
                        Text(
                            text = currentLabel,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.Text,
                        )
                    }
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = Screen.Dashboard.route,
                modifier = Modifier.padding(innerPadding)
            ) {
                composable(Screen.LegalDisclaimer.route) {
                    LegalDisclaimerScreen(
                        onAccepted = {
                            navController.navigate(Screen.Dashboard.route) {
                                popUpTo(Screen.LegalDisclaimer.route) { inclusive = true }
                            }
                        }
                    )
                }
                composable(Screen.Onboarding.route) {
                    OnboardingScreen(
                        onFinished = {
                            navController.navigate(Screen.Dashboard.route) {
                                popUpTo(Screen.Onboarding.route) { inclusive = true }
                            }
                        }
                    )
                }
                composable(Screen.Dashboard.route) {
                    DashboardScreen(
                        onNavigateToTrends = { navController.navigate(Screen.SymptomTrends.route) },
                        onNavigateToCheckIn = {
                            navController.navigate(Screen.SymptomCheckIn.createRoute())
                        },
                        onNavigateToDiscovery = { profileId ->
                            navController.navigate(Screen.AllergenDiscovery.createRoute(profileId))
                        }
                    )
                }
                composable(Screen.Forecast.route) { ForecastScreen() }
                composable(Screen.CrossReactivity.route) { CrossReactivityScreen() }
                composable(Screen.PollenCalendar.route) { PollenCalendarScreen() }
                composable(Screen.UsefulInfo.route) { UsefulInfoScreen() }
                composable(
                    Screen.SymptomCheckIn.route,
                    arguments = listOf(navArgument("date") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    })
                ) { backStackEntry ->
                    val dateString = backStackEntry.arguments?.getString("date")
                    SymptomCheckInScreen(
                        dateString = dateString,
                        onSaved = { navController.popBackStack() }
                    )
                }
                composable(Screen.SymptomDiary.route) {
                    SymptomDiaryScreen(
                        onNavigateToCheckIn = { dateString ->
                            navController.navigate(Screen.SymptomCheckIn.createRoute(dateString))
                        }
                    )
                }
                composable(Screen.SymptomTrends.route) { SymptomTrendsScreen() }
                composable(Screen.MedicationHistory.route) { MedicationHistoryScreen() }
                composable(Screen.Settings.route) { SettingsScreen() }
                composable(Screen.ProfileList.route) {
                    ProfileListScreen(navController = navController)
                }
                composable(Screen.ProfileCreate.route) {
                    ProfileEditScreen(navController = navController, profileId = null)
                }
                composable(
                    Screen.ProfileEdit.route,
                    arguments = listOf(navArgument("profileId") { type = NavType.StringType })
                ) { backStackEntry ->
                    val profileId = backStackEntry.arguments?.getString("profileId")
                    ProfileEditScreen(navController = navController, profileId = profileId)
                }
                composable(
                    Screen.ThresholdCalibration.route,
                    arguments = listOf(navArgument("profileId") { type = NavType.StringType })
                ) { backStackEntry ->
                    val profileId = backStackEntry.arguments?.getString("profileId") ?: return@composable
                    ThresholdCalibrationScreen(profileId = profileId)
                }
                composable(
                    Screen.AllergenDiscovery.route,
                    arguments = listOf(navArgument("profileId") { type = NavType.StringType })
                ) { backStackEntry ->
                    val profileId = backStackEntry.arguments?.getString("profileId") ?: return@composable
                    AllergenDiscoveryScreen(profileId = profileId)
                }
            }
        }
    }
}

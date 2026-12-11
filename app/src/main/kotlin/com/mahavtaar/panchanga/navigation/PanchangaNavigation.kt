package com.mahavtaar.panchanga.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.mahavtaar.panchanga.domain.model.AccessPolicy
import com.mahavtaar.panchanga.domain.model.AppFeatureKey
import com.mahavtaar.panchanga.domain.model.AppLanguage
import com.mahavtaar.panchanga.domain.model.AppPageKey
import com.mahavtaar.panchanga.domain.model.VedicAlertEventType
import com.mahavtaar.panchanga.feature.calendar.AnnualFestivalsScreen
import com.mahavtaar.panchanga.feature.calendar.HinduCalendarScreen
import com.mahavtaar.panchanga.feature.daily.AgnihotraScreen
import com.mahavtaar.panchanga.feature.daily.DailyPanchangaScreen
import com.mahavtaar.panchanga.feature.daily.KundliScreen
import com.mahavtaar.panchanga.feature.daily.KundliTab
import com.mahavtaar.panchanga.feature.daily.NavagrahaMantrasScreen
import com.mahavtaar.panchanga.feature.daily.PlanetaryPositionsScreen
import com.mahavtaar.panchanga.feature.daily.TodayScheduleScreen
import com.mahavtaar.panchanga.feature.home.EventsTimelineScreen
import com.mahavtaar.panchanga.feature.home.HomeScreen
import com.mahavtaar.panchanga.feature.hora.HoraScreen
import com.mahavtaar.panchanga.feature.settings.AboutScreen
import com.mahavtaar.panchanga.feature.settings.AdminPanelScreen
import com.mahavtaar.panchanga.feature.settings.LocationManagerScreen
import com.mahavtaar.panchanga.feature.settings.MoreHubScreen
import com.mahavtaar.panchanga.feature.settings.NotificationStudioScreen
import com.mahavtaar.panchanga.feature.settings.ProfileScreen
import com.mahavtaar.panchanga.feature.settings.SettingsScreen
import com.mahavtaar.panchanga.feature.swara.NavtaraScreen
import com.mahavtaar.panchanga.feature.swara.SwaraTabType
import com.mahavtaar.panchanga.feature.swara.SwaraYogaScreen
import com.mahavtaar.panchanga.feature.swara.TattvaScreen
import com.mahavtaar.panchanga.ui.access.LocalAccessPolicy
import com.mahavtaar.panchanga.ui.localization.ExtendedStrings
import com.mahavtaar.panchanga.ui.localization.PanchangaStrings
import kotlinx.serialization.Serializable

@Serializable data object EventsTimelineRoute
@Serializable data object HomeRoute
@Serializable data object PanchangaRoute
@Serializable data object CalendarRoute
@Serializable data object HoraRoute
@Serializable data object MoreRoute
@Serializable data object TodayScheduleRoute
@Serializable data class AgnihotraRoute(
    val openKnowledgeTab: Boolean = false,
    val knowledgeCategoryKey: String? = null
)
@Serializable data class KundliRoute(val openGunaMilan: Boolean = false)
@Serializable data object NavagrahaMantrasRoute
@Serializable data class NavtaraRoute(val openFeedbackPrompt: Boolean = false)
@Serializable data object TattvaRoute
@Serializable data object AnnualFestivalsRoute
@Serializable data class SwaraYogaRoute(
    val openCsvTable: Boolean = false,
    val openCalendarSync: Boolean = false
)
@Serializable data object PlanetaryPositionsRoute
@Serializable data object LocationsRoute
@Serializable data class NotificationStudioRoute(val focusEventTypeName: String? = null)
@Serializable data object SettingsRoute
@Serializable data object AboutRoute
@Serializable data object AdminPanelRoute
@Serializable data object ProfileRoute

data class TopLevelTab(
    val route: Any,
    val labelProvider: (PanchangaStrings, ExtendedStrings, AppLanguage) -> String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    val icon: ImageVector get() = selectedIcon
}

fun visibleTopLevelTabs(policy: AccessPolicy): List<TopLevelTab> {
    val todayTab = TopLevelTab(
        route = HomeRoute,
        labelProvider = { _, _, lang -> if (lang == AppLanguage.HINDI) "आज" else "Today" },
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_tab_home"
    )
    val panchangaTab = TopLevelTab(
        route = PanchangaRoute,
        labelProvider = { s, _, _ -> s.navPanchanga },
        selectedIcon = Icons.Rounded.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_tab_panchanga"
    )
    val liveTab = TopLevelTab(
        route = HoraRoute,
        labelProvider = { _, _, lang -> if (lang == AppLanguage.HINDI) "लाइव" else "Live" },
        selectedIcon = Icons.Rounded.Schedule,
        unselectedIcon = Icons.Outlined.Schedule,
        testTag = "nav_tab_hora"
    )
    val exploreTab = TopLevelTab(
        route = MoreRoute,
        labelProvider = { _, _, lang -> if (lang == AppLanguage.HINDI) "खोजें" else "Explore" },
        selectedIcon = Icons.Rounded.GridView,
        unselectedIcon = Icons.Outlined.GridView,
        testTag = "nav_tab_more"
    )

    if (policy.isAdmin) {
        return listOf(todayTab, panchangaTab, liveTab, exploreTab)
    }

    val primaryEntries = mutableListOf<Pair<AppPageKey, TopLevelTab>>()
    if (policy.canAccessPage(AppPageKey.EVENTS_TIMELINE)) {
        primaryEntries += AppPageKey.EVENTS_TIMELINE to TopLevelTab(
            route = EventsTimelineRoute,
            labelProvider = { _, ext, _ -> ext.eventsTabLabel },
            selectedIcon = Icons.Rounded.EventAvailable,
            unselectedIcon = Icons.Outlined.EventAvailable,
            testTag = "nav_tab_events"
        )
    }
    if (policy.canAccessPage(AppPageKey.HOME)) {
        primaryEntries += AppPageKey.HOME to todayTab
    }
    if (policy.canAccessPage(AppPageKey.DAILY_PANCHANGA)) {
        primaryEntries += AppPageKey.DAILY_PANCHANGA to panchangaTab
    }
    if (policy.canAccessPage(AppPageKey.SWARA_YOGA) &&
        !policy.canAccessPage(AppPageKey.HOME) &&
        !policy.canAccessPage(AppPageKey.DAILY_PANCHANGA)
    ) {
        primaryEntries += AppPageKey.SWARA_YOGA to TopLevelTab(
            route = SwaraYogaRoute(openCsvTable = false),
            labelProvider = { _, _, lang -> if (lang == AppLanguage.HINDI) "स्वर" else "Swara" },
            selectedIcon = Icons.Rounded.Air,
            unselectedIcon = Icons.Rounded.Air,
            testTag = "nav_tab_swara"
        )
    }
    if (policy.canAccessPage(AppPageKey.HORA)) {
        val horaTab = if (!policy.canAccessPage(AppPageKey.HOME)) {
            TopLevelTab(
                route = HoraRoute,
                labelProvider = { _, _, lang -> if (lang == AppLanguage.HINDI) "होरा" else "Hora" },
                selectedIcon = Icons.Rounded.Schedule,
                unselectedIcon = Icons.Outlined.Schedule,
                testTag = "nav_tab_hora"
            )
        } else {
            liveTab
        }
        primaryEntries += AppPageKey.HORA to horaTab
    }
    if (policy.canAccessPage(AppPageKey.NAVTATA) &&
        !policy.canAccessPage(AppPageKey.HOME) &&
        !policy.canAccessPage(AppPageKey.DAILY_PANCHANGA)
    ) {
        primaryEntries += AppPageKey.NAVTATA to TopLevelTab(
            route = NavtaraRoute(),
            labelProvider = { _, _, lang -> if (lang == AppLanguage.HINDI) "नवतारा" else "Navtara" },
            selectedIcon = Icons.Rounded.Stars,
            unselectedIcon = Icons.Outlined.AutoAwesome,
            testTag = "nav_tab_navtara"
        )
    }
    if (policy.canAccessPage(AppPageKey.CALENDAR)) {
        primaryEntries += AppPageKey.CALENDAR to TopLevelTab(
            route = CalendarRoute,
            labelProvider = { s, _, _ -> s.navCalendar },
            selectedIcon = Icons.Rounded.CalendarMonth,
            unselectedIcon = Icons.Outlined.CalendarMonth,
            testTag = "nav_tab_calendar"
        )
    }

    val cappedPrimaryEntries = primaryEntries.take(3)
    val promotedPages = cappedPrimaryEntries.map { it.first }.toSet()
    val primaryTabs = primaryEntries.map { it.second }.toMutableList()

    val hasSecondaryPages = listOf(
        AppPageKey.TODAY_SCHEDULE,
        AppPageKey.AGNIHOTRA,
        AppPageKey.KUNDLI,
        AppPageKey.GUNA_MILAN,
        AppPageKey.NAVAGRAHA_MANTRAS,
        AppPageKey.NAVTATA,
        AppPageKey.TATTVA,
        AppPageKey.ANNUAL_FESTIVALS,
        AppPageKey.SWARA_YOGA,
        AppPageKey.PLANETARY_POSITIONS,
        AppPageKey.LOCATIONS,
        AppPageKey.ABOUT
    ).filterNot { it in promotedPages }
        .any { policy.canAccessPage(it) } ||
        policy.hasFeature(AppFeatureKey.GLOSSARY_DICTIONARY) ||
        policy.hasFeature(AppFeatureKey.NOTIFICATIONS_STUDIO)

    if (hasSecondaryPages || primaryTabs.size > 3) {
        val cappedPrimary = primaryTabs.take(3)
        return cappedPrimary + exploreTab
    }

    if (primaryTabs.isEmpty()) {
        primaryTabs += TopLevelTab(
            route = EventsTimelineRoute,
            labelProvider = { _, ext, _ -> ext.eventsTabLabel },
            selectedIcon = Icons.Rounded.EventAvailable,
            unselectedIcon = Icons.Outlined.EventAvailable,
            testTag = "nav_tab_events"
        )
    }

    return primaryTabs.take(3) + TopLevelTab(
        route = SettingsRoute,
        labelProvider = { s, _, _ -> s.settingsTitle },
        selectedIcon = Icons.Rounded.Tune,
        unselectedIcon = Icons.Outlined.Tune,
        testTag = "nav_tab_settings"
    )
}

fun navigateToCatalogTool(
    navController: NavHostController,
    toolId: String,
    policy: AccessPolicy,
    onOpenGlossary: () -> Unit
) {
    when (toolId) {
        "home" -> if (policy.canAccessPage(AppPageKey.HOME)) navController.navigateTopLevel(HomeRoute)
        "panchanga" -> if (policy.canAccessPage(AppPageKey.DAILY_PANCHANGA)) navController.navigateTopLevel(PanchangaRoute)
        "hora" -> if (policy.canAccessPage(AppPageKey.HORA)) navController.navigateTopLevel(HoraRoute)
        "calendar" -> if (policy.canAccessPage(AppPageKey.CALENDAR)) navController.navigate(CalendarRoute) { launchSingleTop = true }
        "schedule" -> if (policy.canAccessPage(AppPageKey.TODAY_SCHEDULE)) navController.navigate(TodayScheduleRoute) { launchSingleTop = true }
        "agnihotra" -> if (policy.canAccessPage(AppPageKey.AGNIHOTRA)) navController.navigate(AgnihotraRoute(openKnowledgeTab = false)) { launchSingleTop = true }
        "agnihotra_knowledge" -> if (policy.canAccessPage(AppPageKey.AGNIHOTRA)) navController.navigate(AgnihotraRoute(openKnowledgeTab = true)) { launchSingleTop = true }
        "swara" -> if (policy.canAccessPage(AppPageKey.SWARA_YOGA)) navController.navigate(SwaraYogaRoute(openCsvTable = false)) { launchSingleTop = true }
        "swara_csv" -> if (policy.canAccessPage(AppPageKey.SWARA_YOGA)) navController.navigate(SwaraYogaRoute(openCsvTable = true)) { launchSingleTop = true }
        "swara_calendar_sync" -> if (policy.canAccessPage(AppPageKey.SWARA_YOGA)) navController.navigate(SwaraYogaRoute(openCsvTable = false, openCalendarSync = true)) { launchSingleTop = true }
        "tattva" -> if (policy.canAccessPage(AppPageKey.TATTVA)) navController.navigate(TattvaRoute) { launchSingleTop = true }
        "kundli" -> if (policy.canAccessPage(AppPageKey.KUNDLI)) navController.navigate(KundliRoute(openGunaMilan = false)) { launchSingleTop = true }
        "guna_milan" -> if (policy.canAccessPage(AppPageKey.GUNA_MILAN)) navController.navigate(KundliRoute(openGunaMilan = true)) { launchSingleTop = true }
        "planets" -> if (policy.canAccessPage(AppPageKey.PLANETARY_POSITIONS)) navController.navigate(PlanetaryPositionsRoute) { launchSingleTop = true }
        "navtara" -> if (policy.canAccessPage(AppPageKey.NAVTATA)) navController.navigate(NavtaraRoute()) { launchSingleTop = true }
        "mantras" -> if (policy.canAccessPage(AppPageKey.NAVAGRAHA_MANTRAS)) navController.navigate(NavagrahaMantrasRoute) { launchSingleTop = true }
        "festivals" -> if (policy.canAccessPage(AppPageKey.ANNUAL_FESTIVALS)) navController.navigate(AnnualFestivalsRoute) { launchSingleTop = true }
        "notif_studio" -> if (policy.hasFeature(AppFeatureKey.NOTIFICATIONS_STUDIO)) navController.navigate(NotificationStudioRoute()) { launchSingleTop = true }
        "glossary" -> if (policy.hasFeature(AppFeatureKey.GLOSSARY_DICTIONARY)) onOpenGlossary()
        "locations" -> if (policy.canAccessPage(AppPageKey.LOCATIONS)) navController.navigate(LocationsRoute) { launchSingleTop = true }
        "settings" -> navController.navigate(SettingsRoute) { launchSingleTop = true }
        "profile" -> navController.navigate(ProfileRoute) { launchSingleTop = true }
        "about" -> if (policy.canAccessPage(AppPageKey.ABOUT)) navController.navigate(AboutRoute) { launchSingleTop = true }
        "admin_panel" -> if (policy.isAdmin) navController.navigate(AdminPanelRoute) { launchSingleTop = true }
    }
}

private fun routeForLandingPage(page: AppPageKey): Any = when (page) {
    AppPageKey.EVENTS_TIMELINE -> EventsTimelineRoute
    AppPageKey.HOME -> HomeRoute
    AppPageKey.DAILY_PANCHANGA -> PanchangaRoute
    AppPageKey.CALENDAR -> CalendarRoute
    AppPageKey.HORA -> HoraRoute
    AppPageKey.TODAY_SCHEDULE -> TodayScheduleRoute
    AppPageKey.AGNIHOTRA -> AgnihotraRoute()
    AppPageKey.PLANETARY_POSITIONS -> PlanetaryPositionsRoute
    AppPageKey.NAVTATA -> NavtaraRoute()
    AppPageKey.KUNDLI -> KundliRoute(openGunaMilan = false)
    AppPageKey.GUNA_MILAN -> KundliRoute(openGunaMilan = true)
    AppPageKey.SWARA_YOGA -> SwaraYogaRoute(openCsvTable = false)
    AppPageKey.TATTVA -> TattvaRoute
    AppPageKey.NAVAGRAHA_MANTRAS -> NavagrahaMantrasRoute
    AppPageKey.ANNUAL_FESTIVALS -> AnnualFestivalsRoute
    AppPageKey.LOCATIONS -> LocationsRoute
    AppPageKey.SETTINGS -> SettingsRoute
    AppPageKey.ABOUT -> AboutRoute
}

fun NavHostController.navigateTopLevel(route: Any) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

fun androidx.navigation.NavDestination?.isTopLevelRoute(route: Any): Boolean =
    this?.hasRoute(route::class) == true

@Composable
private fun RequirePageAccess(
    allowed: Boolean,
    navController: NavHostController,
    fallbackRoute: Any,
    content: @Composable () -> Unit
) {
    if (allowed) {
        content()
    } else {
        LaunchedEffect(fallbackRoute) {
            navController.navigate(fallbackRoute) {
                popUpTo(navController.graph.findStartDestination().id) {
                    inclusive = false
                }
                launchSingleTop = true
            }
        }
    }
}

@Composable
fun PanchangaNavHost(
    navController: NavHostController,
    onNotificationsChanged: () -> Unit,
    onOpenGlobalSearch: () -> Unit = {},
    onSignOut: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val policy = LocalAccessPolicy.current
    val landingRoute = routeForLandingPage(policy.defaultLandingPage())

    NavHost(
        navController = navController,
        startDestination = landingRoute,
        modifier = modifier
    ) {
        composable<EventsTimelineRoute> {
            RequirePageAccess(
                allowed = policy.canAccessPage(AppPageKey.EVENTS_TIMELINE) || policy.allowedPages.isEmpty(),
                navController = navController,
                fallbackRoute = landingRoute
            ) {
                EventsTimelineScreen(
                    onOpenLocations = {
                        if (policy.canAccessPage(AppPageKey.LOCATIONS)) {
                            navController.navigate(LocationsRoute)
                        }
                    },
                    onOpenSettings = {
                        navController.navigate(SettingsRoute)
                    },
                    onOpenAdminPanel = {
                        if (policy.isAdmin) {
                            navController.navigate(AdminPanelRoute)
                        }
                    },
                    onOpenProfile = {
                        navController.navigate(ProfileRoute)
                    }
                )
            }
        }

        composable<HomeRoute> {
            RequirePageAccess(
                allowed = policy.canAccessPage(AppPageKey.HOME),
                navController = navController,
                fallbackRoute = landingRoute
            ) {
                HomeScreen(
                    onOpenDailyPanchanga = { navController.navigateTopLevel(PanchangaRoute) },
                    onOpenHora = { navController.navigateTopLevel(HoraRoute) },
                    onOpenSwaraYoga = { navController.navigate(SwaraYogaRoute(openCsvTable = false)) },
                    onOpenSwaraCsvTable = { navController.navigate(SwaraYogaRoute(openCsvTable = true)) },
                    onOpenCalendar = { navController.navigate(CalendarRoute) },
                    onOpenExplore = { navController.navigateTopLevel(MoreRoute) },
                    onOpenGlobalSearch = onOpenGlobalSearch,
                    onOpenPlanetaryPositions = { navController.navigate(PlanetaryPositionsRoute) },
                    onOpenLocations = { navController.navigate(LocationsRoute) },
                    onOpenTodaySchedule = { navController.navigate(TodayScheduleRoute) },
                    onOpenAgnihotra = { navController.navigate(AgnihotraRoute()) },
                    onOpenKundli = { navController.navigate(KundliRoute(openGunaMilan = false)) },
                    onOpenGunaMilan = { navController.navigate(KundliRoute(openGunaMilan = true)) },
                    onOpenNavagrahaMantras = { navController.navigate(NavagrahaMantrasRoute) },
                    onOpenNavtara = { navController.navigate(NavtaraRoute()) },
                    onOpenTattva = { navController.navigate(TattvaRoute) },
                    onOpenAnnualFestivals = { navController.navigate(AnnualFestivalsRoute) },
                    onOpenNotificationStudio = { navController.navigate(NotificationStudioRoute()) },
                    onOpenSettings = { navController.navigate(SettingsRoute) },
                    onOpenAdminPanel = {
                        if (policy.isAdmin) navController.navigate(AdminPanelRoute)
                    },
                    onOpenProfile = {
                        navController.navigate(ProfileRoute)
                    }
                )
            }
        }

        composable<PanchangaRoute> {
            RequirePageAccess(
                allowed = policy.canAccessPage(AppPageKey.DAILY_PANCHANGA),
                navController = navController,
                fallbackRoute = landingRoute
            ) {
                DailyPanchangaScreen(
                    onOpenLocations = {
                        if (policy.canAccessPage(AppPageKey.LOCATIONS)) {
                            navController.navigate(LocationsRoute)
                        }
                    },
                    onOpenGlobalSearch = onOpenGlobalSearch,
                    onOpenCalendar = {
                        if (policy.canAccessPage(AppPageKey.CALENDAR)) {
                            navController.navigate(CalendarRoute)
                        }
                    },
                    onOpenAnnualFestivals = {
                        if (policy.canAccessPage(AppPageKey.ANNUAL_FESTIVALS)) {
                            navController.navigate(AnnualFestivalsRoute)
                        }
                    }
                )
            }
        }

        composable<CalendarRoute> {
            RequirePageAccess(
                allowed = policy.canAccessPage(AppPageKey.CALENDAR),
                navController = navController,
                fallbackRoute = landingRoute
            ) {
                HinduCalendarScreen(
                    onOpenDailyPanchanga = {
                        if (policy.canAccessPage(AppPageKey.DAILY_PANCHANGA)) {
                            navController.navigateTopLevel(PanchangaRoute)
                        }
                    },
                    onOpenAnnualFestivals = {
                        if (policy.canAccessPage(AppPageKey.ANNUAL_FESTIVALS)) {
                            navController.navigate(AnnualFestivalsRoute)
                        }
                    },
                    onOpenNotificationStudio = {
                        if (policy.hasFeature(AppFeatureKey.NOTIFICATIONS_STUDIO)) {
                            navController.navigate(NotificationStudioRoute())
                        }
                    }
                )
            }
        }

        composable<HoraRoute> {
            RequirePageAccess(
                allowed = policy.canAccessPage(AppPageKey.HORA),
                navController = navController,
                fallbackRoute = landingRoute
            ) {
                HoraScreen(
                    onOpenLocations = {
                        if (policy.canAccessPage(AppPageKey.LOCATIONS)) {
                            navController.navigate(LocationsRoute)
                        }
                    },
                    onOpenNotificationStudio = {
                        if (policy.hasFeature(AppFeatureKey.NOTIFICATIONS_STUDIO)) {
                            navController.navigate(NotificationStudioRoute(VedicAlertEventType.PLANETARY_HORA.name))
                        }
                    },
                    onOpenGlobalSearch = onOpenGlobalSearch,
                    onOpenSwaraYoga = {
                        if (policy.canAccessPage(AppPageKey.SWARA_YOGA)) {
                            navController.navigate(SwaraYogaRoute(openCsvTable = false))
                        }
                    },
                    onOpenTattva = {
                        if (policy.canAccessPage(AppPageKey.TATTVA)) {
                            navController.navigate(TattvaRoute)
                        }
                    },
                    onOpenTodaySchedule = {
                        if (policy.canAccessPage(AppPageKey.TODAY_SCHEDULE)) {
                            navController.navigate(TodayScheduleRoute)
                        }
                    },
                    onOpenAgnihotra = {
                        if (policy.canAccessPage(AppPageKey.AGNIHOTRA)) {
                            navController.navigate(AgnihotraRoute())
                        }
                    }
                )
            }
        }

        composable<MoreRoute> {
            MoreHubScreen(
                onOpenGlobalSearch = onOpenGlobalSearch,
                onOpenCalendar = { navController.navigate(CalendarRoute) },
                onOpenDailyPanchanga = { navController.navigateTopLevel(PanchangaRoute) },
                onOpenHora = { navController.navigateTopLevel(HoraRoute) },
                onOpenTodaySchedule = { navController.navigate(TodayScheduleRoute) },
                onOpenAgnihotra = { navController.navigate(AgnihotraRoute(openKnowledgeTab = false)) },
                onOpenAgnihotraKnowledge = { navController.navigate(AgnihotraRoute(openKnowledgeTab = true)) },
                onOpenKundli = { navController.navigate(KundliRoute(openGunaMilan = false)) },
                onOpenGunaMilan = { navController.navigate(KundliRoute(openGunaMilan = true)) },
                onOpenNavagrahaMantras = { navController.navigate(NavagrahaMantrasRoute) },
                onOpenNavtara = { navController.navigate(NavtaraRoute()) },
                onOpenTattva = { navController.navigate(TattvaRoute) },
                onOpenAnnualFestivals = { navController.navigate(AnnualFestivalsRoute) },
                onOpenSwaraYoga = { navController.navigate(SwaraYogaRoute(openCsvTable = false)) },
                onOpenSwaraCsvTable = { navController.navigate(SwaraYogaRoute(openCsvTable = true)) },
                onOpenPlanetaryPositions = { navController.navigate(PlanetaryPositionsRoute) },
                onOpenLocations = { navController.navigate(LocationsRoute) },
                onOpenNotificationStudio = { navController.navigate(NotificationStudioRoute()) },
                onOpenSettings = { navController.navigate(SettingsRoute) },
                onOpenAbout = { navController.navigate(AboutRoute) },
                onOpenAdminPanel = {
                    if (policy.isAdmin) navController.navigate(AdminPanelRoute)
                },
                onOpenProfile = { navController.navigate(ProfileRoute) },
                onSignOut = onSignOut
            )
        }

        composable<TodayScheduleRoute> {
            RequirePageAccess(
                allowed = policy.canAccessPage(AppPageKey.TODAY_SCHEDULE),
                navController = navController,
                fallbackRoute = landingRoute
            ) {
                TodayScheduleScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onOpenNotificationStudio = {
                        if (policy.hasFeature(AppFeatureKey.NOTIFICATIONS_STUDIO)) {
                            navController.navigate(NotificationStudioRoute())
                        }
                    }
                )
            }
        }

        composable<AgnihotraRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<AgnihotraRoute>()
            RequirePageAccess(
                allowed = policy.canAccessPage(AppPageKey.AGNIHOTRA),
                navController = navController,
                fallbackRoute = landingRoute
            ) {
                AgnihotraScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onOpenLocations = {
                        if (policy.canAccessPage(AppPageKey.LOCATIONS)) {
                            navController.navigate(LocationsRoute)
                        }
                    },
                    onOpenNotificationStudio = {
                        if (policy.hasFeature(AppFeatureKey.NOTIFICATIONS_STUDIO)) {
                            navController.navigate(NotificationStudioRoute())
                        }
                    },
                    initialOpenKnowledgeTab = route.openKnowledgeTab,
                    initialKnowledgeCategoryKey = route.knowledgeCategoryKey
                )
            }
        }

        composable<KundliRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<KundliRoute>()
            val requiredPage = if (route.openGunaMilan) AppPageKey.GUNA_MILAN else AppPageKey.KUNDLI
            RequirePageAccess(
                allowed = policy.canAccessPage(requiredPage) ||
                    policy.canAccessPage(AppPageKey.KUNDLI) ||
                    policy.canAccessPage(AppPageKey.GUNA_MILAN),
                navController = navController,
                fallbackRoute = landingRoute
            ) {
                val initialTab = if (route.openGunaMilan || !policy.canAccessPage(AppPageKey.KUNDLI)) {
                    KundliTab.GUNA_MILAN
                } else {
                    KundliTab.CHARTS
                }
                KundliScreen(
                    onNavigateBack = { navController.popBackStack() },
                    initialTab = initialTab
                )
            }
        }

        composable<NavagrahaMantrasRoute> {
            RequirePageAccess(
                allowed = policy.canAccessPage(AppPageKey.NAVAGRAHA_MANTRAS),
                navController = navController,
                fallbackRoute = landingRoute
            ) {
                NavagrahaMantrasScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable<NavtaraRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<NavtaraRoute>()
            val isTopTab = visibleTopLevelTabs(policy).any { it.route is NavtaraRoute }
            RequirePageAccess(
                allowed = policy.canAccessPage(AppPageKey.NAVTATA),
                navController = navController,
                fallbackRoute = landingRoute
            ) {
                NavtaraScreen(
                    onNavigateBack = { navController.popBackStack() },
                    showBackButton = !isTopTab && navController.previousBackStackEntry != null,
                    openFeedbackPromptOnStart = route.openFeedbackPrompt
                )
            }
        }

        composable<TattvaRoute> {
            RequirePageAccess(
                allowed = policy.canAccessPage(AppPageKey.TATTVA),
                navController = navController,
                fallbackRoute = landingRoute
            ) {
                TattvaScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onOpenNotificationStudio = {
                        if (policy.hasFeature(AppFeatureKey.NOTIFICATIONS_STUDIO)) {
                            navController.navigate(NotificationStudioRoute(VedicAlertEventType.HORA_SUB_TATTVA.name))
                        }
                    },
                    onOpenLocations = {
                        if (policy.canAccessPage(AppPageKey.LOCATIONS)) {
                            navController.navigate(LocationsRoute)
                        }
                    }
                )
            }
        }

        composable<AnnualFestivalsRoute> {
            RequirePageAccess(
                allowed = policy.canAccessPage(AppPageKey.ANNUAL_FESTIVALS),
                navController = navController,
                fallbackRoute = landingRoute
            ) {
                AnnualFestivalsScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onOpenNotificationStudio = {
                        if (policy.hasFeature(AppFeatureKey.NOTIFICATIONS_STUDIO)) {
                            navController.navigate(NotificationStudioRoute(VedicAlertEventType.VRAT_OBSERVANCE.name))
                        }
                    }
                )
            }
        }

        composable<SwaraYogaRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<SwaraYogaRoute>()
            val isTopTab = visibleTopLevelTabs(policy).any { it.route is SwaraYogaRoute }
            RequirePageAccess(
                allowed = policy.canAccessPage(AppPageKey.SWARA_YOGA),
                navController = navController,
                fallbackRoute = landingRoute
            ) {
                SwaraYogaScreen(
                    onNavigateBack = { navController.popBackStack() },
                    showBackButton = !isTopTab && navController.previousBackStackEntry != null,
                    onOpenNotificationStudio = {
                        if (policy.hasFeature(AppFeatureKey.NOTIFICATIONS_STUDIO)) {
                            navController.navigate(NotificationStudioRoute(VedicAlertEventType.SWARA_SUNRISE_NADI.name))
                        }
                    },
                    initialTab = if (route.openCsvTable) SwaraTabType.CSV_TABLE else null,
                    openCalendarSyncOnStart = route.openCalendarSync
                )
            }
        }

        composable<PlanetaryPositionsRoute> {
            RequirePageAccess(
                allowed = policy.canAccessPage(AppPageKey.PLANETARY_POSITIONS),
                navController = navController,
                fallbackRoute = landingRoute
            ) {
                PlanetaryPositionsScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable<LocationsRoute> {
            RequirePageAccess(
                allowed = policy.canAccessPage(AppPageKey.LOCATIONS),
                navController = navController,
                fallbackRoute = landingRoute
            ) {
                LocationManagerScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable<NotificationStudioRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<NotificationStudioRoute>()
            RequirePageAccess(
                allowed = policy.hasFeature(AppFeatureKey.NOTIFICATIONS_STUDIO),
                navController = navController,
                fallbackRoute = landingRoute
            ) {
                NotificationStudioScreen(
                    onNavigateBack = { navController.popBackStack() },
                    focusEventTypeName = route.focusEventTypeName
                )
            }
        }

        composable<SettingsRoute> {
            SettingsScreen(
                onNavigateBack = {
                    if (!navController.popBackStack()) {
                        navController.navigateTopLevel(landingRoute)
                    }
                },
                onNotificationsChanged = onNotificationsChanged,
                onOpenNotificationStudio = {
                    if (policy.hasFeature(AppFeatureKey.NOTIFICATIONS_STUDIO)) {
                        navController.navigate(NotificationStudioRoute())
                    }
                },
                onOpenAdminPanel = {
                    if (policy.isAdmin) navController.navigate(AdminPanelRoute)
                },
                onOpenProfile = { navController.navigate(ProfileRoute) },
                onSignOut = onSignOut
            )
        }

        composable<ProfileRoute> {
            ProfileScreen(
                onNavigateBack = { navController.popBackStack() },
                onSignOut = onSignOut,
                onOpenSettings = { navController.navigate(SettingsRoute) },
                onOpenNavtara = {
                    if (policy.canAccessPage(AppPageKey.NAVTATA)) {
                        navController.navigate(NavtaraRoute())
                    }
                }
            )
        }

        composable<AboutRoute> {
            RequirePageAccess(
                allowed = policy.canAccessPage(AppPageKey.ABOUT),
                navController = navController,
                fallbackRoute = landingRoute
            ) {
                AboutScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable<AdminPanelRoute> {
            RequirePageAccess(
                allowed = policy.isAdmin,
                navController = navController,
                fallbackRoute = landingRoute
            ) {
                AdminPanelScreen(onNavigateBack = { navController.popBackStack() })
            }
        }
    }
}

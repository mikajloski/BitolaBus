package mk.bitola.bus.ui

import mk.bitola.bus.R
import androidx.compose.ui.res.stringResource
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Signpost
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.delay

private data class Tab(val route: String, @StringRes val label: Int, val icon: ImageVector)

private val tabs = listOf(
    Tab("map", R.string.tab_map, Icons.Default.Map),
    Tab("lines", R.string.tab_lines, Icons.Default.Route),
    Tab("stops", R.string.tab_stops, Icons.Default.Signpost),
)

private const val POLL_MS = 5_000L

@Composable
fun App(
    vm: AppViewModel = viewModel(),
    openStopId: String? = null,
    onOpenStopHandled: () -> Unit = {},
) {
    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route

    // Opened from the home-screen widget: jump straight to that stop.
    LaunchedEffect(openStopId) {
        val id = openStopId ?: return@LaunchedEffect
        nav.navigate("stop/$id") { launchSingleTop = true }
        onOpenStopHandled()
    }

    // Poll live buses only while the app is visible.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                vm.refreshBuses()
                delay(POLL_MS)
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Ink)) {
        // The map lives *under* the NavHost instead of inside it, so switching tabs no longer
        // destroys and rebuilds it (style, tiles, layers). Other screens are opaque and cover it.
        MapScreen(
            vm,
            onOpenLine = { nav.navigate("line/$it") },
            onOpenStop = { nav.navigate("stop/$it") },
            visible = route == null || route == "map",
        )

        NavHost(
            navController = nav,
            startDestination = "map",
            modifier = Modifier.fillMaxSize(),
            enterTransition = { fadeIn(tween(200)) },
            exitTransition = { fadeOut(tween(200)) },
            popEnterTransition = { fadeIn(tween(200)) },
            popExitTransition = { fadeOut(tween(200)) },
        ) {
            composable("map") { /* transparent: the persistent MapScreen underneath shows through */ }
            composable("lines") { LinesScreen(vm, onOpen = { nav.navigate("line/$it") }) }
            composable("stops") { StopsScreen(vm, onOpen = { nav.navigate("stop/$it") }) }
            composable("line/{id}") { entry ->
                LineDetailScreen(
                    vm, entry.arguments?.getString("id").orEmpty(),
                    back = { nav.popBackStack() },
                    onStop = { nav.navigate("stop/$it") },
                    onShowOnMap = { line ->
                        vm.selectOnly(line)
                        nav.goToMap()
                    },
                )
            }
            composable("stop/{id}") { entry ->
                StopDetailScreen(
                    vm, entry.arguments?.getString("id").orEmpty(),
                    back = { nav.popBackStack() },
                    onShowOnMap = { stopId ->
                        vm.focusStopOnMap(stopId)
                        nav.goToMap()
                    },
                )
            }
        }

        AnimatedVisibility(
            visible = tabs.any { it.route == route },
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            FloatingNav(
                current = route,
                onSelect = { r ->
                    nav.navigate(r) {
                        popUpTo("map") { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
            )
        }
    }
}

private fun NavHostController.goToMap() = navigate("map") {
    popUpTo("map") { saveState = true }
    launchSingleTop = true
}

@Composable
private fun FloatingNav(current: String?, onSelect: (String) -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .navigationBarsPadding()
            .padding(bottom = 14.dp)
            .shadow(24.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .glass(shape, NavFill)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEach { t ->
            val selected = current == t.route
            val bg by animateColorAsState(if (selected) Mint else Color.Transparent, label = "nav-bg")
            val fg by animateColorAsState(
                if (selected) Ink else MaterialTheme.colorScheme.onSurfaceVariant,
                label = "nav-fg",
            )
            Row(
                Modifier
                    .background(bg, shape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onSelect(t.route) }
                    .padding(horizontal = if (selected) 18.dp else 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(t.icon, contentDescription = stringResource(t.label), tint = fg, modifier = Modifier.size(22.dp))
                AnimatedVisibility(
                    visible = selected,
                    enter = expandHorizontally() + fadeIn(),
                    exit = shrinkHorizontally() + fadeOut(),
                ) {
                    Text(
                        stringResource(t.label),
                        color = fg,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }
}

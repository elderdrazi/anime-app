package com.kumo.anime.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.People
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kumo.anime.Graph
import com.kumo.anime.MainActivity
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.statusBarsPadding
import com.kumo.anime.data.Kind
import com.kumo.anime.data.Section
import com.kumo.anime.ui.screens.MangaDetailScreen
import com.kumo.anime.ui.screens.MangaDiscoverScreen
import com.kumo.anime.data.AniListSync
import com.kumo.anime.data.Progression
import com.kumo.anime.data.rankFor
import com.kumo.anime.ui.screens.AchievementsScreen
import com.kumo.anime.data.Session
import com.kumo.anime.data.Tour
import com.kumo.anime.data.UpdateState
import com.kumo.anime.data.Updater
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Close
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.IconButton
import androidx.compose.ui.platform.LocalContext
import com.kumo.anime.ui.theme.Surface2
import com.kumo.anime.ui.screens.AccountScreen
import com.kumo.anime.ui.screens.CredentialsDialog
import com.kumo.anime.ui.screens.AnimeDetailScreen
import com.kumo.anime.ui.screens.DescribeScreen
import com.kumo.anime.ui.screens.DiscoverScreen
import com.kumo.anime.ui.screens.FriendsScreen
import com.kumo.anime.ui.screens.InboxScreen
import com.kumo.anime.ui.screens.LibraryScreen
import com.kumo.anime.ui.screens.ProfileScreen
import com.kumo.anime.ui.theme.Accent
import com.kumo.anime.ui.theme.Bg
import com.kumo.anime.ui.theme.Hairline
import com.kumo.anime.ui.theme.TextDim
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@Composable
fun KumoRoot(pending: StateFlow<Intent?>, onHandled: () -> Unit) {
    val session by Graph.social.session.collectAsStateWithLifecycle()
    when (val s = session) {
        Session.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("kumo", style = MaterialTheme.typography.displaySmall, color = Accent)
        }
        Session.NeedsUsername -> UsernameScreen()
        is Session.Failed -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyState("Can't connect", s.message) {
                Button(onClick = { Graph.social.start() }) { Text("Try again") }
            }
        }
        Session.Disabled, is Session.Ready -> {
            // Someone who has just made their account is walked through the app before landing in it.
            val touring by Tour.showing.collectAsStateWithLifecycle()
            if (touring) TourScreen(onDone = { Tour.finish() }) else MainScaffold(pending, onHandled)
        }
    }
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("discover", "Discover", Icons.Outlined.Explore),
    Tab("library", "My list", Icons.Outlined.Bookmarks),
    Tab("friends", "Friends", Icons.Outlined.People),
    Tab("inbox", "Inbox", Icons.Outlined.Notifications),
    Tab("me", "Profile", Icons.Outlined.Person),
)

@Composable
private fun MainScaffold(pending: StateFlow<Intent?>, onHandled: () -> Unit) {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val social = Graph.social
    val notices by social.notices.collectAsStateWithLifecycle()
    val unread = notices.count { !it.read }
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBar = tabs.any { it.route == route }
    val update by Updater.state.collectAsStateWithLifecycle()
    val updateReady = update is UpdateState.Available || update is UpdateState.Downloading
    LaunchedEffect(Unit) { Updater.check() }
    // With AniList connected, pick up anything logged there since the app was last open.
    val session by social.session.collectAsStateWithLifecycle()
    val signedInAs = (session as? Session.Ready)?.me?.uid
    LaunchedEffect(signedInAs) { if (signedInAs != null) AniListSync.syncNow(minGap = 10 * 60 * 1000L) }
    // Announce achievements and level-ups as they happen. "View" opens the full list.
    LaunchedEffect(signedInAs) {
        val uid = signedInAs ?: return@LaunchedEffect
        Progression.news.collect { news ->
            val first = news.unlocked.firstOrNull()
            val message = when {
                news.unlocked.size > 1 -> "${news.unlocked.size} achievements unlocked" + (news.level?.let { " · Level $it" } ?: "")
                first != null -> "Achievement unlocked: ${first.title} · +${first.tier.xp} XP" + (news.level?.let { " · Level $it" } ?: "")
                news.level != null -> "Level up! You're now level ${news.level}, ${rankFor(news.level)}."
                else -> return@collect
            }
            // Launched separately so one message waiting on screen doesn't hold up the next.
            launch {
                val tapped = snackbar.showSnackbar(message, actionLabel = "View", duration = SnackbarDuration.Short)
                if (tapped == SnackbarResult.ActionPerformed) nav.navigate("achievements/$uid")
            }
        }
    }
    // The version whose banner was closed. It stays closed until the app is next opened.
    var bannerHidden by rememberSaveable { mutableStateOf<String?>(null) }
    var discoverTaps by remember { mutableIntStateOf(0) }
    val kind by Section.kind.collectAsStateWithLifecycle()

    // Ask for notification permission once the account exists (Android 13+).
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(social.enabled) {
        if (social.enabled && Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    // Deep links (kumo://u/name) and notification taps.
    val intent by pending.collectAsStateWithLifecycle()
    LaunchedEffect(intent) {
        val i = intent ?: return@LaunchedEffect
        val data = i.data
        if (i.getStringExtra(MainActivity.EXTRA_OPEN) == MainActivity.OPEN_INBOX) {
            nav.goTab("inbox")
        } else if (i.getStringExtra(MainActivity.EXTRA_OPEN) == MainActivity.OPEN_PROFILE) {
            // From the "new version" notification: the Update button lives on Profile.
            nav.goTab("me")
        } else if (i.getStringExtra(MainActivity.EXTRA_OPEN) == MainActivity.OPEN_ANIME) {
            // From a "new episode" notification: straight to that show.
            val id = i.getIntExtra(MainActivity.EXTRA_ID, 0)
            if (id > 0) nav.navigate("anime/$id")
        } else if (data?.scheme == "kumo" && data.host == "u" && social.enabled) {
            val name = data.lastPathSegment
            val profile = name?.let { runCatching { social.findUser(it) }.getOrNull() }
            if (profile != null) nav.navigate("user/${profile.uid}") else snackbar.showSnackbar("Couldn't find @$name")
        }
        onHandled()
    }

    CompositionLocalProvider(LocalSnackbar provides snackbar) {
        Scaffold(
            containerColor = Bg,
            contentWindowInsets = WindowInsets(0),
            snackbarHost = { SnackbarHost(snackbar) },
            // The Anime / Manga slider sits above every tab. Each half has its own Discover, lists and profile view.
            topBar = {
                if (showBar) {
                    Box(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 8.dp), contentAlignment = Alignment.Center) {
                        ModeSwitch()
                    }
                }
            },
            bottomBar = {
                if (showBar) {
                    Column {
                        // Profile already shows the update card, so the banner covers the other tabs.
                        if (route != "me") UpdateBanner(update, bannerHidden) { bannerHidden = it }
                        HorizontalDivider(color = Hairline, thickness = 0.5.dp)
                        NavigationBar(containerColor = Bg, tonalElevation = 0.dp) {
                            tabs.forEach { tab ->
                                NavigationBarItem(
                                    selected = route == tab.route,
                                    onClick = {
                                        // Tapping Discover while it's showing refreshes it and goes back to the top.
                                        if (tab.route == "discover" && route == "discover") discoverTaps++ else nav.goTab(tab.route)
                                    },
                                    icon = {
                                        if (tab.route == "inbox" && unread > 0) {
                                            BadgedBox(badge = { Badge(containerColor = Accent) { Text("$unread") } }) {
                                                Icon(tab.icon, tab.label)
                                            }
                                        } else if (tab.route == "me" && updateReady) {
                                            // A dot on Profile says a new version is waiting there.
                                            BadgedBox(badge = { Badge(containerColor = Accent) }) {
                                                Icon(tab.icon, "${tab.label}, update available")
                                            }
                                        } else {
                                            Icon(tab.icon, tab.label)
                                        }
                                    },
                                    label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = Accent,
                                        selectedTextColor = Accent,
                                        unselectedIconColor = TextDim,
                                        unselectedTextColor = TextDim,
                                        indicatorColor = Bg,
                                    ),
                                )
                            }
                        }
                    }
                }
            },
        ) { inner ->
            // Marking the bars' space as used keeps the screens from leaving a second gap for the status bar.
            NavHost(nav, startDestination = "discover", modifier = Modifier.padding(inner).consumeWindowInsets(inner)) {
                val openAnime: (Int) -> Unit = { nav.navigate("anime/$it") }
                val openManga: (Int) -> Unit = { nav.navigate("manga/$it") }
                val openUser: (String) -> Unit = { nav.navigate("user/$it") }
                composable("discover") {
                    if (kind == Kind.MANGA) MangaDiscoverScreen(onOpen = openManga, reselected = discoverTaps)
                    else DiscoverScreen(
                        onOpen = openAnime, reselected = discoverTaps,
                        onDescribe = { nav.navigate("describe?q=${Uri.encode(it.trim())}") },
                    )
                }
                composable("library") { LibraryScreen(onOpen = openAnime, onOpenManga = openManga) }
                composable("friends") { FriendsScreen(onOpenUser = openUser) }
                composable("inbox") { InboxScreen(onOpen = openAnime, onOpenUser = openUser, onOpenManga = openManga) }
                val openAchievements: (String) -> Unit = { nav.navigate("achievements/$it") }
                composable("me") {
                    AccountScreen(onOpen = openAnime, onOpenUser = openUser, onAchievements = openAchievements, onOpenManga = openManga)
                }
                composable("manga/{id}", listOf(navArgument("id") { type = NavType.IntType })) {
                    MangaDetailScreen(id = it.arguments!!.getInt("id"), onBack = { nav.popBackStack() }, onOpenUser = openUser)
                }
                composable("describe?q={q}", listOf(navArgument("q") { type = NavType.StringType; defaultValue = "" })) {
                    DescribeScreen(initial = it.arguments?.getString("q").orEmpty(), onBack = { nav.popBackStack() }, onOpen = openAnime)
                }
                composable("achievements/{uid}") {
                    AchievementsScreen(uid = it.arguments!!.getString("uid")!!, onBack = { nav.popBackStack() })
                }
                composable("anime/{id}", listOf(navArgument("id") { type = NavType.IntType })) {
                    AnimeDetailScreen(
                        id = it.arguments!!.getInt("id"),
                        onBack = { nav.popBackStack() },
                        onOpenUser = openUser,
                    )
                }
                composable("user/{uid}") {
                    ProfileScreen(
                        uid = it.arguments!!.getString("uid")!!,
                        onBack = { nav.popBackStack() },
                        onOpen = openAnime,
                        onAchievements = openAchievements,
                        onOpenManga = openManga,
                    )
                }
            }
        }
    }
}

/** A strip above the tab bar on every tab while a newer version is waiting. */
@Composable
private fun UpdateBanner(state: UpdateState, hidden: String?, onHide: (String) -> Unit) {
    val update = when (state) {
        is UpdateState.Available -> state
        is UpdateState.Downloading -> state.update
        is UpdateState.Failed -> state.update
        else -> null
    } ?: return
    val downloading = state as? UpdateState.Downloading
    // Closing it hides it, but never mid-download.
    if (hidden == update.version && downloading == null) return
    val ctx = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    Row(
        Modifier.fillMaxWidth().background(Surface2).padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Kumo ${update.version} is out", style = MaterialTheme.typography.labelLarge)
            Text(
                when {
                    downloading != null -> "Downloading… ${(downloading.fraction * 100).toInt()}%"
                    state is UpdateState.Failed -> "The download didn't finish. Try again."
                    else -> "Your list stays as it is."
                },
                style = MaterialTheme.typography.labelSmall, color = TextDim,
            )
        }
        TextButton(onClick = { scope.launch { Updater.install(ctx, update) } }, enabled = downloading == null) {
            Text(if (state is UpdateState.Failed) "Retry" else "Update")
        }
        if (downloading == null) {
            IconButton(onClick = { onHide(update.version) }) {
                Icon(Icons.Outlined.Close, "Hide until next time", tint = TextDim, modifier = Modifier.size(18.dp))
            }
        }
    }
}

private fun NavHostController.goTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
private fun UsernameScreen() {
    var name by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var signingIn by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(
        Modifier.fillMaxSize().padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("kumo", style = MaterialTheme.typography.displaySmall, color = Accent)
        Spacer(Modifier.height(8.dp))
        Text(
            "Share what you've watched, and pick what's next together.",
            style = MaterialTheme.typography.bodyLarge,
            color = TextDim,
        )
        Spacer(Modifier.height(40.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it; error = null },
            label = { Text("Username") },
            prefix = { Text("@") },
            singleLine = true,
            isError = error != null,
            supportingText = { Text(error ?: "This is how friends find you") },
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = Hairline),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = {
                if (busy) return@Button
                busy = true
                scope.launch {
                    try {
                        Graph.social.claimUsername(name)
                    } catch (e: Exception) {
                        error = e.message ?: "Something went wrong. Try again."
                    }
                    busy = false
                }
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            else Text("Continue")
        }
        LegalLinks(Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp), lead = "By continuing you agree to the")
        Spacer(Modifier.height(4.dp))
        TextButton(onClick = { signingIn = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("I already have an account")
        }
    }
    if (signingIn) {
        CredentialsDialog(
            title = "Sign in",
            blurb = "Use the email and password you added to your Kumo account.",
            confirm = "Sign in",
            onDismiss = { signingIn = false },
            onForgot = { Graph.social.sendPasswordReset(it) },
            onSubmit = { e, p -> Graph.social.signIn(e, p) },
        )
    }
}

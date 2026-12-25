package com.example.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Diversity3
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.Workspaces
import androidx.compose.material.icons.rounded.Diversity3
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.model.AccountRole
import com.example.data.model.UserProfile
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.NexusRepository
import com.example.ui.components.EmptyStateCard
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.MentorPendingScreen
import com.example.ui.screens.MentorProfileScreen
import com.example.ui.screens.MentorRequestsScreen
import com.example.ui.screens.MentorsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RoleSetupScreen
import com.example.ui.screens.WorkspaceScreen
import com.example.ui.theme.NexusTheme
import com.example.ui.viewmodel.NexusViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

private object NexusRoute {
    // Student tabs: Explore, Workspace, Mentors, Profile
    const val STUDENT_EXPLORE = "student_explore"
    const val STUDENT_WORKSPACE = "student_workspace"
    const val STUDENT_MENTORS = "student_mentors"
    const val STUDENT_PROFILE = "student_profile"

    // Mentor tabs: Requests, Teams, Profile
    const val MENTOR_REQUESTS = "mentor_requests"
    const val MENTOR_TEAMS = "mentor_teams"
    const val MENTOR_PROFILE = "mentor_profile"
}

private data class TopLevelTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val STUDENT_TABS = listOf(
    TopLevelTab(
        route = NexusRoute.STUDENT_EXPLORE,
        label = "Explore",
        selectedIcon = Icons.Rounded.Explore,
        unselectedIcon = Icons.Outlined.Explore
    ),
    TopLevelTab(
        route = NexusRoute.STUDENT_WORKSPACE,
        label = "Workspace",
        selectedIcon = Icons.Rounded.Workspaces,
        unselectedIcon = Icons.Outlined.Workspaces
    ),
    TopLevelTab(
        route = NexusRoute.STUDENT_MENTORS,
        label = "Mentors",
        selectedIcon = Icons.Rounded.Diversity3,
        unselectedIcon = Icons.Outlined.Diversity3
    ),
    TopLevelTab(
        route = NexusRoute.STUDENT_PROFILE,
        label = "Profile",
        selectedIcon = Icons.Rounded.Person,
        unselectedIcon = Icons.Outlined.Person
    )
)

private val MENTOR_TABS = listOf(
    TopLevelTab(
        route = NexusRoute.MENTOR_REQUESTS,
        label = "Requests",
        selectedIcon = Icons.Rounded.RateReview,
        unselectedIcon = Icons.Outlined.RateReview
    ),
    TopLevelTab(
        route = NexusRoute.MENTOR_TEAMS,
        label = "Teams",
        selectedIcon = Icons.Rounded.Groups,
        unselectedIcon = Icons.Outlined.Groups
    ),
    TopLevelTab(
        route = NexusRoute.MENTOR_PROFILE,
        label = "Profile",
        selectedIcon = Icons.Rounded.Person,
        unselectedIcon = Icons.Outlined.Person
    )
)

@Composable
fun AppContent(
    themeMode: ThemeMode,
    onThemeModeChanged: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val authStateFlow = remember { Firebase.auth.authStateFlow() }
    val currentUser by authStateFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = {},
            modifier = modifier
        )
    } else {
        key(user.uid) {
            AuthenticatedNexusApp(
                userId = user.uid,
                displayName = user.displayName.orEmpty(),
                email = user.email,
                isEmailVerified = user.isEmailVerified,
                themeMode = themeMode,
                onThemeModeChanged = onThemeModeChanged,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun AuthenticatedNexusApp(
    userId: String,
    displayName: String,
    email: String?,
    isEmailVerified: Boolean,
    themeMode: ThemeMode,
    onThemeModeChanged: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val appContext = LocalContext.current.applicationContext
    val viewModel: NexusViewModel = viewModel(
        key = userId,
        factory = viewModelFactory {
            initializer {
                NexusViewModel(
                    repository = NexusRepository(appContext),
                    preferencesRepository = UserPreferencesRepository(appContext),
                    currentUserId = userId
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    when (val state = profileState) {
        is UiState.Loading -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator()
                    Text(
                        text = "Loading your account…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NexusTheme.extendedColors.textSecondary
                    )
                }
            }
        }

        is UiState.Error -> {
            ProfileLoadErrorScreen(
                message = state.message,
                onRetry = viewModel::retryLoadProfile,
                modifier = modifier
            )
        }

        is UiState.Success -> {
            val profile = state.data
            when {
                // New user: choose permanent role once.
                profile == null -> {
                    RoleSetupScreen(
                        displayName = displayName,
                        email = email,
                        isEmailVerified = isEmailVerified,
                        isBusy = isBusy,
                        onCreateStudent = viewModel::createStudentProfile,
                        onCreateMentor = viewModel::createMentorProfile,
                        modifier = modifier
                    )
                }

                // Unapproved mentor: ONLY waiting screen until approved in Firebase console.
                profile.isPendingMentor -> {
                    MentorPendingScreen(
                        profile = profile,
                        isBusy = isBusy,
                        snackbarHostState = snackbarHostState,
                        onRefreshStatus = viewModel::refreshProfileStatus,
                        modifier = modifier
                    )
                }

                else -> {
                    ActiveNexusShell(
                        profile = profile,
                        themeMode = themeMode,
                        isBusy = isBusy,
                        snackbarHostState = snackbarHostState,
                        viewModel = viewModel,
                        onThemeModeChanged = onThemeModeChanged,
                        modifier = modifier
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveNexusShell(
    profile: UserProfile,
    themeMode: ThemeMode,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
    viewModel: NexusViewModel,
    onThemeModeChanged: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val accountRole = profile.accountRole
    val tabs = if (accountRole == AccountRole.MENTOR) MENTOR_TABS else STUDENT_TABS
    val startRoute = if (accountRole == AccountRole.MENTOR) NexusRoute.MENTOR_REQUESTS else NexusRoute.STUDENT_EXPLORE
    val ext = NexusTheme.extendedColors

    key(accountRole) {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route ?: startRoute

        fun navigateToTopTab(route: String) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        BoxWithConstraints(modifier = modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .safeDrawingPadding()
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTopTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = ext.textSecondary,
                                    unselectedTextColor = ext.textSecondary
                                ),
                                modifier = Modifier.testTag("nav_rail_${tab.route}")
                            )
                        }
                    }
                }

                Scaffold(
                    modifier = Modifier.weight(1f),
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = ScaffoldDefaults.contentWindowInsets,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    bottomBar = {
                        if (!useRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp
                            ) {
                                tabs.forEach { tab ->
                                    val selected = currentRoute == tab.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateToTopTab(tab.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = ext.textSecondary,
                                            unselectedTextColor = ext.textSecondary
                                        ),
                                        modifier = Modifier.testTag("nav_bar_${tab.route}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = startRoute,
                        enterTransition = { fadeIn() },
                        exitTransition = { fadeOut() },
                        popEnterTransition = { EnterTransition.None + fadeIn() },
                        popExitTransition = { ExitTransition.None + fadeOut() },
                        modifier = Modifier.padding(innerPadding)
                    ) {
                        composable(NexusRoute.STUDENT_EXPLORE) {
                            val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
                            val myApplicationsState by viewModel.myApplicationsState.collectAsStateWithLifecycle()
                            val incomingRequestsState by viewModel.incomingJoinRequestsState.collectAsStateWithLifecycle()
                            ExploreScreen(
                                currentProfile = profile,
                                projectsState = projectsState,
                                myApplicationsState = myApplicationsState,
                                incomingRequestsState = incomingRequestsState,
                                isBusy = isBusy,
                                onRetry = viewModel::retryLoadTeams,
                                onCreateProject = viewModel::createProject,
                                onApplyToProject = viewModel::applyToProject,
                                onWithdrawRequest = viewModel::withdrawJoinRequest,
                                onAcceptRequest = viewModel::acceptJoinRequest,
                                onDeclineRequest = viewModel::declineJoinRequest
                            )
                        }

                        composable(NexusRoute.STUDENT_WORKSPACE) {
                            val myProjectsState by viewModel.myProjectsState.collectAsStateWithLifecycle()
                            val activeProjectId by viewModel.activeWorkspaceProjectId.collectAsStateWithLifecycle()
                            val membersState by viewModel.workspaceMembersState.collectAsStateWithLifecycle()
                            val tasksState by viewModel.workspaceTasksState.collectAsStateWithLifecycle()
                            val messagesState by viewModel.workspaceMessagesState.collectAsStateWithLifecycle()
                            WorkspaceScreen(
                                currentProfile = profile,
                                projectsState = myProjectsState,
                                activeProjectId = activeProjectId,
                                membersState = membersState,
                                tasksState = tasksState,
                                messagesState = messagesState,
                                isBusy = isBusy,
                                readOnlyTasks = false,
                                onSelectProject = viewModel::selectWorkspaceProject,
                                onRetry = viewModel::retryLoadWorkspace,
                                onGoToExplore = { navigateToTopTab(NexusRoute.STUDENT_EXPLORE) },
                                onCreateTask = viewModel::createTask,
                                onUpdateTask = viewModel::updateTask,
                                onDeleteTask = viewModel::deleteTask,
                                onSendMessage = viewModel::sendMessage,
                                onLeaveProject = viewModel::leaveProject,
                                onRemoveMember = viewModel::removeMember,
                                onCloseProject = viewModel::closeProject
                            )
                        }

                        composable(NexusRoute.STUDENT_MENTORS) {
                            val approvedMentorsState by viewModel.approvedMentorsState.collectAsStateWithLifecycle()
                            val myProjectsState by viewModel.myProjectsState.collectAsStateWithLifecycle()
                            val sentRequestsState by viewModel.sentMentorRequestsState.collectAsStateWithLifecycle()
                            MentorsScreen(
                                currentProfile = profile,
                                approvedMentorsState = approvedMentorsState,
                                myProjectsState = myProjectsState,
                                sentRequestsState = sentRequestsState,
                                isBusy = isBusy,
                                onRetry = {
                                    viewModel.retryLoadMentoring()
                                    viewModel.retryLoadWorkspace()
                                },
                                onRequestMentor = viewModel::requestMentor,
                                onWithdrawMentorRequest = viewModel::withdrawMentorRequest
                            )
                        }

                        composable(NexusRoute.STUDENT_PROFILE) {
                            ProfileScreen(
                                profile = profile,
                                themeMode = themeMode,
                                isBusy = isBusy,
                                onUpdateProfile = viewModel::updateStudentProfile,
                                onAddSkill = viewModel::addSkill,
                                onRemoveSkill = viewModel::removeSkill,
                                onThemeModeChanged = onThemeModeChanged
                            )
                        }

                        composable(NexusRoute.MENTOR_REQUESTS) {
                            val incomingMentorRequests by viewModel.incomingMentorRequestsState.collectAsStateWithLifecycle()
                            MentorRequestsScreen(
                                requestsState = incomingMentorRequests,
                                isBusy = isBusy,
                                onRetry = viewModel::retryLoadMentoring,
                                onAccept = viewModel::acceptMentorRequest,
                                onDecline = viewModel::declineMentorRequest,
                                onOpenTeams = { navigateToTopTab(NexusRoute.MENTOR_TEAMS) }
                            )
                        }

                        composable(NexusRoute.MENTOR_TEAMS) {
                            val mentoredProjectsState by viewModel.mentoredProjectsState.collectAsStateWithLifecycle()
                            val activeMentoredId by viewModel.activeMentoredProjectId.collectAsStateWithLifecycle()
                            val membersState by viewModel.mentoredMembersState.collectAsStateWithLifecycle()
                            val tasksState by viewModel.mentoredTasksState.collectAsStateWithLifecycle()
                            val messagesState by viewModel.mentoredMessagesState.collectAsStateWithLifecycle()
                            WorkspaceScreen(
                                currentProfile = profile,
                                projectsState = mentoredProjectsState,
                                activeProjectId = activeMentoredId,
                                membersState = membersState,
                                tasksState = tasksState,
                                messagesState = messagesState,
                                isBusy = isBusy,
                                readOnlyTasks = true,
                                onSelectProject = viewModel::selectMentoredProject,
                                onRetry = viewModel::retryLoadMentoring,
                                onGoToExplore = { navigateToTopTab(NexusRoute.MENTOR_REQUESTS) },
                                onCreateTask = { _, _, _, _, _, _, _, _ -> },
                                onUpdateTask = { _, _, _, _, _, _, _, _, _ -> },
                                onDeleteTask = { _, _ -> },
                                onSendMessage = viewModel::sendMessage,
                                onSendFeedback = viewModel::sendMentorFeedback
                            )
                        }

                        composable(NexusRoute.MENTOR_PROFILE) {
                            MentorProfileScreen(
                                profile = profile,
                                themeMode = themeMode,
                                isBusy = isBusy,
                                onUpdateMentorProfile = viewModel::updateMentorProfile,
                                onThemeModeChanged = onThemeModeChanged
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyTabScreen(
    icon: ImageVector,
    title: String,
    body: String
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        EmptyStateCard(
            icon = icon,
            title = title,
            body = body,
            modifier = Modifier.widthIn(max = 480.dp)
        )
    }
}

@Composable
private fun ProfileLoadErrorScreen(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        EmptyStateCard(
            icon = Icons.Rounded.ErrorOutline,
            title = "Couldn't load account",
            body = message,
            modifier = Modifier.widthIn(max = 480.dp),
            action = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onRetry,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("profile_retry_button")
                    ) {
                        Text("Retry")
                    }
                    OutlinedButton(
                        onClick = { signOut(credentialManager = credentialManager, scope = scope) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("profile_error_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Sign Out")
                    }
                }
            }
        )
    }
}

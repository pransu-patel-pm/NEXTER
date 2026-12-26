package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Outbox
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.JoinRequest
import com.example.data.model.JoinRequestStatus
import com.example.data.model.Project
import com.example.data.model.ProjectCategory
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.RangoliDotLatticeDivider
import com.example.ui.components.RangoliHeaderCluster
import com.example.ui.components.nexusBannerBrush
import com.example.ui.theme.NexusTheme
import com.example.ui.viewmodel.UiState

private enum class ExploreSegment(val label: String) {
    PROJECTS("Projects"),
    REQUESTS("Requests")
}

private enum class ProjectFilter(val label: String) {
    ALL("All"),
    HACKATHON("Hackathon"),
    ACADEMIC("Academic"),
    OPEN_SOURCE("Open Source"),
    BEGINNER("Beginner friendly")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExploreScreen(
    currentProfile: UserProfile,
    projectsState: UiState<List<Project>>,
    myApplicationsState: UiState<List<JoinRequest>>,
    incomingRequestsState: UiState<List<JoinRequest>>,
    isBusy: Boolean,
    onRetry: () -> Unit,
    onCreateProject: (
        ownerName: String,
        title: String,
        brief: String,
        category: ProjectCategory,
        openRolesCsv: String,
        teamSize: Int,
        beginnerFriendly: Boolean,
        onComplete: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit,
    onApplyToProject: (
        applicantProfile: UserProfile,
        project: Project,
        requestedRole: String,
        pitchNote: String,
        onComplete: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit,
    onWithdrawRequest: (JoinRequest) -> Unit,
    onAcceptRequest: (JoinRequest) -> Unit,
    onDeclineRequest: (JoinRequest) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = NexusTheme.extendedColors
    var selectedSegment by rememberSaveable { mutableStateOf(ExploreSegment.PROJECTS) }
    var selectedFilter by rememberSaveable { mutableStateOf(ProjectFilter.ALL) }
    var showPostSheet by remember { mutableStateOf(false) }
    var applyTargetProject by remember { mutableStateOf<Project?>(null) }

    val pendingIncomingCount = (incomingRequestsState as? UiState.Success)?.data
        ?.count { it.decisionStatus == JoinRequestStatus.PENDING } ?: 0

    val myApplicationsByProject = remember(myApplicationsState) {
        (myApplicationsState as? UiState.Success)?.data
            ?.associateBy { it.projectId }
            .orEmpty()
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
        ) {
            // Header banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(nexusBannerBrush())
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Explore",
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = ext.textPrimary
                                )
                                Text(
                                    text = "Find a student team or post your own project",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.textSecondary
                                )
                            }
                            RangoliHeaderCluster()
                        }

                        // Segmented toggle: Projects | Requests
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ExploreSegment.entries.forEach { segment ->
                                val active = selectedSegment == segment
                                val badgeCount = if (segment == ExploreSegment.REQUESTS) pendingIncomingCount else 0
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { selectedSegment = segment }
                                        .testTag("explore_segment_${segment.name.lowercase()}"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = segment.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (active) MaterialTheme.colorScheme.onPrimary else ext.textPrimary,
                                            maxLines = 1
                                        )
                                        if (badgeCount > 0) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.secondary
                                            ) {
                                                Text(
                                                    text = badgeCount.toString(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSecondary,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            when (selectedSegment) {
                ExploreSegment.PROJECTS -> {
                    ProjectsListContent(
                        currentProfile = currentProfile,
                        projectsState = projectsState,
                        myApplicationsByProject = myApplicationsByProject,
                        selectedFilter = selectedFilter,
                        isBusy = isBusy,
                        onFilterSelected = { selectedFilter = it },
                        onRetry = onRetry,
                        onOpenPostProject = { showPostSheet = true },
                        onApplyClick = { applyTargetProject = it },
                        onWithdrawClick = onWithdrawRequest,
                        modifier = Modifier.weight(1f)
                    )
                }

                ExploreSegment.REQUESTS -> {
                    RequestsListContent(
                        incomingRequestsState = incomingRequestsState,
                        myApplicationsState = myApplicationsState,
                        isBusy = isBusy,
                        onRetry = onRetry,
                        onAccept = onAcceptRequest,
                        onDecline = onDeclineRequest,
                        onWithdraw = onWithdrawRequest,
                        onBrowseProjects = { selectedSegment = ExploreSegment.PROJECTS },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (selectedSegment == ExploreSegment.PROJECTS) {
            ExtendedFloatingActionButton(
                onClick = { showPostSheet = true },
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null
                    )
                },
                text = { Text("Post project") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("post_project_fab")
            )
        }
    }

    if (showPostSheet) {
        PostProjectBottomSheet(
            ownerName = currentProfile.fullName,
            isBusy = isBusy,
            onDismiss = { showPostSheet = false },
            onSubmit = { title, brief, category, openRolesCsv, teamSize, beginnerFriendly, onError ->
                onCreateProject(
                    currentProfile.fullName,
                    title,
                    brief,
                    category,
                    openRolesCsv,
                    teamSize,
                    beginnerFriendly,
                    { showPostSheet = false },
                    onError
                )
            }
        )
    }

    val target = applyTargetProject
    if (target != null) {
        ApplyToProjectBottomSheet(
            project = target,
            isBusy = isBusy,
            onDismiss = { applyTargetProject = null },
            onSubmit = { requestedRole, pitchNote, onError ->
                onApplyToProject(
                    currentProfile,
                    target,
                    requestedRole,
                    pitchNote,
                    { applyTargetProject = null },
                    onError
                )
            }
        )
    }
}

@Composable
private fun ProjectsListContent(
    currentProfile: UserProfile,
    projectsState: UiState<List<Project>>,
    myApplicationsByProject: Map<String, JoinRequest>,
    selectedFilter: ProjectFilter,
    isBusy: Boolean,
    onFilterSelected: (ProjectFilter) -> Unit,
    onRetry: () -> Unit,
    onOpenPostProject: () -> Unit,
    onApplyClick: (Project) -> Unit,
    onWithdrawClick: (JoinRequest) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = NexusTheme.extendedColors

    Column(modifier = modifier.fillMaxWidth()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(ProjectFilter.entries) { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { onFilterSelected(filter) },
                    label = { Text(filter.label) },
                    leadingIcon = if (filter == ProjectFilter.BEGINNER && selectedFilter == filter) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                )
            }
        }

        when (projectsState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = "Loading projects…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.textSecondary
                        )
                    }
                }
            }

            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateCard(
                        icon = Icons.Rounded.ErrorOutline,
                        title = "Couldn't load projects",
                        body = projectsState.message,
                        action = {
                            Button(
                                onClick = onRetry,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("explore_retry_button")
                            ) {
                                Text("Retry")
                            }
                        }
                    )
                }
            }

            is UiState.Success -> {
                val allProjects = projectsState.data
                val filteredProjects = remember(allProjects, selectedFilter) {
                    when (selectedFilter) {
                        ProjectFilter.ALL -> allProjects
                        ProjectFilter.HACKATHON -> allProjects.filter { it.category.equals("Hackathon", ignoreCase = true) }
                        ProjectFilter.ACADEMIC -> allProjects.filter { it.category.equals("Academic", ignoreCase = true) }
                        ProjectFilter.OPEN_SOURCE -> allProjects.filter { it.category.equals("Open Source", ignoreCase = true) }
                        ProjectFilter.BEGINNER -> allProjects.filter { it.beginnerFriendly }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (filteredProjects.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.Explore,
                                title = if (allProjects.isEmpty()) "No projects posted yet" else "No matching projects",
                                body = if (allProjects.isEmpty()) {
                                    "Be the first student to post a project and invite teammates."
                                } else {
                                    "No projects match the \"${selectedFilter.label}\" filter right now."
                                },
                                modifier = Modifier.padding(top = 12.dp),
                                action = {
                                    if (allProjects.isEmpty()) {
                                        Button(
                                            onClick = onOpenPostProject,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("empty_post_project_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Post a Project")
                                        }
                                    } else {
                                        OutlinedButton(
                                            onClick = { onFilterSelected(ProjectFilter.ALL) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("clear_filter_button")
                                        ) {
                                            Text("Show All Projects")
                                        }
                                    }
                                }
                            )
                        }
                    } else {
                        items(filteredProjects, key = { it.id }) { project ->
                            ProjectCard(
                                project = project,
                                currentUserId = currentProfile.userId,
                                existingRequest = myApplicationsByProject[project.id],
                                isBusy = isBusy,
                                onApplyClick = { onApplyClick(project) },
                                onWithdrawClick = { req -> onWithdrawClick(req) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProjectCard(
    project: Project,
    currentUserId: String,
    existingRequest: JoinRequest?,
    isBusy: Boolean,
    onApplyClick: () -> Unit,
    onWithdrawClick: (JoinRequest) -> Unit
) {
    val ext = NexusTheme.extendedColors
    val isOwner = project.ownerId == currentUserId
    val isMember = currentUserId in project.memberUids

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("project_card_${project.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top badges row
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusBadge(
                    label = project.category,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                if (project.beginnerFriendly) {
                    StatusBadge(
                        label = "Beginner friendly",
                        containerColor = ext.successContainer,
                        contentColor = ext.onSuccessContainer
                    )
                }
                val seatsColor = if (project.hasOpenSeat) {
                    MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant to ext.textSecondary
                }
                StatusBadge(
                    label = "${project.projectStatus.label} · ${project.filledSeats}/${project.teamSize} seats",
                    containerColor = seatsColor.first,
                    contentColor = seatsColor.second
                )
            }

            // Title & brief
            Text(
                text = project.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = ext.textPrimary
            )
            Text(
                text = project.brief,
                style = MaterialTheme.typography.bodyMedium,
                color = ext.textSecondary,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )

            // Open roles
            if (project.openRoles.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Open roles",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.textSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        project.openRoles.forEach { role ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Text(
                                    text = role,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Owner row + Action
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    InitialsAvatar(name = project.ownerName, size = 34.dp)
                    Column {
                        Text(
                            text = project.ownerName,
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Project owner",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.textSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                when {
                    isOwner -> {
                        StatusBadge(
                            label = "Your project",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }

                    isMember -> {
                        StatusBadge(
                            label = "Joined",
                            containerColor = ext.successContainer,
                            contentColor = ext.onSuccessContainer
                        )
                    }

                    existingRequest?.decisionStatus == JoinRequestStatus.PENDING -> {
                        OutlinedButton(
                            onClick = { onWithdrawClick(existingRequest) },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("withdraw_request_button_${project.id}")
                        ) {
                            Text("Withdraw")
                        }
                    }

                    existingRequest?.decisionStatus == JoinRequestStatus.DECLINED ||
                        existingRequest?.decisionStatus == JoinRequestStatus.ACCEPTED -> {
                        if (project.hasOpenSeat) {
                            OutlinedButton(
                                onClick = onApplyClick,
                                enabled = !isBusy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("reapply_project_button_${project.id}")
                            ) {
                                Text("Apply again")
                            }
                        } else if (existingRequest.decisionStatus == JoinRequestStatus.DECLINED) {
                            StatusBadge(
                                label = "Declined",
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = ext.textSecondary
                            )
                        } else {
                            Button(
                                onClick = {},
                                enabled = false,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(project.projectStatus.label)
                            }
                        }
                    }

                    !project.hasOpenSeat -> {
                        Button(
                            onClick = {},
                            enabled = false,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(project.projectStatus.label)
                        }
                    }

                    else -> {
                        Button(
                            onClick = onApplyClick,
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("apply_project_button_${project.id}")
                        ) {
                            Text("Apply")
                        }
                    }
                }
            }

            if (existingRequest?.decisionStatus == JoinRequestStatus.PENDING) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Requested · ${existingRequest.requestedRole}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            } else if (existingRequest?.decisionStatus == JoinRequestStatus.DECLINED) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Previously declined · ${existingRequest.requestedRole}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.textSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RequestsListContent(
    incomingRequestsState: UiState<List<JoinRequest>>,
    myApplicationsState: UiState<List<JoinRequest>>,
    isBusy: Boolean,
    onRetry: () -> Unit,
    onAccept: (JoinRequest) -> Unit,
    onDecline: (JoinRequest) -> Unit,
    onWithdraw: (JoinRequest) -> Unit,
    onBrowseProjects: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = NexusTheme.extendedColors

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Section 1: Incoming requests to user's owned projects
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Inbox,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Incoming Requests",
                    style = MaterialTheme.typography.titleMedium,
                    color = ext.textPrimary
                )
            }
        }

        when (incomingRequestsState) {
            is UiState.Loading -> {
                item {
                    InlineLoadingCard("Loading incoming requests…")
                }
            }

            is UiState.Error -> {
                item {
                    InlineErrorCard(
                        title = "Couldn't load incoming requests",
                        message = incomingRequestsState.message,
                        onRetry = onRetry
                    )
                }
            }

            is UiState.Success -> {
                val incoming = incomingRequestsState.data
                if (incoming.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Inbox,
                            title = "No incoming requests",
                            body = "When students apply to projects you own, their applications will appear here."
                        )
                    }
                } else {
                    items(incoming, key = { "in_${it.id}" }) { req ->
                        IncomingRequestCard(
                            request = req,
                            isBusy = isBusy,
                            onAccept = { onAccept(req) },
                            onDecline = { onDecline(req) }
                        )
                    }
                }
            }
        }

        item { RangoliDotLatticeDivider() }

        // Section 2: Outgoing applications submitted by current user
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Outbox,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "My Applications",
                    style = MaterialTheme.typography.titleMedium,
                    color = ext.textPrimary
                )
            }
        }

        when (myApplicationsState) {
            is UiState.Loading -> {
                item {
                    InlineLoadingCard("Loading your applications…")
                }
            }

            is UiState.Error -> {
                item {
                    InlineErrorCard(
                        title = "Couldn't load your applications",
                        message = myApplicationsState.message,
                        onRetry = onRetry
                    )
                }
            }

            is UiState.Success -> {
                val outgoing = myApplicationsState.data
                if (outgoing.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Groups,
                            title = "No applications sent",
                            body = "Apply to open roles on student projects to join a team.",
                            action = {
                                OutlinedButton(
                                    onClick = onBrowseProjects,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("browse_projects_button")
                                ) {
                                    Text("Browse Projects")
                                }
                            }
                        )
                    }
                } else {
                    items(outgoing, key = { "out_${it.id}" }) { req ->
                        OutgoingApplicationCard(
                            request = req,
                            isBusy = isBusy,
                            onWithdraw = { onWithdraw(req) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IncomingRequestCard(
    request: JoinRequest,
    isBusy: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val ext = NexusTheme.extendedColors
    val (statusBg, statusFg) = requestStatusColors(request.decisionStatus)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("incoming_request_card_${request.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    InitialsAvatar(name = request.applicantName, size = 40.dp)
                    Column {
                        Text(
                            text = request.applicantName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ext.textPrimary
                        )
                        if (request.applicantDegree.isNotBlank()) {
                            Text(
                                text = request.applicantDegree,
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textSecondary
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusBadge(
                    label = request.decisionStatus.label,
                    containerColor = statusBg,
                    contentColor = statusFg
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${request.projectTitle} · Role: ${request.requestedRole}",
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.textPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }

            if (request.pitchNote.isNotBlank()) {
                Text(
                    text = request.pitchNote,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textSecondary
                )
            }

            if (request.applicantSkills.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Skills (self-declared)",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.textSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        request.applicantSkills.forEach { skill ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Text(
                                    text = skill,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.textPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (request.decisionStatus == JoinRequestStatus.PENDING) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDecline,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("decline_request_button_${request.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Decline")
                    }
                    Button(
                        onClick = onAccept,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.success,
                            contentColor = ext.onSuccess
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("accept_request_button_${request.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Accept")
                    }
                }
            }
        }
    }
}

@Composable
private fun OutgoingApplicationCard(
    request: JoinRequest,
    isBusy: Boolean,
    onWithdraw: () -> Unit
) {
    val ext = NexusTheme.extendedColors
    val (statusBg, statusFg) = requestStatusColors(request.decisionStatus)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("outgoing_request_card_${request.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = request.projectTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ext.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                StatusBadge(
                    label = request.decisionStatus.label,
                    containerColor = statusBg,
                    contentColor = statusFg
                )
            }

            Text(
                text = "Requested role: ${request.requestedRole}",
                style = MaterialTheme.typography.bodySmall,
                color = ext.textSecondary
            )

            if (request.pitchNote.isNotBlank()) {
                Text(
                    text = request.pitchNote,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textSecondary
                )
            }

            if (request.decisionStatus == JoinRequestStatus.PENDING) {
                OutlinedButton(
                    onClick = onWithdraw,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("withdraw_outgoing_button_${request.id}")
                ) {
                    Text("Withdraw Application")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PostProjectBottomSheet(
    ownerName: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        title: String,
        brief: String,
        category: ProjectCategory,
        openRolesCsv: String,
        teamSize: Int,
        beginnerFriendly: Boolean,
        onError: (String) -> Unit
    ) -> Unit
) {
    val ext = NexusTheme.extendedColors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        unfocusedContainerColor = MaterialTheme.colorScheme.background,
        focusedContainerColor = MaterialTheme.colorScheme.background
    )

    var title by remember { mutableStateOf("") }
    var brief by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ProjectCategory.HACKATHON) }
    var openRolesCsv by remember { mutableStateOf("") }
    var teamSize by remember { mutableIntStateOf(4) }
    var beginnerFriendly by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val quickRoles = listOf("Android", "Backend", "UI/UX", "ML", "Docs")
    val parsedRoles = remember(openRolesCsv) {
        openRolesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(10)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Post a Project",
                        style = MaterialTheme.typography.headlineMedium,
                        color = ext.textPrimary
                    )
                    Text(
                        text = "Owner: $ownerName (takes 1 seat)",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close post project sheet",
                        tint = ext.textPrimary
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(80) },
                label = { Text("Project title") },
                placeholder = { Text("e.g., Campus Lost & Found") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                supportingText = { Text("${title.length}/80") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("project_title_input")
            )

            OutlinedTextField(
                value = brief,
                onValueChange = { brief = it.take(600) },
                label = { Text("Brief") },
                placeholder = { Text("What are you building and who do you need?") },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                supportingText = { Text("${brief.length}/600") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("project_brief_input")
            )

            Text(
                text = "Category",
                style = MaterialTheme.typography.titleSmall,
                color = ext.textPrimary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ProjectCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.label) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("project_category_${cat.name.lowercase()}")
                    )
                }
            }

            OutlinedTextField(
                value = openRolesCsv,
                onValueChange = { openRolesCsv = it },
                label = { Text("Open roles (comma-separated)") },
                placeholder = { Text("Android, Backend, UI/UX") },
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                supportingText = { Text("${parsedRoles.size}/10 roles added") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("project_roles_input")
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickRoles.forEach { role ->
                    val alreadyAdded = parsedRoles.any { it.equals(role, ignoreCase = true) }
                    FilterChip(
                        selected = alreadyAdded,
                        onClick = {
                            val updated = if (alreadyAdded) {
                                parsedRoles.filterNot { it.equals(role, ignoreCase = true) }
                            } else if (parsedRoles.size < 10) {
                                parsedRoles + role
                            } else {
                                parsedRoles
                            }
                            openRolesCsv = updated.joinToString(", ")
                        },
                        label = { Text(role) },
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            // Team size stepper
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Team size",
                            style = MaterialTheme.typography.titleSmall,
                            color = ext.textPrimary
                        )
                        Text(
                            text = "Includes you (${teamSize - 1} open seat${if (teamSize - 1 == 1) "" else "s"})",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (teamSize > 2) teamSize -= 1 },
                            enabled = teamSize > 2,
                            modifier = Modifier.testTag("team_size_decrease_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "Decrease team size"
                            )
                        }
                        Text(
                            text = teamSize.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = ext.textPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        IconButton(
                            onClick = { if (teamSize < 20) teamSize += 1 },
                            enabled = teamSize < 20,
                            modifier = Modifier.testTag("team_size_increase_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Increase team size"
                            )
                        }
                    }
                }
            }

            // Beginner friendly switch
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { beginnerFriendly = !beginnerFriendly }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Beginner friendly",
                            style = MaterialTheme.typography.titleSmall,
                            color = ext.textPrimary
                        )
                        Text(
                            text = "Welcome first-time builders and learners",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary
                        )
                    }
                    Switch(
                        checked = beginnerFriendly,
                        onCheckedChange = { beginnerFriendly = it },
                        modifier = Modifier.testTag("beginner_friendly_switch")
                    )
                }
            }

            if (errorText != null) {
                Text(
                    text = errorText.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    val cleanBrief = brief.trim()
                    when {
                        cleanTitle.isEmpty() -> errorText = "Please enter a project title."
                        cleanBrief.isEmpty() -> errorText = "Please add a short brief for your project."
                        parsedRoles.isEmpty() -> errorText = "Add at least one open role."
                        else -> {
                            errorText = null
                            onSubmit(
                                cleanTitle,
                                cleanBrief,
                                category,
                                parsedRoles.joinToString(", "),
                                teamSize,
                                beginnerFriendly
                            ) { msg -> errorText = msg }
                        }
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("submit_project_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text("Post Project")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ApplyToProjectBottomSheet(
    project: Project,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (requestedRole: String, pitchNote: String, onError: (String) -> Unit) -> Unit
) {
    val ext = NexusTheme.extendedColors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        unfocusedContainerColor = MaterialTheme.colorScheme.background,
        focusedContainerColor = MaterialTheme.colorScheme.background
    )

    var selectedRole by remember(project.id) {
        mutableStateOf(project.openRoles.firstOrNull().orEmpty())
    }
    var pitchNote by remember(project.id) { mutableStateOf("") }
    var errorText by remember(project.id) { mutableStateOf<String?>(null) }

    val seatsLeft = (project.teamSize - project.filledSeats).coerceAtLeast(0)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Apply to Join",
                        style = MaterialTheme.typography.headlineMedium,
                        color = ext.textPrimary
                    )
                    Text(
                        text = "${project.title} · $seatsLeft seat${if (seatsLeft == 1L) "" else "s"} left",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close apply sheet",
                        tint = ext.textPrimary
                    )
                }
            }

            Text(
                text = "Select an open role",
                style = MaterialTheme.typography.titleSmall,
                color = ext.textPrimary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                project.openRoles.forEach { role ->
                    FilterChip(
                        selected = selectedRole == role,
                        onClick = { selectedRole = role },
                        label = { Text(role) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("apply_role_chip_${role.lowercase().replace(' ', '_')}")
                    )
                }
            }

            OutlinedTextField(
                value = pitchNote,
                onValueChange = { pitchNote = it.take(300) },
                label = { Text("Short pitch note (optional)") },
                placeholder = { Text("Share what you'd like to build or contribute.") },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                supportingText = { Text("${pitchNote.length}/300") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("apply_pitch_input")
            )

            if (errorText != null) {
                Text(
                    text = errorText.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    if (selectedRole.isBlank() || selectedRole !in project.openRoles) {
                        errorText = "Please choose one of the open roles."
                    } else {
                        errorText = null
                        onSubmit(selectedRole, pitchNote.trim()) { msg -> errorText = msg }
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("submit_application_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text("Send Application")
            }
        }
    }
}

@Composable
private fun StatusBadge(
    label: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = containerColor
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun requestStatusColors(status: JoinRequestStatus): Pair<Color, Color> {
    val ext = NexusTheme.extendedColors
    return when (status) {
        JoinRequestStatus.PENDING -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        JoinRequestStatus.ACCEPTED -> ext.successContainer to ext.onSuccessContainer
        JoinRequestStatus.DECLINED -> MaterialTheme.colorScheme.surfaceVariant to ext.textSecondary
    }
}

@Composable
private fun InlineLoadingCard(text: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = NexusTheme.extendedColors.textSecondary
            )
        }
    }
}

@Composable
private fun InlineErrorCard(
    title: String,
    message: String,
    onRetry: () -> Unit
) {
    EmptyStateCard(
        icon = Icons.Rounded.ErrorOutline,
        title = title,
        body = message,
        action = {
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Retry")
            }
        }
    )
}

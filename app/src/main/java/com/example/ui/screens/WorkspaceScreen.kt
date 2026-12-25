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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ChatMessage
import com.example.data.model.Project
import com.example.data.model.ProjectMember
import com.example.data.model.ProjectStatus
import com.example.data.model.TaskItem
import com.example.data.model.TaskStatus
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.RangoliHeaderCluster
import com.example.ui.components.nexusBannerBrush
import com.example.ui.theme.NexusTheme
import com.example.ui.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.Locale

private enum class WorkspaceSegment(val label: String) {
    TASKS("Tasks"),
    CHAT("Chat")
}

private enum class TaskFilter(val label: String, val status: TaskStatus?) {
    ALL("All", null),
    TODO("To Do", TaskStatus.TODO),
    IN_PROGRESS("In Progress", TaskStatus.IN_PROGRESS),
    DONE("Done", TaskStatus.DONE)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkspaceScreen(
    currentProfile: UserProfile,
    projectsState: UiState<List<Project>>,
    activeProjectId: String?,
    membersState: UiState<List<ProjectMember>>,
    tasksState: UiState<List<TaskItem>>,
    messagesState: UiState<List<ChatMessage>>,
    isBusy: Boolean,
    readOnlyTasks: Boolean = false,
    onSelectProject: (String) -> Unit,
    onRetry: () -> Unit,
    onGoToExplore: () -> Unit,
    onCreateTask: (
        creatorName: String,
        projectId: String,
        title: String,
        description: String,
        assignee: ProjectMember,
        evidenceLink: String,
        onComplete: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit,
    onUpdateTask: (
        task: TaskItem,
        title: String,
        description: String,
        assigneeId: String,
        assigneeName: String,
        status: TaskStatus,
        evidenceLink: String,
        onComplete: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit,
    onDeleteTask: (TaskItem, () -> Unit) -> Unit,
    onSendMessage: (
        senderProfile: UserProfile,
        projectId: String,
        text: String,
        onComplete: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit,
    onSendFeedback: ((
        mentorProfile: UserProfile,
        projectId: String,
        text: String,
        onComplete: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit)? = null,
    onLeaveProject: (Project) -> Unit = {},
    onRemoveMember: (Project, ProjectMember) -> Unit = { _, _ -> },
    onCloseProject: (Project) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ext = NexusTheme.extendedColors
    var selectedSegment by rememberSaveable { mutableStateOf(WorkspaceSegment.TASKS) }
    var selectedTaskFilter by rememberSaveable { mutableStateOf(TaskFilter.ALL) }
    var showAddTaskSheet by remember { mutableStateOf(false) }
    var showFeedbackSheet by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskItem?>(null) }
    var showLeaveConfirm by remember { mutableStateOf(false) }
    var showCloseConfirm by remember { mutableStateOf(false) }
    var memberToRemove by remember { mutableStateOf<ProjectMember?>(null) }

    val projects = (projectsState as? UiState.Success)?.data.orEmpty()
    val activeProject = remember(projects, activeProjectId) {
        projects.firstOrNull { it.id == activeProjectId } ?: projects.firstOrNull()
    }
    val members = (membersState as? UiState.Success)?.data.orEmpty()
    val taskCount = (tasksState as? UiState.Success)?.data?.size ?: 0
    val messageCount = (messagesState as? UiState.Success)?.data?.size ?: 0

    Box(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
        ) {
            when (projectsState) {
                is UiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = "Loading your teams…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.textSecondary
                            )
                        }
                    }
                }

                is UiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyStateCard(
                            icon = Icons.Rounded.ErrorOutline,
                            title = "Couldn't load workspace",
                            body = projectsState.message,
                            action = {
                                Button(
                                    onClick = onRetry,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("workspace_retry_button")
                                ) {
                                    Text("Retry")
                                }
                            }
                        )
                    }
                }

                is UiState.Success -> {
                    if (activeProject == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyStateCard(
                                icon = if (readOnlyTasks) Icons.Rounded.RateReview else Icons.Rounded.Workspaces,
                                title = if (readOnlyTasks) "No mentored teams yet" else "No active workspace",
                                body = if (readOnlyTasks) {
                                    "Accept a mentorship request from the Requests tab to view a team's workspace and leave written feedback."
                                } else {
                                    "Post a project or get accepted into a student team to unlock shared tasks and team chat."
                                },
                                action = {
                                    Button(
                                        onClick = onGoToExplore,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("workspace_go_explore_button")
                                    ) {
                                        Icon(
                                            imageVector = if (readOnlyTasks) Icons.Rounded.RateReview else Icons.Rounded.Explore,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (readOnlyTasks) "View Requests" else "Explore Projects")
                                    }
                                }
                            )
                        }
                    } else {
                        // Header banner with team switcher + roster + Tasks/Chat toggle
                        WorkspaceHeaderCard(
                            currentUserId = currentProfile.userId,
                            projects = projects,
                            activeProject = activeProject,
                            members = members,
                            selectedSegment = selectedSegment,
                            taskCount = taskCount,
                            messageCount = messageCount,
                            readOnlyTasks = readOnlyTasks,
                            isBusy = isBusy,
                            onSelectProject = onSelectProject,
                            onSegmentSelected = { selectedSegment = it },
                            onLeaveClick = { showLeaveConfirm = true },
                            onCloseClick = { showCloseConfirm = true },
                            onRemoveMemberClick = { memberToRemove = it }
                        )

                        when (selectedSegment) {
                            WorkspaceSegment.TASKS -> {
                                WorkspaceTasksContent(
                                    currentProfile = currentProfile,
                                    activeProject = activeProject,
                                    tasksState = tasksState,
                                    selectedFilter = selectedTaskFilter,
                                    readOnlyTasks = readOnlyTasks,
                                    canAddTask = !readOnlyTasks && members.isNotEmpty(),
                                    onFilterSelected = { selectedTaskFilter = it },
                                    onRetry = onRetry,
                                    onAddTaskClick = { showAddTaskSheet = true },
                                    onTaskClick = { task ->
                                        if (!readOnlyTasks) editingTask = task
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            WorkspaceSegment.CHAT -> {
                                WorkspaceChatContent(
                                    currentUserId = currentProfile.userId,
                                    messagesState = messagesState,
                                    isBusy = isBusy,
                                    onRetry = onRetry,
                                    onSend = { text, onSent, onError ->
                                        onSendMessage(currentProfile, activeProject.id, text, onSent, onError)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (selectedSegment == WorkspaceSegment.TASKS &&
            !readOnlyTasks &&
            activeProject != null &&
            members.isNotEmpty()
        ) {
            ExtendedFloatingActionButton(
                onClick = { showAddTaskSheet = true },
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null
                    )
                },
                text = { Text("Add task") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("add_task_fab")
            )
        } else if (selectedSegment == WorkspaceSegment.TASKS &&
            readOnlyTasks &&
            activeProject != null &&
            onSendFeedback != null
        ) {
            ExtendedFloatingActionButton(
                onClick = { showFeedbackSheet = true },
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.RateReview,
                        contentDescription = null
                    )
                },
                text = { Text("Leave feedback") },
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("leave_feedback_fab")
            )
        }
    }

    val feedbackProject = activeProject
    if (showFeedbackSheet && feedbackProject != null && onSendFeedback != null) {
        MentorFeedbackBottomSheet(
            projectTitle = feedbackProject.title,
            isBusy = isBusy,
            onDismiss = { showFeedbackSheet = false },
            onSubmit = { text, onError ->
                onSendFeedback(
                    currentProfile,
                    feedbackProject.id,
                    text,
                    {
                        showFeedbackSheet = false
                        selectedSegment = WorkspaceSegment.CHAT
                    },
                    onError
                )
            }
        )
    }

    val currentProject = activeProject
    if (showAddTaskSheet && currentProject != null && members.isNotEmpty()) {
        TaskEditorBottomSheet(
            titleText = "Add Task",
            existingTask = null,
            members = members,
            canDelete = false,
            isBusy = isBusy,
            onDismiss = { showAddTaskSheet = false },
            onSave = { title, description, assignee, _, evidenceLink, onError ->
                onCreateTask(
                    currentProfile.fullName,
                    currentProject.id,
                    title,
                    description,
                    assignee,
                    evidenceLink,
                    { showAddTaskSheet = false },
                    onError
                )
            },
            onDelete = {}
        )
    }

    val taskToEdit = editingTask
    if (taskToEdit != null && currentProject != null && !readOnlyTasks) {
        val canDelete = taskToEdit.createdById == currentProfile.userId ||
            currentProject.ownerId == currentProfile.userId
        TaskEditorBottomSheet(
            titleText = "Edit Task",
            existingTask = taskToEdit,
            members = members,
            canDelete = canDelete,
            isBusy = isBusy,
            onDismiss = { editingTask = null },
            onSave = { title, description, assignee, status, evidenceLink, onError ->
                onUpdateTask(
                    taskToEdit,
                    title,
                    description,
                    assignee.userId,
                    assignee.fullName,
                    status,
                    evidenceLink,
                    { editingTask = null },
                    onError
                )
            },
            onDelete = {
                onDeleteTask(taskToEdit) {
                    editingTask = null
                }
            }
        )
    }

    if (showLeaveConfirm && currentProject != null && !readOnlyTasks) {
        AlertDialog(
            onDismissRequest = { showLeaveConfirm = false },
            title = { Text("Leave ${currentProject.title}?") },
            text = {
                Text("Any tasks assigned to you will be reassigned to the project owner, and you will lose access to this team's workspace.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLeaveConfirm = false
                        onLeaveProject(currentProject)
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_leave_project_button")
                ) {
                    Text("Leave team")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    val targetMember = memberToRemove
    if (targetMember != null && currentProject != null && !readOnlyTasks) {
        AlertDialog(
            onDismissRequest = { memberToRemove = null },
            title = { Text("Remove ${targetMember.fullName}?") },
            text = {
                Text("Their assigned tasks will be reassigned to you, one seat will reopen, and they will lose access to this workspace.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        memberToRemove = null
                        onRemoveMember(currentProject, targetMember)
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_remove_member_button")
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { memberToRemove = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showCloseConfirm && currentProject != null && !readOnlyTasks) {
        AlertDialog(
            onDismissRequest = { showCloseConfirm = false },
            title = { Text("Close ${currentProject.title}?") },
            text = {
                Text("Closed projects stop accepting new applications and mentorship requests. Existing members keep access to this workspace.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCloseConfirm = false
                        onCloseProject(currentProject)
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_close_project_button")
                ) {
                    Text("Close project")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCloseConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun WorkspaceHeaderCard(
    currentUserId: String,
    projects: List<Project>,
    activeProject: Project,
    members: List<ProjectMember>,
    selectedSegment: WorkspaceSegment,
    taskCount: Int,
    messageCount: Int,
    readOnlyTasks: Boolean,
    isBusy: Boolean,
    onSelectProject: (String) -> Unit,
    onSegmentSelected: (WorkspaceSegment) -> Unit,
    onLeaveClick: () -> Unit,
    onCloseClick: () -> Unit,
    onRemoveMemberClick: (ProjectMember) -> Unit
) {
    val ext = NexusTheme.extendedColors
    val isOwner = activeProject.ownerId == currentUserId
    val isClosed = activeProject.projectStatus == ProjectStatus.CLOSED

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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = activeProject.title,
                                style = MaterialTheme.typography.headlineMedium,
                                color = ext.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isClosed) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Text(
                                        text = "Closed",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ext.textSecondary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${activeProject.category} · ${activeProject.filledSeats}/${activeProject.teamSize} members",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary
                        )
                        if (activeProject.mentorName.isNotBlank()) {
                            Text(
                                text = "Mentor: ${activeProject.mentorName}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    RangoliHeaderCluster()
                }

                if (projects.size > 1) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(projects, key = { it.id }) { proj ->
                            FilterChip(
                                selected = proj.id == activeProject.id,
                                onClick = { onSelectProject(proj.id) },
                                label = { Text(proj.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("workspace_project_chip_${proj.id}")
                            )
                        }
                    }
                }

                if (members.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(members, key = { it.userId }) { member ->
                            val canRemove = !readOnlyTasks && isOwner && member.userId != activeProject.ownerId
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = if (canRemove) {
                                    Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable(enabled = !isBusy) { onRemoveMemberClick(member) }
                                        .testTag("remove_member_chip_${member.userId}")
                                } else {
                                    Modifier
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 4.dp, end = if (canRemove) 8.dp else 10.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    InitialsAvatar(name = member.fullName, size = 24.dp)
                                    Text(
                                        text = member.fullName.substringBefore(" "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.textPrimary,
                                        maxLines = 1
                                    )
                                    if (canRemove) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove ${member.fullName}",
                                            tint = ext.textSecondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (!readOnlyTasks) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isOwner && !isClosed) {
                            OutlinedButton(
                                onClick = onCloseClick,
                                enabled = !isBusy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("close_project_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Close project")
                            }
                        } else if (!isOwner) {
                            OutlinedButton(
                                onClick = onLeaveClick,
                                enabled = !isBusy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("leave_project_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Leave team")
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WorkspaceSegment.entries.forEach { segment ->
                        val active = selectedSegment == segment
                        val count = if (segment == WorkspaceSegment.TASKS) taskCount else messageCount
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSegmentSelected(segment) }
                                .testTag("workspace_segment_${segment.name.lowercase()}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            )
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                Icon(
                                    imageVector = if (segment == WorkspaceSegment.TASKS) Icons.Rounded.TaskAlt else Icons.Rounded.ChatBubbleOutline,
                                    contentDescription = null,
                                    tint = if (active) MaterialTheme.colorScheme.onPrimary else ext.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (count > 0) "${segment.label} ($count)" else segment.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) MaterialTheme.colorScheme.onPrimary else ext.textPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkspaceTasksContent(
    currentProfile: UserProfile,
    activeProject: Project,
    tasksState: UiState<List<TaskItem>>,
    selectedFilter: TaskFilter,
    readOnlyTasks: Boolean,
    canAddTask: Boolean,
    onFilterSelected: (TaskFilter) -> Unit,
    onRetry: () -> Unit,
    onAddTaskClick: () -> Unit,
    onTaskClick: (TaskItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = NexusTheme.extendedColors

    Column(modifier = modifier.fillMaxWidth()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(TaskFilter.entries) { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { onFilterSelected(filter) },
                    label = { Text(filter.label) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("task_filter_${filter.name.lowercase()}")
                )
            }
        }

        when (tasksState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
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
                        title = "Couldn't load tasks",
                        body = tasksState.message,
                        action = {
                            Button(
                                onClick = onRetry,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("tasks_retry_button")
                            ) {
                                Text("Retry")
                            }
                        }
                    )
                }
            }

            is UiState.Success -> {
                val allTasks = tasksState.data
                val filteredTasks = remember(allTasks, selectedFilter) {
                    val target = selectedFilter.status
                    if (target == null) allTasks else allTasks.filter { it.taskStatus == target }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (filteredTasks.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.TaskAlt,
                                title = if (allTasks.isEmpty()) "No tasks yet" else "No ${selectedFilter.label.lowercase()} tasks",
                                body = if (allTasks.isEmpty()) {
                                    "Break ${activeProject.title} into clear tasks with assignees and optional evidence links."
                                } else {
                                    "Switch filters to see other tasks in this workspace."
                                },
                                modifier = Modifier.padding(top = 8.dp),
                                action = if (allTasks.isEmpty() && canAddTask) {
                                    {
                                        Button(
                                            onClick = onAddTaskClick,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("empty_add_task_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Add First Task")
                                        }
                                    }
                                } else null
                            )
                        }
                    } else {
                        items(filteredTasks, key = { it.id }) { task ->
                            TaskCard(
                                task = task,
                                isAssignedToMe = task.assigneeId == currentProfile.userId,
                                readOnly = readOnlyTasks,
                                onClick = { onTaskClick(task) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskCard(
    task: TaskItem,
    isAssignedToMe: Boolean,
    readOnly: Boolean,
    onClick: () -> Unit
) {
    val ext = NexusTheme.extendedColors
    val uriHandler = LocalUriHandler.current
    val (statusBg, statusFg) = when (task.taskStatus) {
        TaskStatus.TODO -> MaterialTheme.colorScheme.surfaceVariant to ext.textSecondary
        TaskStatus.IN_PROGRESS -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        TaskStatus.DONE -> ext.successContainer to ext.onSuccessContainer
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = !readOnly, onClick = onClick)
            .testTag("task_card_${task.id}")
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
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusBg
                ) {
                    Text(
                        text = task.taskStatus.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = statusFg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                if (!readOnly) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit task",
                        tint = ext.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Text(
                text = task.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = ext.textPrimary
            )

            if (task.description.isNotBlank()) {
                Text(
                    text = task.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (task.evidenceLink.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            runCatching { uriHandler.openUri(task.evidenceLink) }
                        }
                        .testTag("task_evidence_link_${task.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = "Open evidence link",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = task.evidenceLink,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 2.dp)
            ) {
                InitialsAvatar(name = task.assigneeName, size = 28.dp)
                Text(
                    text = if (isAssignedToMe) "${task.assigneeName} (you)" else task.assigneeName,
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.textSecondary
                )
            }
        }
    }
}

@Composable
private fun WorkspaceChatContent(
    currentUserId: String,
    messagesState: UiState<List<ChatMessage>>,
    isBusy: Boolean,
    onRetry: () -> Unit,
    onSend: (text: String, onSent: () -> Unit, onError: (String) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = NexusTheme.extendedColors
    val listState = rememberLazyListState()
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    var messageText by remember { mutableStateOf("") }
    var sendError by remember { mutableStateOf<String?>(null) }

    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        when (messagesState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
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
                        title = "Couldn't load team chat",
                        body = messagesState.message,
                        action = {
                            Button(
                                onClick = onRetry,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("chat_retry_button")
                            ) {
                                Text("Retry")
                            }
                        }
                    )
                }
            }

            is UiState.Success -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (messages.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.ChatBubbleOutline,
                                title = "No messages yet",
                                body = "Only team members and the accepted mentor can see or post in this chat."
                            )
                        }
                    } else {
                        items(messages, key = { it.id }) { msg ->
                            val isMine = msg.senderId == currentUserId
                            val timeLabel = msg.createdAt?.toDate()?.let { timeFormatter.format(it) }.orEmpty()

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                if (!isMine) {
                                    InitialsAvatar(
                                        name = msg.senderName,
                                        size = 30.dp,
                                        modifier = Modifier.padding(end = 8.dp)
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(
                                        topStart = 16.dp,
                                        topEnd = 16.dp,
                                        bottomStart = if (isMine && !msg.isFeedback) 16.dp else 4.dp,
                                        bottomEnd = if (isMine && !msg.isFeedback) 4.dp else 16.dp
                                    ),
                                    color = when {
                                        msg.isFeedback -> MaterialTheme.colorScheme.secondaryContainer
                                        isMine -> MaterialTheme.colorScheme.primaryContainer
                                        else -> MaterialTheme.colorScheme.surface
                                    },
                                    border = when {
                                        msg.isFeedback -> BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
                                        isMine -> null
                                        else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                    },
                                    modifier = Modifier.widthIn(max = 280.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (!isMine || msg.isFeedback) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = if (isMine) "You" else msg.senderName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (msg.isFeedback) MaterialTheme.colorScheme.onSecondaryContainer else ext.textPrimary
                                                )
                                                if (msg.isFeedback) {
                                                    Surface(
                                                        shape = RoundedCornerShape(999.dp),
                                                        color = MaterialTheme.colorScheme.secondary
                                                    ) {
                                                        Text(
                                                            text = "Mentor Feedback",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSecondary,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                } else if (msg.isMentorMessage) {
                                                    Surface(
                                                        shape = RoundedCornerShape(999.dp),
                                                        color = MaterialTheme.colorScheme.secondaryContainer
                                                    ) {
                                                        Text(
                                                            text = "Mentor",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Text(
                                            text = msg.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = when {
                                                msg.isFeedback -> MaterialTheme.colorScheme.onSecondaryContainer
                                                isMine -> MaterialTheme.colorScheme.onPrimaryContainer
                                                else -> ext.textPrimary
                                            }
                                        )
                                        if (timeLabel.isNotEmpty()) {
                                            Text(
                                                text = timeLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = when {
                                                    msg.isFeedback -> MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f)
                                                    isMine -> MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                                                    else -> ext.textSecondary
                                                },
                                                modifier = Modifier.align(Alignment.End)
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

        // Composer
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (sendError != null) {
                    Text(
                        text = sendError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = messageText,
                        onValueChange = {
                            messageText = it.take(1000)
                            if (sendError != null) sendError = null
                        },
                        placeholder = { Text("Message your team…") },
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = MaterialTheme.colorScheme.background,
                            focusedContainerColor = MaterialTheme.colorScheme.background
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )
                    IconButton(
                        onClick = {
                            val clean = messageText.trim()
                            if (clean.isNotEmpty()) {
                                sendError = null
                                onSend(
                                    clean,
                                    { messageText = "" },
                                    { err -> sendError = err }
                                )
                            }
                        },
                        enabled = !isBusy && messageText.isNotBlank(),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send message",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TaskEditorBottomSheet(
    titleText: String,
    existingTask: TaskItem?,
    members: List<ProjectMember>,
    canDelete: Boolean,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        description: String,
        assignee: ProjectMember,
        status: TaskStatus,
        evidenceLink: String,
        onError: (String) -> Unit
    ) -> Unit,
    onDelete: () -> Unit
) {
    val ext = NexusTheme.extendedColors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        unfocusedContainerColor = MaterialTheme.colorScheme.background,
        focusedContainerColor = MaterialTheme.colorScheme.background
    )

    var title by remember(existingTask?.id) { mutableStateOf(existingTask?.title.orEmpty()) }
    var description by remember(existingTask?.id) { mutableStateOf(existingTask?.description.orEmpty()) }
    var evidenceLink by remember(existingTask?.id) { mutableStateOf(existingTask?.evidenceLink.orEmpty()) }
    var status by remember(existingTask?.id) { mutableStateOf(existingTask?.taskStatus ?: TaskStatus.TODO) }
    var selectedAssigneeId by remember(existingTask?.id, members) {
        mutableStateOf(
            existingTask?.assigneeId?.takeIf { id -> members.any { it.userId == id } }
                ?: members.firstOrNull()?.userId.orEmpty()
        )
    }
    var errorText by remember(existingTask?.id) { mutableStateOf<String?>(null) }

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
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.headlineMedium,
                    color = ext.textPrimary
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close task sheet",
                        tint = ext.textPrimary
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(100) },
                label = { Text("Task title") },
                placeholder = { Text("e.g., Implement login flow") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                supportingText = { Text("${title.length}/100") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("task_title_input")
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(400) },
                label = { Text("Notes (optional)") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                supportingText = { Text("${description.length}/400") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("task_description_input")
            )

            Text(
                text = "Assignee",
                style = MaterialTheme.typography.titleSmall,
                color = ext.textPrimary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                members.forEach { member ->
                    FilterChip(
                        selected = selectedAssigneeId == member.userId,
                        onClick = { selectedAssigneeId = member.userId },
                        label = { Text(member.fullName) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("task_assignee_${member.userId}")
                    )
                }
            }

            if (existingTask != null) {
                Text(
                    text = "Status",
                    style = MaterialTheme.typography.titleSmall,
                    color = ext.textPrimary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TaskStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("task_status_${st.raw}")
                        )
                    }
                }
            }

            OutlinedTextField(
                value = evidenceLink,
                onValueChange = { evidenceLink = it.take(300) },
                label = { Text("Evidence link (optional)") },
                placeholder = { Text("https://github.com/…") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                supportingText = { Text("Must start with https:// or http://") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("task_evidence_input")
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
                    val cleanTitle = title.trim()
                    val cleanLink = evidenceLink.trim()
                    val assignee = members.firstOrNull { it.userId == selectedAssigneeId }
                    when {
                        cleanTitle.isEmpty() -> errorText = "Please enter a task title."
                        assignee == null -> errorText = "Please choose an assignee."
                        cleanLink.isNotEmpty() && !cleanLink.startsWith("http://") && !cleanLink.startsWith("https://") ->
                            errorText = "Evidence link must start with https:// or http://"
                        else -> {
                            errorText = null
                            onSave(cleanTitle, description.trim(), assignee, status, cleanLink) { err ->
                                errorText = err
                            }
                        }
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_task_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(if (existingTask == null) "Add Task" else "Save Task")
            }

            if (canDelete) {
                OutlinedButton(
                    onClick = onDelete,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("delete_task_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Delete Task",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MentorFeedbackBottomSheet(
    projectTitle: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (text: String, onError: (String) -> Unit) -> Unit
) {
    val ext = NexusTheme.extendedColors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var feedbackText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Leave Written Feedback",
                        style = MaterialTheme.typography.headlineMedium,
                        color = ext.textPrimary
                    )
                    Text(
                        text = projectTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close feedback sheet",
                        tint = ext.textPrimary
                    )
                }
            }

            OutlinedTextField(
                value = feedbackText,
                onValueChange = { feedbackText = it.take(1000) },
                label = { Text("Feedback for the team") },
                placeholder = { Text("Share review notes, next steps, or architecture tips.") },
                minLines = 4,
                maxLines = 7,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.background,
                    focusedContainerColor = MaterialTheme.colorScheme.background
                ),
                supportingText = { Text("${feedbackText.length}/1000") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mentor_feedback_input")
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
                    val clean = feedbackText.trim()
                    if (clean.isEmpty()) {
                        errorText = "Please enter feedback before posting."
                    } else {
                        errorText = null
                        onSubmit(clean) { err -> errorText = err }
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("submit_mentor_feedback_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Post Feedback")
            }
        }
    }
}

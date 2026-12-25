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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Diversity3
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Outbox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.model.MentorRequest
import com.example.data.model.MentorRequestStatus
import com.example.data.model.Project
import com.example.data.model.ProjectStatus
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.RangoliHeaderCluster
import com.example.ui.components.nexusBannerBrush
import com.example.ui.theme.NexusTheme
import com.example.ui.viewmodel.UiState

private enum class MentorsSegment(val label: String) {
    DIRECTORY("Mentors"),
    SENT("Sent")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MentorsScreen(
    currentProfile: UserProfile,
    approvedMentorsState: UiState<List<UserProfile>>,
    myProjectsState: UiState<List<Project>>,
    sentRequestsState: UiState<List<MentorRequest>>,
    isBusy: Boolean,
    onRetry: () -> Unit,
    onRequestMentor: (
        ownerProfile: UserProfile,
        project: Project,
        mentor: UserProfile,
        note: String,
        onComplete: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit,
    onWithdrawMentorRequest: (MentorRequest) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = NexusTheme.extendedColors
    var selectedSegment by rememberSaveable { mutableStateOf(MentorsSegment.DIRECTORY) }
    var requestTargetMentor by remember { mutableStateOf<UserProfile?>(null) }

    val eligibleProjects = remember(myProjectsState, currentProfile.userId) {
        (myProjectsState as? UiState.Success)?.data
            ?.filter {
                it.ownerId == currentProfile.userId &&
                    it.mentorUid.isBlank() &&
                    it.projectStatus != ProjectStatus.CLOSED
            }
            .orEmpty()
    }
    val sentRequests = (sentRequestsState as? UiState.Success)?.data.orEmpty()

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
                                    text = "Mentors",
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = ext.textPrimary
                                )
                                Text(
                                    text = "Approved mentors guide teams after accepting a request",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.textSecondary
                                )
                            }
                            RangoliHeaderCluster()
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MentorsSegment.entries.forEach { seg ->
                                val active = selectedSegment == seg
                                val count = if (seg == MentorsSegment.SENT) sentRequests.size else 0
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { selectedSegment = seg }
                                        .testTag("mentors_segment_${seg.name.lowercase()}"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                    )
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (count > 0) "${seg.label} ($count)" else seg.label,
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

            when (selectedSegment) {
                MentorsSegment.DIRECTORY -> {
                    when (approvedMentorsState) {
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
                                    title = "Couldn't load mentors",
                                    body = approvedMentorsState.message,
                                    action = {
                                        Button(
                                            onClick = onRetry,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("mentors_retry_button")
                                        ) {
                                            Text("Retry")
                                        }
                                    }
                                )
                            }
                        }

                        is UiState.Success -> {
                            val mentors = approvedMentorsState.data
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (eligibleProjects.isEmpty()) {
                                    item {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "Only project owners whose project does not yet have a mentor can send mentorship requests.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = ext.textSecondary,
                                                modifier = Modifier.padding(12.dp)
                                            )
                                        }
                                    }
                                }

                                if (mentors.isEmpty()) {
                                    item {
                                        EmptyStateCard(
                                            icon = Icons.Rounded.Diversity3,
                                            title = "No approved mentors yet",
                                            body = "Approved mentors will appear here once their account is approved by the administrator."
                                        )
                                    }
                                } else {
                                    items(mentors, key = { it.userId }) { mentor ->
                                        val matchingPending = sentRequests.any {
                                            it.mentorId == mentor.userId && it.decisionStatus == MentorRequestStatus.PENDING
                                        }
                                        ApprovedMentorCard(
                                            mentor = mentor,
                                            canRequest = eligibleProjects.isNotEmpty(),
                                            hasPendingRequest = matchingPending,
                                            isBusy = isBusy,
                                            onRequestClick = { requestTargetMentor = mentor }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                MentorsSegment.SENT -> {
                    when (sentRequestsState) {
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
                                    title = "Couldn't load sent requests",
                                    body = sentRequestsState.message,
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
                        }

                        is UiState.Success -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (sentRequests.isEmpty()) {
                                    item {
                                        EmptyStateCard(
                                            icon = Icons.Rounded.Outbox,
                                            title = "No mentorship requests sent",
                                            body = "Request an approved mentor from the Mentors directory for a project you own."
                                        )
                                    }
                                } else {
                                    items(sentRequests, key = { it.id }) { req ->
                                        SentMentorRequestCard(
                                            request = req,
                                            isBusy = isBusy,
                                            onWithdraw = { onWithdrawMentorRequest(req) }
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

    val targetMentor = requestTargetMentor
    if (targetMentor != null) {
        RequestMentorBottomSheet(
            mentor = targetMentor,
            eligibleProjects = eligibleProjects,
            sentRequests = sentRequests,
            isBusy = isBusy,
            onDismiss = { requestTargetMentor = null },
            onSubmit = { project, note, onError ->
                onRequestMentor(
                    currentProfile,
                    project,
                    targetMentor,
                    note,
                    { requestTargetMentor = null },
                    onError
                )
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ApprovedMentorCard(
    mentor: UserProfile,
    canRequest: Boolean,
    hasPendingRequest: Boolean,
    isBusy: Boolean,
    onRequestClick: () -> Unit
) {
    val ext = NexusTheme.extendedColors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mentor_card_${mentor.userId}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                InitialsAvatar(name = mentor.fullName, size = 48.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = mentor.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ext.textPrimary
                    )
                    val subtitle = listOfNotNull(
                        mentor.mentorRoleTitle.takeIf { it.isNotBlank() },
                        mentor.mentorOrganization.takeIf { it.isNotBlank() }
                    ).joinToString(" · ")
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (mentor.headline.isNotBlank()) {
                Text(
                    text = mentor.headline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textSecondary
                )
            }

            if (mentor.mentorTopics.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    mentor.mentorTopics.forEach { topic ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = topic,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (canRequest) {
                Button(
                    onClick = onRequestClick,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("request_mentor_button_${mentor.userId}")
                ) {
                    Text(if (hasPendingRequest) "Request for Another Project" else "Request Mentor")
                }
            }
        }
    }
}

@Composable
private fun SentMentorRequestCard(
    request: MentorRequest,
    isBusy: Boolean,
    onWithdraw: () -> Unit
) {
    val ext = NexusTheme.extendedColors
    val (bg, fg) = when (request.decisionStatus) {
        MentorRequestStatus.PENDING -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        MentorRequestStatus.ACCEPTED -> ext.successContainer to ext.onSuccessContainer
        MentorRequestStatus.DECLINED -> MaterialTheme.colorScheme.surfaceVariant to ext.textSecondary
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sent_mentor_request_${request.id}")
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = request.mentorName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = ext.textPrimary
                    )
                    Text(
                        text = "For ${request.projectTitle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary
                    )
                }
                Surface(shape = RoundedCornerShape(999.dp), color = bg) {
                    Text(
                        text = request.decisionStatus.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = fg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (request.note.isNotBlank()) {
                Text(
                    text = request.note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textSecondary
                )
            }

            if (request.decisionStatus == MentorRequestStatus.PENDING) {
                OutlinedButton(
                    onClick = onWithdraw,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("withdraw_mentor_request_${request.id}")
                ) {
                    Text("Cancel Request")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RequestMentorBottomSheet(
    mentor: UserProfile,
    eligibleProjects: List<Project>,
    sentRequests: List<MentorRequest>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (project: Project, note: String, onError: (String) -> Unit) -> Unit
) {
    val ext = NexusTheme.extendedColors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val availableProjects = remember(eligibleProjects, sentRequests, mentor.userId) {
        val alreadyRequested = sentRequests
            .filter { it.mentorId == mentor.userId && it.decisionStatus != MentorRequestStatus.DECLINED }
            .map { it.projectId }
            .toSet()
        eligibleProjects.filter { it.id !in alreadyRequested }
    }

    var selectedProjectId by remember(mentor.userId, availableProjects) {
        mutableStateOf(availableProjects.firstOrNull()?.id.orEmpty())
    }
    var note by remember(mentor.userId) { mutableStateOf("") }
    var errorText by remember(mentor.userId) { mutableStateOf<String?>(null) }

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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Request Mentor",
                        style = MaterialTheme.typography.headlineMedium,
                        color = ext.textPrimary
                    )
                    Text(
                        text = mentor.fullName,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close request mentor sheet",
                        tint = ext.textPrimary
                    )
                }
            }

            if (availableProjects.isEmpty()) {
                Text(
                    text = "You have already requested ${mentor.fullName} for all of your eligible projects.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textSecondary
                )
            } else {
                Text(
                    text = "Choose a project",
                    style = MaterialTheme.typography.titleSmall,
                    color = ext.textPrimary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableProjects.forEach { proj ->
                        FilterChip(
                            selected = selectedProjectId == proj.id,
                            onClick = { selectedProjectId = proj.id },
                            label = { Text(proj.title) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("mentor_req_project_${proj.id}")
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(300) },
                    label = { Text("Note to mentor (optional)") },
                    placeholder = { Text("Briefly describe your project and what guidance helps most.") },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.background,
                        focusedContainerColor = MaterialTheme.colorScheme.background
                    ),
                    supportingText = { Text("${note.length}/300") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mentor_request_note_input")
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
                        val project = availableProjects.firstOrNull { it.id == selectedProjectId }
                        if (project == null) {
                            errorText = "Please choose a project."
                        } else {
                            errorText = null
                            onSubmit(project, note.trim()) { err -> errorText = err }
                        }
                    },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("submit_mentor_request_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Send Request")
                }
            }
        }
    }
}

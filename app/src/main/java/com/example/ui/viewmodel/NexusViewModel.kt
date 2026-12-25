package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AccountRole
import com.example.data.model.ChatMessage
import com.example.data.model.JoinRequest
import com.example.data.model.MentorRequest
import com.example.data.model.Project
import com.example.data.model.ProjectCategory
import com.example.data.model.ProjectMember
import com.example.data.model.TaskItem
import com.example.data.model.TaskStatus
import com.example.data.model.UserProfile
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.NexusRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@OptIn(ExperimentalCoroutinesApi::class)
class NexusViewModel(
    private val repository: NexusRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val profileRetryTrigger = MutableStateFlow(0)
    private val teamsRetryTrigger = MutableStateFlow(0)
    private val workspaceRetryTrigger = MutableStateFlow(0)
    private val mentoringRetryTrigger = MutableStateFlow(0)

    private val _selectedWorkspaceProjectId = MutableStateFlow<String?>(null)
    val selectedWorkspaceProjectId: StateFlow<String?> = _selectedWorkspaceProjectId.asStateFlow()

    private val _selectedMentoredProjectId = MutableStateFlow<String?>(null)

    val themeMode: StateFlow<ThemeMode> = preferencesRepository.themeModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ThemeMode.LIGHT)

    val profileState: StateFlow<UiState<UserProfile?>> =
        profileRetryTrigger
            .flatMapLatest {
                repository.observeUserProfile(currentUserId)
                    .toUiState("Could not load your profile. Please try again.")
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val projectsState: StateFlow<UiState<List<Project>>> =
        teamsRetryTrigger
            .flatMapLatest {
                repository.observeProjects(currentUserId)
                    .toUiState("Could not load projects.")
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val myApplicationsState: StateFlow<UiState<List<JoinRequest>>> =
        teamsRetryTrigger
            .flatMapLatest {
                repository.observeMyApplications(currentUserId)
                    .toUiState("Could not load your applications.")
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val incomingJoinRequestsState: StateFlow<UiState<List<JoinRequest>>> =
        teamsRetryTrigger
            .flatMapLatest {
                repository.observeIncomingJoinRequests(currentUserId)
                    .toUiState("Could not load incoming requests.")
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val myProjectsState: StateFlow<UiState<List<Project>>> =
        workspaceRetryTrigger
            .flatMapLatest {
                repository.observeMyProjects(currentUserId)
                    .toUiState("Could not load your teams.")
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val activeWorkspaceProjectId: StateFlow<String?> =
        combine(myProjectsState, _selectedWorkspaceProjectId) { state, selected ->
            val projects = (state as? UiState.Success)?.data.orEmpty()
            when {
                projects.isEmpty() -> null
                selected != null && projects.any { it.id == selected } -> selected
                else -> projects.first().id
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null
        )

    val workspaceMembersState: StateFlow<UiState<List<ProjectMember>>> =
        combine(activeWorkspaceProjectId, workspaceRetryTrigger) { pid, _ -> pid }
            .flatMapLatest { pid ->
                if (pid.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
                else repository.observeProjectMembers(currentUserId, pid)
                    .toUiState("Could not load team members.")
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val workspaceTasksState: StateFlow<UiState<List<TaskItem>>> =
        combine(activeWorkspaceProjectId, workspaceRetryTrigger) { pid, _ -> pid }
            .flatMapLatest { pid ->
                if (pid.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
                else repository.observeTasks(currentUserId, pid)
                    .toUiState("Could not load workspace tasks.")
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val workspaceMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        combine(activeWorkspaceProjectId, workspaceRetryTrigger) { pid, _ -> pid }
            .flatMapLatest { pid ->
                if (pid.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
                else repository.observeMessages(currentUserId, pid)
                    .toUiState("Could not load team chat.")
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    // ==================== STEP 4: MENTORING FLOWS ====================

    val approvedMentorsState: StateFlow<UiState<List<UserProfile>>> =
        mentoringRetryTrigger
            .flatMapLatest {
                repository.observeApprovedMentors(currentUserId)
                    .toUiState("Could not load approved mentors.")
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val sentMentorRequestsState: StateFlow<UiState<List<MentorRequest>>> =
        mentoringRetryTrigger
            .flatMapLatest {
                repository.observeSentMentorRequests(currentUserId)
                    .toUiState("Could not load mentorship requests.")
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val incomingMentorRequestsState: StateFlow<UiState<List<MentorRequest>>> =
        mentoringRetryTrigger
            .flatMapLatest {
                repository.observeIncomingMentorRequests(currentUserId)
                    .toUiState("Could not load incoming mentorship requests.")
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val mentoredProjectsState: StateFlow<UiState<List<Project>>> =
        mentoringRetryTrigger
            .flatMapLatest {
                repository.observeMentoredProjects(currentUserId)
                    .toUiState("Could not load mentored teams.")
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val activeMentoredProjectId: StateFlow<String?> =
        combine(mentoredProjectsState, _selectedMentoredProjectId) { state, selected ->
            val projects = (state as? UiState.Success)?.data.orEmpty()
            when {
                projects.isEmpty() -> null
                selected != null && projects.any { it.id == selected } -> selected
                else -> projects.first().id
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null
        )

    val mentoredMembersState: StateFlow<UiState<List<ProjectMember>>> =
        combine(activeMentoredProjectId, mentoringRetryTrigger) { pid, _ -> pid }
            .flatMapLatest { pid ->
                if (pid.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
                else repository.observeProjectMembers(currentUserId, pid)
                    .toUiState("Could not load team members.")
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val mentoredTasksState: StateFlow<UiState<List<TaskItem>>> =
        combine(activeMentoredProjectId, mentoringRetryTrigger) { pid, _ -> pid }
            .flatMapLatest { pid ->
                if (pid.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
                else repository.observeTasks(currentUserId, pid)
                    .toUiState("Could not load team tasks.")
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val mentoredMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        combine(activeMentoredProjectId, mentoringRetryTrigger) { pid, _ -> pid }
            .flatMapLatest { pid ->
                if (pid.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
                else repository.observeMessages(currentUserId, pid)
                    .toUiState("Could not load team messages.")
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private fun <T> Flow<T>.toUiState(fallbackMessage: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val code = firestoreError?.code?.name ?: error.javaClass.simpleName
                Log.w("NexusVM", "Stream error ($code)")
                val message = when (firestoreError?.code) {
                    FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                        "Permission denied. Verify Firestore rules are deployed."
                    FirebaseFirestoreException.Code.UNAVAILABLE ->
                        "Unable to reach the server. Check your connection and try again."
                    else -> fallbackMessage
                }
                emit(UiState.Error(message))
            }

    fun retryLoadProfile() {
        profileRetryTrigger.value += 1
    }

    fun retryLoadTeams() {
        teamsRetryTrigger.value += 1
    }

    fun retryLoadWorkspace() {
        workspaceRetryTrigger.value += 1
    }

    fun selectWorkspaceProject(projectId: String) {
        _selectedWorkspaceProjectId.value = projectId
    }

    fun retryLoadMentoring() {
        mentoringRetryTrigger.value += 1
    }

    fun selectMentoredProject(projectId: String) {
        _selectedMentoredProjectId.value = projectId
    }

    fun refreshProfileStatus() {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.refreshUserProfile(currentUserId)
            _isBusy.value = false
            result.fold(
                onSuccess = { profile ->
                    when {
                        profile == null -> _snackbarEvents.tryEmit("Profile not set up yet.")
                        profile.isApprovedMentor -> _snackbarEvents.tryEmit("Approved! Welcome to Nexus.")
                        profile.isMentorRole -> _snackbarEvents.tryEmit("Status: ${profile.mentorApprovalStatus.label}")
                        else -> _snackbarEvents.tryEmit("Profile is up to date.")
                    }
                },
                onFailure = {
                    _snackbarEvents.tryEmit("Could not refresh status. Check your connection.")
                }
            )
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
        }
    }

    // ==================== STEP 1 ACTIONS ====================

    fun createStudentProfile(
        fullName: String,
        college: String,
        degree: String,
        batchYear: String,
        headline: String,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createStudentProfile(
                userId = currentUserId,
                fullName = fullName,
                college = college,
                degree = degree,
                batchYear = batchYear,
                headline = headline,
                skills = emptyList()
            )
            _isBusy.value = false
            result.onFailure { err ->
                onError(friendlyErrorMessage(err, "Could not create student account."))
            }
        }
    }

    fun createMentorProfile(
        fullName: String,
        roleTitle: String,
        organization: String,
        topicsCsv: String,
        headline: String,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val topics = topicsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            val result = repository.createMentorProfile(
                userId = currentUserId,
                fullName = fullName,
                roleTitle = roleTitle,
                organization = organization,
                topics = topics,
                headline = headline
            )
            _isBusy.value = false
            result.onFailure { err ->
                onError(friendlyErrorMessage(err, "Could not submit mentor profile."))
            }
        }
    }

    fun updateStudentProfile(
        fullName: String,
        college: String,
        degree: String,
        batchYear: String,
        headline: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateStudentProfile(
                userId = currentUserId,
                fullName = fullName,
                college = college,
                degree = degree,
                batchYear = batchYear,
                headline = headline
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _snackbarEvents.tryEmit("Profile updated")
                    onComplete()
                },
                onFailure = { err ->
                    _snackbarEvents.tryEmit(friendlyErrorMessage(err, "Could not update profile."))
                }
            )
        }
    }

    fun updateMentorProfile(
        fullName: String,
        roleTitle: String,
        organization: String,
        topicsCsv: String,
        headline: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val topics = topicsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            val result = repository.updateMentorProfile(
                userId = currentUserId,
                fullName = fullName,
                roleTitle = roleTitle,
                organization = organization,
                topics = topics,
                headline = headline
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _snackbarEvents.tryEmit("Mentor profile updated")
                    onComplete()
                },
                onFailure = { err ->
                    _snackbarEvents.tryEmit(friendlyErrorMessage(err, "Could not update mentor profile."))
                }
            )
        }
    }

    fun addSkill(currentSkills: List<String>, newSkill: String, onComplete: () -> Unit = {}) {
        val clean = newSkill.trim().take(40)
        if (clean.isEmpty()) return
        if (currentSkills.any { it.equals(clean, ignoreCase = true) }) {
            _snackbarEvents.tryEmit("$clean is already listed")
            return
        }
        if (currentSkills.size >= 15) {
            _snackbarEvents.tryEmit("You can list up to 15 self-declared skills")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateSkills(currentUserId, currentSkills + clean)
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _snackbarEvents.tryEmit("Added $clean")
                    onComplete()
                },
                onFailure = { err ->
                    _snackbarEvents.tryEmit(friendlyErrorMessage(err, "Could not add skill."))
                }
            )
        }
    }

    fun removeSkill(currentSkills: List<String>, skillToRemove: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateSkills(currentUserId, currentSkills.filterNot { it == skillToRemove })
            _isBusy.value = false
            result.onFailure { err ->
                _snackbarEvents.tryEmit(friendlyErrorMessage(err, "Could not remove skill."))
            }
        }
    }

    // ==================== STEP 2 ACTIONS ====================

    fun createProject(
        ownerName: String,
        title: String,
        brief: String,
        category: ProjectCategory,
        openRolesCsv: String,
        teamSize: Int,
        beginnerFriendly: Boolean,
        onComplete: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val roles = openRolesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            val result = repository.createProject(
                userId = currentUserId,
                ownerName = ownerName,
                title = title,
                brief = brief,
                category = category,
                openRoles = roles,
                teamSize = teamSize,
                beginnerFriendly = beginnerFriendly
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _snackbarEvents.tryEmit("Project posted!")
                    onComplete()
                },
                onFailure = { err ->
                    onError(friendlyErrorMessage(err, "Could not post project."))
                }
            )
        }
    }

    fun applyToProject(
        applicantProfile: UserProfile,
        project: Project,
        requestedRole: String,
        pitchNote: String,
        onComplete: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.applyToProject(
                userId = currentUserId,
                applicantProfile = applicantProfile,
                project = project,
                requestedRole = requestedRole,
                pitchNote = pitchNote
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _snackbarEvents.tryEmit("Application sent for ${project.title}")
                    onComplete()
                },
                onFailure = { err ->
                    onError(friendlyErrorMessage(err, "Could not submit application."))
                }
            )
        }
    }

    fun withdrawJoinRequest(request: JoinRequest) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.withdrawJoinRequest(currentUserId, request.id)
            _isBusy.value = false
            result.fold(
                onSuccess = { _snackbarEvents.tryEmit("Withdrew application for ${request.projectTitle}") },
                onFailure = { err -> _snackbarEvents.tryEmit(friendlyErrorMessage(err, "Could not withdraw application.")) }
            )
        }
    }

    fun acceptJoinRequest(request: JoinRequest) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.acceptJoinRequest(currentUserId, request)
            _isBusy.value = false
            result.fold(
                onSuccess = { _snackbarEvents.tryEmit("Accepted ${request.applicantName} into ${request.projectTitle}") },
                onFailure = { err -> _snackbarEvents.tryEmit(friendlyErrorMessage(err, "Could not accept application.")) }
            )
        }
    }

    fun declineJoinRequest(request: JoinRequest) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.declineJoinRequest(currentUserId, request.id)
            _isBusy.value = false
            result.fold(
                onSuccess = { _snackbarEvents.tryEmit("Declined ${request.applicantName}'s application") },
                onFailure = { err -> _snackbarEvents.tryEmit(friendlyErrorMessage(err, "Could not decline application.")) }
            )
        }
    }

    fun leaveProject(project: Project) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.leaveProject(currentUserId, project)
            _isBusy.value = false
            result.fold(
                onSuccess = { _snackbarEvents.tryEmit("Left ${project.title}") },
                onFailure = { err -> _snackbarEvents.tryEmit(friendlyErrorMessage(err, "Could not leave project.")) }
            )
        }
    }

    fun removeMember(project: Project, member: ProjectMember) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.removeMember(currentUserId, project, member)
            _isBusy.value = false
            result.fold(
                onSuccess = { _snackbarEvents.tryEmit("Removed ${member.fullName} from ${project.title}") },
                onFailure = { err -> _snackbarEvents.tryEmit(friendlyErrorMessage(err, "Could not remove member.")) }
            )
        }
    }

    fun closeProject(project: Project) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.closeProject(currentUserId, project.id)
            _isBusy.value = false
            result.fold(
                onSuccess = { _snackbarEvents.tryEmit("Closed ${project.title}") },
                onFailure = { err -> _snackbarEvents.tryEmit(friendlyErrorMessage(err, "Could not close project.")) }
            )
        }
    }

    // ==================== STEP 3 ACTIONS ====================

    fun createTask(
        creatorName: String,
        projectId: String,
        title: String,
        description: String,
        assignee: ProjectMember,
        evidenceLink: String,
        onComplete: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createTask(
                userId = currentUserId,
                creatorName = creatorName,
                projectId = projectId,
                title = title,
                description = description,
                assignee = assignee,
                evidenceLink = evidenceLink
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _snackbarEvents.tryEmit("Task added")
                    onComplete()
                },
                onFailure = { err ->
                    onError(friendlyErrorMessage(err, "Could not create task."))
                }
            )
        }
    }

    fun updateTask(
        task: TaskItem,
        title: String,
        description: String,
        assigneeId: String,
        assigneeName: String,
        status: TaskStatus,
        evidenceLink: String,
        onComplete: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateTask(
                userId = currentUserId,
                taskId = task.id,
                title = title,
                description = description,
                assigneeId = assigneeId,
                assigneeName = assigneeName,
                status = status,
                evidenceLink = evidenceLink
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _snackbarEvents.tryEmit("Task updated")
                    onComplete()
                },
                onFailure = { err ->
                    onError(friendlyErrorMessage(err, "Could not update task."))
                }
            )
        }
    }

    fun deleteTask(task: TaskItem, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteTask(currentUserId, task.id)
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _snackbarEvents.tryEmit("Task deleted")
                    onComplete()
                },
                onFailure = { err ->
                    _snackbarEvents.tryEmit(friendlyErrorMessage(err, "Could not delete task."))
                }
            )
        }
    }

    fun sendMessage(
        senderProfile: UserProfile,
        projectId: String,
        text: String,
        onComplete: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.sendMessage(
                userId = currentUserId,
                senderName = senderProfile.fullName,
                senderRole = senderProfile.accountRole,
                projectId = projectId,
                text = text,
                messageType = ChatMessage.MESSAGE_TYPE_CHAT
            )
            _isBusy.value = false
            result.fold(
                onSuccess = { onComplete() },
                onFailure = { err ->
                    onError(friendlyErrorMessage(err, "Could not send message."))
                }
            )
        }
    }

    // ==================== STEP 4 ACTIONS ====================

    fun sendMentorFeedback(
        mentorProfile: UserProfile,
        projectId: String,
        text: String,
        onComplete: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.sendMessage(
                userId = currentUserId,
                senderName = mentorProfile.fullName,
                senderRole = mentorProfile.accountRole,
                projectId = projectId,
                text = text,
                messageType = ChatMessage.MESSAGE_TYPE_FEEDBACK
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _snackbarEvents.tryEmit("Feedback posted to workspace")
                    onComplete()
                },
                onFailure = { err ->
                    onError(friendlyErrorMessage(err, "Could not post feedback."))
                }
            )
        }
    }

    fun requestMentor(
        ownerProfile: UserProfile,
        project: Project,
        mentor: UserProfile,
        note: String,
        onComplete: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.requestMentor(
                ownerId = currentUserId,
                ownerProfile = ownerProfile,
                project = project,
                mentor = mentor,
                note = note
            )
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _snackbarEvents.tryEmit("Requested ${mentor.fullName} for ${project.title}")
                    onComplete()
                },
                onFailure = { err ->
                    onError(friendlyErrorMessage(err, "Could not send mentor request."))
                }
            )
        }
    }

    fun withdrawMentorRequest(request: MentorRequest) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.withdrawMentorRequest(currentUserId, request.id)
            _isBusy.value = false
            result.fold(
                onSuccess = { _snackbarEvents.tryEmit("Cancelled request to ${request.mentorName}") },
                onFailure = { err -> _snackbarEvents.tryEmit(friendlyErrorMessage(err, "Could not cancel request.")) }
            )
        }
    }

    fun acceptMentorRequest(request: MentorRequest) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.acceptMentorRequest(currentUserId, request)
            _isBusy.value = false
            result.fold(
                onSuccess = { _snackbarEvents.tryEmit("You are now mentoring ${request.projectTitle}") },
                onFailure = { err -> _snackbarEvents.tryEmit(friendlyErrorMessage(err, "Could not accept mentorship request.")) }
            )
        }
    }

    fun declineMentorRequest(request: MentorRequest) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.declineMentorRequest(currentUserId, request.id)
            _isBusy.value = false
            result.fold(
                onSuccess = { _snackbarEvents.tryEmit("Declined ${request.projectTitle}") },
                onFailure = { err -> _snackbarEvents.tryEmit(friendlyErrorMessage(err, "Could not decline request.")) }
            )
        }
    }

    private fun friendlyErrorMessage(err: Throwable, fallback: String): String {
        val fsError = generateSequence(err) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        return when {
            fsError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Action denied by server rules."
            fsError?.code == FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Network unavailable. Please try again."
            err is IllegalArgumentException || err is IllegalStateException ->
                err.message ?: fallback
            else -> fallback
        }
    }
}

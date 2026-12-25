package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AccountRole(val raw: String, val label: String) {
    STUDENT("student", "Student"),
    MENTOR("mentor", "Mentor");

    companion object {
        fun fromRaw(raw: String?): AccountRole? =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) }
    }
}

enum class ApprovalStatus(val raw: String, val label: String) {
    PENDING("pending", "Pending Approval"),
    APPROVED("approved", "Approved"),
    DECLINED("declined", "Declined");

    companion object {
        fun fromRaw(raw: String?): ApprovalStatus =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class ProjectCategory(val label: String) {
    HACKATHON("Hackathon"),
    ACADEMIC("Academic"),
    OPEN_SOURCE("Open Source");

    companion object {
        fun fromRaw(raw: String?): ProjectCategory =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) } ?: HACKATHON
    }
}

enum class ProjectStatus(val raw: String, val label: String) {
    OPEN("open", "Open"),
    FULL("full", "Full"),
    CLOSED("closed", "Closed");

    companion object {
        fun fromRaw(raw: String?): ProjectStatus =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) } ?: OPEN
    }
}

enum class JoinRequestStatus(val raw: String, val label: String) {
    PENDING("pending", "Pending"),
    ACCEPTED("accepted", "Accepted"),
    DECLINED("declined", "Declined");

    companion object {
        fun fromRaw(raw: String?): JoinRequestStatus =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

/**
 * Shared public user profile stored in `/users/{userId}`.
 * - Never stores email addresses.
 * - `role` is selected once at onboarding and cannot be changed by the user.
 * - `approvalStatus` is admin-managed only; clients never write this field.
 */
@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = AccountRole.STUDENT.raw,
    val approvalStatus: String = "",
    val fullName: String = "",
    val college: String = "",
    val degree: String = "",
    val batchYear: String = "",
    val headline: String = "",
    val skills: List<String> = emptyList(),
    val mentorRoleTitle: String = "",
    val mentorOrganization: String = "",
    val mentorTopics: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val accountRole: AccountRole
        get() = AccountRole.fromRaw(role) ?: AccountRole.STUDENT

    val isMentorRole: Boolean
        get() = accountRole == AccountRole.MENTOR

    val mentorApprovalStatus: ApprovalStatus
        get() = ApprovalStatus.fromRaw(approvalStatus)

    val isApprovedMentor: Boolean
        get() = isMentorRole && mentorApprovalStatus == ApprovalStatus.APPROVED

    val isPendingMentor: Boolean
        get() = isMentorRole && mentorApprovalStatus != ApprovalStatus.APPROVED

    fun toStudentCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("role", AccountRole.STUDENT.raw)
        put("fullName", fullName)
        if (college.isNotBlank()) put("college", college)
        if (degree.isNotBlank()) put("degree", degree)
        if (batchYear.isNotBlank()) put("batchYear", batchYear)
        if (headline.isNotBlank()) put("headline", headline)
        if (skills.isNotEmpty()) put("skills", skills)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    fun toMentorCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("role", AccountRole.MENTOR.raw)
        put("fullName", fullName)
        if (headline.isNotBlank()) put("headline", headline)
        if (mentorRoleTitle.isNotBlank()) put("mentorRoleTitle", mentorRoleTitle)
        if (mentorOrganization.isNotBlank()) put("mentorOrganization", mentorOrganization)
        if (mentorTopics.isNotEmpty()) put("mentorTopics", mentorTopics)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

/**
 * Shared project document in `/projects/{projectId}`.
 */
@Keep
@IgnoreExtraProperties
data class Project(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val title: String = "",
    val brief: String = "",
    val category: String = ProjectCategory.HACKATHON.label,
    val openRoles: List<String> = emptyList(),
    val teamSize: Long = 4L,
    val filledSeats: Long = 1L,
    val beginnerFriendly: Boolean = false,
    val memberUids: List<String> = emptyList(),
    val status: String = ProjectStatus.OPEN.raw,
    val lastJoinedMemberId: String = "",
    val lastRemovedMemberId: String = "",
    val mentorUid: String = "",
    val mentorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val projectStatus: ProjectStatus
        get() = ProjectStatus.fromRaw(status)

    val projectCategory: ProjectCategory
        get() = ProjectCategory.fromRaw(category)

    val hasOpenSeat: Boolean
        get() = projectStatus == ProjectStatus.OPEN && filledSeats < teamSize

    fun toCreateMap(): Map<String, Any> = mapOf(
        "ownerId" to ownerId,
        "ownerName" to ownerName,
        "title" to title,
        "brief" to brief,
        "category" to category,
        "openRoles" to openRoles,
        "teamSize" to teamSize,
        "filledSeats" to 1L,
        "beginnerFriendly" to beginnerFriendly,
        "memberUids" to listOf(ownerId),
        "status" to ProjectStatus.OPEN.raw,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

/**
 * Membership record in `/projects/{projectId}/members/{userId}`.
 */
@Keep
@IgnoreExtraProperties
data class ProjectMember(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val projectOwnerId: String = "",
    val userId: String = "",
    val fullName: String = "",
    val memberRole: String = "member",
    val assignedRole: String = "",
    val joinRequestId: String = "",
    @ServerTimestamp val joinedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("projectId", projectId)
        put("projectOwnerId", projectOwnerId)
        put("userId", userId)
        put("fullName", fullName)
        put("memberRole", memberRole)
        put("assignedRole", assignedRole)
        if (joinRequestId.isNotBlank()) put("joinRequestId", joinRequestId)
        put("joinedAt", FieldValue.serverTimestamp())
    }
}

/**
 * Team join application in `/joinRequests/{projectId}_{applicantId}`.
 */
@Keep
@IgnoreExtraProperties
data class JoinRequest(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val projectTitle: String = "",
    val ownerId: String = "",
    val applicantId: String = "",
    val applicantName: String = "",
    val applicantDegree: String = "",
    val applicantSkills: List<String> = emptyList(),
    val requestedRole: String = "",
    val pitchNote: String = "",
    val status: String = JoinRequestStatus.PENDING.raw,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val decisionStatus: JoinRequestStatus
        get() = JoinRequestStatus.fromRaw(status)

    fun toCreateMap(): Map<String, Any> = buildMap {
        put("projectId", projectId)
        put("projectTitle", projectTitle)
        put("ownerId", ownerId)
        put("applicantId", applicantId)
        put("applicantName", applicantName)
        if (applicantDegree.isNotBlank()) put("applicantDegree", applicantDegree)
        if (applicantSkills.isNotEmpty()) put("applicantSkills", applicantSkills)
        put("requestedRole", requestedRole)
        if (pitchNote.isNotBlank()) put("pitchNote", pitchNote)
        put("status", JoinRequestStatus.PENDING.raw)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

enum class TaskStatus(val raw: String, val label: String) {
    TODO("todo", "To Do"),
    IN_PROGRESS("in_progress", "In Progress"),
    DONE("done", "Done");

    companion object {
        fun fromRaw(raw: String?): TaskStatus =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) } ?: TODO
    }
}

/**
 * Shared workspace task in `/tasks/{taskId}`.
 * Visible only to project team members and the accepted mentor.
 */
@Keep
@IgnoreExtraProperties
data class TaskItem(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val title: String = "",
    val description: String = "",
    val assigneeId: String = "",
    val assigneeName: String = "",
    val status: String = TaskStatus.TODO.raw,
    val evidenceLink: String = "",
    val createdById: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val taskStatus: TaskStatus
        get() = TaskStatus.fromRaw(status)

    fun toCreateMap(): Map<String, Any> = buildMap {
        put("projectId", projectId)
        put("title", title)
        if (description.isNotBlank()) put("description", description)
        put("assigneeId", assigneeId)
        put("assigneeName", assigneeName)
        put("status", TaskStatus.TODO.raw)
        if (evidenceLink.isNotBlank()) put("evidenceLink", evidenceLink)
        put("createdById", createdById)
        put("createdByName", createdByName)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

/**
 * Shared workspace chat message in `/messages/{messageId}`.
 * Immutable once sent; visible and writable only to members and the accepted mentor.
 */
@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: String = AccountRole.STUDENT.raw,
    val messageType: String = MESSAGE_TYPE_CHAT,
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val isMentorMessage: Boolean
        get() = AccountRole.fromRaw(senderRole) == AccountRole.MENTOR

    val isFeedback: Boolean
        get() = messageType == MESSAGE_TYPE_FEEDBACK

    fun toCreateMap(): Map<String, Any> = buildMap {
        put("projectId", projectId)
        put("senderId", senderId)
        put("senderName", senderName)
        put("senderRole", senderRole)
        if (messageType == MESSAGE_TYPE_FEEDBACK) put("messageType", MESSAGE_TYPE_FEEDBACK)
        put("text", text)
        put("createdAt", FieldValue.serverTimestamp())
    }

    companion object {
        const val MESSAGE_TYPE_CHAT = "chat"
        const val MESSAGE_TYPE_FEEDBACK = "feedback"
    }
}

enum class MentorRequestStatus(val raw: String, val label: String) {
    PENDING("pending", "Pending"),
    ACCEPTED("accepted", "Accepted"),
    DECLINED("declined", "Declined");

    companion object {
        fun fromRaw(raw: String?): MentorRequestStatus =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

/**
 * Mentorship request in `/mentorRequests/{projectId}_{mentorId}`.
 * Only a project owner can request an approved mentor.
 * Only the target approved mentor can accept (atomically setting project.mentorUid) or decline.
 */
@Keep
@IgnoreExtraProperties
data class MentorRequest(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val projectTitle: String = "",
    val projectCategory: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val mentorId: String = "",
    val mentorName: String = "",
    val note: String = "",
    val status: String = MentorRequestStatus.PENDING.raw,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val decisionStatus: MentorRequestStatus
        get() = MentorRequestStatus.fromRaw(status)

    fun toCreateMap(): Map<String, Any> = buildMap {
        put("projectId", projectId)
        put("projectTitle", projectTitle)
        if (projectCategory.isNotBlank()) put("projectCategory", projectCategory)
        put("ownerId", ownerId)
        put("ownerName", ownerName)
        put("mentorId", mentorId)
        put("mentorName", mentorName)
        if (note.isNotBlank()) put("note", note)
        put("status", MentorRequestStatus.PENDING.raw)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}



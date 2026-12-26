package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AccountRole
import com.example.data.model.ChatMessage
import com.example.data.model.JoinRequest
import com.example.data.model.JoinRequestStatus
import com.example.data.model.MentorRequest
import com.example.data.model.MentorRequestStatus
import com.example.data.model.Project
import com.example.data.model.ProjectCategory
import com.example.data.model.ProjectMember
import com.example.data.model.ProjectStatus
import com.example.data.model.TaskItem
import com.example.data.model.TaskStatus
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val CHARUSAT_DOMAIN = "@charusat.edu.in"

fun isVerifiedCharusatEmail(email: String?, isEmailVerified: Boolean): Boolean {
    if (!isEmailVerified || email.isNullOrBlank()) return false
    val normalized = email.trim().lowercase()
    return normalized.endsWith(CHARUSAT_DOMAIN) &&
        normalized.substringBefore("@").isNotEmpty() &&
        normalized.count { it == '@' } == 1
}

class NexusRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireSignedInUser(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google first.")
        check(uid == expectedUserId) { "Active account changed; please try again." }
        return uid
    }

    private inline fun <T> Flow<T>.guardStream(userId: String, op: OperationType, path: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == userId) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // ==================== STEP 1: USERS & ROLES ====================

    fun observeUserProfile(userId: String): Flow<UserProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .guardStream(userId, OperationType.GET, "users/$userId")

    suspend fun refreshUserProfile(userId: String): Result<UserProfile?> {
        val docRef = db.collection("users").document(userId)
        return try {
            requireSignedInUser(userId)
            val snapshot = docRef.get(Source.SERVER).await()
            val profile = if (snapshot.exists()) {
                snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                null
            }
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun createStudentProfile(
        userId: String,
        fullName: String,
        college: String,
        degree: String,
        batchYear: String,
        headline: String,
        skills: List<String>
    ): Result<Unit> {
        val docRef = db.collection("users").document(userId)
        return try {
            requireSignedInUser(userId)
            val user = auth.currentUser
                ?: return Result.failure(IllegalStateException("Please sign in with Google first."))
            if (!isVerifiedCharusatEmail(user.email, user.isEmailVerified)) {
                return Result.failure(
                    IllegalArgumentException("Student accounts require a verified @charusat.edu.in Google account.")
                )
            }

            val cleanName = fullName.trim()
            val cleanCollege = college.trim()
            val cleanDegree = degree.trim()
            val cleanBatch = batchYear.trim()
            val cleanHeadline = headline.trim()
            val cleanSkills = skills.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(15)

            require(cleanName.length in 1..80) { "Full name must be 1 to 80 characters." }
            require(cleanCollege.length <= 80) { "College must be 80 characters or fewer." }
            require(cleanDegree.length <= 80) { "Degree must be 80 characters or fewer." }
            require(cleanBatch.length <= 10) { "Batch year must be 10 characters or fewer." }
            require(cleanHeadline.length <= 120) { "Headline must be 120 characters or fewer." }

            val profile = UserProfile(
                userId = userId,
                fullName = cleanName,
                college = cleanCollege,
                degree = cleanDegree,
                batchYear = cleanBatch,
                headline = cleanHeadline,
                skills = cleanSkills
            )
            docRef.set(profile.toStudentCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun createMentorProfile(
        userId: String,
        fullName: String,
        roleTitle: String,
        organization: String,
        topics: List<String>,
        headline: String
    ): Result<Unit> {
        val docRef = db.collection("users").document(userId)
        return try {
            requireSignedInUser(userId)
            val user = auth.currentUser
                ?: return Result.failure(IllegalStateException("Please sign in with Google first."))
            if (!user.isEmailVerified) {
                return Result.failure(
                    IllegalArgumentException("Please use a verified Google account to apply as a mentor.")
                )
            }

            val cleanName = fullName.trim()
            val cleanRoleTitle = roleTitle.trim()
            val cleanOrg = organization.trim()
            val cleanHeadline = headline.trim()
            val cleanTopics = topics.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(10)

            require(cleanName.length in 1..80) { "Full name must be 1 to 80 characters." }
            require(cleanRoleTitle.length in 1..80) { "Role or title is required (up to 80 characters)." }
            require(cleanOrg.length in 1..80) { "Organization is required (up to 80 characters)." }
            require(cleanHeadline.length <= 120) { "Bio must be 120 characters or fewer." }
            require(cleanTopics.isNotEmpty()) { "Add at least one expertise topic." }

            val profile = UserProfile(
                userId = userId,
                fullName = cleanName,
                headline = cleanHeadline,
                mentorRoleTitle = cleanRoleTitle,
                mentorOrganization = cleanOrg,
                mentorTopics = cleanTopics
            )
            docRef.set(profile.toMentorCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateStudentProfile(
        userId: String,
        fullName: String,
        college: String,
        degree: String,
        batchYear: String,
        headline: String
    ): Result<Unit> {
        val docRef = db.collection("users").document(userId)
        return try {
            requireSignedInUser(userId)
            val cleanName = fullName.trim()
            val cleanCollege = college.trim()
            val cleanDegree = degree.trim()
            val cleanBatch = batchYear.trim()
            val cleanHeadline = headline.trim()

            require(cleanName.length in 1..80) { "Full name must be 1 to 80 characters." }
            require(cleanCollege.length <= 80) { "College must be 80 characters or fewer." }
            require(cleanDegree.length <= 80) { "Degree must be 80 characters or fewer." }
            require(cleanBatch.length <= 10) { "Batch year must be 10 characters or fewer." }
            require(cleanHeadline.length <= 120) { "Headline must be 120 characters or fewer." }

            docRef.update(
                mapOf(
                    "fullName" to cleanName,
                    "college" to cleanCollege,
                    "degree" to cleanDegree,
                    "batchYear" to cleanBatch,
                    "headline" to cleanHeadline,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateMentorProfile(
        userId: String,
        fullName: String,
        roleTitle: String,
        organization: String,
        topics: List<String>,
        headline: String
    ): Result<Unit> {
        val docRef = db.collection("users").document(userId)
        return try {
            requireSignedInUser(userId)
            val cleanName = fullName.trim()
            val cleanRoleTitle = roleTitle.trim()
            val cleanOrg = organization.trim()
            val cleanHeadline = headline.trim()
            val cleanTopics = topics.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(10)

            require(cleanName.length in 1..80) { "Full name must be 1 to 80 characters." }
            require(cleanRoleTitle.length in 1..80) { "Role or title is required (up to 80 characters)." }
            require(cleanOrg.length in 1..80) { "Organization is required (up to 80 characters)." }
            require(cleanHeadline.length <= 120) { "Bio must be 120 characters or fewer." }
            require(cleanTopics.isNotEmpty()) { "Add at least one expertise topic." }

            docRef.update(
                mapOf(
                    "fullName" to cleanName,
                    "mentorRoleTitle" to cleanRoleTitle,
                    "mentorOrganization" to cleanOrg,
                    "mentorTopics" to cleanTopics,
                    "headline" to cleanHeadline,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateSkills(userId: String, skills: List<String>): Result<Unit> {
        val docRef = db.collection("users").document(userId)
        return try {
            requireSignedInUser(userId)
            val cleanSkills = skills.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(15)
            docRef.update(
                mapOf(
                    "skills" to cleanSkills,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    // ==================== STEP 2: PROJECTS & JOIN REQUESTS ====================

    fun observeProjects(userId: String): Flow<List<Project>> =
        db.collection("projects")
            .whereIn("status", listOf(ProjectStatus.OPEN.raw, ProjectStatus.FULL.raw))
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Project::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .guardStream(userId, OperationType.LIST, "projects")

    fun observeMyApplications(userId: String): Flow<List<JoinRequest>> =
        db.collection("joinRequests")
            .whereEqualTo("applicantId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(JoinRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .guardStream(userId, OperationType.LIST, "joinRequests?applicantId")

    fun observeIncomingJoinRequests(userId: String): Flow<List<JoinRequest>> =
        db.collection("joinRequests")
            .whereEqualTo("ownerId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(JoinRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareBy<JoinRequest> {
                            when (it.decisionStatus) {
                                JoinRequestStatus.PENDING -> 0
                                JoinRequestStatus.ACCEPTED -> 1
                                JoinRequestStatus.DECLINED -> 2
                            }
                        }.thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                    )
            }
            .guardStream(userId, OperationType.LIST, "joinRequests?ownerId")

    suspend fun createProject(
        userId: String,
        ownerName: String,
        title: String,
        brief: String,
        category: ProjectCategory,
        openRoles: List<String>,
        teamSize: Int,
        beginnerFriendly: Boolean
    ): Result<Unit> {
        val projectRef = db.collection("projects").document()
        return try {
            requireSignedInUser(userId)
            val cleanOwnerName = ownerName.trim().take(80)
            val cleanTitle = title.trim()
            val cleanBrief = brief.trim()
            val cleanRoles = openRoles.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(10)

            require(cleanOwnerName.isNotEmpty()) { "Profile name is required." }
            require(cleanTitle.length in 1..80) { "Title must be 1 to 80 characters." }
            require(cleanBrief.length in 1..600) { "Brief must be 1 to 600 characters." }
            require(teamSize in 2..20) { "Team size must be between 2 and 20." }
            require(cleanRoles.isNotEmpty()) { "Add at least one open role." }

            val project = Project(
                ownerId = userId,
                ownerName = cleanOwnerName,
                title = cleanTitle,
                brief = cleanBrief,
                category = category.label,
                openRoles = cleanRoles,
                teamSize = teamSize.toLong(),
                filledSeats = 1L,
                beginnerFriendly = beginnerFriendly,
                memberUids = listOf(userId),
                status = ProjectStatus.OPEN.raw
            )
            val ownerMember = ProjectMember(
                projectId = projectRef.id,
                projectOwnerId = userId,
                userId = userId,
                fullName = cleanOwnerName,
                memberRole = "owner",
                assignedRole = "Owner"
            )

            // Atomic batch creates project AND owner member doc together.
            val batch = db.batch()
            batch.set(projectRef, project.toCreateMap())
            batch.set(projectRef.collection("members").document(userId), ownerMember.toCreateMap())
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, projectRef.path)
            Result.failure(e)
        }
    }

    suspend fun applyToProject(
        userId: String,
        applicantProfile: UserProfile,
        project: Project,
        requestedRole: String,
        pitchNote: String
    ): Result<Unit> {
        val requestId = "${project.id}_$userId"
        val docRef = db.collection("joinRequests").document(requestId)
        return try {
            requireSignedInUser(userId)
            require(project.id.isNotBlank()) { "Invalid project." }
            require(project.ownerId != userId) { "You cannot apply to your own project." }
            require(project.projectStatus != ProjectStatus.CLOSED) { "This project is closed and not accepting applications." }
            require(project.hasOpenSeat) { "This project is already full." }
            require(userId !in project.memberUids) { "You are already a member of this project." }

            val cleanRole = requestedRole.trim().take(40)
            require(cleanRole in project.openRoles) { "Please select one of the project's open roles." }
            val cleanPitch = pitchNote.trim()
            require(cleanPitch.length <= 300) { "Pitch note must be 300 characters or fewer." }

            val existing = docRef.get().await()
            if (existing.exists()) {
                val status = existing.getString("status").orEmpty()
                val canResubmit = status == JoinRequestStatus.DECLINED.raw ||
                    status == JoinRequestStatus.ACCEPTED.raw
                if (!canResubmit) {
                    throw IllegalStateException("You already have a $status application for this project.")
                }
                docRef.update(
                    mapOf(
                        "projectTitle" to project.title.take(80),
                        "applicantName" to applicantProfile.fullName.trim().take(80),
                        "applicantDegree" to applicantProfile.degree.trim().take(80),
                        "applicantSkills" to applicantProfile.skills.take(15),
                        "requestedRole" to cleanRole,
                        "pitchNote" to cleanPitch,
                        "status" to JoinRequestStatus.PENDING.raw,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val req = JoinRequest(
                    projectId = project.id,
                    projectTitle = project.title.take(80),
                    ownerId = project.ownerId,
                    applicantId = userId,
                    applicantName = applicantProfile.fullName.trim().take(80),
                    applicantDegree = applicantProfile.degree.trim().take(80),
                    applicantSkills = applicantProfile.skills.take(15),
                    requestedRole = cleanRole,
                    pitchNote = cleanPitch,
                    status = JoinRequestStatus.PENDING.raw
                )
                docRef.set(req.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun withdrawJoinRequest(userId: String, requestId: String): Result<Unit> {
        val docRef = db.collection("joinRequests").document(requestId)
        return try {
            requireSignedInUser(userId)
            require(requestId.isNotBlank()) { "Invalid request." }
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun acceptJoinRequest(ownerId: String, request: JoinRequest): Result<Unit> {
        val projectRef = db.collection("projects").document(request.projectId)
        val requestRef = db.collection("joinRequests").document(request.id)
        val memberRef = projectRef.collection("members").document(request.applicantId)
        val applicantUserRef = db.collection("users").document(request.applicantId)

        return try {
            requireSignedInUser(ownerId)
            db.runTransaction { tx ->
                // All reads before all writes.
                val projectSnap = tx.get(projectRef)
                val reqSnap = tx.get(requestRef)
                val applicantSnap = tx.get(applicantUserRef)

                if (!projectSnap.exists()) {
                    throw IllegalStateException("Project no longer exists.")
                }
                if (!reqSnap.exists()) {
                    throw IllegalStateException("Application no longer exists.")
                }

                val projectOwnerId = projectSnap.getString("ownerId").orEmpty()
                if (projectOwnerId != ownerId) {
                    throw IllegalStateException("Only the project owner can accept applications.")
                }
                val projectStatus = projectSnap.getString("status").orEmpty()
                if (projectStatus != ProjectStatus.OPEN.raw) {
                    throw IllegalStateException("This project is no longer open for new members.")
                }
                val reqStatus = reqSnap.getString("status").orEmpty()
                if (reqStatus != JoinRequestStatus.PENDING.raw) {
                    throw IllegalStateException("This application has already been reviewed.")
                }

                val teamSize = projectSnap.getLong("teamSize") ?: 0L
                val filledSeats = projectSnap.getLong("filledSeats") ?: 0L
                if (filledSeats >= teamSize) {
                    throw IllegalStateException("This team is already full.")
                }

                @Suppress("UNCHECKED_CAST")
                val existingMembers = (projectSnap.get("memberUids") as? List<String>).orEmpty()
                if (request.applicantId in existingMembers) {
                    throw IllegalStateException("This student is already on the team.")
                }

                val canonicalApplicantName = applicantSnap.getString("fullName")
                    ?.takeIf { it.isNotBlank() }
                    ?: request.applicantName.take(80)

                val newFilled = filledSeats + 1L
                val newStatus = if (newFilled >= teamSize) ProjectStatus.FULL.raw else ProjectStatus.OPEN.raw
                val newMemberUids = existingMembers + request.applicantId

                val member = ProjectMember(
                    projectId = request.projectId,
                    projectOwnerId = ownerId,
                    userId = request.applicantId,
                    fullName = canonicalApplicantName,
                    memberRole = "member",
                    assignedRole = request.requestedRole.take(40),
                    joinRequestId = request.id
                )

                // Atomic writes: project seat/members update + member doc + joinRequest status update.
                tx.update(
                    projectRef,
                    mapOf(
                        "filledSeats" to newFilled,
                        "memberUids" to newMemberUids,
                        "status" to newStatus,
                        "lastJoinedMemberId" to request.applicantId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(memberRef, member.toCreateMap())
                tx.update(
                    requestRef,
                    mapOf(
                        "status" to JoinRequestStatus.ACCEPTED.raw,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, projectRef.path)
            Result.failure(e)
        }
    }

    suspend fun declineJoinRequest(ownerId: String, requestId: String): Result<Unit> {
        val requestRef = db.collection("joinRequests").document(requestId)
        return try {
            requireSignedInUser(ownerId)
            require(requestId.isNotBlank()) { "Invalid request." }
            requestRef.update(
                mapOf(
                    "status" to JoinRequestStatus.DECLINED.raw,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, requestRef.path)
            Result.failure(e)
        }
    }

    suspend fun leaveProject(memberId: String, project: Project): Result<Unit> =
        removeMemberInternal(actorId = memberId, project = project, targetUid = memberId)

    suspend fun removeMember(ownerId: String, project: Project, member: ProjectMember): Result<Unit> =
        removeMemberInternal(actorId = ownerId, project = project, targetUid = member.userId)

    private suspend fun removeMemberInternal(
        actorId: String,
        project: Project,
        targetUid: String
    ): Result<Unit> {
        val projectRef = db.collection("projects").document(project.id)
        val memberRef = projectRef.collection("members").document(targetUid)
        val ownerUserRef = db.collection("users").document(project.ownerId)

        return try {
            requireSignedInUser(actorId)
            require(project.id.isNotBlank()) { "Invalid project." }
            require(targetUid != project.ownerId) { "The project owner cannot leave or be removed. Close the project instead." }
            require(actorId == project.ownerId || actorId == targetUid) { "You do not have permission to remove this member." }

            // Collect tasks assigned to targetUid before starting the transaction (Firestore client
            // transactions cannot run queries inside the lambda).
            val taskRefs = db.collection("tasks")
                .whereEqualTo("projectId", project.id)
                .whereEqualTo("assigneeId", targetUid)
                .get()
                .await()
                .documents
                .map { it.reference }

            db.runTransaction { tx ->
                // All reads first.
                val projectSnap = tx.get(projectRef)
                val memberSnap = tx.get(memberRef)
                val ownerSnap = tx.get(ownerUserRef)
                val taskSnaps = taskRefs.map { tx.get(it) }

                if (!projectSnap.exists()) throw IllegalStateException("Project no longer exists.")
                val currentOwnerId = projectSnap.getString("ownerId").orEmpty()
                if (targetUid == currentOwnerId) {
                    throw IllegalStateException("The project owner cannot leave or be removed.")
                }
                if (actorId != currentOwnerId && actorId != targetUid) {
                    throw IllegalStateException("You do not have permission to remove this member.")
                }

                @Suppress("UNCHECKED_CAST")
                val memberUids = (projectSnap.get("memberUids") as? List<String>).orEmpty()
                if (targetUid !in memberUids) {
                    throw IllegalStateException("This user is no longer a member of the team.")
                }

                val filledSeats = projectSnap.getLong("filledSeats") ?: memberUids.size.toLong()
                val currentStatus = projectSnap.getString("status").orEmpty()
                val newFilled = filledSeats - 1L
                val newMemberUids = memberUids.filterNot { it == targetUid }
                val newStatus = if (currentStatus == ProjectStatus.CLOSED.raw) {
                    ProjectStatus.CLOSED.raw
                } else {
                    ProjectStatus.OPEN.raw
                }

                val ownerFullName = ownerSnap.getString("fullName")
                    ?.takeIf { it.isNotBlank() }
                    ?: projectSnap.getString("ownerName").orEmpty().take(80)

                // All writes after all reads.
                tx.update(
                    projectRef,
                    mapOf(
                        "filledSeats" to newFilled,
                        "memberUids" to newMemberUids,
                        "status" to newStatus,
                        "lastRemovedMemberId" to targetUid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (memberSnap.exists()) {
                    tx.delete(memberRef)
                }
                taskSnaps.forEach { snap ->
                    if (snap.exists() && snap.getString("assigneeId") == targetUid) {
                        tx.update(
                            snap.reference,
                            mapOf(
                                "assigneeId" to currentOwnerId,
                                "assigneeName" to ownerFullName,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, projectRef.path)
            Result.failure(e)
        }
    }

    suspend fun closeProject(ownerId: String, projectId: String): Result<Unit> {
        val projectRef = db.collection("projects").document(projectId)
        return try {
            requireSignedInUser(ownerId)
            require(projectId.isNotBlank()) { "Invalid project." }
            projectRef.update(
                mapOf(
                    "status" to ProjectStatus.CLOSED.raw,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, projectRef.path)
            Result.failure(e)
        }
    }

    // ==================== STEP 3: WORKSPACE (MEMBERS, TASKS, CHAT) ====================

    fun observeMyProjects(userId: String): Flow<List<Project>> =
        db.collection("projects")
            .whereArrayContains("memberUids", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Project::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
            }
            .guardStream(userId, OperationType.LIST, "projects?memberUids")

    fun observeProjectMembers(userId: String, projectId: String): Flow<List<ProjectMember>> =
        db.collection("projects").document(projectId).collection("members")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ProjectMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareBy<ProjectMember> { if (it.memberRole == "owner") 0 else 1 }
                            .thenBy { it.fullName.lowercase() }
                    )
            }
            .guardStream(userId, OperationType.LIST, "projects/$projectId/members")

    fun observeTasks(userId: String, projectId: String): Flow<List<TaskItem>> =
        db.collection("tasks")
            .whereEqualTo("projectId", projectId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(TaskItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareBy<TaskItem> {
                            when (it.taskStatus) {
                                TaskStatus.IN_PROGRESS -> 0
                                TaskStatus.TODO -> 1
                                TaskStatus.DONE -> 2
                            }
                        }.thenByDescending { it.updatedAt ?: Timestamp(0, 0) }
                    )
            }
            .guardStream(userId, OperationType.LIST, "tasks?projectId")

    fun observeMessages(userId: String, projectId: String): Flow<List<ChatMessage>> =
        db.collection("messages")
            .whereEqualTo("projectId", projectId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt ?: Timestamp(Long.MAX_VALUE / 2, 0) }
            }
            .guardStream(userId, OperationType.LIST, "messages?projectId")

    private fun validateEvidenceLink(raw: String): String {
        val clean = raw.trim()
        if (clean.isEmpty()) return ""
        require(clean.length <= 300) { "Evidence link must be 300 characters or fewer." }
        require(clean.startsWith("http://") || clean.startsWith("https://")) {
            "Evidence link must start with https:// or http://"
        }
        return clean
    }

    suspend fun createTask(
        userId: String,
        creatorName: String,
        projectId: String,
        title: String,
        description: String,
        assignee: ProjectMember,
        evidenceLink: String
    ): Result<Unit> {
        val docRef = db.collection("tasks").document()
        return try {
            requireSignedInUser(userId)
            val cleanTitle = title.trim()
            val cleanDesc = description.trim()
            val cleanLink = validateEvidenceLink(evidenceLink)
            val cleanCreator = creatorName.trim().take(80)

            require(projectId.isNotBlank()) { "Invalid project." }
            require(cleanTitle.length in 1..100) { "Task title must be 1 to 100 characters." }
            require(cleanDesc.length <= 400) { "Notes must be 400 characters or fewer." }
            require(assignee.userId.isNotBlank()) { "Please assign a team member." }
            require(cleanCreator.isNotEmpty()) { "Profile name is required." }

            val assigneeSnap = db.collection("users").document(assignee.userId).get().await()
            val canonicalAssigneeName = assigneeSnap.getString("fullName")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?.take(80)
                ?: assignee.fullName.trim().take(80)

            val task = TaskItem(
                projectId = projectId,
                title = cleanTitle,
                description = cleanDesc,
                assigneeId = assignee.userId,
                assigneeName = canonicalAssigneeName,
                status = TaskStatus.TODO.raw,
                evidenceLink = cleanLink,
                createdById = userId,
                createdByName = cleanCreator
            )
            docRef.set(task.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateTask(
        userId: String,
        taskId: String,
        title: String,
        description: String,
        assigneeId: String,
        assigneeName: String,
        status: TaskStatus,
        evidenceLink: String
    ): Result<Unit> {
        val docRef = db.collection("tasks").document(taskId)
        return try {
            requireSignedInUser(userId)
            val cleanTitle = title.trim()
            val cleanDesc = description.trim()
            val cleanLink = validateEvidenceLink(evidenceLink)
            val cleanAssigneeName = assigneeName.trim().take(80)

            require(taskId.isNotBlank()) { "Invalid task." }
            require(cleanTitle.length in 1..100) { "Task title must be 1 to 100 characters." }
            require(cleanDesc.length <= 400) { "Notes must be 400 characters or fewer." }
            require(assigneeId.isNotBlank() && cleanAssigneeName.isNotEmpty()) { "Please select an assignee." }

            val existingSnap = docRef.get().await()
            val existingAssigneeId = existingSnap.getString("assigneeId").orEmpty()
            val updates = mutableMapOf<String, Any>(
                "title" to cleanTitle,
                "description" to cleanDesc,
                "status" to status.raw,
                "evidenceLink" to cleanLink,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (assigneeId != existingAssigneeId) {
                val assigneeSnap = db.collection("users").document(assigneeId).get().await()
                val canonicalAssigneeName = assigneeSnap.getString("fullName")
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?.take(80)
                    ?: cleanAssigneeName
                updates["assigneeId"] = assigneeId
                updates["assigneeName"] = canonicalAssigneeName
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(userId: String, taskId: String): Result<Unit> {
        val docRef = db.collection("tasks").document(taskId)
        return try {
            requireSignedInUser(userId)
            require(taskId.isNotBlank()) { "Invalid task." }
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        userId: String,
        senderName: String,
        senderRole: AccountRole,
        projectId: String,
        text: String,
        messageType: String = ChatMessage.MESSAGE_TYPE_CHAT
    ): Result<Unit> {
        val docRef = db.collection("messages").document()
        return try {
            requireSignedInUser(userId)
            val cleanText = text.trim()
            val cleanSender = senderName.trim().take(80)
            require(projectId.isNotBlank()) { "Invalid project." }
            require(cleanText.length in 1..1000) { "Message must be 1 to 1000 characters." }
            require(cleanSender.isNotEmpty()) { "Profile name is required." }
            require(
                messageType == ChatMessage.MESSAGE_TYPE_CHAT ||
                    (messageType == ChatMessage.MESSAGE_TYPE_FEEDBACK && senderRole == AccountRole.MENTOR)
            ) { "Only the accepted mentor can post written feedback." }

            val msg = ChatMessage(
                projectId = projectId,
                senderId = userId,
                senderName = cleanSender,
                senderRole = senderRole.raw,
                messageType = messageType,
                text = cleanText
            )
            docRef.set(msg.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    // ==================== STEP 4: MENTORING ====================

    fun observeApprovedMentors(userId: String): Flow<List<UserProfile>> =
        db.collection("users")
            .whereEqualTo("role", AccountRole.MENTOR.raw)
            .whereEqualTo("approvalStatus", "approved")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.fullName.lowercase() }
            }
            .guardStream(userId, OperationType.LIST, "users?approvedMentors")

    fun observeSentMentorRequests(userId: String): Flow<List<MentorRequest>> =
        db.collection("mentorRequests")
            .whereEqualTo("ownerId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(MentorRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .guardStream(userId, OperationType.LIST, "mentorRequests?ownerId")

    fun observeIncomingMentorRequests(userId: String): Flow<List<MentorRequest>> =
        db.collection("mentorRequests")
            .whereEqualTo("mentorId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(MentorRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareBy<MentorRequest> {
                            when (it.decisionStatus) {
                                MentorRequestStatus.PENDING -> 0
                                MentorRequestStatus.ACCEPTED -> 1
                                MentorRequestStatus.DECLINED -> 2
                            }
                        }.thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                    )
            }
            .guardStream(userId, OperationType.LIST, "mentorRequests?mentorId")

    fun observeMentoredProjects(userId: String): Flow<List<Project>> =
        db.collection("projects")
            .whereEqualTo("mentorUid", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Project::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
            }
            .guardStream(userId, OperationType.LIST, "projects?mentorUid")

    suspend fun requestMentor(
        ownerId: String,
        ownerProfile: UserProfile,
        project: Project,
        mentor: UserProfile,
        note: String
    ): Result<Unit> {
        val requestId = "${project.id}_${mentor.userId}"
        val docRef = db.collection("mentorRequests").document(requestId)
        return try {
            requireSignedInUser(ownerId)
            require(project.ownerId == ownerId) { "Only the project owner can request a mentor." }
            require(project.projectStatus != ProjectStatus.CLOSED) { "Closed projects cannot request a mentor." }
            require(project.mentorUid.isBlank()) { "This project already has an accepted mentor." }
            require(mentor.isApprovedMentor) { "Only approved mentors can be requested." }
            val cleanNote = note.trim()
            require(cleanNote.length <= 300) { "Note must be 300 characters or fewer." }

            val existing = docRef.get().await()
            if (existing.exists()) {
                val status = existing.getString("status").orEmpty()
                if (status != MentorRequestStatus.DECLINED.raw) {
                    throw IllegalStateException("You already have a $status mentorship request for this project.")
                }
                docRef.update(
                    mapOf(
                        "projectTitle" to project.title.take(80),
                        "projectCategory" to project.category.take(40),
                        "ownerName" to ownerProfile.fullName.trim().take(80),
                        "mentorName" to mentor.fullName.trim().take(80),
                        "note" to cleanNote,
                        "status" to MentorRequestStatus.PENDING.raw,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val req = MentorRequest(
                    projectId = project.id,
                    projectTitle = project.title.take(80),
                    projectCategory = project.category.take(40),
                    ownerId = ownerId,
                    ownerName = ownerProfile.fullName.trim().take(80),
                    mentorId = mentor.userId,
                    mentorName = mentor.fullName.trim().take(80),
                    note = cleanNote,
                    status = MentorRequestStatus.PENDING.raw
                )
                docRef.set(req.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun withdrawMentorRequest(ownerId: String, requestId: String): Result<Unit> {
        val docRef = db.collection("mentorRequests").document(requestId)
        return try {
            requireSignedInUser(ownerId)
            require(requestId.isNotBlank()) { "Invalid request." }
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun acceptMentorRequest(mentorId: String, request: MentorRequest): Result<Unit> {
        val projectRef = db.collection("projects").document(request.projectId)
        val requestRef = db.collection("mentorRequests").document(request.id)
        val mentorUserRef = db.collection("users").document(mentorId)
        return try {
            requireSignedInUser(mentorId)
            db.runTransaction { tx ->
                // All reads before writes.
                val projectSnap = tx.get(projectRef)
                val reqSnap = tx.get(requestRef)
                val mentorSnap = tx.get(mentorUserRef)

                if (!projectSnap.exists()) throw IllegalStateException("Project no longer exists.")
                if (!reqSnap.exists()) throw IllegalStateException("Mentorship request no longer exists.")

                val targetMentorId = reqSnap.getString("mentorId").orEmpty()
                if (targetMentorId != mentorId) {
                    throw IllegalStateException("Only the requested mentor can accept.")
                }
                if (reqSnap.getString("status") != MentorRequestStatus.PENDING.raw) {
                    throw IllegalStateException("This request has already been reviewed.")
                }
                if (projectSnap.getString("status") == ProjectStatus.CLOSED.raw) {
                    throw IllegalStateException("This project has been closed.")
                }
                val existingMentor = projectSnap.getString("mentorUid").orEmpty()
                if (existingMentor.isNotBlank()) {
                    throw IllegalStateException("This project already has a mentor.")
                }

                val canonicalMentorName = mentorSnap.getString("fullName")
                    ?.takeIf { it.isNotBlank() }
                    ?: request.mentorName.take(80)

                // Atomic writes: attach mentorUid on project + mark request accepted.
                tx.update(
                    projectRef,
                    mapOf(
                        "mentorUid" to mentorId,
                        "mentorName" to canonicalMentorName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    requestRef,
                    mapOf(
                        "status" to MentorRequestStatus.ACCEPTED.raw,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, projectRef.path)
            Result.failure(e)
        }
    }

    suspend fun declineMentorRequest(mentorId: String, requestId: String): Result<Unit> {
        val requestRef = db.collection("mentorRequests").document(requestId)
        return try {
            requireSignedInUser(mentorId)
            require(requestId.isNotBlank()) { "Invalid request." }
            requestRef.update(
                mapOf(
                    "status" to MentorRequestStatus.DECLINED.raw,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, requestRef.path)
            Result.failure(e)
        }
    }
}


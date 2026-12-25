package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.auth.signOut
import com.example.data.model.AccountRole
import com.example.data.repository.isVerifiedCharusatEmail
import com.example.ui.components.RangoliHeaderCluster
import com.example.ui.components.nexusBannerBrush
import com.example.ui.theme.NexusTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoleSetupScreen(
    displayName: String,
    email: String?,
    isEmailVerified: Boolean,
    isBusy: Boolean,
    onCreateStudent: (
        fullName: String,
        college: String,
        degree: String,
        batchYear: String,
        headline: String,
        onError: (String) -> Unit
    ) -> Unit,
    onCreateMentor: (
        fullName: String,
        roleTitle: String,
        organization: String,
        topicsCsv: String,
        headline: String,
        onError: (String) -> Unit
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = NexusTheme.extendedColors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val studentEligible = remember(email, isEmailVerified) {
        isVerifiedCharusatEmail(email, isEmailVerified)
    }

    var selectedRoleRaw by rememberSaveable {
        mutableStateOf(if (studentEligible) AccountRole.STUDENT.raw else AccountRole.MENTOR.raw)
    }
    val selectedRole = AccountRole.fromRaw(selectedRoleRaw) ?: AccountRole.STUDENT

    var fullName by rememberSaveable { mutableStateOf(displayName) }
    var college by rememberSaveable { mutableStateOf("") }
    var degree by rememberSaveable { mutableStateOf("") }
    var batchYear by rememberSaveable { mutableStateOf("") }
    var headline by rememberSaveable { mutableStateOf("") }
    var mentorRoleTitle by rememberSaveable { mutableStateOf("") }
    var mentorOrganization by rememberSaveable { mutableStateOf("") }
    var mentorTopicsCsv by rememberSaveable { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        unfocusedContainerColor = MaterialTheme.colorScheme.background,
        focusedContainerColor = MaterialTheme.colorScheme.background
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Complete setup",
                    style = MaterialTheme.typography.headlineLarge,
                    color = ext.textPrimary
                )
                RangoliHeaderCluster()
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(nexusBannerBrush())
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Choose your role once. It is permanent and cannot be changed later.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textPrimary
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Account role",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.textPrimary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            Triple(AccountRole.STUDENT, "Student", Icons.Rounded.School),
                            Triple(AccountRole.MENTOR, "Mentor", Icons.Rounded.WorkspacePremium)
                        ).forEach { (role, label, icon) ->
                            val selected = selectedRole == role
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        errorMessage = null
                                        selectedRoleRaw = role.raw
                                    }
                                    .testTag("setup_role_${role.raw}"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (selected) MaterialTheme.colorScheme.primary else ext.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(8.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else ext.textPrimary
                                    )
                                }
                            }
                        }
                    }

                    if (selectedRole == AccountRole.STUDENT) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (studentEligible) ext.successContainer else MaterialTheme.colorScheme.error.copy(alpha = 0.1f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (studentEligible) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (studentEligible) ext.onSuccessContainer else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (studentEligible) {
                                        "Signed in with a verified @charusat.edu.in account."
                                    } else {
                                        "Student accounts require a verified @charusat.edu.in Google email. Switch accounts below to join as a student."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (studentEligible) ext.onSuccessContainer else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isEmailVerified) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.error.copy(alpha = 0.1f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isEmailVerified) Icons.Rounded.WorkspacePremium else Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (isEmailVerified) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (isEmailVerified) {
                                        "Mentor accounts start as pending and stay on a waiting screen until approved in the Firebase console."
                                    } else {
                                        "Please sign in with a verified Google account to apply as a mentor."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isEmailVerified) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Full name") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setup_full_name_input")
                    )

                    if (selectedRole == AccountRole.STUDENT) {
                        OutlinedTextField(
                            value = college,
                            onValueChange = { college = it },
                            label = { Text("College / Institute (optional)") },
                            placeholder = { Text("e.g., CSPIT, CHARUSAT") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_college_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = degree,
                                onValueChange = { degree = it },
                                label = { Text("Degree (optional)") },
                                placeholder = { Text("B.Tech CSE") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = fieldColors,
                                modifier = Modifier
                                    .weight(2f)
                                    .testTag("setup_degree_input")
                            )
                            OutlinedTextField(
                                value = batchYear,
                                onValueChange = { batchYear = it.filter(Char::isDigit).take(4) },
                                label = { Text("Batch") },
                                placeholder = { Text("2027") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(12.dp),
                                colors = fieldColors,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("setup_batch_input")
                            )
                        }

                        OutlinedTextField(
                            value = headline,
                            onValueChange = { headline = it.take(120) },
                            label = { Text("Short bio (optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_headline_input")
                        )
                    } else {
                        OutlinedTextField(
                            value = mentorRoleTitle,
                            onValueChange = { mentorRoleTitle = it.take(80) },
                            label = { Text("Role / Title") },
                            placeholder = { Text("e.g., Senior Android Engineer") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_mentor_role_input")
                        )

                        OutlinedTextField(
                            value = mentorOrganization,
                            onValueChange = { mentorOrganization = it.take(80) },
                            label = { Text("Organization / Institute") },
                            placeholder = { Text("Company or university") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_mentor_org_input")
                        )

                        OutlinedTextField(
                            value = mentorTopicsCsv,
                            onValueChange = { mentorTopicsCsv = it },
                            label = { Text("Expertise topics (comma-separated)") },
                            placeholder = { Text("Android, Backend, UI/UX") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_mentor_topics_input")
                        )

                        val suggestedTopics = listOf("Android", "Backend", "AI/ML", "UI/UX", "Systems")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            suggestedTopics.forEach { topic ->
                                val active = mentorTopicsCsv.split(",").any { it.trim().equals(topic, ignoreCase = true) }
                                FilterChip(
                                    selected = active,
                                    onClick = {
                                        val list = mentorTopicsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
                                        if (list.any { it.equals(topic, ignoreCase = true) }) {
                                            list.removeAll { it.equals(topic, ignoreCase = true) }
                                        } else {
                                            list.add(topic)
                                        }
                                        mentorTopicsCsv = list.joinToString(", ")
                                    },
                                    label = { Text(topic, style = MaterialTheme.typography.labelSmall) },
                                    shape = RoundedCornerShape(10.dp)
                                )
                            }
                        }

                        OutlinedTextField(
                            value = headline,
                            onValueChange = { headline = it.take(120) },
                            label = { Text("Short bio (optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_mentor_bio_input")
                        )
                    }

                    if (errorMessage != null) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    val canSubmit = !isBusy && when (selectedRole) {
                        AccountRole.STUDENT -> studentEligible
                        AccountRole.MENTOR -> isEmailVerified
                    }

                    Button(
                        onClick = {
                            errorMessage = null
                            if (fullName.trim().isEmpty()) {
                                errorMessage = "Please enter your full name."
                                return@Button
                            }
                            if (selectedRole == AccountRole.STUDENT) {
                                onCreateStudent(fullName, college, degree, batchYear, headline) { msg ->
                                    errorMessage = msg
                                }
                            } else {
                                if (mentorRoleTitle.trim().isEmpty() || mentorOrganization.trim().isEmpty()) {
                                    errorMessage = "Please enter your role and organization."
                                    return@Button
                                }
                                if (mentorTopicsCsv.split(",").none { it.trim().isNotEmpty() }) {
                                    errorMessage = "Add at least one expertise topic."
                                    return@Button
                                }
                                onCreateMentor(fullName, mentorRoleTitle, mentorOrganization, mentorTopicsCsv, headline) { msg ->
                                    errorMessage = msg
                                }
                            }
                        },
                        enabled = canSubmit,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("setup_submit_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = if (selectedRole == AccountRole.STUDENT) {
                                    "Create Student Account"
                                } else {
                                    "Request Mentor Access"
                                },
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { signOut(credentialManager = credentialManager, scope = scope) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("setup_switch_account_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Switch Google Account")
                    }
                }
            }
        }
    }
}

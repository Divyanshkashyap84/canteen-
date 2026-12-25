package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.CampusDepartments
import com.example.data.CustomerIdentity
import com.example.data.CustomerType
import com.example.ui.theme.ForestPrimary

/**
 * Zero-login Customer Identification card enforcing the exact required/optional
 * matrix for Student, Faculty / Staff, and Visitor.
 */
@Composable
fun CustomerIdentificationCard(
    identity: CustomerIdentity,
    onIdentityChange: (CustomerIdentity) -> Unit,
    modifier: Modifier = Modifier,
    headerTitle: String = "Let's get your food ready.",
    showValidationHint: Boolean = true,
) {
    val validationError = identity.validationError()
    val isStudent = identity.customerType == CustomerType.STUDENT

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(headerTitle, style = MaterialTheme.typography.titleMedium)
                Text(
                    "No Google Sign-In, password, or account registration required.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Role Selector: Student / Faculty & Staff / Visitor
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CustomerType.entries.forEach { role ->
                    val selected = identity.customerType == role
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onIdentityChange(identity.copy(customerType = role)) }
                            .testTag("customer_type_${role.name.lowercase()}"),
                        color = if (selected) ForestPrimary else MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (selected) ForestPrimary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = when (role) {
                                    CustomerType.STUDENT -> "Student"
                                    CustomerType.FACULTY_STAFF -> "Faculty"
                                    CustomerType.VISITOR -> "Visitor"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = identity.fullName,
                onValueChange = { onIdentityChange(identity.copy(fullName = it)) },
                label = { Text("Full name *") },
                placeholder = { Text("Enter your name") },
                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_name_input"),
            )

            OutlinedTextField(
                value = identity.mobileNumber,
                onValueChange = { onIdentityChange(identity.copy(mobileNumber = it.filter(Char::isDigit).take(12))) },
                label = { Text(if (isStudent) "Mobile number *" else "Mobile number (Optional)") },
                placeholder = { Text("+91 Mobile number") },
                leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null, modifier = Modifier.size(18.dp)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_mobile_input"),
            )

            OutlinedTextField(
                value = identity.email,
                onValueChange = { onIdentityChange(identity.copy(email = it)) },
                label = { Text(if (isStudent) "Email address *" else "Email address (Optional)") },
                placeholder = { Text("name@university.edu") },
                leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(18.dp)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_email_input"),
            )

            if (isStudent) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = identity.enrollmentNo,
                        onValueChange = { onIdentityChange(identity.copy(enrollmentNo = it.uppercase().take(24))) },
                        label = { Text("Enrollment No. *") },
                        placeholder = { Text("SU2026...") },
                        leadingIcon = { Icon(Icons.Rounded.School, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("customer_enrollment_input"),
                    )
                    OutlinedTextField(
                        value = identity.studentIdNo,
                        onValueChange = { onIdentityChange(identity.copy(studentIdNo = it.uppercase().take(24))) },
                        label = { Text("Student ID *") },
                        placeholder = { Text("ID Number") },
                        leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("customer_id_input"),
                    )
                }

                Text(
                    "Department / Course (Academic details)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CampusDepartments.ALL) { dept ->
                        FilterChip(
                            selected = identity.course == dept,
                            onClick = { onIdentityChange(identity.copy(course = dept)) },
                            label = { Text(dept) },
                        )
                    }
                }

                Text(
                    "Semester (Optional academic detail)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CampusDepartments.SEMESTERS) { sem ->
                        FilterChip(
                            selected = identity.semester == sem,
                            onClick = {
                                onIdentityChange(
                                    identity.copy(semester = if (identity.semester == sem) "" else sem)
                                )
                            },
                            label = { Text("Sem $sem") },
                        )
                    }
                }
            } else {
                Text(
                    text = if (identity.customerType == CustomerType.VISITOR) {
                        "Prepaid visitors only need their full name to reserve a pickup token."
                    } else {
                        "Faculty & staff only need their full name; phone and email are optional."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (showValidationHint && validationError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(
                        text = validationError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

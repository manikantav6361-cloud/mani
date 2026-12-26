package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AsyncUiState
import com.example.data.CartoonProject
import com.example.data.ExportRecord

@Composable
fun ProjectsScreen(
    projectsState: AsyncUiState<List<CartoonProject>>,
    exportsState: AsyncUiState<List<ExportRecord>>,
    savedCharacterCount: Int,
    savedBackgroundCount: Int,
    onCreateNew: () -> Unit,
    onOpenProject: (CartoonProject) -> Unit,
    onDeleteProject: (String) -> Unit,
    onOpenAboutAccount: () -> Unit,
) {
    var tabIndex by remember { mutableIntStateOf(0) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("My Dashboard", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
                    IconButton(onClick = onOpenAboutAccount, modifier = Modifier.testTag("projects_account_button")) {
                        Icon(Icons.Rounded.Person, contentDescription = "Account and About")
                    }
                }
            }

            item {
                Button(
                    onClick = onCreateNew,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("dashboard_create_new_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Create New Cartoon Video")
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val projCount = (projectsState as? AsyncUiState.Success)?.data?.size ?: 0
                    val expCount = (exportsState as? AsyncUiState.Success)?.data?.size ?: 0
                    DashPill("$projCount", "Projects", Modifier.weight(1f))
                    DashPill("$savedCharacterCount", "Saved Cast", Modifier.weight(1f))
                    DashPill("$savedBackgroundCount", "Saved Worlds", Modifier.weight(1f))
                    DashPill("$expCount", "Exports", Modifier.weight(1f))
                }
            }

            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = tabIndex == 0,
                        onClick = { tabIndex = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 3),
                    ) { Text("Videos") }
                    SegmentedButton(
                        selected = tabIndex == 1,
                        onClick = { tabIndex = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 3),
                    ) { Text("Scripts") }
                    SegmentedButton(
                        selected = tabIndex == 2,
                        onClick = { tabIndex = 2 },
                        shape = SegmentedButtonDefaults.itemShape(2, 3),
                    ) { Text("Exports") }
                }
            }

            when (tabIndex) {
                0, 1 -> {
                    when (projectsState) {
                        is AsyncUiState.Loading -> item {
                            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                        is AsyncUiState.Error -> item {
                            EmptyStateCard(
                                title = "Could not load projects",
                                body = projectsState.message,
                            )
                        }
                        is AsyncUiState.Success -> {
                            val filtered = if (tabIndex == 1) {
                                projectsState.data.filter { it.mode == "SCRIPT" || it.originalScript.isNotBlank() }
                            } else {
                                projectsState.data
                            }
                            if (filtered.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        title = if (tabIndex == 1) "No saved scripts yet" else "Your studio shelf is ready!",
                                        body = if (tabIndex == 1) {
                                            "Switch to Create > From Script to paste or import a TXT/DOCX story."
                                        } else {
                                            "Generate your first animal cartoon storyboard from a prompt or script and save it here."
                                        },
                                    )
                                }
                            } else {
                                items(filtered, key = { it.id }) { proj ->
                                    ProjectRowCard(
                                        project = proj,
                                        isScriptTab = tabIndex == 1,
                                        onOpen = { onOpenProject(proj) },
                                        onDelete = { onDeleteProject(proj.id) },
                                    )
                                }
                            }
                        }
                    }
                }
                else -> {
                    when (exportsState) {
                        is AsyncUiState.Loading -> item {
                            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                        is AsyncUiState.Error -> item {
                            EmptyStateCard("Could not load exports", exportsState.message)
                        }
                        is AsyncUiState.Success -> {
                            if (exportsState.data.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        title = "No exports yet",
                                        body = "Export a storyboard JSON or script package from Studio to keep track of every download here.",
                                    )
                                }
                            } else {
                                items(exportsState.data, key = { it.id }) { rec ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                        shape = RoundedCornerShape(18.dp),
                                        tonalElevation = 2.dp,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(Icons.Rounded.DownloadDone, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(rec.projectTitle, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    "${rec.formatLabel} • ${rec.aspectRatio} ${rec.resolution} • ${rec.sceneCount} scenes",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun DashPill(count: String, label: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(count, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@Composable
private fun ProjectRowCard(
    project: CartoonProject,
    isScriptTab: Boolean,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen() },
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = if (isScriptTab) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (isScriptTab) Icons.Rounded.Description else Icons.Rounded.MovieCreation,
                        contentDescription = null,
                        tint = if (isScriptTab) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(project.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${project.style} • ${project.scenes.size} scenes • ${project.aspectRatio} • ${project.language}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onOpen) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Open ${project.title}", tint = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete ${project.title}", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun EmptyStateCard(title: String, body: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Rounded.MovieCreation, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

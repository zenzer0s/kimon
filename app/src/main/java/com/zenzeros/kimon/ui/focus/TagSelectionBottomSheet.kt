@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.zenzeros.kimon.ui.focus

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenzeros.kimon.R
import com.zenzeros.kimon.data.local.entity.TagEntity

@Composable
fun TagSelectionBottomSheet(
    sheetState: SheetState,
    tags: List<TagEntity>,
    selectedTag: TagEntity?,
    onSelectTag: (TagEntity?) -> Unit,
    onCreateTag: (name: String, colorHex: String) -> Unit,
    onDeleteTag: (TagEntity) -> Unit = {},
    onDismissRequest: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var newTagName by remember { mutableStateOf("") }
    var tagPendingDelete by remember { mutableStateOf<TagEntity?>(null) }

    LaunchedEffect(tags) {
        if (tagPendingDelete != null && tags.none { it.id == tagPendingDelete?.id }) {
            tagPendingDelete = null
        }
    }

    fun submitNewTag() {
        val trimmed = newTagName.trim()
        if (trimmed.isBlank()) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val existing = tags.firstOrNull { it.name.equals(trimmed, ignoreCase = true) }
        if (existing != null) {
            onSelectTag(existing)
        } else {
            onCreateTag(trimmed, "")
        }
        newTagName = ""
        onDismissRequest()
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .padding(bottom = 32.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Always-Ready Type Box to Create a Tag
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = newTagName,
                    onValueChange = { newTagName = it },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.tag_name_placeholder),
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions.Default.copy(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submitNewTag() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f),
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = Color.Transparent
                    )
                )

                FilledTonalButton(
                    onClick = { submitNewTag() },
                    enabled = newTagName.isNotBlank(),
                    shapes = ButtonDefaults.shapes(
                        shape = CircleShape,
                        pressedShape = RoundedCornerShape(12.dp)
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    modifier = Modifier.height(52.dp)
                ) {
                    Text(
                        text = stringResource(R.string.action_create),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }

            // 2. "No Tag" Option
            val isNoTagSelected = selectedTag == null
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectTag(null)
                    onDismissRequest()
                },
                shape = RoundedCornerShape(16.dp),
                color = if (isNoTagSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f)
                },
                contentColor = if (isNoTagSelected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.tag_no_tag),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isNoTagSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 13.5.sp
                        )
                    )
                    if (isNoTagSelected) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // 3. Saved Tags Grid (Tap to Select, Long Press to Delete)
            if (tags.isNotEmpty()) {
                val tagChunks = remember(tags) { tags.chunked(3) }

                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    tagChunks.forEach { rowTags ->
                        TagButtonGroupRow(
                            rowTags = rowTags,
                            selectedTag = selectedTag,
                            onSelectTag = { tag ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectTag(tag)
                            },
                            onDeleteTag = { tag ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                tagPendingDelete = tag
                            },
                            onDismissRequest = onDismissRequest
                        )
                    }
                }
            }
        }
    }

    tagPendingDelete?.let { tag ->
        AlertDialog(
            onDismissRequest = { tagPendingDelete = null },
            title = { Text(stringResource(R.string.tag_delete_title)) },
            text = { Text(stringResource(R.string.tag_delete_confirm_message, tag.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTag(tag)
                        tagPendingDelete = null
                    }
                ) {
                    Text(
                        text = stringResource(R.string.tag_delete_title),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { tagPendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun TagButtonGroupRow(
    rowTags: List<TagEntity>,
    selectedTag: TagEntity?,
    onSelectTag: (TagEntity?) -> Unit,
    onDeleteTag: (TagEntity) -> Unit,
    onDismissRequest: () -> Unit
) {
    ButtonGroup(
        overflowIndicator = { menuState ->
            ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
        },
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        rowTags.forEachIndexed { indexInRow, tag ->
            val isSelected = selectedTag?.id == tag.id

            customItem(
                buttonGroupContent = {
                    val buttonShapes = when {
                        rowTags.size == 1 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        indexInRow == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        indexInRow == rowTags.size - 1 -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    }
                    val pillShape = if (isSelected) buttonShapes.checkedShape else buttonShapes.shape

                    Surface(
                        shape = pillShape,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f)
                        },
                        contentColor = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(pillShape)
                            .combinedClickable(
                                onClick = {
                                    onSelectTag(tag)
                                    onDismissRequest()
                                },
                                onLongClick = {
                                    onDeleteTag(tag)
                                }
                            )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tag.name,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 12.5.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                menuContent = {}
            )
        }
    }
}

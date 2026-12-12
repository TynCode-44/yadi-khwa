package com.yadikhwa.app.ui.azkar

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yadikhwa.app.data.model.CustomZikrSection
import com.yadikhwa.app.service.ZikrForegroundService
import com.yadikhwa.app.ui.components.CapsuleSegmentedRow
import com.yadikhwa.app.ui.components.CopperSwitch
import com.yadikhwa.app.ui.components.IslamicStarBadge
import com.yadikhwa.app.ui.theme.BgSandSecondary
import com.yadikhwa.app.ui.theme.BorderCopperSoft
import com.yadikhwa.app.ui.theme.BorderWarmSand
import com.yadikhwa.app.ui.theme.CopperContainer
import com.yadikhwa.app.ui.theme.CopperDeep
import com.yadikhwa.app.ui.theme.CopperPrimary
import com.yadikhwa.app.ui.theme.LocalAppStrings
import com.yadikhwa.app.ui.theme.OnCopper
import com.yadikhwa.app.ui.theme.SurfaceCreamCard
import com.yadikhwa.app.ui.theme.TerracottaBg
import com.yadikhwa.app.ui.theme.TerracottaErr
import com.yadikhwa.app.ui.theme.TextEspresso
import com.yadikhwa.app.ui.theme.TextMutedSand
import com.yadikhwa.app.ui.theme.TextWarmGray

@Composable
fun AzkarLibraryScreen(
    viewModel: AzkarViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var showAddSheet by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .padding(top = 14.dp)
        ) {
            // Header + Add Custom Zikr Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.navAzkar,
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextEspresso
                    )
                    Text(
                        text = strings.activeAzkarCount(state.activeCount, state.totalCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextWarmGray
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (state.disabledIds.isNotEmpty()) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = viewModel::enableAllAzkar),
                            shape = RoundedCornerShape(50),
                            color = BgSandSecondary,
                            border = BorderStroke(1.dp, BorderWarmSand)
                        ) {
                            Text(
                                text = strings.enableAll,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = CopperDeep,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { showAddSheet = true },
                        shape = RoundedCornerShape(50),
                        color = CopperPrimary
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = OnCopper,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = strings.addCustomZikr,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = OnCopper,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Filter Pills (All / Special ★ / Short / Long)
            CapsuleSegmentedRow(
                items = AzkarFilter.entries,
                selectedItem = state.selectedFilter,
                labelFor = { filter ->
                    when (filter) {
                        AzkarFilter.ALL -> strings.filterAll
                        AzkarFilter.SPECIAL -> strings.filterSpecial
                        AzkarFilter.SHORT -> strings.filterShort
                        AzkarFilter.LONG -> strings.filterLong
                    }
                },
                onSelect = viewModel::selectFilter
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Capsule Search Bar
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(50),
                color = BgSandSecondary,
                border = BorderStroke(1.dp, BorderWarmSand)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = TextMutedSand,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (state.searchQuery.isEmpty()) {
                            Text(
                                text = strings.searchAzkarHint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMutedSand
                            )
                        }
                        BasicTextField(
                            value = state.searchQuery,
                            onValueChange = viewModel::onSearchQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextEspresso),
                            cursorBrush = SolidColor(CopperPrimary),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { viewModel.onSearchQueryChange("") },
                            modifier = Modifier.size(22.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = TextWarmGray,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (state.azkar.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = strings.noAzkarMatch,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextWarmGray
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 104.dp)
                ) {
                    items(state.azkar, key = { it.id }) { zikr ->
                        val isEnabled = !state.disabledIds.contains(zikr.id)
                        val isStarred = state.starredIds.contains(zikr.id)

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(if (isEnabled) 1f else 0.64f),
                            shape = RoundedCornerShape(16.dp),
                            color = SurfaceCreamCard,
                            border = BorderStroke(
                                1.dp,
                                if (isStarred) BorderCopperSoft else BorderWarmSand
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    IslamicStarBadge(number = zikr.order, size = 34.dp)
                                    Text(
                                        text = zikr.localizedPrompt(state.language),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            lineHeight = 27.sp
                                        ),
                                        color = TextEspresso,
                                        modifier = Modifier.weight(1f)
                                    )
                                    CopperSwitch(
                                        checked = isEnabled,
                                        onCheckedChange = { checked ->
                                            viewModel.setZikrEnabled(zikr.id, checked)
                                        }
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = zikr.localizedSubtitle(state.language),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextWarmGray,
                                        modifier = Modifier.weight(1f)
                                    )

                                    if (zikr.isLong) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = BgSandSecondary,
                                            border = BorderStroke(1.dp, BorderWarmSand)
                                        ) {
                                            Text(
                                                text = strings.longZikrBadge,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextWarmGray,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                    }

                                    if (zikr.isCustom) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = CopperContainer,
                                            border = BorderStroke(1.dp, BorderCopperSoft)
                                        ) {
                                            Text(
                                                text = strings.customZikrBadge,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CopperDeep,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }

                                        Surface(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { viewModel.deleteCustomZikr(zikr.id) },
                                            shape = RoundedCornerShape(10.dp),
                                            color = TerracottaBg
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = strings.deleteZikr,
                                                tint = TerracottaErr,
                                                modifier = Modifier
                                                    .padding(7.dp)
                                                    .size(18.dp)
                                            )
                                        }
                                    }

                                    // Star toggle button to add/remove any Zikr to Special section
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { viewModel.toggleStarred(zikr.id) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isStarred) CopperContainer else BgSandSecondary
                                    ) {
                                        Icon(
                                            imageVector = if (isStarred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                            contentDescription = strings.toggleStarDesc,
                                            tint = if (isStarred) CopperPrimary else TextMutedSand,
                                            modifier = Modifier
                                                .padding(7.dp)
                                                .size(18.dp)
                                        )
                                    }

                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                ZikrForegroundService.startSafely(
                                                    context = context,
                                                    action = ZikrForegroundService.ACTION_PREVIEW_ZIKR,
                                                    extraZikrId = zikr.id
                                                )
                                            },
                                        shape = RoundedCornerShape(10.dp),
                                        color = CopperContainer
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                            contentDescription = strings.previewAudio,
                                            tint = CopperDeep,
                                            modifier = Modifier
                                                .padding(7.dp)
                                                .size(18.dp)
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

    if (showAddSheet) {
        AddCustomZikrSheet(
            onSave = { text, meaning, section ->
                viewModel.addCustomZikr(text, meaning, section)
                showAddSheet = false
            },
            onDismiss = { showAddSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddCustomZikrSheet(
    onSave: (text: String, meaning: String, section: CustomZikrSection) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var zikrText by remember { mutableStateOf("") }
    var meaningText by remember { mutableStateOf("") }
    var selectedSection by remember { mutableStateOf(CustomZikrSection.SHORT) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SurfaceCreamCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.customZikrTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextEspresso
                )
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = strings.close,
                    tint = TextWarmGray,
                    modifier = Modifier
                        .size(24.dp)
                        .clickable(onClick = onDismiss)
                )
            }

            OutlinedTextField(
                value = zikrText,
                onValueChange = { zikrText = it },
                label = { Text(strings.customZikrLabel) },
                placeholder = { Text(strings.customZikrHint) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CopperPrimary,
                    unfocusedBorderColor = BorderWarmSand,
                    focusedLabelColor = CopperDeep,
                    cursorColor = CopperPrimary
                )
            )

            OutlinedTextField(
                value = meaningText,
                onValueChange = { meaningText = it },
                label = { Text(strings.customMeaningLabel) },
                placeholder = { Text(strings.customMeaningHint) },
                minLines = 1,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CopperPrimary,
                    unfocusedBorderColor = BorderWarmSand,
                    focusedLabelColor = CopperDeep,
                    cursorColor = CopperPrimary
                )
            )

            Text(
                text = strings.chooseSectionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = TextEspresso
            )

            CapsuleSegmentedRow(
                items = listOf(
                    CustomZikrSection.SHORT,
                    CustomZikrSection.LONG,
                    CustomZikrSection.SPECIAL
                ),
                selectedItem = selectedSection,
                labelFor = { sec ->
                    when (sec) {
                        CustomZikrSection.SHORT -> strings.sectionShort
                        CustomZikrSection.LONG -> strings.sectionLong
                        CustomZikrSection.SPECIAL -> strings.sectionSpecial
                    }
                },
                onSelect = { selectedSection = it }
            )

            Button(
                onClick = { onSave(zikrText, meaningText, selectedSection) },
                enabled = zikrText.trim().isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CopperPrimary,
                    contentColor = OnCopper
                )
            ) {
                Text(
                    text = strings.saveZikr,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = OnCopper
                )
            }
        }
    }
}

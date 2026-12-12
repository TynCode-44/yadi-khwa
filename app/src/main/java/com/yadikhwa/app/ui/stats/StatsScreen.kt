package com.yadikhwa.app.ui.stats

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yadikhwa.app.data.model.StatsTimeRange
import com.yadikhwa.app.ui.components.BentoCard
import com.yadikhwa.app.ui.components.CapsuleSegmentedRow
import com.yadikhwa.app.ui.components.CircleIconBadge
import com.yadikhwa.app.ui.components.IslamicStarBadge
import com.yadikhwa.app.ui.components.SectionHeader
import com.yadikhwa.app.ui.theme.BgSandSecondary
import com.yadikhwa.app.ui.theme.BorderCopperSoft
import com.yadikhwa.app.ui.theme.BorderWarmSand
import com.yadikhwa.app.ui.theme.CopperContainer
import com.yadikhwa.app.ui.theme.CopperDeep
import com.yadikhwa.app.ui.theme.CopperPrimary
import com.yadikhwa.app.ui.theme.LocalAppStrings
import com.yadikhwa.app.ui.theme.SurfaceCreamCard
import com.yadikhwa.app.ui.theme.TextEspresso
import com.yadikhwa.app.ui.theme.TextWarmGray

@Composable
fun StatsScreen(
    viewModel: StatsViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current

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
        Text(
            text = strings.navStats,
            style = MaterialTheme.typography.headlineMedium,
            color = TextEspresso
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Image-3-style 4-Tab Segmented Capsule Switcher
        CapsuleSegmentedRow(
            items = StatsTimeRange.entries,
            selectedItem = state.selectedRange,
            labelFor = { range ->
                when (range) {
                    StatsTimeRange.TODAY -> strings.tabToday
                    StatsTimeRange.THIS_WEEK -> strings.tabWeek
                    StatsTimeRange.THIS_MONTH -> strings.tabMonth
                    StatsTimeRange.ALL_TIME -> strings.tabAllTime
                }
            },
            onSelect = viewModel::selectRange
        )

        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 104.dp)
        ) {
            // Hero Total Card
            item {
                BentoCard(borderColor = BorderCopperSoft.copy(alpha = 0.7f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = strings.totalRemembrances,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextWarmGray
                            )
                            Text(
                                text = state.totalCount.toString(),
                                style = MaterialTheme.typography.displaySmall,
                                color = TextEspresso
                            )
                        }
                        CircleIconBadge(
                            icon = Icons.Rounded.AutoAwesome,
                            backgroundColor = CopperContainer,
                            iconTint = CopperDeep,
                            size = 46.dp
                        )
                    }
                }
            }

            // 2-Column Bento Split: Phone Unlock vs App Open
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BentoCard(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        CircleIconBadge(
                            icon = Icons.Rounded.LockOpen,
                            backgroundColor = CopperContainer,
                            iconTint = CopperDeep,
                            size = 34.dp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = state.unlockCount.toString(),
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextEspresso
                        )
                        Text(
                            text = strings.unlockTriggersCount,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextWarmGray
                        )
                    }

                    BentoCard(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        CircleIconBadge(
                            icon = Icons.Rounded.Apps,
                            backgroundColor = CopperContainer,
                            iconTint = CopperDeep,
                            size = 34.dp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = state.appOpenCount.toString(),
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextEspresso
                        )
                        Text(
                            text = strings.appOpenTriggersCount,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextWarmGray
                        )
                    }
                }
            }

            // Per-Zikr Breakdown Header
            item {
                Spacer(modifier = Modifier.height(4.dp))
                SectionHeader(title = strings.perZikrBreakdown)
            }

            if (state.breakdown.isEmpty()) {
                item {
                    BentoCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = strings.noHistoryYetTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextEspresso
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = strings.noHistoryYetDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextWarmGray
                            )
                        }
                    }
                }
            } else {
                items(state.breakdown, key = { it.zikr.id }) { row ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = SurfaceCreamCard,
                        border = BorderStroke(1.dp, BorderWarmSand)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                IslamicStarBadge(number = row.zikr.order, size = 34.dp)
                                Text(
                                    text = row.zikr.localizedPrompt(state.language),
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = TextEspresso,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = CopperContainer
                                ) {
                                    Text(
                                        text = strings.countTimes(row.count),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = CopperDeep,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(BgSandSecondary)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(row.fraction)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(50))
                                        .background(CopperPrimary)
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

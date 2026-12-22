package com.danilkinkin.buckwheat.analytics

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.danilkinkin.buckwheat.R
import com.danilkinkin.buckwheat.data.ExtendCurrency
import com.danilkinkin.buckwheat.data.entities.Transaction
import com.danilkinkin.buckwheat.util.buildMonthBarEntries
import com.danilkinkin.buckwheat.util.buildWeekBarEntries
import com.danilkinkin.buckwheat.util.buildYearBarEntries
import com.danilkinkin.buckwheat.util.combineColors
import com.danilkinkin.buckwheat.util.numberFormat
import java.math.BigDecimal

enum class ChartPeriod { WEEK, MONTH, YEAR }

@Composable
fun PeriodBarChartCard(
    modifier: Modifier = Modifier,
    spends: List<Transaction>,
    currency: ExtendCurrency,
) {
    val context = LocalContext.current
    var selectedPeriod by remember { mutableStateOf(ChartPeriod.WEEK) }

    val entries = remember(spends, selectedPeriod) {
        when (selectedPeriod) {
            ChartPeriod.WEEK -> buildWeekBarEntries(spends)
            ChartPeriod.MONTH -> buildMonthBarEntries(spends)
            ChartPeriod.YEAR -> buildYearBarEntries(spends)
        }
    }

    val periodTotal = remember(entries) {
        entries.fold(BigDecimal.ZERO) { acc, item -> acc + item.amount }
    }
    val maxAmount = remember(entries) {
        entries.maxOfOrNull { it.amount }?.takeIf { it > BigDecimal.ZERO } ?: BigDecimal.ONE
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val mutedColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    val trackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.08f)

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = combineColors(
                MaterialTheme.colorScheme.surface,
                MaterialTheme.colorScheme.surfaceVariant,
                angle = 0.3f,
            ),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.spending_chart_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = numberFormat(
                            context = context,
                            value = periodTotal,
                            currency = currency,
                        ),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Period selector pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(
                    ChartPeriod.WEEK to R.string.period_week,
                    ChartPeriod.MONTH to R.string.period_month,
                    ChartPeriod.YEAR to R.string.period_year,
                ).forEach { (period, labelRes) ->
                    val isSelected = period == selectedPeriod
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                            )
                            .clickable { selectedPeriod = period }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            if (periodTotal == BigDecimal.ZERO) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.no_data_for_chart),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    )
                }
            } else {
                // Rounded bar chart
                val animatedFractions = entries.map { entry ->
                    val target = (entry.amount.toFloat() / maxAmount.toFloat()).coerceIn(0f, 1f)
                    animateFloatAsState(
                        targetValue = target,
                        animationSpec = tween(durationMillis = 350),
                        label = "barFraction_${entry.label}",
                    ).value
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                ) {
                    val count = entries.size
                    if (count == 0) return@Canvas

                    val slotWidth = size.width / count
                    val barWidth = (slotWidth * 0.56f).coerceAtMost(28.dp.toPx())
                    val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

                    entries.forEachIndexed { index, entry ->
                        val left = index * slotWidth + (slotWidth - barWidth) / 2f
                        // Background track
                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset(left, 0f),
                            size = Size(barWidth, size.height),
                            cornerRadius = corner,
                        )
                        // Value bar
                        val fraction = animatedFractions[index]
                        if (fraction > 0f) {
                            val minBarHeight = barWidth.coerceAtMost(size.height)
                            val barHeight = (size.height * fraction).coerceAtLeast(minBarHeight)
                            drawRoundRect(
                                color = if (entry.isCurrent) primaryColor else mutedColor,
                                topLeft = Offset(left, size.height - barHeight),
                                size = Size(barWidth, barHeight),
                                cornerRadius = corner,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    entries.forEach { entry ->
                        Text(
                            text = entry.label,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (entry.isCurrent) FontWeight.Bold else FontWeight.Normal,
                            ),
                            color = if (entry.isCurrent) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                            },
                        )
                    }
                }
            }
        }
    }
}

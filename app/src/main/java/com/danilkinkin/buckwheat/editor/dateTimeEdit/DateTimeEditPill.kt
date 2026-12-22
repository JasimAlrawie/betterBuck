package com.danilkinkin.buckwheat.editor.dateTimeEdit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.danilkinkin.buckwheat.R
import com.danilkinkin.buckwheat.editor.EditStage
import com.danilkinkin.buckwheat.editor.EditorViewModel
import com.danilkinkin.buckwheat.util.isToday
import com.danilkinkin.buckwheat.util.observeLiveData
import com.danilkinkin.buckwheat.util.prettyDate
import com.danilkinkin.buckwheat.util.toDate
import com.danilkinkin.buckwheat.util.toLocalDate
import com.danilkinkin.buckwheat.util.toLocalDateTime
import java.time.LocalDate
import java.util.Calendar
import java.util.Date

@Composable
fun DateTimeEditPill(
    editorViewModel: EditorViewModel = hiltViewModel(),
) {
    val stage by editorViewModel.stage.observeAsState(EditStage.IDLE)
    var cachedDate by remember { mutableStateOf(editorViewModel.currentDate) }
    var isPickTime by remember { mutableStateOf(false) }
    var isPickDate by remember { mutableStateOf(false) }

    observeLiveData(editorViewModel.stage) {
        if (it == EditStage.IDLE || it == EditStage.EDIT_SPENT) {
            cachedDate = editorViewModel.currentDate
        }
    }

    // Keep in sync if mode resets
    val displayDate = if (stage == EditStage.IDLE) cachedDate else editorViewModel.currentDate
    val isCurrentToday = isToday(displayDate)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = CircleShape,
            color = if (isCurrentToday) {
                MaterialTheme.colorScheme.surface
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            },
            contentColor = if (isCurrentToday) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSecondaryContainer
            },
            modifier = Modifier
                .clip(CircleShape)
                .clickable { isPickDate = true },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_calendar),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = prettyDate(
                        date = displayDate,
                        forceShowDate = true,
                        showTime = false,
                        human = true,
                        shortMonth = true,
                    ),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .clip(CircleShape)
                .clickable { isPickTime = true },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_clock),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = prettyDate(date = displayDate, forceHideDate = true),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }

    if (isPickTime) {
        TimePickerDialog(
            initTime = displayDate.toLocalDateTime().toLocalTime(),
            onSelect = { hour, minute, _ ->
                val calendar = Calendar.getInstance()
                calendar.time = displayDate
                calendar.set(
                    calendar.get(Calendar.YEAR),
                    calendar.get(Calendar.MONTH),
                    calendar.get(Calendar.DAY_OF_MONTH),
                    hour,
                    minute,
                )

                cachedDate = calendar.time
                editorViewModel.currentDate = cachedDate
                isPickTime = false
            },
            onClose = {
                isPickTime = false
            }
        )
    }

    if (isPickDate) {
        DatePickerDialog(
            initDate = displayDate.toLocalDate(),
            disableBeforeDate = null,
            disableAfterDate = LocalDate.now(),
            onSelect = { newDate ->
                val calendarNew = Calendar.getInstance()
                calendarNew.time = newDate.toDate()

                val calendar = Calendar.getInstance()
                calendar.time = displayDate
                calendar.set(
                    calendarNew.get(Calendar.YEAR),
                    calendarNew.get(Calendar.MONTH),
                    calendarNew.get(Calendar.DAY_OF_MONTH),
                    calendar.get(Calendar.HOUR_OF_DAY),
                    calendar.get(Calendar.MINUTE),
                )

                cachedDate = calendar.time
                editorViewModel.currentDate = cachedDate
                isPickDate = false
            },
            onClose = {
                isPickDate = false
            },
        )
    }
}
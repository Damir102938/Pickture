package com.moviepicker.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.moviepicker.domain.Episode
import com.moviepicker.domain.TitleDetails
import com.moviepicker.ui.common.ErrorBox
import com.moviepicker.ui.common.LoadState
import com.moviepicker.ui.common.LoadingBox
import com.moviepicker.ui.common.formatFull
import com.moviepicker.ui.common.userMessage
import com.moviepicker.ui.design.Brand
import com.moviepicker.ui.design.PkType
import kotlinx.coroutines.CancellationException
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EpisodeScheduleSheet(
    details: TitleDetails,
    loadEpisodes: suspend (Int) -> List<Episode>,
    onDismiss: () -> Unit,
) {
    var selection by rememberSaveable { mutableStateOf<Int?>(null) }
    val season = selection?.takeIf { it in details.seasonNumbers } ?: details.defaultScheduleSeason
    var state by remember(season) { mutableStateOf<LoadState<List<Episode>>>(LoadState.Loading) }
    var attempt by remember(season) { mutableIntStateOf(0) }
    LaunchedEffect(season, attempt) {
        if (season == null) return@LaunchedEffect
        state = LoadState.Loading
        state = try {
            LoadState.Success(loadEpisodes(season))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LoadState.Error(e.userMessage())
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Brand.Ticket,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Расписание серий", Modifier.weight(1f), color = Brand.Text, style = PkType.barTitle)
                IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, "Закрыть") }
            }
            if (season != null) {
                SeasonPicker(details.seasonNumbers, season, onSelect = { selection = it })
            }
            val today = LocalDate.now()
            LazyColumn(contentPadding = PaddingValues(top = 8.dp, bottom = 20.dp)) {
                if (season == null) {
                    item { ScheduleMessage("TMDB пока не добавил сезоны") }
                } else when (val result = state) {
                    LoadState.Loading -> item { LoadingBox(height = 80.dp) }
                    is LoadState.Error -> item { ErrorBox(result.message, onRetry = { attempt++ }) }
                    is LoadState.Success -> if (result.data.isEmpty()) {
                        item { ScheduleMessage("TMDB пока не добавил серии этого сезона") }
                    } else {
                        items(result.data) { episode -> EpisodeRow(episode, today) }
                    }
                }
            }
        }
    }
}

private fun seasonLabel(number: Int) = if (number == 0) "Спецвыпуски" else "Сезон $number"

@Composable
private fun SeasonPicker(seasons: List<Int>, selected: Int, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        if (seasons.size == 1) {
            Text(seasonLabel(selected), Modifier.padding(vertical = 10.dp), style = PkType.label, color = Brand.Accent)
        } else {
            OutlinedButton(onClick = { expanded = true }) {
                Text(seasonLabel(selected))
                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                seasons.forEach { season ->
                    DropdownMenuItem(
                        text = { Text(seasonLabel(season), color = if (season == selected) Brand.Gold else Brand.Text) },
                        onClick = { expanded = false; onSelect(season) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ScheduleMessage(text: String) {
    Text(text, Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.bodyMedium, color = Brand.TextMuted)
}

@Composable
private fun EpisodeRow(episode: Episode, today: LocalDate) {
    HorizontalDivider(color = Brand.Perforation)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            episode.number.toString(),
            Modifier.background(Brand.TicketHigh, MaterialTheme.shapes.small).padding(horizontal = 9.dp, vertical = 4.dp),
            style = PkType.number,
            color = Brand.Accent,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(episode.name?.takeIf { it.isNotBlank() } ?: "Серия ${episode.number}", style = MaterialTheme.typography.bodyMedium)
            val date = episode.date
            val dateLabel = when (date) {
                null -> "Дата пока неизвестна"
                today -> "Сегодня · ${date.formatFull()}"
                else -> date.formatFull()
            }
            Text(
                dateLabel,
                style = MaterialTheme.typography.bodySmall,
                color = if (date != null && date >= today) Brand.Gold else Brand.TextMuted,
            )
        }
    }
}

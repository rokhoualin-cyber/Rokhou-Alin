package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.prefs.UserSettings
import com.example.i18n.AppLanguage

/**
 * Three independent catalogue visibility preferences.
 * Hiding a section affects presentation only; catalog rows remain stored in Room.
 */
@Composable
fun CatalogSectionVisibilitySettings(
    settings: UserSettings,
    onVisibilityChanged: (channels: Boolean, movies: Boolean, series: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val isArabic = settings.language == AppLanguage.AR
    val isEnglish = settings.language == AppLanguage.EN
    val title = when {
        isArabic -> "إظهار الأقسام"
        isEnglish -> "Visible sections"
        else -> "Sections visibles"
    }
    val channelsLabel = when {
        isArabic -> "القنوات"
        isEnglish -> "Channels"
        else -> "Chaînes"
    }
    val moviesLabel = when {
        isArabic -> "الأفلام"
        isEnglish -> "Movies"
        else -> "Films"
    }
    val seriesLabel = when {
        isArabic -> "المسلسلات"
        isEnglish -> "Series"
        else -> "Séries"
    }
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.large
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                when {
                    isArabic -> "كل قسم مستقل. إخفاؤه لا يحذف بياناته."
                    isEnglish -> "Each section is independent. Hiding it never deletes its data."
                    else -> "Chaque section est indépendante. La masquer ne supprime aucune donnée."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(channelsLabel, Modifier.weight(1f))
                Switch(
                    checked = settings.showChannelsSection,
                    onCheckedChange = { onVisibilityChanged(it, settings.showMoviesSection, settings.showSeriesSection) }
                )
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(moviesLabel, Modifier.weight(1f))
                Switch(
                    checked = settings.showMoviesSection,
                    onCheckedChange = { onVisibilityChanged(settings.showChannelsSection, it, settings.showSeriesSection) }
                )
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(seriesLabel, Modifier.weight(1f))
                Switch(
                    checked = settings.showSeriesSection,
                    onCheckedChange = { onVisibilityChanged(settings.showChannelsSection, settings.showMoviesSection, it) }
                )
            }
        }
    }
}

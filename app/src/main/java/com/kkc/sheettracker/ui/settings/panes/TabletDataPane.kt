package com.kkc.sheettracker.ui.settings.panes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.kkc.sheettracker.data.UiPreferencesStore
import com.kkc.sheettracker.ui.settings.CardBody
import com.kkc.sheettracker.ui.settings.GroupCard
import com.kkc.sheettracker.ui.settings.SaveableField
import com.kkc.sheettracker.ui.settings.SettingToggle

@Composable
internal fun TabletDataPane(
    tabletId: String,
    onTabletIdChanged: (String) -> Unit,
    basePath: String,
    onBasePathChanged: (String) -> Unit,
    uiPreferencesStore: UiPreferencesStore,
) {
    var muteSpoilboardAlarm by remember(uiPreferencesStore) {
        mutableStateOf(uiPreferencesStore.isSpoilboardAlarmMuted())
    }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        GroupCard(caption = "Tablet") {
            CardBody {
                SaveableField(
                    label = "Tablet ID",
                    savedValue = tabletId,
                    onSave = onTabletIdChanged,
                    supportingText = "Used for progress file naming. Must be unique per tablet.",
                    saveLabel = "Save Tablet ID"
                )
            }
        }
        GroupCard(caption = "CNC alerts") {
            SettingToggle(
                label = "Mute spoilboard alarm",
                checked = muteSpoilboardAlarm,
                onCheckedChange = { muted ->
                    muteSpoilboardAlarm = muted
                    uiPreferencesStore.setSpoilboardAlarmMuted(muted)
                },
                subtitle = "Silences the alarm on this tablet. The red warning still appears in CNC mode.",
            )
        }
        GroupCard(caption = "Data source") {
            CardBody {
                SaveableField(
                    label = "Ready Jobs Folder Path",
                    savedValue = basePath,
                    onSave = onBasePathChanged,
                    supportingText = "Path to the synced Ready Jobs folder on this tablet.",
                    saveLabel = "Save Path (app will restart)"
                )
            }
        }
    }
}

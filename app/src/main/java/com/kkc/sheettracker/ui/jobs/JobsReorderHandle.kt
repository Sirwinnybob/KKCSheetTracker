package com.kkc.sheettracker.ui.jobs

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import com.kkc.sheettracker.ui.components.icons.DragGripIcon
import sh.calvin.reorderable.ReorderableCollectionItemScope

@Composable
internal fun JobsReorderHandle(modifier: Modifier) {
    val configuration = LocalViewConfiguration.current
    val holdConfiguration = remember(configuration) {
        object : ViewConfiguration by configuration {
            override val longPressTimeoutMillis: Long = 300L
        }
    }
    CompositionLocalProvider(LocalViewConfiguration provides holdConfiguration) {
        IconButton(modifier = modifier, onClick = {}) {
            Icon(DragGripIcon, contentDescription = "Reorder")
        }
    }
}

internal fun ReorderableCollectionItemScope.jobsDragModifier(onDragStopped: () -> Unit): Modifier =
    Modifier.longPressDraggableHandle(onDragStopped = onDragStopped)

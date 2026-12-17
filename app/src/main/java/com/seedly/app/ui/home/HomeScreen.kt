package com.seedly.app.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.seedly.app.R
import com.seedly.app.ui.components.*
import com.seedly.app.ui.editor.*

// Dữ liệu demo
@Composable
fun HomeScreen(showSheet: Boolean, onSheetVisibilityChange: (Boolean) -> Unit) {
    var items by rememberSaveable { mutableStateOf<List<ActivityDraft>>(emptyList()) }
    val addLabel = stringResource(R.string.home_add)
    val habitColors = habitColors()

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 88.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            if (items.isEmpty()) {
                item {
                    EmptyState(
                        stringResource(R.string.home_empty_title),
                        stringResource(R.string.home_empty_message)
                    ) {
                        SeedlyButton(addLabel, { onSheetVisibilityChange(true) }, leadingIcon = Icons.Outlined.Add)
                    }
                }
            }
            itemsIndexed(items) { _, item ->
                var done by rememberSaveable { mutableStateOf(false) }
                ActivityCard(
                    item.title, item.meta, done, { done = it },
                    icon = if (item.habit) HabitIcons[item.icon] else null,
                    iconColor = habitColors[item.color]
                )
            }
        }
        FloatingActionButton(
            onClick = { onSheetVisibilityChange(true) },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = 13.dp).size(58.dp)
        ) { Icon(Icons.Outlined.Add, addLabel, Modifier.size(32.dp)) }
    }

    if (showSheet) {
        ActivitySheet(
            onDismiss = { onSheetVisibilityChange(false) },
            onSave = {
                items = ArrayList(items + it)
                onSheetVisibilityChange(false)
            }
        )
    }
}

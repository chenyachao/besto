@file:OptIn(ExperimentalLayoutApi::class)

package com.chenyachao.besto.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chenyachao.besto.data.Dish
import com.chenyachao.besto.util.TimeFormat
import com.chenyachao.besto.viewmodel.DishViewModel
import com.chenyachao.besto.viewmodel.SortMode

@Composable
fun ListScreen(
    vm: DishViewModel,
    onOpenDish: (Long) -> Unit,
    onAdd: () -> Unit,
    onSettings: () -> Unit
) {
    val dishes by vm.visibleDishes.collectAsStateWithLifecycle()
    val allDishes by vm.dishes.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val category by vm.category.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    // 首页只显示「开了首页显示」的分类，顺序就是设置页里的顺序
    val homeCategories = remember(categories) { categories.filter { it.showOnHome } }
    val onlyFavorite by vm.onlyFavorite.collectAsStateWithLifecycle()
    val sort by vm.sort.collectAsStateWithLifecycle()
    val history by vm.searchHistory.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) {
                Icon(Icons.Filled.Add, contentDescription = "添加菜谱")
            }
        }
    ) { padding ->
        val density = LocalDensity.current
        // 搜索历史默认不占地方，只有点进搜索框时才以浮层下拉出来
        var searchFocused by remember { mutableStateOf(false) }
        var dropdownOffset by remember { mutableStateOf(0.dp) }
        // 记录搜索框、下拉浮层的位置；点到别处就把浮层收回去
        var searchRect by remember { mutableStateOf(Rect.Zero) }
        var panelRect by remember { mutableStateOf(Rect.Zero) }

        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            // 在 Initial 阶段先看一眼，不消耗事件，子组件照常响应
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.type != PointerEventType.Press) continue
                            val point = event.changes.firstOrNull()?.position ?: continue
                            if (searchFocused && !searchRect.contains(point) && !panelRect.contains(point)) {
                                focusManager.clearFocus()
                            }
                        }
                    }
                }
        ) {
        Column(Modifier.fillMaxSize()) {

            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "小趴菜",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (allDishes.isEmpty()) "还没记录过菜" else "已记录 ${allDishes.size} 道菜",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onSettings) {
                    Icon(Icons.Filled.Settings, contentDescription = "设置")
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = vm::setQuery,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .onFocusChanged { searchFocused = it.isFocused }
                    .onGloballyPositioned { coordinates ->
                        val origin = coordinates.positionInParent()
                        searchRect = Rect(
                            origin.x,
                            origin.y,
                            origin.x + coordinates.size.width,
                            origin.y + coordinates.size.height
                        )
                        dropdownOffset = with(density) {
                            (origin.y + coordinates.size.height).toDp()
                        } + 4.dp
                    },
                placeholder = { Text("搜菜名、食材或步骤") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { vm.setQuery("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "清空")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    vm.rememberQuery(query)
                    focusManager.clearFocus()
                })
            )

            // 分类筛选
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = category == null,
                    onClick = { vm.setCategory(null) },
                    label = { Text("全部") }
                )
                homeCategories.forEach { item ->
                    FilterChip(
                        selected = category == item.name,
                        onClick = { vm.setCategory(if (category == item.name) null else item.name) },
                        label = { Text(item.name) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = onlyFavorite,
                    onClick = { vm.toggleOnlyFavorite() },
                    label = { Text("只看收藏") }
                )
                Spacer(Modifier.weight(1f))
                SortMenu(current = sort, onSelect = vm::setSort)
            }

            if (dishes.isEmpty()) {
                if (allDishes.isEmpty()) {
                    EmptyState(
                        icon = Icons.Filled.Restaurant,
                        title = "还没有菜谱",
                        subtitle = "把做过的菜记下来，食材、步骤、每步耗时都留好，下次直接照着做",
                        actionLabel = "添加第一道菜",
                        onAction = onAdd
                    )
                } else {
                    EmptyState(
                        icon = Icons.Filled.Search,
                        title = "没找到匹配的菜",
                        subtitle = "换个关键词，或清掉分类筛选再试试"
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp)
                ) {
                    items(dishes, key = { it.id }) { dish ->
                        DishCard(
                            dish = dish,
                            keyword = query,
                            onClick = {
                                focusManager.clearFocus()
                                onOpenDish(dish.id)
                            }
                        )
                    }
                }
            }
        }

            // 搜索框聚焦且没有输入内容时，才把「最近搜过」以浮层方式贴在搜索框下面
            if (searchFocused && query.isBlank() && history.isNotEmpty()) {
                SearchHistoryDropdown(
                    history = history,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(y = dropdownOffset)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .onGloballyPositioned { coordinates ->
                            val origin = coordinates.positionInParent()
                            panelRect = Rect(
                                origin.x,
                                origin.y,
                                origin.x + coordinates.size.width,
                                origin.y + coordinates.size.height
                            )
                        },
                    onPick = { keyword ->
                        vm.setQuery(keyword)
                        vm.rememberQuery(keyword)
                        focusManager.clearFocus()
                    },
                    onClear = {
                        vm.clearHistory()
                        focusManager.clearFocus()
                    }
                )
            }
        }
    }
}

@Composable
private fun SearchHistoryDropdown(
    history: List<String>,
    modifier: Modifier = Modifier,
    onPick: (String) -> Unit,
    onClear: () -> Unit
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "最近搜过",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onClear) {
                    Text("清空", style = MaterialTheme.typography.labelSmall)
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                history.forEach { keyword ->
                    SuggestionChip(
                        onClick = { onPick(keyword) },
                        label = { Text(keyword, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SortMenu(current: SortMode, onSelect: (SortMode) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .clickable { expanded = true }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.Sort,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = current.label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            SortMode.entries.forEach { mode ->
                DropdownMenuItem(
                    text = { Text(mode.label) },
                    onClick = {
                        onSelect(mode)
                        expanded = false
                    },
                    trailingIcon = {
                        if (mode == current) Icon(Icons.Filled.Check, contentDescription = null)
                    }
                )
            }
        }
    }
}

@Composable
private fun DishCard(dish: Dish, keyword: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(10.dp)
        ) {
            DishCover(path = dish.coverPath, modifier = Modifier.size(88.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HighlightedText(
                        text = dish.name,
                        keyword = keyword,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    FavoriteMark(visible = dish.favorite)
                }
                if (dish.description.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = dish.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MetaPill(dish.category)
                    MetaPill(
                        text = TimeFormat.total(dish.totalSeconds),
                        icon = Icons.Filled.Timer
                    )
                    MetaPill("${dish.ingredientCount} 种食材")
                }
            }
        }
    }
}

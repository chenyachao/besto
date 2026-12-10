@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.chenyachao.besto.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chenyachao.besto.data.ALL_GROUPS
import com.chenyachao.besto.data.DishDraft
import com.chenyachao.besto.data.IngredientDraft
import com.chenyachao.besto.data.PhotoDraft
import com.chenyachao.besto.data.StepDraft
import com.chenyachao.besto.util.PhotoStorage
import com.chenyachao.besto.viewmodel.DishViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val TAB_TITLES = listOf("基本信息", "成品照", "食材", "步骤")

@Composable
fun EditScreen(vm: DishViewModel, dishId: Long, onFinished: () -> Unit) {
    LaunchedEffect(dishId) {
        if (dishId == 0L) vm.startNewDraft() else vm.startEditDraft(dishId)
    }

    val draft by vm.draft.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val dirty by vm.dirty.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var tab by remember { mutableStateOf(0) }
    var confirmExit by remember { mutableStateOf(false) }

    /** 步骤图的单张选择：先记住是哪一步在等图，选完再回填 */
    var stepPickKey by remember { mutableStateOf<String?>(null) }
    val stepPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val key = stepPickKey
        stepPickKey = null
        if (uri != null && key != null) {
            scope.launch {
                val appContext = context.applicationContext
                val path = withContext(Dispatchers.IO) { PhotoStorage.importFromGallery(appContext, uri) }
                if (path != null) {
                    vm.setStepPhoto(key, path)
                } else {
                    Toast.makeText(context, "照片导入失败，换一张试试", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(9)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val appContext = context.applicationContext
                val paths = withContext(Dispatchers.IO) {
                    uris.mapNotNull { uri -> PhotoStorage.importFromGallery(appContext, uri) }
                }
                vm.addPhotos(paths)
                if (paths.isEmpty()) {
                    Toast.makeText(context, "照片导入失败，换一张试试", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (draft?.id == 0L) "添加菜谱" else "编辑菜谱") },
                navigationIcon = {
                    IconButton(onClick = { if (dirty) confirmExit = true else { vm.discardDraft(); onFinished() } }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    TextButton(
                        enabled = !busy,
                        onClick = {
                            vm.saveDraft { _, error ->
                                if (error == null) {
                                    Toast.makeText(context, "已保存", Toast.LENGTH_SHORT).show()
                                    vm.closeDraft()
                                    onFinished()
                                } else {
                                    Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    ) { Text("保存", fontWeight = FontWeight.Bold) }
                }
            )
        }
    ) { padding ->
        val current = draft
        if (current == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("读取中…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Scaffold
        }

        Column(Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = tab) {
                TAB_TITLES.forEachIndexed { index, title ->
                    Tab(
                        selected = tab == index,
                        onClick = { tab = index },
                        text = { Text(title, style = MaterialTheme.typography.labelLarge) }
                    )
                }
            }

            when (tab) {
                0 -> BasicTab(draft = current, vm = vm)
                1 -> PhotosTab(
                    draft = current,
                    onPick = {
                        picker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onRemove = vm::removePhoto,
                    onSetCover = vm::setCover
                )
                2 -> IngredientsTab(draft = current, vm = vm)
                else -> StepsTab(
                    draft = current,
                    vm = vm,
                    onPickStepPhoto = { stepKey ->
                        stepPickKey = stepKey
                        stepPhotoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
            }
        }
    }

    if (confirmExit) {
        ConfirmDialog(
            title = "放弃这次编辑？",
            message = "还没保存的内容会丢掉。",
            confirmLabel = "放弃",
            onConfirm = {
                vm.discardDraft()
                onFinished()
            },
            onDismiss = { confirmExit = false }
        )
    }
}

/* ---------------- 基本信息 ---------------- */

@Composable
private fun BasicTab(draft: DishDraft, vm: DishViewModel) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        OutlinedTextField(
            value = draft.name,
            onValueChange = vm::updateName,
            label = { Text("菜名 *") },
            placeholder = { Text("比如 番茄炒蛋") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("分类", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.weight(1f))
            Text(
                text = "在设置里改分类",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        val categories by vm.categories.collectAsStateWithLifecycle()
        // 分类被删掉的老菜谱也要能显示自己原来的分类，不然会看着像没设置
        val categoryNames = remember(categories, draft.category) {
            (categories.map { it.name } + draft.category).distinct().filter { it.isNotBlank() }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categoryNames.forEach { item ->
                FilterChip(
                    selected = draft.category == item,
                    onClick = { vm.updateCategory(item) },
                    label = { Text(item) }
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = draft.baseServings.toString(),
                onValueChange = { text ->
                    val number = text.filter { it.isDigit() }.take(2)
                    vm.updateServings(number.toIntOrNull() ?: 1)
                },
                label = { Text("几人份") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.width(120.dp)
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("收藏", style = MaterialTheme.typography.labelLarge)
                Text(
                    "收藏的菜会有一个星标",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = draft.favorite, onCheckedChange = { vm.toggleFavorite() })
        }

        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = draft.description,
            onValueChange = vm::updateDescription,
            label = { Text("一句话简介") },
            placeholder = { Text("比如 十分钟搞定的下饭王") },
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(20.dp))
        HorizontalDivider()
        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = draft.note,
            onValueChange = vm::updateNote,
            label = { Text("补充说明") },
            placeholder = { Text("心得、易错点、下次改进要记的事") },
            supportingText = { Text("整道菜的备注，详情页会单独显示一块") },
            minLines = 4,
            maxLines = 8,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/* ---------------- 成品照 ---------------- */

@Composable
private fun PhotosTab(
    draft: DishDraft,
    onPick: () -> Unit,
    onRemove: (String) -> Unit,
    onSetCover: (String) -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = "成品照可以放多张，带星标的那张会作封面。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))

        Button(onClick = onPick, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("从相册添加照片")
        }

        Spacer(Modifier.height(16.dp))
        if (draft.photos.isEmpty()) {
            Text(
                text = "还没有照片。拍一张成品照存进来，下次翻菜谱更有食欲。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            draft.photos.chunked(2).forEach { row ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEach { photo ->
                        PhotoCell(
                            photo = photo,
                            modifier = Modifier.weight(1f),
                            onRemove = { onRemove(photo.path) },
                            onSetCover = { onSetCover(photo.path) }
                        )
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun PhotoCell(
    photo: PhotoDraft,
    modifier: Modifier,
    onRemove: () -> Unit,
    onSetCover: () -> Unit
) {
    Box(modifier.aspectRatio(1.2f)) {
        DishCover(path = photo.path, modifier = Modifier.fillMaxSize(), corner = 12.dp)

        Row(Modifier.align(Alignment.TopEnd).padding(6.dp)) {
            if (!photo.isCover) {
                OverlayIcon(Icons.Filled.StarBorder, "设为封面", onSetCover)
                Spacer(Modifier.width(6.dp))
            }
            OverlayIcon(Icons.Filled.Close, "删除照片", onRemove)
        }

        if (photo.isCover) {
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(50),
                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
            ) {
                Text(
                    text = "封面",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun OverlayIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit
) {
    Surface(
        color = Color.Black.copy(alpha = 0.45f),
        shape = CircleShape,
        modifier = Modifier.size(30.dp).clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, tint = Color.White, modifier = Modifier.size(17.dp))
        }
    }
}

/* ---------------- 食材 ---------------- */

@Composable
private fun IngredientsTab(draft: DishDraft, vm: DishViewModel) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = "按主料、配料、调料分组列清楚，做之前照着备料。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))

        draft.ingredients.forEachIndexed { index, item ->
            IngredientEditor(
                index = index,
                item = item,
                onUpdate = { transform ->
                    vm.updateIngredient(item.key) { transform(it) }
                },
                onRemove = { vm.removeIngredient(item.key) }
            )
            Spacer(Modifier.height(10.dp))
        }

        Button(onClick = { vm.addIngredient() }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("添加食材")
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun IngredientEditor(
    index: Int,
    item: IngredientDraft,
    onUpdate: ((IngredientDraft) -> IngredientDraft) -> Unit,
    onRemove: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "食材 ${index + 1}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onRemove, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "删除食材", modifier = Modifier.size(18.dp))
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ALL_GROUPS.forEach { group ->
                    FilterChip(
                        selected = item.groupName == group,
                        onClick = { onUpdate { it.copy(groupName = group) } },
                        label = { Text(group, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = item.name,
                    onValueChange = { value -> onUpdate { it.copy(name = value) } },
                    label = { Text("名称 *") },
                    placeholder = { Text("番茄") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = item.quantity,
                    onValueChange = { value -> onUpdate { it.copy(quantity = value) } },
                    label = { Text("用量") },
                    placeholder = { Text("2 个") },
                    singleLine = true,
                    modifier = Modifier.width(110.dp)
                )
            }

            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = item.note,
                onValueChange = { value -> onUpdate { it.copy(note = value) } },
                label = { Text("处理备注") },
                placeholder = { Text("切滚刀块 / 提前泡 30 分钟") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/* ---------------- 步骤 ---------------- */

@Composable
private fun StepsTab(
    draft: DishDraft,
    vm: DishViewModel,
    onPickStepPhoto: (String) -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = "一步一条，写清做什么、要多久、这一步放什么。耗时留空表示不限时；每步可以放一张示意图。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))

        draft.steps.forEachIndexed { index, step ->
            StepEditor(
                index = index,
                step = step,
                ingredients = draft.ingredients,
                total = draft.steps.size,
                onUpdate = { transform -> vm.updateStep(step.key) { transform(it) } },
                onRemove = { vm.removeStep(step.key) },
                onMove = { delta -> vm.moveStep(step.key, delta) },
                onToggleIngredient = { key -> vm.toggleStepIngredient(step.key, key) },
                onQuantity = { key, value -> vm.updateStepQuantity(step.key, key, value) },
                onPickPhoto = { onPickStepPhoto(step.key) },
                onClearPhoto = { vm.setStepPhoto(step.key, null) }
            )
            Spacer(Modifier.height(12.dp))
        }

        Button(onClick = { vm.addStep() }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("添加步骤")
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun StepEditor(
    index: Int,
    step: StepDraft,
    ingredients: List<IngredientDraft>,
    total: Int,
    onUpdate: ((StepDraft) -> StepDraft) -> Unit,
    onRemove: () -> Unit,
    onMove: (Int) -> Unit,
    onToggleIngredient: (String) -> Unit,
    onQuantity: (String, String) -> Unit,
    onPickPhoto: () -> Unit,
    onClearPhoto: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "步骤 ${index + 1}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = { onMove(-1) },
                    enabled = index > 0,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(Icons.Filled.ArrowUpward, contentDescription = "上移", modifier = Modifier.size(16.dp))
                }
                IconButton(
                    onClick = { onMove(1) },
                    enabled = index < total - 1,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(Icons.Filled.ArrowDownward, contentDescription = "下移", modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onRemove, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "删除步骤", modifier = Modifier.size(17.dp))
                }
            }

            OutlinedTextField(
                value = step.instruction,
                onValueChange = { value -> onUpdate { it.copy(instruction = value) } },
                label = { Text("这一步做什么 *") },
                placeholder = { Text("热锅倒油，下蛋液划散后盛出") },
                minLines = 2,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))
            StepPhotoEditor(
                path = step.photoPath,
                onPick = onPickPhoto,
                onClear = onClearPhoto
            )

            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = minutesOf(step.durationSec),
                    onValueChange = { value ->
                        val digits = value.filter { it.isDigit() }.take(3)
                        onUpdate { it.copy(durationSec = buildDuration(digits, secondsOf(it.durationSec))) }
                    },
                    label = { Text("分") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(84.dp)
                )
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(
                    value = secondsOf(step.durationSec),
                    onValueChange = { value ->
                        val digits = value.filter { it.isDigit() }.take(2)
                        onUpdate { it.copy(durationSec = buildDuration(minutesOf(it.durationSec), digits)) }
                    },
                    label = { Text("秒") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(84.dp)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "预计耗时",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "本步放入",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (ingredients.isEmpty()) {
                Text(
                    text = "先到「食材」页添加食材，这里才能勾选",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ingredients.forEach { ing ->
                        FilterChip(
                            selected = ing.key in step.ingredientKeys,
                            onClick = { onToggleIngredient(ing.key) },
                            label = { Text(ing.name.ifBlank { "未命名食材" }, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                step.ingredientKeys.forEach { key ->
                    val ing = ingredients.firstOrNull { it.key == key } ?: return@forEach
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = ing.name.ifBlank { "食材" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(72.dp)
                        )
                        OutlinedTextField(
                            value = step.stepQuantities[key].orEmpty(),
                            onValueChange = { value -> onQuantity(key, value) },
                            placeholder = {
                                Text("这步用量，如「一半」", style = MaterialTheme.typography.bodySmall)
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = step.note,
                onValueChange = { value -> onUpdate { it.copy(note = value) } },
                label = { Text("本步小贴士") },
                placeholder = { Text("火候、翻面时机、容易翻车的地方") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/* ---------------- 步骤图 ---------------- */

@Composable
private fun StepPhotoEditor(
    path: String?,
    onPick: () -> Unit,
    onClear: () -> Unit
) {
    if (path.isNullOrBlank()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onPick, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("添加这一步的图片", style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = "可选，一张就够",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        Column {
            DishCover(
                path = path,
                modifier = Modifier.fillMaxWidth().aspectRatio(1.6f),
                corner = 10.dp
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onPick, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("换一张", style = MaterialTheme.typography.labelMedium)
                }
                TextButton(onClick = onClear, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("删掉这张", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

/* ---------------- 耗时换算 ---------------- */

private fun minutesOf(sec: Int?): String = sec?.div(60)?.takeIf { it > 0 }?.toString().orEmpty()

private fun secondsOf(sec: Int?): String = sec?.rem(60)?.takeIf { it > 0 }?.toString().orEmpty()

private fun buildDuration(minutes: String, seconds: String): Int? {
    val total = (minutes.toIntOrNull() ?: 0) * 60 + (seconds.toIntOrNull() ?: 0)
    return total.takeIf { it > 0 }
}

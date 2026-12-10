@file:OptIn(ExperimentalMaterial3Api::class)

package com.chenyachao.besto.ui

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chenyachao.besto.data.DishDetail
import com.chenyachao.besto.util.DishShareCard
import com.chenyachao.besto.util.TimeFormat
import com.chenyachao.besto.viewmodel.DishViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun DetailScreen(
    vm: DishViewModel,
    dishId: Long,
    onEdit: (Long) -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(dishId) { vm.openDetail(dishId) }
    val detail by vm.detail.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var viewerPath by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var shareRequested by remember { mutableStateOf(false) }
    var shareBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val onBackState by rememberUpdatedState(onBack)
    val appContext = context.applicationContext

    // 点分享后异步把卡片画出来，画好再弹预览，避免卡住主线程
    LaunchedEffect(shareRequested) {
        if (!shareRequested) return@LaunchedEffect
        val current = detail
        if (current == null) {
            shareRequested = false
            return@LaunchedEffect
        }
        val rendered = withContext(Dispatchers.IO) {
            runCatching { DishShareCard.render(appContext, current) }.getOrNull()
        }
        if (rendered == null) {
            shareRequested = false
            Toast.makeText(appContext, "生成菜谱图片失败", Toast.LENGTH_SHORT).show()
        } else {
            shareBitmap = rendered
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(detail?.dish?.name ?: "菜谱") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (detail == null) {
                                Toast.makeText(appContext, "菜谱还在读取", Toast.LENGTH_SHORT).show()
                            } else {
                                shareRequested = true
                            }
                        }
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "分享")
                    }
                    IconButton(onClick = { onEdit(dishId) }) {
                        Icon(Icons.Filled.Edit, contentDescription = "编辑")
                    }
                }
            )
        }
    ) { padding ->
        val current = detail
        if (current == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("读取中…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
            ) {
                val coverPath = current.dish.coverPath ?: current.coverPhoto?.path
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clickable(enabled = coverPath != null) { viewerPath = coverPath }
                ) {
                    DishCover(path = coverPath, modifier = Modifier.fillMaxSize(), corner = 0.dp)
                }

                Column(Modifier.padding(horizontal = 20.dp)) {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = current.dish.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MetaPill(current.dish.category)
                        MetaPill(TimeFormat.total(current.totalSeconds), Icons.Filled.Timer)
                        MetaPill("${current.dish.baseServings} 人份")
                        MetaPill("${current.ingredients.size} 种食材")
                    }
                    if (current.dish.description.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = current.dish.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(22.dp))
                    IngredientSection(current = current)

                    Spacer(Modifier.height(22.dp))
                    SectionTitle("做菜步骤")
                    Spacer(Modifier.height(8.dp))
                    current.steps.forEachIndexed { index, step ->
                        StepBlock(
                            detail = current,
                            stepIndex = index,
                            onViewPhoto = { path -> viewerPath = path }
                        )
                        if (index != current.steps.lastIndex) Spacer(Modifier.height(10.dp))
                    }

                    if (current.photos.isNotEmpty()) {
                        Spacer(Modifier.height(22.dp))
                        SectionTitle("成品照")
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(current.photos, key = { it.id }) { photo ->
                                DishCover(
                                    path = photo.path,
                                    modifier = Modifier
                                        .size(104.dp)
                                        .clickable { viewerPath = photo.path }
                                )
                            }
                        }
                    }

                    if (current.dish.note.isNotBlank()) {
                        Spacer(Modifier.height(22.dp))
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer
                            )
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Text(
                                    text = "补充说明",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = current.dish.note,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(20.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "创建于 ${TimeFormat.date(current.dish.createdAt)} · 更新于 ${TimeFormat.date(current.dish.updatedAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = { onEdit(dishId) }, modifier = Modifier.weight(1f)) {
                            Text("编辑这道菜")
                        }
                        TextButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("删除", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    Spacer(Modifier.height(32.dp))
                }
            }
        }
    }

    viewerPath?.let { path ->
        PhotoViewerDialog(path = path, onDismiss = { viewerPath = null })
    }

    shareBitmap?.let { bitmap ->
        ShareDialog(
            bitmap = bitmap,
            dishName = detail?.dish?.name.orEmpty(),
            onDismiss = {
                shareBitmap = null
                shareRequested = false
            }
        )
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "删除「${detail?.dish?.name.orEmpty()}」？",
            message = "食材、步骤、成品照和步骤图都会一起删掉，删除后无法恢复。",
            confirmLabel = "删除",
            onConfirm = {
                vm.deleteDish(dishId) { error ->
                    if (error == null) {
                        onBackState()
                    } else {
                        Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDismiss = { confirmDelete = false }
        )
    }
}

@Composable
private fun IngredientSection(current: DishDetail) {
    val checked = remember(current.dish.id) { mutableStateMapOf<Long, Boolean>() }
    val done = current.ingredients.count { checked[it.id] == true }

    Row(verticalAlignment = Alignment.CenterVertically) {
        SectionTitle("食材准备")
        Spacer(Modifier.weight(1f))
        Text(
            text = "已备 $done / ${current.ingredients.size}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    Spacer(Modifier.height(8.dp))

    current.groupedIngredients.forEach { (group, items) ->
        Spacer(Modifier.height(4.dp))
        Text(
            text = group,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        items.forEach { ingredient ->
            val isChecked = checked[ingredient.id] == true
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { checked[ingredient.id] = !isChecked }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = isChecked,
                    onCheckedChange = { checked[ingredient.id] = it }
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = ingredient.name,
                        style = MaterialTheme.typography.bodyLarge,
                        textDecoration = if (isChecked) TextDecoration.LineThrough else null,
                        color = if (isChecked) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.onSurface
                    )
                    if (ingredient.note.isNotBlank()) {
                        Text(
                            text = ingredient.note,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (ingredient.quantityText.isNotBlank()) {
                    Text(
                        text = ingredient.quantityText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun StepBlock(detail: DishDetail, stepIndex: Int, onViewPhoto: (String) -> Unit = {}) {
    val step = detail.steps[stepIndex]
    val added = detail.links.filter { it.stepId == step.id }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(Modifier.padding(12.dp)) {
            Box(
                Modifier
                    .size(26.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${stepIndex + 1}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = step.instruction,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    MetaPill(TimeFormat.duration(step.durationSec), Icons.Filled.Timer)
                }

                if (added.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    val names = added.mapNotNull { link ->
                        detail.ingredients.firstOrNull { it.id == link.ingredientId }?.let { ing ->
                            if (link.quantityText.isBlank()) ing.name else "${ing.name}（${link.quantityText}）"
                        }
                    }
                    if (names.isNotEmpty()) {
                        Text(
                            text = "本步放入：${names.joinToString("、")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                step.stepPhotoPath?.takeIf { it.isNotBlank() }?.let { path ->
                    Spacer(Modifier.height(8.dp))
                    DishCover(
                        path = path,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.7f)
                            .clickable { onViewPhoto(path) },
                        corner = 10.dp
                    )
                }

                if (step.note.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = step.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

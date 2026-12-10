@file:OptIn(ExperimentalMaterial3Api::class)

package com.chenyachao.besto.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chenyachao.besto.BuildConfig
import com.chenyachao.besto.util.TimeFormat
import com.chenyachao.besto.viewmodel.DishViewModel

@Composable
fun SettingsScreen(vm: DishViewModel, onBack: () -> Unit) {
    val dishes by vm.dishes.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val photoCount by vm.photoCount.collectAsStateWithLifecycle()
    val lastBackupAt by vm.lastBackupAt.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var pendingImport by remember { mutableStateOf<Uri?>(null) }
    // 正在改名的分类；null 表示没开弹窗，original 为 null 表示「新增」
    var editingCategory by remember { mutableStateOf<Pair<String?, String>?>(null) }
    var deletingCategory by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { vm.refreshStats() }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        if (uri != null) {
            vm.exportBackup(uri) { message ->
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) pendingImport = uri
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("设置") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            SectionTitle("数据")
            Spacer(Modifier.height(8.dp))
            Card {
                Column(Modifier.padding(16.dp)) {
                    StatRow("菜谱", "${dishes.size} 道")
                    HorizontalDivider(Modifier.padding(vertical = 10.dp))
                    StatRow("成品照", "$photoCount 张")
                    HorizontalDivider(Modifier.padding(vertical = 10.dp))
                    StatRow(
                        "最近备份",
                        if (lastBackupAt == 0L) "还没备份过" else TimeFormat.dateTime(lastBackupAt)
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            SectionTitle("分类")
            Spacer(Modifier.height(8.dp))
            Text(
                text = "首页筛选条上的分类按这里的顺序排；右边的开关控制这个分类要不要出现在首页（关掉后录入时仍然可选）。改名会连同已记录菜谱的分类一起改。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Card {
                Column(Modifier.padding(vertical = 4.dp)) {
                    categories.forEachIndexed { index, item ->
                        val usedCount = dishes.count { it.category == item.name }
                        CategoryRow(
                            name = item.name,
                            showOnHome = item.showOnHome,
                            usedCount = usedCount,
                            canMoveUp = index > 0,
                            canMoveDown = index < categories.lastIndex,
                            onMoveUp = { vm.moveCategory(item.name, -1) },
                            onMoveDown = { vm.moveCategory(item.name, 1) },
                            onToggleHome = { vm.toggleCategoryOnHome(item.name) },
                            onRename = { editingCategory = item.name to item.name },
                            onDelete = { deletingCategory = item.name }
                        )
                        if (index != categories.lastIndex) {
                            HorizontalDivider(Modifier.padding(horizontal = 12.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { editingCategory = null to "" }) { Text("添加分类") }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { vm.resetCategories() }) { Text("恢复默认") }
            }

            Spacer(Modifier.height(20.dp))
            SectionTitle("备份与恢复")
            Spacer(Modifier.height(8.dp))
            Text(
                text = "备份是一个 .bestobak 压缩包，含全部菜谱、成品照、步骤图，以及分类清单和首页显示设置。换手机时导出来，再导入回去就行。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { exportLauncher.launch(TimeFormat.backupFileName()) },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (busy) "处理中…" else "导出备份")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("从备份文件导入")
            }

            Spacer(Modifier.height(20.dp))
            SectionTitle("示例")
            Spacer(Modifier.height(8.dp))
            Text(
                text = "导入两道示例菜（番茄炒蛋、冬瓜排骨汤），看看结构和写法。只有菜谱为空时才会导入。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(
                onClick = {
                    vm.importSamples { message ->
                        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                    }
                },
                enabled = !busy
            ) { Text("导入示例菜谱") }

            Spacer(Modifier.height(24.dp))
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))
            Text(
                text = "小趴菜 v${BuildConfig.VERSION_NAME} · chenyachao",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "纯本地的私人菜谱本：不联网、不上传、不要账号。数据只存在这台手机的应用目录里，卸载前记得先导出备份。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(32.dp))
        }
    }

    pendingImport?.let { uri ->
        ConfirmDialog(
            title = "导入备份？",
            message = "当前所有菜谱、成品照和步骤图都会被覆盖，分类清单和首页显示设置也会换成本份备份里的，此操作无法撤销。",
            confirmLabel = "覆盖导入",
            onConfirm = {
                vm.importBackup(uri) { message ->
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                }
            },
            onDismiss = { pendingImport = null }
        )
    }

    editingCategory?.let { (original, text) ->
        CategoryEditDialog(
            title = if (original == null) "添加分类" else "改分类名",
            initial = text,
            onDismiss = { editingCategory = null },
            onConfirm = { input ->
                if (original == null) {
                    val error = vm.addCategory(input)
                    if (error != null) {
                        Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
                    } else {
                        editingCategory = null
                    }
                } else {
                    vm.renameCategory(original, input) { error ->
                        if (error != null) {
                            Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
                        } else {
                            editingCategory = null
                        }
                    }
                }
            }
        )
    }

    deletingCategory?.let { name ->
        val used = dishes.count { it.category == name }
        ConfirmDialog(
            title = "删除分类「$name」？",
            message = if (used > 0) {
                "还有 $used 道菜用着这个分类。删掉后菜谱不会丢，只是首页筛选条上不再有它。"
            } else {
                "删掉后首页筛选条上不再有它，随时可以再加回来。"
            },
            confirmLabel = "删除",
            onConfirm = {
                vm.deleteCategory(name)
                deletingCategory = null
            },
            onDismiss = { deletingCategory = null }
        )
    }
}

@Composable
private fun CategoryRow(
    name: String,
    showOnHome: Boolean,
    usedCount: Int,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggleHome: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onMoveUp, enabled = canMoveUp, modifier = Modifier.size(30.dp)) {
            Icon(
                Icons.Filled.KeyboardArrowUp,
                contentDescription = "上移",
                modifier = Modifier.size(18.dp)
            )
        }
        IconButton(onClick = onMoveDown, enabled = canMoveDown, modifier = Modifier.size(30.dp)) {
            Icon(
                Icons.Filled.KeyboardArrowDown,
                contentDescription = "下移",
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
            maxLines = 1
        )
        if (usedCount > 0) {
            Text(
                text = "$usedCount 道",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onRename, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Filled.Edit, contentDescription = "改名", modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
            Icon(
                Icons.Filled.DeleteOutline,
                contentDescription = "删除",
                modifier = Modifier.size(18.dp)
            )
        }
        Switch(checked = showOnHome, onCheckedChange = { onToggleHome() })
    }
}

@Composable
private fun CategoryEditDialog(
    title: String,
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(8) },
                label = { Text("分类名") },
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }, enabled = text.isNotBlank()) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

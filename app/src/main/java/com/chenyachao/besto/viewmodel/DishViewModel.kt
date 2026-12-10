package com.chenyachao.besto.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chenyachao.besto.BestoApp
import com.chenyachao.besto.data.BestoRepository
import com.chenyachao.besto.data.CATEGORY_OTHER
import com.chenyachao.besto.data.CategoryStore
import com.chenyachao.besto.data.Dish
import com.chenyachao.besto.data.DishCategory
import com.chenyachao.besto.data.DishDetail
import com.chenyachao.besto.data.DishDraft
import com.chenyachao.besto.data.IngredientDraft
import com.chenyachao.besto.data.PhotoDraft
import com.chenyachao.besto.data.StepDraft
import com.chenyachao.besto.data.toDraft
import com.chenyachao.besto.util.BackupManager
import com.chenyachao.besto.util.PhotoStorage
import com.chenyachao.besto.util.TextNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class SortMode(val key: String, val label: String) {
    RECENT("recent", "最近编辑"),
    CREATED("created", "添加时间"),
    NAME("name", "按菜名");

    companion object {
        fun of(key: String?): SortMode = entries.firstOrNull { it.key == key } ?: RECENT
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class DishViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as BestoApp).container
    private val repo: BestoRepository = container.repository
    private val dao = container.dao
    private val database = container.database
    private val prefs = app.getSharedPreferences("besto_prefs", Application.MODE_PRIVATE)

    /* ---------------- 列表 + 搜索 ---------------- */

    val dishes: StateFlow<List<Dish>> = repo.observeDishes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _category = MutableStateFlow<String?>(null)
    val category: StateFlow<String?> = _category.asStateFlow()

    /** 分类清单：设置页可增删改、调顺序、控制首页显示 */
    private val _categories = MutableStateFlow(
        CategoryStore.load(prefs.getString(CategoryStore.KEY, null))
    )
    val categories: StateFlow<List<DishCategory>> = _categories.asStateFlow()

    private val _onlyFavorite = MutableStateFlow(false)
    val onlyFavorite: StateFlow<Boolean> = _onlyFavorite.asStateFlow()

    private val _sort = MutableStateFlow(SortMode.of(prefs.getString(KEY_SORT, SortMode.RECENT.key)))
    val sort: StateFlow<SortMode> = _sort.asStateFlow()

    val visibleDishes: StateFlow<List<Dish>> = combine(
        dishes, _query, _category, _onlyFavorite, _sort
    ) { all, query, category, favorite, sortMode ->
        filterDishes(all, query, category, favorite, sortMode)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _searchHistory = MutableStateFlow(loadHistory())
    val searchHistory: StateFlow<List<String>> = _searchHistory.asStateFlow()

    private val _photoCount = MutableStateFlow(0)
    val photoCount: StateFlow<Int> = _photoCount.asStateFlow()

    private val _lastBackupAt = MutableStateFlow(prefs.getLong(KEY_LAST_BACKUP, 0L))
    val lastBackupAt: StateFlow<Long> = _lastBackupAt.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    fun setQuery(value: String) {
        _query.value = value
    }

    fun setCategory(value: String?) {
        _category.value = value
    }

    /* ---------------- 分类管理 ---------------- */

    /** 加一个分类，返回错误提示；成功返回 null */
    fun addCategory(raw: String): String? {
        val name = raw.trim()
        categoryNameError(name)?.let { return it }
        if (_categories.value.any { it.name == name }) return "已经有「$name」这个分类了"
        saveCategories(_categories.value + DishCategory(name = name))
        return null
    }

    /** 改分类名：连同这个分类下的菜谱一起改，搜索语料也换掉 */
    fun renameCategory(oldName: String, rawNewName: String, onResult: (String?) -> Unit) {
        val newName = rawNewName.trim()
        categoryNameError(newName)?.let { return onResult(it) }
        if (newName == oldName) return onResult(null)
        val list = _categories.value
        if (list.any { it.name == newName }) return onResult("已经有「$newName」这个分类了")
        if (list.none { it.name == oldName }) return onResult("分类不存在")
        viewModelScope.launch {
            _busy.value = true
            val result = runCatching { repo.renameCategory(oldName, newName) }
            _busy.value = false
            result.onFailure {
                onResult("改名失败：${it.message ?: "未知错误"}")
            }.onSuccess {
                saveCategories(list.map { if (it.name == oldName) it.copy(name = newName) else it })
                if (_category.value == oldName) _category.value = newName
                onResult(null)
            }
        }
    }

    /** 删分类只删这个分类项，菜谱上的分类名不动，免得误伤已记的内容 */
    fun deleteCategory(name: String) {
        saveCategories(_categories.value.filterNot { it.name == name })
    }

    /** 调顺序：delta 为 -1 上移，+1 下移 */
    fun moveCategory(name: String, delta: Int) {
        val list = _categories.value.toMutableList()
        val from = list.indexOfFirst { it.name == name }
        val to = from + delta
        if (from < 0 || to !in list.indices) return
        val item = list.removeAt(from)
        list.add(to, item)
        saveCategories(list)
    }

    fun toggleCategoryOnHome(name: String) {
        saveCategories(
            _categories.value.map {
                if (it.name == name) it.copy(showOnHome = !it.showOnHome) else it
            }
        )
    }

    fun resetCategories() {
        saveCategories(CategoryStore.defaults())
    }

    private fun saveCategories(list: List<DishCategory>) {
        _categories.value = list
        prefs.edit().putString(CategoryStore.KEY, CategoryStore.save(list)).apply()
        // 正在筛选的分类如果被删掉或从首页藏起来了，退回「全部」
        val current = _category.value
        if (current != null && list.none { it.name == current && it.showOnHome }) {
            _category.value = null
        }
    }

    private fun categoryNameError(name: String): String? = when {
        name.isBlank() -> "分类名不能为空"
        name.length > 8 -> "分类名最多 8 个字"
        name.contains('\n') -> "分类名里不要换行"
        else -> null
    }

    fun toggleOnlyFavorite() {
        _onlyFavorite.value = !_onlyFavorite.value
    }

    fun setSort(mode: SortMode) {
        _sort.value = mode
        prefs.edit().putString(KEY_SORT, mode.key).apply()
    }

    /** 提交搜索时把关键词记进历史，最多留 10 条 */
    fun rememberQuery(raw: String) {
        val keyword = raw.trim()
        if (keyword.length < 1) return
        val next = (listOf(keyword) + _searchHistory.value.filterNot { it == keyword }).take(10)
        _searchHistory.value = next
        prefs.edit().putString(KEY_HISTORY, next.joinToString("\n")).apply()
    }

    fun removeHistory(keyword: String) {
        val next = _searchHistory.value.filterNot { it == keyword }
        _searchHistory.value = next
        prefs.edit().putString(KEY_HISTORY, next.joinToString("\n")).apply()
    }

    fun clearHistory() {
        _searchHistory.value = emptyList()
        prefs.edit().remove(KEY_HISTORY).apply()
    }

    /* ---------------- 详情 ---------------- */

    private val _detailId = MutableStateFlow(0L)
    private val _detailTick = MutableStateFlow(0)

    val detail: StateFlow<DishDetail?> = combine(_detailId, _detailTick) { id, _ -> id }
        .flatMapLatest { id ->
            flow {
                emit(if (id <= 0L) null else withContext(Dispatchers.IO) { repo.loadDetail(id) })
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun openDetail(id: Long) {
        _detailId.value = id
    }

    fun refreshDetail() {
        _detailTick.value += 1
    }

    /* ---------------- 编辑草稿 ---------------- */

    private val _draft = MutableStateFlow<DishDraft?>(null)
    val draft: StateFlow<DishDraft?> = _draft.asStateFlow()

    /** 有没有改过内容，返回时用来判断要不要弹「放弃编辑」 */
    private val _dirty = MutableStateFlow(false)
    val dirty: StateFlow<Boolean> = _dirty.asStateFlow()

    /** 进入编辑时已有的照片（成品照 + 步骤图），提交后才知道哪些被删掉，需要清理文件 */
    private var initialPhotos: Set<String> = emptySet()
    private var initialStepPhotos: Set<String> = emptySet()

    fun startNewDraft() {
        initialPhotos = emptySet()
        initialStepPhotos = emptySet()
        _dirty.value = false
        _draft.value = DishDraft(
            category = _categories.value.firstOrNull()?.name ?: CATEGORY_OTHER
        )
    }

    fun startEditDraft(dishId: Long) {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) { repo.loadDetail(dishId) }
            if (loaded == null) {
                _draft.value = null
                return@launch
            }
            val draft = loaded.toDraft()
            initialPhotos = draft.photos.map { it.path }.toSet()
            initialStepPhotos = draft.steps.mapNotNull { it.photoPath }.toSet()
            _dirty.value = false
            _draft.value = draft
        }
    }

    /** 放弃编辑：把这次新导入但没保存的照片删掉，避免垃圾文件 */
    fun discardDraft() {
        val current = _draft.value
        if (current != null) {
            val added = current.photos.map { it.path }.toSet() - initialPhotos
            added.forEach { PhotoStorage.deleteImage(getApplication(), it) }
            val addedStepPhotos = current.steps.mapNotNull { it.photoPath }.toSet() - initialStepPhotos
            addedStepPhotos.forEach { PhotoStorage.deleteImage(getApplication(), it) }
        }
        _dirty.value = false
        _draft.value = null
    }

    /** 保存成功后收起草稿，不删任何照片 */
    fun closeDraft() {
        _dirty.value = false
        _draft.value = null
    }

    fun updateDraft(transform: (DishDraft) -> DishDraft) {
        _draft.value = _draft.value?.let(transform)
        _dirty.value = true
    }

    fun updateName(value: String) = updateDraft { it.copy(name = value) }
    fun updateCategory(value: String) = updateDraft { it.copy(category = value) }
    fun updateDescription(value: String) = updateDraft { it.copy(description = value) }
    fun updateNote(value: String) = updateDraft { it.copy(note = value) }
    fun updateServings(value: Int) = updateDraft { it.copy(baseServings = value.coerceIn(1, 20)) }
    fun toggleFavorite() = updateDraft { it.copy(favorite = !it.favorite) }

    /* 照片 */

    fun addPhotos(paths: List<String>) = updateDraft { draft ->
        val existing = draft.photos.map { it.path }.toSet()
        val fresh = paths.filter { it.isNotBlank() && it !in existing }
            .map { PhotoDraft(path = it, isCover = draft.photos.isEmpty()) }
        draft.copy(photos = draft.photos + fresh)
    }

    fun removePhoto(path: String) = updateDraft { draft ->
        val rest = draft.photos.filterNot { it.path == path }
        draft.copy(photos = if (rest.none { it.isCover } && rest.isNotEmpty()) {
            rest.mapIndexed { index, photo -> if (index == 0) photo.copy(isCover = true) else photo }
        } else {
            rest
        })
    }

    fun setCover(path: String) = updateDraft { draft ->
        draft.copy(photos = draft.photos.map { it.copy(isCover = it.path == path) })
    }

    /* 食材 */

    fun addIngredient(group: String = IngredientDraft().groupName) = updateDraft { draft ->
        draft.copy(ingredients = draft.ingredients + IngredientDraft(groupName = group))
    }

    fun updateIngredient(key: String, transform: (IngredientDraft) -> IngredientDraft) = updateDraft { draft ->
        draft.copy(ingredients = draft.ingredients.map { if (it.key == key) transform(it) else it })
    }

    fun removeIngredient(key: String) = updateDraft { draft ->
        draft.copy(
            ingredients = draft.ingredients.filterNot { it.key == key },
            steps = draft.steps.map { step ->
                step.copy(
                    ingredientKeys = step.ingredientKeys - key,
                    stepQuantities = step.stepQuantities - key
                )
            }
        )
    }

    /* 步骤 */

    fun addStep() = updateDraft { draft -> draft.copy(steps = draft.steps + StepDraft()) }

    fun updateStep(key: String, transform: (StepDraft) -> StepDraft) = updateDraft { draft ->
        draft.copy(steps = draft.steps.map { if (it.key == key) transform(it) else it })
    }

    fun removeStep(key: String) = updateDraft { draft ->
        draft.copy(steps = draft.steps.filterNot { it.key == key })
    }

    fun moveStep(key: String, delta: Int) = updateDraft { draft ->
        val index = draft.steps.indexOfFirst { it.key == key }
        val target = index + delta
        if (index < 0 || target !in draft.steps.indices) {
            draft
        } else {
            val mutable = draft.steps.toMutableList()
            val item = mutable.removeAt(index)
            mutable.add(target, item)
            draft.copy(steps = mutable)
        }
    }

    fun toggleStepIngredient(stepKey: String, ingredientKey: String) = updateDraft { draft ->
        draft.copy(steps = draft.steps.map { step ->
            if (step.key != stepKey) step
            else if (ingredientKey in step.ingredientKeys) {
                step.copy(
                    ingredientKeys = step.ingredientKeys - ingredientKey,
                    stepQuantities = step.stepQuantities - ingredientKey
                )
            } else {
                step.copy(ingredientKeys = step.ingredientKeys + ingredientKey)
            }
        })
    }

    fun updateStepQuantity(stepKey: String, ingredientKey: String, value: String) = updateDraft { draft ->
        draft.copy(steps = draft.steps.map { step ->
            if (step.key == stepKey) {
                step.copy(stepQuantities = step.stepQuantities + (ingredientKey to value))
            } else {
                step
            }
        })
    }

    /**
     * 给某一步换图 / 去图。旧图只有「这次新导入、还没保存」时才删，
     * 已保存的图留到保存成功后按集合差清理，免得放弃编辑把原菜谱的图删掉。
     */
    fun setStepPhoto(stepKey: String, path: String?) = updateDraft { draft ->
        val step = draft.steps.firstOrNull { it.key == stepKey }
        val old = step?.photoPath
        if (!old.isNullOrBlank() && old != path && old !in initialStepPhotos) {
            PhotoStorage.deleteImage(getApplication(), old)
        }
        draft.copy(steps = draft.steps.map {
            if (it.key == stepKey) it.copy(photoPath = path?.takeIf { p -> p.isNotBlank() }) else it
        })
    }

    /* ---------------- 保存 / 删除 ---------------- */

    fun saveDraft(onResult: (Long?, String?) -> Unit) {
        val draft = _draft.value ?: return onResult(null, "没有可保存的内容")
        draft.validate()?.let { return onResult(null, it) }
        viewModelScope.launch {
            _busy.value = true
            val result = runCatching { repo.saveDraft(draft) }
            _busy.value = false
            result.onSuccess { id ->
                val removed = initialPhotos - draft.photos.map { it.path }.toSet()
                removed.forEach { PhotoStorage.deleteImage(getApplication(), it) }
                val removedStepPhotos = initialStepPhotos - draft.steps.mapNotNull { it.photoPath }.toSet()
                removedStepPhotos.forEach { PhotoStorage.deleteImage(getApplication(), it) }
                initialPhotos = draft.photos.map { it.path }.toSet()
                initialStepPhotos = draft.steps.mapNotNull { it.photoPath }.toSet()
                _draft.value = draft.copy(id = id)
                _dirty.value = false
                refreshDetail()
                _photoCount.value = withContext(Dispatchers.IO) { repo.photoCount() }
                onResult(id, null)
            }.onFailure { error ->
                onResult(null, "保存失败：${error.message ?: "未知错误"}")
            }
        }
    }

    fun deleteDish(id: Long, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val result = runCatching {
                val files = repo.deleteDish(id)
                files.forEach { PhotoStorage.deleteImage(getApplication(), it) }
            }
            result.onFailure { onResult(it.message ?: "删除失败") }
                .onSuccess { onResult(null) }
        }
    }

    /* ---------------- 示例数据 / 统计 ---------------- */

    fun importSamples(onResult: (String) -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            val result = runCatching { repo.seedSamplesIfEmpty() }
            _busy.value = false
            result.onSuccess { added ->
                onResult(if (added) "示例菜谱已导入" else "已经有菜谱了，示例没有导入")
            }.onFailure {
                onResult("导入示例失败：${it.message ?: "未知错误"}")
            }
        }
    }

    fun refreshStats() {
        viewModelScope.launch {
            _photoCount.value = withContext(Dispatchers.IO) { repo.photoCount() }
        }
    }

    /* ---------------- 备份 ---------------- */

    fun exportBackup(uri: Uri, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            val result = runCatching {
                val app = getApplication<Application>()
                val output = app.contentResolver.openOutputStream(uri)
                    ?: throw IllegalStateException("无法写入所选文件")
                val config = BackupManager.Config(
                    categories = _categories.value,
                    sortMode = _sort.value.key
                )
                output.use { BackupManager.export(app, dao, config, it) }
            }
            _busy.value = false
            result.onSuccess { summary ->
                val now = System.currentTimeMillis()
                _lastBackupAt.value = now
                prefs.edit().putLong(KEY_LAST_BACKUP, now).apply()
                onResult("已导出 ${summary.dishes} 道菜、${summary.photos} 张照片")
            }.onFailure { onResult("导出失败：${it.message ?: "未知错误"}") }
        }
    }

    fun importBackup(uri: Uri, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            val result = runCatching {
                val app = getApplication<Application>()
                val input = app.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("无法读取所选文件")
                input.use { BackupManager.import(app, database, dao, it) }
            }
            _busy.value = false
            result.onSuccess { summary ->
                refreshDetail()
                refreshStats()
                applyImportedConfig(summary.config)
                val categoryHint = if (summary.config.categories.isNotEmpty()) {
                    "、${summary.config.categories.size} 个分类"
                } else {
                    ""
                }
                onResult("已导入 ${summary.dishes} 道菜、${summary.photos} 张照片$categoryHint")
            }.onFailure { onResult("导入失败：${it.message ?: "未知错误"}") }
        }
    }

    /** 备份里带了分类清单和显示设置就覆盖本地；老备份没带就保持现状 */
    private fun applyImportedConfig(config: BackupManager.Config) {
        if (config.categories.isNotEmpty()) saveCategories(config.categories)
        config.sortMode?.let { key -> setSort(SortMode.of(key)) }
    }

    /* ---------------- 内部工具 ---------------- */

    private fun loadHistory(): List<String> =
        prefs.getString(KEY_HISTORY, "")
            .orEmpty()
            .split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    companion object {
        private const val KEY_SORT = "sort_mode"
        private const val KEY_HISTORY = "search_history"
        private const val KEY_LAST_BACKUP = "last_backup_at"
    }
}

/**
 * 搜索 + 筛选 + 排序。抽成纯函数，便于单测（中文子串、多词 AND、菜名优先）。
 */
internal fun filterDishes(
    all: List<Dish>,
    query: String,
    category: String?,
    onlyFavorite: Boolean,
    sort: SortMode
): List<Dish> {
    val words = TextNormalizer.tokens(query)
    var list = if (words.isEmpty()) all else all.filter { dish -> words.all { dish.searchText.contains(it) } }
    if (category != null) list = list.filter { it.category == category }
    if (onlyFavorite) list = list.filter { it.favorite }
    list = when (sort) {
        SortMode.RECENT -> list.sortedByDescending { it.updatedAt }
        SortMode.CREATED -> list.sortedByDescending { it.createdAt }
        SortMode.NAME -> list.sortedBy { it.name }
    }
    if (words.isNotEmpty()) {
        // 菜名命中的排前面；sortedWith 是稳定排序，能保留上面选定的次级顺序
        val normalized = TextNormalizer.normalize(query)
        list = list.sortedWith(compareBy { if (it.name.contains(normalized)) 0 else 1 })
    }
    return list
}

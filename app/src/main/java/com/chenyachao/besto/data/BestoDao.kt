package com.chenyachao.besto.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BestoDao {

    /* ---------- 读 ---------- */

    @Query("SELECT * FROM dishes ORDER BY updatedAt DESC")
    fun observeDishes(): Flow<List<Dish>>

    @Query("SELECT * FROM dishes WHERE id = :id")
    suspend fun dish(id: Long): Dish?

    @Query("SELECT * FROM dishes WHERE id = :id")
    fun observeDish(id: Long): Flow<Dish?>

    @Query("SELECT COUNT(*) FROM dishes")
    suspend fun dishCount(): Int

    @Query("SELECT * FROM ingredients WHERE dishId = :dishId ORDER BY sortIndex, id")
    suspend fun ingredients(dishId: Long): List<Ingredient>

    @Query("SELECT * FROM cook_steps WHERE dishId = :dishId ORDER BY stepNo, id")
    suspend fun steps(dishId: Long): List<CookStep>

    @Query("SELECT * FROM dish_photos WHERE dishId = :dishId ORDER BY sortIndex, id")
    suspend fun photos(dishId: Long): List<DishPhoto>

    @Query(
        "SELECT si.* FROM step_ingredients si " +
            "INNER JOIN cook_steps cs ON si.stepId = cs.id " +
            "WHERE cs.dishId = :dishId"
    )
    suspend fun stepLinks(dishId: Long): List<StepIngredient>

    /** 备份用：全量导出，不分菜谱 */
    @Query("SELECT * FROM dishes") suspend fun allDishes(): List<Dish>
    @Query("SELECT * FROM ingredients") suspend fun allIngredients(): List<Ingredient>
    @Query("SELECT * FROM cook_steps") suspend fun allSteps(): List<CookStep>
    @Query("SELECT * FROM step_ingredients") suspend fun allStepLinks(): List<StepIngredient>
    @Query("SELECT * FROM dish_photos") suspend fun allPhotos(): List<DishPhoto>
    @Query("SELECT COUNT(*) FROM dish_photos") suspend fun photoCount(): Int

    /** 分类改名用：拿到这个分类下的菜，逐个把分类名和搜索语料换掉 */
    @Query("SELECT * FROM dishes WHERE category = :category")
    suspend fun dishesInCategory(category: String): List<Dish>

    @Query("SELECT COUNT(*) FROM dishes WHERE category = :category")
    suspend fun countInCategory(category: String): Int

    /* ---------- 写 ---------- */

    @Insert
    suspend fun insertDish(dish: Dish): Long

    @Update
    suspend fun updateDish(dish: Dish)

    @Insert
    suspend fun insertIngredients(items: List<Ingredient>): List<Long>

    @Insert
    suspend fun insertSteps(items: List<CookStep>): List<Long>

    @Insert
    suspend fun insertStepLinks(items: List<StepIngredient>)

    @Insert
    suspend fun insertPhotos(items: List<DishPhoto>): List<Long>

    @Query(
        "UPDATE dishes SET coverPath = :path, searchText = :searchText, " +
            "totalSeconds = :totalSeconds, ingredientCount = :ingredientCount, " +
            "updatedAt = :now WHERE id = :id"
    )
    suspend fun updateMeta(
        id: Long,
        path: String?,
        searchText: String,
        totalSeconds: Int,
        ingredientCount: Int,
        now: Long
    )

    /** 分类改名：只动分类名和已缓存的搜索语料，其他字段不管 */
    @Query("UPDATE dishes SET category = :category, searchText = :searchText WHERE id = :id")
    suspend fun renameCategoryOf(id: Long, category: String, searchText: String)

    /* ---------- 清理 ---------- */

    @Query("DELETE FROM dishes WHERE id = :dishId")
    suspend fun deleteDishRow(dishId: Long)

    @Query("DELETE FROM ingredients WHERE dishId = :dishId")
    suspend fun clearIngredients(dishId: Long)

    @Query("DELETE FROM cook_steps WHERE dishId = :dishId")
    suspend fun clearSteps(dishId: Long)

    @Query("DELETE FROM dish_photos WHERE dishId = :dishId")
    suspend fun clearPhotos(dishId: Long)

    /** 投放关系随步骤一起删，先删关系避免外键报错 */
    @Query(
        "DELETE FROM step_ingredients WHERE stepId IN " +
            "(SELECT id FROM cook_steps WHERE dishId = :dishId)"
    )
    suspend fun clearStepLinks(dishId: Long)

    /* ---------- 备份导入用：整表覆盖 ---------- */

    @Query("DELETE FROM step_ingredients") suspend fun wipeStepLinks()
    @Query("DELETE FROM cook_steps") suspend fun wipeSteps()
    @Query("DELETE FROM ingredients") suspend fun wipeIngredients()
    @Query("DELETE FROM dish_photos") suspend fun wipePhotos()
    @Query("DELETE FROM dishes") suspend fun wipeDishes()
}

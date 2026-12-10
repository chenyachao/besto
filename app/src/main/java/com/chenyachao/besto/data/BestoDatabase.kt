package com.chenyachao.besto.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Dish::class, Ingredient::class, CookStep::class, StepIngredient::class, DishPhoto::class],
    version = 2,
    exportSchema = false
)
abstract class BestoDatabase : RoomDatabase() {

    abstract fun dao(): BestoDao

    companion object {
        @Volatile
        private var instance: BestoDatabase? = null

        /** v1 → v2：步骤多了「这一步的示意图」一列，老数据这一列为空 */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cook_steps ADD COLUMN stepPhotoPath TEXT")
            }
        }

        fun get(context: Context): BestoDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    BestoDatabase::class.java,
                    "besto.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}

package com.example.pocketplan.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Database(
    entities = [
        TransactionEntity::class,
        CategoryEntity::class,
        SavingsGoalEntity::class,
        BudgetLimitEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class PocketPlanDatabase : RoomDatabase() {

    abstract fun transactionDao(): TransactionDao

    companion object {
        @Volatile
        private var instance: PocketPlanDatabase? = null

        fun get(context: Context): PocketPlanDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PocketPlanDatabase::class.java,
                    "pocketplan.db"
                )
                    .addMigrations(
                        migrate1To2(context.applicationContext),
                        migrate2To3(),
                        migrate3To4()
                    )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
    }
}

private fun migrate3To4(): Migration {
    return object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // Wiele celów oszczędnościowych: dotychczasowy pojedynczy cel
            // staje się pierwszym wpisem nowej tabeli z automatycznym id.
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `savings_goals_new` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `name` TEXT NOT NULL,
                    `target` REAL NOT NULL,
                    `saved` REAL NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO `savings_goals_new` (`name`, `target`, `saved`)
                SELECT `name`, `target`, `saved`
                FROM `savings_goals`
                WHERE TRIM(`name`) != '' AND `target` > 0
                """.trimIndent()
            )
            db.execSQL("DROP TABLE `savings_goals`")
            db.execSQL("ALTER TABLE `savings_goals_new` RENAME TO `savings_goals`")
        }
    }
}

private fun migrate2To3(): Migration {
    val monthKey = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    return object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // Dotychczasowy limit był wspólny dla wszystkich miesięcy –
            // przenosimy go do bieżącego miesiąca.
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `budget_limits_new` (
                    `monthKey` TEXT NOT NULL,
                    `monthlyLimit` REAL NOT NULL,
                    PRIMARY KEY(`monthKey`)
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT OR REPLACE INTO `budget_limits_new` (`monthKey`, `monthlyLimit`)
                SELECT ?, `monthlyLimit` FROM `budget_limits` WHERE `id` = 1
                """.trimIndent(),
                arrayOf<Any?>(monthKey)
            )
            db.execSQL("DROP TABLE `budget_limits`")
            db.execSQL("ALTER TABLE `budget_limits_new` RENAME TO `budget_limits`")
        }
    }
}

private fun migrate1To2(context: Context): Migration {
    val prefs = context.getSharedPreferences("PocketPlanData", Context.MODE_PRIVATE)

    return object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `categories` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `name` TEXT NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_categories_name` ON `categories` (`name`)"
            )

            db.execSQL(
                """
                INSERT OR IGNORE INTO `categories` (`name`)
                SELECT DISTINCT CASE
                    WHEN `category` IS NULL OR TRIM(`category`) = '' THEN 'Inne'
                    ELSE `category`
                END
                FROM `transactions`
                """.trimIndent()
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `transactions_new` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `amount` REAL NOT NULL,
                    `categoryId` INTEGER NOT NULL,
                    `description` TEXT NOT NULL,
                    `isExpense` INTEGER NOT NULL,
                    `date` TEXT NOT NULL,
                    FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transactions_categoryId` ON `transactions_new` (`categoryId`)"
            )

            db.execSQL(
                """
                INSERT INTO `transactions_new` (`id`, `amount`, `categoryId`, `description`, `isExpense`, `date`)
                SELECT t.`id`,
                       t.`amount`,
                       c.`id`,
                       t.`description`,
                       t.`isExpense`,
                       t.`date`
                FROM `transactions` t
                INNER JOIN `categories` c
                    ON c.`name` = CASE
                        WHEN t.`category` IS NULL OR TRIM(t.`category`) = '' THEN 'Inne'
                        ELSE t.`category`
                    END
                """.trimIndent()
            )

            db.execSQL("DROP TABLE `transactions`")
            db.execSQL("ALTER TABLE `transactions_new` RENAME TO `transactions`")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `budget_limits` (
                    `id` INTEGER PRIMARY KEY NOT NULL,
                    `monthlyLimit` REAL NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `savings_goals` (
                    `id` INTEGER PRIMARY KEY NOT NULL,
                    `name` TEXT NOT NULL,
                    `target` REAL NOT NULL,
                    `saved` REAL NOT NULL
                )
                """.trimIndent()
            )

            db.execSQL(
                "INSERT OR REPLACE INTO `budget_limits` (`id`, `monthlyLimit`) VALUES (1, ?)",
                arrayOf<Any?>(prefs.getFloat("monthly_limit", 0f).toDouble())
            )
            db.execSQL(
                "INSERT OR REPLACE INTO `savings_goals` (`id`, `name`, `target`, `saved`) VALUES (1, ?, ?, ?)",
                arrayOf<Any?>(
                    prefs.getString("goal_name", "") ?: "",
                    prefs.getFloat("goal_target", 0f).toDouble(),
                    prefs.getFloat("goal_saved", 0f).toDouble()
                )
            )

            val hasTransactions = db.query("SELECT COUNT(*) FROM `transactions`").use { cursor ->
                cursor.moveToFirst() && cursor.getInt(0) > 0
            }
            if (prefs.getBoolean("transactions_migrated_to_room", false) || hasTransactions) {
                prefs.edit().putBoolean("transactions_migrated_to_room", true).commit()
            }
        }
    }
}

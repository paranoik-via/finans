package ru.rashody.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import ru.rashody.app.data.db.entity.Category
import ru.rashody.app.data.db.entity.Expense
import ru.rashody.app.data.db.entity.Person
import ru.rashody.app.data.db.entity.PlannedExpense

@Database(
    entities = [Expense::class, Category::class, PlannedExpense::class, Person::class],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun expenseDao(): ExpenseDao
    abstract fun categoryDao(): CategoryDao
    abstract fun plannedExpenseDao(): PlannedExpenseDao
    abstract fun personDao(): PersonDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        /** Таблица запланированных расходов (версия 2). */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `planned_expenses` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`amount` INTEGER NOT NULL, " +
                        "`categoryId` INTEGER NOT NULL, " +
                        "`date` INTEGER NOT NULL, " +
                        "`periodicity` TEXT NOT NULL, " +
                        "`note` TEXT, " +
                        "FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) " +
                        "ON DELETE RESTRICT ON UPDATE NO ACTION)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_planned_expenses_categoryId` " +
                        "ON `planned_expenses` (`categoryId`)"
                )
            }
        }

        /**
         * Справочник «Люди» и колонка personId в расходах и планах (версия 3).
         * SQLite не может добавить к существующей таблице колонку с внешним
         * ключом, поэтому expenses и planned_expenses перестраиваются:
         * копия данных → старая таблица удаляется → копия переименовывается.
         */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `persons` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`emoji` TEXT NOT NULL)"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_persons_name` ON `persons` (`name`)"
                )

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `_new_expenses` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`amount` INTEGER NOT NULL, " +
                        "`categoryId` INTEGER NOT NULL, " +
                        "`date` INTEGER NOT NULL, " +
                        "`note` TEXT, " +
                        "`personId` INTEGER, " +
                        "FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) " +
                        "ON DELETE RESTRICT ON UPDATE NO ACTION, " +
                        "FOREIGN KEY(`personId`) REFERENCES `persons`(`id`) " +
                        "ON DELETE RESTRICT ON UPDATE NO ACTION)"
                )
                db.execSQL(
                    "INSERT INTO `_new_expenses` (`id`, `amount`, `categoryId`, `date`, `note`, `personId`) " +
                        "SELECT `id`, `amount`, `categoryId`, `date`, `note`, NULL FROM `expenses`"
                )
                db.execSQL("DROP TABLE `expenses`")
                db.execSQL("ALTER TABLE `_new_expenses` RENAME TO `expenses`")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_expenses_categoryId` ON `expenses` (`categoryId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_expenses_personId` ON `expenses` (`personId`)"
                )

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `_new_planned_expenses` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`amount` INTEGER NOT NULL, " +
                        "`categoryId` INTEGER NOT NULL, " +
                        "`date` INTEGER NOT NULL, " +
                        "`periodicity` TEXT NOT NULL, " +
                        "`note` TEXT, " +
                        "`personId` INTEGER, " +
                        "FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) " +
                        "ON DELETE RESTRICT ON UPDATE NO ACTION, " +
                        "FOREIGN KEY(`personId`) REFERENCES `persons`(`id`) " +
                        "ON DELETE RESTRICT ON UPDATE NO ACTION)"
                )
                db.execSQL(
                    "INSERT INTO `_new_planned_expenses` (`id`, `amount`, `categoryId`, `date`, `periodicity`, `note`, `personId`) " +
                        "SELECT `id`, `amount`, `categoryId`, `date`, `periodicity`, `note`, NULL FROM `planned_expenses`"
                )
                db.execSQL("DROP TABLE `planned_expenses`")
                db.execSQL("ALTER TABLE `_new_planned_expenses` RENAME TO `planned_expenses`")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_planned_expenses_categoryId` " +
                        "ON `planned_expenses` (`categoryId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_planned_expenses_personId` " +
                        "ON `planned_expenses` (`personId`)"
                )
            }
        }

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "finans.db"
                )
                .addCallback(SeedCallback)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
                .also { instance = it }
            }

        /** При первом создании базы заполняет её стандартными категориями. */
        private object SeedCallback : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                DefaultCategories.forEach { category ->
                    db.execSQL(
                        "INSERT INTO categories (name, color, emoji) VALUES (?, ?, ?)",
                        arrayOf(category.name, category.color, category.emoji)
                    )
                }
            }
        }
    }
}

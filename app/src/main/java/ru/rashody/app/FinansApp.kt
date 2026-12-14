package ru.rashody.app

import android.app.Application
import ru.rashody.app.data.db.AppDatabase
import ru.rashody.app.data.export.JsonExporter
import ru.rashody.app.data.export.JsonImporter
import ru.rashody.app.data.export.XlsxExporter
import ru.rashody.app.data.repo.BackupRepository
import ru.rashody.app.data.repo.BalanceRepository
import ru.rashody.app.data.repo.CategoryRepository
import ru.rashody.app.data.repo.ExpenseRepository
import ru.rashody.app.data.repo.PersonRepository
import ru.rashody.app.data.repo.PlannedExpenseRepository
import ru.rashody.app.data.xlsx.XlsxImporter
import ru.rashody.app.util.DateUtils
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Простой контейнер зависимостей (вместо DI-фреймворка). */
class AppContainer(application: Application) {
    private val appContext = application.applicationContext

    private val database: AppDatabase = AppDatabase.get(appContext)

    val expenseRepository = ExpenseRepository(database.expenseDao())
    val categoryRepository = CategoryRepository(database.categoryDao())
    val personRepository = PersonRepository(database.personDao())
    val plannedRepository = PlannedExpenseRepository(
        db = database,
        dao = database.plannedExpenseDao(),
        expenseDao = database.expenseDao()
    )
    val balanceRepository = BalanceRepository(appContext)
    val jsonExporter = JsonExporter(
        context = appContext,
        expenseRepository = expenseRepository,
        categoryRepository = categoryRepository,
        personRepository = personRepository,
        plannedRepository = plannedRepository,
        balanceRepository = balanceRepository
    )
    val jsonImporter = JsonImporter(
        context = appContext,
        db = database,
        balanceRepository = balanceRepository
    )
    val xlsxExporter = XlsxExporter(
        context = appContext,
        expenseRepository = expenseRepository,
        categoryRepository = categoryRepository,
        personRepository = personRepository
    )
    val xlsxImporter = XlsxImporter(
        context = appContext,
        expenseRepository = expenseRepository,
        categoryRepository = categoryRepository,
        personRepository = personRepository
    )
    val backupRepository = BackupRepository(appContext, jsonExporter)
}

class FinansApp : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Списания по плану: догоняем пропущенное при запуске
        // и повторяем в начале каждых суток, пока приложение живо.
        appScope.launch {
            DateUtils.todayFlow(ZoneId.systemDefault()).collect { today ->
                container.plannedRepository.processDue(today)
            }
        }
        // Автобэкап: при запуске проверяем, не пора ли сохранить недельную копию.
        appScope.launch {
            container.backupRepository.maybeAutoBackup()
        }
    }
}

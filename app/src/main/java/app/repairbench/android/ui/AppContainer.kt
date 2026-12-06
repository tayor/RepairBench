package app.repairbench.android.ui

import android.content.Context
import app.repairbench.android.data.local.AppPreferences
import app.repairbench.android.data.local.RepairBenchDatabase
import app.repairbench.android.data.repository.RepairBenchRepository
import app.repairbench.android.service.BackupAndExportService
import app.repairbench.android.service.MediaStorageService
import app.repairbench.android.service.PdfDocumentService

/**
 * Simple, transparent constructor-injection graph for RepairBench.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: RepairBenchDatabase = RepairBenchDatabase.create(appContext)
    val preferences: AppPreferences = AppPreferences(appContext)
    val mediaStorage: MediaStorageService = MediaStorageService(appContext)
    val repository: RepairBenchRepository = RepairBenchRepository(appContext, database, preferences)
    val pdfService: PdfDocumentService = PdfDocumentService(appContext, mediaStorage)
    val backupService: BackupAndExportService = BackupAndExportService(appContext, database, repository, preferences)
}

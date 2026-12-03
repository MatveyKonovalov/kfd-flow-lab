package lab.fixed.flow

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import lab.fixed.Indexer
import lab.fixed.Stats
import kotlin.coroutines.cancellation.CancellationException

interface Sender {
    val progress: StateFlow<ImportProject>

    suspend fun sendLines(fileType: String = "kt", fileAmount: Int = 3)
    fun restart()
    suspend fun repeatWithLastCorrectPage()
}

class SenderImpl(private val reader: Reader) : Sender {
    private val _progress = MutableStateFlow(ImportProject(Status.AT_WORK, 0, 0))
    override val progress = _progress.asStateFlow()
    private var indexer = Indexer()
    private var lastFileType: String? = null
    private var lastAmount: Int = 3

    override suspend fun sendLines(fileType: String, fileAmount: Int) {
        require(fileAmount > 0) { "File amount must be positive" }

        if (lastFileType != null && lastFileType != fileType) restart()
        lastFileType = fileType
        lastAmount = fileAmount

        val remaining = fileAmount - progress.value.files
        if (remaining <= 0) {
            changeProgress(Status.DONE, indexer.snapshot())
            return
        }

        try {
            reader.readLines(extension = fileType, filesAmount = remaining).collect { file ->
                indexer.record(path = file.path, lines = file.amount)
                changeProgress(Status.AT_WORK, indexer.snapshot())
            }
        } catch (e: CancellationException) {
            changeProgress(Status.CANCELLED, indexer.snapshot())
            throw e
        } catch (e: Exception) {
            changeProgress(Status.ERROR, indexer.snapshot(), reader.errorPage)
            throw e
        }

        changeProgress(Status.DONE, indexer.snapshot())
    }

    override fun restart() {
        _progress.value = ImportProject(Status.AT_WORK, 0, 0)
        reader.startPage = 1
        lastFileType = null
        indexer = Indexer()
    }

    override suspend fun repeatWithLastCorrectPage() {
        sendLines(lastFileType ?: "kt", lastAmount)
    }

    private fun changeProgress(status: Status, stats: Stats, problemPage: Int? = null) {
        _progress.value = ImportProject(
            status = status,
            recorderLines = stats.totalLines,
            files = stats.filesByExtension.values.sum(),
            problemPage = problemPage,
        )
    }
}
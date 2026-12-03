package lab.fixed.flow

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlin.coroutines.cancellation.CancellationException

interface Reader {
    var startPage: Int
    val errorPage: Int?

    fun readLines(extension: String, filesAmount: Int): Flow<FileData>
    fun fixPage()
}

class ReaderImpl(
    private val loader: PageLoader,
    override var startPage: Int = 1,
) : Reader {
    override var errorPage: Int? = null
        private set

    override fun readLines(extension: String, filesAmount: Int): Flow<FileData> =
        flow {
            errorPage = null
            var cnt = 0
            var currentPage = loadPage(startPage)

            while (cnt < filesAmount) {
                for (file in currentPage.files) {
                    if (file.path.substringAfterLast(".", "") == extension) {
                        emit(FileData(file.path, file.amount))
                        cnt++
                        if (cnt == filesAmount) break
                    }
                }

                if (currentPage.nextNum == null || cnt == filesAmount) break

                currentPage = loadPage(currentPage.nextNum)
            }
        }

    override fun fixPage() {
        errorPage?.let { startPage = it }
        loader.fixPage()
        errorPage = null
    }

    private fun loadPage(number: Int): Page =
        try {
            loader.loadPage(number)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorPage = number
            throw e
        }
}
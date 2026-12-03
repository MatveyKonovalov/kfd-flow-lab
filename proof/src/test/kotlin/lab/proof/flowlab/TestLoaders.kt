package lab.proof.flowlab

import lab.fixed.flow.Page
import lab.fixed.flow.PageLoader
import lab.fixed.flow.PageLoaderImpl
import lab.fixed.flow.RepositoryImpl
import java.util.concurrent.CountDownLatch

class BlockingPageLoader(
    private val started: CountDownLatch,
    private val release: CountDownLatch,
    private val blockedPage: Int = 2,
) : PageLoader {
    private val inner = PageLoaderImpl(RepositoryImpl())
    override val problemPage: Int? = null

    override fun loadPage(number: Int): Page {
        if (number == blockedPage) {
            started.countDown()
            release.await()
        }
        return inner.loadPage(number)
    }

    override fun getHistory(): List<Int> = inner.getHistory()

    override fun fixPage() = Unit
}
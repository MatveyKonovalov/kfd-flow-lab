package lab.proof.flowlab

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import lab.fixed.flow.ImportProject
import lab.fixed.flow.PageLoaderImpl
import lab.fixed.flow.ReaderImpl
import lab.fixed.flow.RepositoryImpl
import lab.fixed.flow.SenderImpl
import lab.fixed.flow.Status
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.util.concurrent.CountDownLatch

class Check4Point {

    @Test
    fun `check read error on second page`(): Unit = runBlocking {
        val loader = PageLoaderImpl(RepositoryImpl(), 2)
        val sender = SenderImpl(ReaderImpl(loader))

        assertThrows<IllegalArgumentException> {
            sender.sendLines()
        }

        assertEquals(ImportProject(Status.ERROR, 12, 1, 2), sender.progress.value)
        assertEquals(listOf(1, 2), loader.getHistory())
    }

    @Test
    fun `user click stop`() = runBlocking {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val loader = BlockingPageLoader(started, release)
        val sender = SenderImpl(ReaderImpl(loader))

        val job = launch(Dispatchers.IO) { sender.sendLines() }
        started.await()
        job.cancel()
        release.countDown()
        job.join()

        assertTrue(job.isCancelled)
        assertEquals(ImportProject(Status.CANCELLED, 12, 1), sender.progress.value)
        assertEquals(listOf(1, 2), loader.getHistory())
    }
}
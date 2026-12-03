package lab.proof.flowlab

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import lab.fixed.flow.FileData
import lab.fixed.flow.ImportProject
import lab.fixed.flow.Page
import lab.fixed.flow.PageLoader
import lab.fixed.flow.PageLoaderImpl
import lab.fixed.flow.ReaderImpl
import lab.fixed.flow.Repository
import lab.fixed.flow.RepositoryImpl
import lab.fixed.flow.SenderImpl
import lab.fixed.flow.Status
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.util.concurrent.CountDownLatch

class Check6Point {
    @Test
    fun `check cold flow point 1`() = runBlocking {
        val loader = PageLoaderImpl(RepositoryImpl())
        val reader = ReaderImpl(loader)
        val sender = SenderImpl(reader)

        val lines = reader.readLines("kt", 3)
        assertEquals(ImportProject(Status.AT_WORK, 0, 0), sender.progress.value)
        assertEquals(emptyList<Int>(), loader.getHistory())

        lines.toList()
        assertEquals(listOf(1, 2), loader.getHistory())

        lines.toList()
        assertEquals(listOf(1, 2, 1, 2), loader.getHistory())
    }

    @Test
    fun `check kt limit 3 files`() = runBlocking {
        val loader = PageLoaderImpl(RepositoryImpl())
        val sender = SenderImpl(ReaderImpl(loader))

        sender.sendLines("kt", 3)
        assertEquals(ImportProject(Status.DONE, 24, 3), sender.progress.value)
        assertEquals(listOf(1, 2), loader.getHistory())
    }

    @Test
    fun `check java limit 3 files`() = runBlocking {
        val loader = PageLoaderImpl(RepositoryImpl())
        val sender = SenderImpl(ReaderImpl(loader))

        sender.sendLines("java", 3)
        assertEquals(ImportProject(Status.DONE, 0, 0), sender.progress.value)
        assertEquals(listOf(1, 2, 3), loader.getHistory())
    }

    @Test
    fun `check second observer`() = runBlocking {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val loader = BlockingPageLoader(started, release)
        val sender = SenderImpl(ReaderImpl(loader))

        val job = launch(Dispatchers.IO) { sender.sendLines("kt", 3) }
        started.await()

        assertEquals(ImportProject(Status.AT_WORK, 12, 1), sender.progress.first())

        release.countDown()
        job.join()
        assertEquals(ImportProject(Status.DONE, 24, 3), sender.progress.value)
        assertEquals(listOf(1, 2), loader.getHistory())
    }

    @Test
    fun `check when client throw exception on 2 page`() = runBlocking {
        val loader = PageLoaderImpl(RepositoryImpl(), 2)
        val sender = SenderImpl(ReaderImpl(loader))

        assertThrows<IllegalArgumentException> {
            sender.sendLines()
        }

        assertEquals(ImportProject(Status.ERROR, 12, 1, 2), sender.progress.value)
        assertEquals(listOf(1, 2), loader.getHistory())
        assertEquals(2, loader.problemPage)
    }

    @Test
    fun `check when client await second page`() = runBlocking {
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val loader = BlockingPageLoader(started, release)
        val sender = SenderImpl(ReaderImpl(loader))

        val job = launch(Dispatchers.IO) { sender.sendLines() }
        started.await()

        job.cancel()
        release.countDown()
        job.join()

        assertEquals(ImportProject(Status.CANCELLED, 12, 1), sender.progress.value)
        assertTrue(job.isCancelled)
        assertEquals(listOf(1, 2), loader.getHistory())
    }

    @Test
    fun `check after continue`() = runBlocking {
        val loader = PageLoaderImpl(RepositoryImpl(), 2)
        val reader = ReaderImpl(loader)
        val sender = SenderImpl(reader)

        assertThrows<IllegalArgumentException> {
            sender.sendLines()
        }

        reader.fixPage()
        sender.repeatWithLastCorrectPage()
        assertEquals(ImportProject(Status.DONE, 24, 3), sender.progress.value)
        assertEquals(listOf(1, 2, 2), loader.getHistory())
    }

    @Test
    fun `check after restart`() = runBlocking {
        val loader = PageLoaderImpl(RepositoryImpl(), 2)
        val reader = ReaderImpl(loader)
        val sender = SenderImpl(reader)

        assertThrows<IllegalArgumentException> {
            sender.sendLines()
        }

        reader.fixPage()
        sender.restart()
        sender.sendLines()
        assertEquals(ImportProject(Status.DONE, 24, 3), sender.progress.value)
        assertEquals(listOf(1, 2, 1, 2), loader.getHistory())
    }

    @Test
    fun `test where we have 2 kt files with limit 3`() = runBlocking {
        val repository = object : Repository {
            override fun getPages(): Map<Int, Page> =
                mapOf(
                    1 to Page(listOf(FileData("A.kt", 1), FileData("A.txt", 2)), 2),
                    2 to Page(listOf(FileData("B.kt", 2)), null)
                )
        }
        val loader = PageLoaderImpl(repository)
        val sender = SenderImpl(ReaderImpl(loader))

        sender.sendLines()

        assertEquals(ImportProject(Status.DONE, 3, 2), sender.progress.value)
        assertEquals(listOf(1, 2), loader.getHistory())
    }
}
package lab.proof.flowlab

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import lab.fixed.Indexer
import lab.fixed.Stats
import lab.fixed.flow.FileData
import lab.fixed.flow.ImportProject
import lab.fixed.flow.Page
import lab.fixed.flow.PageLoader
import lab.fixed.flow.PageLoaderImpl
import lab.fixed.flow.Reader
import lab.fixed.flow.ReaderImpl
import lab.fixed.flow.RepositoryImpl
import lab.fixed.flow.Sender
import lab.fixed.flow.SenderImpl
import lab.fixed.flow.Status
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class Check5Point {
    @Test
    fun `check read error on second page make continuation`(): Unit = runBlocking {

        val loader = PageLoaderImpl(RepositoryImpl(), 2)
        val reader = ReaderImpl(loader)

        val sender = SenderImpl(reader)

        assertThrows<IllegalArgumentException> {
            sender.sendLines()
        }

        assertEquals(Status.ERROR, sender.progress.value.status)
        assertEquals(12, sender.progress.value.recorderLines)
        assertEquals(1, sender.progress.value.files)


        reader.fixPage()
        sender.repeatWithLastCorrectPage()

        assertEquals(Status.DONE, sender.progress.value.status)
        assertEquals(3, sender.progress.value.files)
        assertEquals(24, sender.progress.value.recorderLines)
        assertEquals(listOf(1, 2, 2), loader.getHistory())
    }

    @Test
    fun `check full repeat`() = runBlocking {
        val loader = PageLoaderImpl(RepositoryImpl(), 2)
        val reader = ReaderImpl(loader)
        val sender = SenderImpl(reader)

        assertThrows<IllegalArgumentException> {
            sender.sendLines()
        }

        assertEquals(Status.ERROR, sender.progress.value.status)
        assertEquals(12, sender.progress.value.recorderLines)
        assertEquals(1, sender.progress.value.files)

        sender.restart()
        assertThrows<IllegalArgumentException> {
            sender.repeatWithLastCorrectPage()
        }

        assertEquals(listOf(1, 2, 1, 2), loader.getHistory())
        assertEquals(Status.ERROR, sender.progress.value.status)
        assertEquals(12, sender.progress.value.recorderLines)
        assertEquals(1, sender.progress.value.files)


    }

    @Test
    fun `restart after client recovered - full import from scratch`() = runBlocking {
        val loader = PageLoaderImpl(RepositoryImpl(),2 )
        val reader = ReaderImpl(loader)

        val sender = SenderImpl(reader)

        assertThrows<IllegalArgumentException> { sender.sendLines() }

        reader.fixPage()
        sender.restart()
        sender.repeatWithLastCorrectPage()

        assertEquals(Status.DONE, sender.progress.value.status)
        assertEquals(3, sender.progress.value.files)
        assertEquals(24, sender.progress.value.recorderLines)
        assertEquals(listOf(1, 2, 1, 2), loader.getHistory())
    }


}
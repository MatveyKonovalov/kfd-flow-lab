package lab.fixed.flow

suspend fun main() {
    val repository = RepositoryImpl()
    val pageLoader = PageLoaderImpl(repository)
    val reader = ReaderImpl(pageLoader)
    val sender = SenderImpl(reader)

    println(sender.progress.value)
    sender.sendLines()
    println(sender.progress.value)
}
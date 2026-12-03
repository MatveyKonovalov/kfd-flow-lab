package lab.fixed.flow

interface Repository {
    fun getPages(): Map<Int, Page>
}

class RepositoryImpl: Repository{
    private val data = mapOf(
        1 to Page(
            files = listOf(FileData("README.md", 30), FileData("src/Main.kt", 12)),
            nextNum = 2
        ),
        2 to Page(
            files = listOf(
                FileData("src/Parser.kt", 7),
                FileData("logo.svg", 40), FileData("src/Report.kt", 5)
            ),
            nextNum = 3
        ),
        3 to Page(
            files = listOf(FileData("src/Cache.kt", 9), FileData("notes.txt", 4)),
            nextNum = null
        )
    )
    override fun getPages(): Map<Int, Page> = data.toMap()
}
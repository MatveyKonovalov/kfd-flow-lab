package lab.fixed.flow

interface PageLoader {
    val problemPage: Int?

    fun loadPage(number: Int): Page
    fun getHistory(): List<Int>
    fun fixPage()
}

class PageLoaderImpl(private val repository: Repository, problemPage: Int? = null) : PageLoader {
    override var problemPage: Int? = problemPage
        private set

    private val requestedPages = mutableListOf<Int>()
    override fun loadPage(number: Int): Page {
        requestedPages.add(number)

        if (problemPage != null && problemPage == number) {
            throw IllegalArgumentException("Incorrect page")
        }
        return repository.getPages()[number]
            ?: throw IllegalArgumentException("Incorrect number of page")
    }

    override fun getHistory(): List<Int> = requestedPages.toList()
    override fun fixPage() {
        problemPage = null
    }
}
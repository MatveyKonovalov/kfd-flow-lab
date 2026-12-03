package lab.fixed.flow

data class FileData(val path: String, val amount: Int)

data class Page(val files: List<FileData>, val nextNum: Int?)

enum class Status {
    DONE, AT_WORK, ERROR, CANCELLED
}

data class ImportProject(
    val status: Status,
    val recorderLines: Long,
    val files: Int,
    val problemPage: Int? = null,
)
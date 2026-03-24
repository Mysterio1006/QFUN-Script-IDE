package qfun.script.ide.core.model

data class ProjectItem(
    val name: String,
    val absolutePath: String,
    val lastModified: Long,
    val size: Long,
    val id: String,
    val author: String,
    val version: String,
    val description: String,
    val hasUpdate: Boolean = false,
    val remoteVersion: String = "",
    val downloadUrl: String = ""
)

enum class SortOrder(val displayName: String) {
    NAME_ASC("名称 (A-Z)"),
    NAME_DESC("名称 (Z-A)"),
    DATE_NEWEST("修改时间 (最新)"),
    DATE_OLDEST("修改时间 (最早)");

    companion object {
        fun fromOrdinal(ordinal: Int): SortOrder = entries.getOrElse(ordinal) { NAME_ASC }
    }
}
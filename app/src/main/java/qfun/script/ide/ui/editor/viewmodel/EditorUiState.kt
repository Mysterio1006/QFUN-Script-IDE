package qfun.script.ide.ui.editor.viewmodel

import qfun.script.ide.core.repository.SearchResult

data class CodeEvaluationResult(
    val category: String,
    val sizeKb: Double,
    val score: Int,
    val comments: List<String>
)

data class EditorUiState(
    val isLoading: Boolean = false,
    val activeDialog: ActiveDialog? = null,
    val activePanel: ActivePanel? = null,
    val userMessage: String? = null,
    val projectSearchQuery: String = "",
    val projectSearchResults: List<SearchResult> = emptyList(),
    val isProjectSearching: Boolean = false,
    val evaluationResult: CodeEvaluationResult? = null
)

sealed interface ActiveDialog {
    data object CreateFile : ActiveDialog
    data object RecentProjects : ActiveDialog
}

sealed interface ActivePanel {
    data object SearchInFile : ActivePanel
    data object JumpLine : ActivePanel
}
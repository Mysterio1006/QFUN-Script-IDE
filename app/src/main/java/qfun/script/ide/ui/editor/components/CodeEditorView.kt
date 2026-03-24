package qfun.script.ide.ui.editor.components

import android.graphics.Paint
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import qfun.script.ide.core.manager.TextMateManager
import qfun.script.ide.core.utils.JavaFormatter
import qfun.script.ide.ui.editor.viewmodel.CodeEditorState
import qfun.script.ide.ui.editor.viewmodel.EditorConfig
import qfun.script.ide.ui.editor.viewmodel.EditorEvent
import qfun.script.ide.ui.editor.viewmodel.EditorViewModel
import io.github.rosemoe.sora.text.Content
import io.github.rosemoe.sora.text.ContentListener
import io.github.rosemoe.sora.widget.CodeEditor
import io.github.rosemoe.sora.widget.EditorSearcher
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme

@Composable
fun CodeEditorView(
    modifier: Modifier = Modifier,
    state: CodeEditorState,
    viewModel: EditorViewModel,
    isDark: Boolean
) {
    val context = LocalContext.current
    val currentBgColor = if (isDark) android.graphics.Color.parseColor("#141414") else android.graphics.Color.parseColor("#FAFAFA")
    
    var editorRef by remember { mutableStateOf<CodeEditor?>(null) }
    var lastAppliedConfig by remember { mutableStateOf<ConfigSnapshot?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.editorEvents.collect { event ->
            val editor = editorRef ?: return@collect
            if (viewModel.openFiles.getOrNull(viewModel.activeFileIndex)?.file?.absolutePath != state.file.absolutePath) return@collect

            when (event) {
                is EditorEvent.InsertText -> {
                    try {
                        editor.insertText(event.text, event.text.length)
                        editor.ensureSelectionVisible()
                        state.updateUndoRedoState(editor.canUndo(), editor.canRedo())
                    } catch (e: Exception) { e.printStackTrace() }
                }
                is EditorEvent.ReplaceWholeText -> { 
                    try {
                        editor.setText(event.text)
                        state.updateUndoRedoState(editor.canUndo(), editor.canRedo())
                    } catch (e: Exception) { e.printStackTrace() }
                }
                is EditorEvent.Undo -> {
                    if (editor.canUndo()) { editor.undo(); editor.ensureSelectionVisible() }
                    state.updateUndoRedoState(editor.canUndo(), editor.canRedo())
                }
                is EditorEvent.Redo -> {
                    if (editor.canRedo()) { editor.redo(); editor.ensureSelectionVisible() }
                    state.updateUndoRedoState(editor.canUndo(), editor.canRedo())
                }
                is EditorEvent.JumpToLine -> {
                    val line = (event.line - 1).coerceIn(0, editor.text.lineCount - 1)
                    editor.setSelection(line, 0)
                    editor.ensureSelectionVisible()
                }
                is EditorEvent.FormatCode -> {
                    try {
                        val formatted = JavaFormatter.format(editor.text.toString())
                        if (formatted != editor.text.toString()) {
                            state.initialContent = formatted
                            state.version++
                            state.onUserEdit()
                        }
                    } catch (e: Exception) { e.printStackTrace() }
                }
                is EditorEvent.SearchInFile -> {
                    try {
                        val options = EditorSearcher.SearchOptions(event.ignoreCase, false)
                        editor.searcher.search(event.query, options)
                        if (editor.searcher.hasQuery()) editor.ensureSelectionVisible()
                    } catch (e: Exception) { e.printStackTrace() }
                }
                EditorEvent.SearchNext -> { try { editor.searcher.gotoNext(); editor.ensureSelectionVisible() } catch (_: Exception) {} }
                EditorEvent.SearchPrev -> { try { editor.searcher.gotoPrevious(); editor.ensureSelectionVisible() } catch (_: Exception) {} }
                is EditorEvent.ReplaceCurrent -> { try { editor.searcher.replaceCurrentMatch(event.text) } catch (_: Exception) {} }
                is EditorEvent.ReplaceAll -> { try { editor.searcher.replaceAll(event.text) } catch (_: Exception) {} }
                EditorEvent.StopSearch -> { try { editor.searcher.stopSearch() } catch (_: Exception) {} }
            }
        }
    }

    AndroidView(
        modifier = modifier.fillMaxSize().background(Color(currentBgColor)),
        factory = { ctx ->
            TextMateManager.initialize(ctx)
            CodeEditor(ctx).apply {
                val dm = ctx.resources.displayMetrics
                val density = dm.density
                
                val baseScheme = EditorColorScheme()
                baseScheme.setColor(EditorColorScheme.WHOLE_BACKGROUND, currentBgColor)
                baseScheme.setColor(EditorColorScheme.LINE_NUMBER_BACKGROUND, currentBgColor)
                this.colorScheme = baseScheme
                this.setBackgroundColor(currentBgColor)

                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                
                // 减小行号左侧的空隙，将其推得更加紧凑（给3位数字留下位置，超出后自动加宽）
                lineNumberMarginLeft = 4f * density
                
                dividerWidth = 1f * density
                isBlockLineEnabled = true
                
                isHorizontalScrollBarEnabled = false 
                isVerticalScrollBarEnabled = true
                scrollBarSize = (4f * density).toInt()
                
                // 【核心修复】为了避免行号大小参差不齐/字重缩放乱掉，
                // 去除可能扭曲字符测量宽度的非标准渲染旗标与缩放反射，让编辑器按照原生长宽进行绘制。
                // textPaint.flags 这里仅保留平滑边缘，不作其他越界修改
                textPaint.flags = textPaint.flags or Paint.ANTI_ALIAS_FLAG

                setPadding(0, 0, 0, dm.heightPixels / 2)

                viewModel.visualManager.applyConfig(this, viewModel.editorConfig, isDark)
                lastAppliedConfig = ConfigSnapshot(viewModel.editorConfig, isDark)

                editorRef = this
            }
        },
        update = { editor ->
            editorRef = editor
            val currentSnapshot = ConfigSnapshot(viewModel.editorConfig, isDark)
            
            if (lastAppliedConfig != currentSnapshot) {
                viewModel.visualManager.applyConfig(editor, viewModel.editorConfig, isDark)
                lastAppliedConfig = currentSnapshot
            }

            val currentTag = "${state.file.absolutePath}_${state.version}"
            if (editor.tag != currentTag) {
                editor.tag = currentTag
                state.contentProvider = { editor.text.toString() }
                editor.setText(state.initialContent)
                val language = TextMateManager.createLanguage(state.languageScopeName)
                editor.setEditorLanguage(language)
                try { editor.searcher.stopSearch() } catch (_: Exception) {}

                state.updateUndoRedoState(editor.canUndo(), editor.canRedo())

                editor.text.addContentListener(object : ContentListener {
                    override fun beforeReplace(content: Content) {}
                    override fun afterInsert(content: Content, startLine: Int, startColumn: Int, endLine: Int, endColumn: Int, inserted: CharSequence) { 
                        state.onUserEdit() 
                        state.updateUndoRedoState(editor.canUndo(), editor.canRedo())
                    }
                    override fun afterDelete(content: Content, startLine: Int, startColumn: Int, endLine: Int, endColumn: Int, deleted: CharSequence) { 
                        state.onUserEdit() 
                        state.updateUndoRedoState(editor.canUndo(), editor.canRedo())
                    }
                })
            }
        },
        onRelease = { editor -> 
            state.initialContent = editor.text.toString()
            state.contentProvider = null
            editor.release() 
        }
    )
}

data class ConfigSnapshot(val config: EditorConfig, val isDark: Boolean)
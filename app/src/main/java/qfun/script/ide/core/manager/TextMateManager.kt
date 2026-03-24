package qfun.script.ide.core.manager

import android.content.Context
import android.os.Bundle
import io.github.rosemoe.sora.lang.Language
import io.github.rosemoe.sora.lang.analysis.AnalyzeManager
import io.github.rosemoe.sora.lang.analysis.StyleReceiver
import io.github.rosemoe.sora.lang.completion.CompletionPublisher
import io.github.rosemoe.sora.lang.format.Formatter
import io.github.rosemoe.sora.lang.smartEnter.NewlineHandler
import io.github.rosemoe.sora.langs.textmate.TextMateLanguage
import io.github.rosemoe.sora.langs.textmate.registry.FileProviderRegistry
import io.github.rosemoe.sora.langs.textmate.registry.GrammarRegistry
import io.github.rosemoe.sora.langs.textmate.registry.ThemeRegistry
import io.github.rosemoe.sora.langs.textmate.registry.model.ThemeModel
import io.github.rosemoe.sora.langs.textmate.registry.model.GrammarDefinition
import io.github.rosemoe.sora.langs.textmate.registry.provider.AssetsFileResolver
import io.github.rosemoe.sora.text.CharPosition
import io.github.rosemoe.sora.text.Content
import io.github.rosemoe.sora.text.ContentReference
import io.github.rosemoe.sora.text.TextRange // 【关键修复】：修正包名为 text
import io.github.rosemoe.sora.widget.SymbolPairMatch
import org.eclipse.tm4e.core.registry.IGrammarSource
import org.eclipse.tm4e.core.registry.IThemeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicBoolean

object TextMateManager {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val isInitialized = AtomicBoolean(false)
    private val isInitializing = AtomicBoolean(false)

    fun initialize(context: Context) {
        if (isInitialized.get() || isInitializing.getAndSet(true)) return
        val appContext = context.applicationContext
        
        scope.launch {
            try {
                val assetsFileResolver = AssetsFileResolver(appContext.assets)
                FileProviderRegistry.getInstance().addFileProvider(assetsFileResolver)
                
                val themeRegistry = ThemeRegistry.getInstance()
                loadTheme(themeRegistry, "quietlight")
                loadTheme(themeRegistry, "darcula")

                loadJavaGrammar()

                isInitialized.set(true)
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                isInitializing.set(false)
            }
        }
    }

    fun createLanguage(scopeName: String): Language {
        return try {
            TextMateLanguage.create(scopeName, true) 
        } catch (e: Exception) {
            e.printStackTrace()
            NoOpLanguage
        }
    }

    private fun loadTheme(registry: ThemeRegistry, name: String) {
        val path = "textmate/$name.json"
        try {
            FileProviderRegistry.getInstance().tryGetInputStream(path)?.use { stream ->
                registry.loadTheme(
                    ThemeModel(IThemeSource.fromInputStream(stream, path, null), name)
                )
            }
        } catch (e: Exception) { e.printStackTrace() }
    }

    private fun loadJavaGrammar() {
        val grammarDef = object : GrammarDefinition {
            override fun getName(): String = "Java"
            override fun getScopeName(): String = "source.java"
            override fun getLanguageConfiguration(): String = "textmate/java-lang-conf.json"
            override fun getGrammar(): IGrammarSource = object : IGrammarSource {
                override fun getFilePath(): String = "textmate/java.json"
                override fun getReader(): java.io.Reader {
                    val stream = FileProviderRegistry.getInstance().tryGetInputStream("textmate/java.json")
                        ?: throw java.io.FileNotFoundException("textmate/java.json not found")
                    return InputStreamReader(stream, StandardCharsets.UTF_8)
                }
            }
        }
        GrammarRegistry.getInstance().loadGrammar(grammarDef)
    }

    private object NoOpLanguage : Language {
        
        private val analyzeManager = object : AnalyzeManager {
            override fun setReceiver(receiver: StyleReceiver?) {}
            override fun reset(content: ContentReference, extraArguments: Bundle) {}
            override fun insert(start: CharPosition, end: CharPosition, insertedContent: CharSequence) {}
            override fun delete(start: CharPosition, end: CharPosition, deletedContent: CharSequence) {}
            override fun rerun() {}
            override fun destroy() {}
        }

        private val symbolPairs = SymbolPairMatch()

        override fun getAnalyzeManager(): AnalyzeManager = analyzeManager
        
        override fun getInterruptionLevel(): Int = Language.INTERRUPTION_LEVEL_NONE
        
        override fun requireAutoComplete(
            content: ContentReference,
            position: CharPosition,
            publisher: CompletionPublisher,
            extraArguments: Bundle
        ) {}

        override fun getIndentAdvance(content: ContentReference, line: Int, column: Int): Int = 0

        override fun useTab(): Boolean = false

        override fun getFormatter(): Formatter {
            return object : Formatter {
                override fun format(content: Content, range: TextRange) {
                    // No-op
                }

                override fun formatRegion(content: Content, range: TextRange, region: TextRange) {
                    // No-op
                }

                override fun setReceiver(receiver: Formatter.FormatResultReceiver?) {
                    // No-op
                }

                override fun isRunning(): Boolean = false

                override fun destroy() {}
            }
        }

        override fun getSymbolPairs(): SymbolPairMatch = symbolPairs

        override fun getNewlineHandlers(): Array<NewlineHandler> = emptyArray()

        override fun destroy() {}
    }
}
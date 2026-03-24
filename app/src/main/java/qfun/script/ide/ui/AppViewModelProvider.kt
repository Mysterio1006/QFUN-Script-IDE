package qfun.script.ide.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import qfun.script.ide.QfunScriptIdeApplication
import qfun.script.ide.ui.editor.viewmodel.EditorViewModel
import qfun.script.ide.ui.projects.ProjectViewModel
import qfun.script.ide.ui.settings.SettingsViewModel
import qfun.script.ide.ui.ThemeViewModel

object AppViewModelProvider {
    val Factory = viewModelFactory {
        
        initializer {
            val app = qfunScriptIdeApplication()
            ProjectViewModel(
                application = app, 
                projectRepository = app.container.projectRepository
            )
        }

        initializer {
            SettingsViewModel(qfunScriptIdeApplication().container.settingsRepository)
        }

        initializer {
            ThemeViewModel(qfunScriptIdeApplication().container.themeRepository)
        }

        initializer {
            val app = qfunScriptIdeApplication() // 获取 Application 实例
            val container = app.container
            EditorViewModel(
                application = app, // 修复：传入 Application
                fileRepository = container.fileRepository,
                settingsRepository = container.settingsRepository,
                projectRepository = container.projectRepository 
            )
        }
    }
}

fun CreationExtras.qfunScriptIdeApplication(): QfunScriptIdeApplication =
    (this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as QfunScriptIdeApplication)
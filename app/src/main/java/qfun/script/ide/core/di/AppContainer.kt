package qfun.script.ide.core.di

import android.content.Context
import qfun.script.ide.core.manager.PreferenceManager
import qfun.script.ide.core.repository.FileRepository
import qfun.script.ide.core.repository.ProjectRepository
import qfun.script.ide.core.repository.SettingsRepository
import qfun.script.ide.core.utils.LogConfigRepository
import qfun.script.ide.core.utils.ThemeDataStoreRepository

class AppContainer(private val context: Context) {

    val fileRepository: FileRepository by lazy { 
        FileRepository() 
    }

    val preferenceManager: PreferenceManager by lazy { 
        PreferenceManager(context) 
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(preferenceManager)
    }

    val projectRepository: ProjectRepository by lazy {
        ProjectRepository(context)
    }

    val themeRepository: ThemeDataStoreRepository by lazy { 
        ThemeDataStoreRepository(context) 
    }

    val logRepository: LogConfigRepository by lazy { 
        LogConfigRepository(context) 
    }
}
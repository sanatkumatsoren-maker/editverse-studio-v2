package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ProjectEntity
import com.example.data.StudioDatabase
import com.example.data.StudioJson
import com.example.data.StudioPreferences
import com.example.data.StudioPrefs
import com.example.data.StudioRepository
import com.example.data.StudioType
import com.example.data.TemplateItem
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class StudioViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = StudioRepository(StudioDatabase.getInstance(application).projectDao())
    private val preferences = StudioPreferences(application)

    val projects: StateFlow<List<ProjectEntity>> = repository.allProjects
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList(),
        )

    val prefs: StateFlow<StudioPrefs> = preferences.prefsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = StudioPrefs(),
        )

    init {
        viewModelScope.launch {
            repository.ensureSeedProjects()
        }
    }

    fun toggleLanguage() {
        viewModelScope.launch {
            val next = if (prefs.value.languageCode == "en") "hi" else "en"
            preferences.setLanguage(next)
        }
    }

    fun setLanguage(code: String) {
        viewModelScope.launch { preferences.setLanguage(code) }
    }

    fun setDarkMode(isDark: Boolean) {
        viewModelScope.launch { preferences.setDarkMode(isDark) }
    }

    fun setGridSnap(enabled: Boolean) {
        viewModelScope.launch { preferences.setGridSnap(enabled) }
    }

    fun setExportQuality(quality: String) {
        viewModelScope.launch { preferences.setExportQuality(quality) }
    }

    suspend fun getProject(id: Long): ProjectEntity? = repository.getProject(id)

    suspend fun createNewProject(type: StudioType): Long {
        val (title, meta, preview) = when (type) {
            StudioType.VIDEO -> Triple("Untitled Reel", "9:16 • 9.0s", "img_tpl_cinematic")
            StudioType.MOTION -> Triple("Untitled Motion", "1:1 • 4.0s Loop", "img_tpl_motion")
            StudioType.DESIGN -> Triple("Untitled Design", "4:5 • Print PNG", "img_tpl_poster")
            StudioType.AUDIO -> Triple("Untitled Mix", "112 BPM • 5-Band EQ", null)
        }
        return repository.createProject(
            title = title,
            type = type,
            metaLabel = meta,
            previewDrawable = preview,
            payloadJson = StudioJson.defaultPayloadFor(type),
        )
    }

    suspend fun createFromTemplate(template: TemplateItem): Long {
        val previewName = when (template.id) {
            "tpl_neon_reel" -> "img_tpl_cinematic"
            "tpl_kinetic_rings" -> "img_tpl_motion"
            "tpl_sunset_poster" -> "img_tpl_poster"
            "tpl_cyber_trailer", "tpl_thumbnail_bold" -> "img_studio_hero"
            else -> null
        }
        return repository.createProject(
            title = template.title,
            type = template.studioType,
            metaLabel = template.metaLabel,
            previewDrawable = previewName,
            payloadJson = template.payloadJson,
        )
    }

    fun saveProject(project: ProjectEntity) {
        viewModelScope.launch {
            repository.updateProject(project)
        }
    }

    fun renameProject(id: Long, newTitle: String) {
        viewModelScope.launch {
            repository.renameProject(id, newTitle)
        }
    }

    fun duplicateProject(id: Long) {
        viewModelScope.launch {
            repository.duplicateProject(id)
        }
    }

    fun deleteProject(id: Long) {
        viewModelScope.launch {
            repository.deleteProject(id)
        }
    }
}

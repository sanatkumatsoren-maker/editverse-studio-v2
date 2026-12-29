package com.example.data

import kotlinx.coroutines.flow.Flow

class StudioRepository(private val dao: ProjectDao) {
    val allProjects: Flow<List<ProjectEntity>> = dao.observeAll()

    suspend fun ensureSeedProjects() {
        if (dao.count() > 0) return
        val now = System.currentTimeMillis()
        dao.insert(
            ProjectEntity(
                title = "Tokyo Rain Reel",
                studioTypeId = StudioType.VIDEO.id,
                metaLabel = "9:16 • 9.0s",
                previewDrawable = "img_tpl_cinematic",
                payloadJson = StudioJson.encodeVideo(VideoProjectState()),
                updatedAtMs = now - 1000L * 60 * 15,
            ),
        )
        dao.insert(
            ProjectEntity(
                title = "Emerald Pulse Loop",
                studioTypeId = StudioType.MOTION.id,
                metaLabel = "1:1 • 4.0s Loop",
                previewDrawable = "img_tpl_motion",
                payloadJson = StudioJson.encodeMotion(MotionProjectState()),
                updatedAtMs = now - 1000L * 60 * 50,
            ),
        )
        dao.insert(
            ProjectEntity(
                title = "Summer Fest Poster",
                studioTypeId = StudioType.DESIGN.id,
                metaLabel = "4:5 • Print PNG",
                previewDrawable = "img_tpl_poster",
                payloadJson = StudioJson.encodeCanvas(CanvasProjectState()),
                updatedAtMs = now - 1000L * 60 * 120,
            ),
        )
        dao.insert(
            ProjectEntity(
                title = "Midnight Lo-Fi Mix",
                studioTypeId = StudioType.AUDIO.id,
                metaLabel = "112 BPM • 5-Band EQ",
                previewDrawable = null,
                payloadJson = StudioJson.encodeAudio(AudioProjectState()),
                updatedAtMs = now - 1000L * 60 * 240,
            ),
        )
    }

    suspend fun getProject(id: Long): ProjectEntity? = dao.getById(id)

    suspend fun createProject(
        title: String,
        type: StudioType,
        metaLabel: String,
        previewDrawable: String?,
        payloadJson: String,
    ): Long = dao.insert(
        ProjectEntity(
            title = title,
            studioTypeId = type.id,
            metaLabel = metaLabel,
            previewDrawable = previewDrawable,
            payloadJson = payloadJson,
            updatedAtMs = System.currentTimeMillis(),
        ),
    )

    suspend fun updateProject(project: ProjectEntity) {
        dao.update(project.copy(updatedAtMs = System.currentTimeMillis()))
    }

    suspend fun renameProject(id: Long, newTitle: String) {
        val current = dao.getById(id) ?: return
        dao.update(current.copy(title = newTitle.trim().ifEmpty { current.title }, updatedAtMs = System.currentTimeMillis()))
    }

    suspend fun duplicateProject(id: Long): Long? {
        val current = dao.getById(id) ?: return null
        return dao.insert(
            current.copy(
                id = 0,
                title = "${current.title} Copy",
                updatedAtMs = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun deleteProject(id: Long) = dao.deleteById(id)
}

package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "studio_projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val studioTypeId: String,
    val metaLabel: String,
    val previewDrawable: String? = null,
    val payloadJson: String,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

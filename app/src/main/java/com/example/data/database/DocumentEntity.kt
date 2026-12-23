package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val userId: Int,
    val fileName: String,
    val fileSize: Long,
    val textContent: String,
    val extension: String,
    val uploadDate: Long = System.currentTimeMillis(),
    val lastModified: Long = System.currentTimeMillis(),
    val isSyncedToCloud: Boolean = false,
    val syncedCloudType: String? = null,
    val formatJson: String = "",
    val sourceFilePath: String? = null
)

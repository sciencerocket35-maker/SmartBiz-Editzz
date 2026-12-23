package com.example.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SmartBizDao {
    // User Queries
    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun getUserByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    suspend fun getUserById(userId: Int): UserEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUser(user: UserEntity): Long

    // Document Queries
    @Query("SELECT * FROM documents WHERE userId = :userId ORDER BY lastModified DESC")
    fun getDocumentsForUser(userId: Int): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE id = :docId LIMIT 1")
    suspend fun getDocumentById(docId: Int): DocumentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(document: DocumentEntity): Long

    @Update
    suspend fun updateDocument(document: DocumentEntity)

    @Query("DELETE FROM documents WHERE id = :docId")
    suspend fun deleteDocumentById(docId: Int)

    // Reassign guest documents to a newly created user account without losing edits
    @Query("UPDATE documents SET userId = :toUserId WHERE userId = :fromUserId")
    suspend fun reassignDocuments(fromUserId: Int, toUserId: Int): Int

    // Delete all user documents when requested or account deleted
    @Query("DELETE FROM documents WHERE userId = :userId")
    suspend fun deleteDocumentsForUser(userId: Int)
}

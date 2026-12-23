package com.example.data.repository

import com.example.data.database.SmartBizDao
import com.example.data.database.UserEntity
import com.example.data.database.DocumentEntity
import kotlinx.coroutines.flow.Flow

class SmartBizRepository(private val dao: SmartBizDao) {

    suspend fun getUserByEmail(email: String): UserEntity? {
        return dao.getUserByEmail(email)
    }

    suspend fun registerUser(user: UserEntity): Long {
        return dao.insertUser(user)
    }

    suspend fun getUserById(userId: Int): UserEntity? {
        return dao.getUserById(userId)
    }

    fun getDocumentsForUser(userId: Int): Flow<List<DocumentEntity>> {
        return dao.getDocumentsForUser(userId)
    }

    suspend fun getDocumentById(docId: Int): DocumentEntity? {
        return dao.getDocumentById(docId)
    }

    suspend fun saveDocument(document: DocumentEntity): Long {
        return dao.insertDocument(document)
    }

    suspend fun updateDocument(document: DocumentEntity) {
        dao.updateDocument(document)
    }

    suspend fun deleteDocumentById(docId: Int) {
        dao.deleteDocumentById(docId)
    }

    suspend fun reassignDocuments(fromUserId: Int, toUserId: Int): Int {
        return dao.reassignDocuments(fromUserId, toUserId)
    }
}

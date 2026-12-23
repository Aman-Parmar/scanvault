package com.singhsec.scanvault.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: String = "OTHER",
    val folder: String = "Inbox",
    val tags: String = "",               // comma-separated
    val favorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val docDate: Long? = null,           // epoch day
    val expiryDate: Long? = null,        // epoch day
    val total: String? = null,
    val notes: String = "",
    val signaturePage: Int = -1,         // page index the signature stamps on export, -1 none
)

@Entity(
    tableName = "pages",
    foreignKeys = [ForeignKey(entity = DocumentEntity::class, parentColumns = ["id"], childColumns = ["docId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("docId")],
)
data class PageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val docId: Long,
    val position: Int,
    val fileName: String,                // relative to files/docs/<docId>/
    val ocrText: String = "",
    val rotation: Int = 0,               // 0/90/180/270 applied at render/export
    val filter: String = "COLOR",        // COLOR | BW | ENHANCE
    val redactions: String = "",         // RedactRect.serializeAll
)

@Dao
interface VaultDao {
    @Query("SELECT * FROM documents ORDER BY favorite DESC, createdAt DESC")
    fun documents(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents ORDER BY favorite DESC, createdAt DESC")
    suspend fun documentsOnce(): List<DocumentEntity>

    @Query("SELECT * FROM documents WHERE id = :id")
    suspend fun document(id: Long): DocumentEntity?

    @Query("SELECT * FROM pages WHERE docId = :docId ORDER BY position")
    fun pages(docId: Long): Flow<List<PageEntity>>

    @Query("SELECT * FROM pages WHERE docId = :docId ORDER BY position")
    suspend fun pagesOnce(docId: Long): List<PageEntity>

    @Query("SELECT * FROM pages ORDER BY docId, position")
    suspend fun allPagesOnce(): List<PageEntity>

    @Query("SELECT * FROM pages ORDER BY docId, position")
    fun allPages(): Flow<List<PageEntity>>

    @Query("SELECT COUNT(*) FROM documents")
    suspend fun documentCount(): Int

    @Query("SELECT DISTINCT folder FROM documents ORDER BY folder")
    fun folders(): Flow<List<String>>

    @Insert suspend fun insertDocument(doc: DocumentEntity): Long
    @Update suspend fun updateDocument(doc: DocumentEntity)
    @Delete suspend fun deleteDocument(doc: DocumentEntity)
    @Insert suspend fun insertPage(page: PageEntity): Long
    @Update suspend fun updatePage(page: PageEntity)
    @Delete suspend fun deletePage(page: PageEntity)
}

@Database(entities = [DocumentEntity::class, PageEntity::class], version = 1, exportSchema = false)
abstract class VaultDb : RoomDatabase() {
    abstract fun dao(): VaultDao
    companion object {
        @Volatile private var instance: VaultDb? = null
        fun get(context: Context): VaultDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, VaultDb::class.java, "foliovault.db")
                // No destructive fallback: a missing migration must never silently wipe the vault.
                .build().also { instance = it }
        }
    }
}

package com.example.cloud

import com.example.BuildConfig
import com.example.data.model.StudyNoteEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.TimeUnit

data class CloudLibraryDocumentRow(
    val id: String,
    val title: String,
    val description: String,
    val category: String,
    val university: String,
    val campus: String,
    val course: String,
    val yearLevel: Int,
    val courseCode: String,
    val storagePath: String,
    val fileSizeBytes: Long,
    val isActive: Boolean,
    val createdAtIso: String
)

data class CloudStudyNoteRow(
    val id: String,
    val title: String,
    val body: String,
    val checklistJson: String,
    val colorTag: String,
    val courseCode: String,
    val linkedDocId: String,
    val isPinned: Boolean,
    val isDeleted: Boolean,
    val updatedAtMillis: Long,
    val categoryType: String = StudyNoteEntity.CATEGORY_ACADEMIC,
    val notebookName: String = "",
    val tagsCsv: String = "",
    val isFavorite: Boolean = false,
    val templateType: String = StudyNoteEntity.TEMPLATE_BLANK,
    val linkedNoteIdsCsv: String = "",
    val lastAccessedAtMillis: Long = 0L
) {
    fun toEntity(): StudyNoteEntity = StudyNoteEntity(
        id = id,
        title = title,
        body = body,
        checklistJson = checklistJson.ifBlank { "[]" },
        colorTag = colorTag.ifBlank { StudyNoteEntity.COLOR_DEFAULT },
        courseCode = courseCode,
        linkedDocId = linkedDocId,
        isPinned = isPinned,
        isDeleted = isDeleted,
        pendingSync = false,
        updatedAtMillis = updatedAtMillis,
        categoryType = categoryType.ifBlank { StudyNoteEntity.CATEGORY_ACADEMIC },
        notebookName = notebookName,
        tagsCsv = tagsCsv,
        isFavorite = isFavorite,
        templateType = templateType.ifBlank { StudyNoteEntity.TEMPLATE_BLANK },
        linkedNoteIdsCsv = linkedNoteIdsCsv,
        lastAccessedAtMillis = lastAccessedAtMillis
    )
}

/**
 * Supabase REST & Storage client for Phase 2 features:
 * - Admin-curated Personal Library PDFs (`public.library_documents` + `library-pdfs` bucket)
 * - Per-user synced Study Notes (`public.study_notes` with strict RLS)
 *
 * Gracefully degrades when offline or before `supabase_v1_34_library_and_notes.sql` is applied.
 */
object WorkspaceCloudSync {

    private const val BUCKET_LIBRARY_PDFS = "library-pdfs"
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    private val PDF_MEDIA = "application/pdf".toMediaType()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    private val baseUrl: String
        get() = BuildConfig.SUPABASE_URL.trim().trimEnd('/')

    private val apiKey: String
        get() = BuildConfig.SUPABASE_ANON_KEY.trim()

    val isConfigured: Boolean
        get() = baseUrl.startsWith("https://") &&
            apiKey.isNotBlank() &&
            !apiKey.contains("YOUR_SUPABASE_ANON_KEY")

    private fun enc(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private fun encodeStoragePath(path: String): String =
        path.split("/").joinToString("/") { enc(it) }

    /**
     * Fetches active admin-uploaded PDF documents matching the student's university/course (plus ALL).
     * Returns `Result.failure` when offline or if the migration table is not yet created.
     */
    suspend fun fetchLibraryCatalog(
        accessToken: String? = null,
        includeInactive: Boolean = false
    ): Result<List<CloudLibraryDocumentRow>> = withContext(Dispatchers.IO) {
        if (!isConfigured) {
            return@withContext Result.failure(IllegalStateException("Cloud sync is not configured."))
        }
        try {
            val filter = if (includeInactive) "" else "&is_active=eq.true"
            val url = "$baseUrl/rest/v1/library_documents?select=id,title,description,category,university,campus,course,year_level,course_code,storage_path,file_size_bytes,is_active,created_at$filter&order=created_at.desc&limit=200"
            val builder = Request.Builder()
                .url(url)
                .header("apikey", apiKey)
                .get()
            if (!accessToken.isNullOrBlank()) {
                builder.header("Authorization", "Bearer $accessToken")
            } else {
                builder.header("Authorization", "Bearer $apiKey")
            }
            client.newCall(builder.build()).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Library catalog unavailable (${response.code}).")
                    )
                }
                val arr = JSONArray(bodyStr)
                val rows = buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id", "").trim()
                        val storagePath = obj.optString("storage_path", "").trim()
                        if (id.isEmpty() || storagePath.isEmpty()) continue
                        add(
                            CloudLibraryDocumentRow(
                                id = id,
                                title = obj.optString("title", "Untitled PDF").trim(),
                                description = obj.optString("description", "").trim(),
                                category = obj.optString("category", "NOTES").uppercase(),
                                university = obj.optString("university", "ALL").trim(),
                                campus = obj.optString("campus", "ALL").trim(),
                                course = obj.optString("course", "ALL").trim(),
                                yearLevel = obj.optInt("year_level", 0),
                                courseCode = obj.optString("course_code", "").trim(),
                                storagePath = storagePath,
                                fileSizeBytes = obj.optLong("file_size_bytes", 0L),
                                isActive = obj.optBoolean("is_active", true),
                                createdAtIso = obj.optString("created_at", "")
                            )
                        )
                    }
                }
                Result.success(rows)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Streams a PDF from the `library-pdfs` Supabase Storage bucket to [destFile].
     */
    suspend fun downloadLibraryPdf(
        storagePath: String,
        destFile: File,
        accessToken: String? = null
    ): Result<Long> = withContext(Dispatchers.IO) {
        if (!isConfigured) {
            return@withContext Result.failure(IllegalStateException("Cloud sync is not configured."))
        }
        val tempFile = File(destFile.parentFile, "${destFile.name}.tmp")
        try {
            val encodedPath = encodeStoragePath(storagePath)
            val url = "$baseUrl/storage/v1/object/public/$BUCKET_LIBRARY_PDFS/$encodedPath"
            val builder = Request.Builder()
                .url(url)
                .header("apikey", apiKey)
                .get()
            if (!accessToken.isNullOrBlank()) {
                builder.header("Authorization", "Bearer $accessToken")
            }
            client.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Download failed (${response.code}).")
                    )
                }
                val stream = response.body?.byteStream()
                    ?: return@withContext Result.failure(IllegalStateException("Empty PDF response."))
                var total = 0L
                stream.use { input ->
                    FileOutputStream(tempFile).use { out ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            total += read
                            out.write(buffer, 0, read)
                        }
                        out.flush()
                    }
                }
                if (destFile.exists()) destFile.delete()
                if (!tempFile.renameTo(destFile)) {
                    tempFile.copyTo(destFile, overwrite = true)
                    tempFile.delete()
                }
                Result.success(total)
            }
        } catch (e: Exception) {
            runCatching { tempFile.delete() }
            Result.failure(e)
        }
    }

    /**
     * Admin-only: uploads a validated PDF file to Supabase Storage and inserts its metadata row.
     */
    suspend fun adminUploadLibraryPdf(
        adminToken: String,
        localFile: File,
        title: String,
        description: String,
        category: String,
        university: String,
        campus: String,
        course: String,
        yearLevel: Int,
        courseCode: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured || adminToken.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Admin sign-in is required."))
        }
        if (!localFile.exists() || localFile.length() <= 0L) {
            return@withContext Result.failure(IllegalStateException("PDF file is missing or empty."))
        }
        val safeUni = university.ifBlank { "ALL" }.uppercase().replace(Regex("[^A-Z0-9_-]"), "_")
        val storagePath = "$safeUni/${UUID.randomUUID()}.pdf"
        try {
            // Step 1: upload binary PDF to Storage
            val uploadUrl = "$baseUrl/storage/v1/object/$BUCKET_LIBRARY_PDFS/${encodeStoragePath(storagePath)}"
            val uploadReq = Request.Builder()
                .url(uploadUrl)
                .header("apikey", apiKey)
                .header("Authorization", "Bearer $adminToken")
                .header("x-upsert", "true")
                .post(localFile.asRequestBody(PDF_MEDIA))
                .build()
            client.newCall(uploadReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val err = resp.body?.string().orEmpty()
                    return@withContext Result.failure(
                        IllegalStateException("Storage upload failed (${resp.code}): $err")
                    )
                }
            }

            // Step 2: insert catalog metadata row
            val payload = JSONObject().apply {
                put("title", title.trim())
                put("description", description.trim())
                put("category", category.uppercase())
                put("university", university.trim().ifBlank { "ALL" })
                put("campus", campus.trim().ifBlank { "ALL" })
                put("course", course.trim().ifBlank { "ALL" })
                put("year_level", yearLevel)
                put("course_code", courseCode.trim().uppercase())
                put("storage_path", storagePath)
                put("file_size_bytes", localFile.length())
                put("is_active", true)
            }
            val metaReq = Request.Builder()
                .url("$baseUrl/rest/v1/library_documents")
                .header("apikey", apiKey)
                .header("Authorization", "Bearer $adminToken")
                .header("Prefer", "return=minimal")
                .post(payload.toString().toRequestBody(JSON_MEDIA))
                .build()
            client.newCall(metaReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val err = resp.body?.string().orEmpty()
                    // Best-effort rollback of orphaned storage object
                    runCatching { deleteStorageObject(adminToken, storagePath) }
                    return@withContext Result.failure(
                        IllegalStateException("Metadata save failed (${resp.code}): $err")
                    )
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Admin-only: removes a library document row and its backing Storage object.
     */
    suspend fun adminDeleteLibraryDocument(
        adminToken: String,
        docId: String,
        storagePath: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured || adminToken.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Admin sign-in is required."))
        }
        try {
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/library_documents?id=eq.${enc(docId)}")
                .header("apikey", apiKey)
                .header("Authorization", "Bearer $adminToken")
                .delete()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Delete failed (${resp.code}).")
                    )
                }
            }
            if (storagePath.isNotBlank()) {
                runCatching { deleteStorageObject(adminToken, storagePath) }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun deleteStorageObject(adminToken: String, storagePath: String) {
        val req = Request.Builder()
            .url("$baseUrl/storage/v1/object/$BUCKET_LIBRARY_PDFS/${encodeStoragePath(storagePath)}")
            .header("apikey", apiKey)
            .header("Authorization", "Bearer $adminToken")
            .delete()
            .build()
        client.newCall(req).execute().close()
    }

    // --- Per-User Synced Academic Study Notes ---

    suspend fun fetchStudyNotes(accessToken: String): Result<List<CloudStudyNoteRow>> =
        withContext(Dispatchers.IO) {
            if (!isConfigured || accessToken.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Not signed in."))
            }
            try {
                val url = "$baseUrl/rest/v1/study_notes?select=*&order=updated_at_millis.desc&limit=500"
                val req = Request.Builder()
                    .url(url)
                    .header("apikey", apiKey)
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    val bodyStr = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("Notes sync unavailable (${resp.code}).")
                        )
                    }
                    val arr = JSONArray(bodyStr)
                    val rows = buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val id = obj.optString("id", "").trim()
                            if (id.isEmpty()) continue
                            add(
                                CloudStudyNoteRow(
                                    id = id,
                                    title = obj.optString("title", ""),
                                    body = obj.optString("body", ""),
                                    checklistJson = obj.optString("checklist_json", "[]"),
                                    colorTag = obj.optString("color_tag", StudyNoteEntity.COLOR_DEFAULT),
                                    courseCode = obj.optString("course_code", ""),
                                    linkedDocId = obj.optString("linked_doc_id", ""),
                                    isPinned = obj.optBoolean("is_pinned", false),
                                    isDeleted = obj.optBoolean("is_deleted", false),
                                    updatedAtMillis = obj.optLong("updated_at_millis", 0L),
                                    categoryType = obj.optString("category_type", StudyNoteEntity.CATEGORY_ACADEMIC),
                                    notebookName = obj.optString("notebook_name", ""),
                                    tagsCsv = obj.optString("tags_csv", ""),
                                    isFavorite = obj.optBoolean("is_favorite", false),
                                    templateType = obj.optString("template_type", StudyNoteEntity.TEMPLATE_BLANK),
                                    linkedNoteIdsCsv = obj.optString("linked_note_ids_csv", ""),
                                    lastAccessedAtMillis = obj.optLong("last_accessed_at_millis", 0L)
                                )
                            )
                        }
                    }
                    Result.success(rows)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun upsertStudyNote(
        accessToken: String,
        userId: String,
        note: StudyNoteEntity
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured || accessToken.isBlank() || userId.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Not signed in."))
        }
        try {
            val basePayload = JSONObject().apply {
                put("id", note.id)
                put("user_id", userId)
                put("title", note.title)
                put("body", note.body)
                put("checklist_json", note.checklistJson.ifBlank { "[]" })
                put("color_tag", note.colorTag.ifBlank { StudyNoteEntity.COLOR_DEFAULT })
                put("course_code", note.courseCode)
                put("linked_doc_id", note.linkedDocId)
                put("is_pinned", note.isPinned)
                put("is_deleted", note.isDeleted)
                put("updated_at_millis", note.updatedAtMillis)
            }
            val fullPayload = JSONObject(basePayload.toString()).apply {
                put("category_type", note.categoryType.ifBlank { StudyNoteEntity.CATEGORY_ACADEMIC })
                put("notebook_name", note.notebookName)
                put("tags_csv", note.tagsCsv)
                put("is_favorite", note.isFavorite)
                put("template_type", note.templateType.ifBlank { StudyNoteEntity.TEMPLATE_BLANK })
                put("linked_note_ids_csv", note.linkedNoteIdsCsv)
                put("last_accessed_at_millis", note.lastAccessedAtMillis)
            }

            fun buildReq(payload: JSONObject) = Request.Builder()
                .url("$baseUrl/rest/v1/study_notes?on_conflict=id")
                .header("apikey", apiKey)
                .header("Authorization", "Bearer $accessToken")
                .header("Prefer", "resolution=merge-duplicates,return=minimal")
                .post(payload.toString().toRequestBody(JSON_MEDIA))
                .build()

            client.newCall(buildReq(fullPayload)).execute().use { resp ->
                if (resp.isSuccessful) return@withContext Result.success(Unit)
                val errBody = resp.body?.string().orEmpty()
                // Graceful fallback if supabase_v1_39_notes_upgrade.sql hasn't been executed yet
                if (resp.code == 400 && (errBody.contains("column", true) || errBody.contains("schema cache", true))) {
                    client.newCall(buildReq(basePayload)).execute().use { retryResp ->
                        if (retryResp.isSuccessful) return@withContext Result.success(Unit)
                        return@withContext Result.failure(
                            IllegalStateException("Note upload failed (${retryResp.code}).")
                        )
                    }
                }
                return@withContext Result.failure(
                    IllegalStateException("Note upload failed (${resp.code}).")
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

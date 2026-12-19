package com.example.cloud

import com.example.BuildConfig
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
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.TimeUnit

data class CloudLibrarySubmissionRow(
    val id: String,
    val userId: String = "",
    val submitterName: String = "",
    val title: String,
    val description: String = "",
    val category: String = "NOTES",
    val university: String = "ALL",
    val course: String = "ALL",
    val yearLevel: Int = 0,
    val courseCode: String = "",
    val storagePath: String = "",
    val fileSizeBytes: Long = 0L,
    val status: String = STATUS_PENDING,
    val adminNote: String = "",
    val createdAtIso: String = "",
    val createdAtMillis: Long = 0L
) {
    companion object {
        const val STATUS_PENDING = "PENDING"
        const val STATUS_APPROVED = "APPROVED"
        const val STATUS_REJECTED = "REJECTED"
    }
}

/**
 * Supabase REST & Storage client for optional student PDF submissions awaiting Admin review.
 * Uses private bucket `library-submissions` (10 MB max PDF) and table `public.library_submissions`.
 */
object LibrarySubmissionsCloudSync {

    const val BUCKET_SUBMISSIONS = "library-submissions"
    const val MAX_SUBMISSION_BYTES = 10L * 1024L * 1024L // 10 MB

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

    private fun parseIsoMillis(iso: String): Long {
        if (iso.isBlank()) return 0L
        val cleaned = iso.replace(Regex("\\.\\d+"), "").replace("Z", "+0000")
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.parse(cleaned)?.time ?: 0L
        }.getOrDefault(0L)
    }

    private fun parseRow(obj: JSONObject): CloudLibrarySubmissionRow? {
        val id = obj.optString("id", "").trim()
        if (id.isEmpty()) return null
        val createdIso = obj.optString("created_at", "")
        return CloudLibrarySubmissionRow(
            id = id,
            userId = obj.optString("user_id", "").trim(),
            submitterName = obj.optString("submitter_name", "").trim(),
            title = obj.optString("title", "Untitled PDF").trim(),
            description = obj.optString("description", "").trim(),
            category = obj.optString("category", "NOTES").uppercase(),
            university = obj.optString("university", "ALL").trim(),
            course = obj.optString("course", "ALL").trim(),
            yearLevel = obj.optInt("year_level", 0),
            courseCode = obj.optString("course_code", "").trim(),
            storagePath = obj.optString("storage_path", "").trim(),
            fileSizeBytes = obj.optLong("file_size_bytes", 0L),
            status = obj.optString("status", CloudLibrarySubmissionRow.STATUS_PENDING).uppercase(),
            adminNote = obj.optString("admin_note", "").trim(),
            createdAtIso = createdIso,
            createdAtMillis = parseIsoMillis(createdIso)
        )
    }

    /**
     * Student: uploads a local PDF (max 10 MB) to private `library-submissions/<uid>/<uuid>.pdf`
     * and inserts a `PENDING` review row into `public.library_submissions`.
     */
    suspend fun submitLibraryPdf(
        accessToken: String,
        userId: String,
        submitterName: String,
        localFile: File,
        title: String,
        description: String,
        category: String,
        university: String,
        course: String,
        yearLevel: Int,
        courseCode: String,
        copyrightConfirmed: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured || accessToken.isBlank() || userId.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Please sign in to submit documents."))
        }
        if (!copyrightConfirmed) {
            return@withContext Result.failure(IllegalStateException("Please confirm you have permission to share this file."))
        }
        if (!localFile.exists() || localFile.length() <= 0L) {
            return@withContext Result.failure(IllegalStateException("PDF file is missing or empty."))
        }
        if (localFile.length() > MAX_SUBMISSION_BYTES) {
            return@withContext Result.failure(IllegalStateException("Submissions are limited to 10 MB PDFs."))
        }
        val safeUid = userId.trim()
        val storagePath = "$safeUid/${UUID.randomUUID()}.pdf"
        try {
            val uploadUrl = "$baseUrl/storage/v1/object/$BUCKET_SUBMISSIONS/${encodeStoragePath(storagePath)}"
            val uploadReq = Request.Builder()
                .url(uploadUrl)
                .header("apikey", apiKey)
                .header("Authorization", "Bearer $accessToken")
                .header("x-upsert", "true")
                .post(localFile.asRequestBody(PDF_MEDIA))
                .build()
            client.newCall(uploadReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val err = resp.body?.string().orEmpty()
                    val friendly = if (resp.code == 404 || err.contains("Bucket not found", true)) {
                        "Submission storage is not set up yet. Please ask admin to run supabase_v1_40_library_submissions.sql."
                    } else {
                        "Upload failed (${resp.code})."
                    }
                    return@withContext Result.failure(IllegalStateException(friendly))
                }
            }

            val payload = JSONObject().apply {
                put("user_id", safeUid)
                put("submitter_name", submitterName.trim().take(80))
                put("title", title.trim().take(160))
                put("description", description.trim().take(400))
                put("category", category.uppercase())
                put("university", university.trim().ifBlank { "ALL" })
                put("course", course.trim().ifBlank { "ALL" })
                put("year_level", yearLevel.coerceIn(0, 6))
                put("course_code", courseCode.trim().uppercase())
                put("storage_path", storagePath)
                put("file_size_bytes", localFile.length())
                put("status", CloudLibrarySubmissionRow.STATUS_PENDING)
                put("copyright_confirmed", true)
            }
            val metaReq = Request.Builder()
                .url("$baseUrl/rest/v1/library_submissions")
                .header("apikey", apiKey)
                .header("Authorization", "Bearer $accessToken")
                .header("Prefer", "return=minimal")
                .post(payload.toString().toRequestBody(JSON_MEDIA))
                .build()
            client.newCall(metaReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    runCatching { deleteStagingObject(accessToken, storagePath) }
                    val err = resp.body?.string().orEmpty()
                    val friendly = if (resp.code == 404 || err.contains("library_submissions", true)) {
                        "Submissions table is not set up yet. Please ask admin to run supabase_v1_40_library_submissions.sql."
                    } else {
                        "Could not save submission (${resp.code})."
                    }
                    return@withContext Result.failure(IllegalStateException(friendly))
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            runCatching { deleteStagingObject(accessToken, storagePath) }
            Result.failure(e)
        }
    }

    /**
     * Fetches the current signed-in student's submissions (newest first).
     */
    suspend fun fetchMySubmissions(accessToken: String, userId: String): Result<List<CloudLibrarySubmissionRow>> =
        withContext(Dispatchers.IO) {
            if (!isConfigured || accessToken.isBlank() || userId.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Not signed in."))
            }
            try {
                val url = "$baseUrl/rest/v1/library_submissions?select=*&user_id=eq.${enc(userId)}&order=created_at.desc&limit=100"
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
                            IllegalStateException("Submissions unavailable (${resp.code}).")
                        )
                    }
                    val arr = JSONArray(bodyStr)
                    val rows = buildList {
                        for (i in 0 until arr.length()) {
                            val row = arr.optJSONObject(i)?.let(::parseRow)
                            if (row != null) add(row)
                        }
                    }
                    Result.success(rows)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * Admin: fetches all student submissions (newest first).
     */
    suspend fun adminFetchSubmissions(adminToken: String): Result<List<CloudLibrarySubmissionRow>> =
        withContext(Dispatchers.IO) {
            if (!isConfigured || adminToken.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Admin sign-in is required."))
            }
            try {
                val url = "$baseUrl/rest/v1/library_submissions?select=*&order=created_at.desc&limit=200"
                val req = Request.Builder()
                    .url(url)
                    .header("apikey", apiKey)
                    .header("Authorization", "Bearer $adminToken")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    val bodyStr = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("Could not load submissions (${resp.code}).")
                        )
                    }
                    val arr = JSONArray(bodyStr)
                    val rows = buildList {
                        for (i in 0 until arr.length()) {
                            val row = arr.optJSONObject(i)?.let(::parseRow)
                            if (row != null) add(row)
                        }
                    }
                    Result.success(rows)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * Admin: downloads a PDF from the private `library-submissions` staging bucket to [destFile]
     * for previewing or promoting to the public `library-pdfs` bucket.
     */
    suspend fun adminDownloadSubmissionPdf(
        adminToken: String,
        storagePath: String,
        destFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!isConfigured || adminToken.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Admin sign-in is required."))
        }
        val tempFile = File(destFile.parentFile, "${destFile.name}.tmp")
        try {
            val url = "$baseUrl/storage/v1/object/authenticated/$BUCKET_SUBMISSIONS/${encodeStoragePath(storagePath)}"
            val req = Request.Builder()
                .url(url)
                .header("apikey", apiKey)
                .header("Authorization", "Bearer $adminToken")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Could not download submission PDF (${resp.code}).")
                    )
                }
                val stream = resp.body?.byteStream()
                    ?: return@withContext Result.failure(IllegalStateException("Empty PDF response."))
                stream.use { input ->
                    FileOutputStream(tempFile).use { out ->
                        input.copyTo(out)
                        out.flush()
                    }
                }
                if (destFile.exists()) destFile.delete()
                if (!tempFile.renameTo(destFile)) {
                    tempFile.copyTo(destFile, overwrite = true)
                    tempFile.delete()
                }
                Result.success(destFile)
            }
        } catch (e: Exception) {
            runCatching { tempFile.delete() }
            Result.failure(e)
        }
    }

    /**
     * Admin: promotes a pending submission into `library-pdfs` with final metadata,
     * deletes the staging copy to save Supabase Storage, and marks the row `APPROVED`.
     */
    suspend fun adminApproveSubmission(
        adminToken: String,
        tempCacheDir: File,
        submission: CloudLibrarySubmissionRow,
        finalTitle: String,
        finalDescription: String,
        finalCategory: String,
        finalUniversity: String,
        finalCourse: String,
        finalYearLevel: Int,
        finalCourseCode: String,
        adminNote: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val localTemp = File(tempCacheDir, "review_${UUID.randomUUID()}.pdf")
        try {
            adminDownloadSubmissionPdf(adminToken, submission.storagePath, localTemp)
                .getOrElse { return@withContext Result.failure(it) }

            WorkspaceCloudSync.adminUploadLibraryPdf(
                adminToken = adminToken,
                localFile = localTemp,
                title = finalTitle.ifBlank { submission.title },
                description = finalDescription,
                category = finalCategory,
                university = finalUniversity.ifBlank { "ALL" },
                campus = "ALL",
                course = finalCourse.ifBlank { "ALL" },
                yearLevel = finalYearLevel,
                courseCode = finalCourseCode
            ).getOrElse { return@withContext Result.failure(it) }

            val nowIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.format(java.util.Date())

            val patch = JSONObject().apply {
                put("status", CloudLibrarySubmissionRow.STATUS_APPROVED)
                put("title", finalTitle.trim().ifBlank { submission.title })
                put("category", finalCategory.uppercase())
                put("university", finalUniversity.ifBlank { "ALL" })
                put("course", finalCourse.ifBlank { "ALL" })
                put("year_level", finalYearLevel)
                put("course_code", finalCourseCode.trim().uppercase())
                put("admin_note", adminNote.trim().take(240))
                put("reviewed_at", nowIso)
            }
            patchSubmissionRow(adminToken, submission.id, patch)
                .getOrElse { return@withContext Result.failure(it) }

            // Delete staging file to keep Supabase Storage lean
            runCatching { deleteStagingObject(adminToken, submission.storagePath) }
            Result.success(Unit)
        } finally {
            runCatching { localTemp.delete() }
        }
    }

    /**
     * Admin: rejects a pending submission, immediately deletes the staging PDF to free storage,
     * and marks the row `REJECTED` with an optional note visible to the student.
     */
    suspend fun adminRejectSubmission(
        adminToken: String,
        submission: CloudLibrarySubmissionRow,
        adminNote: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured || adminToken.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Admin sign-in is required."))
        }
        val nowIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(java.util.Date())
        val patch = JSONObject().apply {
            put("status", CloudLibrarySubmissionRow.STATUS_REJECTED)
            put("admin_note", adminNote.trim().take(240))
            put("reviewed_at", nowIso)
        }
        patchSubmissionRow(adminToken, submission.id, patch)
            .getOrElse { return@withContext Result.failure(it) }
        if (submission.storagePath.isNotBlank()) {
            runCatching { deleteStagingObject(adminToken, submission.storagePath) }
        }
        Result.success(Unit)
    }

    private fun patchSubmissionRow(
        adminToken: String,
        submissionId: String,
        patch: JSONObject
    ): Result<Unit> {
        val req = Request.Builder()
            .url("$baseUrl/rest/v1/library_submissions?id=eq.${enc(submissionId)}")
            .header("apikey", apiKey)
            .header("Authorization", "Bearer $adminToken")
            .header("Prefer", "return=minimal")
            .patch(patch.toString().toRequestBody(JSON_MEDIA))
            .build()
        return client.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) Result.success(Unit)
            else Result.failure(IllegalStateException("Failed to update submission (${resp.code})."))
        }
    }

    private fun deleteStagingObject(token: String, storagePath: String) {
        if (storagePath.isBlank()) return
        val req = Request.Builder()
            .url("$baseUrl/storage/v1/object/$BUCKET_SUBMISSIONS/${encodeStoragePath(storagePath)}")
            .header("apikey", apiKey)
            .header("Authorization", "Bearer $token")
            .delete()
            .build()
        client.newCall(req).execute().close()
    }
}

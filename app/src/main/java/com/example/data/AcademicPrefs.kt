package com.example.data

import android.content.Context
import com.example.domain.*
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Local JSON persistence for the unified Academic Engine:
 * - Coursework records (dynamic components with obtained & max marks, strictly grade-free)
 * - Configurable university grading scale (TCU 5.0 / 4.0 / Custom)
 * - Historical Actual GPA semesters (with explicit nullable credits)
 * - Independent Intelligent Estimator plan, target, strategy & preferences
 *
 * Non-destructively migrates any legacy records saved in [GpaTrackerPrefs] on first read.
 */
object AcademicPrefs {
    private const val PREFS_NAME = "studysync_academic_engine_prefs"
    private const val KEY_COURSEWORK_JSON = "coursework_records_v2"
    private const val KEY_SCALE_JSON = "grading_scale_v2"
    private const val KEY_SEMESTERS_JSON = "academic_semesters_v2"
    private const val KEY_ESTIMATOR_SUBJECTS_JSON = "estimator_subjects_v2"
    private const val KEY_ESTIMATOR_TARGET = "estimator_target_gpa_v2"
    private const val KEY_ESTIMATOR_STRATEGY = "estimator_strategy_v2"
    private const val KEY_ESTIMATOR_INCLUDE_CGPA = "estimator_include_cgpa_v2"
    private const val KEY_ESTIMATOR_MIN_UE = "estimator_min_ue_v2"
    private const val KEY_MIGRATED_V1 = "migrated_from_v1"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun ensureMigrated(context: Context) {
        val p = prefs(context)
        if (p.getBoolean(KEY_MIGRATED_V1, false)) return

        val legacySemesters = runCatching { GpaTrackerPrefs.loadSemesters(context) }.getOrDefault(emptyList())
        val legacyEstCourses = runCatching { GpaTrackerPrefs.loadEstimatorCourses(context) }.getOrDefault(emptyList())

        val migratedSemesters = legacySemesters.map { sem ->
            AcademicSemester(
                id = sem.id,
                title = sem.title,
                courses = sem.courses.map { c ->
                    val cwComponents = c.assessments.map { a ->
                        val obt = a.resolvedScorePercent()
                        AssessmentComponent(
                            id = UUID.randomUUID().toString(),
                            label = a.label.ifBlank { "Assessment" },
                            maxMarks = 100.0,
                            weight = a.weightPercent.coerceAtLeast(0.0),
                            obtainedMarks = obt
                        )
                    }
                    val cwRec = if (cwComponents.isNotEmpty() || c.courseworkScore != null) {
                        CourseworkRecord(
                            id = "cw_${c.id}",
                            courseCode = c.courseCode,
                            courseName = c.courseName,
                            maxCwMarks = c.cwWeight.coerceIn(0.0, 100.0),
                            maxUeMarks = (100.0 - c.cwWeight.coerceIn(0.0, 100.0)).coerceIn(0.0, 100.0),
                            components = cwComponents
                        )
                    } else null
                    AcademicCourseRecord(
                        id = c.id,
                        courseCode = c.courseCode,
                        courseName = c.courseName,
                        credits = c.credits.takeIf { it > 0.0 },
                        coursework = cwRec,
                        legacyGradeLabel = if (c.grade.countsInGpa) c.grade.label else null
                    )
                }
            )
        }.ifEmpty { listOf(AcademicSemester(id = "sem_1", title = "Year 1 • Semester 1")) }

        val migratedCw = migratedSemesters
            .flatMap { it.courses }
            .mapNotNull { it.coursework }

        val migratedEst = legacyEstCourses.map { e ->
            EstimatorSubjectPlan(
                id = e.id,
                courseCode = e.courseCode,
                courseName = e.courseName,
                credits = e.credits.takeIf { it > 0.0 },
                difficulty = e.difficulty,
                maxCwMarks = e.cwWeight.coerceIn(0.0, 100.0),
                maxUeMarks = (100.0 - e.cwWeight.coerceIn(0.0, 100.0)).coerceIn(0.0, 100.0),
                components = e.assessments.map { a ->
                    AssessmentComponent(
                        id = UUID.randomUUID().toString(),
                        label = a.label.ifBlank { "Assessment" },
                        maxMarks = 100.0,
                        weight = a.weightPercent.coerceAtLeast(0.0),
                        obtainedMarks = a.resolvedScorePercent()
                    )
                }
            )
        }

        val editor = p.edit().putBoolean(KEY_MIGRATED_V1, true)
        if (!p.contains(KEY_SEMESTERS_JSON)) {
            editor.putString(KEY_SEMESTERS_JSON, serializeSemesters(migratedSemesters).toString())
        }
        if (!p.contains(KEY_COURSEWORK_JSON) && migratedCw.isNotEmpty()) {
            editor.putString(KEY_COURSEWORK_JSON, serializeCourseworkList(migratedCw).toString())
        }
        if (!p.contains(KEY_ESTIMATOR_SUBJECTS_JSON) && migratedEst.isNotEmpty()) {
            editor.putString(KEY_ESTIMATOR_SUBJECTS_JSON, serializeEstimatorList(migratedEst).toString())
        }
        if (!p.contains(KEY_ESTIMATOR_TARGET)) {
            editor.putFloat(KEY_ESTIMATOR_TARGET, GpaTrackerPrefs.loadEstimatorTargetGpa(context).toFloat())
        }
        if (!p.contains(KEY_ESTIMATOR_INCLUDE_CGPA)) {
            editor.putBoolean(KEY_ESTIMATOR_INCLUDE_CGPA, GpaTrackerPrefs.loadEstimatorIncludeCurrentCgpa(context))
        }
        if (!p.contains(KEY_ESTIMATOR_MIN_UE)) {
            editor.putBoolean(KEY_ESTIMATOR_MIN_UE, GpaTrackerPrefs.loadEstimatorMinUePass(context))
        }
        editor.apply()
    }

    // --- Grading Scale ---
    fun loadGradingScale(context: Context): GradingScaleConfig {
        val raw = prefs(context).getString(KEY_SCALE_JSON, null)?.takeIf { it.isNotBlank() }
            ?: return GradingScaleConfig.tcu5Default()
        return runCatching {
            val obj = JSONObject(raw)
            val bandsArr = obj.optJSONArray("bands") ?: JSONArray()
            val bands = buildList {
                for (i in 0 until bandsArr.length()) {
                    val b = bandsArr.optJSONObject(i) ?: continue
                    val gp = if (b.has("gradePoint") && !b.isNull("gradePoint")) b.optDouble("gradePoint") else null
                    add(
                        GradeBand(
                            id = b.optString("id").ifBlank { UUID.randomUUID().toString() },
                            label = b.optString("label", "—"),
                            minPercent = b.optDouble("minPercent", 0.0).takeIf { it.isFinite() } ?: 0.0,
                            maxPercent = b.optDouble("maxPercent", 100.0).takeIf { it.isFinite() } ?: 100.0,
                            gradePoint = gp?.takeIf { it.isFinite() },
                            countsInGpa = b.optBoolean("countsInGpa", true)
                        )
                    )
                }
            }
            val degArr = obj.optJSONArray("degreeClasses") ?: JSONArray()
            val degs = buildList {
                for (i in 0 until degArr.length()) {
                    val d = degArr.optJSONObject(i) ?: continue
                    add(
                        DegreeClassBand(
                            label = d.optString("label", ""),
                            minGpa = d.optDouble("minGpa", 0.0),
                            maxGpa = d.optDouble("maxGpa", 5.0)
                        )
                    )
                }
            }
            if (bands.isEmpty()) return GradingScaleConfig.tcu5Default()
            GradingScaleConfig(
                id = obj.optString("id").ifBlank { "custom_scale" },
                name = obj.optString("name", "Custom Scale"),
                preset = GradingScalePreset.fromStored(obj.optString("preset")),
                maxGradePoint = obj.optDouble("maxGradePoint", 5.0).takeIf { it.isFinite() && it > 0.0 } ?: 5.0,
                truncationMode = TruncationMode.fromStored(obj.optString("truncationMode")),
                bands = bands,
                degreeClasses = degs,
                enforceMinUePass = obj.optBoolean("enforceMinUePass", true),
                minUePassPercent = obj.optDouble("minUePassPercent", 40.0).takeIf { it.isFinite() && it >= 0.0 }?.coerceIn(0.0, 100.0) ?: 40.0
            )
        }.getOrDefault(GradingScaleConfig.tcu5Default())
    }

    fun saveGradingScale(context: Context, scale: GradingScaleConfig) {
        val bandsArr = JSONArray()
        for (b in scale.bands) {
            val bo = JSONObject()
                .put("id", b.id)
                .put("label", b.label)
                .put("minPercent", b.minPercent)
                .put("maxPercent", b.maxPercent)
                .put("countsInGpa", b.countsInGpa)
            if (b.gradePoint != null) bo.put("gradePoint", b.gradePoint)
            bandsArr.put(bo)
        }
        val degArr = JSONArray()
        for (d in scale.degreeClasses) {
            degArr.put(JSONObject().put("label", d.label).put("minGpa", d.minGpa).put("maxGpa", d.maxGpa))
        }
        val obj = JSONObject()
            .put("id", scale.id)
            .put("name", scale.name)
            .put("preset", scale.preset.name)
            .put("maxGradePoint", scale.maxGradePoint)
            .put("truncationMode", scale.truncationMode.name)
            .put("bands", bandsArr)
            .put("degreeClasses", degArr)
            .put("enforceMinUePass", scale.enforceMinUePass)
            .put("minUePassPercent", scale.minUePassPercent)
        prefs(context).edit().putString(KEY_SCALE_JSON, obj.toString()).apply()
    }

    // --- Coursework Records ---
    fun loadCourseworkRecords(context: Context): List<CourseworkRecord> {
        ensureMigrated(context)
        val raw = prefs(context).getString(KEY_COURSEWORK_JSON, null)?.takeIf { it.isNotBlank() }
            ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(parseCoursework(it)) }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveCourseworkRecords(context: Context, records: List<CourseworkRecord>) {
        prefs(context).edit().putString(KEY_COURSEWORK_JSON, serializeCourseworkList(records).toString()).apply()
    }

    // --- Actual GPA Semesters ---
    fun loadSemesters(context: Context): List<AcademicSemester> {
        ensureMigrated(context)
        val raw = prefs(context).getString(KEY_SEMESTERS_JSON, null)?.takeIf { it.isNotBlank() }
            ?: return listOf(AcademicSemester(id = "sem_1", title = "Year 1 • Semester 1"))
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val semObj = arr.optJSONObject(i) ?: continue
                    val coursesArr = semObj.optJSONArray("courses") ?: JSONArray()
                    val courses = buildList {
                        for (j in 0 until coursesArr.length()) {
                            val c = coursesArr.optJSONObject(j) ?: continue
                            val cr = if (c.has("credits") && !c.isNull("credits")) {
                                c.optDouble("credits").takeIf { it.isFinite() && it > 0.0 }
                            } else null
                            val directMark = if (c.has("directFinalMark") && !c.isNull("directFinalMark")) {
                                c.optDouble("directFinalMark").takeIf { it.isFinite() }
                            } else null
                            val cwObj = c.optJSONObject("coursework")?.let { parseCoursework(it) }
                            val legacyLabel = if (c.has("legacyGradeLabel") && !c.isNull("legacyGradeLabel")) {
                                c.optString("legacyGradeLabel").takeIf { it.isNotBlank() }
                            } else null
                            val manualCw = if (c.has("manualCwMarks") && !c.isNull("manualCwMarks")) {
                                c.optDouble("manualCwMarks").takeIf { it.isFinite() }
                            } else null
                            val uePct = if (c.has("ueScorePercent") && !c.isNull("ueScorePercent")) {
                                c.optDouble("ueScorePercent").takeIf { it.isFinite() }
                            } else null
                            add(
                                AcademicCourseRecord(
                                    id = c.optString("id").ifBlank { UUID.randomUUID().toString() },
                                    courseCode = c.optString("courseCode", ""),
                                    courseName = c.optString("courseName", ""),
                                    credits = cr,
                                    coursework = cwObj,
                                    directFinalMark = directMark,
                                    legacyGradeLabel = legacyLabel,
                                    maxCwMarks = c.optDouble("maxCwMarks", cwObj?.maxCwMarks ?: 40.0).takeIf { it.isFinite() } ?: 40.0,
                                    maxUeMarks = c.optDouble("maxUeMarks", cwObj?.maxUeMarks ?: 60.0).takeIf { it.isFinite() } ?: 60.0,
                                    manualCwMarks = manualCw,
                                    ueScorePercent = uePct
                                )
                            )
                        }
                    }
                    add(
                        AcademicSemester(
                            id = semObj.optString("id").ifBlank { UUID.randomUUID().toString() },
                            title = semObj.optString("title", "Semester ${i + 1}"),
                            courses = courses
                        )
                    )
                }
            }.ifEmpty { listOf(AcademicSemester(id = "sem_1", title = "Year 1 • Semester 1")) }
        }.getOrDefault(listOf(AcademicSemester(id = "sem_1", title = "Year 1 • Semester 1")))
    }

    fun saveSemesters(context: Context, semesters: List<AcademicSemester>) {
        prefs(context).edit().putString(KEY_SEMESTERS_JSON, serializeSemesters(semesters).toString()).apply()
    }

    // --- Estimator ---
    fun loadEstimatorSubjects(context: Context): List<EstimatorSubjectPlan> {
        ensureMigrated(context)
        val raw = prefs(context).getString(KEY_ESTIMATOR_SUBJECTS_JSON, null)?.takeIf { it.isNotBlank() }
            ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val cr = if (obj.has("credits") && !obj.isNull("credits")) {
                        obj.optDouble("credits").takeIf { it.isFinite() && it > 0.0 }
                    } else null
                    val ue = if (obj.has("ueObtainedMarks") && !obj.isNull("ueObtainedMarks")) {
                        obj.optDouble("ueObtainedMarks").takeIf { it.isFinite() }
                    } else null
                    val whatIf = if (obj.has("whatIfFinalPercent") && !obj.isNull("whatIfFinalPercent")) {
                        obj.optDouble("whatIfFinalPercent").takeIf { it.isFinite() }
                    } else null
                    add(
                        EstimatorSubjectPlan(
                            id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                            courseCode = obj.optString("courseCode", ""),
                            courseName = obj.optString("courseName", ""),
                            credits = cr,
                            difficulty = CourseDifficulty.fromStored(obj.optString("difficulty", "MEDIUM")),
                            maxCwMarks = obj.optDouble("maxCwMarks", 40.0).takeIf { it.isFinite() } ?: 40.0,
                            maxUeMarks = obj.optDouble("maxUeMarks", 60.0).takeIf { it.isFinite() } ?: 60.0,
                            components = parseComponents(obj.optJSONArray("components") ?: JSONArray()),
                            ueObtainedMarks = ue,
                            whatIfFinalPercent = whatIf
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveEstimatorSubjects(context: Context, list: List<EstimatorSubjectPlan>) {
        prefs(context).edit().putString(KEY_ESTIMATOR_SUBJECTS_JSON, serializeEstimatorList(list).toString()).apply()
    }

    fun loadEstimatorTargetGpa(context: Context): Double {
        ensureMigrated(context)
        return prefs(context).getFloat(KEY_ESTIMATOR_TARGET, 4.5f).toDouble().coerceIn(0.0, 5.0)
    }

    fun saveEstimatorTargetGpa(context: Context, target: Double) {
        prefs(context).edit().putFloat(KEY_ESTIMATOR_TARGET, target.coerceIn(0.0, 5.0).toFloat()).apply()
    }

    fun loadEstimatorStrategy(context: Context): PlanningStrategy =
        PlanningStrategy.fromStored(prefs(context).getString(KEY_ESTIMATOR_STRATEGY, PlanningStrategy.BALANCED.name))

    fun saveEstimatorStrategy(context: Context, strategy: PlanningStrategy) {
        prefs(context).edit().putString(KEY_ESTIMATOR_STRATEGY, strategy.name).apply()
    }

    fun loadEstimatorIncludeCgpa(context: Context): Boolean {
        ensureMigrated(context)
        return prefs(context).getBoolean(KEY_ESTIMATOR_INCLUDE_CGPA, false)
    }

    fun saveEstimatorIncludeCgpa(context: Context, include: Boolean) {
        prefs(context).edit().putBoolean(KEY_ESTIMATOR_INCLUDE_CGPA, include).apply()
    }

    fun loadEstimatorMinUe(context: Context): Boolean {
        ensureMigrated(context)
        return prefs(context).getBoolean(KEY_ESTIMATOR_MIN_UE, true)
    }

    fun saveEstimatorMinUe(context: Context, enforce: Boolean) {
        prefs(context).edit().putBoolean(KEY_ESTIMATOR_MIN_UE, enforce).apply()
    }

    // --- Serialization Helpers ---
    private fun parseComponents(arr: JSONArray): List<AssessmentComponent> = buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val obt = if (o.has("obtainedMarks") && !o.isNull("obtainedMarks")) {
                o.optDouble("obtainedMarks").takeIf { it.isFinite() }
            } else null
            add(
                AssessmentComponent(
                    id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                    label = o.optString("label", ""),
                    maxMarks = o.optDouble("maxMarks", 100.0).takeIf { it.isFinite() } ?: 100.0,
                    weight = o.optDouble("weight", 0.0).takeIf { it.isFinite() } ?: 0.0,
                    obtainedMarks = obt
                )
            )
        }
    }

    private fun serializeComponents(list: List<AssessmentComponent>): JSONArray {
        val arr = JSONArray()
        for (c in list) {
            val o = JSONObject()
                .put("id", c.id)
                .put("label", c.label)
                .put("maxMarks", c.maxMarks)
                .put("weight", c.weight)
            if (c.obtainedMarks != null) o.put("obtainedMarks", c.obtainedMarks)
            arr.put(o)
        }
        return arr
    }

    private fun parseCoursework(o: JSONObject): CourseworkRecord {
        val maxUe = o.optDouble("maxUeMarks", 60.0).takeIf { it.isFinite() } ?: 60.0
        val legacyUe = if (o.has("ueObtainedMarks") && !o.isNull("ueObtainedMarks")) {
            o.optDouble("ueObtainedMarks").takeIf { it.isFinite() }
        } else null
        val uePct = when {
            o.has("ueScorePercent") && !o.isNull("ueScorePercent") ->
                o.optDouble("ueScorePercent").takeIf { it.isFinite() }
            legacyUe != null && maxUe > 0.0 -> (legacyUe / maxUe) * 100.0
            else -> null
        }
        return CourseworkRecord(
            id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
            courseCode = o.optString("courseCode", ""),
            courseName = o.optString("courseName", ""),
            maxCwMarks = o.optDouble("maxCwMarks", 40.0).takeIf { it.isFinite() } ?: 40.0,
            maxUeMarks = maxUe,
            components = parseComponents(o.optJSONArray("components") ?: JSONArray()),
            ueObtainedMarks = legacyUe,
            ueScorePercent = uePct
        )
    }

    private fun serializeCoursework(cw: CourseworkRecord): JSONObject {
        val o = JSONObject()
            .put("id", cw.id)
            .put("courseCode", cw.courseCode)
            .put("courseName", cw.courseName)
            .put("maxCwMarks", cw.maxCwMarks)
            .put("maxUeMarks", cw.maxUeMarks)
            .put("components", serializeComponents(cw.components))
        val pct = cw.resolvedUePercent()
        if (pct != null) o.put("ueScorePercent", pct)
        return o
    }

    private fun serializeCourseworkList(list: List<CourseworkRecord>): JSONArray {
        val arr = JSONArray()
        list.forEach { arr.put(serializeCoursework(it)) }
        return arr
    }

    private fun serializeSemesters(semesters: List<AcademicSemester>): JSONArray {
        val arr = JSONArray()
        for (sem in semesters) {
            val cArr = JSONArray()
            for (c in sem.courses) {
                val co = JSONObject()
                    .put("id", c.id)
                    .put("courseCode", c.courseCode)
                    .put("courseName", c.courseName)
                    .put("maxCwMarks", c.maxCwMarks)
                    .put("maxUeMarks", c.maxUeMarks)
                if (c.credits != null) co.put("credits", c.credits)
                if (c.manualCwMarks != null) co.put("manualCwMarks", c.manualCwMarks)
                if (c.ueScorePercent != null) co.put("ueScorePercent", c.ueScorePercent)
                if (c.directFinalMark != null) co.put("directFinalMark", c.directFinalMark)
                if (c.coursework != null) co.put("coursework", serializeCoursework(c.coursework))
                if (c.legacyGradeLabel != null) co.put("legacyGradeLabel", c.legacyGradeLabel)
                cArr.put(co)
            }
            arr.put(JSONObject().put("id", sem.id).put("title", sem.title).put("courses", cArr))
        }
        return arr
    }

    private fun serializeEstimatorList(list: List<EstimatorSubjectPlan>): JSONArray {
        val arr = JSONArray()
        for (e in list) {
            val o = JSONObject()
                .put("id", e.id)
                .put("courseCode", e.courseCode)
                .put("courseName", e.courseName)
                .put("difficulty", e.difficulty.name)
                .put("maxCwMarks", e.maxCwMarks)
                .put("maxUeMarks", e.maxUeMarks)
                .put("components", serializeComponents(e.components))
            if (e.credits != null) o.put("credits", e.credits)
            if (e.ueObtainedMarks != null) o.put("ueObtainedMarks", e.ueObtainedMarks)
            if (e.whatIfFinalPercent != null) o.put("whatIfFinalPercent", e.whatIfFinalPercent)
            arr.put(o)
        }
        return arr
    }
}

package app.friz.guardian.ocr

data class numeric_candidate_t(
    val value: String,
    val agreement: Int,
    val approximate: Boolean
)

data class ocr_result_t(
    val recognized_text: List<String>,
    val candidates: List<numeric_candidate_t>,
    val passes: Int
)

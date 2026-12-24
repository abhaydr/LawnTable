package app.lawnchair.bugreport

object UploaderUtils {

    private val katbinService = KatbinService.create()
    const val IS_ALIVE_AVAILABLE = false

    suspend fun upload(report: BugReport): String {
        throw UnsupportedOperationException("Bug report uploads are disabled in LawnTable (strict offline).")
    }
}

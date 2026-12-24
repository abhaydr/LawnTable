package app.lawnchair.ui.preferences.about

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Offline stub for GitHubService (Retrofit/OkHttp removed in LawnTable).
 */
interface GitHubService {
    suspend fun getReleases(): List<GitHubRelease>

    suspend fun getRepositoryEvents(
        owner: String,
        repo: String,
    ): List<GitHubEvent>

    suspend fun getRepositoryCommits(
        owner: String,
        repo: String,
        sha: String? = null,
    ): List<GitHubCommit>

    suspend fun compareCommits(
        owner: String,
        repo: String,
        base: String,
        head: String,
    ): GitHubCompareResponse

    suspend fun downloadFile(fileUrl: String): Any?
}

/**
 * Represents a GitHub release.
 *
 * @property tagName The tag name of the release.
 * @property assets A list of assets associated with the release.
 */
@Serializable
data class GitHubRelease(
    @SerialName("tag_name")
    val tagName: String,
    @SerialName("target_commitish")
    val targetCommitish: String,
    val assets: List<GitHubAsset>,
) {
    /**
     * Represents an asset associated with a GitHub release.
     *
     * @property name The name of the asset.
     * @property browserDownloadUrl The URL to download the asset from a browser.
     * @property digest The SHA256 digest of the asset in format "sha256:hash".
     * @property size The size of the asset in bytes.
     */
    @Serializable
    data class GitHubAsset(
        val name: String,
        @SerialName("browser_download_url")
        val browserDownloadUrl: String,
        val digest: String? = null,
        val size: Long? = null,
    ) {
        /**
         * @return The SHA256 hash string, or null if digest is not available or not in expected format.
         */
        val sha256Hash: String?
            get() = digest?.removePrefix("sha256:")?.takeIf { it != digest }
    }
}

/**
 * Represents a GitHub event.
 *
 * @property type The type of the event (e.g., "PushEvent", "PullRequestEvent").
 * @property actor The actor who triggered the event.
 * @property createdAt The timestamp when the event was created.
 */
@Serializable
data class GitHubEvent(
    val type: String,
    val actor: Actor,
    @SerialName("created_at")
    val createdAt: String,
) {
    /**
     * Represents the actor (user) who triggered a GitHub event.
     *
     * @property login The username of the actor.
     */
    @Serializable
    data class Actor(
        val login: String,
    )
}

/**
 * Represents a GitHub commit.
 *
 * @property sha The SHA hash of the commit.
 * @property commit The commit details.
 * @property author The author of the commit.
 */
@Serializable
data class GitHubCommit(
    val sha: String,
    val commit: CommitDetails,
    val author: Author? = null,
) {
    @Serializable
    data class CommitDetails(
        val message: String,
        val author: CommitAuthor,
    )

    @Serializable
    data class CommitAuthor(
        val name: String,
        val date: String,
    )

    @Serializable
    data class Author(
        val login: String,
    )
}

/**
 * Represents a GitHub comparison response between two commits.
 *
 * @property commits List of commits between the base and head.
 * @property aheadBy Number of commits ahead.
 * @property behindBy Number of commits behind.
 */
@Serializable
data class GitHubCompareResponse(
    val commits: List<GitHubCommit>,
    @SerialName("ahead_by")
    val aheadBy: Int,
    @SerialName("behind_by")
    val behindBy: Int,
)

internal val gitHubApiService: GitHubService = object : GitHubService {
    override suspend fun getReleases(): List<GitHubRelease> = emptyList()
    override suspend fun getRepositoryEvents(owner: String, repo: String): List<GitHubEvent> = emptyList()
    override suspend fun getRepositoryCommits(owner: String, repo: String, sha: String?): List<GitHubCommit> = emptyList()
    override suspend fun compareCommits(owner: String, repo: String, base: String, head: String): GitHubCompareResponse =
        GitHubCompareResponse(commits = emptyList(), aheadBy = 0, behindBy = 0)
    override suspend fun downloadFile(fileUrl: String): Any? = null
}

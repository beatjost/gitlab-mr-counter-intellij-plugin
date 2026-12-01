package com.gitlab.mr.counter.model

import com.google.gson.annotations.SerializedName

data class GitlabUser(
    val id: Long,
    val username: String,
    val name: String? = null,
    val state: String? = null,
    @SerializedName("avatar_url")
    val avatarUrl: String? = null,
    @SerializedName("web_url")
    val webUrl: String? = null
)

data class GitlabAuthor(
    val id: Long,
    val username: String,
    val name: String? = null,
    @SerializedName("avatar_url")
    val avatarUrl: String? = null
)

data class GitlabReferences(
    val short: String? = null,
    val relative: String? = null,
    val full: String? = null
)

data class GitlabApprovedByItem(
    val id: Long = 0,
    val username: String? = null,
    val name: String? = null,
    val user: GitlabAuthor? = null
) {
    val userId: Long get() = if (id != 0L) id else (user?.id ?: 0L)
    val userUsername: String? get() = username ?: user?.username
}

data class GitlabApprovalResponse(
    val id: Long = 0,
    val iid: Long = 0,
    @SerializedName("project_id")
    val projectId: Long = 0,
    @SerializedName("user_has_approved")
    val userHasApproved: Boolean = false,
    val approved: Boolean = false,
    @SerializedName("approved_by")
    val approvedBy: List<GitlabApprovedByItem>? = null
)

data class GitlabMergeRequest(
    val id: Long,
    val iid: Long,
    @SerializedName("project_id")
    val projectId: Long,
    val title: String,
    val description: String? = null,
    val state: String,
    @SerializedName("web_url")
    val webUrl: String,
    @SerializedName("created_at")
    val createdAt: String? = null,
    @SerializedName("updated_at")
    val updatedAt: String? = null,
    val draft: Boolean = false,
    @SerializedName("work_in_progress")
    val workInProgress: Boolean = false,
    val author: GitlabAuthor? = null,
    val assignees: List<GitlabAuthor>? = null,
    val reviewers: List<GitlabAuthor>? = null,
    @SerializedName("approved_by")
    val approvedBy: List<GitlabApprovedByItem>? = null,
    @SerializedName("user_has_approved")
    val userHasApproved: Boolean = false,
    val references: GitlabReferences? = null,
    
    // Relation details populated during fetch
    var relationType: String? = null
) {
    val isDraft: Boolean
        get() = draft || workInProgress || title.startsWith("Draft:", ignoreCase = true) || title.startsWith("WIP:", ignoreCase = true)

    val cleanTitle: String
        get() = title.replace(Regex("^(Draft:|WIP:)\\s*", RegexOption.IGNORE_CASE), "")

    val isApproved: Boolean
        get() = userHasApproved || !approvedBy.isNullOrEmpty()

    fun isApprovedBy(currentUser: GitlabUser?): Boolean {
        if (userHasApproved) return true
        if (currentUser == null || approvedBy.isNullOrEmpty()) return false
        return approvedBy.any { item ->
            (item.userId != 0L && item.userId == currentUser.id) ||
            (!item.userUsername.isNullOrBlank() && item.userUsername.equals(currentUser.username, ignoreCase = true))
        }
    }

    val projectPath: String
        get() {
            if (!references?.full.isNullOrBlank()) {
                return references?.full!!.split("!")[0]
            }
            if (webUrl.isNotBlank()) {
                val parts = webUrl.split("/-/merge_requests/")
                if (parts.isNotEmpty()) {
                    return parts[0].replace(Regex("^https?://[^/]+/"), "")
                }
            }
            return "Project $projectId"
        }
}

data class GitlabFetchResult(
    val success: Boolean,
    val mergeRequests: List<GitlabMergeRequest> = emptyList(),
    val currentUser: GitlabUser? = null,
    val errorMessage: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

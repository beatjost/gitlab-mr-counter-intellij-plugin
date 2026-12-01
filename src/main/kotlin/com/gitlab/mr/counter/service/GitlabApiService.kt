package com.gitlab.mr.counter.service

import com.gitlab.mr.counter.model.GitlabApprovalResponse
import com.gitlab.mr.counter.model.GitlabAuthor
import com.gitlab.mr.counter.model.GitlabFetchResult
import com.gitlab.mr.counter.model.GitlabMergeRequest
import com.gitlab.mr.counter.model.GitlabUser
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.time.Instant
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

class GitlabApiService {

    private val gson = Gson()
    private val httpClient: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .build()

    fun normalizeUrl(url: String): String {
        val trimmed = url.trim().ifEmpty { "https://gitlab.com" }
        return trimmed.replace(Regex("/+$"), "")
    }

    fun testConnection(gitlabUrl: String, token: String): Result<GitlabUser> {
        return try {
            val user = fetchCurrentUser(gitlabUrl, token)
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun fetchCurrentUser(gitlabUrl: String, token: String): GitlabUser {
        val baseUrl = normalizeUrl(gitlabUrl)
        val request = HttpRequest.newBuilder()
            .uri(URI.create("$baseUrl/api/v4/user"))
            .header("PRIVATE-TOKEN", token.trim())
            .header("Accept", "application/json")
            .timeout(Duration.ofSeconds(10))
            .GET()
            .build()

        val response = httpClient.send(request, HttpResponse.BodyHandlers.ofString())
        if (response.statusCode() in 200..299) {
            return gson.fromJson(response.body(), GitlabUser::class.java)
        } else if (response.statusCode() == 401 || response.statusCode() == 403) {
            throw IllegalStateException("Ungültiger Token oder unzureichende Berechtigungen (HTTP ${response.statusCode()}).")
        } else {
            throw IllegalStateException("GitLab Fehler beim Benutzerabruf (HTTP ${response.statusCode()}): ${response.body()}")
        }
    }

    fun fetchAll(
        gitlabUrl: String,
        token: String,
        includeAssigned: Boolean,
        includeReviewer: Boolean,
        includeAuthored: Boolean,
        excludeApproved: Boolean = false,
        excludeDrafts: Boolean = false
    ): GitlabFetchResult {
        if (token.isBlank()) {
            return GitlabFetchResult(
                success = false,
                errorMessage = "Kein GitLab-Token hinterlegt. Bitte in den Einstellungen konfigurieren."
            )
        }

        try {
            val currentUser = fetchCurrentUser(gitlabUrl, token)
            val baseUrl = normalizeUrl(gitlabUrl)
            val mrMap = LinkedHashMap<Long, GitlabMergeRequest>()
            val mrRelations = mutableMapOf<Long, MutableSet<String>>()

            fun queryMrs(endpoint: String, relationLabel: String) {
                val request = HttpRequest.newBuilder()
                    .uri(URI.create("$baseUrl$endpoint"))
                    .header("PRIVATE-TOKEN", token.trim())
                    .header("Accept", "application/json")
                    .timeout(Duration.ofSeconds(15))
                    .GET()
                    .build()

                val response = httpClient.send(request, HttpResponse.BodyHandlers.ofString())
                if (response.statusCode() in 200..299) {
                    val listType = object : TypeToken<List<GitlabMergeRequest>>() {}.type
                    val list: List<GitlabMergeRequest> = gson.fromJson(response.body(), listType) ?: emptyList()
                    for (mr in list) {
                        mrMap.putIfAbsent(mr.id, mr)
                        mrRelations.computeIfAbsent(mr.id) { mutableSetOf() }.add(relationLabel)
                    }
                }
            }

            if (includeAssigned) {
                queryMrs("/api/v4/merge_requests?state=opened&scope=assigned_to_me&per_page=100", "Assigned")
            }

            if (includeReviewer) {
                queryMrs("/api/v4/merge_requests?state=opened&scope=all&reviewer_id=${currentUser.id}&per_page=100", "Reviewer")
            }

            if (includeAuthored) {
                queryMrs("/api/v4/merge_requests?state=opened&scope=all&author_id=${currentUser.id}&per_page=100", "Author")
            }

            // Fetch approval details for each MR to accurately identify approvals
            val mrList = mrMap.values.toList()
            val enrichedMrs: List<GitlabMergeRequest> = if (mrList.isEmpty()) {
                emptyList()
            } else {
                val futures = mrList.map { mr ->
                    CompletableFuture.supplyAsync {
                        try {
                            if (mr.projectId != 0L && mr.iid != 0L) {
                                val req = HttpRequest.newBuilder()
                                    .uri(URI.create("$baseUrl/api/v4/projects/${mr.projectId}/merge_requests/${mr.iid}/approvals"))
                                    .header("PRIVATE-TOKEN", token.trim())
                                    .header("Accept", "application/json")
                                    .timeout(Duration.ofSeconds(10))
                                    .GET()
                                    .build()
                                val resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString())
                                if (resp.statusCode() in 200..299) {
                                    val approval = gson.fromJson(resp.body(), GitlabApprovalResponse::class.java)
                                    mr.copy(
                                        approvedBy = approval?.approvedBy ?: mr.approvedBy,
                                        userHasApproved = approval?.userHasApproved ?: false
                                    )
                                } else {
                                    mr
                                }
                            } else {
                                mr
                            }
                        } catch (_: Exception) {
                            mr
                        }
                    }
                }
                try {
                    CompletableFuture.allOf(*futures.toTypedArray())
                        .thenApply { futures.map { it.join() } }
                        .get(15, TimeUnit.SECONDS)
                } catch (_: Exception) {
                    mrList
                }
            }

            var resultList = enrichedMrs.map { mr ->
                val relations = mrRelations[mr.id]?.toList() ?: listOf("Assigned")
                mr.copy(relationType = relations.joinToString(", "))
            }

            if (excludeApproved) {
                resultList = resultList.filterNot { mr ->
                    mr.isApprovedBy(currentUser)
                }
            }

            if (excludeDrafts) {
                resultList = resultList.filterNot { it.isDraft }
            }

            resultList = resultList.sortedByDescending { mr ->
                mr.updatedAt?.let {
                    try {
                        Instant.parse(it).toEpochMilli()
                    } catch (_: Exception) {
                        0L
                    }
                } ?: 0L
            }

            return GitlabFetchResult(
                success = true,
                mergeRequests = resultList,
                currentUser = currentUser
            )
        } catch (e: Exception) {
            return GitlabFetchResult(
                success = false,
                errorMessage = e.message ?: "Unbekannter Fehler bei der GitLab-Abfrage."
            )
        }
    }
}

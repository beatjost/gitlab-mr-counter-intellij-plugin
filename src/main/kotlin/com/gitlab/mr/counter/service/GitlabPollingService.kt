package com.gitlab.mr.counter.service

import com.gitlab.mr.counter.model.GitlabFetchResult
import com.gitlab.mr.counter.settings.GitlabSettingsState
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.Service
import com.intellij.util.concurrency.AppExecutorUtil
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

@Service(Service.Level.APP)
class GitlabPollingService : Disposable {

    private val apiService = GitlabApiService()
    private var scheduledFuture: ScheduledFuture<*>? = null
    private val listeners = CopyOnWriteArrayList<(GitlabFetchResult) -> Unit>()

    var lastResult: GitlabFetchResult? = null
        private set

    init {
        restartTimer()
    }

    fun addListener(listener: (GitlabFetchResult) -> Unit) {
        listeners.add(listener)
        lastResult?.let { listener(it) }
    }

    fun removeListener(listener: (GitlabFetchResult) -> Unit) {
        listeners.remove(listener)
    }

    fun restartTimer() {
        scheduledFuture?.cancel(false)

        val settings = GitlabSettingsState.instance
        val intervalMinutes = settings.pollIntervalMinutes.toLong().coerceAtLeast(1L)

        scheduledFuture = AppExecutorUtil.getAppScheduledExecutorService().scheduleWithFixedDelay(
            { refreshSync() },
            0L,
            intervalMinutes,
            TimeUnit.MINUTES
        )
    }

    fun refreshAsync(callback: ((GitlabFetchResult) -> Unit)? = null) {
        AppExecutorUtil.getAppExecutorService().execute {
            val result = refreshSync()
            callback?.let { cb ->
                ApplicationManager.getApplication().invokeLater {
                    cb(result)
                }
            }
        }
    }

    private fun refreshSync(): GitlabFetchResult {
        val settings = GitlabSettingsState.instance
        val token = settings.getGitlabToken()

        val result = apiService.fetchAll(
            gitlabUrl = settings.gitlabUrl,
            token = token,
            includeAssigned = settings.includeAssigned,
            includeReviewer = settings.includeReviewer,
            includeAuthored = settings.includeAuthored,
            excludeApproved = settings.excludeApproved,
            excludeDrafts = settings.excludeDrafts
        )

        lastResult = result

        ApplicationManager.getApplication().invokeLater {
            for (listener in listeners) {
                try {
                    listener(result)
                } catch (e: Exception) {
                    // Log or ignore listener exception
                }
            }
        }

        return result
    }

    override fun dispose() {
        scheduledFuture?.cancel(true)
        listeners.clear()
    }

    companion object {
        val instance: GitlabPollingService
            get() = ApplicationManager.getApplication().getService(GitlabPollingService::class.java)
    }
}

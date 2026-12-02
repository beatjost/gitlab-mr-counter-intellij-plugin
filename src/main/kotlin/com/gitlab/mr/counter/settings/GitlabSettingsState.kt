package com.gitlab.mr.counter.settings

import com.intellij.credentialStore.CredentialAttributes
import com.intellij.credentialStore.generateServiceName
import com.intellij.ide.passwordSafe.PasswordSafe
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage

@State(
    name = "com.gitlab.mr.counter.settings.GitlabSettingsState",
    storages = [Storage("GitlabMrCounterSettings.xml")]
)
class GitlabSettingsState : PersistentStateComponent<GitlabSettingsState.State> {

    class State {
        var gitlabUrl: String = "https://gitlab.com"
        var pollIntervalMinutes: Int = 2
        var includeAssigned: Boolean = true
        var includeReviewer: Boolean = true
        var includeAuthored: Boolean = false
        var excludeApproved: Boolean = false
        var excludeDrafts: Boolean = false
    }

    private var myState = State()

    override fun getState(): State = myState

    override fun loadState(state: State) {
        myState = state
    }

    var gitlabUrl: String
        get() = myState.gitlabUrl
        set(value) {
            myState.gitlabUrl = value
        }

    var pollIntervalMinutes: Int
        get() = myState.pollIntervalMinutes
        set(value) {
            myState.pollIntervalMinutes = value.coerceIn(1, 60)
        }

    var includeAssigned: Boolean
        get() = myState.includeAssigned
        set(value) {
            myState.includeAssigned = value
        }

    var includeReviewer: Boolean
        get() = myState.includeReviewer
        set(value) {
            myState.includeReviewer = value
        }

    var includeAuthored: Boolean
        get() = myState.includeAuthored
        set(value) {
            myState.includeAuthored = value
        }

    var excludeApproved: Boolean
        get() = myState.excludeApproved
        set(value) {
            myState.excludeApproved = value
        }

    var excludeDrafts: Boolean
        get() = myState.excludeDrafts
        set(value) {
            myState.excludeDrafts = value
        }

    fun getGitlabToken(): String {
        val attributes = createCredentialAttributes()
        return PasswordSafe.instance.getPassword(attributes) ?: ""
    }

    fun setGitlabToken(token: String) {
        val attributes = createCredentialAttributes()
        PasswordSafe.instance.setPassword(attributes, token.trim())
    }

    private fun createCredentialAttributes(): CredentialAttributes {
        return CredentialAttributes(generateServiceName("GitLab MR Counter", "GitLabToken"), null)
    }

    companion object {
        val instance: GitlabSettingsState
            get() = ApplicationManager.getApplication().getService(GitlabSettingsState::class.java)
    }
}

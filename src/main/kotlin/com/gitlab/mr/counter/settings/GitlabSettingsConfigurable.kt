package com.gitlab.mr.counter.settings

import com.gitlab.mr.counter.service.GitlabApiService
import com.gitlab.mr.counter.service.GitlabPollingService
import com.intellij.openapi.options.SearchableConfigurable
import com.intellij.openapi.ui.Messages
import com.intellij.ui.JBColor
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBPasswordField
import com.intellij.ui.components.JBTextField
import com.intellij.util.ui.FormBuilder
import com.intellij.util.ui.JBUI
import java.awt.BorderLayout
import java.awt.FlowLayout
import javax.swing.JButton
import javax.swing.JComponent
import javax.swing.JPanel
import javax.swing.JSpinner
import javax.swing.SpinnerNumberModel

class GitlabSettingsConfigurable : SearchableConfigurable {

    private val urlField = JBTextField("https://gitlab.com")
    private val tokenField = JBPasswordField()
    private val intervalSpinner = JSpinner(SpinnerNumberModel(2, 1, 60, 1))
    private val includeAssignedBox = JBCheckBox("Mir zugewiesene Merge Requests berücksichtigen (Assigned)", true)
    private val includeReviewerBox = JBCheckBox("Merge Requests berücksichtigen, bei denen ich Reviewer bin (Reviewer)", true)
    private val includeAuthoredBox = JBCheckBox("Selbst erstellte offene Merge Requests einschliessen (Author)", false)
    private val excludeApprovedBox = JBCheckBox("Bereits von mir genehmigte MRs ausblenden (Approved)", false)
    private val excludeDraftsBox = JBCheckBox("Drafts / WIP Merge Requests ausblenden", false)

    private val testConnectionButton = JButton("Verbindung testen")
    private val testStatusLabel = JBLabel("")

    private var mainPanel: JPanel? = null
    private val apiService = GitlabApiService()

    override fun getId(): String = "com.gitlab.mr.counter.settings.GitlabSettingsConfigurable"

    override fun getDisplayName(): String = "GitLab MR Counter"

    override fun createComponent(): JComponent {
        testConnectionButton.addActionListener {
            val url = urlField.text.trim()
            val token = String(tokenField.password).trim()
            if (token.isEmpty()) {
                testStatusLabel.text = "Bitte gib zuerst einen Token ein."
                testStatusLabel.foreground = JBColor.RED
                return@addActionListener
            }

            testStatusLabel.text = "Verbindung wird geprüft..."
            testStatusLabel.foreground = JBColor.GRAY

            testConnectionButton.isEnabled = false
            com.intellij.openapi.application.ApplicationManager.getApplication().executeOnPooledThread {
                val result = apiService.testConnection(url, token)
                com.intellij.openapi.application.ApplicationManager.getApplication().invokeLater {
                    testConnectionButton.isEnabled = true
                    result.onSuccess { user ->
                        testStatusLabel.text = "Erfolgreich verbunden als @${user.username} (${user.name ?: ""})"
                        testStatusLabel.foreground = JBColor(0x28a745, 0x57a64a)
                    }.onFailure { ex ->
                        testStatusLabel.text = "Verbindungsfehler: ${ex.message}"
                        testStatusLabel.foreground = JBColor.RED
                    }
                }
            }
        }

        val testPanel = JPanel(FlowLayout(FlowLayout.LEFT, 5, 0)).apply {
            border = JBUI.Borders.empty(5, 0)
            add(testConnectionButton)
            add(testStatusLabel)
        }

        val hintLabel = JBLabel("<html><small style='color:gray;'>Erstelle einen Personal Access Token in GitLab (Preferences &rarr; Access Tokens) mit Scope <code>read_api</code> oder <code>api</code>.</small></html>")

        mainPanel = FormBuilder.createFormBuilder()
            .addLabeledComponent(JBLabel("GitLab Instanz URL:"), urlField, 1, false)
            .addLabeledComponent(JBLabel("Personal Access Token:"), tokenField, 1, false)
            .addComponentToRightColumn(hintLabel, 1)
            .addComponentToRightColumn(testPanel, 1)
            .addSeparator(10)
            .addLabeledComponent(JBLabel("Abfrage-Intervall (Minuten):"), intervalSpinner, 1, false)
            .addSeparator(10)
            .addComponent(includeAssignedBox, 1)
            .addComponent(includeReviewerBox, 1)
            .addComponent(includeAuthoredBox, 1)
            .addSeparator(10)
            .addComponent(excludeApprovedBox, 1)
            .addComponent(excludeDraftsBox, 1)
            .addComponentFillVertically(JPanel(), 0)
            .panel

        return mainPanel!!
    }

    override fun isModified(): Boolean {
        val settings = GitlabSettingsState.instance
        val currentToken = settings.getGitlabToken()
        val enteredToken = String(tokenField.password)

        return urlField.text != settings.gitlabUrl ||
                enteredToken != currentToken ||
                (intervalSpinner.value as Int) != settings.pollIntervalMinutes ||
                includeAssignedBox.isSelected != settings.includeAssigned ||
                includeReviewerBox.isSelected != settings.includeReviewer ||
                includeAuthoredBox.isSelected != settings.includeAuthored ||
                excludeApprovedBox.isSelected != settings.excludeApproved ||
                excludeDraftsBox.isSelected != settings.excludeDrafts
    }

    override fun apply() {
        val settings = GitlabSettingsState.instance
        val oldInterval = settings.pollIntervalMinutes

        settings.gitlabUrl = urlField.text.trim()
        settings.setGitlabToken(String(tokenField.password).trim())
        settings.pollIntervalMinutes = intervalSpinner.value as Int
        settings.includeAssigned = includeAssignedBox.isSelected
        settings.includeReviewer = includeReviewerBox.isSelected
        settings.includeAuthored = includeAuthoredBox.isSelected
        settings.excludeApproved = excludeApprovedBox.isSelected
        settings.excludeDrafts = excludeDraftsBox.isSelected

        if (oldInterval != settings.pollIntervalMinutes) {
            GitlabPollingService.instance.restartTimer()
        } else {
            GitlabPollingService.instance.refreshAsync()
        }
    }

    override fun reset() {
        val settings = GitlabSettingsState.instance
        urlField.text = settings.gitlabUrl
        tokenField.text = settings.getGitlabToken()
        intervalSpinner.value = settings.pollIntervalMinutes
        includeAssignedBox.isSelected = settings.includeAssigned
        includeReviewerBox.isSelected = settings.includeReviewer
        includeAuthoredBox.isSelected = settings.includeAuthored
        excludeApprovedBox.isSelected = settings.excludeApproved
        excludeDraftsBox.isSelected = settings.excludeDrafts
        testStatusLabel.text = ""
    }

    override fun disposeUIResources() {
        mainPanel = null
    }
}

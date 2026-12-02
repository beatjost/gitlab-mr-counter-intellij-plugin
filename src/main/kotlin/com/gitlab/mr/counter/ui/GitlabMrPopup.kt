package com.gitlab.mr.counter.ui

import com.gitlab.mr.counter.GitlabBundle
import com.gitlab.mr.counter.model.GitlabFetchResult
import com.gitlab.mr.counter.model.GitlabMergeRequest
import com.gitlab.mr.counter.service.GitlabPollingService
import com.gitlab.mr.counter.settings.GitlabSettingsConfigurable
import com.intellij.ide.BrowserUtil
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.popup.JBPopup
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.ui.ClickListener
import com.intellij.ui.JBColor
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBList
import com.intellij.ui.components.JBScrollPane
import com.intellij.util.ui.JBUI
import java.awt.*
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.time.Duration
import java.time.Instant
import javax.swing.*

object GitlabMrPopup {

    fun show(project: Project?, relativeTo: Component) {
        val result = GitlabPollingService.instance.lastResult

        val contentPanel = JPanel(BorderLayout()).apply {
            preferredSize = Dimension(420, 360)
            background = JBUI.CurrentTheme.Popup.BACKGROUND
        }

        // Header Panel
        val headerPanel = JPanel(BorderLayout()).apply {
            border = JBUI.Borders.compound(
                JBUI.Borders.customLine(JBColor.border(), 0, 0, 1, 0),
                JBUI.Borders.empty(8, 12)
            )
            isOpaque = false
        }

        val userText = if (result?.currentUser != null) {
            val u = result.currentUser
            if (!u.name.isNullOrBlank()) "${u.name} (@${u.username})" else "@${u.username}"
        } else {
            GitlabBundle.message("popup.title")
        }

        val titleLabel = JBLabel(userText).apply {
            font = font.deriveFont(Font.BOLD, 12f)
        }

        val headerActions = JPanel(FlowLayout(FlowLayout.RIGHT, 6, 0)).apply {
            isOpaque = false
        }

        val refreshLink = JBLabel("<html><a href=''>${GitlabBundle.message("popup.action.refresh")}</a></html>").apply {
            cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        }

        val settingsLink = JBLabel("<html><a href=''>${GitlabBundle.message("popup.action.settings")}</a></html>").apply {
            cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        }

        headerActions.add(refreshLink)
        headerActions.add(JBLabel("|").apply { foreground = JBColor.GRAY })
        headerActions.add(settingsLink)

        headerPanel.add(titleLabel, BorderLayout.WEST)
        headerPanel.add(headerActions, BorderLayout.EAST)
        contentPanel.add(headerPanel, BorderLayout.NORTH)

        var popupInstance: JBPopup? = null

        object : ClickListener() {
            override fun onClick(event: MouseEvent, clickCount: Int): Boolean {
                popupInstance?.cancel()
                ShowSettingsUtil.getInstance().showSettingsDialog(project, GitlabSettingsConfigurable::class.java)
                return true
            }
        }.installOn(settingsLink)

        object : ClickListener() {
            override fun onClick(event: MouseEvent, clickCount: Int): Boolean {
                refreshLink.text = "<html><i>${GitlabBundle.message("popup.loading")}</i></html>"
                GitlabPollingService.instance.refreshAsync {
                    popupInstance?.cancel()
                    show(project, relativeTo)
                }
                return true
            }
        }.installOn(refreshLink)

        // Body Panel
        if (result == null || !result.success) {
            val errorPanel = JPanel(GridBagLayout()).apply {
                isOpaque = false
                border = JBUI.Borders.empty(20)
            }
            val msg = result?.errorMessage ?: GitlabBundle.message("popup.no.data")
            val errLabel = JBLabel("<html><center style='color:#dc3545;'>$msg</center></html>", SwingConstants.CENTER)
            errorPanel.add(errLabel)
            contentPanel.add(errorPanel, BorderLayout.CENTER)
        } else if (result.mergeRequests.isEmpty()) {
            val emptyPanel = JPanel(GridBagLayout()).apply {
                isOpaque = false
                border = JBUI.Borders.empty(20)
            }
            val emptyLabel = JBLabel(GitlabBundle.message("popup.empty.state"), SwingConstants.CENTER)
            emptyPanel.add(emptyLabel)
            contentPanel.add(emptyPanel, BorderLayout.CENTER)
        } else {
            val listModel = DefaultListModel<GitlabMergeRequest>()
            result.mergeRequests.forEach { listModel.addElement(it) }

            val mrList = JBList(listModel).apply {
                cellRenderer = MergeRequestListCellRenderer(result?.currentUser)
                selectionMode = ListSelectionModel.SINGLE_SELECTION
                background = JBUI.CurrentTheme.Popup.BACKGROUND
            }

            mrList.addMouseListener(object : MouseAdapter() {
                override fun mouseClicked(e: MouseEvent) {
                    val index = mrList.locationToIndex(e.point)
                    if (index >= 0) {
                        val item = mrList.model.getElementAt(index)
                        BrowserUtil.browse(item.webUrl)
                        popupInstance?.cancel()
                    }
                }
            })

            val scrollPane = JBScrollPane(mrList).apply {
                border = JBUI.Borders.empty()
            }
            contentPanel.add(scrollPane, BorderLayout.CENTER)
        }

        // Footer
        val footerPanel = JPanel(BorderLayout()).apply {
            border = JBUI.Borders.compound(
                JBUI.Borders.customLine(JBColor.border(), 1, 0, 0, 0),
                JBUI.Borders.empty(6, 12)
            )
            isOpaque = false
        }
        val countText = when (val c = result?.mergeRequests?.size ?: 0) {
            0 -> GitlabBundle.message("popup.footer.count.zero")
            1 -> GitlabBundle.message("popup.footer.count.one")
            else -> GitlabBundle.message("popup.footer.count.multiple", c)
        }
        val countLabel = JBLabel(countText).apply {
            foreground = JBColor.GRAY
            font = font.deriveFont(11f)
        }
        footerPanel.add(countLabel, BorderLayout.WEST)
        contentPanel.add(footerPanel, BorderLayout.SOUTH)

        popupInstance = JBPopupFactory.getInstance()
            .createComponentPopupBuilder(contentPanel, null)
            .setTitle(GitlabBundle.message("popup.title"))
            .setMovable(true)
            .setResizable(true)
            .setRequestFocus(true)
            .createPopup()

        popupInstance.showUnderneathOf(relativeTo)
    }

    private class MergeRequestListCellRenderer(
        private val currentUser: com.gitlab.mr.counter.model.GitlabUser?
    ) : ListCellRenderer<GitlabMergeRequest> {
        override fun getListCellRendererComponent(
            list: JList<out GitlabMergeRequest>?,
            value: GitlabMergeRequest?,
            index: Int,
            isSelected: Boolean,
            cellHasFocus: Boolean
        ): Component {
            val panel = JPanel(BorderLayout(6, 4)).apply {
                border = JBUI.Borders.compound(
                    JBUI.Borders.customLine(JBColor(0xE0E0E0, 0x3C3F41), 0, 0, 1, 0),
                    JBUI.Borders.empty(8, 12)
                )
                background = if (isSelected) JBUI.CurrentTheme.List.BACKGROUND else JBUI.CurrentTheme.Popup.BACKGROUND
                cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
            }

            if (value == null) return panel

            val isApprovedByMe = value.isApprovedBy(currentUser)

            // Top row: Project and Relation badge
            val topRow = JPanel(BorderLayout()).apply { isOpaque = false }
            val projectLabel = JBLabel("${value.projectPath} !${value.iid}").apply {
                font = font.deriveFont(Font.BOLD, 11f)
                foreground = JBColor(0x0366d6, 0x58a6ff)
            }
            val relationText = buildString {
                append(value.relationType ?: "")
                if (isApprovedByMe) {
                    if (isNotEmpty()) append(" • ")
                    append(GitlabBundle.message("popup.relation.approved"))
                }
            }
            val relationLabel = JBLabel(relationText).apply {
                font = font.deriveFont(10f)
                foreground = if (isApprovedByMe) JBColor(0x28a745, 0x34d058) else JBColor(0x6a737d, 0x8b949e)
            }
            topRow.add(projectLabel, BorderLayout.WEST)
            topRow.add(relationLabel, BorderLayout.EAST)

            // Middle row: Title & Draft/Approved badges
            val badgesHtml = buildString {
                if (value.isDraft) {
                    append("<span style='background:#6c757d;color:white;padding:1px 4px;font-size:9px;border-radius:2px;'>DRAFT</span> ")
                }
                if (isApprovedByMe) {
                    append("<span style='background:#28a745;color:white;padding:1px 4px;font-size:9px;border-radius:2px;'>✓ APPROVED</span> ")
                } else if (value.isApproved) {
                    append("<span style='background:#17a2b8;color:white;padding:1px 4px;font-size:9px;border-radius:2px;'>✓ (${value.approvedBy?.size})</span> ")
                }
            }
            val titleText = "$badgesHtml${escapeHtml(value.cleanTitle)}"
            val titleLabel = JBLabel("<html>$titleText</html>").apply {
                font = font.deriveFont(12f)
            }

            // Bottom row: Author and relative time
            val authorName = value.author?.name ?: value.author?.username ?: GitlabBundle.message("popup.author.unknown")
            val timeAgo = formatTimeAgo(value.updatedAt)
            val metaLabel = JBLabel(GitlabBundle.message("popup.meta.author", escapeHtml(authorName), timeAgo)).apply {
                font = font.deriveFont(10f)
            }

            val centerPanel = JPanel(BorderLayout(0, 3)).apply {
                isOpaque = false
                add(titleLabel, BorderLayout.CENTER)
                add(metaLabel, BorderLayout.SOUTH)
            }

            panel.add(topRow, BorderLayout.NORTH)
            panel.add(centerPanel, BorderLayout.CENTER)

            return panel
        }

        private fun formatTimeAgo(isoString: String?): String {
            if (isoString == null) return ""
            return try {
                val instant = Instant.parse(isoString)
                val duration = Duration.between(instant, Instant.now())
                when {
                    duration.toMinutes() < 1 -> GitlabBundle.message("time.just.now")
                    duration.toMinutes() < 60 -> GitlabBundle.message("time.minutes.ago", duration.toMinutes())
                    duration.toHours() < 24 -> GitlabBundle.message("time.hours.ago", duration.toHours())
                    else -> GitlabBundle.message("time.days.ago", duration.toDays())
                }
            } catch (e: Exception) {
                ""
            }
        }

        private fun escapeHtml(text: String): String {
            return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        }
    }
}

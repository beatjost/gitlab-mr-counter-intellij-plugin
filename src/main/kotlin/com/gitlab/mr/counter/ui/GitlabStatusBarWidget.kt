package com.gitlab.mr.counter.ui

import com.gitlab.mr.counter.GitlabBundle
import com.gitlab.mr.counter.model.GitlabFetchResult
import com.gitlab.mr.counter.service.GitlabPollingService
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.CustomStatusBarWidget
import com.intellij.openapi.wm.StatusBar
import com.intellij.openapi.wm.StatusBarWidget
import com.intellij.ui.ClickListener
import com.intellij.ui.JBColor
import com.intellij.ui.components.JBLabel
import com.intellij.util.ui.JBUI
import java.awt.BorderLayout
import java.awt.Cursor
import java.awt.Font
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.event.MouseEvent
import javax.swing.JComponent
import javax.swing.JPanel

class GitlabStatusBarWidget(private val project: Project) : CustomStatusBarWidget {

    private val widgetPanel = WidgetPanel()
    private var statusBar: StatusBar? = null

    private val listener: (GitlabFetchResult) -> Unit = { result ->
        updateDisplay(result)
    }

    init {
        GitlabPollingService.instance.addListener(listener)

        object : ClickListener() {
            override fun onClick(event: MouseEvent, clickCount: Int): Boolean {
                GitlabMrPopup.show(project, widgetPanel)
                return true
            }
        }.installOn(widgetPanel)
    }

    override fun ID(): String = WIDGET_ID

    override fun install(statusBar: StatusBar) {
        this.statusBar = statusBar
        GitlabPollingService.instance.lastResult?.let { updateDisplay(it) }
    }

    override fun getComponent(): JComponent = widgetPanel

    override fun dispose() {
        GitlabPollingService.instance.removeListener(listener)
        statusBar = null
    }

    private fun updateDisplay(result: GitlabFetchResult) {
        if (!result.success) {
            widgetPanel.setStatus("!", StatusType.ERROR, result.errorMessage ?: GitlabBundle.message("widget.status.error"))
        } else {
            val count = result.mergeRequests.size
            val type = when {
                count == 0 -> StatusType.GREEN
                count <= 3 -> StatusType.YELLOW
                else -> StatusType.RED
            }
            val tooltip = when (count) {
                0 -> GitlabBundle.message("widget.tooltip.zero")
                1 -> GitlabBundle.message("widget.tooltip.one")
                else -> GitlabBundle.message("widget.tooltip.multiple", count)
            }
            widgetPanel.setStatus(count.toString(), type, tooltip)
        }
        statusBar?.updateWidget(ID())
    }

    enum class StatusType(val color: JBColor) {
        GREEN(JBColor(0x28a745, 0x499c54)),
        YELLOW(JBColor(0xe6a23c, 0xd19a66)),
        RED(JBColor(0xdc3545, 0xe06c75)),
        ERROR(JBColor(0x6c757d, 0x808080))
    }

    private class WidgetPanel : JPanel(BorderLayout(4, 0)) {
        private val countLabel = JBLabel("0").apply {
            font = font.deriveFont(Font.BOLD, 11f)
        }
        private var currentStatusType = StatusType.GREEN

        init {
            isOpaque = false
            cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
            border = JBUI.Borders.empty(0, 4)

            val dotPanel = object : JPanel() {
                init {
                    preferredSize = JBUI.size(10, 10)
                    isOpaque = false
                }

                override fun paintComponent(g: Graphics) {
                    super.paintComponent(g)
                    val g2 = g.create() as Graphics2D
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
                    g2.color = currentStatusType.color
                    val d = JBUI.scale(8)
                    val x = (width - d) / 2
                    val y = (height - d) / 2
                    g2.fillOval(x, y, d, d)
                    g2.dispose()
                }
            }

            val prefixLabel = JBLabel("MR:")

            add(prefixLabel, BorderLayout.WEST)
            add(dotPanel, BorderLayout.CENTER)
            add(countLabel, BorderLayout.EAST)
        }

        fun setStatus(text: String, type: StatusType, tooltip: String) {
            countLabel.text = text
            currentStatusType = type
            toolTipText = tooltip
            repaint()
        }
    }

    companion object {
        const val WIDGET_ID = "com.gitlab.mr.counter.ui.GitlabStatusBarWidget"
    }
}

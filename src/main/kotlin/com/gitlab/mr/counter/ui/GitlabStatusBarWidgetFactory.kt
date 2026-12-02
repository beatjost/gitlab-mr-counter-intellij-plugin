package com.gitlab.mr.counter.ui

import com.gitlab.mr.counter.GitlabBundle
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.StatusBar
import com.intellij.openapi.wm.StatusBarWidget
import com.intellij.openapi.wm.StatusBarWidgetFactory

class GitlabStatusBarWidgetFactory : StatusBarWidgetFactory {

    override fun getId(): String = GitlabStatusBarWidget.WIDGET_ID

    override fun getDisplayName(): String = GitlabBundle.message("widget.factory.display.name")

    override fun isAvailable(project: Project): Boolean = true

    override fun createWidget(project: Project): StatusBarWidget {
        return GitlabStatusBarWidget(project)
    }

    override fun disposeWidget(widget: StatusBarWidget) {
        widget.dispose()
    }

    override fun canBeEnabledOn(statusBar: StatusBar): Boolean = true
}

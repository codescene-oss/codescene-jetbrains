package com.codescene.jetbrains.platform.auth

import com.codescene.jetbrains.core.auth.AuthRepoRef
import com.codescene.jetbrains.core.auth.pickRepo
import com.intellij.dvcs.repo.VcsRepositoryManager
import com.intellij.dvcs.repo.VcsRepositoryMappingListener
import com.intellij.openapi.Disposable
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.fileEditor.FileEditorManagerEvent
import com.intellij.openapi.fileEditor.FileEditorManagerListener
import com.intellij.openapi.project.Project
import git4idea.repo.GitRepository
import git4idea.repo.GitRepositoryChangeListener
import git4idea.repo.GitRepositoryManager

class AuthRepositoryTracker(
    private val project: Project,
    private val setRepo: (AuthRepoRef?) -> Unit,
) {
    fun start(parent: Disposable) {
        val connection = project.messageBus.connect(parent)
        connection.subscribe(
            FileEditorManagerListener.FILE_EDITOR_MANAGER,
            object : FileEditorManagerListener {
                override fun selectionChanged(event: FileEditorManagerEvent) {
                    evaluate()
                }
            },
        )
        connection.subscribe(
            VcsRepositoryManager.VCS_REPOSITORY_MAPPING_UPDATED,
            VcsRepositoryMappingListener { evaluate() },
        )
        connection.subscribe(
            GitRepository.GIT_REPO_CHANGE,
            GitRepositoryChangeListener { evaluate() },
        )
        evaluate()
    }

    fun evaluate() {
        if (project.isDisposed) return
        val roots = GitRepositoryManager.getInstance(project).repositories.map { it.root.path }
        val activeFile =
            FileEditorManager
                .getInstance(project)
                .selectedEditor
                ?.file
                ?.path
        setRepo(pickRepo(roots, activeFile))
    }
}

package com.codescene.jetbrains.platform.auth

import com.codescene.jetbrains.core.auth.AuthRepoRef
import com.intellij.dvcs.repo.VcsRepositoryManager
import com.intellij.dvcs.repo.VcsRepositoryMappingListener
import com.intellij.openapi.Disposable
import com.intellij.openapi.fileEditor.FileEditor
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.fileEditor.FileEditorManagerEvent
import com.intellij.openapi.fileEditor.FileEditorManagerListener
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.util.messages.MessageBus
import com.intellij.util.messages.MessageBusConnection
import git4idea.repo.GitRepository
import git4idea.repo.GitRepositoryChangeListener
import git4idea.repo.GitRepositoryManager
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkAll
import io.mockk.verify
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AuthRepositoryTrackerTest {
    private val project = mockk<Project>(relaxed = true)
    private val messageBus = mockk<MessageBus>()
    private val connection = mockk<MessageBusConnection>(relaxed = true)
    private val parent = mockk<Disposable>()
    private val repoManager = mockk<GitRepositoryManager>()
    private val editorManager = mockk<FileEditorManager>()
    private val fileListener = slot<FileEditorManagerListener>()
    private val mappingListener = slot<VcsRepositoryMappingListener>()
    private val repoChangeListener = slot<GitRepositoryChangeListener>()
    private val received = mutableListOf<AuthRepoRef?>()
    private var repositories: List<GitRepository> = emptyList()
    private var selectedEditor: FileEditor? = null

    @Before
    fun setUp() {
        every { project.messageBus } returns messageBus
        every { project.isDisposed } returns false
        every { messageBus.connect(parent) } returns connection
        every {
            connection.subscribe(
                FileEditorManagerListener.FILE_EDITOR_MANAGER,
                capture(fileListener),
            )
        } returns Unit
        every {
            connection.subscribe(VcsRepositoryManager.VCS_REPOSITORY_MAPPING_UPDATED, capture(mappingListener))
        } returns Unit
        every { connection.subscribe(GitRepository.GIT_REPO_CHANGE, capture(repoChangeListener)) } returns Unit

        mockkStatic(GitRepositoryManager::class)
        every { GitRepositoryManager.getInstance(project) } returns repoManager
        every { repoManager.repositories } answers { repositories }

        mockkStatic(FileEditorManager::class)
        every { FileEditorManager.getInstance(project) } returns editorManager
        every { editorManager.selectedEditor } answers { selectedEditor }
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    private fun tracker() = AuthRepositoryTracker(project) { received.add(it) }

    private fun repo(path: String): GitRepository {
        val root = mockk<VirtualFile> { every { this@mockk.path } returns path }
        return mockk { every { this@mockk.root } returns root }
    }

    private fun editorOn(path: String?): FileEditor {
        val file = path?.let { p -> mockk<VirtualFile> { every { this@mockk.path } returns p } }
        return mockk { every { this@mockk.file } returns file }
    }

    @Test
    fun `subscribes to editor selection, repository mapping and git repo changes`() {
        tracker().start(parent)

        verify { messageBus.connect(parent) }
        assertTrue(fileListener.isCaptured)
        assertTrue(mappingListener.isCaptured)
        assertTrue(repoChangeListener.isCaptured)
    }

    @Test
    fun `evaluates once at start`() {
        repositories = listOf(repo("/work/alpha"))

        tracker().start(parent)

        assertEquals(listOf(AuthRepoRef("/work/alpha", "alpha")), received)
    }

    @Test
    fun `passes null when the project has no repositories`() {
        tracker().start(parent)

        assertEquals(listOf<AuthRepoRef?>(null), received)
    }

    @Test
    fun `editor selection picks the repository of the selected file`() {
        repositories = listOf(repo("/work/alpha"), repo("/work/beta"))
        tracker().start(parent)

        selectedEditor = editorOn("/work/beta/src/Main.kt")
        fileListener.captured.selectionChanged(mockk<FileEditorManagerEvent>())

        assertEquals(AuthRepoRef("/work/beta", "beta"), received.last())
        assertEquals(2, received.size)
    }

    @Test
    fun `an editor without a file falls back to the first repository`() {
        repositories = listOf(repo("/work/alpha"), repo("/work/beta"))
        selectedEditor = editorOn(null)

        tracker().start(parent)

        assertEquals(AuthRepoRef("/work/alpha", "alpha"), received.single())
    }

    @Test
    fun `repository mapping updates re-evaluate the repository`() {
        tracker().start(parent)

        repositories = listOf(repo("/work/gamma"))
        mappingListener.captured.mappingChanged()

        assertEquals(AuthRepoRef("/work/gamma", "gamma"), received.last())
    }

    @Test
    fun `git repo changes re-evaluate the repository`() {
        repositories = listOf(repo("/work/alpha"))
        tracker().start(parent)

        val delta = repo("/work/delta")
        repositories = listOf(delta)
        repoChangeListener.captured.repositoryChanged(delta)

        assertEquals(AuthRepoRef("/work/delta", "delta"), received.last())
    }

    @Test
    fun `does nothing once the project is disposed`() {
        every { project.isDisposed } returns true

        tracker().start(parent)

        assertTrue(received.isEmpty())
    }
}

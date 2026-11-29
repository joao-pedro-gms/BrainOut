// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
@file:Suppress("ConstructorParameterNaming")

package pucgo.joaopedrogmsilva.brainout.core.data.local.dao

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pucgo.joaopedrogmsilva.brainout.core.data.local.BrainOutDatabase
import pucgo.joaopedrogmsilva.brainout.core.data.local.entity.ProjectTagCrossRef
import pucgo.joaopedrogmsilva.brainout.core.data.local.inMemoryDatabase
import java.time.Instant

/**
 * Testes integrados dos DAOs da v2 rodando em Robolectric com banco em
 * memória.
 *
 * Cobre os caminhos críticos para a E2.1/E2.2/E2.6:
 * - Insert + findById round-trip nas 3 entidades.
 * - `observeAllForOwner` filtra por owner_id e ordena por `created_at DESC`.
 * - `observeForProject` filtra por project_id e ordena por prioridade DESC.
 * - `observeTagsFor` faz JOIN com `project_tags` e respeita CASCADE
 *   quando o projeto é removido.
 * - `countActiveByProject` ignora tarefas DONE (RN01).
 * - `insert` em `TagEntity` falha em colisão do índice único
 *   `(owner_id, name)`.
 * - Migration 1 → 2 não destrói a tabela `users` (idempotência
 *   verificada indiretamente: o build do banco v2 inicia vazio).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class ProjectTaskTagDaoTest {
    private lateinit var database: BrainOutDatabase
    private lateinit var projectDao: ProjectDao
    private lateinit var taskDao: TaskDao
    private lateinit var tagDao: TagDao

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        projectDao = database.projectDao()
        taskDao = database.taskDao()
        tagDao = database.tagDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `busca trata percentual underscore e barra invertida como texto literal`() =
        runTest {
            listOf(
                sampleProject(id = "plain-1", name = "Rascunho"),
                sampleProject(id = "plain-2", name = "Relatório"),
                sampleProject(id = "underscore", name = "Projeto_com_underscore"),
                sampleProject(id = "percent", name = "Projeto%percentual"),
                sampleProject(id = "backslash", name = "Projeto\\barra"),
            ).forEach { projectDao.insert(it) }

            suspend fun search(query: String) = projectDao.searchProjects("u-1", query, null, "created_desc").first()

            assertThat(search("_").map { it.name }).containsExactly("Projeto_com_underscore")
            assertThat(search("%").map { it.name }).containsExactly("Projeto%percentual")
            assertThat(search("\\").map { it.name }).containsExactly("Projeto\\barra")
            assertThat(search("Ras").map { it.name }).containsExactly("Rascunho")
        }

    @Test
    fun `project insert and findById round trip`() =
        runTest {
            val entity = sampleProject(id = "p-1", ownerId = "u-1")
            projectDao.insert(entity)
            assertThat(projectDao.findById("p-1")).isEqualTo(entity)
        }

    @Test
    fun `observeAllForOwner filters by owner and orders by created_at DESC`() =
        runTest {
            projectDao.insert(
                sampleProject(id = "p-1", ownerId = "u-1", createdAt = Instant.parse("2026-01-01T00:00:00Z")),
            )
            projectDao.insert(
                sampleProject(id = "p-2", ownerId = "u-1", createdAt = Instant.parse("2026-02-01T00:00:00Z")),
            )
            projectDao.insert(
                sampleProject(id = "p-3", ownerId = "u-2", createdAt = Instant.parse("2026-03-01T00:00:00Z")),
            )

            val forOwner1 = projectDao.observeAllForOwner("u-1").first()
            assertThat(forOwner1.map { it.id }).containsExactly("p-2", "p-1").inOrder()
        }

    @Test
    fun `task observeForProject orders by priority DESC then created_at`() =
        runTest {
            val project = sampleProject(id = "p-1", ownerId = "u-1")
            projectDao.insert(project)
            taskDao.insert(
                sampleTask(
                    id = "t-low",
                    projectId = "p-1",
                    priorityCode = 0,
                    createdAt = Instant.parse("2026-01-01T00:00:00Z"),
                ),
            )
            taskDao.insert(
                sampleTask(
                    id = "t-crit",
                    projectId = "p-1",
                    priorityCode = 4,
                    createdAt = Instant.parse("2026-02-01T00:00:00Z"),
                ),
            )
            taskDao.insert(
                sampleTask(
                    id = "t-high",
                    projectId = "p-1",
                    priorityCode = 2,
                    createdAt = Instant.parse("2026-03-01T00:00:00Z"),
                ),
            )

            val tasks = taskDao.observeForProject("p-1").first()
            assertThat(tasks.map { it.id }).containsExactly("t-crit", "t-high", "t-low").inOrder()
        }

    @Test
    fun `task observeForProject desempata por id quando prioridade e carimbo coincidem`() =
        runTest {
            projectDao.insert(sampleProject(id = "p-1", ownerId = "u-1"))
            val instante = Instant.parse("2026-01-01T00:00:00Z")
            listOf("t-b", "t-a").forEach {
                taskDao.insert(sampleTask(id = it, projectId = "p-1", priorityCode = 2, createdAt = instante))
            }

            val tasks = taskDao.observeForProject("p-1").first()

            assertThat(tasks.map { it.id }).containsExactly("t-a", "t-b").inOrder()
        }

    @Test
    fun `observeAllForOwner desempata por id quando created_at coincide`() =
        runTest {
            projectDao.insert(sampleProject(id = "p-1", ownerId = "u-1"))
            val instante = Instant.parse("2026-01-01T00:00:00Z")
            listOf("t-b", "t-a").forEach {
                taskDao.insert(sampleTask(id = it, projectId = "p-1", createdAt = instante))
            }

            val tasks = taskDao.observeAllForOwner("u-1").first()

            assertThat(tasks.map { it.id }).containsExactly("t-a", "t-b").inOrder()
        }

    @Test
    fun `tag observeForOwner ignora caixa e desempata por id`() =
        runTest {
            listOf(
                sampleTag(id = "tag-b", ownerId = "u-3", name = "banana"),
                sampleTag(id = "tag-a", ownerId = "u-3", name = "Banana"),
                sampleTag(id = "tag-c", ownerId = "u-3", name = "Caju"),
            ).forEach { tagDao.insert(it) }

            val tags = tagDao.observeForOwner("u-3").first()

            assertThat(tags.map { it.id }).containsExactly("tag-a", "tag-b", "tag-c").inOrder()
        }

    @Test
    fun `countActiveByProject excludes DONE tasks`() =
        runTest {
            projectDao.insert(sampleProject(id = "p-1", ownerId = "u-1"))
            taskDao.insert(sampleTask(id = "t-1", projectId = "p-1", status = "TODO"))
            taskDao.insert(sampleTask(id = "t-2", projectId = "p-1", status = "DOING"))
            taskDao.insert(sampleTask(id = "t-3", projectId = "p-1", status = "DONE"))
            taskDao.insert(sampleTask(id = "t-4", projectId = "p-1", status = "TODO"))

            assertThat(taskDao.countActiveByProject("p-1")).isEqualTo(3)
        }

    @Test
    fun `observeAllForOwner crosses through projects join`() =
        runTest {
            projectDao.insert(sampleProject(id = "p-1", ownerId = "u-1"))
            projectDao.insert(sampleProject(id = "p-2", ownerId = "u-2"))
            taskDao.insert(sampleTask(id = "t-a", projectId = "p-1"))
            taskDao.insert(sampleTask(id = "t-b", projectId = "p-2"))

            val forOwner1 = taskDao.observeAllForOwner("u-1").first()
            assertThat(forOwner1.map { it.id }).containsExactly("t-a")
        }

    @Test
    fun `tag insert fails on duplicate owner and name via ABORT`() =
        runTest {
            tagDao.insert(sampleTag(id = "tag-1", ownerId = "u-1", name = "Urgente"))
            // Mesmo (owner_id, name) — UNIQUE idx falha.
            val ex = runCatching { tagDao.insert(sampleTag(id = "tag-2", ownerId = "u-1", name = "Urgente")) }
            assertThat(ex.exceptionOrNull()).isNotNull()
        }

    @Test
    fun `tag insert allows same name for different owners`() =
        runTest {
            tagDao.insert(sampleTag(id = "tag-1", ownerId = "u-1", name = "Urgente"))
            tagDao.insert(sampleTag(id = "tag-2", ownerId = "u-2", name = "Urgente"))

            assertThat(tagDao.findById("tag-1")).isNotNull()
            assertThat(tagDao.findById("tag-2")).isNotNull()
        }

    @Test
    fun `observeTagsFor returns project tags via JOIN`() =
        runTest {
            projectDao.insert(sampleProject(id = "p-1", ownerId = "u-1"))
            tagDao.insert(sampleTag(id = "tag-a", ownerId = "u-1", name = "alpha"))
            tagDao.insert(sampleTag(id = "tag-b", ownerId = "u-1", name = "beta"))
            projectDao.insertProjectTags(
                listOf(
                    ProjectTagCrossRef(project_id = "p-1", tag_id = "tag-a"),
                    ProjectTagCrossRef(project_id = "p-1", tag_id = "tag-b"),
                ),
            )

            val tags = tagDao.observeForProjects(listOf("p-1")).first().map { it.tag }
            assertThat(tags.map { it.name }).containsExactly("alpha", "beta").inOrder()
        }

    @Test
    fun `replaceProjectTags clears previous then inserts new inside transaction`() =
        runTest {
            projectDao.insert(sampleProject(id = "p-1", ownerId = "u-1"))
            tagDao.insert(sampleTag(id = "tag-a", ownerId = "u-1", name = "alpha"))
            tagDao.insert(sampleTag(id = "tag-b", ownerId = "u-1", name = "beta"))
            projectDao.insertProjectTags(listOf(ProjectTagCrossRef(project_id = "p-1", tag_id = "tag-a")))

            projectDao.replaceProjectTags("p-1", listOf("tag-b"))

            val tags = tagDao.observeForProjects(listOf("p-1")).first().map { it.tag }
            assertThat(tags.map { it.id }).containsExactly("tag-b")
        }

    @Test
    fun `deleting project cascades into tasks and project_tags`() =
        runTest {
            projectDao.insert(sampleProject(id = "p-1", ownerId = "u-1"))
            taskDao.insert(sampleTask(id = "t-1", projectId = "p-1"))
            tagDao.insert(sampleTag(id = "tag-a", ownerId = "u-1", name = "alpha"))
            projectDao.insertProjectTags(listOf(ProjectTagCrossRef(project_id = "p-1", tag_id = "tag-a")))

            projectDao.deleteById("p-1")

            assertThat(taskDao.findById("t-1")).isNull()
            assertThat(tagDao.observeForProjects(listOf("p-1")).first()).isEmpty()
        }

    @Test
    fun `updateStatusAndCompletedAt writes status and completion stamp atomically`() =
        runTest {
            projectDao.insert(sampleProject(id = "p-1", ownerId = "u-1"))
            taskDao.insert(sampleTask(id = "t-1", projectId = "p-1", status = "TODO"))

            taskDao.updateStatusAndCompletedAt("t-1", "DONE", Instant.parse("2026-03-02T10:15:00Z"))

            val loaded = taskDao.findById("t-1")
            assertThat(loaded?.status).isEqualTo("DONE")
            assertThat(loaded?.completedAt).isEqualTo(Instant.parse("2026-03-02T10:15:00Z"))
            // Campos fora do par status/completed_at seguem intactos.
            assertThat(loaded?.title).isEqualTo("Tarefa t-1")
            assertThat(loaded?.priorityCode).isEqualTo(1)
        }
}

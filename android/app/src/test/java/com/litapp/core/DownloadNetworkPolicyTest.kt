package com.litapp.core

import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DownloadNetworkPolicyTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun wifiOnlyAndMeteredLimitsUseOnlyInjectedNetworkFacts() {
        val wifiOnly = DownloadNetworkPolicy(wifiOnly = true)
        assertTrue(wifiOnly.allows(DownloadNetworkState(connected = true, wifi = true, metered = true)))
        assertFalse(wifiOnly.allows(DownloadNetworkState(connected = true, wifi = false, metered = false)))
        assertFalse(wifiOnly.allows(DownloadNetworkState(connected = false, wifi = false, metered = false)))
        assertFalse(DownloadNetworkPolicy(allowMetered = false).allows(
            DownloadNetworkState(connected = true, wifi = true, metered = true),
        ))
    }

    @Test fun policyPausedJobResumesAfterCoreReloadWhenConstraintClears() {
        val path = temporary.root.toPath().resolve("network-policy.properties")
        val storage = FilePolicyStorage(path)
        val core = DownloadNetworkPolicyCore(storage)
        val wifi = DownloadNetworkState(connected = true, wifi = true, metered = false)
        val mobile = DownloadNetworkState(connected = true, wifi = false, metered = true)
        val job = FakeJob("job-1")

        core.setPolicy(DownloadNetworkPolicy(wifiOnly = true), mobile, listOf(job))
        assertEquals(1, job.pauses)
        assertEquals(setOf("job-1"), storage.read().policyPausedJobs)

        val reloaded = DownloadNetworkPolicyCore(FilePolicyStorage(path))
        job.state = DownloadJobState.Paused
        reloaded.reconcile(wifi, listOf(job))

        assertEquals(1, job.resumes)
        assertTrue(storage.read().policyPausedJobs.isEmpty())
    }

    @Test fun networkRecoveryDoesNotResumeManuallyPausedJob() {
        val storage = MemoryPolicyStorage()
        val core = DownloadNetworkPolicyCore(storage)
        val job = FakeJob("manual", DownloadJobState.Paused)

        core.reconcile(DownloadNetworkState(connected = true, wifi = true, metered = false), listOf(job))

        assertEquals(0, job.resumes)
        assertTrue(storage.read().policyPausedJobs.isEmpty())
    }

    @Test fun policyChangesNeverCancelOrRepublishCompletedRevision() {
        val storage = MemoryPolicyStorage()
        val core = DownloadNetworkPolicyCore(storage)
        val completed = FakeJob("complete", DownloadJobState.Completed)

        core.setPolicy(
            DownloadNetworkPolicy(wifiOnly = true, allowMetered = false),
            DownloadNetworkState(connected = true, wifi = false, metered = true),
            listOf(completed),
        )

        assertEquals(DownloadJobState.Completed, completed.state)
        assertEquals(0, completed.pauses)
        assertEquals(0, completed.resumes)
    }

    private class FakeJob(
        override val id: String,
        override var state: DownloadJobState = DownloadJobState.Running,
    ) : DownloadPolicyJob {
        var pauses = 0
        var resumes = 0

        override fun pause(): Boolean {
            pauses++
            state = DownloadJobState.Paused
            return true
        }

        override fun resume(): Boolean {
            resumes++
            state = DownloadJobState.Running
            return true
        }
    }

    private class MemoryPolicyStorage : DownloadNetworkPolicyStorage {
        private var value = PersistedDownloadNetworkPolicy()
        override fun read() = value
        override fun write(state: PersistedDownloadNetworkPolicy) { value = state }
    }

    /** A new storage instance reads the same file, modelling process death without Android APIs. */
    private class FilePolicyStorage(private val path: Path) : DownloadNetworkPolicyStorage {
        override fun read(): PersistedDownloadNetworkPolicy {
            if (!Files.exists(path)) return PersistedDownloadNetworkPolicy()
            val values = Properties().also { properties ->
                Files.newInputStream(path).use { properties.load(it) }
            }
            return PersistedDownloadNetworkPolicy(
                policy = DownloadNetworkPolicy(
                    wifiOnly = values.getProperty("wifiOnly", "false").toBoolean(),
                    allowMetered = values.getProperty("allowMetered", "true").toBoolean(),
                ),
                policyPausedJobs = values.getProperty("policyPausedJobs", "").split('|')
                    .filter(String::isNotEmpty).toSet(),
            )
        }

        override fun write(state: PersistedDownloadNetworkPolicy) {
            val values = Properties().apply {
                setProperty("wifiOnly", state.policy.wifiOnly.toString())
                setProperty("allowMetered", state.policy.allowMetered.toString())
                setProperty("policyPausedJobs", state.policyPausedJobs.sorted().joinToString("|"))
            }
            Files.newOutputStream(path).use { values.store(it, null) }
        }
    }
}

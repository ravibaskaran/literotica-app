package com.litapp.core

import android.content.SharedPreferences

/** User-selected limits for local downloads. Network facts are always supplied by the caller. */
internal data class DownloadNetworkPolicy(
    val wifiOnly: Boolean = false,
    val allowMetered: Boolean = true,
) {
    fun allows(network: DownloadNetworkState): Boolean = network.connected &&
        (!wifiOnly || network.wifi) && (allowMetered || !network.metered)
}

/** Snapshot of platform network facts, injected to keep policy decisions host-testable. */
internal data class DownloadNetworkState(
    val connected: Boolean,
    val wifi: Boolean,
    val metered: Boolean,
)

internal data class PersistedDownloadNetworkPolicy(
    val policy: DownloadNetworkPolicy = DownloadNetworkPolicy(),
    val policyPausedJobs: Set<String> = emptySet(),
)

internal interface DownloadNetworkPolicyStorage {
    fun read(): PersistedDownloadNetworkPolicy
    fun write(state: PersistedDownloadNetworkPolicy)
}

/** The job methods are injected; this policy never stages, cancels, or publishes a revision. */
internal interface DownloadPolicyJob {
    val id: String
    val state: DownloadJobState?
    fun pause(): Boolean
    fun resume(): Boolean
}

/** Adapts the durable native checkpoint API without adding network discovery to the native bridge. */
internal class NativeDownloadPolicyJob(private val download: NativeDownload) : DownloadPolicyJob {
    override val id: String get() = "${download.id}:${download.generation}"
    override val state: DownloadJobState?
        get() = when (val checkpoint = download.checkpoint()) {
            is DownloadResult.Ok -> checkpoint.value?.takeIf { it.generation == download.generation }?.state
            is DownloadResult.Failed -> null
        }

    override fun pause(): Boolean = download.pause() is DownloadResult.Ok
    override fun resume(): Boolean = download.resume() is DownloadResult.Ok
}

/** Coordinates policy pauses separately from user pauses, so connectivity cannot undo intent. */
internal class DownloadNetworkPolicyCore(private val storage: DownloadNetworkPolicyStorage) {
    @Synchronized
    fun policy(): DownloadNetworkPolicy = storage.read().policy

    @Synchronized
    fun isPolicyPaused(job: DownloadPolicyJob): Boolean = job.id in storage.read().policyPausedJobs

    @Synchronized
    fun setPolicy(policy: DownloadNetworkPolicy, network: DownloadNetworkState, jobs: List<DownloadPolicyJob>) {
        storage.write(storage.read().copy(policy = policy))
        reconcile(network, jobs)
    }

    @Synchronized
    fun reconcile(network: DownloadNetworkState, jobs: List<DownloadPolicyJob>) {
        var saved = storage.read()
        val allowed = saved.policy.allows(network)
        jobs.forEach { job ->
            val ownedPause = job.id in saved.policyPausedJobs
            val jobState = job.state ?: return@forEach
            when {
                ownedPause && jobState == DownloadJobState.Paused && allowed -> if (job.resume()) {
                    saved = saved.copy(policyPausedJobs = saved.policyPausedJobs - job.id)
                    storage.write(saved)
                }
                ownedPause && jobState == DownloadJobState.Paused -> Unit
                ownedPause && jobState == DownloadJobState.Running && !allowed -> if (!job.pause()) {
                    saved = saved.copy(policyPausedJobs = saved.policyPausedJobs - job.id)
                    storage.write(saved)
                }
                ownedPause -> {
                    saved = saved.copy(policyPausedJobs = saved.policyPausedJobs - job.id)
                    storage.write(saved)
                }
                !ownedPause && !allowed && jobState == DownloadJobState.Running -> {
                    // Persist ownership first so a process death between pause and save can recover.
                    saved = saved.copy(policyPausedJobs = saved.policyPausedJobs + job.id)
                    storage.write(saved)
                    if (!job.pause()) {
                        saved = saved.copy(policyPausedJobs = saved.policyPausedJobs - job.id)
                        storage.write(saved)
                    }
                }
            }
        }
    }
}

/** Android persistence adapter; only policy bits and synthetic/local job IDs are stored. */
internal class SharedPreferencesDownloadNetworkPolicyStorage(
    private val preferences: SharedPreferences,
) : DownloadNetworkPolicyStorage {
    override fun read(): PersistedDownloadNetworkPolicy = PersistedDownloadNetworkPolicy(
        policy = DownloadNetworkPolicy(
            wifiOnly = preferences.getBoolean(KEY_WIFI_ONLY, false),
            allowMetered = preferences.getBoolean(KEY_ALLOW_METERED, true),
        ),
        policyPausedJobs = preferences.getStringSet(KEY_POLICY_PAUSED_JOBS, emptySet()).orEmpty().toSet(),
    )

    override fun write(state: PersistedDownloadNetworkPolicy) {
        check(
            preferences.edit()
                .putBoolean(KEY_WIFI_ONLY, state.policy.wifiOnly)
                .putBoolean(KEY_ALLOW_METERED, state.policy.allowMetered)
                .putStringSet(KEY_POLICY_PAUSED_JOBS, state.policyPausedJobs)
                .commit(),
        )
    }

    private companion object {
        const val KEY_WIFI_ONLY = "wifi_only"
        const val KEY_ALLOW_METERED = "allow_metered"
        const val KEY_POLICY_PAUSED_JOBS = "policy_paused_jobs"
    }
}

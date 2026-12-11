package com.hippo.ehviewer.webdav

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import splitties.init.appCtx
import java.io.File

/**
 * 持久化 WebDAV 删除任务队列。
 *
 * 点击删除后立即把任务写盘并从 UI 移除；后台协程逐个执行真实远程删除。
 * 进程崩溃/重启后 [start] 会读取队列继续执行，任务不会丢失。
 */
@Serializable
data class DeleteJob(
    val sourceId: Long,
    val remotePath: String,
    val isDirectory: Boolean,
    var attempts: Int = 0,
)

private const val TAG = "DeleteQueue"
private const val MAX_ATTEMPTS = 3
private const val RETRY_DELAY_MS = 2000L

object WebDavDeleteQueue {
    /** 重试耗尽后发出的失败路径，UI 收集后弹提示。 */
    private val _failures = MutableSharedFlow<String>(extraBufferCapacity = 10)
    val failures: SharedFlow<String> = _failures.asSharedFlow()

    private val json = Json { ignoreUnknownKeys = true }
    private val file: File by lazy { File(appCtx.filesDir, "webdav_delete_queue.json") }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()

    private var jobs: MutableList<DeleteJob> = mutableListOf()
    private var worker: Job? = null

    /** 应用启动时调用；恢复未完成任务并开始处理。 */
    fun start() {
        synchronized(lock) {
            if (worker?.isActive == true) return
            jobs = runCatching { json.decodeFromString<List<DeleteJob>>(file.readText()) }
                .getOrElse { emptyList() }
                .toMutableList()
            Log.d(TAG, "start: ${jobs.size} pending jobs")
        }
        worker = scope.launch { processLoop() }
    }

    /** 入队一个删除任务并立即写盘。 */
    fun enqueue(sourceId: Long, remotePath: String, isDirectory: Boolean) {
        synchronized(lock) {
            jobs.add(DeleteJob(sourceId, remotePath, isDirectory))
            persistLocked()
        }
        // 确保 worker 在跑
        if (worker?.isActive != true) start()
    }

    /** 入队多个删除任务，一次写盘。 */
    fun enqueueAll(targets: List<DeleteJob>) {
        if (targets.isEmpty()) return
        synchronized(lock) { jobs.addAll(targets); persistLocked() }
        if (worker?.isActive != true) start()
    }

    private fun persistLocked() {
        runCatching { file.writeText(json.encodeToString(jobs)) }
            .onFailure { Log.e(TAG, "persist failed", it) }
    }

    private suspend fun processLoop() {
        while (true) {
            val job = synchronized(lock) { jobs.firstOrNull() } ?: break
            val source = withContext(Dispatchers.IO) { WebDavRepository.load(job.sourceId) }
            if (source == null) {
                // 数据源已删除，任务无法执行，直接丢弃
                synchronized(lock) { jobs.remove(job); persistLocked() }
                continue
            }
            val password = WebDavPasswordStore.get(source.id)
            val result = runCatching {
                WebDavClient.delete(source, password, job.remotePath, job.isDirectory)
            }
            if (result.isSuccess) {
                synchronized(lock) { jobs.remove(job); persistLocked() }
                Log.d(TAG, "deleted: ${job.remotePath}")
            } else {
                job.attempts++
                if (job.attempts >= MAX_ATTEMPTS) {
                    synchronized(lock) { jobs.remove(job); persistLocked() }
                    Log.e(TAG, "give up after $MAX_ATTEMPTS attempts: ${job.remotePath}", result.exceptionOrNull())
                    _failures.tryEmit(job.remotePath)
                } else {
                    synchronized(lock) { persistLocked() }
                    Log.w(TAG, "retry ${job.attempts}/$MAX_ATTEMPTS: ${job.remotePath}", result.exceptionOrNull())
                    delay(RETRY_DELAY_MS * job.attempts)
                }
            }
        }
    }
}

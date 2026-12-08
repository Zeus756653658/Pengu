package com.devrayan.pengu.download

import android.app.PendingIntent
import android.content.Context
import android.util.Log
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.snapshots.SnapshotStateMap
import com.devrayan.pengu.App
import com.devrayan.pengu.R
import com.devrayan.pengu.download.Task.DownloadState
import com.devrayan.pengu.download.Task.DownloadState.Canceled
import com.devrayan.pengu.download.Task.DownloadState.Completed
import com.devrayan.pengu.download.Task.DownloadState.Error
import com.devrayan.pengu.download.Task.DownloadState.FetchingInfo
import com.devrayan.pengu.download.Task.DownloadState.Idle
import com.devrayan.pengu.download.Task.DownloadState.ReadyWithInfo
import com.devrayan.pengu.download.Task.DownloadState.Running
import com.devrayan.pengu.download.Task.RestartableAction.Download
import com.devrayan.pengu.download.Task.RestartableAction.FetchInfo
import com.devrayan.pengu.download.Task.TypeInfo
import com.devrayan.pengu.util.DownloadUtil
import com.devrayan.pengu.util.FileUtil
import com.devrayan.pengu.util.NotificationUtil
import com.devrayan.pengu.util.PreferenceUtil
import com.devrayan.pengu.util.VideoInfo
import com.yausername.youtubedl_android.YoutubeDL
import kotlin.collections.component1
import kotlin.collections.component2
import kotlin.collections.set
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent

private const val TAG = "DownloaderV2"

private const val MAX_CONCURRENCY = 3

interface DownloaderV2 {
    fun getTaskStateMap(): SnapshotStateMap<Task, Task.State>

    fun cancel(task: Task): Boolean

    fun cancel(taskId: String): Boolean {
        return getTaskStateMap().keys.find { it.id == taskId }?.let { cancel(it) } ?: false
    }

    fun restart(task: Task)

    /** Enqueue a [Task] with an empty [Task.State] */
    fun enqueue(task: Task)

    fun enqueue(task: Task, state: Task.State)

    fun enqueue(taskWithState: TaskFactory.TaskWithState) {
        val (task, state) = taskWithState
        enqueue(task, state)
    }

    fun remove(task: Task): Boolean
}

internal object FakeDownloaderV2 : DownloaderV2 {
    override fun getTaskStateMap(): SnapshotStateMap<Task, Task.State> {
        return mutableStateMapOf()
    }

    override fun cancel(task: Task): Boolean {
        return false
    }

    override fun restart(task: Task) {}

    override fun enqueue(task: Task) {}

    override fun enqueue(task: Task, state: Task.State) {}

    override fun remove(task: Task): Boolean {
        return true
    }
}

/**
 * TODO:
 *     - Notification
 *     - Custom commands
 *     - States for ViewModels
 */
@OptIn(FlowPreview::class)
class DownloaderV2Impl(private val appContext: Context) : DownloaderV2, KoinComponent {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val stateLock = Any()
    private val taskStateMap = mutableStateMapOf<Task, Task.State>()
    private val snapshotFlow = snapshotFlow { taskStateMap.toMap() }

    init {
        scope.launch(Dispatchers.Default) {
            snapshotFlow
                .map { map ->
                    var running = 0
                    var pending = 0
                    for (state in map.values) {
                        when (state.downloadState) {
                            is Running, is FetchingInfo -> running++
                            Idle, ReadyWithInfo -> pending++
                            else -> {}
                        }
                    }
                    running to pending
                }
                .distinctUntilChanged()
                .onEach { (running, pending) ->
                    if (running < MAX_CONCURRENCY && pending > 0) {
                        doYourWork()
                    }
                }
                .map { (running, _) -> running > 0 }
                .distinctUntilChanged()
                .collect { active -> if (active) App.startService() else App.stopService() }
        }

        scope.launch(Dispatchers.IO) {
            // don't write before we read
            enqueueFromBackup()

            snapshotFlow
                .map { it.filter { it.value.downloadState !is Completed } }
                .distinctUntilChanged()
                .collect {
                    it.forEach { Log.d(TAG, it.value.viewState.title) }
                    PreferenceUtil.encodeTaskListBackup(it)
                }
        }
    }

    private inline fun updateTaskState(task: Task, crossinline transform: (Task.State) -> Task.State) {
        synchronized(stateLock) {
            Snapshot.withMutableSnapshot {
                taskStateMap[task]?.let { prevState ->
                    taskStateMap[task] = transform(prevState)
                }
            }
        }
    }

    private fun enqueueFromBackup() {
        val taskList =
            PreferenceUtil.decodeTaskListBackup()
                .filter { it.value.downloadState !is Completed }
                .mapValues { (_, state) ->
                    val preState = state.downloadState
                    val downloadState =
                        when (preState) {
                            is FetchingInfo,
                            Idle -> {
                                Canceled(action = FetchInfo)
                            }
                            is Running -> {
                                Canceled(action = Download, progress = preState.progress)
                            }

                            ReadyWithInfo -> {
                                Canceled(action = Download, progress = null)
                            }
                            else -> {
                                preState
                            }
                        }
                    state.copy(downloadState = downloadState)
                }
        taskList.forEach(::enqueue)
    }

    private fun Map<Task, Task.State>.countRunning(): Int = count { (_, state) ->
        state.downloadState is Running || state.downloadState is FetchingInfo
    }

    override fun getTaskStateMap(): SnapshotStateMap<Task, Task.State> {
        return taskStateMap
    }

    override fun enqueue(task: Task) {
        synchronized(stateLock) {
            Snapshot.withMutableSnapshot {
                val existing = taskStateMap[task]
                when (val ds = existing?.downloadState) {
                    Idle, is FetchingInfo, ReadyWithInfo, is Running -> Unit
                    is Canceled, is Error -> {
                        val action = (ds as DownloadState.Restartable).action
                        val nextState =
                            when (action) {
                                Download -> ReadyWithInfo
                                FetchInfo -> Idle
                            }
                        taskStateMap[task] = existing.copy(downloadState = nextState)
                    }
                    is Completed, null -> {
                        taskStateMap[task] =
                            Task.State(Idle, null, Task.ViewState(url = task.url, title = task.url))
                    }
                }
            }
        }
    }

    override fun enqueue(task: Task, state: Task.State) {
        synchronized(stateLock) {
            Snapshot.withMutableSnapshot {
                val existing = taskStateMap[task]
                val isActive =
                    existing != null &&
                        (existing.downloadState is Running ||
                            existing.downloadState is FetchingInfo ||
                            existing.downloadState == Idle ||
                            existing.downloadState == ReadyWithInfo)
                if (!isActive) {
                    taskStateMap[task] = state
                }
            }
        }
    }

    /**
     * Noted the caller is responsible for stopping the [task] before removing it
     *
     * @return true if the task was removed
     */
    override fun remove(task: Task): Boolean =
        synchronized(stateLock) {
            Snapshot.withMutableSnapshot {
                taskStateMap.remove(task) != null
            }
        }

    override fun cancel(task: Task): Boolean = task.cancelImpl()

    override fun restart(task: Task) {
        task.restartImpl()
    }

    private val Task.state: Task.State?
        get() = taskStateMap[this]

    private var Task.downloadState: DownloadState
        get() = state?.downloadState ?: Idle
        set(value) {
            updateTaskState(this) { it.copy(downloadState = value) }
        }

    private var Task.info: VideoInfo?
        get() = state?.videoInfo
        set(value) {
            updateTaskState(this) { it.copy(videoInfo = value) }
        }

    private var Task.viewState: Task.ViewState
        get() = state?.viewState ?: Task.ViewState(url = url, title = url)
        set(value) {
            updateTaskState(this) { it.copy(viewState = value) }
        }

    private val Task.notificationId: Int
        get() = id.hashCode()

    /** Processes pending tasks up to [MAX_CONCURRENCY], prioritizing downloads. */
    private fun doYourWork() {
        synchronized(stateLock) {
            while (taskStateMap.countRunning() < MAX_CONCURRENCY) {
                val nextEntry =
                    taskStateMap.entries
                        .sortedBy { (_, state) -> state.downloadState }
                        .firstOrNull { (_, state) ->
                            state.downloadState == ReadyWithInfo || state.downloadState == Idle
                        } ?: break

                val (task, state) = nextEntry
                when (state.downloadState) {
                    Idle -> task.prepare()
                    ReadyWithInfo -> task.download()
                    else -> break
                }
            }
        }
    }

    private fun Task.prepare() {
        when (type) {
            is TypeInfo.CustomCommand -> execute()
            is TypeInfo.DirectFile -> executeDirectFileDownload()
            else -> fetchInfo()
        }
    }

    private fun Task.fetchInfo() {
        val task = this
        val taskInfo = task.type
        val playlistIndex = if (taskInfo is TypeInfo.Playlist) taskInfo.index else null
        val job =
            scope.launch(Dispatchers.IO) {
                try {
                    DownloadUtil.fetchVideoInfoFromUrl(
                            url = url,
                            playlistIndex = playlistIndex,
                            preferences = preferences,
                            taskKey = id,
                        )
                        .onSuccess {
                            updateTaskState(task) { prev ->
                                prev.copy(
                                    videoInfo = it,
                                    downloadState = ReadyWithInfo,
                                    viewState = Task.ViewState.fromVideoInfo(it),
                                )
                            }
                        }
                        .onFailure { throwable ->
                            if (throwable is YoutubeDL.CanceledException) {
                                return@onFailure
                            }
                            val classified =
                                com.devrayan.pengu.util.NetworkDiagnostics.classifyError(
                                    throwable,
                                    com.devrayan.pengu.util.NetworkDiagnostics.captureNetworkSnapshot(appContext),
                                )
                            task.downloadState = Error(throwable = throwable, action = FetchInfo)
                            NotificationUtil.notifyError(
                                title = viewState.title,
                                textId = R.string.download_error_msg,
                                notificationId = notificationId,
                                report = "${classified.userMessage}\n\n${classified.diagnosticSummary}",
                            )
                        }
                } finally {
                    doYourWork()
                }
            }
        downloadState = FetchingInfo(job = job, taskId = id)
    }

    private fun Task.download() {
        val videoInfo = info ?: return
        if (type is TypeInfo.CustomCommand) {
            execute()
            return
        }
        val task = this
        var lastUiProgressMs = 0L
        val job =
            scope.launch(Dispatchers.IO) {
                try {
                    DownloadUtil.downloadVideo(
                            videoInfo = videoInfo,
                            taskId = id,
                            downloadPreferences = preferences,
                            progressCallback = { progressPercentage, _, text ->
                                val now = System.currentTimeMillis()
                                val progress = progressPercentage / 100f
                                val isEdge = progressPercentage >= 99f || progressPercentage <= 0f
                                if (isEdge || now - lastUiProgressMs >= 150L) {
                                    lastUiProgressMs = now
                                    updateTaskState(task) { pre ->
                                        val ds = pre.downloadState
                                        if (ds is Running) {
                                            NotificationUtil.notifyProgress(
                                                notificationId = notificationId,
                                                progress = progressPercentage.toInt(),
                                                text = text,
                                                title = pre.viewState.title,
                                                taskId = id,
                                            )
                                            pre.copy(
                                                downloadState =
                                                    ds.copy(progress = progress, progressText = text)
                                            )
                                        } else {
                                            pre
                                        }
                                    }
                                }
                            },
                        )
                        .onSuccess { pathList ->
                            if (pathList.isEmpty() && !preferences.privateMode) {
                                val err = IllegalStateException("No valid audio/video file was produced.")
                                downloadState = Error(throwable = err, action = Download)
                                NotificationUtil.notifyError(
                                    title = viewState.title,
                                    textId = R.string.download_error_msg,
                                    notificationId = notificationId,
                                    report = err.message.orEmpty(),
                                )
                                return@onSuccess
                            }
                            downloadState = Completed(pathList.firstOrNull())

                            val text =
                                appContext.getString(
                                    if (pathList.isEmpty()) R.string.status_completed
                                    else R.string.download_finish_notification
                                )
                            FileUtil.createIntentForOpeningFile(pathList.firstOrNull()).run {
                                NotificationUtil.finishNotification(
                                    notificationId,
                                    title = viewState.title,
                                    text = text,
                                    intent =
                                        if (this != null)
                                            PendingIntent.getActivity(
                                                appContext,
                                                0,
                                                this,
                                                PendingIntent.FLAG_IMMUTABLE,
                                            )
                                        else null,
                                )
                            }
                        }
                        .onFailure { throwable ->
                            if (throwable is YoutubeDL.CanceledException) {
                                return@onFailure
                            }
                            val classified =
                                com.devrayan.pengu.util.NetworkDiagnostics.classifyError(
                                    throwable,
                                    com.devrayan.pengu.util.NetworkDiagnostics.captureNetworkSnapshot(appContext),
                                )
                            downloadState = Error(throwable = throwable, action = Download)
                            NotificationUtil.notifyError(
                                title = viewState.title,
                                textId = R.string.fetch_info_error_msg,
                                notificationId = notificationId,
                                report = "${classified.userMessage}\n\n${classified.diagnosticSummary}",
                            )
                        }
                } finally {
                    doYourWork()
                }
            }
        downloadState = Running(job = job, taskId = id)
    }

    private fun Task.cancelImpl(): Boolean {
        val currentState = state ?: return false
        when (val preState = currentState.downloadState) {
            is DownloadState.Cancelable -> {
                DirectFileDownloader.cancel(preState.taskId)
                val res = YoutubeDL.destroyProcessById(preState.taskId)
                preState.job.cancel()
                val progress = if (preState is Running) preState.progress else null
                NotificationUtil.cancelNotification(notificationId)
                downloadState =
                    DownloadState.Canceled(action = preState.action, progress = progress)
                return res
            }
            Idle -> {
                downloadState = DownloadState.Canceled(action = FetchInfo)
            }
            ReadyWithInfo -> {
                downloadState = DownloadState.Canceled(action = Download)
            }

            else -> {
                return false
            }
        }
        return true
    }

    private fun Task.executeDirectFileDownload() {
        val task = this
        val displayName = (type as? TypeInfo.DirectFile)?.displayName ?: EngineRouter.extractDisplayName(url)
        updateTaskState(task) { prev ->
            prev.copy(viewState = prev.viewState.copy(title = displayName))
        }
        var lastUiProgressMs = 0L
        val job =
            scope.launch(Dispatchers.IO) {
                val saveDir = java.io.File(App.videoDownloadDir, "Files")
                DirectFileDownloader.downloadFile(
                        context = appContext,
                        taskId = id,
                        url = url,
                        saveDir = saveDir,
                        fileName = displayName,
                        onProgress = { pct, statusText ->
                            val now = System.currentTimeMillis()
                            val isEdge = pct >= 99f || pct <= 0f
                            if (isEdge || now - lastUiProgressMs >= 250L) {
                                lastUiProgressMs = now
                                val normalized = if (pct >= 0f) pct / 100f else -1f
                                updateTaskState(task) { pre ->
                                    val ds = pre.downloadState
                                    if (ds is Running) {
                                        NotificationUtil.notifyProgress(
                                            notificationId = notificationId,
                                            progress = pct.toInt().coerceIn(-1, 100),
                                            text = statusText,
                                            title = displayName,
                                            taskId = id,
                                        )
                                        pre.copy(
                                            downloadState =
                                                ds.copy(progress = normalized, progressText = statusText)
                                        )
                                    } else pre
                                }
                            }
                        },
                    )
                    .onSuccess { paths ->
                        downloadState = Completed(paths.firstOrNull())
                        NotificationUtil.finishNotification(
                            notificationId = notificationId,
                            title = displayName,
                            text = appContext.getString(R.string.download_finish_notification),
                            intent = null,
                        )
                    }
                    .onFailure { throwable ->
                        if (throwable is kotlinx.coroutines.CancellationException) return@onFailure
                        val classified =
                            com.devrayan.pengu.util.NetworkDiagnostics.classifyError(
                                throwable,
                                com.devrayan.pengu.util.NetworkDiagnostics.captureNetworkSnapshot(appContext),
                            )
                        downloadState = Error(throwable = throwable, action = FetchInfo)
                        NotificationUtil.notifyError(
                            title = displayName,
                            textId = R.string.download_error_msg,
                            notificationId = notificationId,
                            report = "${classified.userMessage}\n\n${classified.diagnosticSummary}",
                        )
                    }
            }
        downloadState = Running(job = job, taskId = id)
    }

    private fun Task.restartImpl() {
        val currentState = state ?: return
        when (val preState = currentState.downloadState) {
            is DownloadState.Restartable -> {
                downloadState =
                    when (preState.action) {
                        Download -> ReadyWithInfo
                        FetchInfo -> Idle
                    }
            }
            else -> {}
        }
    }

    /**
     * Execute a custom command task
     *
     * @see Task.TypeInfo.CustomCommand
     */
    private fun Task.execute() {
        check(type is TypeInfo.CustomCommand)
        val template = type.template
        val task = this
        var lastUiProgressMs = 0L
        val job =
            scope.launch(Dispatchers.IO) {
                DownloadUtil.executeCustomCommandTask(url, id, template, preferences) {
                        progressPercentage,
                        _,
                        text ->
                        val now = System.currentTimeMillis()
                        val progress = progressPercentage / 100f
                        if (progressPercentage >= 99f || now - lastUiProgressMs >= 150L) {
                            lastUiProgressMs = now
                            updateTaskState(task) { pre ->
                                val ds = pre.downloadState
                                if (ds is Running) {
                                    NotificationUtil.makeNotificationForCustomCommand(
                                        notificationId = notificationId,
                                        taskId = id,
                                        progress = progressPercentage.toInt(),
                                        templateName = template.name,
                                        taskUrl = url,
                                        text = text,
                                    )
                                    pre.copy(
                                        downloadState =
                                            ds.copy(progress = progress, progressText = text)
                                    )
                                } else {
                                    pre
                                }
                            }
                        }
                    }
                    .onFailure { throwable ->
                        if (throwable is YoutubeDL.CanceledException) {
                            return@onFailure
                        }
                        val classified =
                            com.devrayan.pengu.util.NetworkDiagnostics.classifyError(
                                throwable,
                                com.devrayan.pengu.util.NetworkDiagnostics.captureNetworkSnapshot(appContext),
                            )
                        downloadState = Error(throwable = throwable, action = Download)
                        NotificationUtil.notifyError(
                            title = viewState.title,
                            textId = R.string.fetch_info_error_msg,
                            notificationId = notificationId,
                            report = "${classified.userMessage}\n\n${classified.diagnosticSummary}",
                        )
                    }
                    .onSuccess {
                        downloadState = Completed(null)

                        val text = appContext.getString(R.string.status_completed)

                        NotificationUtil.finishNotification(
                            notificationId = notificationId,
                            title = viewState.title,
                            text = text,
                            intent = null,
                        )
                    }
            }
        downloadState = Running(job = job, taskId = id)
    }
}

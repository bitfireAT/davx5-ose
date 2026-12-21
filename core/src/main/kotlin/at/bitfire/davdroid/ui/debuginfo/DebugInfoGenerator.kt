/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.ui.debuginfo

import android.accounts.Account
import android.app.ActivityManager
import android.app.usage.UsageStatsManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import android.os.Debug
import android.os.Environment
import android.os.LocaleList
import android.os.PowerManager
import android.os.StatFs
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.core.content.pm.PackageInfoCompat
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkQuery
import at.bitfire.dav4jvm.ktor.exception.DavException
import at.bitfire.davdroid.accounts.AccountId
import at.bitfire.davdroid.accounts.AndroidAccountManager
import at.bitfire.davdroid.db.AppDatabase
import at.bitfire.davdroid.di.qualifier.IoDispatcher
import at.bitfire.davdroid.repository.AccountRepository
import at.bitfire.davdroid.resource.local.AddressBookAccountManager
import at.bitfire.davdroid.settings.AccountSettingsFactory
import at.bitfire.davdroid.settings.SettingsManager
import at.bitfire.davdroid.sync.SyncDataType
import at.bitfire.davdroid.sync.account.InvalidAccountException
import at.bitfire.davdroid.sync.adapter.SyncFrameworkIntegration
import at.bitfire.davdroid.sync.worker.BaseSyncWorker
import at.bitfire.davdroid.util.TextTable
import at.bitfire.synctools.icalendar.ical4jVersion
import at.bitfire.synctools.storage.TaskProvider
import at.bitfire.synctools.storage.contacts.AndroidAddressBook
import at.techbee.jtx.JtxContract
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.withContext
import org.dmfs.tasks.contract.TaskContract
import java.io.File
import java.io.PrintWriter
import java.io.Writer
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.TimeZone
import java.util.logging.Level
import java.util.logging.Logger
import javax.inject.Inject
import kotlin.io.printWriter
import kotlin.use
import at.bitfire.synctools.storage.calendar.EventsContract.asSyncAdapter as asCalendarSyncAdapter
import at.bitfire.synctools.storage.contacts.AddressContract.asSyncAdapter as asContactsSyncAdapter
import at.techbee.jtx.JtxContract.asSyncAdapter as asJtxSyncAdapter

class DebugInfoGenerator @Inject constructor(
    private val accountRepository: AccountRepository,
    private val accountSettingsFactory: AccountSettingsFactory,
    private val addressBookAccountManager: AddressBookAccountManager,
    private val androidAccountManager: AndroidAccountManager,
    @ApplicationContext private val context: Context,
    private val db: AppDatabase,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val logger: Logger,
    private val settings: SettingsManager,
    private val syncFramework: SyncFrameworkIntegration
) {

    /**
     * Generates debug info and writes it to a file. Can be called on any thread.
     *
     * @param syncAccountId     account that was synchronized when the problem occurred
     * @param syncDataType      data type that was synchronized when the problem occurred
     * @param cause             exception that caused the problem
     * @param localResource     local resource related to the problem
     * @param remoteResource    remote resource related to the problem
     * @param timestamp         time when the problem occurred (UNIX timestamp in seconds)
     * @param file              file to write to (will be overwritten)
     */
    suspend operator fun invoke(
        syncAccountId: AccountId?,
        syncDataType: String?,
        cause: Throwable?,
        localResource: String?,
        remoteResource: String?,
        timestamp: Long?,
        file: File
    ) = withContext(ioDispatcher) {
        file.printWriter().use { writer ->
            dumpAll(
                syncAccountId = syncAccountId,
                syncDataType = syncDataType,
                cause = cause,
                localResource = localResource,
                remoteResource = remoteResource,
                timestamp = timestamp,
                writer = writer
            )
        }
    }

    private suspend fun dumpAll(
        syncAccountId: AccountId?,
        syncDataType: String?,
        cause: Throwable?,
        localResource: String?,
        remoteResource: String?,
        timestamp: Long?,
        writer: PrintWriter
    ) {
        writer.println("--- BEGIN DEBUG INFO ---")
        writer.println()

        // begin with a timestamp to know when the error occurred
        if (timestamp != null) {
            val instant = Instant.ofEpochSecond(timestamp)
            writer.println("NOTIFICATION TIME")
            val iso = DateTimeFormatter.ISO_OFFSET_DATE_TIME
            writer.println("Local time: ${instant.atZone(ZoneId.systemDefault()).format(iso)}")
            writer.println("UTC: ${instant.atZone(ZoneOffset.UTC).format(iso)}")
            writer.println()
        }

        // continue with most specific information
        if (syncAccountId != null || syncDataType != null) {
            writer.append("SYNCHRONIZATION INFO\n")
            if (syncAccountId != null) {
                val accountName = accountRepository.getAccountName(syncAccountId)
                writer.append("Account: $accountName (ID: $syncAccountId)\n")
            }
            if (syncDataType != null)
                writer.append("SyncDataType: $syncDataType\n")
            writer.append("\n")
        }

        if (cause != null) {
            writer.println("EXCEPTION")
            cause.printStackTrace(writer)
            writer.println()
        }

        // exception details
        if (cause is DavException) {
            cause.requestExcerpt?.let { request ->
                writer.append("HTTP REQUEST\n")
                writer.append(request)
                writer.append("\n\n")
            }
            cause.responseExcerpt?.let { response ->
                writer.append("HTTP RESPONSE\n")
                writer.append(response)
                writer.append("\n\n")
            }
        }

        if (localResource != null)
            writer.append("LOCAL RESOURCE\n$localResource\n\n")

        if (remoteResource != null)
            writer.append("REMOTE RESOURCE\n$remoteResource\n\n")

        // software info
        try {
            writer.append("SOFTWARE INFORMATION\n")
            val table = TextTable("Package", "Version", "Code", "Installer", "Notes")
            val pm = context.packageManager

            val packageNames = mutableSetOf(      // we always want info about these packages:
                context.packageName,
                TaskProvider.ProviderName.JtxBoard.packageName,     // jtx Board
                TaskProvider.ProviderName.OpenTasks.packageName,    // OpenTasks
                TaskProvider.ProviderName.TasksOrg.packageName      // tasks.org
            )
            // ... and info about contact and calendar provider
            for (authority in arrayOf(ContactsContract.AUTHORITY, CalendarContract.AUTHORITY))
                pm.resolveContentProvider(authority, 0)?.let { packageNames += it.packageName }
            // ... and info about contact, calendar, task-editing apps
            val dataUris = arrayOf(
                ContactsContract.Contacts.CONTENT_URI,
                CalendarContract.Events.CONTENT_URI,
                TaskContract.Tasks.getContentUri(TaskProvider.ProviderName.OpenTasks.authority),
                TaskContract.Tasks.getContentUri(TaskProvider.ProviderName.TasksOrg.authority)
            )
            for (uri in dataUris) {
                val viewIntent = Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(uri, /* some random ID */ 1))
                for (info in pm.queryIntentActivities(viewIntent, 0))
                    packageNames += info.activityInfo.packageName
            }

            for (packageName in packageNames)
                try {
                    val info = pm.getPackageInfo(packageName, 0)
                    val appInfo = info.applicationInfo
                    val notes = mutableListOf<String>()
                    if (appInfo?.enabled == false)
                        notes += "disabled"
                    if (appInfo?.flags?.and(ApplicationInfo.FLAG_EXTERNAL_STORAGE) != 0)
                        notes += "<em>on external storage</em>"
                    table.addLine(
                        info.packageName, info.versionName, PackageInfoCompat.getLongVersionCode(info),
                        pm.getInstallerPackageName(info.packageName) ?: '—', notes.joinToString(", ")
                    )
                } catch (_: PackageManager.NameNotFoundException) {
                }
            writer.append(table.toString())
        } catch (e: Exception) {
            logger.log(Level.SEVERE, "Couldn't get software information", e)
        }

        // system info
        val locales: Any = LocaleList.getAdjustedDefault()
        writer.append(
            "\n\nSYSTEM INFORMATION\n\n" +
                    "Android version: ${Build.VERSION.RELEASE} (${Build.DISPLAY})\n" +
                    "Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})\n\n" +
                    "Locale(s): $locales\n" +
                    "Time zone: ${TimeZone.getDefault().id}\n"
        )
        val sqliteVersion = try {
            db.sqliteVersion()
        } catch (e: Exception) {
            logger.log(Level.WARNING, "Couldn't get SQLite version", e)
            "?"
        }
        writer.append("SQLite version: $sqliteVersion\n")
        writer.append("ical4j version: $ical4jVersion\n")
        val filesPath = Environment.getDataDirectory()
        val statFs = StatFs(filesPath.path)
        writer.append("Internal memory ($filesPath): ")
            .append(formatFileSize(statFs.availableBytes))
            .append(" free of ")
            .append(formatFileSize(statFs.totalBytes))
            .append('\n')
        dumpRamInfo(writer)
        writer.append('\n')

        // power saving
        if (Build.VERSION.SDK_INT >= 28)
            context.getSystemService<UsageStatsManager>()?.let { statsManager ->
                val bucket = statsManager.appStandbyBucket
                writer
                    .append("App standby bucket: ")
                    .append(
                        when {
                            bucket <= 5 -> "exempted (very good)"
                            bucket <= UsageStatsManager.STANDBY_BUCKET_ACTIVE -> "active (good)"
                            bucket <= UsageStatsManager.STANDBY_BUCKET_WORKING_SET -> "working set (bad: job restrictions apply)"
                            bucket <= UsageStatsManager.STANDBY_BUCKET_FREQUENT -> "frequent (bad: job restrictions apply)"
                            bucket <= UsageStatsManager.STANDBY_BUCKET_RARE -> "rare (very bad: job and network restrictions apply)"
                            bucket <= UsageStatsManager.STANDBY_BUCKET_RESTRICTED -> "restricted (very bad: job and network restrictions apply)"
                            else -> "$bucket"
                        }
                    )
                writer.append('\n')
            }
        context.getSystemService<PowerManager>()?.let { powerManager ->
            writer.append("App exempted from power saving: ")
                .append(if (powerManager.isIgnoringBatteryOptimizations(context.packageName)) "yes (good)" else "no (bad)")
                .append('\n')
                .append("System in power-save mode: ")
                .append(if (powerManager.isPowerSaveMode) "yes (restrictions apply!)" else "no")
                .append('\n')
        }
        // system-wide sync
        writer.append("System-wide synchronization: ")
            .append(if (syncFramework.getMasterSyncAutomatically()) "automatically" else "manually")
            .append("\n\n")

        // connectivity
        context.getSystemService<ConnectivityManager>()?.let { connectivityManager ->
            writer.append("\n\nCONNECTIVITY\n\n")
            val activeNetwork = connectivityManager.activeNetwork
            connectivityManager.allNetworks.sortedByDescending { it == activeNetwork }.forEach { network ->
                val properties = connectivityManager.getLinkProperties(network)
                connectivityManager.getNetworkCapabilities(network)?.let { capabilities ->
                    writer.append(if (network == activeNetwork) " ☒ " else " ☐ ")
                        .append(properties?.interfaceName ?: "?")
                        .append("\n   - ")
                        .append(capabilities.toString().replace('&', ' '))
                        .append('\n')
                }
                if (properties != null) {
                    writer.append("   - DNS: ")
                        .append(properties.dnsServers.joinToString(", ") { it.hostAddress })
                    if (Build.VERSION.SDK_INT >= 28 && properties.isPrivateDnsActive)
                        writer.append(" (private mode)")
                    writer.append('\n')
                }
            }
            writer.append('\n')

            connectivityManager.defaultProxy?.let { proxy ->
                writer.append("System default proxy: ${proxy.host}:${proxy.port}\n")
            }
            writer.append("Data saver: ").append(
                when (connectivityManager.restrictBackgroundStatus) {
                    ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED -> "enabled"
                    ConnectivityManager.RESTRICT_BACKGROUND_STATUS_WHITELISTED -> "whitelisted"
                    ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED -> "disabled"
                    else -> connectivityManager.restrictBackgroundStatus.toString()
                }
            ).append('\n')
            writer.append('\n')
        }

        writer.append("\n\nCONFIGURATION\n")
        // notifications
        val nm = NotificationManagerCompat.from(context)
        writer.append("\nNotifications")
        if (!nm.areNotificationsEnabled())
            writer.append(" (blocked!)")
        writer.append(":\n")
        if (Build.VERSION.SDK_INT >= 26) {
            val channelsWithoutGroup = nm.notificationChannels.toMutableSet()
            for (group in nm.notificationChannelGroups) {
                writer.append(" - ${group.id}")
                if (Build.VERSION.SDK_INT >= 28)
                    writer.append(" isBlocked=${group.isBlocked}")
                writer.append('\n')
                for (channel in group.channels) {
                    writer.append("  * ${channel.id}: importance=${channel.importance}\n")
                    channelsWithoutGroup -= channel
                }
            }
            for (channel in channelsWithoutGroup)
                writer.append(" - ${channel.id}: importance=${channel.importance}\n")
        }
        writer.append('\n')
        // permissions
        writer.append("Permissions:\n")
        val ownPkgInfo = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        for (permission in ownPkgInfo.requestedPermissions.orEmpty()) {
            val shortPermission = permission.removePrefix("android.permission.")
            writer.append(" - $shortPermission: ")
                .append(
                    if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED)
                        "granted"
                    else
                        "denied"
                )
                .append('\n')
        }
        writer.append('\n')

        // accounts
        writer.append("\nACCOUNTS")
        val accountIds = accountRepository.getAll()
        for (accountId in accountIds)
            dumpAccount(accountId, writer)

        val addressBookAccounts = addressBookAccountManager.getAll()
        if (addressBookAccounts.isNotEmpty()) {
            writer.append("ADDRESS BOOK ACCOUNTS\n\n")
            for (account in addressBookAccounts)
                dumpAddressBookAccount(account, writer)
        }

        // non-sync workers
        writer.append("OTHER WORKERS\n")
        dumpOtherWorkers(accountIds, writer)

        // database dump
        writer.append("\n\n\nDATABASE DUMP\n\n")
        db.dump(writer, arrayOf("webdav_document"))

        // app settings
        writer.append("\nAPP SETTINGS\n\n")
        settings.dump(writer)

        writer.append("--- END DEBUG INFO ---\n")
    }

    /**
     * Appends current system and process memory information.
     */
    private fun dumpRamInfo(writer: Writer) {
        context.getSystemService<ActivityManager>()?.let { activityManager ->
            val memoryInfo = ActivityManager.MemoryInfo()
            activityManager.getMemoryInfo(memoryInfo)

            writer.append("System RAM: ")
                .append(formatFileSize(memoryInfo.availMem))
                .append(" available of ")
                .append(formatFileSize(memoryInfo.totalMem))
                .append(" total (")
                .append(formatPercent(memoryInfo.availMem, memoryInfo.totalMem))
                .append(" available)\n")
                .append("System RAM threshold: ")
                .append(formatFileSize(memoryInfo.threshold))
                .append("; low memory: ")
                .append(if (memoryInfo.lowMemory) "yes" else "no")
                .append("; low-RAM device: ")
                .append(if (activityManager.isLowRamDevice) "yes" else "no")
                .append('\n')
            if (Build.VERSION.SDK_INT >= 34 && memoryInfo.advertisedMem > 0)
                writer.append("System advertised RAM: ")
                    .append(formatFileSize(memoryInfo.advertisedMem))
                    .append('\n')
            if (Build.VERSION.SDK_INT >= 37)
                writer.append("System free RAM: ")
                    .append(formatFileSize(memoryInfo.freeMem))
                    .append('\n')

            writer.append("App heap class: ")
                .append(activityManager.memoryClass.toString())
                .append(" MB; large heap class: ")
                .append(activityManager.largeMemoryClass.toString())
                .append(" MB\n")
        }

        val runtime = Runtime.getRuntime()
        val allocatedHeap = runtime.totalMemory()
        val freeHeap = runtime.freeMemory()
        val maxHeap = runtime.maxMemory()
        val usedHeap = allocatedHeap - freeHeap
        writer.append("App heap: ")
            .append(formatFileSize(usedHeap))
            .append(" used; ")
            .append(formatFileSize(freeHeap))
            .append(" free of ")
            .append(formatFileSize(allocatedHeap))
            .append(" allocated; ")
            .append(formatFileSize(maxHeap))
            .append(" max (")
            .append(formatPercent(usedHeap, maxHeap))
            .append(" used)\n")

        val processMemoryInfo = Debug.MemoryInfo()
        Debug.getMemoryInfo(processMemoryInfo)
        writer.append("App PSS: ")
            .append(formatKib(processMemoryInfo.totalPss))
            .append(" total (Dalvik ")
            .append(formatKib(processMemoryInfo.dalvikPss))
            .append(", native ")
            .append(formatKib(processMemoryInfo.nativePss))
            .append(", other ")
            .append(formatKib(processMemoryInfo.otherPss))
            .append(")\n")
    }

    private fun formatFileSize(bytes: Long): String =
        Formatter.formatFileSize(context, bytes)

    private fun formatKib(kib: Int): String =
        formatFileSize(kib.toLong() * 1024)

    private fun formatPercent(part: Long, total: Long): String =
        if (total > 0)
            String.format(Locale.ROOT, "%.1f%%", part.toDouble() / total.toDouble() * 100)
        else
            "n/a"

    /**
     * Appends relevant android account information the given writer.
     */
    private suspend fun dumpAccount(accountId: AccountId, writer: Writer) {
        val accountName = accountRepository.getAccountName(accountId)
        writer.append("\n\n - Account: $accountName (ID: $accountId)\n")

        val accountSettings = accountSettingsFactory.create(accountId)
        val account = androidAccountManager.getAndroidAccount(accountId)

        if (account != null)
            writer.append(dumpAndroidAccount(account, AccountDumpInfo.caldavAccount(account)))
        else
            writer.append("  No Android account (yet)\n")
        try {
            val credentials = accountSettings.credentials()
            val authStr = mutableListOf<String>()
            if (credentials.username != null)
                authStr += "user name"
            if (credentials.password != null)
                authStr += "password"
            if (credentials.certificateAlias != null)
                authStr += "client certificate"
            credentials.authState?.let { authState ->
                authStr += "OAuth [${authState.authorizationServiceConfiguration?.authorizationEndpoint}]"
            }
            if (authStr.isNotEmpty())
                writer  .append("  Authentication: ")
                    .append(authStr.joinToString(", "))
                    .append("\n")

            writer.append("  WiFi only: ${accountSettings.getSyncWifiOnly()}")
            accountSettings.getSyncWifiOnlySSIDs()?.let { ssids ->
                writer.append(", SSIDs: ${ssids.joinToString(", ")}")
            }
            writer.append(
                "\n  Contact group method: ${accountSettings.getGroupMethod()}\n" +
                        "  Time range (past days): ${accountSettings.getTimeRangePastDays()}\n" +
                        "  Default alarm (min before): ${accountSettings.getDefaultAlarm()}\n" +
                        "  Manage calendar colors: ${accountSettings.getManageCalendarColors()}\n" +
                        "  Use event colors: ${accountSettings.getEventColors()}\n"
            )

            writer.append("\nSync workers:\n")
            dumpSyncWorkers(accountId, writer)
            writer.append("\n")
        } catch (e: InvalidAccountException) {
            writer.append("$e\n")
        }
        writer.append('\n')
    }

    /**
     * Appends relevant address book type android account information to the given writer.
     */
    private fun dumpAddressBookAccount(account: Account, writer: Writer) {
        writer.append("  * Address book: ${account.name}\n")
        val table = dumpAndroidAccount(account, AccountDumpInfo.addressBookAccount(account))
        writer.append(TextTable.indent(table, 4))
            .append("Collection ID: ${addressBookAccountManager.getCollectionId(account)}\n")
            .append("    Read-only: ${addressBookAccountManager.getProperty(account, AndroidAddressBook.USER_DATA_READ_ONLY) ?: 0}\n\n")
    }

    /**
     * Retrieves specified information from an android account.
     */
    private fun dumpAndroidAccount(account: Account, infos: Iterable<AccountDumpInfo>): String {
        val table = TextTable("Authority", "isSyncable", "syncsOnContentChange", "Entries")
        for (info in infos) {
            var nrEntries = "—"
            if (info.countUri != null)
                try {
                    context.contentResolver.acquireContentProviderClient(info.authority)?.use { client ->
                        client.query(info.countUri, null, null, null, null)?.use { cursor ->
                            nrEntries = "${cursor.count} ${info.countStr}"
                        }
                    }
                } catch (e: Exception) {
                    nrEntries = e.toString()
                }
            table.addLine(
                info.authority,
                syncFramework.isSyncable(account, info.authority),
                syncFramework.syncsOnContentChange(account, info.authority),
                nrEntries
            )
        }
        return table.toString()
    }

    /**
     * Generates a table to display worker statuses.
     *
     * By default, the table provides the following columns:
     * Tags, State, Next run, Retries, Generation, Periodicity
     *
     * If more tables are desired, they can be added using [extraColumns].
     *
     * The key of the map is the position of the column relative to the default ones, so for example,
     * if a column is going to be added between "State" and "Next run", the index should be `2`.
     *
     * The value the map is a pair whose first element is the column name, and the second one is
     * the generator of the value.
     * The generator will be called on every worker info found after running the query, and should
     * return a String that will be placed in the cell.
     *
     * @param query The query to use for fetching the workers.
     * @param extraColumns Defaults to an empty map, pass extra columns to be added to the table.
     * @param filter Allows filtering the results given by the [query]. Will exclude all [WorkInfo]
     * whose filter result is `false`. Defaults to all `true` (do not filter).
     */
    private suspend fun workersInfoTable(
        query: WorkQuery,
        extraColumns: Map<Int, Pair<String, (WorkInfo) -> String>> = emptyMap(),
        filter: (WorkInfo) -> Boolean = { true }
    ): String {
        val columnNames = mutableListOf("Tags", "State", "Next run", "Retries", "Generation", "Periodicity")
        for ((index, column) in extraColumns) {
            val (columnName) = column
            columnNames.add(index, columnName)
        }

        val table = TextTable(columnNames)
        val wm = WorkManager.getInstance(context)
        val workInfos = wm.getWorkInfos(query).await().filter(filter)
        for (workInfo in workInfos) {
            val line = mutableListOf(
                workInfo.tags.map { it.replace("\\bat\\.bitfire\\.davdroid\\.".toRegex(), ".") },
                "${workInfo.state} (${workInfo.stopReason})",
                workInfo.nextScheduleTimeMillis.let { nextRun ->
                    when (nextRun) {
                        Long.MAX_VALUE -> "—"
                        else -> DateUtils.getRelativeTimeSpanString(nextRun)
                    }
                },
                workInfo.runAttemptCount,
                workInfo.generation,
                workInfo.periodicityInfo?.let { periodicity ->
                    "every ${periodicity.repeatIntervalMillis/60000} min"
                } ?: "not periodic"
            )

            for ((index, column) in extraColumns) {
                val (_, transformer) = column
                val value = transformer(workInfo)
                line.add(index, value)
            }

            table.addLine(line)
        }
        return table.toString()
    }

    /**
     * Gets sync workers info.
     *
     * Note: WorkManager does not return worker names when queried, so we create them and ask
     * whether they exist one by one.
     */
    private suspend fun dumpSyncWorkers(accountId: AccountId, writer: Writer) {
        writer.append(workersInfoTable(
            WorkQuery.Builder.fromTags(
                SyncDataType.entries.map { BaseSyncWorker.commonTag(accountId, it) }
            ).build(),
            mapOf(
                1 to ("Data Type" to { workInfo: WorkInfo ->
                    // See: BaseSyncWorker.commonTag
                    // "sync-$dataType ${account.type}/${account.name}"
                    workInfo.tags
                        // Search for the first tag that starts with sync-
                        .first { it.startsWith("sync-") }
                        // Get everything before the space (get rid of the account)
                        .substringBefore(' ')
                        // Remove the "sync-" prefix
                        .removePrefix("sync-")
                })
            )
        ))
    }

    /**
     * Gets account-independent workers info. This is done by querying all the workers, and
     * filtering the ones that depend on an account (the opposite of [dumpSyncWorkers]).
     *
     * Note: WorkManager does not return worker names when queried, so we create them and ask
     * whether they exist one by one.
     *
     * @param accountIds The list of [AccountId]s in the system. This is used for filtering account-dependent
     * workers.
     */
    private suspend fun dumpOtherWorkers(accountIds: List<AccountId>, writer: Writer) {
        val syncWorkersTags = accountIds.flatMap { accountId ->
            SyncDataType.entries.map { BaseSyncWorker.commonTag(accountId, it) }
        }

        writer.append(workersInfoTable(
            // Fetch all workers
            WorkQuery.Builder.fromStates(WorkInfo.State.entries).build(),
            filter = { it.tags.all { tag -> !syncWorkersTags.contains(tag) } }
        ))
    }


    data class AccountDumpInfo(
        val account: Account,
        val authority: String,
        val countUri: Uri?,
        val countStr: String?,
    ) {

        companion object {

            internal fun caldavAccount(account: Account) = listOf(
                AccountDumpInfo(account, CalendarContract.AUTHORITY, CalendarContract.Events.CONTENT_URI.asCalendarSyncAdapter(account), "event(s)"),
                AccountDumpInfo(account, TaskProvider.ProviderName.JtxBoard.authority, JtxContract.JtxICalObject.CONTENT_URI.asJtxSyncAdapter(account), "jtx Board ICalObject(s)"),
                AccountDumpInfo(account, TaskProvider.ProviderName.OpenTasks.authority, TaskContract.Tasks.getContentUri(
                    TaskProvider.ProviderName.OpenTasks.authority).asCalendarSyncAdapter(account), "OpenTasks task(s)"),
                AccountDumpInfo(account, TaskProvider.ProviderName.TasksOrg.authority, TaskContract.Tasks.getContentUri(
                    TaskProvider.ProviderName.TasksOrg.authority).asCalendarSyncAdapter(account), "tasks.org task(s)"),
                AccountDumpInfo(account, ContactsContract.AUTHORITY, ContactsContract.RawContacts.CONTENT_URI.asContactsSyncAdapter(account), "wrongly assigned raw contact(s)")
            )

            internal fun addressBookAccount(account: Account) = listOf(
                AccountDumpInfo(account, ContactsContract.AUTHORITY, ContactsContract.RawContacts.CONTENT_URI.asContactsSyncAdapter(account), "raw contact(s)")
            )

        }

    }

}

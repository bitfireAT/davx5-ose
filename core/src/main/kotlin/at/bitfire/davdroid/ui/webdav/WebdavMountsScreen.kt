/*
 * Copyright © All Contributors. See LICENSE and AUTHORS in the root directory for details.
 */

package at.bitfire.davdroid.ui.webdav

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexDirection
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.app.ShareCompat
import androidx.core.text.HtmlCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import at.bitfire.davdroid.R
import at.bitfire.davdroid.db.WebDavMount
import at.bitfire.davdroid.db.WebDavMountWithQuota
import at.bitfire.davdroid.ui.ActivityUtils
import at.bitfire.davdroid.ui.ExternalUris
import at.bitfire.davdroid.ui.UiUtils.toAnnotatedString
import at.bitfire.davdroid.ui.composable.AppTheme
import at.bitfire.davdroid.ui.composable.NoteRow
import at.bitfire.davdroid.ui.composable.ProgressBar
import at.bitfire.davdroid.ui.tryLaunch
import at.bitfire.davdroid.util.DavUtils
import at.bitfire.davdroid.util.DavUtils.toUrl
import at.bitfire.davdroid.webdav.DocumentProviderUtils
import kotlinx.coroutines.delay

@Composable
fun WebdavMountsScreen(
    onAddWebdavMount: () -> Unit,
    onNavUp: () -> Unit,
    model: WebdavMountsViewModel = viewModel()
) {
    val mountInfos by model.mountInfos.collectAsStateWithLifecycle(emptyList())
    val thumbnailNetworkStatus by model.thumbnailNetworkStatus.collectAsStateWithLifecycle()
    val context = LocalContext.current

    AppTheme {
        WebdavMountsScreen(
            mountInfos = mountInfos,
            refreshingQuota = model.refreshingQuota,
            thumbnailNetworkStatus = thumbnailNetworkStatus,
            onRefreshQuota = {
                model.refreshQuota()
            },
            onBrowseMount = if (model.canBrowseFiles) {
                { mount ->
                    context.startActivity(model.browseFiles(mount))
                }
            } else null,
            onAddMount = onAddWebdavMount,
            onRemoveMount = { mount ->
                model.remove(mount)
            },
            onNavUp = onNavUp
        )
    }
}

@Composable
fun WebdavMountsScreen(
    mountInfos: List<WebDavMountWithQuota>,
    refreshingQuota: Boolean = false,
    thumbnailNetworkStatus: ThumbnailNetworkStatus = ThumbnailNetworkStatus.UNRESTRICTED,
    onRefreshQuota: () -> Unit = {},
    onBrowseMount: ((WebDavMount) -> Unit)? = null,
    onAddMount: () -> Unit = {},
    onRemoveMount: (WebDavMount) -> Unit = {},
    onNavUp: () -> Unit = {}
) {
    val uriHandler = LocalUriHandler.current


    var isRefreshing by remember { mutableStateOf(false) }
    @SuppressLint("LocalContextGetResourceValueCall")
    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            delay(300)
            isRefreshing = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onNavUp
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = null
                        )
                    }
                },
                title = { Text(stringResource(R.string.webdav_mounts_title)) },
                actions = {
                    IconButton(
                        onClick = {
                            uriHandler.openUri(webdavMountsHelpUrl().toString())
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Help,
                            contentDescription = stringResource(R.string.help)
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddMount,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(R.string.webdav_add_mount_add)
                )
            }
        }
    ) { paddingValues ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { isRefreshing = true; onRefreshQuota() },
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (mountInfos.isEmpty())
                HintText()
            else {
                Column {
                    if (refreshingQuota)
                        ProgressBar(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp))
                    else
                        Spacer(Modifier.height(4.dp))

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp)
                    ) {
                        items(mountInfos, key = { it.mount.id }, contentType = { "mount" }) {
                            WebdavMountsItem(
                                info = it,
                                onBrowseMount = onBrowseMount,
                                onRemoveMount = onRemoveMount
                            )
                        }

                        // note as last list item, so it scrolls with the list
                        when (thumbnailNetworkStatus) {
                            ThumbnailNetworkStatus.DATA_SAVER_BLOCKED ->
                                item(contentType = "note") {
                                    NoteRow(
                                        text = stringResource(R.string.webdav_mounts_thumbnails_data_saver),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                                    )
                                }
                            ThumbnailNetworkStatus.METERED_REDUCED ->
                                item(contentType = "note") {
                                    NoteRow(
                                        text = stringResource(R.string.webdav_mounts_thumbnails_metered),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                                    )
                                }
                            ThumbnailNetworkStatus.UNRESTRICTED -> {}
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HintText() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .wrapContentSize(align = Alignment.Center)
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = stringResource(R.string.webdav_mounts_empty),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
        )

        val text = HtmlCompat.fromHtml(
            stringResource(
                R.string.webdav_add_mount_empty_more_info,
                webdavMountsHelpUrl().toString()
            ),
            0
        ).toAnnotatedString()
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun WebdavMountsItem(
    info: WebDavMountWithQuota,
    onBrowseMount: ((WebDavMount) -> Unit)? = null,
    onRemoveMount: (WebDavMount) -> Unit = {}
) {
    var showingDialog by remember { mutableStateOf(false) }
    if (showingDialog) {
        AlertDialog(
            onDismissRequest = { showingDialog = false },
            title = { Text(stringResource(R.string.webdav_remove_mount_title)) },
            text = { Text(stringResource(R.string.webdav_remove_mount_text)) },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveMount(info.mount)
                    }
                ) {
                    Text(stringResource(R.string.dialog_remove))
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showingDialog = false }
                ) {
                    Text(stringResource(R.string.dialog_deny))
                }
            }
        )
    }

    ElevatedCard(
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = info.mount.name,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = info.mount.url.toString(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
            )

            val quotaUsed = info.quotaUsed
            val quotaAvailable = info.quotaAvailable
            if (quotaUsed != null && quotaAvailable != null) {
                val quotaTotal = quotaUsed + quotaAvailable
                val progress = quotaUsed.toFloat() / quotaTotal
                ProgressBar(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                )
                val context = LocalContext.current
                Text(
                    text = stringResource(
                        R.string.webdav_mounts_quota_used_available,
                        Formatter.formatFileSize(context, quotaUsed),
                        Formatter.formatFileSize(context, quotaAvailable)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val context = LocalContext.current

                val browser = rememberLauncherForActivityResult(contract = ActivityResultContracts.StartActivityForResult()) { result ->
                    result.data?.data?.let { uri ->
                        ShareCompat.IntentBuilder(context)
                            .setType(DavUtils.MIME_TYPE_ACCEPT_ALL)
                            .addStream(uri)
                            .startChooser()
                    }
                }

                FlexBox(
                    modifier = Modifier.weight(1f),
                    config = {
                        direction(FlexDirection.Row)
                        wrap(FlexWrap.Wrap)
                        gap(8.dp)
                    }
                ) {
                    if (onBrowseMount != null) {
                        Button(
                            onClick = { onBrowseMount(info.mount) }
                        ) {
                            Text(
                                text = stringResource(R.string.webdav_mounts_browse_files)
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                                addCategory(Intent.CATEGORY_OPENABLE)
                                type = "*/*"
                            }
                            val uri = DocumentProviderUtils.rootUri(context, info.mount.id)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI, uri)
                            }
                            browser.tryLaunch(intent, onError = { ActivityUtils.showActivityNotFoundToast(context) })
                        }
                    ) {
                        Text(
                            text = stringResource(R.string.webdav_mounts_share_content)
                        )
                    }
                }

                IconButton(
                    onClick = { showingDialog = true }
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.webdav_mounts_unmount)
                    )
                }
            }
        }
    }
}

@Composable
@Preview
fun WebdavMountsScreen_Preview_Empty() {
    AppTheme {
        WebdavMountsScreen(
            mountInfos = emptyList(),
            refreshingQuota = false
        )
    }
}

@Composable
@Preview
fun WebdavMountsScreen_Preview_TwoMounts() {
    AppTheme {
        WebdavMountsScreen(
            mountInfos = listOf(
                WebDavMountWithQuota(
                    mount = WebDavMount(
                        id = 0,
                        name = "Preview Webdav Mount 1",
                        url = "https://example.com".toUrl()
                    ),
                    quotaAvailable = 1024 * 1024 * 1024,
                    quotaUsed = 512 * 1024 * 1024
                ),
                WebDavMountWithQuota(
                    mount = WebDavMount(
                        id = 1,
                        name = "Preview Webdav Mount 2",
                        url = "https://example.com".toUrl()
                    ),
                    quotaAvailable = 1024 * 1024 * 1024,
                    quotaUsed = 512 * 1024 * 1024
                )
            ),
            refreshingQuota = true
        )
    }
}

@Composable
@Preview
fun WebdavMountsScreen_Preview_MeteredNetwork() {
    AppTheme {
        WebdavMountsScreen(
            mountInfos = listOf(
                WebDavMountWithQuota(
                    mount = WebDavMount(
                        id = 0,
                        name = "Preview Webdav Mount",
                        url = "https://example.com".toUrl()
                    ),
                    quotaAvailable = 1024 * 1024 * 1024,
                    quotaUsed = 512 * 1024 * 1024
                )
            ),
            thumbnailNetworkStatus = ThumbnailNetworkStatus.METERED_REDUCED
        )
    }
}

@Composable
@Preview
fun WebdavMountsItem_Preview() {
    AppTheme {
        WebdavMountsItem(
            info = WebDavMountWithQuota(
                mount = WebDavMount(
                    id = 0,
                    name = "Preview Webdav Mount",
                    url = "https://example.com".toUrl()
                ),
                quotaAvailable = 1024 * 1024 * 1024,
                quotaUsed = 512 * 1024 * 1024
            ),
            onBrowseMount = {}
        )
    }
}

@Composable
@Preview
fun WebdavMountsItem_Preview_NoBrowse_NoQuota() {
    AppTheme {
        WebdavMountsItem(
            info = WebDavMountWithQuota(
                mount = WebDavMount(
                    id = 0,
                    name = "No Files app installed",
                    url = "https://example.com".toUrl()
                )
            ),
            onBrowseMount = null
        )
    }
}


fun webdavMountsHelpUrl(): Uri = ExternalUris.Manual.baseUrl.buildUpon()
    .appendPath(ExternalUris.Manual.PATH_WEBDAV_MOUNTS)
    .build()

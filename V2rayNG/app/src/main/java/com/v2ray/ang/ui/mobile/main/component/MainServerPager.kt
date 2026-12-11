package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.R
import com.v2ray.ang.dto.GroupMapItem
import com.v2ray.ang.dto.LocateTarget
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.dto.entities.ServersCache
import com.v2ray.ang.extension.isComplexType
import com.v2ray.ang.extension.moveItem
import com.v2ray.ang.extension.nullIfBlank
import com.v2ray.ang.handler.AngConfigManager
import com.v2ray.ang.ui.mobile.compose.ReorderableGridItem
import com.v2ray.ang.ui.mobile.compose.ReorderableListItem
import com.v2ray.ang.ui.mobile.compose.colorConfigType
import com.v2ray.ang.ui.mobile.compose.colorPing
import com.v2ray.ang.ui.mobile.compose.colorPingOrange
import com.v2ray.ang.ui.mobile.compose.colorPingRed
import com.v2ray.ang.ui.mobile.compose.reorderableDragHandle
import com.v2ray.ang.ui.mobile.compose.verticalScrollbar
import com.v2ray.ang.ui.mobile.main.MainAction
import com.v2ray.ang.vm.MainViewModel
import kotlinx.coroutines.flow.combine
import sh.calvin.reorderable.ReorderableCollectionItemScope
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState
import sh.calvin.reorderable.rememberReorderableLazyListState
import kotlin.math.abs

internal data class ServerRowUiModel(
    val guid: String,
    val profile: ProfileItem,
    val remarks: String,
    val statistics: String,
    val typeDescription: String,
    val testDelayMillis: Long,
    val subscriptionBadge: String,
)

internal data class ServerGroupUiState(
    val servers: List<ServersCache> = emptyList(),
    val rows: List<ServerRowUiModel> = emptyList(),
    val isFiltered: Boolean = false,
) {
    fun canReorder(groupId: String, searchQuery: String): Boolean =
        groupId.isNotEmpty() && searchQuery.isEmpty() && !isFiltered

    fun moveServer(fromGuid: String, toGuid: String): ServerGroupUiState? {
        if (isFiltered) return null
        val from = servers.indexOfFirst { it.guid == fromGuid }
        val to = servers.indexOfFirst { it.guid == toGuid }
        if (from == to || from < 0 || to < 0) return null
        return ServerGroupUiState(
            servers = servers.toMutableList().apply { moveItem(from, to) },
            rows = rows.toMutableList().apply { moveItem(from, to) }
        )
    }
}

internal fun buildServerRowUiModel(
    server: ServersCache,
    subscriptionRemarks: String,
): ServerRowUiModel {
    val profile = server.profile
    return ServerRowUiModel(
        guid = server.guid,
        profile = profile,
        remarks = profile.remarks,
        statistics = profile.description.nullIfBlank()
            ?: AngConfigManager.generateDescription(profile),
        typeDescription = serverProtocolDescription(profile),
        testDelayMillis = server.testDelayMillis,
        subscriptionBadge = subscriptionRemarks.firstOrNull()?.toString().orEmpty(),
    )
}

private fun serverProtocolDescription(profile: ProfileItem): String {
    if (profile.configType.isComplexType()) return profile.configType.name
    val parts = mutableListOf(profile.configType.name)
    profile.network?.let { network ->
        if (network.isNotBlank() && !network.equals("tcp", ignoreCase = true)) {
            parts.add(network)
        }
    }
    profile.security?.let { security ->
        if (security.isNotBlank()) {
            parts.add(
                if (profile.insecure == true && security.equals("tls", ignoreCase = true)) {
                    "$security insecure"
                } else {
                    security
                }
            )
        }
    }
    return parts.joinToString(" / ")
}

@Composable
fun GroupPagerPage(
    groupId: String,
    mainViewModel: MainViewModel,
    selectedGuid: String?,
    locateTarget: LocateTarget?,
    doubleColumnDisplay: Boolean,
    searchQuery: String,
    onSelectServer: (String) -> Unit,
    onEditServer: (String, ProfileItem) -> Unit,
    onShareServer: (String, ProfileItem) -> Unit,
    onMoreServer: (String, ProfileItem) -> Unit,
    onRemoveServer: (String, String) -> Unit,
    contentPadding: PaddingValues
) {
    val groupStateFlow = remember(groupId) {
        mainViewModel.serverGroupState(groupId)
    }
    val groupState by groupStateFlow.collectAsStateWithLifecycle()
    val canReorder = groupState.canReorder(groupId, searchQuery)
    val groupLocateTarget = locateTarget?.takeIf { it.groupId == groupId }
    val actions = remember(
        onSelectServer,
        onEditServer,
        onShareServer,
        onMoreServer,
        onRemoveServer,
    ) {
        ServerRowActions(
            select = onSelectServer,
            edit = onEditServer,
            share = onShareServer,
            more = onMoreServer,
            remove = onRemoveServer,
        )
    }

    ServerListPage(
        rows = groupState.rows,
        selectedGuid = selectedGuid,
        locateTarget = groupLocateTarget,
        canReorder = canReorder,
        doubleColumnDisplay = doubleColumnDisplay,
        actions = actions,
        onLocateHandled = { groupLocateTarget?.let { mainViewModel.onAction(MainAction.LocateHandled(it)) } },
        onMoveServer = { from, to ->
            mainViewModel.onAction(MainAction.MoveServer(groupId, from, to))
        },
        contentPadding = contentPadding
    )
}

private class ServerRowActions(
    val select: (String) -> Unit,
    val edit: (String, ProfileItem) -> Unit,
    val share: (String, ProfileItem) -> Unit,
    val more: (String, ProfileItem) -> Unit,
    val remove: (String, String) -> Unit,
)

@Composable
private fun ServerListPage(
    rows: List<ServerRowUiModel>,
    selectedGuid: String?,
    locateTarget: LocateTarget?,
    canReorder: Boolean,
    doubleColumnDisplay: Boolean,
    actions: ServerRowActions,
    onLocateHandled: () -> Unit,
    onMoveServer: (String, String) -> Unit,
    contentPadding: PaddingValues
) {
    fun move(from: Any?, to: Any?) {
        if (from is String && to is String) onMoveServer(from, to)
    }

    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    if (doubleColumnDisplay) {
        val reorderableGridState = if (canReorder) {
            rememberReorderableLazyGridState(gridState) { from, to ->
                move(from.key, to.key)
            }
        } else null

        LocateTargetEffect(locateTarget, rows, gridState, onLocateHandled)

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            state = gridState,
            modifier = Modifier
                .fillMaxSize()
                .verticalScrollbar(gridState),
            contentPadding = contentPadding
        ) {
            itemsIndexed(items = rows, key = { _, item -> item.guid }) { _, row ->
                val content: @Composable () -> Unit = {
                    ServerItemColumn(
                        row = row,
                        isSelected = row.guid == selectedGuid,
                        doubleColumnDisplay = true,
                        actions = actions
                    )
                }
                if (canReorder && reorderableGridState != null) {
                    ReorderableItem(
                        reorderableGridState,
                        key = row.guid
                    ) { isDragging ->
                        ReorderableGridItem(
                            scope = this,
                            isDragging = isDragging
                        ) { content() }
                    }
                } else {
                    content()
                }
            }
        }
    } else {
        val reorderableState = if (canReorder) {
            rememberReorderableLazyListState(listState) { from, to ->
                move(from.key, to.key)
            }
        } else null

        LocateTargetEffect(locateTarget, rows, listState, onLocateHandled)

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .verticalScrollbar(listState),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            itemsIndexed(items = rows, key = { _, item -> item.guid }) { _, row ->
                if (canReorder && reorderableState != null) {
                    ReorderableItem(
                        reorderableState,
                        key = row.guid
                    ) { isDragging ->
                        val itemScope = this
                        // ReorderableItem is a Box, so a bare divider would be drawn over the top of the
                        // row (including the first one); the Column puts it below the row instead.
                        Column {
                            ReorderableListItem(
                                scope = itemScope,
                                isDragging = isDragging
                            ) {
                                ServerItemRow(
                                    row = row,
                                    isSelected = row.guid == selectedGuid,
                                    actions = actions
                                )
                            }
                        }
                    }
                } else {
                    ServerItemRow(
                        row = row,
                        isSelected = row.guid == selectedGuid,
                        actions = actions
                    )
                }
            }
        }
    }
}

@Composable
private fun LocateTargetEffect(
    target: LocateTarget?,
    rows: List<ServerRowUiModel>,
    state: LazyListState,
    onHandled: () -> Unit,
) {
    if (target == null) return
    LaunchedEffect(target, rows) {
        val index = rows.indexOfFirst { it.guid == target.serverGuid }
        if (index < 0) return@LaunchedEffect
        val offset = if (index == 0) 0 else -state.layoutInfo.viewportSize.height / 3
        state.scrollToItem(index, offset)
        onHandled()
    }
}

@Composable
private fun LocateTargetEffect(
    target: LocateTarget?,
    rows: List<ServerRowUiModel>,
    state: LazyGridState,
    onHandled: () -> Unit,
) {
    if (target == null) return
    LaunchedEffect(target, rows) {
        val index = rows.indexOfFirst { it.guid == target.serverGuid }
        if (index < 0) return@LaunchedEffect
        val offset = if (index == 0) 0 else -state.layoutInfo.viewportSize.height / 3
        state.scrollToItem(index, offset)
        onHandled()
    }
}

@Composable
private fun ServerItemRow(
    row: ServerRowUiModel,
    isSelected: Boolean,
    actions: ServerRowActions
) {
    ServerListItem(
        row = row,
        isSelected = isSelected,
        doubleColumnDisplay = false,
        actions = actions
    )
}

@Composable
private fun ServerItemColumn(
    row: ServerRowUiModel,
    isSelected: Boolean,
    doubleColumnDisplay: Boolean,
    actions: ServerRowActions
) {
    Column {
        ServerListItem(
            row = row,
            isSelected = isSelected,
            doubleColumnDisplay = doubleColumnDisplay,
            actions = actions
        )
        Spacer(Modifier.height(6.dp))
    }
}

private val TAG_BLUE = Color(0xFF5B8DB8)
private val TAG_PURPLE = Color(0xFF9B82C9)
private val TAG_RED = Color(0xFFD06A6A)
private val TAG_AMBER = Color(0xFFC9A227)
private val TAG_GREEN = Color(0xFF4CAF7A)
private val TAG_CYAN = Color(0xFF3FA4D6)

private fun protocolTagColor(token: String, index: Int, neutral: Color): Color {
    val t = token.uppercase()
    return when {
        t == "VLESS" -> TAG_BLUE
        t == "VMESS" -> TAG_PURPLE
        t == "SHADOWSOCKS" -> TAG_RED
        t == "TROJAN" -> TAG_AMBER
        t.startsWith("TLS") -> TAG_GREEN
        t == "REALITY" -> TAG_CYAN
        index == 0 -> TAG_BLUE
        else -> neutral
    }
}

/** "VLESS / ws / tls" drawn as colored "VLESS · WS · TLS". */
@Composable
private fun ProtocolTags(description: String, modifier: Modifier = Modifier) {
    val neutral = MaterialTheme.colorScheme.onSurfaceVariant
    val text = buildAnnotatedString {
        description.split(" / ").forEachIndexed { index, token ->
            if (index > 0) {
                withStyle(SpanStyle(color = neutral)) { append(" · ") }
            }
            withStyle(SpanStyle(color = protocolTagColor(token, index, neutral))) {
                append(token.uppercase())
            }
        }
    }
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

/** Test delay as "765ms" with a quality dot, or a red "n/a" when untested or failed. */
@Composable
private fun PingLabel(delayMillis: Long) {
    if (delayMillis > 0L) {
        val dot = when {
            delayMillis < 300L -> colorPing
            delayMillis < 800L -> colorPingOrange
            else -> colorPingRed
        }
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dot)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.server_ping_ms, delayMillis),
            style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    } else {
        Text(
            text = stringResource(R.string.server_ping_na),
            style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr),
            color = colorPingRed,
            maxLines = 1
        )
    }
}

@Composable
private fun ServerListItem(
    row: ServerRowUiModel,
    isSelected: Boolean,
    doubleColumnDisplay: Boolean,
    actions: ServerRowActions
) {
    val selectedStateDescription = if (isSelected) {
        stringResource(R.string.acc_selected_server)
    } else {
        null
    }
    val shape = RoundedCornerShape(20.dp)
    val accent = MaterialTheme.colorScheme.primary
    val flagCode = countryCodeFromText(row.remarks)
    val name = stripFlags(row.remarks).ifBlank { row.remarks }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .clip(shape)
            .background(if (isSelected) accent.copy(alpha = 0.18f) else Color.Transparent)
            .then(if (isSelected) Modifier.border(1.5.dp, accent, shape) else Modifier)
            .semantics {
                if (selectedStateDescription != null) {
                    stateDescription = selectedStateDescription
                }
            }
            .clickable { actions.select(row.guid) }
            .padding(start = 10.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center
        ) {
            Text(flagCode?.let { flagEmoji(it) } ?: "🌐", fontSize = 24.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Paragraph),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            ProtocolTags(row.typeDescription)
        }
        Spacer(Modifier.width(8.dp))
        PingLabel(row.testDelayMillis)
        // Share, edit and delete live in the "more" dialog.
        IconButton(onClick = { actions.more(row.guid, row.profile) }, Modifier.size(40.dp)) {
            Icon(
                painterResource(R.drawable.ic_more_vert_24dp),
                stringResource(R.string.acc_more),
                Modifier
                    .size(22.dp)
                    .rotate(90f)
            )
        }
    }
}

internal suspend fun PagerState.navigateToPageOptimized(
    targetPage: Int,
    animateAdjacentPage: Boolean = true
) {
    if (pageCount <= 0) return
    val target = targetPage.coerceIn(0, pageCount - 1)
    val current = settledPage.coerceIn(0, pageCount - 1)
    if (target == current) return

    if (abs(target - current) == 1 && animateAdjacentPage) {
        animateScrollToPage(target)
    } else {
        scrollToPage(target)
    }
}


// ---------------------------------------------------------------------------------------------
// Server list page: search, add/paste/QR buttons, then one rounded card per group.
// ---------------------------------------------------------------------------------------------

private sealed interface ListEntry {
    val key: String
}

private data class HeaderEntry(
    val group: GroupMapItem,
    val count: Int,
    val expanded: Boolean,
    val hasRows: Boolean
) : ListEntry {
    override val key: String get() = "header:${group.id}"
}

private data class RowEntry(
    val groupId: String,
    val row: ServerRowUiModel,
    val canReorder: Boolean
) : ListEntry {
    override val key: String get() = row.guid
}

private data class FooterEntry(val groupId: String) : ListEntry {
    override val key: String get() = "footer:$groupId"
}

private data class GapEntry(val groupId: String) : ListEntry {
    override val key: String get() = "gap:$groupId"
}

private val CARD_CORNER = 28.dp
private const val LEADING_ITEMS = 2 // search field and button row come before the group entries

@Composable
internal fun ServerGroupsPage(
    groups: List<GroupMapItem>,
    mainViewModel: MainViewModel,
    selectedGuid: String?,
    locateTarget: LocateTarget?,
    searchQuery: String,
    onAction: (MainAction) -> Unit,
    onMenuAction: (MainMoreMenuAction) -> Unit,
    onOpenImportMenu: () -> Unit,
    onSelectServer: (String, String) -> Unit,
    onEditServer: (String, ProfileItem) -> Unit,
    onShareServer: (String, ProfileItem) -> Unit,
    onMoreServer: (String, ProfileItem) -> Unit,
    onRemoveServer: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val cardColor = colors.surfaceContainerLow

    val stateFlows = remember(groups) { groups.map { mainViewModel.serverGroupState(it.id) } }
    val groupStates by remember(stateFlows) { combine(stateFlows) { it.toList() } }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    var collapsed by remember { mutableStateOf(emptySet<String>()) }
    var query by remember { mutableStateOf(searchQuery) }
    LaunchedEffect(searchQuery) { if (query != searchQuery) query = searchQuery }

    val entries = remember(groups, groupStates, collapsed, searchQuery) {
        buildList<ListEntry> {
            // The states arrive a moment after the group list changes; wait until they match.
            if (groupStates.size != groups.size) return@buildList
            groups.forEachIndexed { index, group ->
                val state = groupStates[index]
                if (searchQuery.isNotEmpty() && state.rows.isEmpty()) return@forEachIndexed
                val expanded = group.id !in collapsed
                val canReorder = state.canReorder(group.id, searchQuery)
                add(HeaderEntry(group, state.rows.size, expanded, state.rows.isNotEmpty()))
                if (expanded) {
                    state.rows.forEach { add(RowEntry(group.id, it, canReorder)) }
                    if (state.rows.isNotEmpty()) add(FooterEntry(group.id))
                }
                add(GapEntry(group.id))
            }
        }
    }
    val rowByGuid = remember(entries) { entries.filterIsInstance<RowEntry>().associateBy { it.row.guid } }

    val listState = rememberLazyListState()
    val reorderableState = rememberReorderableLazyListState(listState) { from, to ->
        val a = (from.key as? String)?.let { rowByGuid[it] }
        val b = (to.key as? String)?.let { rowByGuid[it] }
        // Only rows of the same group can swap places.
        if (a != null && b != null && a.groupId == b.groupId && a.canReorder) {
            onAction(MainAction.MoveServer(a.groupId, a.row.guid, b.row.guid))
        }
    }

    if (locateTarget != null) {
        LaunchedEffect(locateTarget, entries) {
            if (locateTarget.groupId in collapsed) {
                collapsed = collapsed - locateTarget.groupId
                return@LaunchedEffect
            }
            val index = entries.indexOfFirst { it.key == locateTarget.serverGuid }
            if (index < 0) return@LaunchedEffect
            listState.scrollToItem(index + LEADING_ITEMS, -listState.layoutInfo.viewportSize.height / 3)
            mainViewModel.onAction(MainAction.LocateHandled(locateTarget))
        }
    }

    val actions = remember(onSelectServer, onEditServer, onShareServer, onMoreServer, onRemoveServer) {
        ServerRowActions(
            select = { guid -> onSelectServer(rowByGuid[guid]?.groupId.orEmpty(), guid) },
            edit = onEditServer,
            share = onShareServer,
            more = onMoreServer,
            remove = onRemoveServer,
        )
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .verticalScrollbar(listState),
        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)
    ) {
        item(key = "search") {
            TextField(
                value = query,
                onValueChange = {
                    query = it
                    onAction(MainAction.Search(it))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                singleLine = true,
                placeholder = { Text(stringResource(R.string.menu_item_search)) },
                leadingIcon = {
                    Icon(painterResource(R.drawable.ic_search_24dp), contentDescription = null)
                },
                shape = RoundedCornerShape(26.dp),
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                    focusedContainerColor = colors.surfaceContainerHigh,
                    unfocusedContainerColor = colors.surfaceContainerHigh
                )
            )
        }
        item(key = "actions") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PageActionButton(
                    modifier = Modifier.weight(1.7f),
                    container = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer,
                    iconRes = R.drawable.ic_add_24dp,
                    label = stringResource(R.string.list_add),
                    description = stringResource(R.string.acc_add),
                    onClick = onOpenImportMenu
                )
                PageActionButton(
                    modifier = Modifier.weight(1.4f),
                    container = colors.surfaceContainerHigh,
                    contentColor = colors.onSurface,
                    iconRes = R.drawable.ic_copy,
                    label = stringResource(R.string.list_paste),
                    description = stringResource(R.string.menu_item_import_config_clipboard),
                    onClick = { onAction(MainAction.ImportClipboard) }
                )
                PageActionButton(
                    modifier = Modifier.weight(0.7f),
                    container = colors.surfaceContainerHigh,
                    contentColor = colors.onSurface,
                    iconRes = R.drawable.ic_scan_24dp,
                    label = null,
                    description = stringResource(R.string.menu_item_import_config_qrcode),
                    onClick = { onAction(MainAction.ImportQRcode) }
                )
            }
        }
        items(entries, key = { it.key }) { entry ->
            when (entry) {
                is HeaderEntry -> GroupHeader(
                    entry = entry,
                    cardColor = cardColor,
                    onToggle = {
                        collapsed = if (entry.group.id in collapsed) collapsed - entry.group.id
                        else collapsed + entry.group.id
                    },
                    onGroupAction = { action ->
                        onAction(MainAction.SelectGroup(entry.group.id))
                        onAction(action)
                    },
                    onGroupMenuAction = { action ->
                        onAction(MainAction.SelectGroup(entry.group.id))
                        onMenuAction(action)
                    }
                )

                is RowEntry -> {
                    val content: @Composable RowScope.() -> Unit = {
                        ServerListItem(
                            row = entry.row,
                            isSelected = entry.row.guid == selectedGuid,
                            doubleColumnDisplay = false,
                            actions = actions
                        )
                    }
                    if (entry.canReorder) {
                        ReorderableItem(reorderableState, key = entry.row.guid) { isDragging ->
                            CardReorderableRow(this, isDragging, cardColor, content)
                        }
                    } else {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .background(cardColor),
                            verticalAlignment = Alignment.CenterVertically,
                            content = content
                        )
                    }
                }

                is FooterEntry -> Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(bottomStart = CARD_CORNER, bottomEnd = CARD_CORNER))
                        .background(cardColor)
                )

                is GapEntry -> Spacer(Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun PageActionButton(
    modifier: Modifier,
    container: Color,
    contentColor: Color,
    iconRes: Int,
    label: String?,
    description: String,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(container)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painterResource(iconRes),
            contentDescription = if (label == null) description else null,
            tint = contentColor,
            modifier = Modifier.size(22.dp)
        )
        if (label != null) {
            Spacer(Modifier.width(8.dp))
            Text(label, color = contentColor, style = MaterialTheme.typography.titleSmall, maxLines = 1)
        }
    }
}

@Composable
private fun CardReorderableRow(
    scope: ReorderableCollectionItemScope,
    isDragging: Boolean,
    cardColor: Color,
    content: @Composable RowScope.() -> Unit
) {
    val elevation by animateDpAsState(if (isDragging) 4.dp else 0.dp, label = "dragElevation")
    Surface(
        color = cardColor,
        shadowElevation = elevation,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(with(scope) { reorderableDragHandle() }),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

@Composable
private fun CircleIconButton(iconRes: Int, description: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painterResource(iconRes),
            contentDescription = description,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun GroupHeader(
    entry: HeaderEntry,
    cardColor: Color,
    onToggle: () -> Unit,
    onGroupAction: (MainAction) -> Unit,
    onGroupMenuAction: (MainMoreMenuAction) -> Unit
) {
    val shape = if (entry.expanded && entry.hasRows) {
        RoundedCornerShape(topStart = CARD_CORNER, topEnd = CARD_CORNER)
    } else {
        RoundedCornerShape(CARD_CORNER)
    }
    var showDeleteMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(shape)
            .background(cardColor)
            .padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onToggle)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = entry.group.remarks,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Icon(
                painterResource(R.drawable.ic_expand_more_24dp),
                contentDescription = null,
                modifier = Modifier
                    .padding(start = 6.dp)
                    .size(22.dp)
                    .rotate(if (entry.expanded) 0f else -90f)
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                entry.count.toString(),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }
        Spacer(Modifier.width(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box {
                CircleIconButton(
                    R.drawable.ic_delete_24dp,
                    stringResource(R.string.title_del_all_config)
                ) { showDeleteMenu = true }
                DropdownMenu(expanded = showDeleteMenu, onDismissRequest = { showDeleteMenu = false }) {
                    listOf(
                        MainMoreMenuAction.DeleteAll,
                        MainMoreMenuAction.DeleteDuplicate,
                        MainMoreMenuAction.DeleteInvalid
                    ).forEach { action ->
                        DropdownMenuItem(
                            text = { Text(stringResource(action.labelRes)) },
                            onClick = {
                                showDeleteMenu = false
                                onGroupMenuAction(action)
                            }
                        )
                    }
                }
            }
            CircleIconButton(
                R.drawable.ic_select_all_24dp,
                stringResource(R.string.title_sort_by_test_results)
            ) { onGroupAction(MainAction.SortByTestResults) }
            CircleIconButton(
                R.drawable.ic_stopwatch_24dp,
                stringResource(R.string.title_real_ping_all_server)
            ) { onGroupAction(MainAction.TestRealAllServers) }
            Box {
                CircleIconButton(
                    R.drawable.ic_settings_24dp,
                    stringResource(R.string.acc_more)
                ) { showMoreMenu = true }
                DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                    MoreMenuContent { action ->
                        showMoreMenu = false
                        onGroupMenuAction(action)
                    }
                }
            }
        }
    }
}

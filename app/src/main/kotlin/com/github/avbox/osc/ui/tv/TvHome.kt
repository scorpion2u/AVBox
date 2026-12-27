package com.github.avbox.osc.ui.tv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.avbox.osc.bean.Movie
import com.github.avbox.osc.ui.components.VodPoster
import com.github.avbox.osc.ui.page.HomePartitionState
import com.github.avbox.osc.ui.page.HomeViewModel
import com.github.avbox.osc.ui.page.dispatchVodCardClick
import com.github.avbox.osc.ui.platform.PlatformToast
import com.github.avbox.shared.ui.resources.*
import org.jetbrains.compose.resources.stringResource

private const val LOAD_MORE_THRESHOLD = 4

/** 电视首页:每个分类一行海报墙。 */
@Composable
internal fun TvHome(vm: HomeViewModel) {
    val context = LocalContext.current
    val currentSource by vm.currentSource.collectAsStateWithLifecycle()
    val sources by vm.sources.collectAsStateWithLifecycle()
    val rec by vm.rec.collectAsStateWithLifecycle()
    val partitions by vm.partitions.collectAsStateWithLifecycle()
    val pageLoading by vm.pageLoading.collectAsStateWithLifecycle()
    val sortLoadFailed by vm.sortLoadFailed.collectAsStateWithLifecycle()
    var showSources by remember { mutableStateOf(false) }

    LaunchedEffect(vm) {
        vm.pageErrorEvents.collect { PlatformToast.show(it, true) }
    }
    LaunchedEffect(vm) {
        vm.actionMessages.collect {
            PlatformToast.show(it)
            vm.refreshPartitions()
        }
    }

    val onVideo: (Movie.Video) -> Unit = { video ->
        context.dispatchVodCardClick(video, onAction = { vm.handleAction(it) })
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "source") {
            TextButton(onClick = { showSources = true }, modifier = Modifier.padding(start = 24.dp)) {
                Text(
                    text = currentSource?.name?.takeIf { it.isNotEmpty() }
                        ?: stringResource(Res.string.home_subscription_source),
                    fontSize = 20.sp,
                )
            }
        }
        if (pageLoading) {
            item(key = "loading") {
                Box(Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }
        if (sortLoadFailed) {
            item(key = "retry") {
                TextButton(onClick = { vm.retrySort() }, modifier = Modifier.padding(start = 24.dp)) {
                    Text(stringResource(Res.string.common_retry), fontSize = 20.sp)
                }
            }
        }
        if (rec.videos.isNotEmpty()) {
            item(key = "rec") {
                TvRow(stringResource(Res.string.tv_recommend), rec.videos, onVideo)
            }
        }
        itemsIndexed(partitions) { _, partition ->
            LaunchedEffect(partition.sort.id, partition.state) {
                if (partition.state == HomePartitionState.Idle) vm.ensureLoaded(partition.sort.id.orEmpty())
            }
            when (partition.state) {
                HomePartitionState.Ready -> TvRow(
                    title = partition.sort.name.orEmpty(),
                    videos = partition.videos,
                    onClick = onVideo,
                    onNearEnd = { vm.loadMorePartition(partition) },
                )
                HomePartitionState.Error -> TextButton(
                    onClick = { vm.retryPartition(partition) },
                    modifier = Modifier.padding(start = 24.dp),
                ) {
                    Text(partition.sort.name.orEmpty() + " · " + stringResource(Res.string.common_retry))
                }
                HomePartitionState.Empty -> Unit
                else -> Text(
                    text = partition.sort.name.orEmpty() + " …",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 32.dp, top = 16.dp, bottom = 16.dp),
                )
            }
        }
    }

    if (showSources) {
        AlertDialog(
            onDismissRequest = { showSources = false },
            title = { Text(stringResource(Res.string.home_subscription_source)) },
            text = {
                LazyColumn {
                    items(sources) { source ->
                        TextButton(
                            onClick = {
                                showSources = false
                                vm.switchSource(source)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(source.name.orEmpty(), fontSize = 18.sp)
                        }
                    }
                }
            },
            confirmButton = {},
        )
    }
}

@Composable
private fun TvRow(
    title: String,
    videos: List<Movie.Video>,
    onClick: (Movie.Video) -> Unit,
    onNearEnd: () -> Unit = {},
) {
    Column {
        Text(
            text = title,
            fontSize = 22.sp,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 32.dp, top = 8.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 32.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            itemsIndexed(videos) { index, video ->
                if (index >= videos.size - LOAD_MORE_THRESHOLD) {
                    LaunchedEffect(videos.size) { onNearEnd() }
                }
                TvPosterCard(video) { onClick(video) }
            }
        }
    }
}

@Composable
private fun TvPosterCard(video: Movie.Video, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    val borderColor = if (focused) MaterialTheme.colorScheme.onSurface else Color.Transparent
    Column(
        modifier = Modifier
            .width(150.dp)
            .scale(if (focused) 1.08f else 1f)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick),
    ) {
        VodPoster(
            name = video.name,
            pic = video.pic,
            year = video.year,
            sourceKey = video.sourceKey,
            tmdbCacheOnly = true,
            altName = video.en,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .border(BorderStroke(3.dp, borderColor), shape)
                .clip(shape),
        )
        Text(
            text = video.name.orEmpty(),
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

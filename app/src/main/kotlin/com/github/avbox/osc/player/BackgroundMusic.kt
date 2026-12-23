package com.github.avbox.osc.player

import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow
import com.github.avbox.osc.bean.VodInfo
import com.github.avbox.osc.data.MusicLibrary
import com.github.avbox.osc.sourcedata.PushUrlParser
import kotlinx.coroutines.flow.MutableStateFlow

/** 离开音乐页后继续播放的状态；迷你播放条据此显示。 */
object BackgroundMusic {

    const val LOCAL_VOD_ID = "local:music"

    private val _active = MutableStateFlow(false)
    val active: StateFlow<Boolean> = _active.asStateFlow()

    /** 一首播完后该播第几首（参数：当前序号、队列长度），null = 停。由音乐页按播放模式给出。 */
    var nextIndex: (Int, Int) -> Int? = { _, _ -> null }

    fun setActive(value: Boolean) {
        _active.value = value
    }

    fun isLocal(sourceKey: String?, vod: VodInfo?): Boolean =
        sourceKey == PushUrlParser.PUSH_FALLBACK && vod?.id == LOCAL_VOD_ID

    fun currentItem(sourceKey: String, vod: VodInfo): MusicLibrary.Item? {
        val series = vod.seriesMap?.get(vod.playFlag)?.getOrNull(vod.playIndex) ?: return null
        return if (isLocal(sourceKey, vod)) {
            MusicLibrary.Item(sourceKey, series.url.orEmpty(), series.name.orEmpty(), local = true)
        } else {
            MusicLibrary.Item(sourceKey, vod.id.orEmpty(), vod.name.orEmpty(), series.name.orEmpty(), vod.pic.orEmpty())
        }
    }
}

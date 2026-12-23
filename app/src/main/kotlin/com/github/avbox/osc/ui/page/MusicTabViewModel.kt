package com.github.avbox.osc.ui.page

import android.content.Context
import android.app.Application
import android.content.ContentUris
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.github.avbox.osc.R
import com.github.avbox.osc.bean.VodInfo
import com.github.avbox.osc.data.MusicLibrary
import com.github.avbox.osc.player.BackgroundMusic
import com.github.avbox.osc.player.PlaybackService
import com.github.avbox.osc.player.PlaybackSession
import com.github.avbox.osc.sourcedata.PushUrlParser
import com.github.avbox.osc.ui.MusicPlayerActivity
import com.github.avbox.osc.util.AppLog
import com.github.avbox.osc.util.LanguageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MiniPlayerSnapshot(val title: String = "", val playing: Boolean = false)

class MusicTabViewModel(application: Application) : AndroidViewModel(application) {

    private val _local = MutableStateFlow<List<MusicLibrary.Item>>(emptyList())
    val local: StateFlow<List<MusicLibrary.Item>> = _local.asStateFlow()

    private val _recent = MutableStateFlow<List<MusicLibrary.Item>>(emptyList())
    val recent: StateFlow<List<MusicLibrary.Item>> = _recent.asStateFlow()

    private val _favorites = MutableStateFlow<List<MusicLibrary.Item>>(emptyList())
    val favorites: StateFlow<List<MusicLibrary.Item>> = _favorites.asStateFlow()

    val miniActive: StateFlow<Boolean> = BackgroundMusic.active

    fun refresh(canReadLocal: Boolean) {
        viewModelScope.launch {
            _recent.value = withContext(Dispatchers.IO) { MusicLibrary.recent() }
            _favorites.value = withContext(Dispatchers.IO) { MusicLibrary.favorites() }
            if (canReadLocal) _local.value = withContext(Dispatchers.IO) { queryLocal() }
        }
    }

    private fun queryLocal(): List<MusicLibrary.Item> = runCatching {
        val base = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val columns = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
        )
        val items = ArrayList<MusicLibrary.Item>()
        getApplication<Application>().contentResolver.query(
            base,
            columns,
            "${MediaStore.Audio.Media.IS_MUSIC} != 0",
            null,
            "${MediaStore.Audio.Media.TITLE} COLLATE LOCALIZED ASC",
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val uri = ContentUris.withAppendedId(base, cursor.getLong(0)).toString()
                val title = cursor.getString(1).orEmpty()
                val artist = cursor.getString(2).orEmpty().takeUnless { it == MediaStore.UNKNOWN_STRING }.orEmpty()
                val name = if (artist.isEmpty()) title else "$title - $artist"
                items.add(MusicLibrary.Item(PushUrlParser.PUSH_FALLBACK, uri, name, local = true))
            }
        }
        items
    }.getOrElse {
        AppLog.e("MusicTabViewModel", it)
        emptyList()
    }

    /** 把这一组本地歌曲作为播放队列，打开音乐页从 [index] 开始播。 */
    fun playLocal(context: Context, items: List<MusicLibrary.Item>, index: Int) {
        val app = getApplication<Application>()
        val flag = LanguageManager.localized(app).getString(R.string.music_local_name)
        val series = items.map { VodInfo.VodSeries(it.name, it.id) }.toMutableList()
        val vod = VodInfo(
            id = BackgroundMusic.LOCAL_VOD_ID,
            name = flag,
            seriesFlags = arrayListOf(VodInfo.VodSeriesFlag(flag)),
            seriesMap = linkedMapOf<String?, MutableList<VodInfo.VodSeries>>(flag to series),
            playFlag = flag,
            playIndex = index,
            sourceKey = PushUrlParser.PUSH_FALLBACK,
        )
        val engine = PlaybackService.engine(app)
        engine.stopBackgroundMusic()
        engine.setData(PlaybackSession(vod, PushUrlParser.PUSH_FALLBACK, false))
        MusicPlayerActivity.start(context, autoPlay = true)
    }

    fun miniSnapshot(): MiniPlayerSnapshot {
        val engine = PlaybackService.peek() ?: return MiniPlayerSnapshot()
        val vod = engine.controller().vod() ?: return MiniPlayerSnapshot()
        val episode = vod.seriesMap?.get(vod.playFlag)?.getOrNull(vod.playIndex)?.name.orEmpty()
        val title = if (BackgroundMusic.isLocal(engine.controller().sourceKey(), vod)) {
            episode
        } else {
            listOf(vod.name.orEmpty(), episode).filter { it.isNotBlank() }.joinToString(" · ")
        }
        return MiniPlayerSnapshot(title, engine.player().isPlaying)
    }

    fun togglePlay() {
        val engine = PlaybackService.peek() ?: return
        if (engine.player().isPlaying) engine.pauseFromMediaSession() else engine.resumeFromMediaSession()
    }

    fun previous() {
        PlaybackService.peek()?.playPrevious()
    }

    fun next() {
        PlaybackService.peek()?.playNext(false)
    }

    fun closeMini() {
        PlaybackService.peek()?.stopBackgroundMusic()
    }
}

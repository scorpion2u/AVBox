package com.github.avbox.osc.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.IOException

/** 「我的」页自定义头像:居中裁成正方形后存为应用私有目录下的一张小图。 */
object BrandAvatar {

    private const val FILE_NAME = "brand_avatar.png"
    private const val SIZE = 256

    fun file(context: Context): File = File(context.filesDir, FILE_NAME)

    fun load(context: Context): Bitmap? =
        file(context).takeIf { it.isFile }?.let { BitmapFactory.decodeFile(it.path) }

    fun save(context: Context, uri: Uri) {
        val source = decode(context, uri)
        val side = minOf(source.width, source.height)
        val square = Bitmap.createBitmap(source, (source.width - side) / 2, (source.height - side) / 2, side, side)
        val scaled = Bitmap.createScaledBitmap(square, SIZE, SIZE, true)
        val temp = File(context.filesDir, "$FILE_NAME.tmp")
        temp.outputStream().use {
            if (!scaled.compress(Bitmap.CompressFormat.PNG, 100, it)) throw IOException("avatar encode failed")
        }
        if (!temp.renameTo(file(context))) throw IOException("avatar save failed")
    }

    fun clear(context: Context) {
        file(context).delete()
    }

    /** 解码时先缩小,避免大图撑爆内存;API 28+ 的 ImageDecoder 会按 EXIF 摆正照片。 */
    private fun decode(context: Context, uri: Uri): Bitmap {
        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val shortSide = minOf(info.size.width, info.size.height)
                decoder.setTargetSampleSize((shortSide / SIZE).coerceAtLeast(1))
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val options = BitmapFactory.Options().apply {
            inSampleSize = (minOf(bounds.outWidth, bounds.outHeight) / SIZE).coerceAtLeast(1)
        }
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw IOException("unreadable image")
    }
}

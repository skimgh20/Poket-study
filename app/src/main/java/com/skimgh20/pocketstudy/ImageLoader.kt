package com.skimgh20.pocketstudy

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.widget.ImageView
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * 인터넷(한국 공식 포켓몬 카드 사이트 CDN, WebP)에서 카드 이미지를 받아 보여 주는 가벼운 로더.
 * - 메모리 LruCache + 디스크 캐시(cacheDir/cardimg)
 * - 한 번 실패하면 한 번 더 시도하고, 그래도 안 되면 카드 뒷면을 보여 준다.
 */
class ImageLoader private constructor(context: Context) {

    private val app: Context = context.applicationContext
    // 카드 그림은 4장씩 동시에 받되, 놀고 있으면 스레드를 닫아 자원을 아깐다.
    private val executor = ThreadPoolExecutor(
        4, 4, 2L, TimeUnit.SECONDS, LinkedBlockingQueue()
    ).apply { allowCoreThreadTimeOut(true) }
    private val main = Handler(Looper.getMainLooper())
    private val dir = File(app.cacheDir, "cardimg").apply { mkdirs() }

    private val memory = object : LruCache<String, Bitmap>(maxCacheKb()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    fun load(
        url: String,
        view: ImageView,
        onResult: ((Boolean) -> Unit)? = null,
        maxSide: Int = GRID_MAX_SIDE
    ) {
        view.tag = url
        val key = "$url@$maxSide"
        val cached = memory.get(key)
        if (cached != null) {
            view.setImageBitmap(cached)
            onResult?.invoke(true)
            return
        }
        view.setImageResource(R.drawable.bg_card_back)
        executor.execute {
            val file = File(dir, md5(url) + ".img")
            var bmp = decode(file, maxSide)
            var attempts = 0
            while (bmp == null && attempts < 2) {
                attempts++
                if (download(url, file)) bmp = decode(file, maxSide)
            }
            val finalBmp = bmp
            main.post {
                if (view.tag != url) return@post
                if (finalBmp != null) {
                    memory.put(key, finalBmp)
                    view.setImageBitmap(finalBmp)
                    onResult?.invoke(true)
                } else {
                    view.setImageResource(R.drawable.bg_card_back)
                    onResult?.invoke(false)
                }
            }
        }
    }

    fun clearMemory() = memory.evictAll()

    private fun download(url: String, target: File): Boolean {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 20000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "PocketStudy/1.0 (family app)")
            }
            if (conn.responseCode != 200) return false
            val tmp = File(target.parentFile, target.name + ".tmp")
            conn.inputStream.use { input ->
                FileOutputStream(tmp).use { out -> input.copyTo(out, 64 * 1024) }
            }
            if (tmp.length() < 1000) {
                tmp.delete()
                return false
            }
            tmp.renameTo(target)
            pruneDisk()
            true
        } catch (e: Exception) {
            false
        } finally {
            conn?.disconnect()
        }
    }

    private fun decode(file: File, maxSide: Int = GRID_MAX_SIDE): Bitmap? {
        if (!file.exists() || file.length() < 1000) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sample = 1
            val longest = maxOf(bounds.outWidth, bounds.outHeight)
            while (longest / (sample * 2) >= maxSide) sample *= 2
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } catch (e: OutOfMemoryError) {
            null
        } catch (e: Exception) {
            null
        }
    }

    private fun md5(s: String): String {
        val d = MessageDigest.getInstance("MD5").digest(s.toByteArray())
        return d.joinToString("") { "%02x".format(it) }
    }

    private fun maxCacheKb(): Int {
        val max = Runtime.getRuntime().maxMemory() / 1024
        return (max / 6).toInt().coerceIn(8 * 1024, 64 * 1024)
    }

    /** 디스크 캐시가 너무 커지면 오래된 파일부터 지운다. (카드 그림 한 장이 200~400KB) */
    private fun pruneDisk() {
        val files = dir.listFiles() ?: return
        var total = files.sumOf { it.length() }
        if (total <= DISK_LIMIT_BYTES) return
        files.sortedBy { it.lastModified() }.forEach { f ->
            if (total <= DISK_LIMIT_BYTES) return@forEach
            total -= f.length()
            f.delete()
        }
    }

    companion object {
        /** 도감 격자·카드팩 줄에 쓰는 크기 */
        const val GRID_MAX_SIDE = 560
        /** 카드 크게 보기(상세)에 쓰는 크기 */
        const val FULL_MAX_SIDE = 1100
        private const val DISK_LIMIT_BYTES = 120L * 1024 * 1024

        @Volatile
        private var instance: ImageLoader? = null

        fun get(context: Context): ImageLoader =
            instance ?: synchronized(this) {
                instance ?: ImageLoader(context).also { instance = it }
            }
    }
}

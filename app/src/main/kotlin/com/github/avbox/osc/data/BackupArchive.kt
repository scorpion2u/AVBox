package com.github.avbox.osc.data

import com.github.avbox.osc.io.FileUtils
import com.github.avbox.osc.util.KV
import com.github.avbox.osc.util.KVKeys
import com.google.gson.Gson
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object BackupArchive {

    private const val SETTINGS_ENTRY = "settings.json"
    private const val DATABASE_ENTRY = "database.db"
    private const val AVATAR_ENTRY = "avatar.png"
    private const val CONFIG_DIR = "config"
    private const val CONFIG_PREFIX = "config/"
    private const val FORMAT = 1
    private const val SQLITE_HEADER = "SQLite format 3"

    private class Settings(val format: Int = 0, val entries: Map<String, String>? = null)

    private fun deviceOnly(key: String): Boolean =
        key.startsWith("boot_") ||
            key.startsWith("webdav_") ||
            key == KVKeys.THUNDER_IMEI ||
            key == KVKeys.THUNDER_MAC ||
            key == KVKeys.LOCAL_SOURCE_TREES

    private fun configDir(): File = File(FileUtils.externalFilesPath(), CONFIG_DIR)

    fun export(output: OutputStream, workDir: File, avatar: File) {
        val database = File(workDir, "backup.db")
        try {
            val hasDatabase = AppDataManager.backup(database)
            val settings = Settings(FORMAT, KV.exportRaw().filterKeys { !deviceOnly(it) })
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry(SETTINGS_ENTRY))
                zip.write(Gson().toJson(settings).toByteArray())
                zip.closeEntry()
                if (hasDatabase) {
                    zip.putNextEntry(ZipEntry(DATABASE_ENTRY))
                    database.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
                writeConfigFiles(zip)
                if (avatar.isFile) {
                    zip.putNextEntry(ZipEntry(AVATAR_ENTRY))
                    avatar.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        } finally {
            database.delete()
        }
    }

    private fun writeConfigFiles(zip: ZipOutputStream) {
        val root = configDir()
        root.walkTopDown().filter { it.isFile }.forEach { file ->
            zip.putNextEntry(ZipEntry(CONFIG_PREFIX + file.relativeTo(root).invariantSeparatorsPath))
            file.inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
        }
    }

    private fun stageConfigFile(zip: ZipInputStream, staging: File, relative: String) {
        val target = File(staging, relative)
        if (!target.canonicalPath.startsWith(staging.canonicalPath + File.separator)) {
            throw IOException("unsafe path in backup")
        }
        target.parentFile?.mkdirs()
        target.outputStream().use { zip.copyTo(it) }
    }

    fun restore(input: InputStream, workDir: File, avatar: File) {
        val database = File(workDir, "restore.db")
        val staging = File(workDir, "restore-config")
        val stagedAvatar = File(workDir, "restore-avatar.png")
        staging.deleteRecursively()
        stagedAvatar.delete()
        try {
            var json: String? = null
            var hasDatabase = false
            ZipInputStream(input).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    when (entry.name) {
                        SETTINGS_ENTRY -> json = zip.readBytes().decodeToString()
                        DATABASE_ENTRY -> {
                            database.outputStream().use { zip.copyTo(it) }
                            hasDatabase = true
                        }
                        AVATAR_ENTRY -> stagedAvatar.outputStream().use { zip.copyTo(it) }
                        else -> if (!entry.isDirectory && entry.name.startsWith(CONFIG_PREFIX)) {
                            stageConfigFile(zip, staging, entry.name.removePrefix(CONFIG_PREFIX))
                        }
                    }
                }
            }
            val settings = Gson().fromJson(json ?: throw IOException("not a backup file"), Settings::class.java)
            val entries = settings?.entries
            if (settings?.format != FORMAT || entries == null) throw IOException("unsupported backup format")
            if (hasDatabase) {
                val header = database.inputStream().use { stream ->
                    ByteArray(SQLITE_HEADER.length).also { stream.read(it) }.decodeToString()
                }
                if (header != SQLITE_HEADER) throw IOException("broken database in backup")
                AppDataManager.restore(database)
            }
            if (staging.isDirectory && !staging.copyRecursively(configDir(), overwrite = true)) {
                throw IOException("could not restore local source files")
            }
            if (stagedAvatar.isFile) stagedAvatar.copyTo(avatar, overwrite = true)
            KV.importRaw(entries, ::deviceOnly)
        } finally {
            database.delete()
            stagedAvatar.delete()
        }
    }
}

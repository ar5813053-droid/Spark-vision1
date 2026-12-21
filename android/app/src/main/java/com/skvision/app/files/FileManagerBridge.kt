package com.skvision.app.files

import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object FileManagerBridge {
    fun listDir(context: Context, path: String?): String {
        val arr = JSONArray()
        try {
            val root = when {
                path.isNullOrBlank() || path == "internal" ->
                    Environment.getExternalStorageDirectory()
                path == "downloads" ->
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                path == "music" ->
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
                path == "pictures" ->
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
                path == "videos" ->
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
                path == "documents" ->
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
                else -> File(path)
            }
            if (!root.exists() || !root.canRead()) {
                return JSONObject().put("ok", false).put("error", "inaccessible").put("path", root.absolutePath).toString()
            }
            val files = root.listFiles()?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
                ?: emptyList()
            files.forEach { f ->
                arr.put(JSONObject().apply {
                    put("name", f.name)
                    put("path", f.absolutePath)
                    put("dir", f.isDirectory)
                    put("size", if (f.isFile) f.length() else 0)
                    put("mtime", f.lastModified())
                    put("ext", f.extension.lowercase())
                })
            }
            return JSONObject().put("ok", true).put("path", root.absolutePath).put("items", arr).toString()
        } catch (e: Exception) {
            return JSONObject().put("ok", false).put("error", e.message ?: "error").toString()
        }
    }

    fun mkdir(path: String, name: String): String {
        return try {
            val dir = File(path, name)
            if (dir.exists()) JSONObject().put("ok", false).put("error", "exists").toString()
            else JSONObject().put("ok", dir.mkdirs()).put("path", dir.absolutePath).toString()
        } catch (e: Exception) {
            JSONObject().put("ok", false).put("error", e.message ?: "error").toString()
        }
    }

    fun rename(path: String, newName: String): String {
        return try {
            val src = File(path)
            val dst = File(src.parentFile, newName)
            if (dst.exists()) JSONObject().put("ok", false).put("error", "exists").toString()
            else JSONObject().put("ok", src.renameTo(dst)).put("path", dst.absolutePath).toString()
        } catch (e: Exception) {
            JSONObject().put("ok", false).put("error", e.message ?: "error").toString()
        }
    }

    fun delete(path: String): String {
        return try {
            val f = File(path)
            val ok = if (f.isDirectory) f.deleteRecursively() else f.delete()
            JSONObject().put("ok", ok).toString()
        } catch (e: Exception) {
            JSONObject().put("ok", false).put("error", e.message ?: "error").toString()
        }
    }

    fun copy(srcPath: String, destDir: String): String {
        return try {
            val src = File(srcPath)
            val dest = File(destDir, src.name)
            if (dest.exists()) return JSONObject().put("ok", false).put("error", "exists").toString()
            src.copyRecursively(dest, overwrite = false)
            JSONObject().put("ok", true).put("path", dest.absolutePath).toString()
        } catch (e: Exception) {
            JSONObject().put("ok", false).put("error", e.message ?: "error").toString()
        }
    }

    fun move(srcPath: String, destDir: String): String {
        val c = copy(srcPath, destDir)
        val j = JSONObject(c)
        if (j.optBoolean("ok")) {
            delete(srcPath)
        }
        return c
    }

    fun props(path: String): String {
        return try {
            val f = File(path)
            JSONObject().apply {
                put("ok", true)
                put("name", f.name)
                put("path", f.absolutePath)
                put("dir", f.isDirectory)
                put("size", if (f.isFile) f.length() else 0)
                put("mtime", f.lastModified())
                put("readable", f.canRead())
                put("writable", f.canWrite())
            }.toString()
        } catch (e: Exception) {
            JSONObject().put("ok", false).put("error", e.message ?: "error").toString()
        }
    }

    fun search(rootPath: String, query: String, limit: Int = 80): String {
        val arr = JSONArray()
        try {
            val root = File(rootPath)
            val q = query.lowercase()
            fun walk(d: File, depth: Int) {
                if (arr.length() >= limit || depth > 6) return
                d.listFiles()?.forEach { f ->
                    if (arr.length() >= limit) return
                    if (f.name.lowercase().contains(q)) {
                        arr.put(JSONObject().apply {
                            put("name", f.name)
                            put("path", f.absolutePath)
                            put("dir", f.isDirectory)
                            put("size", if (f.isFile) f.length() else 0)
                        })
                    }
                    if (f.isDirectory) walk(f, depth + 1)
                }
            }
            if (root.exists()) walk(root, 0)
            return JSONObject().put("ok", true).put("items", arr).toString()
        } catch (e: Exception) {
            return JSONObject().put("ok", false).put("error", e.message ?: "error").toString()
        }
    }
}

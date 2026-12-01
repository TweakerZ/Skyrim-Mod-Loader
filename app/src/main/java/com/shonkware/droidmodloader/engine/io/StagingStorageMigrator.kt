package com.shonkware.droidmodloader.engine.io

import java.io.File

/**
 * Relocates SML's app-private data into the user-chosen staging folder.
 *
 * This runs when a staging folder is first chosen and again whenever the user
 * changes it. The stored mod libraries, profiles, shared state, archive library,
 * simulated deployment target and session logs are moved rather than copied, so
 * a user never loses installed mods or profiles by switching storage locations.
 *
 * The move is intentionally conservative: a destination that already exists is
 * left untouched, and any source that overlaps the destination is skipped.
 */
internal class StagingStorageMigrator(
    private val internalBaseDirProvider: () -> File,
    private val externalBaseDirProvider: () -> File?,
    private val appendLog: (String) -> Unit,
    private val appendError: (String, Throwable?) -> Unit
) {

    fun migrateInto(newRoot: File, previousRoot: File?) {
        val destinationRoot = canonical(newRoot)
        if (destinationRoot == null) {
            appendError("Staging folder is unavailable: ${newRoot.absolutePath}", null)
            return
        }
        destinationRoot.mkdirs()

        val sources = buildList {
            add(internalBaseDirProvider())
            externalBaseDirProvider()?.let(::add)
            previousRoot?.let(::add)
        }.distinct()

        var moved = 0
        for (source in sources) {
            val base = canonical(source) ?: continue
            if (base == destinationRoot) continue
            for (name in STORAGE_ENTRIES) {
                val child = File(base, name)
                if (!child.exists()) continue
                if (movePath(child, File(destinationRoot, name))) moved++
            }
        }

        if (moved > 0) {
            appendLog("Moved $moved storage item(s) into ${destinationRoot.absolutePath}.")
        }
    }

    private fun movePath(source: File, destination: File): Boolean {
        if (!source.exists()) return false
        if (overlaps(source, destination)) {
            appendLog("Skipping ${source.absolutePath}: it overlaps the staging folder.")
            return false
        }
        if (destination.exists()) {
            appendLog(
                "Keeping existing ${destination.absolutePath}; left ${source.absolutePath} untouched."
            )
            return false
        }

        destination.parentFile?.mkdirs()
        if (source.renameTo(destination)) return true

        // renameTo fails across filesystems (app-private storage to shared
        // storage). Fall back to a copy-then-delete, which still preserves data.
        return try {
            if (source.isDirectory) {
                source.copyRecursively(destination, overwrite = false)
                source.deleteRecursively()
            } else {
                source.copyTo(destination, overwrite = false)
                source.delete()
            }
            true
        } catch (failure: Throwable) {
            appendError(
                "Could not move ${source.absolutePath} to ${destination.absolutePath}",
                failure
            )
            false
        }
    }

    private fun overlaps(a: File, b: File): Boolean {
        val left = canonical(a) ?: return false
        val right = canonical(b) ?: return false
        if (left == right) return true
        return isInside(left, right) || isInside(right, left)
    }

    private fun isInside(parent: File, candidate: File): Boolean {
        val parentPath = parent.absolutePath.trimEnd(File.separatorChar)
        return candidate.absolutePath.startsWith("$parentPath${File.separator}")
    }

    private fun canonical(file: File): File? = runCatching { file.canonicalFile }.getOrNull()

    private companion object {
        val STORAGE_ENTRIES = listOf(
            "profiles",
            "mods",
            "operation-history.json",
            "state",
            "downloads",
            "deploy_target",
            "logs"
        )
    }
}

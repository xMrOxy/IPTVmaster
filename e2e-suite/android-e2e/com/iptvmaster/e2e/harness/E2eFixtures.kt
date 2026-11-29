package com.iptvmaster.e2e.harness

import java.io.File
import java.io.InputStream
import java.nio.charset.StandardCharsets

object E2eFixtures {

    val repoRoot: File by lazy { resolveRepoRoot() }

    val fixturesDir: File by lazy { resolveFixturesDir() }

    private fun resolveFixturesDir(): File {
        val explicitProp = System.getProperty("e2e.fixtures.dir")?.takeIf { it.isNotBlank() }
        val explicitEnv = System.getenv("E2E_FIXTURES_DIR")?.takeIf { it.isNotBlank() }
        val explicit = explicitProp ?: explicitEnv
        if (explicit != null) {
            val dir = File(explicit).canonicalFile
            if (dir.isDirectory) return dir
            throw IllegalStateException("Configured E2E fixtures directory does not exist: ${dir.absolutePath}")
        }

        val candidates = mutableListOf<String>()
        var current: File? = File(System.getProperty("user.dir") ?: ".").canonicalFile
        repeat(7) {
            val dir = current ?: return@repeat
            val candidate1 = File(dir, "e2e-suite/fixtures")
            candidates += candidate1.absolutePath
            if (candidate1.isDirectory) return candidate1.canonicalFile

            val candidate2 = File(dir, "fixtures")
            candidates += candidate2.absolutePath
            if (dir.name == "e2e-suite" && candidate2.isDirectory) return candidate2.canonicalFile

            current = dir.parentFile
        }

        throw IllegalStateException(
            "Unable to locate e2e-suite/fixtures directory. Searched: ${candidates.joinToString(", ")}",
        )
    }

    private fun resolveRepoRoot(): File {
        val fDir = fixturesDir
        val e2eSuiteDir = fDir.parentFile
        val parent = e2eSuiteDir?.parentFile
        if (e2eSuiteDir != null && e2eSuiteDir.name == "e2e-suite" && parent != null) {
            return parent.canonicalFile
        }
        var current: File? = File(System.getProperty("user.dir") ?: ".").canonicalFile
        repeat(7) {
            val dir = current ?: return@repeat
            if (File(dir, "e2e-suite/fixtures").isDirectory || File(dir, "settings.gradle.kts").isFile) {
                return dir.canonicalFile
            }
            current = dir.parentFile
        }
        return (e2eSuiteDir?.parentFile ?: fDir).canonicalFile
    }

    fun file(relativePath: String): File {
        val clean = relativePath.trimStart('/')
        val target = File(fixturesDir, clean).canonicalFile
        require(target.isFile) {
            "E2E fixture file not found: ${target.absolutePath} (relative='$relativePath')"
        }
        return target
    }

    fun readText(relativePath: String): String =
        file(relativePath).readText(StandardCharsets.UTF_8)

    fun readBytes(relativePath: String): ByteArray =
        file(relativePath).readBytes()

    fun openStream(relativePath: String): InputStream =
        file(relativePath).inputStream()

    fun xtream(name: String): String =
        readText("xtream/${name.trimStart('/')}")

    fun m3u(name: String): String =
        readText("m3u/${name.trimStart('/')}")

    fun m3uStream(name: String): InputStream =
        openStream("m3u/${name.trimStart('/')}")

    fun xmltvStream(name: String): InputStream =
        openStream("xmltv/${name.trimStart('/')}")

    fun xmltvBytes(name: String): ByteArray =
        readBytes("xmltv/${name.trimStart('/')}")
}

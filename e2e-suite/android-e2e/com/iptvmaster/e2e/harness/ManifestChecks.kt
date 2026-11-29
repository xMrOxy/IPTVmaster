package com.iptvmaster.e2e.harness

import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.charset.StandardCharsets
import javax.xml.parsers.DocumentBuilderFactory

data class ManifestReport(
    val packageName: String,
    val usesCleartextTraffic: Boolean,
    val bannerAttr: String?,
    val permissions: Set<String>,
    val features: Map<String, Boolean?>,
    val launcherCategoriesByActivity: Map<String, Set<String>>,
)

object ManifestChecks {

    private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"

    fun resolveSourceManifest(): File {
        val manifest = File(E2eFixtures.repoRoot, "app/src/main/AndroidManifest.xml").canonicalFile
        require(manifest.isFile) {
            "Source AndroidManifest.xml not found at: ${manifest.absolutePath}"
        }
        return manifest
    }

    fun resolveDebugApk(): File? {
        val apk = File(E2eFixtures.repoRoot, "app/build/outputs/apk/debug/app-debug.apk").canonicalFile
        return apk.takeIf { it.isFile && it.length() > 0L }
    }

    fun resolveApkanalyzer(): File? {
        val sdkCandidates = buildList {
            System.getenv("ANDROID_HOME")?.takeIf { it.isNotBlank() }?.let(::add)
            System.getenv("ANDROID_SDK_ROOT")?.takeIf { it.isNotBlank() }?.let(::add)
            val localProps = File(E2eFixtures.repoRoot, "local.properties")
            if (localProps.isFile) {
                localProps.readLines().firstOrNull { it.startsWith("sdk.dir=") }
                    ?.substringAfter("sdk.dir=")
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?.let(::add)
            }
        }

        for (sdk in sdkCandidates) {
            val bin = File(sdk, "cmdline-tools/latest/bin/apkanalyzer")
            if (bin.isFile && bin.canExecute()) return bin
        }

        val pathDirs = System.getenv("PATH")?.split(File.pathSeparator).orEmpty()
        for (dir in pathDirs) {
            val bin = File(dir, "apkanalyzer")
            if (bin.isFile && bin.canExecute()) return bin
        }
        return null
    }

    fun readCompiledManifestXml(apkFile: File): String {
        require(apkFile.isFile) { "APK file does not exist: ${apkFile.absolutePath}" }
        val apkanalyzer = resolveApkanalyzer()
            ?: throw IllegalStateException("apkanalyzer binary not found in ANDROID_HOME, local.properties, or PATH")

        val process = ProcessBuilder(apkanalyzer.absolutePath, "manifest", "print", apkFile.absolutePath)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.readBytes().toString(StandardCharsets.UTF_8)
        val exit = process.waitFor()
        check(exit == 0) {
            "apkanalyzer manifest print failed (exit=$exit): $output"
        }
        return output
    }

    fun parseManifestXml(xml: String): ManifestReport {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }
        val doc = factory.newDocumentBuilder().parse(ByteArrayInputStream(xml.toByteArray(StandardCharsets.UTF_8)))
        val root = doc.documentElement

        val packageName = root.getAttribute("package")
        val permissions = linkedSetOf<String>()
        val permissionNodes = root.getElementsByTagName("uses-permission")
        for (i in 0 until permissionNodes.length) {
            val elem = permissionNodes.item(i) as? Element ?: continue
            getAndroidAttr(elem, "name")?.let(permissions::add)
        }

        val features = linkedMapOf<String, Boolean?>()
        val featureNodes = root.getElementsByTagName("uses-feature")
        for (i in 0 until featureNodes.length) {
            val elem = featureNodes.item(i) as? Element ?: continue
            val name = getAndroidAttr(elem, "name") ?: continue
            val required = getAndroidAttr(elem, "required")?.toBooleanStrictOrNull()
            features[name] = required
        }

        val appNodes = root.getElementsByTagName("application")
        val appElem = if (appNodes.length > 0) appNodes.item(0) as? Element else null
        val usesCleartext = appElem?.let { getAndroidAttr(it, "usesCleartextTraffic")?.toBooleanStrictOrNull() } ?: false
        val bannerAttr = appElem?.let { getAndroidAttr(it, "banner") }

        val launchersByActivity = linkedMapOf<String, MutableSet<String>>()
        if (appElem != null) {
            for (tag in listOf("activity", "activity-alias")) {
                val actNodes = appElem.getElementsByTagName(tag)
                for (i in 0 until actNodes.length) {
                    val act = actNodes.item(i) as? Element ?: continue
                    val actName = getAndroidAttr(act, "name") ?: "$tag#$i"
                    val filterNodes = act.getElementsByTagName("intent-filter")
                    for (j in 0 until filterNodes.length) {
                        val flt = filterNodes.item(j) as? Element ?: continue
                        val actions = collectNames(flt, "action")
                        if ("android.intent.action.MAIN" in actions) {
                            val categories = collectNames(flt, "category")
                            launchersByActivity.getOrPut(actName) { linkedSetOf() }.addAll(categories)
                        }
                    }
                }
            }
        }

        return ManifestReport(
            packageName = packageName,
            usesCleartextTraffic = usesCleartext,
            bannerAttr = bannerAttr,
            permissions = permissions,
            features = features,
            launcherCategoriesByActivity = launchersByActivity,
        )
    }

    fun assertAdaptiveSingleApkRequirements(report: ManifestReport) {
        check(report.features["android.software.leanback"] == false) {
            "Expected android.software.leanback with android:required=\"false\", got ${report.features["android.software.leanback"]}"
        }
        check(report.features["android.hardware.touchscreen"] == false) {
            "Expected android.hardware.touchscreen with android:required=\"false\", got ${report.features["android.hardware.touchscreen"]}"
        }
        check("android.permission.INTERNET" in report.permissions) {
            "Missing android.permission.INTERNET in manifest permissions: ${report.permissions}"
        }
        check("android.permission.ACCESS_NETWORK_STATE" in report.permissions) {
            "Missing android.permission.ACCESS_NETWORK_STATE in manifest permissions: ${report.permissions}"
        }
        check(report.usesCleartextTraffic) {
            "Expected android:usesCleartextTraffic=\"true\" on <application>"
        }
        val banner = report.bannerAttr
        check(!banner.isNullOrBlank() && (banner.startsWith("@drawable/") || banner.startsWith("@ref/0x"))) {
            "Expected non-blank android:banner (@drawable/... or @ref/0x...) on <application>, got '$banner'"
        }
        val allMainCategories = report.launcherCategoriesByActivity.values.flatten().toSet()
        check("android.intent.category.LAUNCHER" in allMainCategories) {
            "Missing MAIN + android.intent.category.LAUNCHER intent-filter: ${report.launcherCategoriesByActivity}"
        }
        check("android.intent.category.LEANBACK_LAUNCHER" in allMainCategories) {
            "Missing MAIN + android.intent.category.LEANBACK_LAUNCHER intent-filter: ${report.launcherCategoriesByActivity}"
        }
    }

    private fun collectNames(parent: Element, tag: String): Set<String> {
        val result = linkedSetOf<String>()
        val nodes = parent.getElementsByTagName(tag)
        for (i in 0 until nodes.length) {
            val elem = nodes.item(i) as? Element ?: continue
            getAndroidAttr(elem, "name")?.let(result::add)
        }
        return result
    }

    private fun getAndroidAttr(elem: Element, localName: String): String? {
        if (elem.hasAttributeNS(ANDROID_NS, localName)) {
            return elem.getAttributeNS(ANDROID_NS, localName)
        }
        if (elem.hasAttribute("android:$localName")) {
            return elem.getAttribute("android:$localName")
        }
        return null
    }
}

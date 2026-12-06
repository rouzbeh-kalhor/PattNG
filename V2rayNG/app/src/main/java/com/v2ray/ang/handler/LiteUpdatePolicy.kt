package com.v2ray.ang.handler

import com.v2ray.ang.dto.GitHubRelease

internal object LiteUpdatePolicy {
    const val REPOSITORY = "rouzbeh-kalhor/PattNG"
    const val RELEASES = "https://api.github.com/repos/$REPOSITORY/releases?per_page=100"
    const val NO_RELEASE = "no_lite_release"
    private const val TAG_PREFIX = "aether-lite-v"
    private val versionPattern = Regex("""(\d{1,5})\.(\d{1,5})\.(\d{1,5})""")

    data class Version(val major: Int, val minor: Int, val patch: Int) : Comparable<Version> {
        override fun compareTo(other: Version): Int =
            compareValuesBy(this, other, Version::major, Version::minor, Version::patch)
        override fun toString(): String = "$major.$minor.$patch"
    }

    data class Candidate(val version: Version, val notes: String, val url: String)

    fun version(name: String): Version? {
        val match = versionPattern.matchEntire(name.removeSuffix("-lite-review")) ?: return null
        return Version(match.groupValues[1].toInt(), match.groupValues[2].toInt(), match.groupValues[3].toInt())
    }

    fun assetUrl(version: Version): String =
        "https://github.com/$REPOSITORY/releases/download/$TAG_PREFIX$version/AetherLite_${version}-lite-review_arm64-v8a.apk"

    fun versionOfUrl(url: String): Version? {
        val prefix = "https://github.com/$REPOSITORY/releases/download/$TAG_PREFIX"
        if (!url.startsWith(prefix)) return null
        val parsed = version(url.removePrefix(prefix).substringBefore('/')) ?: return null
        return parsed.takeIf { url == assetUrl(it) }
    }

    fun newest(releases: List<GitHubRelease>): Candidate? = releases.mapNotNull { release ->
        if (!release.tagName.startsWith(TAG_PREFIX)) return@mapNotNull null
        val version = version(release.tagName.removePrefix(TAG_PREFIX)) ?: return@mapNotNull null
        if (release.tagName != "$TAG_PREFIX$version") return@mapNotNull null
        val url = assetUrl(version)
        val name = url.substringAfterLast('/')
        val asset = release.assets.singleOrNull { it.name == name && it.browserDownloadUrl == url }
            ?: return@mapNotNull null
        Candidate(version, release.body.orEmpty(), asset.browserDownloadUrl)
    }.maxByOrNull { it.version }
}

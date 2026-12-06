package com.v2ray.ang.handler

import com.v2ray.ang.dto.GitHubRelease
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class LiteUpdatePolicyTest {
    private fun release(version: String): GitHubRelease {
        val parsed = checkNotNull(LiteUpdatePolicy.version(version))
        val url = LiteUpdatePolicy.assetUrl(parsed)
        return GitHubRelease("aether-lite-v$version", "Review", listOf(GitHubRelease.Asset(url.substringAfterLast('/'), url)), true)
    }

    @Test fun onlyDedicatedExactReleaseAndArm64Apk() {
        val old = release("0.2.2")
        val newer = release("0.2.10")
        val upstream = newer.copy(tagName = "v99.0.0")
        val wrongRepo = newer.copy(assets = newer.assets.map { it.copy(browserDownloadUrl = it.browserDownloadUrl.replace("rouzbeh-kalhor", "other")) })
        val wrongAbi = newer.copy(assets = newer.assets.map { it.copy(name = it.name.replace("arm64-v8a", "x86")) })
        assertEquals(LiteUpdatePolicy.version("0.2.10"), LiteUpdatePolicy.newest(listOf(old, upstream, wrongRepo, wrongAbi, newer))?.version)
        assertNull(LiteUpdatePolicy.newest(listOf(upstream, wrongRepo, wrongAbi)))
        assertTrue(checkNotNull(LiteUpdatePolicy.version("0.2.10")) > checkNotNull(LiteUpdatePolicy.version("0.2.2-lite-review")))
    }

    @Test fun exactDownloadUrlRejectsOtherOriginsOrQueries() {
        val version = checkNotNull(LiteUpdatePolicy.version("0.2.3"))
        val url = LiteUpdatePolicy.assetUrl(version)
        assertEquals(version, LiteUpdatePolicy.versionOfUrl(url))
        assertNull(LiteUpdatePolicy.versionOfUrl(url.replace("https:", "http:")))
        assertNull(LiteUpdatePolicy.versionOfUrl(url + "?other"))
        assertNull(LiteUpdatePolicy.versionOfUrl(url.replace("github.com", "github.com.example")))
        assertNull(LiteUpdatePolicy.version("2.4.5-unknown"))
    }
}

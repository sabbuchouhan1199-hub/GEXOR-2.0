package com.gexor.runtime.updates

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateReleaseTest {
    private val asset = JSONObject().put("name", "GEXOR-Update.apk")
        .put("browser_download_url", "https://github.com/sabbuchouhan1199-hub/GEXOR-2.0/releases/download/build-115/GEXOR-Update.apk")
        .put("digest", "sha256:" + "a".repeat(64)).put("size", 12345)
    private fun release() = JSONObject().put("tag_name", "build-115")
        .put("assets", JSONArray().put(JSONObject().put("name", "SHA256SUMS")).put(asset))

    private fun candidate(build: Long, pre: Boolean, draft: Boolean = false): JSONObject =
        JSONObject().put("tag_name", "build-$build").put("prerelease", pre).put("draft", draft)
            .put("assets", JSONArray().put(JSONObject()
                .put("name", "GEXOR-Update.apk")
                .put("browser_download_url", "https://github.com/sabbuchouhan1199-hub/GEXOR-2.0/releases/download/build-$build/GEXOR-Update.apk")
                .put("digest", "sha256:" + "a".repeat(64)).put("size", 12345)))

    @Test fun developmentChoosesHighestValidBuildAndIgnoresDrafts() {
        val selected = parseRelease(selectDevelopmentRelease(JSONArray()
            .put(candidate(120, true)).put(candidate(119, false))
            .put(candidate(122, true, true)).put(JSONObject())))
        assertEquals(120L, selected.build)
        assertTrue(selected.development)
    }

    @Test fun newerVerifiedReleaseSupersedesDevelopmentCandidate() {
        val selected = parseRelease(selectDevelopmentRelease(JSONArray()
            .put(candidate(120, true)).put(candidate(121, false))))
        assertEquals(121L, selected.build)
        assertFalse(selected.development)
    }

    @Test fun developmentCacheExpiresSooner() {
        assertTrue(cacheIsFresh(59_999L, true))
        assertFalse(cacheIsFresh(60_000L, true))
        assertTrue(cacheIsFresh(60_000L))
    }

    @Test fun readsBuildFromReleaseWithExtraAssets() {
        assertEquals(115L, parseRelease(release()).build)
    }
    @Test(expected = IllegalArgumentException::class) fun rejectsUnexpectedApkUrl() {
        asset.put("browser_download_url", "https://example.org/app.apk")
        parseRelease(release())
    }
    @Test(expected = IllegalArgumentException::class) fun rejectsMissingHashValue() {
        asset.put("digest", "")
        parseRelease(release())
    }
}

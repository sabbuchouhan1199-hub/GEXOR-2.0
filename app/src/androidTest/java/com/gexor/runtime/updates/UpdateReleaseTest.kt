package com.gexor.runtime.updates

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class UpdateReleaseTest {
    private val asset = JSONObject().put("name", "GEXOR-Update.apk")
        .put("browser_download_url", "https://github.com/sabbuchouhan1199-hub/GEXOR-2.0/releases/download/build-115/GEXOR-Update.apk")
        .put("digest", "sha256:" + "a".repeat(64)).put("size", 12345)
    private fun release() = JSONObject().put("tag_name", "build-115")
        .put("assets", JSONArray().put(JSONObject().put("name", "SHA256SUMS")).put(asset))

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

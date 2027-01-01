// Unit tests for FilterRules verifying App Preview blocking, safe host exclusions, and custom allow overrides.
package com.example

import android.net.Uri
import com.example.data.model.AppSettings
import com.example.data.model.RuleType
import com.example.data.network.FilterRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FilterRulesTest {

    @Test
    fun `blocks run app preview when toggle enabled`() {
        val settings = AppSettings(blockAppPreview = true, blockAdsAndTrackers = false)
        val uri = Uri.parse("https://ais-dev-demo-123.europe-west2.run.app/assets/index.js")
        val verdict = FilterRules.evaluate(uri, settings, emptyMap())
        assertNotNull(verdict)
        assertEquals(true, verdict?.shouldBlock)
        assertEquals("App Preview", verdict?.category)
    }

    @Test
    fun `blocks usercontent goog preview iframe when toggle enabled`() {
        val settings = AppSettings(blockAppPreview = true, blockAdsAndTrackers = false)
        val uri = Uri.parse("https://sandbox.scf.usercontent.goog/preview/frame")
        val verdict = FilterRules.evaluate(uri, settings, emptyMap())
        assertNotNull(verdict)
        assertEquals("App Preview", verdict?.category)
    }

    @Test
    fun `allows preview hosts when toggle disabled`() {
        val settings = AppSettings(blockAppPreview = false, blockAdsAndTrackers = false)
        val uri = Uri.parse("https://ais-dev-demo-123.europe-west2.run.app/")
        assertNull(FilterRules.evaluate(uri, settings, emptyMap()))
    }

    @Test
    fun `never blocks ai studio or googleusercontent avatars when preview disabled`() {
        val settings = AppSettings(blockAppPreview = true, blockAdsAndTrackers = false)
        assertNull(FilterRules.evaluate(Uri.parse("https://aistudio.google.com/apps"), settings, emptyMap()))
        assertNull(FilterRules.evaluate(Uri.parse("https://lh3.googleusercontent.com/a/avatar"), settings, emptyMap()))
    }

    @Test
    fun `custom allow rule overrides preview blocking`() {
        val settings = AppSettings(blockAppPreview = true, blockAdsAndTrackers = false)
        val uri = Uri.parse("https://ais-dev-demo-123.europe-west2.run.app/")
        val rules = mapOf("ais-dev-demo-123.europe-west2.run.app" to RuleType.ALLOW)
        assertNull(FilterRules.evaluate(uri, settings, rules))
    }
}

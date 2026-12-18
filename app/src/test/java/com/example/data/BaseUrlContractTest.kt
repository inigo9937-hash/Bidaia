package com.example.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The web app URL currently lives in two places (a Kotlin constant used as a default value and a
 * string resource kept for configuration). This test fails as soon as they drift apart.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BaseUrlContractTest {

  private val context: Context = ApplicationProvider.getApplicationContext()

  @Test
  fun `string resource and repository constant are identical`() {
    assertEquals(context.getString(R.string.base_url), SyncPreferencesRepository.BASE_MATEMATIKAK_URL)
  }

  @Test
  fun `base url is https and ends with a slash`() {
    val baseUrl = SyncPreferencesRepository.BASE_MATEMATIKAK_URL

    assertTrue(baseUrl.startsWith("https://"))
    assertTrue(baseUrl.endsWith("/"))
  }

  @Test
  fun `sync preferences use safe defaults`() {
    val defaults = SyncPreferences()

    assertEquals(0L, defaults.lastSyncedMillis)
    assertTrue(defaults.autoRefreshOnLaunch)
    assertEquals(SyncPreferencesRepository.BASE_MATEMATIKAK_URL, defaults.lastVisitedUrl)
    assertFalse(defaults.lastVisitedUrl.isBlank())
  }
}

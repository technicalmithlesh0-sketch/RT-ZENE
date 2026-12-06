package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.auth.KeyAuthManager
import com.example.data.PrefsManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("RT ZENE", appName)
  }

  @Test
  fun `local key auth validates generated keys and rejects invalid ones`() {
    val generated = KeyAuthManager.generateLocalAccessKey()
    assertTrue(KeyAuthManager.verifyKey(generated).valid)
    assertFalse(KeyAuthManager.verifyKey("RTZ-0000-0000-0000").valid)
    assertFalse(KeyAuthManager.verifyKey("BAD-FORMAT").valid)
  }

  @Test
  fun `prefs manager persists crosshair and session state`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = PrefsManager(context)
    val key = KeyAuthManager.generateLocalAccessKey()

    prefs.saveAuthenticatedSession(key)
    prefs.setCrosshairSizeDp(30)
    prefs.setFovEnabled(true)

    assertTrue(prefs.isVipAuthenticated)
    assertEquals(key, prefs.activatedKey)
    assertEquals(30, prefs.crosshairSizeDp)
    assertTrue(prefs.isFovEnabled)

    prefs.clearSession()
    assertFalse(prefs.isVipAuthenticated)
  }
}

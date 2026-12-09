package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.LocaleHelper
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read localized app name for English and Telugu`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val enContext = LocaleHelper.localizedContext(baseContext, LocaleHelper.LANG_ENGLISH)
        val teContext = LocaleHelper.localizedContext(baseContext, LocaleHelper.LANG_TELUGU)

        assertEquals("Naa Dukaan", enContext.getString(R.string.app_name))
        assertEquals("నా దుకాణ్", teContext.getString(R.string.app_name))
    }
}

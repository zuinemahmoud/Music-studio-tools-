package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.StudioPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StudioLanguageRobolectricTest {

    @Test
    fun languagePreferencePersistsFrenchAndEnglish() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = StudioPreferences(context)

        prefs.setAppLanguage(AppLanguage.EN)
        assertEquals(AppLanguage.EN, prefs.prefsFlow.first().appLanguage)

        prefs.setAppLanguage(AppLanguage.FR)
        assertEquals(AppLanguage.FR, prefs.prefsFlow.first().appLanguage)
    }
}

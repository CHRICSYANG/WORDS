package com.vocabtrainer.app

import android.os.Looper
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vocabtrainer.app.data.AppDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class StartupSmokeTest {

    @Test
    fun homeScreenLaunchesLoadsWordsAndOpensDatabase() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                shadowOf(Looper.getMainLooper()).idle()
                assertFalse(activity.isFinishing)

                val viewModel = ViewModelProvider(activity)[VocabViewModel::class.java]
                val deadline = System.currentTimeMillis() + 5_000
                while (viewModel.wordsLoading.value && System.currentTimeMillis() < deadline) {
                    Thread.sleep(20)
                    shadowOf(Looper.getMainLooper()).idle()
                }
                assertFalse("词库应在启动后异步加载完成", viewModel.wordsLoading.value)
                assertEquals(40, viewModel.units.value.size)
                assertEquals(2221, viewModel.totalWords)
            }
        }

        val db = AppDatabase.get(ApplicationProvider.getApplicationContext())
        val rows = runBlocking { db.reviewDao().observeAll().first() }
        assertTrue(rows.isEmpty())
    }
}

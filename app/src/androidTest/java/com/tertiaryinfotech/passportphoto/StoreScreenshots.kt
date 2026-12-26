package com.tertiaryinfotech.passportphoto

import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Raw captures for store/assets/_gen/render_screenshots.py, with drawn portraits, never a real
 * person's photo. Run on a 1080x2400 emulator.
 */
@RunWith(AndroidJUnit4::class)
class StoreScreenshots {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun shot(name: String) {
        ui.waitForIdle()
        Thread.sleep(700)
        val image = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        File(ui.activity.getExternalFilesDir(null), "store-$name.png").outputStream()
            .use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun text(label: String) = ui.onNodeWithText(label)

    @Test fun capture() {
        val model = ViewModelProvider(ui.activity)[AppModel::class.java]
        val session = model.createSession
        ui.runOnUiThread {
            model.deleteAll()
            session.clear()
            model.setDefaultCountry(PhotoSpec.SINGAPORE)
            model.settings.appearance = Appearance.LIGHT
            model.settings.keepPhotos = true
        }
        shot("home")
        text("Singapore").performClick()
        shot("countries")
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)

        with(PhotoSpec) {
            for (spec in listOf(SCHENGEN, CANADA, AUSTRALIA, UNITED_KINGDOM, UNITED_STATES, SINGAPORE)) {
                ui.runOnUiThread { session.clear(); session.choose(spec); session.start(drawnPortrait()) }
                ui.waitUntil(60_000) { !session.isProcessing }
            }
        }
        text("Photo").performClick()
        shot("photos")
        text("Create").performClick()
        text("Crop, Filters & Background").performScrollTo().performClick()
        shot("crop")
        text("Filters").performClick()
        text("Bright").performClick()
        shot("filters")
        ui.onNodeWithContentDescription("Cancel").performClick()
        text("4×6 print").performScrollTo().performClick()
        text("6").performScrollTo().performClick()
        ui.onNodeWithContentDescription("4 by 6 inch print with 6 passport photos").performScrollTo()
        shot("sheet")
        text("Settings").performClick()
        shot("settings")
        ui.runOnUiThread { model.deleteAll() }
    }
}

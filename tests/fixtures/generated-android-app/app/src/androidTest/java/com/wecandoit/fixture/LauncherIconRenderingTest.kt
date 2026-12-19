package com.wecandoit.fixture

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class LauncherIconRenderingTest {
    @Test
    fun rendersPackagedIconAtSmallSizes() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val drawable = context.packageManager.getApplicationIcon(context.packageName)
        val output = File(context.getExternalFilesDir(null), "icon-review").apply { mkdirs() }
        for (dp in listOf(32, 40, 48)) {
            val px = (dp * context.resources.displayMetrics.density).toInt()
            val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
            drawable.setBounds(0, 0, px, px)
            drawable.draw(Canvas(bitmap))
            assertTrue("Icon at ${dp}dp must contain visible pixels", bitmap.allPixelsVisible())
            File(output, "icon-${dp}dp.png").outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
        assertTrue(output.listFiles()?.count { it.extension == "png" } == 3)
    }

    private fun Bitmap.allPixelsVisible(): Boolean {
        for (y in 0 until height) for (x in 0 until width) {
            if (android.graphics.Color.alpha(getPixel(x, y)) > 0) return true
        }
        return false
    }
}

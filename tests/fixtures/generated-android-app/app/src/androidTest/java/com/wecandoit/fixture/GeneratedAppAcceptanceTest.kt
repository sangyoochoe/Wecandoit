package com.wecandoit.fixture

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GeneratedAppAcceptanceTest {
    @Test
    fun testAddTodoUpdatesListAndCount() {
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        device.pressHome()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: error("Launcher activity missing")
        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.startActivity(intent)
        device.waitForIdle()

        val input = device.findObject(By.res("com.wecandoit.fixture", "todo_input"))
            ?: error("Todo input not found")
        input.text = "CI 인수 테스트"
        device.findObject(By.res("com.wecandoit.fixture", "add_button"))?.click()
            ?: error("Add button not found")
        device.waitForIdle()

        assertTrue("New todo must appear in the visible list", device.hasObject(By.text("CI 인수 테스트")))
        assertTrue("Todo count must increment", device.hasObject(By.text("할 일 1개")))
        assertFalse("Empty state must disappear", device.hasObject(By.text("등록된 할 일이 없습니다")))
    }
}

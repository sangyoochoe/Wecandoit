package ai.storyteller.craftanything

import android.content.ClipboardManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppErrorLogUiTest {
    @Test fun diagnosticsScreenCanRecordRefreshCopyAndClear() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val device = UiDevice.getInstance(instrumentation)
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)!!
            .addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK or android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)

        assertTrue("app did not launch; package=${context.packageName}", device.wait(Until.hasObject(By.text("오류 기록")), 30_000))
        device.findObject(By.text("오류 기록")).click()
        assertTrue("diagnostics screen did not open", device.wait(Until.hasObject(By.text("테스트 오류 기록 추가")), 5_000))

        device.findObject(By.text("테스트 오류 기록 추가")).click()
        assertTrue("test log was not displayed", device.wait(Until.hasObject(By.textContains("사용자가 요청한 오류 기록 테스트")), 5_000))
        assertTrue(device.hasObject(By.textContains("진단 화면 테스트 예외")))

        device.findObject(By.text("오류 로그 복사")).click()
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = clipboard.primaryClip
        assertNotNull("clipboard should contain exported log text", clip)
        assertTrue(clip!!.getItemAt(0).coerceToText(context).toString().contains("사용자가 요청한 오류 기록 테스트"))

        device.findObject(By.text("기록 삭제")).click()
        assertTrue("empty state should be shown after clear", device.wait(Until.hasObject(By.text("아직 기록된 오류가 없습니다.")), 5_000))
    }
}

package ai.storyteller.craftanything

import android.content.Context
import android.net.Uri
import org.json.JSONObject

/** On-device REA: selected APK bytes stay on this Android device and go to the bundled Rust/JNI parser. */
internal object ReaAndroidBridge {
    fun analyze(context: Context, apk: Uri): String {
        val bytes = context.contentResolver.openInputStream(apk).use { input ->
            requireNotNull(input) { "선택한 APK를 읽을 수 없습니다." }
            val out = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                total += n
                require(total <= 64L * 1024 * 1024) { "온디바이스 분석은 APK 64MiB까지 지원합니다." }
                out.write(buffer, 0, n)
            }
            out.toByteArray()
        }
        val response = JSONObject(NativeBridge.nativeAnalyzeAndroid("selected.apk", bytes))
        require(response.optBoolean("ok")) {
            response.optString("error").ifBlank { "기기 내 REA 정적 분석에 실패했습니다." }
        }
        return response.toString(2).take(120000)
    }
}

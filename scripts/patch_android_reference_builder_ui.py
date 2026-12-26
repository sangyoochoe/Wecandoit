#!/usr/bin/env python3
"""Apply the WECANDOG reference builder layout to the extracted Android project."""
from pathlib import Path
p = Path("craft-anything-android/app/src/main/java/ai/storyteller/craftanything/ProjectBuilder.kt")
s = p.read_text(encoding="utf-8")
# Move the existing real Study→Build→Check handler beside the prompt, rather than adding a dead mock button.
button_start = s.index('        Button(enabled = !busy && request.isNotBlank(), onClick = {')
button_end = s.index('        OutlinedButton(enabled = !busy && store.exists()', button_start)
generation_button = s[button_start:button_end]
s = s[:button_start] + s[button_end:]
generation_button = generation_button.replace('① Study → Build → Check → Refine 실행', 'AI 앱 만들기')
anchor = '    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {\n'
if anchor not in s:
    raise SystemExit("ProjectBuilderScreen root Column not found")
hero = r'''    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color(0xFF080A07)),
            border = androidx.compose.foundation.BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0xFFB7FF00))
        ) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("WECANDOG", color = androidx.compose.ui.graphics.Color(0xFFF5F5F2),
                    style = MaterialTheme.typography.headlineMedium)
                Text("YOU DREAM. AI BUILDS.", color = androidx.compose.ui.graphics.Color(0xFFB7FF00),
                    style = MaterialTheme.typography.labelMedium)
                WecandogBuildAnimation("wecandog/WECANDOG_01_LOADING.gif")
                Text("AI가 앱을 만들고 있어요.", color = androidx.compose.ui.graphics.Color(0xFFF5F5F2),
                    style = MaterialTheme.typography.titleLarge)
                val planDone = busy || count > 0
                val codeDone = count > 0
                val buildDone = remoteApk != null
                WecandogProgressStep("기획 분석", planDone, "요청사항과 앱 구조를 분석합니다")
                WecandogProgressStep("코드 생성", codeDone, "화면과 기능을 구현합니다")
                WecandogProgressStep("앱 빌드", buildDone, "실제 Android 빌드 결과를 확인합니다")
                if (busy || remoteBuildBusy) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = androidx.compose.ui.graphics.Color(0xFFB7FF00),
                        trackColor = androidx.compose.ui.graphics.Color(0xFF252A22)
                    )
                    Text(stage, color = androidx.compose.ui.graphics.Color(0xFFA6AAA0),
                        style = MaterialTheme.typography.bodySmall)
                } else {
                    Text(if (remoteApk != null) "빌드 검증 완료" else "만들고 싶은 앱을 설명해 주세요",
                        color = androidx.compose.ui.graphics.Color(0xFFA6AAA0), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        OutlinedTextField(
            value = request,
            onValueChange = { request = it },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
            maxLines = 4,
            shape = RoundedCornerShape(22.dp),
            label = { Text("어떤 앱을 만들어 드릴까요?") },
            placeholder = { Text("예: 운동 기록 앱을 만들어 줘. 로그인과 통계 화면도 필요해.") },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = androidx.compose.ui.graphics.Color(0xFFB7FF00),
                cursorColor = androidx.compose.ui.graphics.Color(0xFFB7FF00)
            )
        )
        """ + generation_button + """
        Text("제작 옵션과 고급 도구", color = androidx.compose.ui.graphics.Color(0xFFB7FF00),
            style = MaterialTheme.typography.labelLarge)
'''
s = s.replace(anchor, hero.replace('""" + generation_button + """', generation_button), 1)
# Remove redundant title and duplicate request field while preserving the existing full workflow.
s = s.replace('''        Text("앱 만들기", style = MaterialTheme.typography.headlineSmall)
        Text("분석한 APK의 구조와 기능을 참고해 새 앱을 만들거나 개선합니다. 분석 근거와 새로 원하는 기능을 구분하며 원본 APK는 실행하거나 수정하지 않습니다.", style = MaterialTheme.typography.bodySmall)
''', '', 1)
s = s.replace('''        OutlinedTextField(request, { request = it }, Modifier.fillMaxWidth(), minLines = 3, label = { Text("예: 비슷한 앱 만들기, 다크 모드 추가, 로그인 개선, 디자인 현대화") })
''', '', 1)
# Progress checklist uses actual milestones, never invents a numeric percentage.
progress = r'''
@Composable
private fun WecandogProgressStep(label: String, complete: Boolean, detail: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(if (complete) "✓" else "○",
            color = if (complete) androidx.compose.ui.graphics.Color(0xFFB7FF00)
                    else androidx.compose.ui.graphics.Color(0xFF7D8775),
            style = MaterialTheme.typography.titleMedium)
        Column(Modifier.weight(1f)) {
            Text(label, color = androidx.compose.ui.graphics.Color(0xFFF5F5F2),
                style = MaterialTheme.typography.bodyMedium)
            Text(detail, color = androidx.compose.ui.graphics.Color(0xFFA6AAA0),
                style = MaterialTheme.typography.labelSmall)
        }
    }
}
'''
if "private fun WecandogProgressStep(" not in s:
    s = s.replace("@Composable\nprivate fun WecandogBuildAnimation(", progress + "\n@Composable\nprivate fun WecandogBuildAnimation(", 1)
# Add the foundation scroll imports required by the reference layout.
if "import androidx.compose.foundation.verticalScroll" not in s:
    s = s.replace("package ai.storyteller.craftanything\n", "package ai.storyteller.craftanything\nimport androidx.compose.foundation.verticalScroll\nimport androidx.compose.foundation.rememberScrollState\n", 1)
p.write_text(s, encoding="utf-8")
print("Reference-style WECANDOG builder hero and real milestone checklist applied.")

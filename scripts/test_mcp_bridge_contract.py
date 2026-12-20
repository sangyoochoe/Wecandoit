from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
BUILD = (ROOT / "host/mcp-bridge/build.gradle.kts").read_text(encoding="utf-8")
MAIN = (ROOT / "host/mcp-bridge/src/main/kotlin/ai/storyteller/wecandoit/mcpbridge/Main.kt").read_text(encoding="utf-8")
POLICY = (ROOT / "host/mcp-bridge/src/main/kotlin/ai/storyteller/wecandoit/mcpbridge/ToolPolicy.kt").read_text(encoding="utf-8")
README = (ROOT / "host/mcp-bridge/README.md").read_text(encoding="utf-8")
ANDROID_CLIENT = (ROOT / "scripts/McpBridgeClient.kt").read_text(encoding="utf-8")
PROJECT_BUILDER = (ROOT / "scripts/ProjectBuilder.kt").read_text(encoding="utf-8")
ANDROID_PATCH = (ROOT / "scripts/patch_android_project_builder.py").read_text(encoding="utf-8")
WORKFLOW = (ROOT / ".github/workflows/android.yml").read_text(encoding="utf-8")


class McpBridgeContractTests(unittest.TestCase):
    def test_uses_official_kotlin_sdk_streamable_http_client(self):
        self.assertIn('io.modelcontextprotocol:kotlin-sdk-client:0.16.0', BUILD)
        self.assertIn('StreamableHttpClientTransport', MAIN)
        self.assertIn('client.connect(transport)', MAIN)
        self.assertIn('client.listTools()', MAIN)
        self.assertIn('client.callTool(name = name', MAIN)

    def test_bridge_is_a_separate_host_service(self):
        self.assertIn('host/mcp-bridge', WORKFLOW)
        self.assertIn('Build and test host MCP bridge', WORKFLOW)
        self.assertIn('not packaged into the Android APK', README)

    def test_tools_are_deny_by_default_and_write_calls_need_approval(self):
        self.assertIn('MCP_ALLOWED_TOOLS', POLICY)
        self.assertIn('MCP_WRITE_TOOLS', POLICY)
        self.assertIn('WECANDOIT_APPROVAL_TOKEN', POLICY)
        self.assertIn('config.policy.mayInvoke(name, approval)', MAIN)
        self.assertIn('HttpStatusCode.Forbidden', MAIN)

    def test_android_project_builder_calls_the_host_bridge_explicitly(self):
        self.assertIn("McpBridgeClient.kt", ANDROID_PATCH)
        self.assertIn("mcpBridgeClient.listTools", PROJECT_BUILDER)
        self.assertIn("mcpBridgeClient.callTool", PROJECT_BUILDER)
        self.assertIn("선택한 MCP 도구 실행", PROJECT_BUILDER)
        self.assertIn("MCP 도구 결과: $mcpToolName", PROJECT_BUILDER)
        self.assertIn("이 결과를 Study 참고자료에 추가", PROJECT_BUILDER)
        self.assertIn("WECANDOIT_API_TOKEN", README)
        self.assertIn('setRequestProperty("Authorization", "Bearer $apiToken")', ANDROID_CLIENT)
        self.assertIn("WECANDOIT_APPROVAL_TOKEN", README)
        self.assertNotIn("SharedPreferences", ANDROID_CLIENT)

    def test_service_auth_and_transport_security_are_explicit(self):
        self.assertIn('WECANDOIT_API_TOKEN', MAIN)
        self.assertIn('constantTimeEquals(expected)', MAIN)
        self.assertIn('MCP_SERVER_URL must use HTTPS', MAIN)
        self.assertIn('WECANDOIT_API_TOKEN', README)
        self.assertIn('Place the service behind a TLS reverse proxy', README)


if __name__ == "__main__":
    unittest.main(verbosity=2)

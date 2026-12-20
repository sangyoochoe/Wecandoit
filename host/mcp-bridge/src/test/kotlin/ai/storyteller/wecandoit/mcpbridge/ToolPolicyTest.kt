package ai.storyteller.wecandoit.mcpbridge

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith

class ToolPolicyTest {
    @Test
    fun deniesToolsUnlessExplicitlyAllowlisted() {
        val policy = ToolPolicy.fromEnvironment(emptyMap())
        assertFalse(policy.mayInvoke("filesystem.read", null))
    }

    @Test
    fun allowsReadOnlyToolAfterExplicitAllowlisting() {
        val policy = ToolPolicy.fromEnvironment(mapOf("MCP_ALLOWED_TOOLS" to "filesystem.read"))
        assertTrue(policy.mayInvoke("filesystem.read", null))
        assertFalse(policy.mayInvoke("filesystem.write", null))
    }

    @Test
    fun writeToolRequiresSeparateApprovalToken() {
        val policy = ToolPolicy.fromEnvironment(
            mapOf(
                "MCP_ALLOWED_TOOLS" to "filesystem.read,filesystem.write",
                "MCP_WRITE_TOOLS" to "filesystem.write",
                "WE CANDOIT_APPROVAL_TOKEN" to "one-time-approval-secret"
            )
        )
        assertFalse(policy.mayInvoke("filesystem.write", null))
        assertFalse(policy.mayInvoke("filesystem.write", "wrong-token"))
        assertTrue(policy.mayInvoke("filesystem.write", "one-time-approval-secret"))
        assertTrue(policy.mayInvoke("filesystem.read", null))
    }

    @Test
    fun writeToolsMustAlsoBeAllowlisted() {
        assertFailsWith<IllegalArgumentException> {
            ToolPolicy.fromEnvironment(
                mapOf("MCP_ALLOWED_TOOLS" to "filesystem.read", "MCP_WRITE_TOOLS" to "filesystem.write")
            )
        }
    }
}

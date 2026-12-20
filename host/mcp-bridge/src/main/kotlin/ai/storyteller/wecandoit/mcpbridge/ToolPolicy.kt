package ai.storyteller.wecandoit.mcpbridge

import java.security.MessageDigest

internal class ToolPolicy(
    private val allowedTools: Set<String>,
    private val writeTools: Set<String>,
    private val approvalToken: String
) {
    fun isAllowed(name: String): Boolean = name in allowedTools

    fun requiresApproval(name: String): Boolean = name in writeTools

    fun mayInvoke(name: String, suppliedApproval: String?): Boolean {
        if (!isAllowed(name)) return false
        if (!requiresApproval(name)) return true
        if (approvalToken.isBlank() || suppliedApproval.isNullOrBlank()) return false
        return MessageDigest.isEqual(
            approvalToken.toByteArray(Charsets.UTF_8),
            suppliedApproval.toByteArray(Charsets.UTF_8)
        )
    }

    companion object {
        fun fromEnvironment(env: Map<String, String>): ToolPolicy {
            fun names(key: String) = env[key].orEmpty()
                .split(',')
                .map(String::trim)
                .filter(String::isNotEmpty)
                .toSet()
            val allowed = names("MCP_ALLOWED_TOOLS")
            val writes = names("MCP_WRITE_TOOLS")
            require(writes.all { it in allowed }) {
                "MCP_WRITE_TOOLS must be a subset of MCP_ALLOWED_TOOLS"
            }
            val approval = env["WECANDOIT_APPROVAL_TOKEN"].orEmpty()
            require(writes.isEmpty() || approval.length >= 24) {
                "WECANDOIT_APPROVAL_TOKEN must contain at least 24 characters when write tools are enabled"
            }
            return ToolPolicy(allowed, writes, approval)
        }
    }
}

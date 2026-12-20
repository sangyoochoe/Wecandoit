plugins {
    kotlin("jvm") version "2.4.21"
    kotlin("plugin.serialization") version "2.4.21"
    application
}

group = "ai.storyteller.wecandoit"
version = "0.1.0"

kotlin { jvmToolchain(17) }

dependencies {
    implementation("io.modelcontextprotocol:kotlin-sdk-client:0.16.0")
    implementation("io.ktor:ktor-client-cio:3.6.1")
    implementation("io.ktor:ktor-client-sse:3.6.1")
    implementation("io.ktor:ktor-server-netty:3.6.1")
    implementation("io.ktor:ktor-server-core:3.6.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.12.0")

    testImplementation(kotlin("test-junit5"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.14.4")
}

tasks.test { useJUnitPlatform() }

application { mainClass.set("ai.storyteller.wecandoit.mcpbridge.MainKt") }

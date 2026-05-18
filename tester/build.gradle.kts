plugins {
    kotlin("jvm") version "1.9.25"
    id("com.github.johnrengelman.shadow") version "8.1.1"
    application
}

group = "com.kor"
version = "1.0"

application {
    mainClass.set("MainKt")
}

val ktorVersion = "2.3.12"

repositories {
    mavenCentral()
}

dependencies {
    implementation("io.ktor:ktor-client-core:$ktorVersion")
    implementation("io.ktor:ktor-client-cio:$ktorVersion")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.1")
}

tasks.shadowJar {
    archiveClassifier.set("")
    mergeServiceFiles()
}

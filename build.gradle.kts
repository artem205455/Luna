plugins {
    kotlin("jvm") version "2.2.20"
}

group = "dev.luna"
version = "1.0.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

sourceSets {
    create("probe")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    "probeCompileOnly"("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")

    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

kotlin {
    jvmToolchain(21)
}

tasks.jar {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    project.configurations.runtimeClasspath.get()
        .filter { it.name.startsWith("kotlin-stdlib") }
        .forEach { from(zipTree(it)) }
}

tasks.register<Jar>("probeJar") {
    group = "build"
    description = "Builds the test-only probe plugin used by the smoke test"
    archiveFileName.set("LunaSmokeProbe.jar")
    from(sourceSets["probe"].output)
    dependsOn("probeClasses")
}

tasks.processResources {
    val props = mapOf("version" to project.version)
    inputs.properties(props)
    filteringCharset = "UTF-8"
    filesMatching("plugin.yml") {
        expand(props)
    }
}

tasks.test {
    useJUnitPlatform()
}

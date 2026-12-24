plugins {
    java
}

group = "vigie"
version = "1.0.1"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://repo.playeranalytics.net/releases") {
        content { includeModule("com.djrapitops", "plan-api") }
    }
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.3.build.277-stable")
    compileOnly("com.djrapitops:plan-api:5.9-R1.5")
    testImplementation("com.djrapitops:plan-api:5.9-R1.5")
    testImplementation("io.papermc.paper:paper-api:26.3.build.277-stable")
    // the version Paper ships with
    testImplementation("org.xerial:sqlite-jdbc:3.49.1.0")
    testImplementation("org.junit.jupiter:junit-jupiter:5.12.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(25)
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = 25
}

tasks.processResources {
    val props = mapOf("version" to project.version)
    inputs.properties(props)
    filesMatching("paper-plugin.yml") { expand(props) }
}

tasks.test {
    useJUnitPlatform()
}

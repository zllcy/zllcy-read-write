// 供 Android Gradle 工程直接复用同一份核心源码（通过 include(":core") projectDir = file("../core")）；桌面端仍由 Maven 构建。
plugins {
    `java-library`
}

group = "com.zllcy"

val rootPom = file("../pom.xml")
val appVersion = if (rootPom.isFile) {
    Regex("<version>([^<]+)</version>").find(rootPom.readText())?.groupValues?.get(1) ?: "dev"
} else {
    "dev"
}
version = appVersion

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(17)
    options.encoding = "UTF-8"
}

dependencies {
    implementation("org.jsoup:jsoup:1.19.1")
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
}

tasks.test {
    useJUnitPlatform()
}

tasks.processResources {
    filteringCharset = "UTF-8"
    // 版本号也参与资源过滤，声明为任务输入，避免修改 pom.xml 后仍复用旧的过滤结果。
    inputs.property("appVersion", version.toString())
    filesMatching("com/zllcy/readwrite/version.properties") {
        expand("project" to mapOf("version" to project.version))
    }
}

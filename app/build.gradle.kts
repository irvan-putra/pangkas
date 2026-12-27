plugins {
    id("com.android.application") version "8.5.2"
    id("org.jetbrains.kotlin.android") version "2.0.20"
    id("jacoco")
}

android {
    namespace = "com.vanipy.pangkas"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.vanipy.pangkas"
        // Android 11 is where all-files access exists at all, and it is the whole app.
        minSdk = 30
        targetSdk = 35
        versionCode = 2
        versionName = "0.2.0"
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        debug {
            // Every class the app ships is measured by the Robolectric tests: they run
            // the framework views and the provider on the JVM, so there is no second
            // half to run on an emulator and nothing to exclude from the figure.
            enableUnitTestCoverage = true
        }
    }

    lint {
        // English only, by his rule for his own apps: translation warnings do not apply here.
        disable += setOf("SetTextI18n")
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.maxHeapSize = "640m"
            it.maxParallelForks = 1
            // Use Google's Maven Central mirror for Robolectric's runtime framework download.
            it.systemProperty("robolectric.dependency.repo.id", "central-mirror")
            it.systemProperty(
                "robolectric.dependency.repo.url",
                "https://maven-central.storage-download.googleapis.com/maven2",
            )
            // A bundle built from resolved artifacts lets tests run without a network.
            val bundle = project.findProperty("robolectricBundleDir") as String?
            if (bundle != null) {
                it.systemProperty(
                    "robolectric.dependency.dir",
                    rootProject.file(bundle).absolutePath,
                )
            }
            // Robolectric defines the app's classes in its own sandbox classloader, which reports
            // no source location; without this every class a Robolectric test exercises is measured
            // as if it never ran. jdk.internal.* is out because the JDK's loader is not our code.
            it.extensions.configure<org.gradle.testing.jacoco.plugins.JacocoTaskExtension> {
                setIncludeNoLocationClasses(true)
                setExcludes(listOf("jdk.internal.*"))
            }
        }
    }
}

kotlin {
    jvmToolchain(17)
}

// No runtime dependencies on purpose: the app is framework views and java.io only, so the
// APK stays small on a phone that is short of space. Tests bring their own.
dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
}

jacoco {
    toolVersion = "0.8.12"
}

// The tooling comes from cacah, our fork of JaCoCo, pinned to the tag v0.8.17-cacah.9 so the
// version a measurement came from can be read back later. It differs from upstream only in three
// filters for bytecode the Kotlin and Compose compilers write and no call site can reach; nothing
// of ours is excluded. https://github.com/irvan-putra/cacah
//
// The agent stays on upstream. Filtering happens when the report is built, in core and report; the
// agent only records probes and applies no filter. The agent cacah publishes on JitPack does not
// instrument this app's own classes - the exec comes back with the library classes and none of
// com.vanipy - so pinning it empties the measurement while the build stays green.
configurations.configureEach {
    if (name.startsWith("jacoco")) {
        resolutionStrategy.eachDependency {
            if (requested.group == "org.jacoco" && requested.name != "org.jacoco.agent") {
                useTarget("com.github.irvan-putra.cacah:${requested.name}:v0.8.17-cacah.9")
            }
        }
    }
}

// Every class the app ships, and nothing excluded.
val appClasses = fileTree(layout.buildDirectory.dir("tmp/kotlin-classes/debug")) {
    include("com/vanipy/pangkas/**")
    exclude("**/BuildConfig.class", "**/R.class", "**/R$*.class")
}

val coverageData = fileTree(layout.buildDirectory) {
    include("outputs/unit_test_code_coverage/**/testDebugUnitTest.exec")
}

// The check runs as its own task and coverageGate wraps it, because Gradle skips a
// verification that has no execution data (NO-SOURCE) - a silent pass, which is exactly
// what this gate exists to prevent.
tasks.register<org.gradle.testing.jacoco.tasks.JacocoCoverageVerification>("coverageVerify") {
    dependsOn("testDebugUnitTest")
    classDirectories.setFrom(appClasses)
    sourceDirectories.setFrom(files("src/main/java", "src/main/kotlin"))
    executionData.setFrom(coverageData)
    outputs.upToDateWhen { false }
    outputs.cacheIf { false }
    violationRules {
        rule {
            listOf("INSTRUCTION", "LINE", "BRANCH", "METHOD").forEach { name ->
                limit {
                    counter = name
                    value = "COVEREDRATIO"
                    minimum = "1.0".toBigDecimal()
                }
            }
        }
    }
}

tasks.register("coverageReportAll") {
    dependsOn("coverageVerify")
}

tasks.register<org.gradle.testing.jacoco.tasks.JacocoReport>("coverageFigure") {
    dependsOn("testDebugUnitTest")
    classDirectories.setFrom(appClasses)
    sourceDirectories.setFrom(files("src/main/java", "src/main/kotlin"))
    executionData.setFrom(coverageData)
    reports {
        xml.required.set(true)
        xml.outputLocation.set(layout.buildDirectory.file("reports/jacoco/coverageFigure/coverageFigure.xml"))
    }
    outputs.upToDateWhen { false }
    doLast {
        val file = layout.buildDirectory.file("reports/jacoco/coverageFigure/coverageFigure.xml").get().asFile
        if (!file.exists()) {
            logger.lifecycle("coverage: the gate wrote no report")
            return@doLast
        }
        val factory = javax.xml.parsers.DocumentBuilderFactory.newInstance()
        factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
        val counters = factory.newDocumentBuilder().parse(file).getElementsByTagName("counter")
        val wanted = listOf("INSTRUCTION", "LINE", "BRANCH", "METHOD")
        val parts = mutableListOf<String>()
        for (i in 0 until counters.length) {
            val el = counters.item(i)
            if (el.parentNode.nodeName != "report") continue
            val type = el.attributes.getNamedItem("type").nodeValue
            if (type !in wanted) continue
            val missed = el.attributes.getNamedItem("missed").nodeValue.toInt()
            val covered = el.attributes.getNamedItem("covered").nodeValue.toInt()
            val total = missed + covered
            val pct = if (total == 0) 100.0 else 100.0 * covered / total
            parts.add(String.format("%s %d/%d %.2f%%", type, covered, total, pct))
        }
        logger.lifecycle("coverage: " + parts.joinToString(", "))
    }
}

// The gate: fails when there is no coverage data at all, and fails when any measure is
// short of every class covered. It prints the figure either way, so a verdict never
// arrives without a number.
tasks.register("coverageGate") {
    dependsOn("coverageFigure")
    doFirst {
        if (coverageData.files.isEmpty()) {
            throw GradleException("coverage: no execution data; the tests wrote no coverage to measure")
        }
    }
    finalizedBy("coverageVerify")
}

import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.w3c.dom.Element
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

plugins {
    id("com.android.test")
}

android {
    namespace = "org.calltrack.benchmark"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig {
        minSdk = 37
        targetSdk = 37
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    targetProjectPath = ":app"
    experimentalProperties["android.experimental.self-instrumenting"] = true
    buildTypes {
        create("benchmark") {
            isDebuggable = true
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}
androidComponents {
    beforeVariants { it.enable = it.buildType == "benchmark" }
}
// The tested APK already contains its runtime; this configuration selects the APK itself.
configurations.matching { it.name == "benchmarkTestedApks" }.configureEach {
    isTransitive = false
}
kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
        allWarningsAsErrors.set(true)
    }
}
dependencies {
    implementation(libs.androidx.benchmark)
    implementation(libs.androidx.test.junit)
    implementation(libs.androidx.test.runner)
    implementation(libs.androidx.uiautomator)
}

// AGP can exit successfully with zero tests when a device disconnects during installation.
val connectedResults = layout.buildDirectory.dir("outputs/androidTest-results/connected/benchmark")
tasks.register("verifyBenchmark") {
    group = "verification"
    description = "Run and verify all six benchmark cases on one Android 17 device."
    dependsOn("connectedBenchmarkAndroidTest")
    inputs.files(connectedResults.map { it.asFileTree.matching { include("TEST-*.xml") } })
    doLast {
        val reports = inputs.files.files
        check(reports.size == 1) { "Expected one connected device's JUnit report, found ${reports.size}" }
        val parser = DocumentBuilderFactory.newDefaultInstance().apply {
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "")
            setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "")
        }
        val result = parser.newDocumentBuilder().parse(reports.single()).documentElement
        val expected = listOf("coldStart", "importHistoryScroll", "historicalPreview").flatMap { method ->
            listOf(false, true).map { profile -> "$method[withBaselineProfile=$profile]" }
        }.toSet()
        val cases = result.getElementsByTagName("testcase")
        val actual = (0 until cases.length).map { index ->
            val item = cases.item(index) as Element
            check(item.getAttribute("classname") == "org.calltrack.benchmark.CallTrackBenchmark")
            item.getAttribute("name")
        }
        val problems = listOf("failures", "errors", "skipped").associateWith(result::getAttribute)
        check(problems.values.all { it == "0" } && actual.size == expected.size && actual.toSet() == expected) {
            "Expected six passing benchmark cases. Found ${actual.size}, $problems. " +
                "Missing: ${expected - actual.toSet()}"
        }
        logger.lifecycle("Verified six passing Android 17 benchmark cases.")
    }
}

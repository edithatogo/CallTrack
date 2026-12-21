import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    alias(libs.plugins.ksp)
    alias(libs.plugins.protobuf)
    alias(libs.plugins.hilt)
    alias(libs.plugins.roborazzi)
}

val developmentRelease = providers.gradleProperty("calltrackDevelopmentRelease").orNull == "true"
val strictVersions = providers.gradleProperty("strictVersions").orNull == "true"
val workManagerFork = project(":workmanager-fork")
evaluationDependsOn(workManagerFork.path)
val patchedWorkManager = files(
    workManagerFork.layout.buildDirectory.file("patched/work-runtime-2.12.0-calltrack1.aar"),
).builtBy(workManagerFork.tasks.named("patchWorkManager"))

// WorkManager's released reconciliation resets unrelated jobs. Fail closed on
// an upgrade until the upstream correction and the complete graph are requalified.
check(libs.versions.work.get() == "2.12.0") { "Requalify the WorkManager source fork before upgrading" }
configurations.configureEach {
    resolutionStrategy.dependencySubstitution {
        substitute(module("androidx.work:work-runtime")).using(project(":workmanager-fork"))
    }
}

// The force is needed only for Kotlin 2.5. The explicit CodeQL-only 2.4.21
// profile must retain the previously qualified Hilt processor dependency graph.
if (libs.versions.kotlin.get() == "2.5.0") {
    configurations.matching { it.name.startsWith("hiltAnnotationProcessor") }.configureEach {
        resolutionStrategy.force("org.jetbrains.kotlin:kotlin-metadata-jvm:${libs.versions.kotlin.get()}")
    }
}

android {
    namespace = "com.markobl.calllogsync"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    buildFeatures { compose = true }

    defaultConfig {
        applicationId = "org.calltrack.community.dev"
        minSdk = 37
        targetSdk = 37
        versionCode = 14
        versionName = "0.1.0-dev"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        create("pilot") {
            initWith(getByName("release"))
            applicationIdSuffix = ".pilot"
            versionNameSuffix = "-pilot"
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            matchingFallbacks += "release"
        }
        create("benchmark") {
            initWith(getByName("release"))
            applicationIdSuffix = ".benchmark"
            val optimized = providers.gradleProperty("optimizedBenchmark").orNull == "true"
            isMinifyEnabled = optimized
            isShrinkResources = optimized
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }
    if (!developmentRelease) {
        sourceSets.named("release") { res.directories.add("src/community/res") }
    }
    sourceSets.named("androidTest") { assets.directories.add("schemas") }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    testOptions.unitTests.isIncludeAndroidResources = true
    lint {
        abortOnError = true
        warningsAsErrors = true
        checkAllWarnings = true
        checkDependencies = true
        error += setOf("ComposeM2Api", "ComposeModifierMissing", "ComposeUnstableCollections")
        // Android lint also reports newly released Gradle wrappers under this AGP freshness ID.
        val versionChecks = setOf("NewerVersionAvailable", "GradleDependency", "AndroidGradlePluginVersion")
        if (strictVersions) error += versionChecks else disable += versionChecks
    }
}

androidComponents {
    // Keep the pilot update sequence independent of release and test packages.
    onVariants(selector().withBuildType("pilot")) { variant ->
        variant.outputs.forEach { output ->
            output.versionCode.set(16)
            output.versionName.set("0.1.0-pilot.16")
        }
    }
    if (!developmentRelease) {
        onVariants(selector().withBuildType("release")) { variant ->
            variant.applicationId.set("io.github.edithatogo.calltrack")
            variant.outputs.forEach { output ->
                output.versionCode.set(1)
                output.versionName.set("0.1.0")
            }
        }
    }
}

val robolectricSdk = configurations.create("robolectricSdk") {
    isCanBeConsumed = false
    isTransitive = false
}
val prepareRobolectricSdk = tasks.register<Sync>("prepareRobolectricSdk") {
    from(robolectricSdk)
    into(layout.buildDirectory.dir("robolectric-sdk"))
}

roborazzi {
    outputDir.set(file("src/test/screenshots"))
}

val architectureSources = rootProject.fileTree(rootProject.projectDir) {
    include("**/*.kt", "**/*.java", "**/res/layout*/**/*.xml")
    exclude("**/.*/**", "**/build/**", "**/node_modules/**", "**/target/**")
}
tasks.withType<Test>().configureEach {
    dependsOn(prepareRobolectricSdk)
    // Robolectric loads Android's native graphics runtime in the test JVM.
    jvmArgs("--enable-native-access=ALL-UNNAMED")
    // Protobuf probes Unsafe on JDK 25 and uses its safe implementation when access is denied.
    jvmArgs("--sun-misc-unsafe-memory-access=deny")
    systemProperty("robolectric.offline", "true")
    systemProperty("robolectric.dependency.dir", layout.buildDirectory.dir("robolectric-sdk").get().asFile)
    systemProperty("calltrack.repository", rootProject.projectDir)
    inputs.files(architectureSources).withPathSensitivity(PathSensitivity.RELATIVE)
}

dependencies {
    // Nimbus references optional XC20P and shaded Gson annotations. Resolve their ABI for R8.
    // Local backups allow only A256GCM. Neither library belongs in the installed runtime.
    for (variant in listOf("pilotCompileOnly", "benchmarkCompileOnly")) {
        add(variant, "com.google.crypto.tink:tink:1.23.0") { isTransitive = false }
        add(variant, "com.google.errorprone:error_prone_annotations:2.52.0") { isTransitive = false }
    }
    robolectricSdk(libs.robolectric.sdk)
    constraints {
        // The analysis compiler may differ, but every packaged APK must use the
        // production standard library audited in the release runtime inventory.
        if (libs.versions.kotlin.get() == "2.4.21") {
            runtimeOnly("org.jetbrains.kotlin:kotlin-stdlib:2.5.0") {
                because("Retain the audited runtime when using the CodeQL analysis compiler")
            }
        }
        ksp("com.google.guava:guava:33.8.0-jre")
        implementation(libs.androidx.lifecycle.runtime) {
            because("Keep the qualified Lifecycle family for Activity, Compose and WorkManager")
        }
        implementation(libs.androidx.tracing)
        implementation(libs.androidx.window)
        implementation("androidx.datastore:datastore-preferences:${libs.versions.datastore.get()}")
        implementation("androidx.work:work-runtime-ktx:${libs.versions.work.get()}")
        androidTestImplementation(libs.androidx.test.rules)
        androidTestImplementation("com.google.android.material:material:1.14.0") {
            because("The accessibility checker uses the supported Material Views release")
        }
        androidTestImplementation("com.google.guava:guava:33.8.0-android")
    }
    implementation(enforcedPlatform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.adaptive.navigation)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.datastore)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.hilt.compose)
    implementation(libs.androidx.lifecycle.compose)
    implementation(libs.androidx.lifecycle.navigation)
    implementation(libs.androidx.navigation.runtime)
    implementation(libs.androidx.navigation.ui)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.sqlite)
    implementation(libs.androidx.window.core)
    implementation(libs.androidx.work)
    // Keep WorkManager's Room 2 runtime and its diagnostic on the same qualified version.
    // The application's own database uses Room 3.
    implementation(libs.androidx.workmanager.room.runtime)
    implementation(patchedWorkManager)
    implementation(libs.hilt.android)
    implementation(libs.nimbus.jose)
    implementation(libs.protobuf.lite)
    ksp(libs.androidx.room.compiler)
    ksp(libs.hilt.compiler)
    lintChecks(libs.slack.compose.lints)

    testImplementation(libs.junit)
    testImplementation(libs.kotlin.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.konsist)
    testImplementation(libs.javaparser)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.androidx.compose.test.junit)
    androidTestImplementation(enforcedPlatform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.test.junit)
    // The isolated WorkManager 2.12.0 diagnostic needs the production Room 2 ABI.
    androidTestImplementation(libs.androidx.workmanager.room.runtime)
    androidTestImplementation(libs.androidx.test.espresso)
    androidTestImplementation(libs.androidx.compose.test.junit)
    androidTestImplementation(libs.androidx.compose.test.accessibility)
    debugImplementation(libs.androidx.compose.test.manifest)
}

protobuf {
    protoc { artifact = libs.protoc.get().toString() }
    generateProtoTasks {
        all().configureEach { builtins { maybeCreate("java").option("lite") } }
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
        allWarningsAsErrors.set(true)
    }
}
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.addAll(listOf("-Xlint:deprecation", "-Werror"))
}

ksp {
    arg("room.schemaLocation", file("schemas").absolutePath)
}

// A new module must have a reviewed licence before its attribution can be generated.
val releaseModules = providers.provider { configurations.getByName("releaseRuntimeClasspath") }.map { config ->
    config.incoming.artifactView {
        componentFilter { it is org.gradle.api.artifacts.component.ModuleComponentIdentifier }
    }.artifacts.resolvedArtifacts.map { artifacts ->
        artifacts.map { item ->
            val id = item.id.componentIdentifier as org.gradle.api.artifacts.component.ModuleComponentIdentifier
            "${id.group}:${id.module}:${id.version}"
        }.distinct().sorted()
    }
}.flatMap { it }
val runtimeNotice = layout.projectDirectory.file("src/main/assets/open_source/THIRD_PARTY_NOTICES.md")
val declarations = rootProject.layout.projectDirectory.file("qualification/release/runtime-licences.tsv")
fun registerAttribution(name: String, generate: Boolean) = tasks.register(name) {
    inputs.property("runtime", releaseModules)
    inputs.file(declarations)
    if (!generate) inputs.file(runtimeNotice)
    doLast {
        val licences = declarations.asFile.readLines().associate {
            it.substringBefore('\t') to it.substringAfter('\t')
        }
        val rows = releaseModules.get().joinToString("\n") { id ->
            "| $id | ${licences.getValue(id)} |"
        }
        check(releaseModules.get().size == licences.size && releaseModules.get().isNotEmpty()) {
            "Unreviewed or missing runtime attribution"
        }
        val original = runtimeNotice.asFile.readText()
        val header = "| Runtime coordinate | Licence declaration |\n|---|---|\n"
        val footer = "\n\n## Modified project and assets"
        check(header in original && footer in original)
        val rendered = original.substringBefore(header) + header + rows + footer + original.substringAfter(footer)
        if (generate) runtimeNotice.asFile.writeText(rendered)
        else check(rendered == original) { "Runtime attribution drift. Inspect releaseRuntimeClasspath and generateRuntimeAttribution." }
    }
}
registerAttribution("generateRuntimeAttribution", true)
val verifyRuntimeAttribution = registerAttribution("verifyRuntimeAttribution", false)
tasks.matching { it.name in setOf("preReleaseBuild", "prePilotBuild", "preBenchmarkBuild") }
    .configureEach { dependsOn(verifyRuntimeAttribution) }

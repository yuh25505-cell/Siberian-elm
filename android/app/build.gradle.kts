plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

val buildNumber = (System.getenv("VERSION_CODE") ?: "1").toInt()

android {
    namespace = "com.baiyu.phone"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.baiyu.phone"
        minSdk = 26
        targetSdk = 35
        versionCode = buildNumber
        versionName = "5.60.$buildNumber"
    }

    signingConfigs {
        create("release") {
            val path = System.getenv("KEYSTORE_PATH")
            if (path != null) {
                storeFile = file(path)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
}

/** 打包时把网页版的头像框清单带进安装包，内置头像框从这里读。 */
abstract class CopyFramesTask : DefaultTask() {
    @get:InputFile
    abstract val source: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun run() {
        source.get().asFile.copyTo(outputDir.get().file("avatar-frames.js").asFile, overwrite = true)
    }
}

/** 打包时从网页版里摘出塔罗牌组带进安装包。删网页版之前要先把它挪进 assets。 */
abstract class CopyTarotTask : DefaultTask() {
    @get:InputFile
    abstract val source: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun run() {
        val deck = source.get().asFile.readText().substringAfter("const TAROT_DECK").substringBefore("];")
        outputDir.get().file("tarot.js").asFile.writeText(deck)
    }
}

androidComponents {
    onVariants { variant ->
        val copy = tasks.register<CopyFramesTask>("copy${variant.name}Frames") {
            source.set(rootProject.layout.projectDirectory.file("../avatar-frames.js"))
        }
        variant.sources.assets?.addGeneratedSourceDirectory(copy, CopyFramesTask::outputDir)
        val tarot = tasks.register<CopyTarotTask>("copy${variant.name}Tarot") {
            source.set(rootProject.layout.projectDirectory.file("../index.html"))
        }
        variant.sources.assets?.addGeneratedSourceDirectory(tarot, CopyTarotTask::outputDir)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.4")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    implementation("androidx.room:room-paging:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    implementation("androidx.paging:paging-compose:3.3.2")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.coil-kt:coil-gif:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}

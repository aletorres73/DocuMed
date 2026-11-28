plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.google.services)
    alias(libs.plugins.firebase.crashlytics)
}

android {
    namespace = "com.example.documed"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.example.documed"
        minSdk = 30
        targetSdk = 36
        versionCode = 1
        versionName = "1.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("debug")
        }
    }



    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            output.outputFileName.set("DocuMed-v${android.defaultConfig.versionName}.apk")
        }
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    // Navigation & Hilt
    implementation(libs.androidx.navigation.compose)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    // Firebase BOM & Services
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.storage)
    implementation(libs.firebase.functions)
    implementation(libs.androidx.browser)
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.crashlytics)

    // Image loading
    implementation(libs.coil.compose)

    testImplementation(libs.junit)
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

tasks.register<Exec>("publishRelease") {
    group = "publishing"
    description =
        "Compila el APK en release y lo publica en Firebase Storage y Firestore (forzado por defecto; usar -Poptional para opcional)"

    dependsOn("assembleRelease")

    val isOptional = project.hasProperty("optional") &&
        project.property("optional").toString().lowercase() != "false"
    val npmCmd = if (System.getProperty("os.name").lowercase().contains("win")) "npm.cmd" else "npm"
    val npmScript = if (isOptional) "publish:optional" else "publish"

    workingDir(rootProject.file("scripts"))
    commandLine(npmCmd, "run", npmScript)

    doFirst {
        val mode = if (isOptional) "OPCIONAL" else "FORZADO"
        println("Llamando a $npmCmd run $npmScript (modo $mode)...")
    }
}

tasks.register<Exec>("publishOptionalRelease") {
    group = "publishing"
    description =
        "Compila el APK en release y lo publica como actualización opcional (sin modificar minSupported)"

    dependsOn("assembleRelease")

    val npmCmd = if (System.getProperty("os.name").lowercase().contains("win")) "npm.cmd" else "npm"

    workingDir(rootProject.file("scripts"))
    commandLine(npmCmd, "run", "publish:optional")

    doFirst {
        println("Llamando a $npmCmd run publish:optional (modo OPCIONAL)...")
    }
}
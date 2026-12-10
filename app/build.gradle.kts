plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "dev.nasmount"
    compileSdk = 34

    defaultConfig {
        applicationId = "dev.nasmount"
        minSdk = 31
        targetSdk = 34
        versionCode = 14
        versionName = "3.11"
        ndk { abiFilters += "arm64-v8a" }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    packaging {
        jniLibs {
            // binarios precisam ficar extraidos em disco para serem executados
            useLegacyPackaging = true
            keepDebugSymbols += "**/*.so"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

// os binarios nao vao para o git: falha cedo com instrucao clara se faltarem
val jniDir = file("src/main/jniLibs/arm64-v8a")
val checkBinaries = tasks.register("checkBinaries") {
    doLast {
        listOf("librclone.so", "libfusermount3.so").forEach {
            if (!File(jniDir, it).exists()) throw GradleException(
                "Falta app/src/main/jniLibs/arm64-v8a/$it. Rode scripts/fetch-binaries.ps1 (Windows) ou scripts/fetch-binaries.sh."
            )
        }
    }
}
tasks.matching { it.name == "preBuild" }.configureEach { dependsOn(checkBinaries) }

plugins {
    id("com.android.library")
    alias(libs.plugins.kotlin.compose)
    id("maven-publish")
}
android {
    namespace = "com.quiroz.obras"
    compileSdk = 37
    defaultConfig {
        minSdk = 29
        buildConfigField("String","API_BASE_URL","\"https://obracontrolservice.onrender.com/api\"")
        consumerProguardFiles(rootProject.file("app/src/main/keepRules/rules.keep"))
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose=true; buildConfig=true }
    publishing { singleVariant("release") }
}
dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("androidx.compose.material:material-icons-extended")

    // DI
    // Using manual DI to support AGP 9.4.1 (Hilt BaseExtension removed in AGP 9.0)
    // implementation("androidx.hilt:hilt-navigation-compose:1.2.0")

    // Firebase SDKs
    implementation(platform("com.google.firebase:firebase-bom:33.9.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-messaging")
    implementation("com.google.android.gms:play-services-auth:21.3.0")

    // Networking & Storage
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("androidx.datastore:datastore-preferences:1.1.2")


    
}
publishing {
    repositories { maven { url=uri("../repositorio") } }
    publications {
        register<MavenPublication>("obra") {
            groupId="pe.obracontrol"
            artifactId="pantallas"
            version="1.26"
            afterEvaluate { from(components["release"]) }
        }
    }
}

androidComponents {
    onVariants { variant ->
        variant.sources.kotlin?.addStaticSourceDirectory("../../Obras/app/src/main/java")
        variant.sources.assets?.addStaticSourceDirectory("../../Obras/app/src/main/assets")
    }
}

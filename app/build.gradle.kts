import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
    id("com.google.gms.google-services")
    id("com.google.firebase.crashlytics")
    id("org.jetbrains.kotlin.plugin.compose")
    // Capturas de pantalla en la JVM: `./gradlew recordRoborazziDebug` deja
    // las imágenes en app/build/outputs/roborazzi para revisar el diseño.
    id("io.github.takahirom.roborazzi")
}

android {
    namespace = "com.carlostamayo.clasealvolante"
    compileSdk = 37

    defaultConfig {
        // El ID con el que quedó registrada la app en Play Console. No se
        // puede cambiar nunca más; el paquete del código (namespace) sí.
        applicationId = "com.clasealvolante"
        minSdk = 24
        targetSdk = 36
        // Súbelo en 1 cada vez que mandes una versión a Play Console.
        versionCode = 25
        versionName = "1.5.6"
        vectorDrawables { useSupportLibrary = true }
    }

    // Llave de subida a Play Store. Los datos viven en keystore.properties (en
    // la raíz del proyecto, fuera de git): storeFile, storePassword, keyAlias
    // y keyPassword. Sin ese archivo el release sale sin firmar.
    val archivoFirma = rootProject.file("keystore.properties")
    if (archivoFirma.exists()) {
        val firma = Properties().apply { archivoFirma.inputStream().use(::load) }
        signingConfigs {
            create("subida") {
                storeFile = file(firma.getProperty("storeFile"))
                storePassword = firma.getProperty("storePassword")
                keyAlias = firma.getProperty("keyAlias")
                keyPassword = firma.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfigs.findByName("subida")?.let { signingConfig = it }
            // R8: reduce el tamaño de la APK y ofusca el código. Las reglas
            // keep de proguard-rules.pro protegen Drive/gRPC/Billing.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // Permite usar java.time (LocalDate, Instant) en minSdk 24/25
        isCoreLibraryDesugaringEnabled = true
    }
    // jvmTarget se define abajo con compilerOptions (kotlinOptions queda obsoleto en Kotlin nuevo)

    // El esquema de Room se exporta a app/schemas (y se versiona en git) para
    // poder probar cada migración contra el esquema real de la versión vieja.
    // Va en los assets de debug porque de ahí los lee MigrationTestHelper en
    // las pruebas; el APK de release no los lleva.
    sourceSets["debug"].assets.srcDir("$projectDir/schemas")

    buildFeatures { compose = true }

    // Robolectric necesita los recursos para levantar Room en la JVM.
    testOptions { unitTests.isIncludeAndroidResources = true }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "META-INF/INDEX.LIST"
            excludes += "META-INF/DEPENDENCIES"
            // Las libs de Google API Client duplican estos archivos y rompen
            // el packaging si no los excluimos.
            excludes += "META-INF/io.netty.versions.properties"
            excludes += "META-INF/LICENSE.md"
            excludes += "META-INF/NOTICE.md"
        }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// Alinear TODAS las dependencias io.grpc a una sola versión. Sin esto, las
// libs de Drive arrastran una versión vieja de gRPC que choca con la que pide
// Firebase Firestore (NoSuchMethodError en LoadBalancer.acceptResolvedAddresses)
// y Firestore se cae en modo offline silenciosamente.
configurations.configureEach {
    resolutionStrategy.eachDependency {
        if (requested.group == "io.grpc") {
            useVersion("1.62.2")
            because("Alinear gRPC con la versión que requiere Firestore 25.0.0")
        }
    }
}

dependencies {
    // --- Core / Lifecycle / Compose ---
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.10.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0")
    implementation("androidx.activity:activity-compose:1.12.4")

    val composeBom = platform("androidx.compose:compose-bom:2026.11.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.10.2")

    // --- Room (BD local, SSOT) ---
    // Widgets del inicio (Clases de hoy)
    implementation("androidx.glance:glance-appwidget:1.1.1")
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")

    // --- WorkManager (sincronización en background) ---
    implementation("androidx.work:work-runtime-ktx:2.12.0")

    // --- Media3 / ExoPlayer (reproducción de video con loop en registros) ---
    val media3 = "1.4.1"
    implementation("androidx.media3:media3-exoplayer:$media3")
    implementation("androidx.media3:media3-ui:$media3")

    // --- CameraX (evidencia fotográfica) ---
    // 1.4+ trae sus librerías nativas alineadas a 16 KB, requisito de Play
    // para apps con targetSdk 35 o más. La 1.3.x no lo cumple.
    val cameraX = "1.7.0"
    implementation("androidx.camera:camera-core:$cameraX")
    implementation("androidx.camera:camera-camera2:$cameraX")
    implementation("androidx.camera:camera-lifecycle:$cameraX")
    implementation("androidx.camera:camera-view:$cameraX")
    // Necesario para ListenableFuture de CameraX
    implementation("com.google.guava:guava:33.8.0-android")

    // --- Firebase (sync nube). Requiere google-services.json + plugin activo ---
    implementation(platform("com.google.firebase:firebase-bom:33.1.0"))
    implementation("com.google.firebase:firebase-firestore-ktx")
    implementation("com.google.firebase:firebase-auth-ktx")
    // App Check: solo la app real (Play Integrity) habla con Firestore. En debug, proveedor de depuración.
    implementation("com.google.firebase:firebase-appcheck-playintegrity")
    debugImplementation("com.google.firebase:firebase-appcheck-debug")
    // Reporte automático de crashes en producción (consola de Firebase).
    // Analytics habilita los "breadcrumbs" (qué pantallas visitó el usuario
    // antes del crash).
    implementation("com.google.firebase:firebase-crashlytics")
    implementation("com.google.firebase:firebase-analytics")
    // Permite usar .await() sobre las Task de Firebase desde corrutinas
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.11.0")

    // --- Google Sign-In (autenticación de usuario, no anónima) ---
    implementation("com.google.android.gms:play-services-auth:21.2.0")

    // --- Google Play Billing (suscripciones + compra única in-app) ---
    implementation("com.android.billingclient:billing-ktx:8.0.0")

    // --- Google AdMob (banner de publicidad para usuarios sin licencia) ---
    implementation("com.google.android.gms:play-services-ads:23.2.0")

    // --- Install Referrer: lee el código del enlace de invitación de Play ---
    implementation("com.android.installreferrer:installreferrer:2.2")

    // --- ML Kit: quita el fondo de la foto de perfil en el propio celular ---
    // Va por Play Services: el modelo se descarga aparte y no engorda el APK.
    implementation("com.google.android.gms:play-services-mlkit-subject-segmentation:16.0.0-beta1")

    // --- Google Drive REST API (sincroniza fotos en una carpeta de tu Drive) ---
    // Excluimos protobuf-java porque Firestore usa protobuf-javalite y al
    // mezclarlos se cargan dos versiones de io.grpc.LoadBalancer y revienta
    // Firestore con NoSuchMethodError en runtime.
    implementation("com.google.api-client:google-api-client-android:2.9.2") {
        exclude(group = "org.apache.httpcomponents")
        exclude(group = "com.google.protobuf", module = "protobuf-java")
    }
    implementation("com.google.apis:google-api-services-drive:v3-rev20240730-2.0.0") {
        exclude(group = "org.apache.httpcomponents")
        exclude(group = "com.google.protobuf", module = "protobuf-java")
    }
    implementation("com.google.http-client:google-http-client-gson:1.47.1")

    // --- Debug / Preview ---
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    // --- Tests unitarios (JVM, sin emulador) ---
    // Cubren la lógica pura: disponibilidad, Pico y Placa, festivos y los
    // topes de reserva. Nada de esto necesita Android, así que corre en
    // segundos con `gradle :app:testDebugUnitTest`.
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
    // Base de datos real (SQLite de Robolectric) para probar DAOs y migraciones.
    testImplementation("androidx.room:room-testing:2.8.5")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("androidx.test:core-ktx:1.6.1")
    // Capturas de pantallas Compose con datos de ejemplo.
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.79.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.79.0")

    // Desugaring de java.time para minSdk < 26
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

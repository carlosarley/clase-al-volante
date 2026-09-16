# Room y Firebase incluyen sus propias reglas consumer; aquí van las de las
# libs que no las traen (Google API Client / Drive, gRPC) y atributos comunes.
-keepattributes Signature,*Annotation*,EnclosingMethod,InnerClasses

# Crashlytics: conservar nombres de archivo/línea para stacktraces legibles.
-keepattributes SourceFile,LineNumberTable

# --- Google API Client + Drive REST (usan reflexión sobre los modelos) ---
-keep class com.google.api.client.** { *; }
-keep class com.google.api.services.drive.** { *; }
-dontwarn com.google.api.client.**
-dontwarn com.google.api.services.**

# --- gRPC (Firestore): carga clases por nombre ---
-keep class io.grpc.** { *; }
-dontwarn io.grpc.**

# --- Google HTTP Client / GSON ---
-keep class com.google.api.client.json.** { *; }
-dontwarn org.apache.http.**
-dontwarn javax.naming.**

# --- Google Play Billing ---
-keep class com.android.billingclient.** { *; }

# --- Logs: eliminar en release los Log.v/d/i (pueden traer datos internos).
# Se conservan Log.w/Log.e para diagnóstico de fallos reales. R8 borra estas
# llamadas al no tener efectos secundarios observables. ---
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

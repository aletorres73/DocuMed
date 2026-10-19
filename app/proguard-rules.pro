# --- Reglas Generales de Android ---
-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*
-keepattributes Signature
-keepattributes InnerClasses,EnclosingMethod

# --- Firebase / Firestore ---
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**

# --- Dagger / Hilt ---
-keep class dagger.hilt.** { *; }
-keep class com.google.dagger.** { *; }
-dontwarn dagger.hilt.**

# --- Modelos de Dominio y DTOs (Mapeo de Firestore) ---
# Mantenemos todos los DTOs y modelos de dominio para que Firestore pueda mapear campos con reflexión
-keep class com.example.documed.domain.model.** { *; }
-keep class com.example.documed.data.remote.dto.** { *; }
-keepclassmembers class com.example.documed.data.remote.dto.** { <init>(); }

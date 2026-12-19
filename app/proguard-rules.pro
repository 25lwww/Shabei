# ── Room ────────────────────────────────────────────────
-keep class io.mnemo.app.data.entity.** { *; }
-keepclassmembers class * { @androidx.room.* <methods>; }
-keep class androidx.room.RoomDatabase { *; }

# ── Compose ─────────────────────────────────────────────
-keep class androidx.compose.runtime.** { *; }
-dontwarn androidx.compose.**

# ── ML Kit 文字识别：模型与 native 走反射加载 ───────────
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_text_chinese.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**

# ── PDFBox：字体与资源按名加载 ──────────────────────────
-keep class com.tom_roush.pdfbox.** { *; }
-dontwarn com.tom_roush.**

# ── WorkManager ─────────────────────────────────────────
-keep class androidx.work.** { *; }
-keep class io.mnemo.app.worker.** extends androidx.work.ListenableWorker { *; }
-keep class io.mnemo.app.receiver.** { *; }

# ── 数据类（备份 JSON 用字段名反射读取）─────────────────
-keepclassmembers class io.mnemo.app.data.** {
    <fields>;
}

# ── Kotlin 元数据 ───────────────────────────────────────
-keepattributes *Annotation*, InnerClasses, Signature, Exceptions

# ── 统一日志噪音 ────────────────────────────────────────
-dontwarn org.jetbrains.annotations.**

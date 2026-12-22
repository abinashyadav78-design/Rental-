# ProGuard / R8 rules for Rent Hisab release builds

# Preserve annotations, generics signature metadata, and readable stack traces for Play Console
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve AndroidX @Keep classes, constructors, and members
-keep class androidx.annotation.Keep
-keep @androidx.annotation.Keep class * {
    <init>(...);
    *;
}
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Preserve WebView JavaScriptInterface bridge methods used for interactive website preview
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.example.ui.screens.WebViewVoiceBridge {
    public *;
}

# Preserve Firestore POJO model classes, enums, and fields used by DocumentSnapshot.toObject()
-keep class com.example.data.model.** {
    *;
}

# Preserve NotificationListenerService component name for UPI & DISCOM auto-sync detection
-keep class com.example.notifications.UpiPaymentNotificationListenerService {
    *;
}

# Preserve WorkManager Worker / CoroutineWorker constructors instantiated via reflection
-keep public class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

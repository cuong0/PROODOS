# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.kts.

# ==============================================================================
# 1. General Attributes & Debugging Metadata
# ==============================================================================
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault

# Keep Kotlin Metadata for reflection-based serializers (Firestore, Room, etc.)
-keep class kotlin.Metadata { *; }

# Keep @Keep annotated classes and members
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# ==============================================================================
# 2. Room Database, Entities, DAOs & Generated Implementations (com.example.data)
# ==============================================================================
# Keep all classes, data classes, Entities, DAOs, _Impl classes, and models in com.example.data
-keep class com.example.data.** { *; }

# Keep RoomDatabase subclasses and their reflection-instantiated _Impl classes
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Database class * { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class **_Impl { *; }

# ==============================================================================
# 3. Firebase Firestore Models & Annotations
# ==============================================================================
-keep @com.google.firebase.firestore.IgnoreExtraProperties class * { *; }
-keep @com.google.firebase.firestore.ThrowOnExtraProperties class * { *; }

-keepclasseswithmembers class * {
    @com.google.firebase.firestore.DocumentId *;
    <fields>;
    <methods>;
}
-keepclasseswithmembers class * {
    @com.google.firebase.firestore.PropertyName *;
    <fields>;
    <methods>;
}
-keepclasseswithmembers class * {
    @com.google.firebase.firestore.ServerTimestamp *;
    <fields>;
    <methods>;
}
-keepclasseswithmembers class * {
    @com.google.firebase.firestore.Exclude *;
    <fields>;
    <methods>;
}

# ==============================================================================
# 4. Data Classes, Enums & JSON / Serialization Models
# ==============================================================================
# Keep all Kotlin data classes in com.example.** with their fields, constructors, and methods
-keepclasseswithmembers class com.example.** {
    public *** component1();
    <fields>;
    <methods>;
}

# Explicitly keep UI models and JSON-backed account/backup classes
-keep class com.example.ui.RegisteredAccount { *; }
-keep class com.example.ui.PasswordValidationResult { *; }
-keep class com.example.ui.AccountVerifyResult { *; }
-keep class com.example.ui.AccountVerifyResult$* { *; }
-keep class com.example.ui.OnboardingStepItem { *; }
-keep class com.example.ui.CustomerDebtGroup { *; }
-keep class com.example.ui.CroppedAvatarResult { *; }

# Keep enums in com.example.** so enum name/valueOf serialization remains intact
-keepclassmembers enum com.example.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep Java Serializable & Android Parcelable classes
-keepclassmembers class * implements java.io.Serializable {
    static final long serialVersionUID;
    private static final java.io.ObjectStreamField[] serialPersistentFields;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}

# Keep kotlinx.serialization serializers & companion objects if present
-keep,includedescriptorclasses class com.example.**$$serializer { *; }
-keepclassmembers class com.example.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.** {
    kotlinx.serialization.KSerializer serializer(...);
}

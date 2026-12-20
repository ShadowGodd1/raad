-keep class net.zetetic.** { *; }
-keep class com.batoulapps.adhan.** { *; }
-keep class org.bouncycastle.** { *; }
-dontwarn org.bouncycastle.**
-dontwarn javax.naming.**
# WorkManager's generated Room database implementation is loaded reflectively by name; keep it and its no-arg constructor.
-keep class androidx.work.impl.WorkDatabase_Impl { *; }
-keep class * extends androidx.room.RoomDatabase { <init>(); }
# WorkManager instantiates ListenableWorker subclasses reflectively with (Context, WorkerParameters).
-keep class * extends androidx.work.ListenableWorker { public <init>(android.content.Context, androidx.work.WorkerParameters); }

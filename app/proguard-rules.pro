# Keep MNML launcher classes clean for release builds
-dontwarn java.lang.invoke.StringConcatFactory

# Keep Shizuku UserService & AIDL interfaces for R8 release builds
-keep class com.mnml.launcher.data.quicksettings.MnmlShizukuUserService { *; }
-keep interface com.mnml.launcher.data.quicksettings.IShizukuShellService { *; }
-keep class com.mnml.launcher.data.quicksettings.IShizukuShellService$* { *; }
-keep class rikka.shizuku.** { *; }
-dontwarn rikka.shizuku.**

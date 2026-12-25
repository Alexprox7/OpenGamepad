# Shizuku starts the UserService in another process by class name.
-keep class org.opengamepad.screen.ScreenControlService { *; }
-keep class org.opengamepad.IScreenControl { *; }
-keep class org.opengamepad.IScreenControl$* { *; }

# Shizuku uses reflection internally.
-keep class rikka.shizuku.** { *; }
-dontwarn rikka.**

# Started on the TV by app_process with this class name (ADB mode).
-keep class org.opengamepad.adb.UhidReceiver { public static void main(java.lang.String[]); }

# ReactumKeyboardService resolves these by name (Class.forName) to tag the IME
# window tree; R8 would otherwise rename them. No androidx consumer rule keeps
# them (verified against the resolved AARs' proguard.txt, 2026-12-27).
-keep class androidx.lifecycle.ViewTreeLifecycleOwner { <methods>; }
-keep class androidx.savedstate.ViewTreeSavedStateRegistryOwner { <methods>; }
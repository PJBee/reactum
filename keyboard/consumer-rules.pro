# ReactumKeyboardService resolves these by name (Class.forName) to tag the IME
# window tree; without this keep, R8 tree-shakes and removes the baseline classes
# outright (they have no direct references) — not merely renames them. No androidx
# consumer rule keeps them (verified against the resolved AARs' proguard.txt,
# 2026-12-27).
-keep class androidx.lifecycle.ViewTreeLifecycleOwner { <methods>; }
-keep class androidx.savedstate.ViewTreeSavedStateRegistryOwner { <methods>; }

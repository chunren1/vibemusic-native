# Minimal R8 keep rules for vibemusic-native (review item 10 evaluation).
# Everything else relies on AGP defaults (proguard-android-optimize.txt keeps
# *Annotation* + manifest components) and on libraries that ship their own
# consumer rules (OkHttp, Media3, Coil, DataStore-Preferences, Compose).

-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes *Annotation*

# Manifest entry points (MainActivity / PlaybackService / MediaButtonReceiver) are
# kept automatically by AGP's manifest-derived keep rules; library consumer rules
# cover Media3/OkHttp/Coil. No blanket `{ *; }` class keeps needed here.
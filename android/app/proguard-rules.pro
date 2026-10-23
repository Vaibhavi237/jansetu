# The app uses no reflection-based serialization (JSON is parsed by hand with org.json),
# so the defaults plus each library's bundled consumer rules are enough.
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# kotlinx.serialization: @Serializable sinflarning serializer'lari saqlansin
-keepclassmembers class uz.simulator.piano.data.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
# Retrofit interfeysi generik qaytarish turlari bilan
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation

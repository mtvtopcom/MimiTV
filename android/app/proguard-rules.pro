# Retrofit
-keepattributes Signature
-keepattributes *Annotation*
-keep class retrofit2.** { *; }
-keepclasseswithmembers class * {
    @retrofit2.http.* <methods>;
}

# Gson
-keep class com.mimitv.data.model.** { *; }
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# source.json 配置模型（Gson 按字段名反射解析，不能混淆）
-keep class com.mimitv.data.scraper.SourceJsonConfig { *; }
-keep class com.mimitv.data.scraper.SourcePathsJson { *; }
-keep class com.mimitv.data.scraper.SourceSelectorsJson { *; }
-keep class com.mimitv.data.scraper.SourceOptionsJson { *; }

# 按类名反射加载的自定义抓取器与私有源提供器
-keep class * implements com.mimitv.data.scraper.SourceScraper { *; }
-keep class * implements com.mimitv.data.scraper.PrivateSourceScraperProvider { *; }

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**

# Media3
-keep class androidx.media3.** { *; }

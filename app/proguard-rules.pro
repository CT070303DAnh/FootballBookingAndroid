# =====================================================================
# R8 / ProGuard Rules — Football Booking Android
# =====================================================================

# Giữ nguyên cấu trúc POJO cho Firebase Firestore & Gson reflection
# (ngăn R8 Full Mode đổi tên field/getter làm hỏng toObject() / set() ở bản Release)
-keep class com.example.footballbooking.data.model.** { *; }

# Giữ nguyên các DTO Retrofit/Gson trong package api
-keep class com.example.footballbooking.data.remote.api.** { *; }

# Giữ lại thông tin số dòng để phân tích crash nhưng ẩn tên file gốc
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Xóa bỏ hoàn toàn debug/verbose/info logs trong bản Release (chống rò rỉ Logcat + giảm DEX)
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

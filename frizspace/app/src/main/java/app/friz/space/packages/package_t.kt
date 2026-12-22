package app.friz.space.packages

import android.graphics.drawable.Drawable

data class guest_package_t(
    val package_name: String,
    val display_name: String,
    val version_name: String,
    val byte_count: Long,
    val apk_count: Int,
    val icon: Drawable?
)

data class installed_package_t(
    val package_name: String,
    val display_name: String
)

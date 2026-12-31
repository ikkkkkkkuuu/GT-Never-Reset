plugins {
    id("com.gtnewhorizons.gtnhconvention") apply false
}

apply(from = "gradle/gtnh-manifest.gradle")
apply(plugin = "com.gtnewhorizons.gtnhconvention")

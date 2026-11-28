plugins {
    // Laster ned riktig JDK automatisk hvis den mangler lokalt (se Versions.java)
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "bilboka"

include("bilboka-core")
include("bilboka-configuration")
include("bilboka-messagebot")
include("bilboka-messenger-integration")
include("bilboka-autosys-integration")
include("bilboka-web")
include("bilboka-client")

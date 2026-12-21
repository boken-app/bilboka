plugins {
    // Automatically downloads the right JDK if it is missing locally (see Versions.java)
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "bilboka"

include("bilboka-core")
include("bilboka-configuration")
include("bilboka-messagebot")
include("bilboka-messenger-integration")
include("bilboka-autosys-integration")
include("bilboka-giphy-integration")
include("bilboka-web")
include("bilboka-client")

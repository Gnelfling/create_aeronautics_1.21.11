pluginManagement {
    repositories {
        maven("https://maven.fabricmc.net/")
        mavenCentral()
        gradlePluginPortal()
    }
}


rootProject.name = "create-aeronautics-fabric"

include("sable")
include("simulated")
include("offroad")
include("aeronautics")

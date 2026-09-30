package bilboka.plugin

import bilboka.dependencies.Versions
import org.gradle.api.Plugin
import org.gradle.api.Project

open class BilbokaPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        // Overstyrer versjoner fra Spring Boot BOM
        project.extensions.extraProperties["junit-jupiter.version"] = Versions.jUnitJupiter
        project.extensions.extraProperties["okhttp3.version"] = Versions.okHttp
        project.extensions.extraProperties["h2.version"] = Versions.h2
        project.extensions.extraProperties["flyway.version"] = Versions.flyway
        println("Configuring dependencies for project ${project.name}...")
        project.configureDependencies()
        println("Configuring plugins for project ${project.name}...")
        project.configurePlugins()
    }
}

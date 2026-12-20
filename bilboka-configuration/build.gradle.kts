import bilboka.dependencies.Libs

plugins {
	kotlin("jvm")
	application

	id("bilboka.plugin")
}

group = "bilboka"
version = "0.0.1-SNAPSHOT"

repositories {
	mavenCentral()
}

dependencyManagement {
	imports { mavenBom(Libs.springbootDependencies) }
}

dependencies {
	implementation(project(":bilboka-core"))
	implementation(project(":bilboka-messenger-integration"))
	implementation(project(":bilboka-autosys-integration"))
	implementation(project(":bilboka-web"))

	implementation("org.springframework.boot:spring-boot-starter-webmvc")
	implementation("org.springframework.boot:spring-boot-starter-security")

	implementation("org.postgresql:postgresql")
	// flyway-core alone does not trigger auto-configuration in Spring Boot 4
	implementation("org.springframework.boot:spring-boot-starter-flyway")
	implementation("org.flywaydb:flyway-database-postgresql")

	testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
	testImplementation("org.springframework.boot:spring-boot-starter-security-test")
	testImplementation("tools.jackson.module:jackson-module-kotlin")
	testImplementation(Libs.springMockk)
	testImplementation(Libs.mockk)
}

application {
	mainClass.set("bilboka.BilbokaApplicationKt")
}

springBoot {
	mainClass.set("bilboka.BilbokaApplicationKt")
}

// Heroku
apply(from = file("$rootDir/gradle/heroku/stage.gradle"))

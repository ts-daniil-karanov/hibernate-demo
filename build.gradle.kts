import java.io.File

plugins {
    id("java")
    id("org.springframework.boot") version "3.4.1"
    id("io.spring.dependency-management") version "1.1.7"
}

group = "com.example"
version = "0.1.0"

extra["testcontainers.version"] = "1.21.3"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.mariadb.jdbc:mariadb-java-client")
    implementation("org.flywaydb:flyway-mysql")

    compileOnly("org.projectlombok:lombok")
    annotationProcessor("org.projectlombok:lombok")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:mariadb")
    testImplementation("org.testcontainers:testcontainers")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testCompileOnly("org.projectlombok:lombok")
    testAnnotationProcessor("org.projectlombok:lombok")
}

tasks.named<Test>("test") {
    useJUnitPlatform()
    testLogging {
        events("passed", "failed", "skipped")
        showStandardStreams = false
    }
    environment("TESTCONTAINERS_RYUK_DISABLED", "true")

    // On macOS with Rancher Desktop there is no /var/run/docker.sock.
    // Testcontainers falls back to EnvironmentAndSystemPropertyClientProviderStrategy only when
    // DOCKER_HOST is present in the *environment* (not just as a system property).
    // docker-java also reads DOCKER_API_VERSION from the environment; without it the client
    // defaults to API version 1.32 which Rancher Desktop rejects (minimum is 1.41).
    val rdSock = "${System.getProperty("user.home")}/.rd/docker.sock"
    if (System.getenv("DOCKER_HOST") == null && File(rdSock).exists()) {
        // DOCKER_HOST env var is required to make EnvironmentAndSystemPropertyClientProviderStrategy
        // applicable (its isApplicable() checks System.getenv(), not System.getProperty()).
        environment("DOCKER_HOST", "unix://$rdSock")
        // docker-java in this version does NOT read DOCKER_API_VERSION from the environment.
        // It reads api.version via overrideDockerPropertiesWithSystemProperties(props, System.getProperties()).
        // Without this, docker-java defaults to API v1.32 which Rancher Desktop rejects (minimum 1.41).
        systemProperty("api.version", "1.47")
    }
}

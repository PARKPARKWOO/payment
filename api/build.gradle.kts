import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    val kotlinVersion = "1.9.10"
    kotlin("jvm") version kotlinVersion
    kotlin("plugin.spring") version kotlinVersion
    id("org.springframework.boot") version "3.2.4"
    id("io.spring.dependency-management") version "1.1.4"
    id("org.woo.plugin.version-check") version "0.0.8"
}

group = "org.woo"
apply(plugin = "org.woo.plugin.version-check")

dependencies {
    implementation(project(":domain"))
    implementation(project(":application"))
    implementation(project(":infrastructure"))

    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("io.micrometer:micrometer-registry-prometheus")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin")
    implementation("org.jetbrains.kotlin:kotlin-reflect")

    // Common 모듈 (org.woo)
    implementation("org.woo:domain-auth:0.2.2")  // SSO X-User-Passport
    implementation("org.woo:apm:0.2.7")          // Pyroscope + Brave tracing
    implementation("org.woo:http:0.2.1")         // 표준 응답 포맷
    implementation("org.woo:mapper:0.1.0")
    implementation("org.woo:event:0.0.8")        // Kafka outbox publish
    implementation("org.woo:grpc:0.9.0")         // gRPC 어댑터

    // Eureka
    implementation("org.springframework.cloud:spring-cloud-starter-netflix-eureka-client:4.1.1")

    // Loki appender (logback-spring.xml에서 사용)
    implementation("com.github.loki4j:loki-logback-appender:1.5.1")

    // Springdoc OpenAPI
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:2.3.0")

    // Logging
    implementation("net.logstash.logback:logstash-logback-encoder:6.6")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("io.kotest:kotest-runner-junit5:5.8.0")
    testImplementation("io.kotest:kotest-extensions-spring:1.1.3")
    testImplementation("io.kotest:kotest-assertions-core:5.8.0")
    testImplementation("io.mockk:mockk:1.13.8")
}

tasks.withType<Test> {
    useJUnitPlatform()
}

tasks.withType<KotlinCompile> {
    kotlinOptions {
        freeCompilerArgs += "-Xjsr305=strict"
        jvmTarget = "17"
    }
}

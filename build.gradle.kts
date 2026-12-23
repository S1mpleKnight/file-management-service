plugins {
	java
	id("org.springframework.boot") version "4.2.1"
	id("io.spring.dependency-management") version "1.1.7"
}

group = "ivan.zelezinski"
version = "1.0.0"
description = "Service that rasterizes ASCII sheets into image files"

java {
	toolchain {
		languageVersion = JavaLanguageVersion.of(25)
	}
}

repositories {
	mavenCentral()
}

dependencies {
	implementation("org.springframework.boot:spring-boot-starter-webmvc")
	implementation("org.springframework.boot:spring-boot-starter-kafka")
	implementation("com.twelvemonkeys.common:common-image:3.15.3")
	implementation("com.twelvemonkeys.imageio:imageio-jpeg:3.15.3")
	implementation("com.twelvemonkeys.imageio:imageio-bmp:3.15.3")
	implementation("com.twelvemonkeys.imageio:imageio-tiff:3.15.3")
	implementation("com.twelvemonkeys.imageio:imageio-webp:3.15.3")
	implementation("com.twelvemonkeys.servlet:servlet:3.15.3:jakarta")
	implementation("com.soberlemur:sober-imageio-webp:1.0.0")
	testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
	testImplementation("org.springframework.boot:spring-boot-starter-kafka-test")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<Test> {
	useJUnitPlatform()
	maxParallelForks = 1
	maxHeapSize = "1g"
}

tasks.named<org.springframework.boot.gradle.tasks.run.BootRun>("bootRun") {
	systemProperty("server.address", "127.0.0.1")
}

import net.ltgt.gradle.errorprone.CheckSeverity.WARN
import net.ltgt.gradle.errorprone.errorprone
import org.gradle.api.JavaVersion.VERSION_25
import org.gradle.api.tasks.testing.logging.TestLogEvent.FAILED
import org.gradle.api.tasks.testing.logging.TestLogEvent.PASSED
import org.gradle.api.tasks.testing.logging.TestLogEvent.SKIPPED
import org.jreleaser.model.Active.ALWAYS
import org.jreleaser.model.Active.NEVER

plugins {
    `java-library`
    jacoco
    `maven-publish`
    alias(libs.plugins.versionCatalogUpdate)
    alias(libs.plugins.lombok)
    alias(libs.plugins.errorProne)
    alias(libs.plugins.jreleaser)
}

group = "trade.invision"
version = "3.1.0"

java {
    sourceCompatibility = VERSION_25
    targetCompatibility = VERSION_25
    withJavadocJar()
    withSourcesJar()
}

repositories {
    mavenCentral()
}

dependencies {
    implementation(libs.jspecify)
    implementation(libs.guava)
    implementation(libs.bigMath)

    errorprone(libs.errorProne)
    errorprone(libs.nullaway)
    errorprone(libs.finalCoat)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform)
}

tasks.withType(JavaCompile::class).configureEach {
    options.errorprone {
        allErrorsAsWarnings = true
        allSuggestionsAsWarnings = true
        disableWarningsInGeneratedCode = true
        excludedPaths = ".*/build/.*"

        disable("MissingSummary")
        disable("NullableOptional")
        check("Varifier", WARN)
        check("IdentifierName", WARN)
        check("MissingBraces", WARN)
        check("FieldCanBeFinal", WARN)
        check("MissingDefault", WARN)
        check("SwitchDefault", WARN)
        check("RedundantNullCheck", WARN)
        check("FieldMissingNullable", WARN)
        check("ParameterMissingNullable", WARN)
        check("ReturnMissingNullable", WARN)

        check("NullAway", WARN)
        option("NullAway:OnlyNullMarked", true)
        option("NullAway:JSpecifyMode", true)
        check("RequireExplicitNullMarking", WARN)

        check("FinalCoat", WARN)
    }
}

tasks.withType(Test::class).configureEach {
    useJUnitPlatform()
    systemProperty("junit.jupiter.tempdir.cleanup.mode.default", "ON_SUCCESS")
    systemProperty("java.io.tmpdir", temporaryDir.path)
    testLogging {
        events(PASSED, SKIPPED, FAILED)
        showStandardStreams = true
    }
    finalizedBy(tasks.jacocoTestReport)
}

tasks.withType(JacocoReport::class).configureEach {
    dependsOn(tasks.test)
    reports.xml.required = true
}

tasks.withType(Javadoc::class).configureEach {
    options {
        (this as StandardJavadocDocletOptions).addBooleanOption("Xdoclint:none", true)
        links("https://docs.oracle.com/en/java/javase/${java.targetCompatibility.majorVersion}/docs/api/",
                "https://jspecify.dev/docs/api/",
                "https://guava.dev/releases/${libs.guava.get().version}/api/docs/",
                "https://errorprone.info/api/latest/")
    }
}

val jreleaserMavenRepositoryDirectory = layout.buildDirectory.dir("jreleaser-staging")

publishing {
    publications.create("jreleaser", MavenPublication::class) {
        from(components["java"])
        pom {
            name = artifactId
            description = "A Java library that abstracts the mathematical operations on real decimal numbers " +
                    "represented in computer memory as floating-point binary numbers (`Double`) or " +
                    "arbitrary-precision decimal numbers (`BigDecimal`)."
            url = "https://github.com/invision-trading/num"
            inceptionYear = "2025"
            licenses {
                license {
                    name = "MIT License"
                    url = "https://opensource.org/licenses/MIT"
                }
            }
            developers {
                developer {
                    id = "Petersoj"
                    name = "Jacob Peterson"
                }
            }
            scm {
                connection = pom.url.map { "scm:git:$it.git" }
                developerConnection = connection
                url = pom.url
            }
        }
    }
    repositories.maven(uri(jreleaserMavenRepositoryDirectory))
}

jreleaser {
    signing {
        pgp {
            active = ALWAYS
            armored = true
        }
    }
    deploy {
        maven {
            mavenCentral {
                create("sonatype") {
                    active = ALWAYS
                    url = "https://central.sonatype.com/api/v1/publisher"
                    stagingRepositories.add(jreleaserMavenRepositoryDirectory.map { it.asFile.path })
                    skipPublicationCheck = true
                }
            }
        }
    }
    release {
        github {
            uploadAssets = NEVER
        }
    }
}

tasks.jreleaserFullRelease.configure { dependsOn(tasks.build, tasks.publish) }

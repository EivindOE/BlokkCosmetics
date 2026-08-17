plugins {
    java
    id("com.gradleup.shadow") version "9.6.1"
}

group = "no.blokk"
version = "1.0.0"

val pluginVersion = version.toString()

java {
    toolchain.languageVersion = JavaLanguageVersion.of(25)
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.2.build.112-stable")

    implementation("com.zaxxer:HikariCP:7.1.0")
    implementation("org.xerial:sqlite-jdbc:3.53.2.1")
    implementation("com.mysql:mysql-connector-j:26.7.0")

    testImplementation("io.papermc.paper:paper-api:26.2.build.112-stable")
    testImplementation("org.junit.jupiter:junit-jupiter:6.1.3")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
    testLogging { events("passed", "failed", "skipped") }
}

tasks.jar {
    // Kun den skyggelagte jar-en brukes; unngå at jar og shadowJar skriver
    // til samme filnavn i vilkårlig rekkefølge.
    enabled = false
}

tasks.shadowJar {
    archiveClassifier.set("")
    // Uten dette dropper copy-tasken den andre META-INF/services/java.sql.Driver-filen
    // før mergeServiceFiles() rekker å slå dem sammen, og MySQL-driveren forsvinner.
    // Avgrenset til service-filer så vi ikke mister Gradles duplikat-vern for andre
    // overlappende ressurser (LICENSE, NOTICE, META-INF/maven/** osv.).
    filesMatching("META-INF/services/**") {
        duplicatesStrategy = DuplicatesStrategy.INCLUDE
    }
    // Relokering hindrer kollisjon med andre plugins som shader de samme bibliotekene.
    relocate("com.zaxxer.hikari", "no.blokk.cosmetics.lib.hikari")
    relocate("org.sqlite", "no.blokk.cosmetics.lib.sqlite")
    relocate("com.mysql", "no.blokk.cosmetics.lib.mysql")
    mergeServiceFiles()
}

tasks.build {
    dependsOn(tasks.shadowJar)
}

tasks.processResources {
    filesMatching("paper-plugin.yml") {
        expand("version" to pluginVersion)
    }
}

plugins {
    id("org.polyfrost.mod")
    kotlin("jvm")
    id("org.jetbrains.kotlin.plugin.compose")
}

val isOrnithe = sc.current.version == "1.8.9"

polyfrost {
    oneconfig()
    classTweaker = "keyframe.accesswidener"
    lint {
        javaWarningsAsErrors = false
        kotlinWarningsAsErrors = false
    }
    modJson {
        onlyOn("fabric") {
            if (!isOrnithe) depends("fabric-api", ">=${polyfrost.prop("deps.fabric_api")}")
            entrypoint("voicechat", "org.polyfrost.keyframe.recording.SimpleVoiceChat")
        }
    }
}

repositories {
    exclusiveContent {
        forRepository { maven("https://maven.maxhenkel.de/repository/public") { name = "MaxHenkel" } }
        filter { includeGroup("de.maxhenkel.voicechat") }
    }
}

if (isOrnithe) {
    val argentum = "maven.modrinth:argentum:${polyfrost.prop("deps.argentum")}"
    val argentumArchive = configurations.detachedConfiguration(dependencies.create(argentum)).apply {
        isTransitive = false
    }
    val bundledCeleritas = layout.buildDirectory.dir("bundled-celeritas")
    val extractCeleritas = tasks.register<Sync>("extractCeleritas") {
        from(argentumArchive.elements.map { archives ->
            archives.map { zipTree(it.asFile) }
        }) {
            include("META-INF/jars/celeritas-common-*.jar")
            eachFile { path = "celeritas-common.jar" }
            includeEmptyDirs = false
        }
        into(bundledCeleritas)
    }
    dependencies {
        // Argentum already ships the matching Celeritas JAR at runtime.
        modCompileOnly(argentum)
        compileOnly(files(bundledCeleritas.map { it.file("celeritas-common.jar") }).builtBy(extractCeleritas))
    }
}

dependencies {
    if (!isOrnithe) {
        compileOnly("de.maxhenkel.voicechat:voicechat-api:2.6.20")
    }

    if (sc.current.version != "1.21.1") modCompileOnly("maven.modrinth:better-screens:${polyfrost.prop("deps.better_screens")}")
    if (sc.current.parsed >= "1.21.11") modCompileOnly("maven.modrinth:yacl:${polyfrost.prop("deps.yacl")}")

    implementation(include("io.github.jaredmdobson:concentus:1.0.2")!!)
    compileOnly("org.jspecify:jspecify:1.0.0")

    testImplementation(kotlin("test"))
    testCompileOnly(kotlin("test-junit5"))
}

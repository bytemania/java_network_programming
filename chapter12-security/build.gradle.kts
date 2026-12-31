plugins {
    id("study.java-conventions")
}

application {
    mainClass = "com.net.ch12.LengthLeak"
}

// FileTransfer leaves its files in the temporary folder: keep them where they are removed
tasks.named<JavaExec>("run") {
    providers.gradleProperty("tmpdir").orNull?.let { systemProperty("java.io.tmpdir", it) }
}

tasks.test {
    systemProperty("java.io.tmpdir", temporaryDir)
    doLast { temporaryDir.deleteRecursively() }
}

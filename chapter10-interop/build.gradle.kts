plugins {
    id("study.java-conventions")
    alias(libs.plugins.protobuf)
}

dependencies {
    implementation(libs.protobuf.java)
}

// protoc comes from Maven, in the version of the library: nothing to install
protobuf {
    protoc {
        artifact = libs.protoc.get().toString()
    }
}

application {
    mainClass = "com.net.ch10.Numbers"
}

// The tests start the programs of peers/: no __pycache__ in the sources
tasks.test {
    environment("PYTHONDONTWRITEBYTECODE", "1")
}

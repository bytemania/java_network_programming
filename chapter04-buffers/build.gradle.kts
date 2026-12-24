plugins {
    id("study.java-conventions")
}

application {
    mainClass = "com.net.ch4.WindowFill"
}

// LengthFraming's hostile lengths are judged against a 256 MiB heap, as in the book.
tasks.test {
    maxHeapSize = "256m"
}
tasks.named<JavaExec>("run") {
    maxHeapSize = "256m"
}

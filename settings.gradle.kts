pluginManagement {
    // Makes the plugins defined in build-logic/ available to every module.
    includeBuild("build-logic")
}

dependencyResolutionManagement {
    // Repositories are declared here only; a module declaring its own fails the build.
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        mavenCentral()
    }
}

rootProject.name = "java_network_programming"

// One module per book chapter.
include("chapter01-network")
include("chapter02-addressing")
include("chapter03-tcp")
include("chapter04-buffers")
include("chapter05-nio")
include("chapter06-clientserver")
include("chapter07-scalability")
include("chapter08-fairness")
include("chapter09-debugging")
include("chapter10-interop")
include("chapter11-reliable")
include("chapter12-security")
include("appendix")

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
    // 勿再 create("libs"){ from(toml) }：Gradle 已自动加载 gradle/libs.versions.toml，
    // 重复 from 会报 too_many_import_invocation（Studio/Gradle 9 必现）。
}
rootProject.name = "zlphoto-android"
include(":zlphotobrowser")
include(":sample")

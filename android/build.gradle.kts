// Root build.gradle.kts - Uses versions from gradle.properties via extra properties

buildscript {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    dependencies {
        // Read versions from gradle.properties via extra properties
        val agpVersion: String by extra("8.5.2")
        val kotlinVersion: String by extra("1.9.24")
        val hiltVersion: String by extra("2.51.1")
        
        classpath("com.android.tools.build:gradle:$agpVersion")
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:$kotlinVersion")
        classpath("com.google.dagger:hilt-android-gradle-plugin:$hiltVersion")
    }
}

plugins {
    // Read versions from gradle.properties via extra properties
    val agpVersion: String by extra("8.5.2")
    val kotlinVersion: String by extra("1.9.24")
    val hiltVersion: String by extra("2.51.1")
    
    id("com.android.application") version agpVersion apply false
    id("org.jetbrains.kotlin.android") version kotlinVersion apply false
    id("com.google.dagger.hilt.android") version hiltVersion apply false
    id("org.jetbrains.kotlin.kapt") version kotlinVersion apply false
    id("org.jetbrains.kotlin.plugin.serialization") version kotlinVersion apply false
}
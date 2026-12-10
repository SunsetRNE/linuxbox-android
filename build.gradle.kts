plugins {
    // AGP 9 ships built-in Kotlin support; applying org.jetbrains.kotlin.android
    // on top of it is rejected.
    id("com.android.application") version "9.0.1" apply false
}

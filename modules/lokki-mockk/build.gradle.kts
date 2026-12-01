plugins {
    id("lokki.kotlin-multiplatform")
    id("lokki.publish")
}

description = "MockK names for the lokki DSL: mockk, spyk, mockkObject, @MockK, MockKExtension and the like"

kotlin {
    compilerOptions {
        optIn.add("io.lokki.InternalLokkiApi")
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":lokki-core"))
        }
    }
}

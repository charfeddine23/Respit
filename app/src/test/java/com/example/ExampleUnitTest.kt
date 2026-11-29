package com.example

import org.junit.Assert.*
import org.junit.Test
import java.io.File

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun protected_secrets_and_google_services_json_must_exist() {
    val googleServices = requireNotNull(
      listOf(
        File("google-services.json"),
        File("app/google-services.json")
      ).firstOrNull { it.exists() }
    ) { "app/google-services.json must NEVER be deleted" }
    val gsContent = googleServices.readText()
    assertTrue(gsContent.contains("respite-4affb"))
    assertTrue(gsContent.contains("com.aistudio.leavetracker.kpqvbn"))

    val envExample = listOf(
      File("../.env.example"),
      File(".env.example")
    ).firstOrNull { it.exists() }
    assertNotNull(".env.example (secrets config) must NEVER be deleted", envExample)

    val appGradle = requireNotNull(
      listOf(
        File("build.gradle.kts"),
        File("app/build.gradle.kts")
      ).firstOrNull { it.exists() && it.readText().contains("applicationId") }
    ) { "app/build.gradle.kts must exist" }
    val gradleText = appGradle.readText()
    assertTrue("secrets plugin must NEVER be removed", gradleText.contains("libs.plugins.secrets"))
    assertTrue("secrets block must NEVER be removed", gradleText.contains("secrets {"))
  }
}

// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.kotlin.compose) apply false
  alias(libs.plugins.google.devtools.ksp) apply false
  // CRITICAL: NEVER remove the secrets plugin or .env/.env.example configuration
  alias(libs.plugins.secrets) apply false
  alias(libs.plugins.google.gms.google.services) apply false
}

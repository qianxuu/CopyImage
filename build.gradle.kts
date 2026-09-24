// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.kotlin.compose) apply false
  alias(libs.plugins.ktfmt) apply false
  alias(libs.plugins.spotless)
  alias(libs.plugins.version.catalog.update)
}

spotless {
  format("xml") {
    target("app/src/**/*.xml")
    eclipseWtp(com.diffplug.spotless.extra.wtp.EclipseWtpFormatterStep.XML)
    leadingTabsToSpaces(4)
    trimTrailingWhitespace()
    endWithNewline()
  }
}

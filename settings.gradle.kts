pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }
rootProject.name = "Garmentiva"
include(":core", ":app")
include(":amazon-iap")
// Developer-only, network-denied inference probe. Never a product dependency.
if (providers.gradleProperty("ocrProbe").orNull == "true") include(":ocr-probe")
// Local read-only prototype preservation instrument; never a product dependency.
if (providers.gradleProperty("profilePreservationProbe").orNull == "true") include(":preservation-probe")

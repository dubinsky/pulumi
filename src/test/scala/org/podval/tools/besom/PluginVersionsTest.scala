package org.podval.tools.besom

import org.scalatest.funsuite.AnyFunSuite

import java.nio.file.{Files, Path}
import scala.jdk.CollectionConverters.*
import scala.util.Using

final class PluginVersionsTest extends AnyFunSuite:
  private val root: Path =
    Iterator.iterate(Path.of("").toAbsolutePath)(_.getParent)
      .takeWhile(_ != null)
      .find { dir =>
        Files.isRegularFile(dir.resolve("settings.gradle")) &&
        Files.isRegularFile(dir.resolve("src/main/scala/org/podval/tools/besom/PluginVersions.scala"))
      }
      .getOrElse(throw IllegalStateException("pulumi checkout root was not found from " + Path.of("").toAbsolutePath))

  private def text(path: String): String = Files.readString(root.resolve(path))

  test("Besom coordinates match the inline plugin versions"):
    assert(PluginVersions.gcpArtifact.startsWith(PluginVersions.gcp + "-core."))
    assert(PluginVersions.cloudflareArtifact.startsWith(PluginVersions.cloudflare + "-core."))
    assert(PluginVersions.randomArtifact.startsWith(PluginVersions.random + "-core."))
    val library = text("build.gradle")
    assert(library.contains(s"org.virtuslab:besom-core_3:${PluginVersions.besomCore}"))
    assert(library.contains(s"org.virtuslab:besom-gcp_3:${PluginVersions.gcpArtifact}"))
    assert(library.contains(s"org.virtuslab:besom-cloudflare_3:${PluginVersions.cloudflareArtifact}"))
    assert(library.contains(s"org.virtuslab:besom-random_3:${PluginVersions.randomArtifact}"))
    val sample = text("domain-infra/besom/build.gradle")
    assert(sample.contains("org.podval.tools:org.podval.tools.pulumi:"))
    assert(!sample.contains("org.virtuslab:besom-core_3:"))
    assert(!sample.contains("org.virtuslab:besom-gcp_3:"))
    assert(!sample.contains("org.virtuslab:besom-cloudflare_3:"))
    assert(!sample.contains("besom-random_3:"))
    val readme = text("README.adoc")
    assert(readme.contains(s"org.virtuslab:besom-core_3:${PluginVersions.besomCore}"))
    assert(readme.contains(s"org.virtuslab:besom-gcp_3:${PluginVersions.gcpArtifact}"))
    assert(readme.contains(s"org.virtuslab:besom-cloudflare_3:${PluginVersions.cloudflareArtifact}"))
    assert(readme.contains(s"org.virtuslab:besom-random_3:${PluginVersions.randomArtifact}"))
    val workflow = text(".github/workflows/pulumi-up.yaml")
    assert(workflow.contains(s"pulumi-language-scala-v${PluginVersions.besomCore}-linux-amd64.tar.gz"))
    assert(workflow.contains(s"pulumi plugin install language scala ${PluginVersions.besomCore}"))
    val preview = text(".github/workflows/pulumi-preview.yaml")
    assert(preview.contains(s"pulumi-language-scala-v${PluginVersions.besomCore}-linux-amd64.tar.gz"))
    assert(preview.contains(s"pulumi plugin install language scala ${PluginVersions.besomCore}"))
    assert(preview.contains("pulumi-v3.278.0-linux-x64.tar.gz"))
    assert(preview.contains("pulumi preview --stack dev --diff --non-interactive"))
    assert(preview.contains("TERRAFORM_GOOGLE_CREDENTIALS"))
    assert(preview.contains("CLOUDFLARE_API_TOKEN"))
    assert(!preview.contains("pulumi up"))
    assert(!preview.contains("pulumi refresh"))
    assert(!preview.contains("pulumi import"))
    assert(!preview.contains("--expect-no-changes"))

  test("CustomResourceOptions does not carry a second copy of a plugin version"):
    val literal = """version\s*=\s*"([^"]+)"""".r
    val found = Using(Files.walk(root.resolve("src/main/scala"))) { walk =>
      walk.iterator().asScala
        .filter(path => path.getFileName.toString.endsWith(".scala"))
        .filterNot(_.getFileName.toString == "PluginVersions.scala")
        .flatMap { path =>
          literal.findAllMatchIn(Files.readString(path)).map(m => path.getFileName.toString + ":" + m.group(1))
        }
        .toSeq
    }.get
    assert(found.isEmpty)

  test("both settings files apply the one Besom version predicate"):
    val predicate = "version ==~ /[0-9]+(\\.[0-9]+)*-core\\.[0-9]+(\\.[0-9]+)*/"
    val shared = text("gradle/besom-accept.settings.gradle")
    assert(shared.contains(predicate))
    assert(!text("settings.gradle").contains("acceptVersionIf"))
    assert(text("settings.gradle").contains("apply from: 'gradle/besom-accept.settings.gradle'"))
    assert(!text("domain-infra/besom/settings.gradle").contains("acceptVersionIf"))
    assert(text("domain-infra/besom/settings.gradle").contains(
      "apply from: '../../gradle/besom-accept.settings.gradle'"
    ))
    assert(!text("domain-infra/besom/settings.gradle").contains("oss.sonatype.org"))
    assert(!text("domain-infra/besom/settings.gradle").contains("mavenLocal()"))

  test("sample stack config does not pin provider plugin versions"):
    val sample = text("domain-infra/besom/Pulumi.dev.yaml")
    assert(sample.contains("gcp:project:"))
    assert(!sample.contains("gcp:version"))
    assert(!sample.contains("cloudflare:version"))
    assert(!sample.contains("random:version"))

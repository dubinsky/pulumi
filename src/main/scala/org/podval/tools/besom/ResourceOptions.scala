package org.podval.tools.besom

import besom.{CustomResourceOptions, InvokeOptions, Output}
import besom.api.gcp.serviceaccount.IamMember
import besom.internal.{Resource, SpecResourceAlias}

// besom plugin versions. Resources use the default provider, so the version has to be
// on each of them; the provider resource option does not cover them.
// PluginVersions.* is an inline val. Besom rejects a runtime val in CustomResourceOptions:
// NonEmptyString allows only a constant string or a string interpolation.
// Each method passes that inline val at the CustomResourceOptions call. Do not take the
// version as a parameter.
object ResourceOptions:
  def gcp(ignoreChanges: String*): CustomResourceOptions =
    CustomResourceOptions(
      version = PluginVersions.gcp,
      ignoreChanges = ignoreChanges
    )

  // dependsOn when a static id replaced the Output bind that used to order the resource.
  // Not an overload of gcp: the first parameter would compete with ignoreChanges: String*.
  // The same inline pin as gcp. NonEmptyString rejects a runtime val or a version parameter.
  def gcpDependsOn(dependsOn: Seq[Output[Resource]], ignoreChanges: String*): CustomResourceOptions =
    CustomResourceOptions(
      version = PluginVersions.gcp,
      dependsOn = dependsOn,
      ignoreChanges = ignoreChanges
    )

  // dependsOn for the service-account key. Not an overload of gcp: the first
  // parameter would compete with ignoreChanges: String*. The same inline pin as gcp.
  // NonEmptyString rejects a runtime val or a version parameter. Key-admin IamMembers stay on gcp().
  def gcpServiceAccountKey(dependsOn: Seq[Output[IamMember]]): CustomResourceOptions =
    gcpDependsOn(dependsOn)

  // InvokeOptions.version is a String, so the inline val is accepted there.
  def gcpInvoke(): InvokeOptions = InvokeOptions(version = Some(PluginVersions.gcp))

  // No Cloudflare invoke. The tunnel token is built locally from the secret this program
  // generates. The same inline pin as gcp.
  def cloudflare(ignoreChanges: String*): CustomResourceOptions =
    CustomResourceOptions(
      version = PluginVersions.cloudflare,
      ignoreChanges = ignoreChanges
    )

  // CNAME replaced by an A: the alias is the old CNAME logical name, and the A is deleteBeforeReplace.
  // This file does not format the alias. The same inline pin as cloudflare.
  // NonEmptyString rejects a runtime val or a version parameter.
  def cloudflareReplaceCname(aliasName: String): CustomResourceOptions =
    CustomResourceOptions(
      version = PluginVersions.cloudflare,
      aliases = SpecResourceAlias(name = Some(aliasName)),
      deleteBeforeReplace = true
    )

  // Apex TXT whose logical name changed from the zone domain to `@`.
  // The alias is the previous logical name. No deleteBeforeReplace: the alias adopts the record.
  def cloudflareAlias(aliasName: String): CustomResourceOptions =
    CustomResourceOptions(
      version = PluginVersions.cloudflare,
      aliases = SpecResourceAlias(name = Some(aliasName))
    )

  // besom-random. The same inline pin as the other providers.
  def random(): CustomResourceOptions =
    CustomResourceOptions(
      version = PluginVersions.random
    )

package org.podval.tools.besom

import besom.{Context, CustomResourceOptions, InvokeOptions, Output}
import besom.api.gcp.{Provider, ProviderArgs}
import besom.api.gcp.organizations.{GetBillingAccountArgs, GetOrganizationArgs, GetOrganizationResult,
  getBillingAccount, getOrganization}
import besom.api.gcp.serviceaccount.IamMember

// besom-gcp plugin.json. Resources use the default provider, so the
// version has to be on each of them; the provider resource option does not cover them.
// PluginVersions.gcp is an inline val. Besom rejects a runtime val in CustomResourceOptions:
// NonEmptyString allows only a constant string or a string interpolation.
// Used by gcpInvokeOptions. InvokeOptions.version is a String, so the inline val is accepted there.
def gcpResourceOptions(ignoreChanges: String*): CustomResourceOptions =
  CustomResourceOptions(
    version = PluginVersions.gcp,
    ignoreChanges = ignoreChanges
  )

// dependsOn for the service-account key. Not an overload of gcpResourceOptions: the first
// parameter would compete with ignoreChanges: String*. The same inline pin as gcpResourceOptions.
// NonEmptyString rejects a runtime val or a version parameter. Key-admin IamMembers stay on gcpResourceOptions().
def gcpServiceAccountKeyOptions(dependsOn: Seq[Output[IamMember]]): CustomResourceOptions =
  CustomResourceOptions(
    version = PluginVersions.gcp,
    dependsOn = dependsOn
  )

def gcpInvokeOptions: InvokeOptions = InvokeOptions(version = Some(PluginVersions.gcp))

final class Gcp(
  val domain: String,
  billingAccountDisplayName: String,
  project: Output[String]
)(using ctx: Context):
  val provider: Output[Provider] = Provider(
    "provider:gcp",
    ProviderArgs(project = project),
    gcpResourceOptions()
  )

  private val organization: Output[GetOrganizationResult] =
    getOrganization(GetOrganizationArgs(domain = domain), gcpInvokeOptions)
  val orgId: Output[String] = organization.orgId
  val directoryCustomerId: Output[String] = organization.directoryCustomerId

  val billingAccountId: Output[String] =
    getBillingAccount(GetBillingAccountArgs(displayName = billingAccountDisplayName), gcpInvokeOptions).id

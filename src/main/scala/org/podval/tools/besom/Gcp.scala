package org.podval.tools.besom

import besom.{Context, Output}
import besom.api.gcp.{Provider, ProviderArgs}
import besom.api.gcp.organizations.{GetBillingAccountArgs, GetOrganizationArgs, GetOrganizationResult,
  getBillingAccount, getOrganization}

final class Gcp(
  val domain: String,
  billingAccountDisplayName: String,
  // Short id, or billingAccounts/ plus that id. None looks the account up by display name.
  // The invoke's id is what projects use. A caller string is not written onto the project.
  givenBillingAccountId: Option[String],
  project: Output[String]
)(using ctx: Context):
  val provider: Output[Provider] = Provider(
    "provider:gcp",
    ProviderArgs(project = project),
    ResourceOptions.gcp()
  )

  private val organization: Output[GetOrganizationResult] =
    getOrganization(GetOrganizationArgs(domain = domain), ResourceOptions.gcpInvoke())
  val orgId: Output[String] = organization.orgId
  val directoryCustomerId: Output[String] = organization.directoryCustomerId

  // open = true drops a closed account that kept the same display name.
  // An id still goes through the invoke, with the display name omitted, so a closed id fails
  // and the value on each project stays the short id the invoke returns.
  val billingAccountId: Output[String] =
    val args = givenBillingAccountId match
      case Some(id) => GetBillingAccountArgs(billingAccount = id, open = true)
      case None => GetBillingAccountArgs(displayName = billingAccountDisplayName, open = true)
    getBillingAccount(args, ResourceOptions.gcpInvoke()).id

package org.podval.tools.besom

import besom.{Context, CustomResourceOptions, Output}
import besom.api.cloudflare.{Provider, ProviderArgs}
import besom.internal.SpecResourceAlias

// besom-cloudflare plugin.json. Resources use the default provider, so the
// version has to be on each of them; the provider resource option does not cover them.
// No Cloudflare invoke. The tunnel token is built locally from the secret this program
// generates. PluginVersions.cloudflare is an inline val. Besom rejects a runtime val
// in CustomResourceOptions.
def cloudflareResourceOptions(ignoreChanges: String*): CustomResourceOptions =
  CustomResourceOptions(
    version = PluginVersions.cloudflare,
    ignoreChanges = ignoreChanges
  )

// CNAME replaced by an A: the alias is the old CNAME logical name, and the A is deleteBeforeReplace.
// Not an overload of cloudflareResourceOptions. This file does not format the alias.
// The same inline pin as cloudflareResourceOptions.
// NonEmptyString rejects a runtime val or a version parameter.
def cloudflareReplaceCnameOptions(aliasName: String): CustomResourceOptions =
  CustomResourceOptions(
    version = PluginVersions.cloudflare,
    aliases = SpecResourceAlias(name = Some(aliasName)),
    deleteBeforeReplace = true
  )

final class CloudFlare(
  val accountId: String
)(using ctx: Context):
  val provider: Output[Provider] = Provider(
    "provider:cloudflare",
    ProviderArgs(),
    cloudflareResourceOptions()
  )

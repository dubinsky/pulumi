package org.podval.tools.besom

import besom.Context

final class CloudFlare(
  account: CloudflareAccountId
)(using ctx: Context):
  val accountId: String = account.value

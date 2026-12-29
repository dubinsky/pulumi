package org.podval.tools.besom

final class CloudFlare(
  account: CloudflareAccountId
):
  val accountId: String = account.value

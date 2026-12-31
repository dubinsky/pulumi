package org.podval.tools.besom

// GCP project ids and service-account ids: a letter, then 5 to 29 more letters, digits, or hyphens.
// The id cannot end with a hyphen.
// Cloudflare account ids: 32 hex characters. Parse once at construction.
opaque type ProjectId = String

object ProjectId:
  def apply(value: String): ProjectId = parse("GCP project id", value)

  extension (id: ProjectId) def value: String = id

  private[besom] def parse(kind: String, value: String): String =
    if !value.matches("[a-z][a-z0-9-]{5,29}") || value.endsWith("-") then
      throw IllegalArgumentException(s"$kind is not valid: $value")
    value

opaque type ServiceAccountId = String

object ServiceAccountId:
  def apply(value: String): ServiceAccountId = ProjectId.parse("GCP service account id", value)

  extension (id: ServiceAccountId) def value: String = id

opaque type CloudflareAccountId = String

object CloudflareAccountId:
  def apply(value: String): CloudflareAccountId =
    if !value.matches("[0-9a-f]{32}") then
      throw IllegalArgumentException(s"Cloudflare account id is not valid: $value")
    value

  extension (id: CloudflareAccountId) def value: String = id

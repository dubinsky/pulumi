package org.podval.tools.besom

opaque type Role = String

object Role:
  def predefined(id: String): Role =
    if id.isEmpty || id.startsWith("roles/") then
      throw IllegalArgumentException(s"IAM role is not an unprefixed id: $id")
    id

  def custom(id: String): Role =
    if !id.startsWith("organizations/") && !id.startsWith("projects/") then
      throw IllegalArgumentException(s"custom IAM role is not valid: $id")
    id

  extension (role: Role) def value: String = role

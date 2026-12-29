package org.podval.tools.besom

private[besom] opaque type Role = String

private[besom] object Role:
  def predefined(id: String): Role =
    if id.isEmpty || id.startsWith("roles/") then
      throw IllegalArgumentException(s"IAM role is not an unprefixed id: $id")
    id

  extension (role: Role) def value: String = role

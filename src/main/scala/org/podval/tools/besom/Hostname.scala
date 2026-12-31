package org.podval.tools.besom

private[besom] opaque type Hostname = String

private[besom] object Hostname:
  def apply(value: String): Hostname =
    if value.isEmpty || value.exists(_.isWhitespace) || value.contains("\"") || value.contains("\\") then
      throw IllegalArgumentException(s"hostname is not valid: $value")
    value

  extension (hostname: Hostname) def value: String = hostname

package org.podval.tools.besom

opaque type UriPath = String

object UriPath:
  def apply(value: String): UriPath =
    if !value.startsWith("/") || value.exists(_.isWhitespace) || value.contains("\"") then
      throw IllegalArgumentException(s"URI path is not valid: $value")
    value

  extension (path: UriPath) def value: String = path
